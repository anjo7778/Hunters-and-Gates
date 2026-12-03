package com.huntersandgates.test;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.society.NativePowerState;
import com.huntersandgates.society.NativePowerStorage;
import com.huntersandgates.society.NativeSocietyPowerBridge;
import com.nexshey.huntersociety.combat.HunterCombatAIManager;
import com.nexshey.huntersociety.combat.HunterCombatMovementManager;
import com.nexshey.huntersociety.combat.HunterSkillLibrary;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.solocraft.entity.HunterEntity;

/**
 * Optional adapter for the all-family matrix. Its name follows the existing
 * withoutSociety source exclusion; the always-loaded matrix references no native
 * Society class. Dedicated society tests separately exercise autonomous AI.
 */
public final class NativeSocietyFamilyGameTests implements FamilyKitGameTests.ManagedFixture {
    private final GameTestHelper helper;
    private final Map<BlockPos, BlockState> originalBlocks = new LinkedHashMap<>();
    private NativeSocietyCombatGameTests.Fixture fixture;
    private TestHunters observer;
    private long skillsBefore;
    private long xpBefore;
    private int fatigueBefore;
    private boolean closed;

    public static FamilyKitGameTests.ManagedFixture create(GameTestHelper helper, String family) {
        return new NativeSocietyFamilyGameTests(helper, family);
    }

