package com.huntersandgates.test;

import com.huntersandgates.entity.FrostConstructEntity;
import com.huntersandgates.monarch.MonarchFrostDevelopment;
import com.huntersandgates.monarch.MonarchResearch;
import com.huntersandgates.monarch.MonarchRules;
import com.huntersandgates.monarch.MonarchTechniques;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.progression.FamilyProgress;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativePowerStorage;
import com.huntersandgates.society.SocietyPowerAccess;
import com.nexshey.huntersociety.combat.HunterCombatAIManager;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** Actual paid Society outcomes and saves, with separately labeled earned-state setup for the guardian benefit. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeSocietyFrostDevelopmentGameTests {
    @GameTest(template = "formation_arena", batch = "native_frost_construction_development", timeoutTicks = 260)
    public static void nativeWinterAndGuardianDamageWriteDistinctSavedResearchWithoutFreeCertificates(GameTestHelper helper) {
        new Scene(helper).start();
    }

    private static final class Scene implements AutoCloseable {
        private static final int MAX_OBSERVATIONS = 18;
        private static final ResourceKey<DamageType> NATIVE_MAGIC = ResourceKey.create(Registries.DAMAGE_TYPE,
                ResourceLocation.fromNamespaceAndPath("sololeveling", "mage"));
        final GameTestHelper helper;
        final PowerPolicy original;
        final Set<ChunkPos> forced = new HashSet<>();
        final List<BlockPos> winterCover = new ArrayList<>();
        final List<NativeCastCommits.Receipt> payments = new ArrayList<>();
        final List<Map<String,Object>> observations = new ArrayList<>();
        final Consumer<LivingIncomingDamageEvent> incomingObservation = this::incoming;
        final Consumer<LivingDamageEvent.Post> damageObservation = this::damage;
        ManagedFamilyFixture fixture;
        NativeCastCommits.Subscription subscription;
        PvpBatchFixture.Registration registration;
        FrostConstructEntity guardian;
        long start, formAt;
        boolean preparedForm, observedReadinessDenial, form, closed;
        boolean observationListening;
        int incomingCount, damageCount, casterMagicHits, observationOverflow;
        String firstIncoming = "", latestIncoming = "", firstDamage = "", latestDamage = "", observationError = "";
        Scene(GameTestHelper helper) { this.helper = helper; original = PowerPolicyServer.policy(helper.getLevel().getServer()); }

        void start() {
            guard(() -> {
                registration = PvpBatchFixture.observe(helper, false, this::close);
                var families = new LinkedHashMap<>(original.families()); var ice = families.get("ice");
                families.put("ice", new PowerPolicy.FamilyRule(PowerPolicy.Availability.SHARED, ice.rarity(), ice.playerWeight(), ice.npcWeight(),
                        true, false, new PowerPolicy.MasteryRule(PowerPolicy.MasteryMode.UNRESTRICTED, PowerMastery.TRANSCENDENT)));
                policy(new PowerPolicy(families, original.playerPools(), original.npcPools(), original.npcMastery(), original.playerStart(),
                        new MonarchRules(MonarchRules.Mode.LEGACY, false, 0)));
                fixture = new ManagedFamilyFixture(helper, PowerFamily.fromId("ice").orElseThrow());
                fixture.target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);
                fixture.target.getAttribute(Attributes.ARMOR).setBaseValue(0);
                fixture.target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
                fixture.target.setHealth(1024);
                var domain = PowerCatalog.get().abilities().get(MonarchTechniques.FROST_DOMAIN);
                helper.assertTrue(fixture.prepareForAbility(domain), "Original earned native career qualification acquires the actual Frost claim");
                policy(PowerPolicyServer.policy(helper.getLevel().getServer()).withMonarchs(new MonarchRules(MonarchRules.Mode.LIVING_WORLD, false, 0)));
                for (int x = 5; x < 28; x++) for (int z = 5; z < 28; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
                for (int x : new int[]{5, 16, 27}) for (int z : new int[]{5, 16, 27}) {
                    var chunk = new ChunkPos(helper.absolutePos(new BlockPos(x, 2, z)));
                    if (!helper.getLevel().getForcedChunks().contains(chunk.toLong())) { helper.getLevel().setChunkForced(chunk.x, chunk.z, true); forced.add(chunk); }
                }
                prepareWinterCover();
                place();
                helper.assertTrue(!progress().completed().contains(MonarchFrostDevelopment.GUARDIANS)
                                && !progress().evidence().containsKey(MonarchFrostDevelopment.GUARDIANS),
                        "The newly qualified native Sovereign begins without construction certificates or evidence");
                subscription = NativeCastCommits.observe(fixture.hunter, 200, payments::add).orElseThrow();
                observationListening = true;
                NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, LivingIncomingDamageEvent.class, incomingObservation);
                NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingDamageEvent.Post.class, damageObservation);
                observeState("before_original_winter_cast");
                cast(MonarchTechniques.FROST_DOMAIN);
                start = helper.getLevel().getGameTime();
                observeState("after_original_winter_cast");
                helper.onEachTick(() -> { if (!closed) guard(this::observe); });
            });
        }

        void observe() {
            long now = helper.getLevel().getGameTime();
            // Read the existing scene at bounded native opportunities. These
            // observations never wait, retry, move bodies or admit an effect.
            if (now % 20 == 0) observeState("helper_tick_before_post_owner");
            if (!preparedForm) {
                var evidence = progress().evidence().get(MonarchFrostDevelopment.GUARDIANS);
                if (now - start < 35 || evidence == null) {
                    helper.assertTrue(now - start < 100, "Actual paid winter must expose a useful native research outcome within its finite field");
                    return;
                }
                helper.assertTrue(evidence.outcomes() == 1 && !progress().completed().contains(MonarchFrostDevelopment.GUARDIANS)
                                && PowerRuntime.liveOwnedSummons(fixture.hunter).isEmpty(),
                        "Repeated confirmed winter damage records one actual opponent/encounter and grants no free guardian");
                saved();
                PowerRuntime.clear(fixture.hunter);
                removeWinterCover();
                // Explicit prerequisite setup for the next effect check; the real research above remains observed and saved.
                var portfolio = PowerProgression.get(fixture.hunter).orElseThrow(); var progress = portfolio.families().get("ice");
                var completed = new HashSet<>(progress.completed()); completed.add(MonarchFrostDevelopment.GUARDIANS);
                helper.assertTrue(SocietyPowerAccess.updatePortfolio(fixture.hunter, portfolio.revision(), portfolio.progress("ice",
                                new FamilyProgress(progress.earned(), completed, progress.evidence(), progress.legacyAbilities(), progress.lastOutcomeTick()))),
                        "A separately labeled synthetic Guardian certificate isolates the paid learned benefit; this is not a completed research playthrough");
                preparedForm = true;
            }
            if (!form) {
                // A different ability still shares the original native global action
                // deadline. Clearing Winter's world source never clears that deadline.
                if (!ready(MonarchTechniques.FROST_MANIFESTATION)) {
                    if (!observedReadinessDenial) observePrematureDenial();
                    helper.assertTrue(now - start < 160,
                            "The native global action window must reopen through real ticks: " + readiness());
                    return;
                }
                com.mojang.logging.LogUtils.getLogger().info("HG_FROST_NATIVE_READY {}", readiness());
                place();
                cast(MonarchTechniques.FROST_MANIFESTATION);
                guardian = PowerRuntime.liveOwnedSummons(fixture.hunter).stream().filter(FrostConstructEntity.class::isInstance)
                        .map(FrostConstructEntity.class::cast).filter(body -> !body.pillar()).findFirst().orElseThrow();
                helper.assertTrue(guardian.paidLive() && guardian.getMaxHealth() == 32,
                        "The real fatigue-funded native form admits its learned, attackable guardian");
                form = true; formAt = now;
                return;
            }
            var evidence = progress().evidence().get(MonarchFrostDevelopment.BASTION);
            if (evidence == null) {
                helper.assertTrue(now - formAt < 140, "The paid guardian must confirm native hostile damage before its source expires");
                return;
            }
            helper.assertTrue(evidence.outcomes() == 1 && !progress().completed().contains(MonarchFrostDevelopment.BASTION)
                            && payments.size() == 2 && payments.stream().allMatch(receipt -> receipt.paidAmount() > 0 && !receipt.borrowed()),
                    "Only real guardian damage records summon research; both stages retain exactly their original native payments");
            saved();
            helper.assertTrue(!guardian.save(new CompoundTag()), "Transient paid bodies are not persisted as permanent unowned army entities");
            policy(PowerPolicyServer.policy(helper.getLevel().getServer()).withMonarchs(new MonarchRules(MonarchRules.Mode.LEGACY, false, 0)));
            helper.assertTrue(MonarchFrostDevelopment.has(fixture.hunter, MonarchFrostDevelopment.GUARDIANS)
                            && MonarchFrostDevelopment.withCertificates(fixture.hunter, "ice", List.of()).isEmpty(),
                    "Pausing future native development keeps the authentic learned technique while refusing new research");
            PowerRuntime.clear(fixture.hunter);
            helper.assertTrue(guardian.isRemoved() && PowerRuntime.liveOwnedSummons(fixture.hunter).isEmpty()
                            && progress().evidence().containsKey(MonarchFrostDevelopment.BASTION),
                    "Original source cleanup retires only its body while preserving earned saved evidence");
            close(); helper.succeed();
        }

        // In 16639415215 an ordinary Mage backstep moved the centered
        // seven-block field off its target before its first world pulse.
        // Use a short stone recess facing the full open combat floor. The
        // caster can walk forward freely. No actor is pinned or repositioned
        // during the cast, and the guardian scene uses the original floor.
        void prepareWinterCover() {
            for (int y=2;y<=4;y++) for(int x=14;x<=18;x++) for(int z=11;z<=13;z++){
                if(z!=11 && x!=14 && x!=18) continue;
                var pos=new BlockPos(x,y,z);
                helper.assertTrue(helper.getBlockState(pos).is(Blocks.AIR),"Winter cover needs an empty fixture cell");
                winterCover.add(pos);
                helper.setBlock(pos,Blocks.STONE);
            }
        }
        void removeWinterCover() {
            for(var pos:winterCover) if(helper.getBlockState(pos).is(Blocks.STONE)) helper.setBlock(pos,Blocks.AIR);
            winterCover.clear();
        }
        void place() {
            var point = helper.absoluteVec(new Vec3(16.5, 2, 12.5));
            fixture.hunter.setPos(point); fixture.hunter.setDeltaMovement(Vec3.ZERO);
            fixture.hunter.setYRot(0); fixture.hunter.setXRot(0);
            fixture.target.setPos(point.add(0, 0, 5.5)); fixture.target.setDeltaMovement(Vec3.ZERO);
            fixture.hunter.setTarget(fixture.target);
            var profile = (SocietyHunterProfile) fixture.profile;
            profile.presenceX = point.x; profile.presenceY = point.y; profile.presenceZ = point.z;
            var observer = ((NativeSocietyCombatGameTests.Fixture) fixture.nativeFixture).observer();
            observer.player.connection.teleport(point.x, point.y, point.z - 4, 0, 0);
        }
        void cast(String id) {
            int before = fixture.fatigue();
            boolean accepted = PowerEngine.castNpc(fixture.hunter, PowerCatalog.get().abilities().get(id));
            helper.assertTrue(accepted && fixture.fatigue() > before && fixture.cooldown(id),
                    "The real native caller pays its unchanged fatigue and cooldown for " + id
                            + ": accepted=" + accepted + " before=" + before + " " + readiness());
        }
        boolean ready(String id) {
            var tag = fixture.hunter.getPersistentData();
            return NativePowerStorage.state(fixture.hunter).orElseThrow()
                    .ready(id, helper.getLevel().getServer().overworld().getGameTime())
                    && tag.contains(HunterCombatAIManager.TAG_GLOBAL_READY, Tag.TAG_LONG)
                    && helper.getLevel().getGameTime() >= tag.getLong(HunterCombatAIManager.TAG_GLOBAL_READY);
        }
        void observePrematureDenial() {
            var previous = NativePowerStorage.state(fixture.hunter).orElseThrow();
            var profile = (SocietyHunterProfile) fixture.profile;
            var tag = fixture.hunter.getPersistentData();
            int fatigue = fixture.fatigue(), receipts = payments.size();
            int nativeFatigue = tag.getInt(HunterCombatAIManager.TAG_FATIGUE);
            long nativeReady = tag.getLong(HunterCombatAIManager.TAG_GLOBAL_READY);
            long used = profile.combatSkillsUsed;
            String before = readiness();
            boolean accepted = PowerEngine.castNpc(fixture.hunter,
                    PowerCatalog.get().abilities().get(MonarchTechniques.FROST_MANIFESTATION));
            helper.assertTrue(!accepted && fixture.fatigue() == fatigue && profile.combatSkillsUsed == used
                            && payments.size() == receipts && NativePowerStorage.state(fixture.hunter).orElseThrow().equals(previous)
                            && tag.getInt(HunterCombatAIManager.TAG_FATIGUE) == nativeFatigue
                            && tag.getLong(HunterCombatAIManager.TAG_GLOBAL_READY) == nativeReady
                            && PowerRuntime.liveOwnedSummons(fixture.hunter).isEmpty() && PowerRuntime.activeCount(fixture.hunter) == 0,
                    "The premature native form is denied without a debit, cooldown change or free source: " + before);
            observedReadinessDenial = true;
            com.mojang.logging.LogUtils.getLogger().info("HG_FROST_NATIVE_WAIT_DENIAL {}", before);
        }
        String readiness() {
            long now = helper.getLevel().getGameTime();
            var state = NativePowerStorage.state(fixture.hunter).orElseThrow();
            var tag = fixture.hunter.getPersistentData();
            return "age=" + (now - start) + " now=" + now + " global_ready=" + state.globalReadyAt()
                    + " native_ready=" + tag.getLong(HunterCombatAIManager.TAG_GLOBAL_READY)
                    + " fatigue=" + fixture.fatigue() + " eligible=" + SocietyPowerAccess.eligible(fixture.hunter)
                    + " admitted=" + PowerCombat.canUseAbility(fixture.hunter, MonarchTechniques.FROST_MANIFESTATION)
                    + " target=" + SocietyPowerAccess.validTarget(fixture.hunter, fixture.hunter.getTarget())
                    + " los=" + (fixture.hunter.getTarget() != null && PowerCombat.hasLoadedLineOfSight(fixture.hunter, fixture.hunter.getTarget()));
        }
        FamilyProgress progress() { return PowerProgression.get(fixture.hunter).orElseThrow().families().get("ice"); }
        void saved() {
            var profile = (SocietyHunterProfile) fixture.profile;
            var loaded = SocietyHunterProfile.load(profile.save());
            helper.assertTrue(((NativeGrowthCarrier) (Object) loaded).hg$getPowers().portfolio()
                            .equals(((NativeGrowthCarrier) fixture.profile).hg$getPowers().portfolio()),
                    "The original native profile save codec retains real Frost evidence and learned records exactly");
        }
        void observeState(String phase) {
            if (fixture == null) return;
            if (observations.size() >= MAX_OBSERVATIONS) { observationOverflow++; return; }
            try {
                var facts = new LinkedHashMap<String,Object>();
                long now = helper.getLevel().getGameTime();
                facts.put("phase", phase); facts.put("native_tick", now); facts.put("world_pulse_phase", now % 20);
                facts.put("age", start == 0 ? -1 : now - start); facts.put("form", form);
                bodyFacts(facts,"caster",fixture.hunter); bodyFacts(facts,"target",fixture.target);
                facts.put("distance_squared", fixture.hunter.distanceToSqr(fixture.target));
                facts.put("loaded_line_of_sight", PowerCombat.hasLoadedLineOfSight(fixture.hunter,fixture.target));
                facts.put("valid_target", SocietyPowerAccess.validTarget(fixture.hunter,fixture.target));
                facts.put("research_allowed", MonarchResearch.mayEarn(fixture.hunter,"frost"));
                facts.put("paid_winter", PowerRuntime.hasPaidMonarchOutcomeSource(fixture.hunter,MonarchTechniques.FROST_DOMAIN));
                facts.put("paid_form", PowerRuntime.hasPaidMonarchOutcomeSource(fixture.hunter,MonarchTechniques.FROST_MANIFESTATION));
                facts.put("native_payments", payments.size()); facts.put("native_fatigue", fixture.fatigue());
                var profile = (SocietyHunterProfile)fixture.profile;
                facts.put("profile_lifecycle", "status="+profile.status+" operational="+profile.operationalState
                        +" retired="+profile.retirementRequested+" injured="+profile.injuryDaysRemaining+" skills="+profile.combatSkillsUsed);
                var progress = ((NativeGrowthCarrier)fixture.profile).hg$getPowers().portfolio().families().get("ice");
                facts.put("saved_guardian_research", progress == null ? "missing ice" : bounded(String.valueOf(progress.evidence().get(MonarchFrostDevelopment.GUARDIANS))));
                facts.put("saved_bastion_research", progress == null ? "missing ice" : bounded(String.valueOf(progress.evidence().get(MonarchFrostDevelopment.BASTION))));
                facts.put("incoming_count", incomingCount); facts.put("damage_count", damageCount); facts.put("caster_magic_hits", casterMagicHits);
                facts.put("latest_incoming", latestIncoming); facts.put("latest_damage", latestDamage);
                observations.add(Map.copyOf(facts));
            } catch (RuntimeException failure) { observationError = "snapshot:"+failure.getClass().getSimpleName(); }
        }
        void bodyFacts(Map<String,Object> facts,String name,LivingEntity body) {
            var level=helper.getLevel();var current=level.getEntity(body.getUUID());
            facts.put(name+"_body", "uuid="+body.getUUID()+" id="+body.getId()+" tick_count="+body.tickCount
                    +" same_current="+(current==body)+" current_id="+(current==null?"none":current.getId())
                    +" removed="+body.isRemoved()+" removal="+body.getRemovalReason()+" alive="+body.isAlive());
            facts.put(name+"_world", "position="+body.position()+" movement="+body.getDeltaMovement()
                    +" entities_loaded="+level.areEntitiesLoaded(new ChunkPos(body.blockPosition()).toLong())
                    +" entity_ticking="+level.isPositionEntityTicking(body.blockPosition()));
            facts.put(name+"_damage_state", "health="+body.getHealth()+" absorption="+body.getAbsorptionAmount()
                    +" iFrames="+body.invulnerableTime+" on_fire="+body.isOnFire());
        }
        void incoming(LivingIncomingDamageEvent event) {
            if (closed || fixture==null || event.getEntity()!=fixture.target) return;
            try {
                String value=damageFacts(event.getSource(),event.getAmount(),event.isCanceled());
                if(incomingCount++==0)firstIncoming=value;latestIncoming=value;
            } catch(RuntimeException failure){observationError="incoming:"+failure.getClass().getSimpleName();}
        }
        void damage(LivingDamageEvent.Post event) {
            if (closed || fixture==null || event.getEntity()!=fixture.target) return;
            try {
                String value=damageFacts(event.getSource(),event.getNewDamage(),false);
                if(damageCount++==0)firstDamage=value;latestDamage=value;
                if(event.getNewDamage()>0&&event.getSource().getEntity()==fixture.hunter&&event.getSource().is(NATIVE_MAGIC))casterMagicHits++;
            } catch(RuntimeException failure){observationError="damage:"+failure.getClass().getSimpleName();}
        }
        String damageFacts(DamageSource source,float amount,boolean canceled) {
            return bounded("tick="+helper.getLevel().getGameTime()+" kind="+source.getMsgId()+" amount="+amount+" canceled="+canceled
                    +" caster="+(source.getEntity()==fixture.hunter)+" native_magic="+source.is(NATIVE_MAGIC)
                    +" attacker="+(source.getEntity()==null?"none":source.getEntity().getUUID())
                    +" iFrames="+fixture.target.invulnerableTime+" health="+fixture.target.getHealth());
        }
        static String bounded(String value){return value.substring(0,Math.min(432,value.length()));}
        void emitObservations() {
            new NativeFailureObservation("frost_research/summary",line->com.mojang.logging.LogUtils.getLogger().info(line)).capture(()->Map.of(
                    "snapshot_limit",MAX_OBSERVATIONS,"snapshot_count",observations.size(),"snapshot_overflow",observationOverflow,
                    "first_incoming",firstIncoming,"last_incoming",latestIncoming,"first_damage",firstDamage,"last_damage",latestDamage,
                    "incoming_count",incomingCount,"damage_count",damageCount,"read_error",observationError));
            for(int index=0;index<observations.size();index++){
                var facts=observations.get(index);
                new NativeFailureObservation("frost_research/frame/"+index,line->com.mojang.logging.LogUtils.getLogger().info(line)).capture(()->facts);
            }
        }
        void policy(PowerPolicy policy) {
            var server = helper.getLevel().getServer(); PowerPolicyServer.update(server, PowerPolicyServer.revision(server), policy);
            helper.assertTrue(PowerPolicyServer.policy(server).equals(policy), "The native fixture's explicit world policy commits through its actual owner");
        }
        void guard(Runnable action) { try { action.run(); } catch (RuntimeException | Error failure) { close(); throw failure; } }
        @Override public void close() {
            if (closed) return; closed = true;
            observeState("before_original_cleanup");
            if(observationListening){
                for(Object listener:List.of(incomingObservation,damageObservation))try{NeoForge.EVENT_BUS.unregister(listener);}
                catch(RuntimeException failure){observationError="unregister:"+failure.getClass().getSimpleName();}
                observationListening=false;
            }
            try{emitObservations();}catch(RuntimeException ignored){/* Observations never replace the original assertion. */}
            try {
                if (subscription != null) subscription.close();
                if (fixture != null) { PowerRuntime.clear(fixture.hunter); fixture.close(); }
            } finally {
                removeWinterCover();
                for (var chunk : forced) helper.getLevel().setChunkForced(chunk.x, chunk.z, false);
                policy(original); if (registration != null) registration.close();
            }
        }
    }
}
