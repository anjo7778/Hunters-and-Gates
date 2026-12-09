package com.huntersandgates.test;

import com.huntersandgates.monarch.MonarchRules;
import com.huntersandgates.monarch.MonarchTechniques;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativeMonarchState.Waypoint;
import com.huntersandgates.society.NativePowerStorage;
import com.huntersandgates.society.NativeSocietyMonarchAccess;
import com.huntersandgates.society.SocietyPowerAccess;
import com.nexshey.huntersociety.combat.HunterCombatAIManager;
import com.nexshey.huntersociety.combat.HunterCombatMovementManager;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;

/** Two original paid casts, elapsed native deadlines, actual pursuit and the same saved endpoint. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyVoidRouteGameTests {
    @GameTest(template = "empty", batch = "huntersgates_monarch_void_native_travel", timeoutTicks = 460)
    public static void paidNativeVoidRouteWaitsItsOriginalCooldownAndFollowsFreshPursuit(GameTestHelper helper) {
        new Journey(helper).start();
    }

    private static final class Journey implements AutoCloseable {
        final GameTestHelper helper;
        final PowerPolicy original;
        final Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
        final Set<ChunkPos> forced = new HashSet<>();
        ManagedFamilyFixture fixture;
        SocietyHunterProfile profile;
        PowerCatalog.Ability ability;
        Vec3 endpoint, departure;
        List<Waypoint> recorded;
        long paidAt, readyAt, deadline, pursuitDeadline;
        boolean closed;

        Journey(GameTestHelper helper) {
            this.helper = helper;
            original = PowerPolicyServer.policy(helper.getLevel().getServer());
        }

        void start() {
            guard(() -> {
                var families = new LinkedHashMap<>(original.families());
                var rule = families.get("dimensional_manipulation");
                families.put("dimensional_manipulation", new PowerPolicy.FamilyRule(PowerPolicy.Availability.SHARED,
                        rule.rarity(), rule.playerWeight(), rule.npcWeight(), true, false,
                        new PowerPolicy.MasteryRule(PowerPolicy.MasteryMode.UNRESTRICTED, PowerMastery.TRANSCENDENT)));
                update(new PowerPolicy(families, original.playerPools(), original.npcPools(), original.npcMastery(),
                        original.playerStart(), new MonarchRules(MonarchRules.Mode.LEGACY, false, 0)));
                fixture = new ManagedFamilyFixture(helper, PowerFamily.fromId("dimensional_manipulation").orElseThrow());
                profile = (SocietyHunterProfile) fixture.profile;
                profile.hunterClass = "Fighter";
                profile.combatPersonality = "AGGRESSIVE";
                profile.combatStrategy = "PRESSURE";
                fixture.hunter.getEntityData().set(HunterEntity.DATA_HunterClass, "Fighter");
                ability = PowerCatalog.get().abilities().get(MonarchTechniques.VOID_ROUTE);
                helper.assertTrue(fixture.prepareForAbility(ability), "The actual saved Void Hunter earns its genuine identity and native claim");
                buildLane();
                // A stationary disposable actor keeps the observation lane stable; native target/intent owners remain active.
                fixture.hunter.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
                fixture.hunter.setDeltaMovement(Vec3.ZERO);
                fixture.hunter.setPos(endpoint);
                fixture.target.setPos(endpoint.add(0, 0, 6));
                fixture.target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);
                fixture.target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
                fixture.target.setHealth(1024);
                fixture.hunter.setTarget(fixture.target);
                helper.assertTrue(routes().isEmpty() && SocietyPowerAccess.validTarget(fixture.hunter, fixture.target),
                        "The native scenario starts with no invented endpoint and one actual permitted hostile");

                paidAt = helper.getLevel().getGameTime();
                paid("The first original native payment records the endpoint");
                recorded = List.copyOf(routes());
                helper.assertTrue(recorded.size() == 1 && point(recorded.getFirst()).distanceToSqr(endpoint) < .01
                                && recorded.getFirst().recordedTick() == paidAt,
                        "Exactly the actually visited, paid position is stored under the original native owner");
                readyAt = NativePowerStorage.state(fixture.hunter).orElseThrow().readyAt().get(ability.id());
                helper.assertTrue(readyAt >= paidAt + ability.cooldown(),
                        "The native route retains the full authored cooldown after payment");
                fixture.hunter.teleportTo(departure.x, departure.y, departure.z);
                fixture.target.teleportTo(endpoint.x, endpoint.y, endpoint.z + 2);
                fixture.hunter.setTarget(fixture.target);
                denied("An immediate second route cannot bypass its original native cooldown");
                deadline = helper.getLevel().getGameTime() + 360;
                later(1, this::awaitNativeDeadline);
            });
        }

        void buildLane() {
            var origin = helper.absolutePos(BlockPos.ZERO);
            var level = helper.getLevel();
            for (int x = 1; x <= 4; x++) for (int z = -13; z <= 10; z++) for (int y = 13; y <= 17; y++) {
                var position = origin.offset(x, y, z);
                var chunk = new ChunkPos(position);
                // Only disposable test setup loads the visited lane. Production travel must use already loaded space.
                level.getChunk(chunk.x, chunk.z);
                if (!level.getForcedChunks().contains(chunk.toLong())) { level.setChunkForced(chunk.x, chunk.z, true); forced.add(chunk); }
                blocks.put(position, level.getBlockState(position));
                level.setBlock(position, (y == 13 ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 3);
            }
            endpoint = new Vec3(origin.getX() + 2.5, origin.getY() + 14, origin.getZ() + 1.5);
            departure = endpoint.add(0, 0, -12);
        }

        void awaitNativeDeadline() {
            long now = helper.getLevel().getGameTime();
            helper.assertTrue(now < deadline, "The unmodified native route deadline becomes ready within the bounded wait");
            var state = NativePowerStorage.state(fixture.hunter).orElseThrow();
            if (!state.ready(ability.id(), fixture.hunter.getServer().overworld().getGameTime())
                    || fixture.hunter.getPersistentData().getLong(HunterCombatAIManager.TAG_GLOBAL_READY) > now) {
                later(1, this::awaitNativeDeadline);
                return;
            }
            helper.assertTrue(now >= readyAt && routes().equals(recorded),
                    "Actual native time elapses without cooldown rewrites or retrospective endpoint creation");
            fixture.hunter.teleportTo(departure.x, departure.y, departure.z);
            fixture.hunter.setDeltaMovement(Vec3.ZERO);
            fixture.target.teleportTo(endpoint.x, endpoint.y, endpoint.z + 2);
            fixture.hunter.setTarget(null);
            HunterCombatMovementManager.tick(fixture.hunter);
            helper.assertTrue(!SocietyPowerAccess.mayAdvance(fixture.hunter), "Losing the actual hostile removes native pursuit authorization");
            denied("An expired cooldown cannot authorize a route after its native pursuit loses the target");
            helper.assertTrue(fixture.reacquireTrialTarget(fixture.target), "The actual still-valid hostile can be reacquired without rewriting resources");
            HunterCombatMovementManager.begin(fixture.hunter);
            pursuitDeadline = now + 80;
            awaitFreshPursuit();
        }

        void awaitFreshPursuit() {
            helper.assertTrue(helper.getLevel().getGameTime() < pursuitDeadline,
                    "The original native Fighter decision must produce a fresh approach within the bounded observation window");
            helper.assertTrue(fixture.reacquireTrialTarget(fixture.target), "Only the native-valid original hostile remains the pursuit target");
            HunterCombatMovementManager.tick(fixture.hunter);
            if (!SocietyPowerAccess.mayAdvance(fixture.hunter)) { later(4, this::awaitFreshPursuit); return; }
            var tag = fixture.hunter.getPersistentData();
            String intent = tag.getString(HunterCombatMovementManager.TAG_INTENT);
            String targetId = tag.getString(HunterCombatMovementManager.TAG_TARGET_ID);
            helper.assertTrue(targetId.equals(fixture.target.getUUID().toString())
                            && (intent.equals(HunterCombatMovementManager.Intent.CHASE.name())
                            || intent.equals(HunterCombatMovementManager.Intent.ENGAGE.name())),
                    "The real native movement owner independently selects a current target-matching approach");
            double before = fixture.hunter.distanceToSqr(fixture.target);
            helper.assertTrue(fixture.hunter.position().distanceToSqr(endpoint) > 100
                            && endpoint.distanceToSqr(fixture.target.position()) + 4 < before,
                    "The saved twelve-block route offers an actual tactical approach to the hostile");
            paid("The second original native payment follows the fresh pursuit to the existing safe endpoint");
            helper.assertTrue(fixture.hunter.position().distanceToSqr(endpoint) < .01
                            && fixture.hunter.distanceToSqr(fixture.target) < before && routes().equals(recorded)
                            && tag.getString(HunterCombatMovementManager.TAG_INTENT).equals(intent)
                            && tag.getString(HunterCombatMovementManager.TAG_TARGET_ID).equals(targetId),
                    "Paid travel really moves the native Hunter closer, preserves its original route and does not replace the tactical owner");
            var loaded = SocietyHunterProfile.load(profile.save());
            helper.assertTrue(((NativeGrowthCarrier) (Object) loaded).hg$getMonarch().waypoints().equals(recorded),
                    "Original native profile persistence retains the same owned endpoint after actual travel");
            close();
            helper.succeed();
        }

        List<Waypoint> routes() { return NativeSocietyMonarchAccess.voidRoutes(fixture.hunter).orElseThrow().waypoints(); }
        Vec3 point(Waypoint point) { return new Vec3(point.x(), point.y(), point.z()); }
        void paid(String message) {
            int fatigue = fixture.fatigue();
            long casts = profile.combatSkillsUsed;
            helper.assertTrue(PowerEngine.castNpc(fixture.hunter, ability) && fixture.fatigue() > fatigue
                            && fixture.cooldown(ability.id()) && profile.combatSkillsUsed == casts + 1, message);
        }
        void denied(String message) {
            var position = fixture.hunter.position();
            var state = NativePowerStorage.state(fixture.hunter).orElseThrow();
            int fatigue = fixture.fatigue();
            long casts = profile.combatSkillsUsed;
            helper.assertTrue(!PowerEngine.castNpc(fixture.hunter, ability)
                            && fixture.hunter.position().equals(position) && fixture.fatigue() == fatigue
                            && profile.combatSkillsUsed == casts && NativePowerStorage.state(fixture.hunter).orElseThrow().equals(state)
                            && routes().equals(recorded), message);
        }
        void update(PowerPolicy policy) {
            var server = helper.getLevel().getServer();
            PowerPolicyServer.update(server, PowerPolicyServer.revision(server), policy);
            helper.assertTrue(PowerPolicyServer.policy(server).equals(policy), "The disposable route policy commits through the original world owner");
        }
        void later(int ticks, Runnable work) { helper.runAfterDelay(ticks, () -> { if (!closed) guard(work); }); }
        void guard(Runnable work) { try { work.run(); } catch (RuntimeException | Error failure) { close(); throw failure; } }
        @Override public void close() {
            if (closed) return;
            closed = true;
            try { if (fixture != null) fixture.close(); }
            finally {
                blocks.forEach((position, state) -> helper.getLevel().setBlock(position, state, 3));
                for (var chunk : forced) helper.getLevel().setChunkForced(chunk.x, chunk.z, false);
                update(original);
            }
        }
    }
}