    private NativeSocietyFamilyGameTests(GameTestHelper helper, String family) {
        this.helper = helper;
        try {
            fixture = NativeSocietyCombatGameTests.fixture(helper, PowerFamily.fromId(family).orElseThrow());
            var profile = fixture.profile();
            profile.level = 41;
            profile.hunterClass = "Fighter";
            profile.combatPersonality = "AGGRESSIVE";
            profile.combatStrategy = "PRESSURE";
            HunterSkillLibrary.ensureCombatProfile(profile);
            NativeSocietyPowerBridge.observeMastery(profile);
            HunterPresenceManager.syncIdentity(profile, hunter(), helper.getLevel().getGameTime());
            helper.assertTrue(NativePowerStorage.state(hunter()).orElseThrow().familyId().equals(family),
                    "The managed matrix actor retains its adopted existing family");

            // Real ground is needed for Shortcut, and the empty template is only eight blocks long.
            BlockPos origin = helper.absolutePos(BlockPos.ZERO);
            for (int x = 1; x <= 4; x++) for (int z = 0; z <= 20; z++) for (int y = 13; y <= 18; y++) {
                BlockPos position = origin.offset(x, y, z);
                helper.getLevel().getChunkAt(position);
                originalBlocks.put(position, helper.getLevel().getBlockState(position));
                helper.getLevel().setBlock(position, (y == 13 ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 3);
            }
            observer = TestHunters.unawakened(helper);
            observer.player.setNoGravity(true);
            observer.player.setPos(origin.getX() + 6.5, origin.getY() + 14, origin.getZ() + 1.5);
            observer.observeNativePresences();
            profile.presenceAnchored = true;
            profile.presenceAmbient = false;
            profile.presenceGroupId = UUID.randomUUID();
            profile.presenceEntityId = hunter().getUUID();
            profile.presenceExpiresTick = 0;
            reset();
        } catch (Throwable error) {
            close();
            throw error;
        }
    }

    @Override public HunterEntity hunter() { return fixture.hunter(); }
    @Override public LivingEntity target() { return fixture.target(); }

    @Override public void reset() {
        var profile = fixture.profile();
        var state = NativePowerStorage.state(hunter()).orElseThrow();
        // Each matrix row is an independent case. These are fixture-only starting resources;
        // no reset occurs between a cast and its cost/outcome assertions.
        NativePowerStorage.setState(hunter(), new NativePowerState(state.hunterId(), state.familyId(),
                0, Map.of(), state.earnedMastery(),state.portfolio()));
        profile.combatFatigue = 0;
        var tag = hunter().getPersistentData();
        tag.putInt(HunterCombatAIManager.TAG_FATIGUE, 0);
        tag.putLong(HunterCombatAIManager.TAG_GLOBAL_READY, 0);
        // Do not let an unrelated scheduled native action satisfy this direct-cast matrix row.
        // Eligibility and native resource accounting stay active throughout delayed effects.
        tag.putLong(HunterCombatAIManager.TAG_LAST_DECISION, helper.getLevel().getGameTime() + 10000);
        hunter().setNoAi(false);
        hunter().getNavigation().stop();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        hunter().setPos(origin.getX() + 2.5, origin.getY() + 14, origin.getZ() + 1.5);
        target().setPos(hunter().position().add(0, 0, 8));
        hunter().setDeltaMovement(Vec3.ZERO);
        target().setDeltaMovement(Vec3.ZERO);
        hunter().setTarget(target());
        profile.presenceX = hunter().getX(); profile.presenceY = hunter().getY(); profile.presenceZ = hunter().getZ();
        profile.presenceLastSeenTick = helper.getLevel().getGameTime();
        HunterCombatMovementManager.begin(hunter());
        holdUnrelatedAttacks();
    }

    @Override public void beforeCast(PowerCatalog.Ability ability) {
        if (ability.steps().stream().anyMatch(step -> step.type() == PowerCatalog.Operator.TELEPORT)) {
            hunter().setHealth(hunter().getMaxHealth());
            target().setPos(hunter().position().add(0, 0, 16));
            HunterCombatMovementManager.begin(hunter());
            HunterCombatMovementManager.tick(hunter());
            String intent = hunter().getPersistentData().getString(HunterCombatMovementManager.TAG_INTENT);
            helper.assertTrue(intent.equals(HunterCombatMovementManager.Intent.CHASE.name())
                            || intent.equals(HunterCombatMovementManager.Intent.ENGAGE.name()),
                    "Shortcut receives a real fresh native frontline approach intent");
        }
        holdUnrelatedAttacks();
        helper.assertTrue(NativeSocietyPowerBridge.canUseAbility(hunter(), ability)
                        && NativeSocietyPowerBridge.validTarget(hunter(), target())
                        && PowerCombat.hasLoadedLineOfSight(hunter(), target()),
                "The managed matrix cast has actual native mastery, a hostile target and loaded sight: " + ability.id());
        skillsBefore = fixture.profile().combatSkillsUsed;
        xpBefore = fixture.profile().xp;
        fatigueBefore = fixture.profile().combatFatigue;
    }

    private void holdUnrelatedAttacks() {
        var tag = hunter().getPersistentData();
        tag.putLong(HunterCombatMovementManager.TAG_NEXT_BASIC_ATTACK, helper.getLevel().getGameTime() + 10000);
        tag.putLong(HunterCombatMovementManager.TAG_NEXT_BACKLINE_ATTACK, helper.getLevel().getGameTime() + 10000);
    }

    @Override public void verifyPayment(PowerCatalog.Ability ability) {
        long now = helper.getLevel().getServer().overworld().getGameTime();
        var state = NativePowerStorage.state(hunter()).orElseThrow();
        int fatigue = hunter().getPersistentData().getInt(HunterCombatAIManager.TAG_FATIGUE);
        helper.assertTrue(!state.ready(ability.id(), now)
                        && state.readyAt().getOrDefault(ability.id(), 0L) > now
                        && hunter().getPersistentData().getLong(HunterCombatAIManager.TAG_GLOBAL_READY)
                            > helper.getLevel().getGameTime()
                        && fatigue > fatigueBefore && fatigue <= 100
                        && fixture.profile().combatFatigue == fatigue
                        && fixture.profile().combatSkillsUsed == skillsBefore + 1
                        && fixture.profile().xp == xpBefore,
                "The managed cast pays native fatigue and stable-character cooldowns exactly once: " + ability.id());
    }

    @Override public void close() {
        if (closed) return;
        closed = true;
        if (fixture != null) fixture.close();
        if (observer != null) observer.close();
        originalBlocks.forEach((position, block) -> helper.getLevel().setBlock(position, block, 3));
        originalBlocks.clear();
    }
}
