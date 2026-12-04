package com.huntersandgates.command;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.integration.EpicFightGuardBridge;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.power.PowerAbilities;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.policy.PowerPolicyServer;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Arrays;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Diagnostic controls; normal play uses native awakening and existing skill slots. */
public final class PowerCommands {
    private static final String AWAKENING_HELP = "Complete your native awakening at SLR's Hunter Rank Evaluator first."
            + " Use /hunterpowers help for the setup steps.";

    private PowerCommands() {}

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("hunterpowers")
                .executes(context -> help(context.getSource()))
                .then(Commands.literal("help").executes(context -> help(context.getSource())))
                .then(Commands.literal("status").executes(context -> status(context.getSource())))
                .then(PowerControlCommands.tree())
                .then(Commands.literal("cast").then(Commands.argument("ability", StringArgumentType.word())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(PowerAbilities.all().stream()
                                .filter(a->com.huntersandgates.families.sans.SansV2Powers.visible(a.id()))
                                .map(PowerAbilities.Definition::id), builder))
                        .executes(context -> cast(context.getSource(), StringArgumentType.getString(context, "ability")))))
                .then(Commands.literal("equip")
                        .then(Commands.argument("slot", IntegerArgumentType.integer(1, NativeHunterAccess.SKILL_SLOTS))
                                .then(Commands.argument("ability", StringArgumentType.word())
                                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(PowerAbilities.all().stream()
                                                .filter(a->com.huntersandgates.families.sans.SansV2Powers.visible(a.id()))
                                                .map(PowerAbilities.Definition::id), builder))
                                        .executes(context -> {
                                            ServerPlayer player = context.getSource().getPlayerOrException();
                                            var ability = PowerAbilities.byId(StringArgumentType.getString(context, "ability"));
                                            int slot = IntegerArgumentType.getInteger(context, "slot");
                                            String blocker = ownershipBlocker(player, ability);
                                            if (blocker != null) return fail(context.getSource(), blocker);
                                            if (!NativeHunterAccess.equip(player, ability.name(), slot)) {
                                                return fail(context.getSource(), "This learned power cannot be equipped right now. Use /hunterpowers status.");
                                            }
                                            success(context.getSource(), ability.name() + " equipped in native slot " + slot
                                                    + " (page " + (slot <= 8 ? 1 : 2) + ").");
                                            return 1;
                                        }))))
                .then(Commands.literal("assign").requires(source -> source.getEntity() instanceof ServerPlayer player
                                && PowerPolicyServer.canEdit(player))
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("family", StringArgumentType.word())
                                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                                Arrays.stream(PowerFamily.values()).map(PowerFamily::id), builder))
                                        .executes(context -> {
                                            ServerPlayer player = EntityArgument.getPlayer(context, "player");
                                            var family = PowerFamily.fromId(StringArgumentType.getString(context, "family"));
                                            if (family.isEmpty()) {
                                                return fail(context.getSource(), "Unknown power family. Choose: "
                                                        + Arrays.stream(PowerFamily.values()).map(PowerFamily::id).collect(Collectors.joining(", ")) + ".");
                                            }
                                            String blocker = hunterBlocker(player);
                                            if (blocker != null) return fail(context.getSource(), blocker);
                                            try {
                                                PowerProfiles.assignForTest(player, family.get());
                                            } catch (IllegalStateException denied) {
                                                return fail(context.getSource(), denied.getMessage());
                                            }
                                            success(context.getSource(), "Test family assigned to " + player.getGameProfile().getName()
                                                    + ": " + family.get().displayName()
                                                    + ". The target player can use /hunterpowers status to see their abilities and slots.");
                                            return 1;
                                        })))));
    }

    private static int help(CommandSourceStack source) {
        success(source, "Hunters & Gates powers:");
        success(source, "1. Complete SLR's Hunter Rank Evaluator assessment. Your extra power family is assigned automatically after native awakening.");
        success(source, "2. Use /hunterpowers status to see your family, learned abilities, native slots, mana and cooldowns.");
        success(source, "3. Controls > Solo Leveling Keybinds > Toggle Combat Mode enables native hunter controls. Skill Page 1 / 2 switches pages. Epic Fight's battle mode is separate.");
        success(source, "4. /hunterpowers equip <1-16> <ability> changes an owned native slot. /hunterpowers cast <ability> tests a learned power using native mana and cooldowns.");
        success(source, "The System window unlock is separate; an awakened hunter can use their native skill slots before that unlock.");
        if (source.hasPermission(2)) {
            success(source, "With cheats: /locate structure sololeveling:evaluator finds an evaluator structure. Complete the assessment there.");
        }
        if (source.getEntity() instanceof ServerPlayer player && PowerPolicyServer.canEdit(player)) {
            success(source, "As world owner, /hunterpowers assign @s <family> changes the extra family after awakening, subject to world availability and ownership.");
        }
        return 1;
    }

    private static int status(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        var family = PowerProfiles.family(player);
        String familyName = family.map(PowerFamily::displayName).orElse(
                player.hasData(PowerProfiles.FAMILY) ? "Unrecognized saved family (preserved)" : "Unassigned");
        success(source, "Power family: " + familyName + " | Native data: " + yesNo(NativeHunterAccess.isAvailable(player))
                + " | Awakened: " + yesNo(NativeHunterAccess.isAwakened(player)));
        String rank = NativeHunterAccess.rank(player);
        success(source, "Native class: " + NativeHunterAccess.hunterClass(player)
                + " | Native rank: " + (rank.isBlank() ? "Unranked" : rank)
                + " | System unlocked: " + yesNo(NativeHunterAccess.isSystemPlayer(player)));
        success(source, "Native combat mode: " + (NativeHunterAccess.isCombatMode(player) ? "On" : "Off")
                + " | Skill page: " + NativeHunterAccess.skillPage(player)
                + " | Mana: " + Math.round(NativeHunterAccess.mana(player)) + "/" + Math.round(NativeHunterAccess.maxMana(player))
                + " | Kinetic energy: " + Math.round(PowerCombat.kineticEnergy(player)));
        if (family.isPresent()) {
            for (var ability : PowerAbilities.forFamily(family.get())) {
                if(family.get()==PowerFamily.SANS&&!com.huntersandgates.families.sans.SansV2Powers.parent(ability.id())
                        .filter(power->com.huntersandgates.families.sans.SansV2Loadouts.selected(player,power).equals(ability.id())).isPresent())continue;
                String slots = IntStream.rangeClosed(1, NativeHunterAccess.SKILL_SLOTS)
                        .filter(slot -> ability.name().equals(NativeHunterAccess.equipped(player, slot)))
                        .mapToObj(String::valueOf).collect(Collectors.joining(", "));
                int cooldown = AbilityCooldowns.remainingSeconds(player, HuntersGates.ID, ability.id());
                success(source, ability.name() + " (" + ability.id() + "): "
                        + (NativeHunterAccess.hasLearned(player, ability.name()) ? "Learned" : "Not learned yet")
                        + " | Slots: " + (slots.isEmpty() ? "Not equipped" : slots)
                        + " | Mana cost: " + com.huntersandgates.power.NativeCastCommits.previewPlayerMana(player,
                                com.huntersandgates.platform.PowerCatalog.get().abilities().get(ability.id()))
                        + " | Cooldown: " + cooldown + " s");
            }
        }
        String blocker = hunterBlocker(player);
        if (blocker != null) success(source, "Next step: " + blocker);
        else if (family.isEmpty()) success(source, player.hasData(PowerProfiles.FAMILY)
                ? "Your saved family is not recognized by this version and has been preserved. Check that the intended pack version is installed."
                : "No family is assigned yet. The world's availability, awakening weights and existing claims must leave an eligible power.");
        else if (!NativeHunterAccess.isCombatMode(player)) {
            success(source, "For native hotbar controls, enable Toggle Combat Mode under Solo Leveling Keybinds. The diagnostic cast command does not require that mode.");
        }
        if (family.isPresent() && PowerAbilities.forFamily(family.get()).stream().anyMatch(ability ->
                IntStream.rangeClosed(1, NativeHunterAccess.SKILL_SLOTS).noneMatch(slot -> ability.name().equals(NativeHunterAccess.equipped(player, slot))))) {
            success(source, "An ability has no slot. Use /hunterpowers equip <1-16> <ability> to select a slot; existing choices are never replaced automatically.");
        }
        if (EpicFightGuardBridge.isActionLocked(player)) success(source, "Casting is paused until your current Epic Fight combat action finishes.");
        return 1;
    }

    private static int cast(CommandSourceStack source, String id) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        var ability = PowerAbilities.byId(id);
        String blocker = ownershipBlocker(player, ability);
        if (blocker != null) return fail(source, blocker);
        if (EpicFightGuardBridge.isActionLocked(player)) return fail(source, "Finish your current combat action before casting.");
        if (AbilityCooldowns.isOnCooldown(player, HuntersGates.ID, ability.id())) {
            return fail(source, ability.name() + " is on cooldown for "
                    + AbilityCooldowns.remainingSeconds(player, HuntersGates.ID, ability.id()) + " s.");
        }
        int cost = com.huntersandgates.power.NativeCastCommits.previewPlayerMana(player,
                com.huntersandgates.platform.PowerCatalog.get().abilities().get(ability.id()));
        if (cost < 0) return fail(source, "A native mana quote is unavailable for " + ability.name() + ".");
        if (!HunterMana.canAfford(player, cost)) return fail(source, "Not enough native mana for " + ability.name() + ". Required: " + cost + ".");
        // The native API's boolean only means a registered skill was handled. It can
        // still reject a target/destination, so do not print a false "cast succeeded".
        HunterAbilityRegistry.cast(player, ability.name());
        return 1;
    }

    private static String ownershipBlocker(ServerPlayer player, PowerAbilities.Definition ability) {
        if (ability == null) return "Unknown hunter ability. Use command suggestions or /hunterpowers status for ability ids.";
        if(ability.family()==PowerFamily.SANS&&com.huntersandgates.families.sans.SansV2Powers.retired(ability.id()))return "This legacy technique is retired in Sans V2. Use /huntersans menu.";
        String blocker = hunterBlocker(player);
        if (blocker != null) return blocker;
        if (!PowerCombat.eligible(player, ability.family())) {
            return "This ability belongs to the " + ability.family().displayName() + " family. Use /hunterpowers status to check your assigned family.";
        }
        if (!NativeHunterAccess.hasLearned(player, ability.name())) return "This power has not been learned yet. Wait one second after awakening and check /hunterpowers status.";
        return null;
    }

    private static String hunterBlocker(ServerPlayer player) {
        if (!NativeHunterAccess.isAvailable(player)) return "Native SLR hunter data is unavailable. Rejoin the world, then check /hunterpowers status.";
        if (!NativeHunterAccess.isAwakened(player)) return AWAKENING_HELP;
        if (!player.isAlive() || player.isRemoved() || player.isSpectator()) return "Powers require a living hunter outside spectator mode.";
        return null;
    }

    private static String yesNo(boolean value) { return value ? "Yes" : "No"; }
    private static void success(CommandSourceStack source, String message) {
        source.sendSuccess(() -> Component.literal(message), false);
    }
    private static int fail(CommandSourceStack source, String message) {
        source.sendFailure(Component.literal(message));
        return 0;
    }
}
