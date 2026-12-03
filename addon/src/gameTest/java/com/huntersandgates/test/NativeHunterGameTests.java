package com.huntersandgates.test;

import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.power.PowerAbilities;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.AbilityCost;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.network.SkillCycleButtonMessage;
import net.solocraft.network.UseSkillMessage;
import net.solocraft.procedures.SkillSlotHelper;
import net.solocraft.util.SkillListHelper;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeHunterGameTests {
    private NativeHunterGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void unawakenedHuntersCannotLearnAddonPowers(GameTestHelper helper) {
        try (var fixture = TestHunters.unawakened(helper)) {
            helper.assertTrue(!NativeHunterAccess.isAwakened(fixture.player), "Fixture starts unawakened");
            helper.assertTrue(!NativeHunterAccess.learn(fixture.player, HuntersGatesTestMod.CONTRACT_NAME),
                    "Addon must refuse power grants before native awakening");
            helper.assertTrue(!NativeHunterAccess.hasLearned(fixture.player, HuntersGatesTestMod.CONTRACT_NAME),
                    "Rejected grants must not appear in learned skills");
            helper.assertTrue(!NativeHunterAccess.isSystemPlayer(fixture.player),
                    "Addon must not grant the native System flag");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void skillGrantIsIdempotentAndVisibleToExistingInterface(GameTestHelper helper) {
        try (var fixture = TestHunters.awakened(helper)) {
            var player = fixture.player;
            String name = HuntersGatesTestMod.CONTRACT_NAME;
            helper.assertTrue(NativeHunterAccess.learn(player, name), "First native skill grant succeeds");
            helper.assertTrue(!NativeHunterAccess.learn(player, name), "Duplicate native grant is rejected");
            long count = SkillListHelper.skills(player).stream().filter(name::equals).count();
            helper.assertTrue(count == 1L, "Existing System equip list must contain exactly one skill entry");
            helper.assertTrue(!NativeHunterAccess.isSystemPlayer(player),
                    "Learning powers must not silently create a System bearer");
            helper.assertTrue(NativeHunterAccess.forget(player, name), "Operator path can remove the learned entry");
            helper.assertTrue(!SkillListHelper.skills(player).contains(name), "Removal reaches native equip list");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void nativeRegistryChargesManaOnceAndEnforcesCooldown(GameTestHelper helper) {
        try (var fixture = TestHunters.awakened(helper)) {
            var player = fixture.player;
            NativeHunterAccess.learn(player, HuntersGatesTestMod.CONTRACT_NAME);
            fixture.state().MP = HunterMana.maximum(player);
            int cost = HunterMana.cost(player, AbilityCost.LOW);
            helper.assertTrue(cost > 0, "Survival test must have a nonzero native mana cost");
            double before = NativeHunterAccess.mana(player);
            HunterAbilityRegistry.cast(player, HuntersGatesTestMod.CONTRACT_NAME);
            helper.assertTrue(executions(fixture) == 1, "Native registry must execute learned ability once");
            helper.assertTrue(Math.abs(NativeHunterAccess.mana(player) - (before - cost)) < 0.0001,
                    "Native MP must be charged exactly once");
            helper.assertTrue(onCooldown(fixture), "Native cooldown must begin after the cast");
            HunterAbilityRegistry.cast(player, HuntersGatesTestMod.CONTRACT_NAME);
            helper.assertTrue(executions(fixture) == 1, "Cooldown must prevent another execution");
            helper.assertTrue(Math.abs(NativeHunterAccess.mana(player) - (before - cost)) < 0.0001,
                    "Rejected repeat cast must not charge mana again");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void insufficientManaPreventsExecution(GameTestHelper helper) {
        try (var fixture = TestHunters.awakened(helper)) {
            NativeHunterAccess.learn(fixture.player, HuntersGatesTestMod.CONTRACT_NAME);
            fixture.state().MP = 0.0;
            HunterAbilityRegistry.cast(fixture.player, HuntersGatesTestMod.CONTRACT_NAME);
            helper.assertTrue(executions(fixture) == 0, "An empty native mana pool must prevent execution");
            helper.assertTrue(!onCooldown(fixture), "Insufficient mana must not start native cooldown");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void nativePartyAndPetProtectionIsPreserved(GameTestHelper helper) {
        try (var caster = TestHunters.awakened(helper);
             var ally = TestHunters.awakened(helper)) {
            caster.state().party = "Hunters Native Contract Party";
            ally.state().party = "Hunters Native Contract Party";
            helper.assertTrue(!NativeHunterAccess.isValidTarget(caster.player, ally.player),
                    "Native party member must not be a valid power target");
            var pet = helper.spawnWithNoFreeWill(EntityType.WOLF, new BlockPos(3, 1, 3));
            pet.setTame(true, false);
            pet.setOwnerUUID(caster.player.getUUID());
            helper.assertTrue(!NativeHunterAccess.isValidTarget(caster.player, pet),
                    "Owned pet must not be a valid power target");
            helper.assertTrue(!NativeHunterAccess.isValidTarget(caster.player, caster.player),
                    "Caster must not target themselves");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void nativeMagicDamageReachesAnEligibleTarget(GameTestHelper helper) {
        try (var fixture = TestHunters.awakened(helper)) {
            var target = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(3, 1, 3));
            float before = target.getHealth();
            helper.assertTrue(NativeHunterAccess.isValidTarget(fixture.player, target),
                    "Hostile mob must be eligible for native power damage");
            helper.assertTrue(NativeHunterAccess.hurt(fixture.player, target, 4.0f),
                    "Native magic damage must reach the Minecraft damage pipeline");
            helper.assertTrue(target.getHealth() < before, "Eligible target must actually lose health");
            helper.assertTrue(!NativeHunterAccess.hurt(fixture.player, target, Float.NaN),
                    "Non-finite damage must be rejected");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void familyAssignmentKeepsNativeClassAndGrantsOnlyItsSkills(GameTestHelper helper) {
        try (var fixture = TestHunters.awakened(helper)) {
            var player = fixture.player;
            var nativeClass = NativeHunterAccess.hunterClass(player);
            String rank = NativeHunterAccess.rank(player);
            helper.assertTrue(PowerProfiles.ensureAwakening(player), "First native awakening assigns a family");
            var assigned = PowerProfiles.family(player).orElseThrow();
            helper.assertTrue(!PowerProfiles.ensureAwakening(player), "Repeated evaluation cannot reroll the family");
            helper.assertTrue(PowerProfiles.family(player).orElseThrow() == assigned, "Assigned family must persist");
            for (var ability : PowerAbilities.all()) {
                helper.assertTrue(NativeHunterAccess.hasLearned(player, ability.name()) == (ability.family() == assigned&&com.huntersandgates.platform.PowerEvolution.canUse(player,com.huntersandgates.platform.PowerCatalog.get().abilities().get(ability.id()))),
                        "Native list contains exactly the assigned family's skills: " + ability.name());
            }
            helper.assertTrue(NativeHunterAccess.hunterClass(player).equals(nativeClass), "Native hunter class must remain unchanged");
            helper.assertTrue(NativeHunterAccess.rank(player).equals(rank), "Native hunter rank must remain unchanged");
            helper.assertTrue(!NativeHunterAccess.isSystemPlayer(player), "Power family must not grant the native System flag");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void staleLearnedSkillCannotCastOutsideAssignedFamily(GameTestHelper helper) {
        try (var fixture = TestHunters.awakened(helper)) {
            var player = fixture.player;
            PowerProfiles.assignForTest(player, PowerFamily.LIGHTNING);
            var ability = PowerAbilities.byId("bone_barrage");
            helper.assertTrue(NativeHunterAccess.learn(player, ability.name()), "Fixture intentionally simulates a stale learned skill");
            fixture.state().MP = HunterMana.maximum(player);
            double before = NativeHunterAccess.mana(player);
            HunterAbilityRegistry.cast(player, ability.name());
            helper.assertTrue(constructCount(fixture) == 0, "Learned entry alone must not permit a foreign family cast");
            helper.assertTrue(NativeHunterAccess.mana(player) == before, "Family rejection must not spend native mana");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void selectingAnotherAcquiredFamilyRetainsNativeLearnedEntries(GameTestHelper helper) {
        try (var fixture = TestHunters.awakened(helper)) {
            PowerProfiles.assignForTest(fixture.player, PowerFamily.SANS);
            PowerProfiles.assignForTest(fixture.player, PowerFamily.KINETIC);
            for (var ability : PowerAbilities.all()) {
                helper.assertTrue(SkillListHelper.skills(fixture.player).contains(ability.name())
                                == ((ability.family()==PowerFamily.KINETIC||ability.family()==PowerFamily.SANS)&&com.huntersandgates.platform.PowerEvolution.canUse(fixture.player,com.huntersandgates.platform.PowerCatalog.get().abilities().get(ability.id()))),
                        "Selecting another owned family preserves both native skill sets: " + ability.name());
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void spectatorsCannotCastPreviouslyLearnedPowers(GameTestHelper helper) {
        try (var fixture = TestHunters.awakened(helper)) {
            var player = fixture.player;
            PowerProfiles.assignForTest(player, PowerFamily.SANS);
            player.setGameMode(GameType.SPECTATOR);
            fixture.state().MP = HunterMana.maximum(player);
            double before = NativeHunterAccess.mana(player);
            HunterAbilityRegistry.cast(player, PowerAbilities.byId("bone_barrage").name());
            helper.assertTrue(constructCount(fixture) == 0, "Spectator must not spawn combat constructs");
            helper.assertTrue(NativeHunterAccess.mana(player) == before, "Spectator rejection must not spend native mana");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void nativeSlotsRoundTripOnlyLearnedSkillsAndClearOnForget(GameTestHelper helper) {
        try (var fixture = TestHunters.awakened(helper)) {
            var player = fixture.player;
            String name = HuntersGatesTestMod.CONTRACT_NAME;
            helper.assertTrue(!NativeHunterAccess.equip(player, name, 1), "Unlearned skills cannot enter native slots");
            NativeHunterAccess.learn(player, name);
            helper.assertTrue(!NativeHunterAccess.equip(player, name, 0), "Slot zero must be rejected");
            helper.assertTrue(!NativeHunterAccess.equip(player, name, 17), "Slots above the native range must be rejected");
            helper.assertTrue(!NativeHunterAccess.equip(player, "Unregistered power", 1), "Unknown skills must be rejected");
            helper.assertTrue(NativeHunterAccess.equip(player, name, 1), "First native page slot can be equipped");
            helper.assertTrue(NativeHunterAccess.equip(player, name, 16), "Second native page slot can be equipped");
            helper.assertTrue(name.equals(SkillSlotHelper.getSlot(fixture.state(), 1))
                            && name.equals(SkillSlotHelper.getSlot(fixture.state(), 16)),
                    "Native API must observe both equipped slots");
            SkillSlotHelper.setSlot(fixture.state(), 2, "Existing native skill");
            fixture.state().PselectedPower = name;
            NativeHunterAccess.forget(player, name);
            helper.assertTrue(NativeHunterAccess.equipped(player, 1).isEmpty()
                            && NativeHunterAccess.equipped(player, 16).isEmpty()
                            && fixture.state().PselectedPower.isEmpty(),
                    "Forgetting an addon skill clears its native slots and selection");
            helper.assertTrue("Existing native skill".equals(NativeHunterAccess.equipped(player, 2)),
                    "Forgetting addon powers must preserve unrelated native slots");
            helper.assertTrue(!NativeHunterAccess.isSystemPlayer(player), "Equipping must preserve native System access");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void automaticEquipPreservesOccupiedSlotsAndAvoidsDuplicates(GameTestHelper helper) {
        try (var fixture = TestHunters.awakened(helper)) {
            String name = HuntersGatesTestMod.CONTRACT_NAME;
            NativeHunterAccess.learn(fixture.player, name);
            SkillSlotHelper.setSlot(fixture.state(), 1, "Existing native skill");
            helper.assertTrue(NativeHunterAccess.equipFirstFree(fixture.player, name) == 2,
                    "Automatic equip must choose the first free native slot");
            helper.assertTrue(NativeHunterAccess.equipFirstFree(fixture.player, name) == 2,
                    "Repeated automatic equip must keep the existing slot");
            helper.assertTrue("Existing native skill".equals(NativeHunterAccess.equipped(fixture.player, 1)),
                    "Automatic equip must not overwrite the player's choice");
            for (int slot = 1; slot <= NativeHunterAccess.SKILL_SLOTS; slot++) {
                SkillSlotHelper.setSlot(fixture.state(), slot, "Occupied native skill " + slot);
            }
            helper.assertTrue(NativeHunterAccess.equipFirstFree(fixture.player, name) == 0,
                    "Full native slots must fail cleanly without replacing a skill");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void nativeHotbarControlsCastBeforeSystemUnlock(GameTestHelper helper) {
        try (var fixture = TestHunters.awakened(helper)) {
            var player = fixture.player;
            String name = HuntersGatesTestMod.CONTRACT_NAME;
            NativeHunterAccess.learn(player, name);
            NativeHunterAccess.equip(player, name, 1);
            NativeHunterAccess.equip(player, name, 16);
            fixture.state().MP = HunterMana.maximum(player);
            helper.assertTrue(!fixture.state().combatmode && !fixture.state().Player,
                    "Fixture starts outside native combat mode and without System access");
            UseSkillMessage.pressAction(player, 10, 0);
            helper.assertTrue(executions(fixture) == 0, "Native controls must retain their combat-mode requirement");
            SkillCycleButtonMessage.pressAction(player, 0, 0);
            UseSkillMessage.pressAction(player, 10, 0);
            helper.assertTrue(executions(fixture) == 1, "Native first-page hotbar must cast before System unlock");
            AbilityCooldowns.clear(player, HuntersGatesTestMod.MOD_ID, HuntersGatesTestMod.CONTRACT_PATH);
            UseSkillMessage.pressAction(player, 0, 0);
            UseSkillMessage.pressAction(player, 17, 0);
            helper.assertTrue(executions(fixture) == 2, "Native second-page hotbar must select equipped slot sixteen");
            helper.assertTrue(!NativeHunterAccess.isSystemPlayer(player), "Using skills must not grant System access");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void equipCommandEnforcesAssignedFamily(GameTestHelper helper) throws CommandSyntaxException {
        try (var fixture = TestHunters.awakened(helper)) {
            var player = fixture.player;
            PowerProfiles.assignForTest(player, PowerFamily.LIGHTNING);
            NativeHunterAccess.learn(player, PowerAbilities.byId("bone_barrage").name());
            String originalSlot = NativeHunterAccess.equipped(player, 1);
            var dispatcher = player.server.getCommands().getDispatcher();
            helper.assertTrue(dispatcher.execute("hunterpowers equip 1 bone_barrage", player.createCommandSourceStack()) == 0,
                    "A stale learned skill from another family must be rejected by the real equip command");
            helper.assertTrue(originalSlot.equals(NativeHunterAccess.equipped(player, 1)),
                    "Rejected equip command must preserve the player's existing slot");
            helper.assertTrue(dispatcher.execute("hunterpowers equip 16 arc_lightning", player.createCommandSourceStack()) == 1,
                    "The real equip command accepts a learned skill from the assigned family");
            helper.assertTrue(PowerAbilities.byId("arc_lightning").name().equals(NativeHunterAccess.equipped(player, 16)),
                    "Command selection reaches the actual native skill slot");
        }
        helper.succeed();
    }

    private static int constructCount(TestHunters fixture) {
        return fixture.player.serverLevel().getEntitiesOfClass(PowerConstructEntity.class,
                fixture.player.getBoundingBox().inflate(96), entity -> entity.ownedBy(fixture.player)).size();
    }

    private static int executions(TestHunters fixture) {
        return fixture.player.getPersistentData().getInt(HuntersGatesTestMod.EXECUTIONS);
    }

    private static boolean onCooldown(TestHunters fixture) {
        return AbilityCooldowns.isOnCooldown(fixture.player,
                HuntersGatesTestMod.MOD_ID, HuntersGatesTestMod.CONTRACT_PATH);
    }
}
