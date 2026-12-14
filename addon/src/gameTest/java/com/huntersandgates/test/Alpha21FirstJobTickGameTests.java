package com.huntersandgates.test;

import com.huntersandgates.classes.HunterClassAccess;
import com.huntersandgates.progression.UncappedProgressionRules;
import com.huntersandgates.release.Alpha1Profile;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.solocraft.api.HunterMana;
import net.solocraft.api.hunter.HunterClassRegistry;
import net.solocraft.api.vessel.VesselRegistry;
import net.solocraft.init.SololevelingModGameRules;
import net.solocraft.util.JobChangeQuestManager;

/** Isolated boundary control. The starting class, System and XP bank are fixtures.
 * Only the original connected player's ticks can level or unlock the quest.
 * No Job victory, Cartenon completion, kill XP or campaign qualification. */
@GameTestHolder("huntersgates")
public final class Alpha21FirstJobTickGameTests {
    @GameTestGenerator
    public static Collection<TestFunction> thresholds() {
        if (!Boolean.getBoolean(Alpha2ConfiguredMonarchAdmissionGameTests.PROPERTY)) return List.of();
        String id = "alpha21_first_job_death";
        return List.of(test(40), test(61), new TestFunction(id, "huntersgates:" + id,
                "huntersgates:formation_arena", 1500, 4, true, h -> run(h, 40, true)));
    }

    private static TestFunction test(int threshold) {
        String batch = "alpha21_first_job_tick_" + threshold;
        return new TestFunction(batch, "huntersgates:" + batch, "huntersgates:formation_arena", 350, 4,
                true, h -> run(h, threshold, false));
    }

