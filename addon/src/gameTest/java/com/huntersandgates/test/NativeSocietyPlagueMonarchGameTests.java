package com.huntersandgates.test;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.monarch.MonarchFields;
import com.huntersandgates.monarch.MonarchRules;
import com.huntersandgates.monarch.MonarchResearch;
import com.huntersandgates.monarch.MonarchTechniques;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.progression.FamilyProgress;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.SocietyPowerAccess;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Actual native poison, source-attributed damage and physical counterplay; no carrier-map access. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyPlagueMonarchGameTests {
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();

    @GameTest(template="empty",batch="huntersgates_plague_spread_geometry",timeoutTicks=40)
    public static void plagueSpreadContactKeepsItsThreeBlockAndSightLimits(GameTestHelper helper) {
        var origin=helper.spawn(EntityType.ZOMBIE,new BlockPos(2,3,2));
        var candidate=helper.spawn(EntityType.ZOMBIE,new BlockPos(5,3,2));
        origin.setNoAi(true);candidate.setNoAi(true);
        var wall=new LinkedHashMap<BlockPos,net.minecraft.world.level.block.state.BlockState>();
        try{
            helper.assertTrue(MonarchFields.withinPlagueSpreadReach(origin,candidate),"Actual three-block contact is inclusive");
            candidate.setPos(candidate.getX()+.01,candidate.getY(),candidate.getZ());
            helper.assertTrue(!MonarchFields.withinPlagueSpreadReach(origin,candidate),"Contact never expands past three blocks");
            candidate.setPos(origin.getX()+2,origin.getY(),origin.getZ());
            helper.assertTrue(!MonarchFields.withinPlagueSpreadReach(origin,origin),"A carrier cannot transmit to itself");
            for(int y=3;y<=5;y++){
                var at=helper.absolutePos(new BlockPos(3,y,2));wall.put(at,helper.getLevel().getBlockState(at));
                helper.getLevel().setBlockAndUpdate(at,net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            }
            helper.assertTrue(!MonarchFields.withinPlagueSpreadReach(origin,candidate),"A loaded wall still blocks contact");
        }finally{
            origin.discard();candidate.discard();wall.forEach((at,state)->helper.getLevel().setBlockAndUpdate(at,state));
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="huntersgates_monarch_brood_step",timeoutTicks=140)
    public static void paidBroodCrossesASupportedCarpetStepToItsActualTarget(GameTestHelper helper) {
        broodCrossesSupportedObstacle(helper,false);
    }

    @GameTest(template="empty",batch="huntersgates_monarch_brood_block_step",timeoutTicks=140)
    public static void paidBroodClimbsAnOrdinaryStepButRefusesATallWall(GameTestHelper helper) {
        broodCrossesSupportedObstacle(helper,true);
    }

    private static void broodCrossesSupportedObstacle(GameTestHelper helper,boolean fullBlock) {
        var fixture=new ManagedFamilyFixture(helper,PowerFamily.fromId("poison").orElseThrow());
        var blocks=new LinkedHashMap<BlockPos,net.minecraft.world.level.block.state.BlockState>();
        var origin=fixture.hunter.position();
        var bites=new ArrayList<Long>();
        boolean[] closed={false};
        Consumer<LivingDamageEvent.Post> observe=event->{
            if(event.getEntity()==fixture.target&&event.getSource().getEntity()==fixture.hunter&&event.getNewDamage()>0
                    &&StackWalker.getInstance().walk(frames->frames.anyMatch(frame->
                    frame.getClassName().equals(PowerRuntime.class.getName())&&frame.getMethodName().equals("tickSummons"))))
                bites.add(fixture.hunter.level().getGameTime());
        };
        Runnable close=()->{
            if(closed[0])return;closed[0]=true;
            NeoForge.EVENT_BUS.unregister(observe);fixture.close();
            blocks.forEach((pos,state)->helper.getLevel().setBlockAndUpdate(pos,state));
        };
        helper.testInfo.addListener(new net.minecraft.gametest.framework.GameTestListener() {
            public void testStructureLoaded(net.minecraft.gametest.framework.GameTestInfo info) {}
            public void testPassed(net.minecraft.gametest.framework.GameTestInfo info,net.minecraft.gametest.framework.GameTestRunner runner) { close.run(); }
            public void testFailed(net.minecraft.gametest.framework.GameTestInfo info,net.minecraft.gametest.framework.GameTestRunner runner) { close.run(); }
            public void testAddedForRerun(net.minecraft.gametest.framework.GameTestInfo old,net.minecraft.gametest.framework.GameTestInfo next,net.minecraft.gametest.framework.GameTestRunner runner) { close.run(); }
        });
        for(int x=-2;x<=7;x++)for(int z=0;z<=12;z++){
            var pos=helper.absolutePos(new BlockPos(x,1,z));blocks.put(pos,helper.getLevel().getBlockState(pos));
            helper.getLevel().setBlockAndUpdate(pos,net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            // The one-cell empty template does not clear this longer chase
            // footprint. Retain and restore its real headroom as part of this
            // bounded controlled scene, so an unrelated wall is not the test.
            for(int y=2;y<=6;y++){
                var air=helper.absolutePos(new BlockPos(x,y,z));blocks.put(air,helper.getLevel().getBlockState(air));
                helper.getLevel().setBlockAndUpdate(air,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            }
        }
        for(int x=-2;x<=7;x++){
            var pos=helper.absolutePos(new BlockPos(x,2,4));blocks.putIfAbsent(pos,helper.getLevel().getBlockState(pos));
            helper.getLevel().setBlockAndUpdate(pos,(fullBlock?net.minecraft.world.level.block.Blocks.STONE:
                    net.minecraft.world.level.block.Blocks.WHITE_CARPET).defaultBlockState());
        }
        fixture.target.setPos(origin.add(0,0,8));
        fixture.target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(4096);fixture.target.setHealth(4096);
        fixture.target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        var ability=PowerCatalog.get().abilities().get(MonarchTechniques.PLAGUE_BROOD);
        helper.assertTrue(fixture.prepareForAbility(ability),"The original NPC qualifies for the real carpet scene: "+fixture.diagnostic(ability.id()));
        fixture.hunter.setYRot(0);fixture.hunter.setXRot(0);
        helper.assertTrue(PowerEngine.castNpc(fixture.hunter,ability),
                "The original native transaction pays for organisms before the supported carpet barrier: "+fixture.diagnostic(ability.id()));
        var bodies=PowerRuntime.liveOwnedSummons(fixture.hunter);
        helper.assertTrue(!bodies.isEmpty(),"The source admitted at least one real organism");
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,LivingDamageEvent.Post.class,observe);
        Vec3[] chase={origin.add(0,0,8)};long started=helper.getLevel().getGameTime();
        long[] wallAt={-1};int[] beforeWall={0};
        helper.onEachTick(()->{
            if(closed[0])return;
            fixture.hunter.setPos(origin);fixture.hunter.setDeltaMovement(Vec3.ZERO);
            fixture.target.setPos(chase[0]);fixture.target.setDeltaMovement(Vec3.ZERO);
            long now=helper.getLevel().getGameTime();
            if(wallAt[0]<0&&now-started>=90){
                helper.assertTrue(!bites.isEmpty()&&bodies.stream().allMatch(body->body.isAlive()&&body.getZ()>origin.z+4),
                        "The original paid organisms cross the real low step and land actual native damage: bites="+bites
                                +" positions="+bodies.stream().map(LivingEntity::position).toList());
                for(int x=-2;x<=7;x++)for(int y=2;y<=3;y++){
                    var pos=helper.absolutePos(new BlockPos(x,y,5));blocks.putIfAbsent(pos,helper.getLevel().getBlockState(pos));
                    helper.getLevel().setBlockAndUpdate(pos,net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
                }
                beforeWall[0]=bites.size();wallAt[0]=now;chase[0]=origin.add(0,0,1);
                fixture.target.setPos(chase[0]);
            }else if(wallAt[0]>=0&&now-wallAt[0]>=35){
                helper.assertTrue(bites.size()==beforeWall[0]&&bodies.stream().allMatch(body->body.getZ()>origin.z+4),
                        "Native collision and sight still stop the original organisms at a two-block wall; there is no teleport or noclip");
                close.run();helper.succeed();
            }
        });
    }

    @GameTest(template = "empty", batch = "huntersgates_monarch_brood_readiness", timeoutTicks = 80)
    public static void paidNpcBroodWaitsForTheActualNativeHurtWindow(GameTestHelper helper) {
        var fixture=new ManagedFamilyFixture(helper,PowerFamily.fromId("poison").orElseThrow());
        boolean[] closed={false};
        Runnable close=()->{if(!closed[0]){closed[0]=true;fixture.close();}};
        helper.testInfo.addListener(new net.minecraft.gametest.framework.GameTestListener() {
            public void testStructureLoaded(net.minecraft.gametest.framework.GameTestInfo info) {}
            public void testPassed(net.minecraft.gametest.framework.GameTestInfo info,net.minecraft.gametest.framework.GameTestRunner runner) { close.run(); }
            public void testFailed(net.minecraft.gametest.framework.GameTestInfo info,net.minecraft.gametest.framework.GameTestRunner runner) { close.run(); }
            public void testAddedForRerun(net.minecraft.gametest.framework.GameTestInfo old,net.minecraft.gametest.framework.GameTestInfo next,net.minecraft.gametest.framework.GameTestRunner runner) { close.run(); }
        });
        var ability=PowerCatalog.get().abilities().get(MonarchTechniques.PLAGUE_BROOD);
        helper.assertTrue(fixture.prepareForAbility(ability),"The original NPC qualifies before any hurt-window observation");
        fixture.target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(4096);fixture.target.setHealth(4096);
        helper.assertTrue(fixture.target.hurt(fixture.target.damageSources().generic(),100)
                        &&fixture.target.invulnerableTime>10,
                "A real native incoming hit opens the unchanged damage-immunity window");
        int fatigue=fixture.fatigue();
        helper.assertTrue(!PowerEngine.castNpc(fixture.hunter,ability)&&fixture.fatigue()==fatigue
                        &&!fixture.cooldown(ability.id())&&PowerRuntime.liveOwnedSummons(fixture.hunter).isEmpty(),
                "The premature NPC deployment spends no fatigue, cooldown or organism");
        helper.onEachTick(()->{
            if(closed[0]||fixture.target.invulnerableTime>10)return;
            helper.assertTrue(fixture.prepareForAbility(ability)&&PowerEngine.castNpc(fixture.hunter,ability)
                            &&fixture.fatigue()>fatigue&&!PowerRuntime.liveOwnedSummons(fixture.hunter).isEmpty(),
                    "The original native window expires by ordinary ticks, then a real paid deployment succeeds");
            close.run();helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "huntersgates_monarch_brood_cadence", timeoutTicks = 100)
    public static void paidBroodBitesOnFirstReachAndRetainsItsFullAttackInterval(GameTestHelper helper) {
        var fixture = new ManagedFamilyFixture(helper, PowerFamily.fromId("poison").orElseThrow());
        var blocks=new LinkedHashMap<BlockPos,net.minecraft.world.level.block.state.BlockState>();
        // The one-cell template does not own the rear admission poses. Supply
        // and restore a bounded physical scene for this later-contact control.
        for(int x=0;x<=5;x++)for(int z=-2;z<=7;z++)for(int y=1;y<=5;y++){
            var at=helper.absolutePos(new BlockPos(x,y,z));blocks.put(at,helper.getLevel().getBlockState(at));
            helper.getLevel().setBlockAndUpdate(at,(y==1?net.minecraft.world.level.block.Blocks.STONE:
                    net.minecraft.world.level.block.Blocks.AIR).defaultBlockState());
        }
        class Cadence implements AutoCloseable {
            final List<Long> attempts = new ArrayList<>();
            final Vec3 origin = fixture.hunter.position();
            long castAt = -1;
            LivingEntity body;
            boolean closed;
            int refusedCasts;
            final Consumer<LivingDamageEvent.Post> hits = event -> {
                if (event.getEntity() == fixture.target && event.getSource().getEntity() == fixture.hunter
                        &&event.getNewDamage()>0
                        && StackWalker.getInstance().walk(frames -> frames.anyMatch(frame ->
                        frame.getClassName().equals(PowerRuntime.class.getName()) && frame.getMethodName().equals("tickSummons"))))
                    attempts.add(fixture.hunter.level().getGameTime());
            };
            void tick() {
                if (closed) return;
                long now = fixture.hunter.level().getGameTime();
                fixture.hunter.setPos(origin);
                fixture.hunter.setDeltaMovement(Vec3.ZERO);
                fixture.target.setPos(origin.add(0,0,4));
                fixture.target.setDeltaMovement(Vec3.ZERO);
                fixture.target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(4096);
                fixture.target.setHealth(fixture.target.getMaxHealth());
                if (castAt < 0) {
                    if (now % 20 == 0) return;
                    var ability = PowerCatalog.get().abilities().get(MonarchTechniques.PLAGUE_BROOD);
                    helper.assertTrue(fixture.prepareForAbility(ability),"The original native actor qualifies for the cadence scene");
                    // This case isolates one body's first later reach. Face
                    // away so admission poses cannot already touch the enemy.
                    fixture.hunter.setYRot(180);fixture.hunter.setXRot(0);
                    // Native basic attacks can still own a stronger recent
                    // hurt window. Wait within the finite test instead of
                    // clearing that immunity or demanding a cast this tick.
                    if(!PowerEngine.castNpc(fixture.hunter,ability)){
                        if(refusedCasts++<8)LOGGER.info("HG_MONARCH_BROOD_CADENCE_WAIT tick={} immunity={} native_ready={} actual_look={} state={}",
                                now,fixture.target.invulnerableTime,fixture.hunter.getPersistentData().getLong(
                                        com.nexshey.huntersociety.combat.HunterCombatAIManager.TAG_GLOBAL_READY),
                                fixture.hunter.getLookAngle(),fixture.diagnostic(ability.id()));
                        return;
                    }
                    var bodies = PowerRuntime.liveOwnedSummons(fixture.hunter);
                    helper.assertTrue(!bodies.isEmpty(), "A paid original organism was admitted");
                    body = bodies.getFirst();
                    // Isolate one original paid body's cadence; no replacement
                    // body, free cast, resource refill or damage is supplied.
                    bodies.stream().skip(1).forEach(net.minecraft.world.entity.Entity::discard);
                    castAt = now;
                }
                fixture.target.setPos(origin.add(0,0,4));
                body.setPos(fixture.target.position().add(1,0,0));
                body.setDeltaMovement(Vec3.ZERO);
                if (now > castAt + 3) helper.assertTrue(!attempts.isEmpty() && attempts.getFirst() <= castAt + 2
                                && attempts.getFirst() % 20 != 0,
                        "The paid organism bites on first valid reach instead of waiting for the global pulse: " + attempts);
                if (attempts.size() >= 3) {
                    helper.assertTrue(attempts.get(1)-attempts.get(0)>=20 && attempts.get(2)-attempts.get(1)>=20,
                            "Accepted native bites retain the full twenty-tick minimum, including real counterplay delays: " + attempts);
                    PowerRuntime.clear(fixture.hunter);
                    helper.assertTrue(!PowerRuntime.isLiveOwnedSummon(body) && body.isRemoved(),
                            "Retiring the original paid source still removes its organism");
                    close(); helper.succeed();
                }
            }
            public void close() { if (!closed) { closed=true; NeoForge.EVENT_BUS.unregister(hits); fixture.close();
                blocks.forEach((at,state)->helper.getLevel().setBlockAndUpdate(at,state)); } }
        }
        var cadence = new Cadence();
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,
                LivingDamageEvent.Post.class,cadence.hits);
        helper.testInfo.addListener(new net.minecraft.gametest.framework.GameTestListener() {
            public void testStructureLoaded(net.minecraft.gametest.framework.GameTestInfo info) {}
            public void testPassed(net.minecraft.gametest.framework.GameTestInfo info,net.minecraft.gametest.framework.GameTestRunner runner) { cadence.close(); }
            public void testFailed(net.minecraft.gametest.framework.GameTestInfo info,net.minecraft.gametest.framework.GameTestRunner runner) { cadence.close(); }
            public void testAddedForRerun(net.minecraft.gametest.framework.GameTestInfo old,net.minecraft.gametest.framework.GameTestInfo next,net.minecraft.gametest.framework.GameTestRunner runner) { cadence.close(); }
        });
        helper.onEachTick(cadence::tick);
    }

    @GameTest(template = "formation_arena", batch = "huntersgates_monarch_plague_focus", timeoutTicks = 120)
    public static void paidPlagueSeedsTheNativeTargetBeforeCloserEligibleEnemies(GameTestHelper helper) {
        new Plague(helper, Counter.FOCUSED_SEED).start();
    }

    @GameTest(template = "formation_arena", batch = "huntersgates_monarch_plague_chain", timeoutTicks = 220)
    public static void paidPlagueNeedsAnEligibleSeedAndSpreadsThroughLaterGenerations(GameTestHelper helper) {
        new Plague(helper, Counter.NONE).start();
    }
    @GameTest(template = "formation_arena", batch = "huntersgates_monarch_plague_cleanse", timeoutTicks = 220)
    public static void nativeCleanseBreaksPlagueBeforeItsNextPulse(GameTestHelper helper) {
        new Plague(helper, Counter.CLEANSE).start();
    }
    @GameTest(template = "formation_arena", batch = "huntersgates_monarch_plague_heat_exit", timeoutTicks = 220)
    public static void briefHeatAndExitBreakBothCarriersBeforeTheirNextPulse(GameTestHelper helper) {
        new Plague(helper, Counter.HEAT_AND_EXIT).start();
    }
    @GameTest(template = "formation_arena", batch = "huntersgates_monarch_plague_recovery_locked", timeoutTicks = 260)
    public static void paidPlagueEarnsRecoveryEvidenceButCannotReseedBeforeLearning(GameTestHelper helper) {
        new Plague(helper, Counter.RECOVERY_LOCKED).start();
    }
    @GameTest(template = "formation_arena", batch = "huntersgates_monarch_plague_recovery_learned", timeoutTicks = 260)
    public static void learnedRecoveryReseedsOneFreshCarrierAfterExtinction(GameTestHelper helper) {
        new Plague(helper, Counter.RECOVERY_LEARNED).start();
    }
    private enum Counter { NONE, CLEANSE, HEAT_AND_EXIT, RECOVERY_LOCKED, RECOVERY_LEARNED, FOCUSED_SEED }

    private static final class Plague implements AutoCloseable {
        private static final ResourceKey<DamageType> NATIVE_MAGIC = ResourceKey.create(Registries.DAMAGE_TYPE,
                ResourceLocation.fromNamespaceAndPath("sololeveling", "mage"));
        private record PoisonGrant(LivingEntity target, long tick, MobEffectInstance effect) {}

        final GameTestHelper helper;
        final Counter counter;
        final PowerPolicy original;
        final List<LivingEntity> entities = new ArrayList<>();
        final List<LivingEntity> candidates = new ArrayList<>();
        final Set<ChunkPos> forced = new HashSet<>();
        final Map<UUID, List<Long>> magicDamage = new HashMap<>();
        final Map<UUID, Long> infections = new LinkedHashMap<>();
        final List<PoisonGrant> pendingGrants = new ArrayList<>();
        final List<NativeCastCommits.Receipt> payments = new ArrayList<>();
        final Set<Long> passiveExposurePulses = new HashSet<>();
        final ArrayDeque<String> trace = new ArrayDeque<>();
        final Consumer<LivingDamageEvent.Post> damageObserver = this::hit;
        final Consumer<MobEffectEvent.Added> poisonObserver = this::poisonAdded;
        ManagedFamilyFixture fixture;
        NativeCastCommits.Subscription paymentObserver;
        LivingEntity seed, second, third, ally, foreignCarrier, recovered;
        long recoveryTick = -1;
        int oldMagicCount;
        boolean freshReleased, recoveredCleansed;
        long castTick, deadline, nativeSkillsBefore, seedTick = -1, secondTick = -1;
        int initiallyEligible, outsideTicks, burningTicks;
        boolean listening, cleanseApplied, heatStarted, heatReturned, closed;

        Plague(GameTestHelper helper, Counter counter) {
            this.helper = helper;
            this.counter = counter;
            original = PowerPolicyServer.policy(helper.getLevel().getServer());
        }

        void start() {
            guard(() -> {
                var families = new LinkedHashMap<>(original.families());
                var family = families.get("poison");
                families.put("poison", new PowerPolicy.FamilyRule(PowerPolicy.Availability.SHARED, family.rarity(), family.playerWeight(), family.npcWeight(),
                        true, false, new PowerPolicy.MasteryRule(PowerPolicy.MasteryMode.UNRESTRICTED, PowerMastery.TRANSCENDENT)));
                update(new PowerPolicy(families, original.playerPools(), original.npcPools(), original.npcMastery(), original.playerStart(),
                        new MonarchRules(MonarchRules.Mode.LEGACY, false, 0)));
                fixture = new ManagedFamilyFixture(helper, PowerFamily.fromId("poison").orElseThrow());
                var ability = PowerCatalog.get().abilities().get(MonarchTechniques.PLAGUE_DOMAIN);
                helper.assertTrue(fixture.prepareForAbility(ability), "The real saved Hunter qualifies its genuine Plague identity and native claim");
                if (counter == Counter.NONE || recoveryCase()) {
                    update(PowerPolicyServer.policy(helper.getLevel().getServer())
                            .withMonarchs(new MonarchRules(MonarchRules.Mode.LIVING_WORLD, false, 0)));
                    helper.assertTrue(MonarchResearch.mayEarn(fixture.hunter, "plague"),
                            "The genuine native Plague identity can earn research through the active original world owner");
                }
                if (recoveryCase()) supplyRecoveryPrerequisites();
                prepareArena();
                paymentObserver = NativeCastCommits.observe(fixture.hunter, 200, payments::add).orElseThrow();
                if (counter == Counter.NONE) {
                    int fatigue = fixture.fatigue();
                    helper.assertTrue(!PowerEngine.castNpc(fixture.hunter, ability) && fixture.fatigue() == fatigue
                                    && PowerRuntime.activeCount(fixture.hunter) == 0 && payments.isEmpty(),
                            "An undead-only native encounter offers no eligible infection seed and cannot charge for an inert Plague field");
                    var foreign = spawn(EntityType.PILLAGER, fixture.hunter.position().add(0, 0, 4.8));
                    foreign.addEffect(new MobEffectInstance(MobEffects.POISON, 200), fixture.target);
                    fixture.hunter.setTarget(foreign);
                    helper.assertTrue(!PowerEngine.castNpc(fixture.hunter, ability) && fixture.fatigue() == fatigue
                                    && foreign.hasEffect(MobEffects.POISON) && payments.isEmpty(),
                            "Another source's real poison cannot substitute for the paid sovereign field's own initial infection");
                    foreign.discard();
                }
                for (double x : new double[]{-2.6, 0, 2.6}) candidates.add(spawn(EntityType.PILLAGER, fixture.hunter.position().add(x, 0, 4.8)));
                ally = spawn(EntityType.SHEEP, fixture.hunter.position().add(0, 0, 2));
                if (counter == Counter.HEAT_AND_EXIT) {
                    foreignCarrier = candidates.get(2);
                    foreignCarrier.addEffect(new MobEffectInstance(MobEffects.POISON, 200), fixture.target);
                }
                layout();
                initiallyEligible = (int) candidates.stream().filter(MonarchFields::infectable)
                        .filter(target -> NativeHunterAccess.isValidTarget(fixture.hunter, target)
                                && fixture.hunter.distanceToSqr(target) <= 49 && PowerCombat.hasLoadedLineOfSight(fixture.hunter, target)).count();
                helper.assertTrue(initiallyEligible >= 2,
                        "Multiple real eligible hostiles contest the initial one-seed admission; this is not a single-target cap test" + brief());
                fixture.hunter.setTarget(candidates.getFirst());
                NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class, damageObserver);
                NeoForge.EVENT_BUS.addListener(MobEffectEvent.Added.class, poisonObserver);
                listening = true;
                int fatigue = fixture.fatigue();
                nativeSkillsBefore = profile().combatSkillsUsed;
                castTick = now();
                helper.assertTrue(PowerEngine.castNpc(fixture.hunter, ability) && fixture.fatigue() > fatigue && fixture.cooldown(ability.id())
                                && payments.size() == 1 && payments.getFirst().ability() == ability
                                && payments.getFirst().paymentKind() == NativeCastCommits.PaymentKind.MANAGED_FATIGUE
                                && payments.getFirst().paidAmount() == fixture.fatigue() - fatigue
                                && payments.getFirst().holder().equals(PowerHolder.nativeHunter(profile().hunterId))
                                && profile().combatSkillsUsed == nativeSkillsBefore + 1,
                        "One exact native fatigue payment starts the genuine owned Plague field" + brief());
                if (recoveryCase()) helper.assertTrue(PowerRuntime.hasPaidMonarchOutcomeSource(fixture.hunter, ability.id()),
                        "The actual original Plague payment registers the exact live source for later research and recovery");
                deadline = castTick + (recoveryCase() ? 210 : 175);
                trace("paid field; initial eligible=" + initiallyEligible);
                // One observer is registered up front. Transitions use recorded infection times,
                // never newly inserted callbacks or an assumed cast-relative pulse phase.
                helper.onEachTick(() -> { if (!closed) guard(this::observe); });
            });
        }

        boolean recoveryCase() {
            return counter == Counter.RECOVERY_LOCKED || counter == Counter.RECOVERY_LEARNED;
        }

        void supplyRecoveryPrerequisites() {
            var portfolio = PowerProgression.get(fixture.hunter).orElseThrow();
            var progress = portfolio.families().get("poison");
            var completed = new HashSet<>(progress.completed());
            helper.assertTrue(!completed.contains(MonarchResearch.PLAGUE_RECOVERY),
                    "A fresh qualified test sovereign has no learned Recovery certificate");
            completed.add(MonarchResearch.PLAGUE_SYMBIOSIS);
            completed.add(MonarchResearch.PLAGUE_ORGANISMS);
            if (counter == Counter.RECOVERY_LEARNED) completed.add(MonarchResearch.PLAGUE_RECOVERY);
            helper.assertTrue(SocietyPowerAccess.updatePortfolio(fixture.hunter, portfolio.revision(), portfolio.progress("poison",
                    new FamilyProgress(progress.earned(), completed, progress.evidence(), progress.legacyAbilities(), progress.lastOutcomeTick()))),
                    "Explicit synthetic prerequisite setup isolates the actual native paid research or learned benefit; not a natural earning playthrough");
            helper.assertTrue(MonarchResearch.has(fixture.hunter, MonarchResearch.PLAGUE_RECOVERY)
                            == (counter == Counter.RECOVERY_LEARNED),
                    "Only the learned fixture has the actual recovery privilege");
        }

        void prepareArena() {
            var origin = helper.absoluteVec(new Vec3(16, 2, 10));
            move(fixture.hunter, origin, "initial native caster");
            fixture.hunter.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            fixture.hunter.setDeltaMovement(Vec3.ZERO);
            move(fixture.target, origin.add(0, 0, 6), "actual undead negative control");
            var profile = profile();
            profile.presenceX = origin.x; profile.presenceY = origin.y; profile.presenceZ = origin.z;
            var nativeFixture = (NativeSocietyCombatGameTests.Fixture) fixture.nativeFixture;
            nativeFixture.observer().player.connection.teleport(origin.x, origin.y, origin.z - 3, 0, 0);
            helper.assertTrue(!fixture.hunter.isNoAi() && NativeHunterAccess.isValidTarget(fixture.hunter, fixture.target)
                            && PowerCombat.hasLoadedLineOfSight(fixture.hunter, fixture.target),
                    "The native caster keeps its original active AI and a real visible undead opponent in the reserved arena");
        }

        <T extends LivingEntity> T spawn(EntityType<T> type, Vec3 at) {
            T entity = type.create(helper.getLevel());
            helper.assertTrue(entity != null, "A genuine native encounter entity can be created");
            entity.setPos(at);
            entity.setNoGravity(true);
            if (entity instanceof net.minecraft.world.entity.Mob mob) mob.setNoAi(true);
            entity.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);
            entity.getAttribute(Attributes.ARMOR).setBaseValue(0);
            entity.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            entity.setHealth(1024);
            force(at);
            helper.assertTrue(helper.getLevel().addFreshEntity(entity), "The actual encounter entity enters the loaded native level");
            entities.add(entity);
            return entity;
        }

        void force(Vec3 at) {
            var chunk = new ChunkPos(BlockPos.containing(at));
            if (!helper.getLevel().getForcedChunks().contains(chunk.toLong())) {
                helper.getLevel().setChunkForced(chunk.x, chunk.z, true); forced.add(chunk);
            }
        }

        void move(LivingEntity body, Vec3 at, String phase) {
            var box = body.getBoundingBox().move(at.subtract(body.position()));
            var bounds = helper.getBounds();
            helper.assertTrue(bounds.contains(box.minX + .001, box.minY + .001, box.minZ + .001)
                            && bounds.contains(box.maxX - .001, box.maxY - .001, box.maxZ - .001),
                    "Every complete Plague encounter body stays inside the reserved arena: " + phase + " destination=" + at + brief());
            force(at);
            body.teleportTo(at.x, at.y, at.z);
        }

        void layout() {
            // Only controlled opponents and the passive control are posed. Native caster AI,
            // impulses, health, invulnerability frames, fatigue and cooldowns remain untouched.
            var origin = fixture.hunter.position();
            if (seed == null) {
                for (int i = 0; i < candidates.size(); i++) move(candidates.get(i), origin.add((i - 1) * 2.6, 0, 4.8), "initial eligible hostile");
            } else {
                move(seed, origin.add(-2.6, 0, 4.8), "observed seed endpoint");
                move(second, origin.add(0, 0, heatStarted && !heatReturned ? 12 : 4.8), "second carrier");
                move(third, origin.add(heatStarted ? -1.3 : 2.6, 0, 4.8), "later-generation hostile");
            }
            if (ally != null) move(ally, origin.add(0, 0, 2), "passive in-field control");
            for (var body : entities) if (body.isAlive() && !body.isRemoved()) {
                helper.assertTrue(PowerCombat.isLoadedAndUnobstructed(helper.getLevel(), body, body.getBoundingBox()),
                        "The actual Plague scene has clear whole-body collision after its controlled placement: " + label(body) + brief());
            }
            for (var target : candidates) {
                boolean outside = target == second && heatStarted && !heatReturned;
                helper.assertTrue(NativeHunterAccess.isValidTarget(fixture.hunter, target)
                                && PowerCombat.hasLoadedLineOfSight(fixture.hunter, target)
                                && (outside ? fixture.hunter.distanceToSqr(target) > 49 : fixture.hunter.distanceToSqr(target) <= 49),
                        "Every actual hostile retains the intended live field range and sight: " + label(target) + brief());
            }
            if (seed != null && !(heatStarted && !heatReturned)) {
                helper.assertTrue(seed.distanceToSqr(second) < 9 && second.distanceToSqr(third) < 9
                                && (heatStarted ? seed.distanceToSqr(third) < 9 : seed.distanceToSqr(third) > 9)
                                && PowerCombat.hasLoadedLineOfSight(seed, second) && PowerCombat.hasLoadedLineOfSight(second, third),
                        "The real controlled positions form the required chain or counterplay overlap without a direct endpoint shortcut" + brief());
            }
        }

        void hit(LivingDamageEvent.Post event) {
            if (closed || fixture == null || event.getNewDamage() <= 0) return;
            var victim = event.getEntity();
            if (victim == ally) trace("passive damage=" + event.getNewDamage() + " type=" + damageType(event) + " source=" + event.getSource().getEntity());
            if (event.getSource().getEntity() != fixture.hunter || !candidates.contains(victim)) return;
            trace("hit " + label(victim) + " type=" + damageType(event) + " amount=" + event.getNewDamage() + " iframe=" + victim.invulnerableTime);
            if (!event.getSource().is(NATIVE_MAGIC)) return;
            magicDamage.computeIfAbsent(victim.getUUID(), ignored -> new ArrayList<>()).add(now());
            if (ally != null && ally.isAlive() && fixture.hunter.distanceToSqr(ally) <= 49
                    && PowerCombat.hasLoadedLineOfSight(fixture.hunter, ally) && !NativeHunterAccess.isValidTarget(fixture.hunter, ally)) {
                passiveExposurePulses.add(now());
            }
        }

        String damageType(LivingDamageEvent.Post event) {
            return event.getSource().typeHolder().unwrapKey().map(key -> key.location().toString()).orElse("unregistered");
        }

        void poisonAdded(MobEffectEvent.Added event) {
            if (closed || fixture == null || !event.getEffectInstance().getEffect().equals(MobEffects.POISON)) return;
            if (event.getEntity() == ally) trace("passive poison source=" + event.getEffectSource());
            if (event.getEffectSource() != fixture.hunter || !candidates.contains(event.getEntity())) return;
            trace("poison Added " + label(event.getEntity()) + " replaced=" + (event.getOldEffectInstance() != null));
            if (event.getOldEffectInstance() == null) pendingGrants.add(new PoisonGrant(event.getEntity(), now(), event.getEffectInstance()));
        }

        void confirmInfections() {
            for (var grant : List.copyOf(pendingGrants)) {
                helper.assertTrue(magicDamage.getOrDefault(grant.target().getUUID(), List.of()).contains(grant.tick())
                                && grant.tick() >= castTick && grant.tick() % 20 == 0
                                && grant.target().getEffect(MobEffects.POISON) == grant.effect()
                                && payments.size() == 1 && sourceActive(),
                        "A sovereign infection requires its real same-tick mage hit, caster-sourced poison instance and original paid live field" + brief());
                helper.assertTrue(infections.putIfAbsent(grant.target().getUUID(), grant.tick()) == null,
                        "Counterplay cannot silently manufacture a second infection of an already observed carrier" + brief());
                trace("confirmed infection " + label(grant.target()) + " original tick=" + grant.tick());
            }
            pendingGrants.clear();
        }

        void observe() {
            helper.assertTrue(now() < deadline, "Paid Plague did not complete the bounded observed generations and counterplay" + brief());
            confirmInfections();
            if (seed == null && !infections.isEmpty()) {
                seedTick = infections.values().stream().mapToLong(Long::longValue).min().orElseThrow();
                helper.assertTrue(infections.values().stream().filter(tick -> tick == seedTick).count() == 1
                                && infections.size() == 1 && now() - seedTick <= 2,
                        "The first actually observed source infection admits exactly one of the multiple eligible hostiles on its own pulse" + brief());
                seed = candidates.stream().filter(target -> infections.containsKey(target.getUUID())).findFirst().orElseThrow();
                if (counter == Counter.FOCUSED_SEED) {
                    helper.assertTrue(seed == candidates.getFirst(),
                            "The real paid field infects its selected native enemy before a closer eligible enemy" + brief());
                    finish(); return;
                }
                var remaining = candidates.stream().filter(target -> target != seed).toList();
                third = foreignCarrier != null ? foreignCarrier : remaining.getLast();
                second = remaining.stream().filter(target -> target != third).findFirst().orElseThrow();
                trace("actual seed=" + label(seed) + "; establish real two-link chain");
                if (counter == Counter.RECOVERY_LOCKED) {
                    var progress = PowerProgression.get(fixture.hunter).orElseThrow().families().get("poison");
                    var evidence = progress.evidence().get(MonarchResearch.PLAGUE_RECOVERY);
                    helper.assertTrue(evidence != null && evidence.outcomes() == 1
                                    && !progress.completed().contains(MonarchResearch.PLAGUE_RECOVERY),
                            "Actual native paid domain damage begins the new certificate but cannot grant it after one outcome" + brief());
                }
                if (counter == Counter.NONE) {
                    var progress = PowerProgression.get(fixture.hunter).orElseThrow().families().get("poison");
                    var evidence = progress.evidence().get(MonarchResearch.PLAGUE_SYMBIOSIS);
                    helper.assertTrue(evidence != null && evidence.outcomes() == 1
                                    && !progress.completed().contains(MonarchResearch.PLAGUE_SYMBIOSIS),
                            "The actual paid infection starts durable Symbiosis evidence without granting an unearned specialization" + brief());
                }
            }
            layout();
            if (seed == null) return;
            if (infections.containsKey(second.getUUID()) && secondTick < 0) {
                secondTick = infections.get(second.getUUID());
                helper.assertTrue(secondTick - seedTick >= 20,
                        "The second real infection starts on a later twenty-tick field pulse" + brief());
            }
            if (counter == Counter.NONE && infections.containsKey(third.getUUID())) {
                helper.assertTrue(secondTick >= 0 && infections.get(third.getUUID()) - secondTick >= 20
                                && third.hasEffect(MobEffects.POISON),
                        "The real third infection follows the established second carrier on a later pulse, never cascading in the same pulse" + brief());
                finish();
                return;
            }
            if (counter == Counter.CLEANSE) observeCleanse();
            if (counter == Counter.HEAT_AND_EXIT) observeHeatAndExit();
            if (recoveryCase()) observeRecovery();
        }

        void observeRecovery() {
            helper.assertTrue(sourceActive() && PowerRuntime.hasPaidMonarchOutcomeSource(fixture.hunter, MonarchTechniques.PLAGUE_DOMAIN),
                    "All recovery observations remain inside the original paid domain lifetime" + brief());
            if (!cleanseApplied && now() >= seedTick + 5) {
                helper.assertTrue(infections.size() == 1 && PowerTargets.cleanse(seed) && !seed.hasEffect(MobEffects.POISON),
                        "Extinguish the only real carrier between native pulses" + brief());
                oldMagicCount = magicReceipts(seed);
                cleanseApplied = true;
                if (counter == Counter.RECOVERY_LEARNED) {
                    // Keep the two never-infected hostiles unavailable until the old carrier's
                    // normal cleansing cooldown expires. This tests identity exclusion, not just cooldown.
                    for (var fresh : List.of(second, third)) {
                        fresh.addEffect(new MobEffectInstance(MobEffects.POISON, 200), fixture.target);
                        helper.assertTrue(fresh.hasEffect(MobEffects.POISON),
                                "Foreign poison blocks recovery onto a fresh candidate" + brief());
                    }
                }
            }
            if (!cleanseApplied) return;
            helper.assertTrue(magicReceipts(seed) == oldMagicCount && !seed.hasEffect(MobEffects.POISON),
                    "A cleansed previous carrier cannot be the recovery seed" + brief());
            if (counter == Counter.RECOVERY_LOCKED) {
                helper.assertTrue(infections.size() == 1 && magicReceipts(second) == 0 && magicReceipts(third) == 0,
                        "Prerequisites and partial research alone cannot restart an extinct domain" + brief());
                if (now() >= seedTick + 85) finish();
                return;
            }
            if (!freshReleased) {
                helper.assertTrue(infections.size() == 1 && magicReceipts(second) == 0 && magicReceipts(third) == 0,
                        "No recovery may use old carriers or foreign poison, even after extinction and cleansing cooldowns" + brief());
                if (now() >= seedTick + 85) {
                    helper.assertTrue(MonarchFields.infectable(seed) && !seed.hasEffect(MobEffects.POISON),
                            "The old carrier is susceptible again but has not been reinfected" + brief());
                    for (var fresh : List.of(second, third))
                        helper.assertTrue(PowerTargets.cleanse(fresh) && MonarchFields.infectable(fresh),
                                "Release both susceptible, never-infected hostiles at once" + brief());
                    freshReleased = true;
                }
                return;
            }
            if (recovered == null) {
                if (infections.size() == 1) {
                    helper.assertTrue(now() < seedTick + 110, "A paid learned field must recover once eligible fresh targets appear" + brief());
                    return;
                }
                helper.assertTrue(infections.size() == 2, "One recovery pulse admits exactly one fresh carrier, never both" + brief());
                recovered = infections.containsKey(second.getUUID()) ? second : third;
                recoveryTick = infections.get(recovered.getUUID());
                helper.assertTrue(recoveryTick >= seedTick + 85 && recovered.hasEffect(MobEffects.POISON),
                        "The new carrier has real damage and source-owned poison after the extinction delay" + brief());
            }
            var untouched = recovered == second ? third : second;
            helper.assertTrue(infections.size() == 2 && magicReceipts(untouched) == 0 && !untouched.hasEffect(MobEffects.POISON),
                    "The recovery seed does not cause a same-pulse cascade or a second extinction restart" + brief());
            if (!recoveredCleansed && now() >= recoveryTick + 5) {
                helper.assertTrue(PowerTargets.cleanse(recovered) && !recovered.hasEffect(MobEffects.POISON),
                        "Extinguish the recovered colony before its next pulse" + brief());
                recoveredCleansed = true;
            }
            if (recoveredCleansed && now() >= recoveryTick + 65) {
                helper.assertTrue(!recovered.hasEffect(MobEffects.POISON) && MonarchFields.infectable(untouched),
                        "The unused third hostile remains eligible after a second extinction but the single recovery is spent" + brief());
                finish();
            }
        }

        void observeCleanse() {
            if (!cleanseApplied && now() >= seedTick + 5) {
                helper.assertTrue(now() == seedTick + 5 && infections.size() == 1 && magicReceipts(second) == 0
                                && PowerTargets.cleanse(seed) && !seed.hasEffect(MobEffects.POISON),
                        "A real native cleanse removes the actual observed seed strictly between its recorded field pulses" + brief());
                cleanseApplied = true;
                trace("native cleanse of actual seed");
            }
            if (cleanseApplied && now() >= seedTick + 45) {
                helper.assertTrue(magicReceipts(second) == 0 && magicReceipts(third) == 0 && infections.size() == 1
                                && !second.hasEffect(MobEffects.POISON) && !third.hasEffect(MobEffects.POISON),
                        "The cleansed carrier cannot seed either later generation during two further live-field pulses" + brief());
                finish();
            }
        }

        void observeHeatAndExit() {
            if (secondTick < 0) return;
            helper.assertTrue(!infections.containsKey(third.getUUID()) && magicReceipts(third) == 0,
                    "The third hostile has no sovereign infection or damage lineage before or during counterplay" + brief());
            if (!heatStarted && now() >= secondTick + 5) {
                helper.assertTrue(now() == secondTick + 5 && third.hasEffect(MobEffects.POISON) && PowerTargets.cleanse(third),
                        "The third hostile's foreign poison is genuinely cleansed between the recorded second and third field pulses" + brief());
                seed.setRemainingFireTicks(6);
                heatStarted = true;
                layout();
                trace("actual seed burns; second exits; clean third overlaps transmission range");
            }
            if (heatStarted && !heatReturned && now() >= secondTick + 6 && now() <= secondTick + 8) {
                helper.assertTrue(seed.isOnFire() && second.distanceToSqr(fixture.hunter) > 49 && magicReceipts(third) == 0,
                        "One actual carrier burns and the other remains physically outside seven blocks on each intervening server tick" + brief());
                burningTicks++;
                outsideTicks++;
                if (now() == secondTick + 8) {
                    helper.assertTrue(!second.hasEffect(MobEffects.POISON),
                            "The departed carrier's real source-owned poison has retired while outside the field" + brief());
                    seed.clearFire();
                    heatReturned = true;
                    layout();
                    trace("both countered carriers return beside the genuinely clean third hostile");
                }
            }
            if (heatReturned && now() >= secondTick + 45) {
                helper.assertTrue(outsideTicks == 3 && burningTicks == 3 && magicReceipts(third) == 0
                                && !third.hasEffect(MobEffects.POISON) && seed.distanceToSqr(third) < 9 && second.distanceToSqr(third) < 9,
                        "Neither briefly heated nor briefly departed carrier can infect the clean hostile within reach of both during later live pulses" + brief());
                finish();
            }
        }

        int magicReceipts(LivingEntity target) { return magicDamage.getOrDefault(target.getUUID(), List.of()).size(); }
        long now() { return helper.getLevel().getGameTime(); }
        SocietyHunterProfile profile() { return (SocietyHunterProfile) fixture.profile; }
        boolean sourceActive() { return PowerRuntime.activeTechniques(fixture.hunter, PowerCatalog.Operator.DOMAIN).contains(MonarchTechniques.PLAGUE_DOMAIN); }

        void finish() {
            helper.assertTrue(!passiveExposurePulses.isEmpty() && ally.getHealth() == 1024 && !ally.hasEffect(MobEffects.POISON),
                    "A real passive bystander remains unharmed while visibly inside at least one actual paid colony pulse" + brief());
            helper.assertTrue(payments.size() == 1 && payments.getFirst().paidAmount() > 0
                            && profile().combatSkillsUsed == nativeSkillsBefore + 1 && !fixture.hunter.isNoAi()
                            && fixture.cooldown(MonarchTechniques.PLAGUE_DOMAIN) && sourceActive(),
                    "All generations and counterplay retain the same single native payment and active source, without recasts or disabling native AI" + brief());
            if (counter == Counter.NONE || recoveryCase()) {
                var loaded = SocietyHunterProfile.load(profile().save());
                helper.assertTrue(((NativeGrowthCarrier) (Object) loaded).hg$getPowers().portfolio()
                                .equals(((NativeGrowthCarrier) fixture.profile).hg$getPowers().portfolio()),
                        "The native profile serializer retains the real infection's saved research evidence");
            }
            close();
            helper.succeed();
        }

        String label(LivingEntity target) {
            if (target == null) return "none";
            if (target == ally) return "passive";
            return "hostile-" + (candidates.indexOf(target) + 1);
        }
        void trace(String event) {
            if (trace.size() >= 24) trace.removeFirst();
            trace.addLast("tick=" + now() + " phase=" + now() % 20 + " " + event);
        }
        /** Native GameTest also writes assertion messages into a size-limited book. */
        String brief() {
            return " [counter=" + counter + " tick=" + now() + " cast=" + castTick + " payments=" + payments.size()
                    + " seed=" + label(seed) + "@" + seedTick + " second=" + label(second) + "@" + secondTick
                    + " infections=" + infections.size() + " mage=" + candidates.stream().map(this::magicReceipts).toList()
                    + "; full trace=HG_PLAGUE_CAUSAL_TRACE]";
        }
        String diagnostic() {
            if (fixture == null) return " [no native fixture]";
            var targets = candidates.stream().map(target -> label(target) + " pos=" + target.position()
                    + " hp=" + target.getHealth() + " iframe=" + target.invulnerableTime + " poison=" + target.hasEffect(MobEffects.POISON)
                    + " dist2=" + fixture.hunter.distanceToSqr(target) + " mage=" + magicDamage.getOrDefault(target.getUUID(), List.of())
                    + " infection=" + infections.get(target.getUUID())).toList();
            return " [counter=" + counter + " tick=" + now() + " cast=" + castTick + " payments=" + payments.size()
                    + " seed=" + label(seed) + " seedTick=" + seedTick + " second=" + label(second) + " secondTick=" + secondTick
                    + " caster=" + fixture.hunter.position() + " speed=" + fixture.hunter.getAttributeValue(Attributes.MOVEMENT_SPEED)
                    + " motion=" + fixture.hunter.getDeltaMovement() + " targets=" + targets + " trace=" + trace + "]";
        }
        void guard(Runnable work) {
            try { work.run(); }
            catch (RuntimeException | Error failure) {
                LOGGER.error("HG_PLAGUE_CAUSAL_TRACE {}", diagnostic());
                close();
                throw failure;
            }
        }
        void update(PowerPolicy policy) {
            var server = helper.getLevel().getServer();
            PowerPolicyServer.update(server, PowerPolicyServer.revision(server), policy);
            helper.assertTrue(PowerPolicyServer.policy(server).equals(policy), "Disposable Plague policy commits through the existing world owner");
        }
        @Override public void close() {
            if (closed) return;
            closed = true;
            if (paymentObserver != null) paymentObserver.close();
            if (listening) { NeoForge.EVENT_BUS.unregister(damageObserver); NeoForge.EVENT_BUS.unregister(poisonObserver); }
            try { if (fixture != null) fixture.close(); entities.forEach(LivingEntity::discard); }
            finally { for (var chunk : forced) helper.getLevel().setChunkForced(chunk.x, chunk.z, false); update(original); }
        }
    }
}
