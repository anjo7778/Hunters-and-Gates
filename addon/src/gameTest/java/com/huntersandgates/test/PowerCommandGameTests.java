package com.huntersandgates.test;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.power.PowerAbilities;
import com.huntersandgates.power.PowerFamily;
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
            helper.assertTrue(run(source, "hunterpowers assign @s sans") == 0,
                    "Operator assignment must still require native awakening");
            helper.assertTrue(messages.contains("Hunter Rank Evaluator"),
                    "The failure must identify the next step instead of blaming a valid family");
            messages.clear();
            helper.assertTrue(run(source, "hunterpowers cast bone_barrage") == 0,
                    "Diagnostic casts must also reject an unawakened player");
            helper.assertTrue(messages.contains("native awakening"), "Cast feedback must explain awakening");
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
    public static void invalidFamilyIsDistinctAndNonoperatorsCannotAssign(GameTestHelper helper) throws CommandSyntaxException {
        try (var fixture = TestHunters.awakened(helper)) {
            var player = fixture.player;
            var messages = new Messages();
            var source = player.createCommandSourceStack().withPermission(2).withSource(messages);
            helper.assertTrue(run(source, "hunterpowers assign @s typo") == 0 && messages.contains("Unknown power family"),
                    "An invalid family must list valid ids without claiming awakening is missing");
            helper.assertTrue(!messages.contains("Complete your native awakening"),
                    "Invalid family feedback must not misdiagnose a valid hunter");
            boolean refused = false;
            try {
                run(source.withPermission(0), "hunterpowers assign @s sans");
            } catch (CommandSyntaxException expected) {
                refused = true;
            }
            helper.assertTrue(refused && !player.hasData(PowerProfiles.FAMILY),
                    "An ordinary player must not reach the operator family assignment path");
            messages.clear();
            helper.assertTrue(run(source.withPermission(0), "hunterpowers help") == 1,
                    "Ordinary players still have access to first-use help");
            helper.assertTrue(messages.contains("Toggle Combat Mode") && !messages.contains("With cheats:"),
                    "Survival help must show native controls without inaccessible operator instructions");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void operatorAssignmentUsesNativeSlotsAndPreservesNativeProgress(GameTestHelper helper) throws CommandSyntaxException {
        try (var fixture = TestHunters.awakened(helper)) {
            var player = fixture.player;
            var nativeClass = NativeHunterAccess.hunterClass(player);
            String rank = NativeHunterAccess.rank(player);
            double mana = NativeHunterAccess.mana(player);
            fixture.state().Level = 27;
            fixture.state().Xp = 61;
            SkillSlotHelper.setSlot(fixture.state(), 1, "Existing native skill");
            var messages = new Messages();
            var source = player.createCommandSourceStack().withPermission(2).withSource(messages);
            helper.assertTrue(run(source, "hunterpowers assign @s sans") == 1,
                    "The real operator command must assign a family after native awakening");
            helper.assertTrue(PowerProfiles.family(player).orElseThrow() == PowerFamily.SANS,
                    "Requested family must be saved");
            helper.assertTrue("Existing native skill".equals(NativeHunterAccess.equipped(player, 1))
                            && "Bone Barrage".equals(NativeHunterAccess.equipped(player, 2)),
                    "Assignment must preserve existing choices and use the first free native slots");
            helper.assertTrue(NativeHunterAccess.hunterClass(player).equals(nativeClass)
                            && NativeHunterAccess.rank(player).equals(rank) && !NativeHunterAccess.isSystemPlayer(player)
                            && fixture.state().Level == 27 && fixture.state().Xp == 61
                            && NativeHunterAccess.mana(player) == mana,
                    "Operator family testing must not change native class, rank, System, XP, level or mana");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void statusExplainsNativeSlotsModesAndCooldowns(GameTestHelper helper) throws CommandSyntaxException {
        try (var fixture = TestHunters.awakened(helper)) {
            var player = fixture.player;
            PowerProfiles.assignForTest(player, PowerFamily.SANS);
            NativeHunterAccess.equip(player, "Bone Barrage", 16);
            SkillCycleButtonMessage.pressAction(player, 0, 0);
            UseSkillMessage.pressAction(player, 0, 0);
            AbilityCooldowns.set(player, HuntersGates.ID, "bone_barrage", 60);
            double mana = NativeHunterAccess.mana(player);
            var messages = new Messages();
            var source = player.createCommandSourceStack().withPermission(0).withSource(messages);
            helper.assertTrue(run(source, "hunterpowers status") == 1, "Status must succeed for an awakened hunter");
            helper.assertTrue(messages.contains("Awakened: Yes") && messages.contains("System unlocked: No")
                            && messages.contains("Native combat mode: On") && messages.contains("Skill page: 2"),
                    "Status must read native state after actual mode/page controls");
            helper.assertTrue(messages.contains("bone_barrage") && messages.contains("Slots: 1, 16")
                            && messages.contains("Cooldown: 3 s"),
                    "Status must report the player's actual native skill placement and cooldown");
            helper.assertTrue(!NativeHunterAccess.isSystemPlayer(player) && NativeHunterAccess.mana(player) == mana
                            && AbilityCooldowns.remainingTicks(player, HuntersGates.ID, "bone_barrage") == 60,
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
            PowerProfiles.assignForTest(player, PowerFamily.SANS);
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
            helper.assertTrue(run(source, "hunterpowers cast bone_barrage") == 0,
                    "An unknown saved family must remain unable to cast stale learned powers");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void diagnosticCastUsesNativeManaCooldownAndFamily(GameTestHelper helper) throws CommandSyntaxException {
        try (var fixture = TestHunters.awakened(helper)) {
            var player = fixture.player;
            PowerProfiles.assignForTest(player, PowerFamily.SANS);
            var messages = new Messages();
            var source = player.createCommandSourceStack().withPermission(0).withSource(messages);
            fixture.state().MP = 0;
            helper.assertTrue(run(source, "hunterpowers cast bone_barrage") == 0 && messages.contains("Not enough native mana"),
                    "A diagnostic cast must explain insufficient native mana");
            helper.assertTrue(constructCount(fixture) == 0 && !AbilityCooldowns.isOnCooldown(player, HuntersGates.ID, "bone_barrage"),
                    "The insufficient-mana path must not execute or start a cooldown");
            fixture.state().MP = HunterMana.maximum(player);
            double before = NativeHunterAccess.mana(player);
            int cost = HunterMana.cost(player, PowerAbilities.byId("bone_barrage").cost());
            helper.assertTrue(run(source, "hunterpowers cast bone_barrage") == 1 && constructCount(fixture) == 3,
                    "An eligible diagnostic cast must reach the real native execution and spawn its bones");
            helper.assertTrue(Math.abs(NativeHunterAccess.mana(player) - (before - cost)) < .0001,
                    "The command must charge native mana exactly once");
            messages.clear();
            helper.assertTrue(run(source, "hunterpowers cast bone_barrage") == 0 && messages.contains("on cooldown"),
                    "Repeat commands must explain the native cooldown");
            helper.assertTrue(constructCount(fixture) == 3 && Math.abs(NativeHunterAccess.mana(player) - (before - cost)) < .0001,
                    "A refused repeat must not add constructs or spend more mana");
            PowerProfiles.assignForTest(player, PowerFamily.LIGHTNING);
            NativeHunterAccess.learn(player, "Bone Barrage");
            messages.clear();
            helper.assertTrue(run(source, "hunterpowers cast bone_barrage") == 0 && messages.contains("Sans family"),
                    "Stale learned entries must not bypass family ownership, even for diagnostic casts");
        }
        helper.succeed();
    }

    private static int run(CommandSourceStack source, String command) throws CommandSyntaxException {
        return source.getServer().getCommands().getDispatcher().execute(command, source);
    }

    private static int constructCount(TestHunters fixture) {
        return fixture.player.serverLevel().getEntitiesOfClass(PowerConstructEntity.class,
                fixture.player.getBoundingBox().inflate(96), entity -> entity.ownedBy(fixture.player)).size();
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