    private static void run(GameTestHelper h, int threshold, boolean encounter) {
        var level = h.getLevel();
        var server = level.getServer();
        h.assertTrue(Alpha1Profile.monarchsDevelopment() && Alpha1Profile.newMonarchsWorld()
                && level.getSeed() == 9 && level == server.overworld(), "Fresh configured seed-9 Alpha 2 only");
        var rule = level.getGameRules().getRule(SololevelingModGameRules.SOLO_LEVELING_JOB_CHANGE_LEVEL);
        int previous = rule.get();
        var fixture = TestHunters.unawakened(h);
        class Owner implements GameTestListener {
            boolean closed;
            UUID attempt;
            int entered;
            final java.util.Set<net.minecraft.world.entity.Mob> observed =
                    java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
            UUID failed;
            long failedAt;
            int samples;
            void close() {
                if (closed) return;
                closed = true;
                try { fixture.close(); } finally { rule.set(previous, server); }
            }
            @Override public void testStructureLoaded(GameTestInfo test) {}
            @Override public void testPassed(GameTestInfo test, GameTestRunner runner) { close(); }
            @Override public void testFailed(GameTestInfo test, GameTestRunner runner) { close(); }
            @Override public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) { close(); }
        }
        Owner owner = new Owner();
        h.testInfo.addListener(owner);
        rule.set(threshold, server);
        fixture.observeNativePresences();
        var p = fixture.player;
        p.setGameMode(GameType.SURVIVAL);
        GameType.SURVIVAL.updatePlayerAbilities(p.getAbilities());
        p.onUpdateAbilities();
        h.assertTrue(HunterClassRegistry.assign(p,HunterClassRegistry.FIGHTER), "Ordinary native Fighter");
        var role = HunterClassAccess.role(p);
        var state = fixture.state();
        state.Player = true;
        state.Level = state.prevLevel = threshold - 1;
        state.Strength = 10; state.Speed = 20; state.perception = 30;
        state.Vitality = 40; state.Intelligence = 50; state.Durability = 60;
        state.SkillPoints = 7;
        state.Xp = UncappedProgressionRules.requiredBetween(threshold-1,threshold).doubleValue() + .25;
        h.assertTrue(role.isPresent() && !JobChangeQuestManager.isUnlocked(p) && !JobChangeQuestManager.isVisible(p)
                && JobChangeQuestManager.activeAttemptId(p) == null, "No early first Job");
        int start = p.tickCount;
        fixture.enableNativeConnectionTicking();
        h.onEachTick(() -> {
            if (owner.closed) return;
            fixture.acknowledgeNativeTeleports();
            fixture.acknowledgeNativeKeepAlives();
            int ticks = p.tickCount - start;
            if (encounter && owner.attempt != null) {
                h.assertTrue(fixture.ownsNativeConnectionTicking() && server.getPlayerList().getPlayer(p.getUUID()) == p,
                        "Original connected Hunter during the native dungeon attempt");
                if (p.isAlive()) {
                    h.assertTrue(owner.attempt.equals(JobChangeQuestManager.activeAttemptId(p))
                            && !JobChangeQuestManager.isSelectionPending(p) && !JobChangeQuestManager.isFinished(p),
                            "Surviving failed-attempt control cannot earn a Job");
                    if ((ticks-owner.entered)%5 == 1) {
                        var nearby = p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
                                p.getBoundingBox().inflate(48), m -> m.isAlive() && !m.isNoAi()
                                        && JobChangeQuestManager.matchesActiveAttempt(p, m));
                        owner.observed.addAll(nearby);
                        h.assertTrue(owner.observed.size() <= 128, "Bounded original attempt bodies");
                    }
                    if ((ticks-owner.entered)%200 == 0)
                        System.out.println("HG_JOB_EXPOSURE ticks=" + (ticks-owner.entered) + " bodies="
                                + owner.observed.size() + " hp=" + p.getHealth() + " world=" + p.level().dimension().location());
                    return;
                }
                var lethal = p.getLastDamageSource();
                var attacker = lethal == null ? null : lethal.getEntity();
                var remaining = JobChangeQuestManager.retryDelayTicks(p);
                h.assertTrue(attacker != null && owner.observed.contains(attacker) && p.isDeadOrDying()
                        && remaining > 0 && remaining <= 200 && JobChangeQuestManager.activeAttemptId(p) == null
                        && !JobChangeQuestManager.isAttemptActive(server, owner.attempt),
                        "Death must come from a previously seen original attempt mob and revoke the attempt. Source="
                                + lethal + " bodies=" + owner.observed.size() + " retry=" + remaining);
                var replacement = fixture.respawnTickedForLogout();
                var restored = replacement.getCapability(
                        net.solocraft.network.SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow();
                h.assertTrue(replacement != p && replacement.isAlive() && replacement.getUUID().equals(p.getUUID())
                        && replacement.serverLevel() == server.overworld() && replacement.gameMode.getGameModeForPlayer()==GameType.SURVIVAL
                        && restored.Player && restored.Level == threshold && restored.Xp == .25 && restored.SkillPoints == 10
                        && role.equals(HunterClassAccess.role(replacement)) && restored.JOB == 0 && restored.jobadvpoint == 0
                        && VesselRegistry.of(replacement).isEmpty() && !JobChangeQuestManager.isFinished(replacement)
                        && !JobChangeQuestManager.isSelectionPending(replacement) && JobChangeQuestManager.isUnlocked(replacement)
                        && JobChangeQuestManager.activeAttemptId(replacement) == null
                        && JobChangeQuestManager.retryDelayTicks(replacement) == remaining
                        && !JobChangeQuestManager.startDungeonRun(replacement)
                        && JobChangeQuestManager.activeAttemptId(replacement) == null,
                        "Same native bank and retry after ordinary respawn. Level=" + restored.Level + " XP=" + restored.Xp
                                + " points=" + restored.SkillPoints + " retry=" + JobChangeQuestManager.retryDelayTicks(replacement));
                System.out.println("HG_JOB_DEATH owner=" + replacement.getUUID() + " attempt=" + owner.attempt
                        + " attacker=" + attacker.getUUID() + " bodies=" + owner.observed.size()
                        + " elapsed=" + (ticks-owner.entered) + " retry=" + remaining);
                owner.close();
                h.succeed();
                return;
            }
            h.assertTrue(fixture.ownsNativeConnectionTicking() && p.isAlive() && server.getPlayerList().getPlayer(p.getUUID()) == p
                    && fixture.state() == state && state.Player && !HunterMana.isFree(p) && rule.get() == threshold
                    && role.equals(HunterClassAccess.role(p)) && VesselRegistry.of(p).isEmpty()
                    && state.JOB == 0 && state.jobadvpoint == 0 && !JobChangeQuestManager.isFinished(p)
                    && !JobChangeQuestManager.isSelectionPending(p), "One original Survival Fighter with no Job or Vessel");
            if (owner.failed == null) {
                if (ticks < 5) return;
                h.assertTrue(ticks <= 25 && state.Level == threshold && state.Xp == .25 && state.SkillPoints == 10
                        && JobChangeQuestManager.isUnlocked(p) && JobChangeQuestManager.isVisible(p),
                        "Automatic threshold=" + threshold + " ticks=" + ticks + " level=" + state.Level + " xp=" + state.Xp
                                + " points=" + state.SkillPoints + " quest=" + state.unlocked_quests);
                if (encounter) {
                    // Passive exposure only. No target assignment, artificial damage,
                    // inventory, destination, AI or player-stat changes after entry.
                    h.assertTrue(net.solocraft.procedures.JobChangeQuestEntryProcedure.execute(level,p),
                            "Enter with the same original procedure as the quest UI");
                    owner.attempt = JobChangeQuestManager.activeAttemptId(p);
                    owner.entered = ticks;
                    h.assertTrue(owner.attempt != null && JobChangeQuestManager.isAttemptActive(server,owner.attempt)
                            && JobChangeQuestManager.isDungeonActive(p), "Native attempt and active dungeon");
                    return;
                }
                h.assertTrue(JobChangeQuestManager.startDungeonRun(p), "Eligible original first attempt");
                owner.failed = JobChangeQuestManager.activeAttemptId(p);
                owner.failedAt = level.getGameTime();
                h.assertTrue(owner.failed != null && JobChangeQuestManager.isAttemptActive(server,owner.failed)
                        && JobChangeQuestManager.failActiveAttempt(p)
                        && JobChangeQuestManager.retryDelayTicks(p) == 200, "Native failure starts the full delay");
            }
            long elapsed = level.getGameTime() - owner.failedAt;
            int remaining = JobChangeQuestManager.retryDelayTicks(p);
            h.assertTrue(elapsed == owner.samples && remaining == 200 - elapsed
                    && JobChangeQuestManager.activeAttemptId(p) == null && !JobChangeQuestManager.isAttemptActive(server,owner.failed)
                    && state.Level == threshold && state.Xp == .25 && state.SkillPoints == 10,
                    "Owned bank and retry clock at " + elapsed + " ticks, remaining=" + remaining);
            if (remaining > 0) {
                if (remaining == 200 || remaining == 1)
                    h.assertTrue(!JobChangeQuestManager.startDungeonRun(p), "Retry denied with " + remaining + " ticks left");
                owner.samples++;
                return;
            }
            h.assertTrue(owner.samples == 200 && ticks >= 205 && JobChangeQuestManager.startDungeonRun(p),
                    "New native attempt only once the full lock elapsed");
            UUID next = JobChangeQuestManager.activeAttemptId(p);
            h.assertTrue(next != null && !next.equals(owner.failed) && JobChangeQuestManager.isAttemptActive(server,next)
                    && JobChangeQuestManager.failActiveAttempt(p) && !JobChangeQuestManager.isAttemptActive(server,next)
                    && JobChangeQuestManager.activeAttemptId(p) == null && JobChangeQuestManager.retryDelayTicks(p) == 200
                    && !JobChangeQuestManager.isFinished(p) && state.JOB == 0 && state.jobadvpoint == 0
                    && VesselRegistry.of(p).isEmpty(), "Failed retry cannot mint an advancement");
            System.out.println("HG_JOB_TICKS owner=" + p.getUUID() + " threshold=" + threshold + " samples=" + owner.samples
                    + " first=" + owner.failed + " second=" + next + " xp=" + state.Xp + " points=" + state.SkillPoints);
            owner.close();
            h.succeed();
        });
    }
}
