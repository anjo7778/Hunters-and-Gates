package com.huntersandgates.command;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.power.PowerAbilities;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Diagnostic controls; normal play uses native awakening and existing skill slots. */
public final class PowerCommands {
    private PowerCommands() {}
    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("hunterpowers")
                .then(Commands.literal("status").executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    String family = PowerProfiles.family(player).map(PowerFamily::displayName).orElse("Unassigned");
                    context.getSource().sendSuccess(() -> Component.literal("Power family: " + family
                            + " | Native rank: " + NativeHunterAccess.rank(player)
                            + " | Mana: " + Math.round(NativeHunterAccess.mana(player)) + "/" + Math.round(NativeHunterAccess.maxMana(player))
                            + " | Kinetic energy: " + Math.round(PowerCombat.kineticEnergy(player))), false);
                    return 1;
                }))
                .then(Commands.literal("cast").then(Commands.argument("ability", StringArgumentType.word())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(PowerAbilities.all().stream()
                                .map(PowerAbilities.Definition::id), builder))
                        .executes(context -> {
                            var ability = PowerAbilities.byId(StringArgumentType.getString(context, "ability"));
                            if (ability == null) { context.getSource().sendFailure(Component.literal("Unknown hunter ability.")); return 0; }
                            HunterAbilityRegistry.cast(context.getSource().getPlayerOrException(), ability.name());
                            return 1;
                        })))
                .then(Commands.literal("equip")
                        .then(Commands.argument("slot", IntegerArgumentType.integer(1, NativeHunterAccess.SKILL_SLOTS))
                                .then(Commands.argument("ability", StringArgumentType.word())
                                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(PowerAbilities.all().stream()
                                                .map(PowerAbilities.Definition::id), builder))
                                        .executes(context -> {
                                            ServerPlayer player = context.getSource().getPlayerOrException();
                                            var ability = PowerAbilities.byId(StringArgumentType.getString(context, "ability"));
                                            int slot = IntegerArgumentType.getInteger(context, "slot");
                                            if (ability == null || !PowerCombat.eligible(player, ability.family())
                                                    || !NativeHunterAccess.equip(player, ability.name(), slot)) {
                                                context.getSource().sendFailure(Component.literal("Equip a learned ability from your assigned power family."));
                                                return 0;
                                            }
                                            context.getSource().sendSuccess(() -> Component.literal(ability.name() + " equipped in native slot " + slot + "."), false);
                                            return 1;
                                        }))))
                .then(Commands.literal("assign").requires(source -> source.hasPermission(2))
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("family", StringArgumentType.word())
                                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                                java.util.Arrays.stream(PowerFamily.values()).map(PowerFamily::id), builder))
                                        .executes(context -> {
                                            ServerPlayer player = EntityArgument.getPlayer(context, "player");
                                            var family = PowerFamily.fromId(StringArgumentType.getString(context, "family"));
                                            if (family.isEmpty() || !NativeHunterAccess.isAwakened(player)) {
                                                context.getSource().sendFailure(Component.literal("Choose a valid family after completing native awakening."));
                                                return 0;
                                            }
                                            PowerProfiles.assignForTest(player, family.get());
                                            context.getSource().sendSuccess(() -> Component.literal("Test family assigned: " + family.get().displayName()), false);
                                            return 1;
                                        })))));
    }
}
