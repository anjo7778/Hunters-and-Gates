package com.huntersandgates.test;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.power.PowerAbilities;
import com.huntersandgates.power.PowerProfiles;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.network.SkillCycleButtonMessage;
import net.solocraft.network.UseSkillMessage;
import net.solocraft.procedures.SkillSlotHelper;

/** Exercises actual command dispatch and feedback, including the first-run failure. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class PowerCommandGameTests {
    private PowerCommandGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void firstUseExplainsAwakeningWithoutGrantingProgress(GameTestHelper helper) throws CommandSyntaxException {
        try (var fixture = TestHunters.unawakened(helper)) {
            var player = fixture.player;
            var messages = new Messages();
            var source = player.createCommandSourceStack().withPermission(2).withSource(messages);
            double mana = NativeHunterAccess.mana(player);
            helper.assertTrue(run(source, "hunterpowers cast bone_barrage") == 0,
                    "Diagnostic casts must also reject an unawakened player");
            helper.assertTrue(messages.contains("native awakening") && messages.contains("Hunter Rank Evaluator"),
                    "Cast feedback must explain the native awakening step");
            messages.clear();
            helper.assertTrue(run(source, "hunterpowers status") == 1, "Status must be available before awakening");
            helper.assertTrue(messages.contains("Awakened: No") && messages.contains("System unlocked: No"),
                    "Status must distinguish awakening from System access");
            helper.assertTrue(run(source, "hunterpowers") == 1 && messages.contains("sololeveling:evaluator"),
                    "Bare command must provide setup help and the operator's exact locator");
            helper.assertTrue(!player.hasData(PowerProfiles.FAMILY) && NativeHunterAccess.learned(player).isEmpty(),
                    "Help, status and refused commands must not assign or learn powers");
            helper.assertTrue(!NativeHunterAccess.isAwakened(player) && !NativeHunterAccess.isSystemPlayer(player)
                            && NativeHunterAccess.mana(player) == mana,
                    "First-use diagnostics must preserve native awakening, System state and mana");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void operatorPermissionCannotImpersonateTheWorldOwner(GameTestHelper helper) throws CommandSyntaxException {
        try (var fixture = TestHunters.awakened(helper)) {
            var player = fixture.player;
            var messages = new Messages();
            var source = player.createCommandSourceStack().withPermission(2).withSource(messages);
            for (int permission : new int[]{0, 2, 4}) {
                boolean refused = false;
                try {
                    run(source.withPermission(permission), "hunterpowers assign @s sans");
                } catch (CommandSyntaxException expected) {
                    refused = true;
                }
                helper.assertTrue(refused && !player.hasData(PowerProfiles.FAMILY),
                        "A dedicated-server player cannot reach owner assignment merely through operator permission");
            }
            messages.clear();
            helper.assertTrue(run(source.withPermission(0), "hunterpowers help") == 1,
                    "Ordinary players still have access to first-use help");
            helper.assertTrue(messages.contains("Toggle Combat Mode") && !messages.contains("With cheats:"),
                    "Survival help must show native controls without inaccessible operator instructions");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void classReconciliationUsesNativeSlotsAndPreservesNativeProgress(GameTestHelper helper) {
        try (var fixture = TestHunters.awakened(helper)) {
            var player = fixture.player;
            var nativeClass = NativeHunterAccess.hunterClass(player);
            String rank = NativeHunterAccess.rank(player);
            double mana = NativeHunterAccess.mana(player);
            fixture.state().Level = 27;
            fixture.state().Xp = 61;
            SkillSlotHelper.setSlot(fixture.state(), 1, "Existing native skill");
            PowerProfiles.ensureAwakening(player);
            helper.assertTrue(!player.hasData(PowerProfiles.FAMILY)
                            &&com.huntersandgates.classes.HunterClassAccess.role(player).orElseThrow()
                                ==com.huntersandgates.classes.HunterRole.FIGHTER,
                    "The native class supplies the kit without a separate saved family");
            helper.assertTrue("Existing native skill".equals(NativeHunterAccess.equipped(player, 1))
                            && PowerAbilities.byId("reinforcement_1").name().equals(NativeHunterAccess.equipped(player, 2)),
                    "Assignment must preserve existing choices and use the first free native slots");
            helper.assertTrue(NativeHunterAccess.hunterClass(player).equals(nativeClass)
                            && NativeHunterAccess.rank(player).equals(rank) && !NativeHunterAccess.isSystemPlayer(player)
                            && fixture.state().Level == 27 && fixture.state().Xp == 61
                            && NativeHunterAccess.mana(player) == mana,
                    "Class reconciliation must not change native class, rank, System, XP, level or mana");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void statusExplainsNativeSlotsModesAndCooldowns(GameTestHelper helper) throws CommandSyntaxException {
        try (var fixture = TestHunters.awakened(helper)) {
            var player = fixture.player;
            PowerProfiles.ensureAwakening(player);
            NativeHunterAccess.equip(player, PowerAbilities.byId("reinforcement_1").name(), 16);
            SkillCycleButtonMessage.pressAction(player, 0, 0);
            UseSkillMessage.pressAction(player, 0, 0);
            AbilityCooldowns.set(player, HuntersGates.ID, "reinforcement_1", 60);
            double mana = NativeHunterAccess.mana(player);
            var messages = new Messages();
            var source = player.createCommandSourceStack().withPermission(0).withSource(messages);
            helper.assertTrue(run(source, "hunterpowers status") == 1, "Status must succeed for an awakened hunter");
            helper.assertTrue(messages.contains("Awakened: Yes") && messages.contains("System unlocked: No")
                            && messages.contains("Native combat mode: On") && messages.contains("Skill page: 2"),
                    "Status must read native state after actual mode/page controls");
            helper.assertTrue(messages.contains("reinforcement_1") && messages.contains("Slots: 1, 16")
                            && messages.contains("Cooldown: 3 s"),
                    "Status must report the player's actual native skill placement and cooldown");
            helper.assertTrue(!NativeHunterAccess.isSystemPlayer(player) && NativeHunterAccess.mana(player) == mana
                            && AbilityCooldowns.remainingTicks(player, HuntersGates.ID, "reinforcement_1") == 60,
                    "Reading status must not unlock the System, refill mana or clear cooldowns");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void statusPreservesUnknownSavedFamilyAndUnslottedSkills(GameTestHelper helper) throws CommandSyntaxException {
        try (var fixture = TestHunters.awakened(helper)) {
            var player = fixture.player;
            for (int slot = 1; slot <= NativeHunterAccess.SKILL_SLOTS; slot++) {
                SkillSlotHelper.setSlot(fixture.state(), slot, "Existing choice " + slot);
            }
            PowerProfiles.ensureAwakening(player);
            var messages = new Messages();
            var source = player.createCommandSourceStack().withPermission(0).withSource(messages);
            run(source, "hunterpowers status");
            helper.assertTrue(messages.contains("Slots: Not equipped") && messages.contains("An ability has no slot"),
                    "Full native slots must leave a clear manual equip instruction");
            helper.assertTrue("Existing choice 16".equals(NativeHunterAccess.equipped(player, 16)),
                    "Status cannot overwrite a full native hotbar");
            player.setData(PowerProfiles.FAMILY, "9:future_family");
            messages.clear();
            run(source, "hunterpowers status");
            helper.assertTrue(messages.contains("Unrecognized saved family (preserved)")
                            && "9:future_family".equals(player.getData(PowerProfiles.FAMILY)),
                    "Unknown saved data must be explained and left untouched");
            NativeHunterAccess.learn(player,PowerAbilities.byId("bone_barrage").name());
            fixture.state().MP=HunterMana.maximum(player);
            helper.assertTrue(run(source, "hunterpowers cast bone_barrage") == 0,
                    "An unknown saved family must remain unable to cast stale learned powers");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void diagnosticClassCastUsesNativeManaCooldownAndClass(GameTestHelper helper) throws CommandSyntaxException {
        try (var fixture = TestHunters.awakened(helper)) {
            var player = fixture.player;
            net.solocraft.api.hunter.HunterClassRegistry.assign(player,net.solocraft.api.hunter.HunterClassRegistry.SUPPORT_MAGE);
            PowerProfiles.ensureAwakening(player);
            player.setHealth(Math.max(1,player.getMaxHealth()/2));
            float health=player.getHealth();
            var messages = new Messages();
            var source = player.createCommandSourceStack().withPermission(0).withSource(messages);
            fixture.state().MP = 0;
            helper.assertTrue(run(source, "hunterclasses cast healing_1") == 0 && messages.contains("Not enough native mana"),
                    "A diagnostic cast must explain insufficient native mana");
            helper.assertTrue(player.getHealth()==health && !AbilityCooldowns.isOnCooldown(player, HuntersGates.ID, "healing_1"),
                    "The insufficient-mana path must not execute or start a cooldown");
            fixture.state().MP = HunterMana.maximum(player);
            double before = NativeHunterAccess.mana(player);
            int cost = com.huntersandgates.power.NativeCastCommits.previewPlayerMana(player,
                    com.huntersandgates.platform.PowerCatalog.get().abilities().get("healing_1"));
            helper.assertTrue(run(source, "hunterclasses cast healing_1") == 1 && player.getHealth()>health
                            &&AbilityCooldowns.isOnCooldown(player,HuntersGates.ID,"healing_1"),
                    "An eligible diagnostic class cast reaches real native healing and commits its cooldown");
            helper.assertTrue(Math.abs(NativeHunterAccess.mana(player) - (before - cost)) < .0001,
                    "The command must charge native mana exactly once");
            messages.clear();
            helper.assertTrue(run(source, "hunterclasses cast healing_1") == 0 && messages.contains("on cooldown"),
                    "Repeat commands must explain the native cooldown");
            helper.assertTrue(Math.abs(NativeHunterAccess.mana(player) - (before - cost)) < .0001,
                    "A refused repeat must not add constructs or spend more mana");
            NativeHunterAccess.learn(player,PowerAbilities.byId("fire_1").name());
            messages.clear();
            helper.assertTrue(run(source,"hunterclasses cast fire_1")==0&&messages.contains("native hunter class"),
                    "A stale native learned entry cannot authorize another class's skill");
        }
        helper.succeed();
    }

    private static int run(CommandSourceStack source, String command) throws CommandSyntaxException {
        return source.getServer().getCommands().getDispatcher().execute(command, source);
    }

    private static final class Messages implements CommandSource {
        private final List<String> values = new ArrayList<>();
        @Override public void sendSystemMessage(Component message) { values.add(message.getString()); }
        @Override public boolean acceptsSuccess() { return true; }
        @Override public boolean acceptsFailure() { return true; }
        @Override public boolean shouldInformAdmins() { return false; }
        boolean contains(String text) { return values.stream().anyMatch(value -> value.contains(text)); }
        void clear() { values.clear(); }
    }
}
