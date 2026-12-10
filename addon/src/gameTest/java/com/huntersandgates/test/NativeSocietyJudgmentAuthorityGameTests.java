package com.huntersandgates.test;

import com.huntersandgates.families.sans.MonarchJudgmentAuthorityRules;
import com.huntersandgates.families.sans.MonarchJudgmentDomain;
import com.huntersandgates.monarch.MonarchAuthorityTrials;
import com.huntersandgates.monarch.MonarchLineages;
import com.huntersandgates.monarch.MonarchResearch;
import com.huntersandgates.monarch.MonarchRules;
import com.huntersandgates.monarch.MonarchTechniques;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.policy.AuthoritySettings;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.progression.FamilyProgress;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.society.SocietyPowerAccess;
import com.huntersandgates.test.equipment.MonarchAuthorityRuntimeFixture;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.TreeMap;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static com.huntersandgates.families.sans.MonarchJudgmentAuthorityRules.Action.*;
import static com.huntersandgates.policy.AuthorityLedger.Stage;

/** Actual NPC Verdict harm/aid/cleanse/control effects after explicitly synthetic Authority and research prerequisites. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeSocietyJudgmentAuthorityGameTests {
    @GameTest(template="formation_arena", batch="monarch_judgment_authority_reprieve", timeoutTicks=120)
    public static void partialNativeReprieveUsesActualWoundedAllyAndOneOriginalReturnReserve(GameTestHelper helper) {
        var scene = new Scene(helper);
        scene.start(false, () -> {
            var source = scene.cast(); int fatigue = scene.fixture.fatigue();
            scene.later(4, () -> scene.harmAndPoison(scene.fixture.target));
            scene.later(23, () -> {
                helper.assertTrue(source.discharges() == 1 && source.returned() > 0 && !scene.ally.hasEffect(MobEffects.POISON)
                                && source.authorityReserved(REPRIEVE) && !source.authorityReserved(SENTENCE)
                                && Math.abs(source.remainingReturn() - (32 - source.returned() - 4)) < .001
                                && scene.fixture.fatigue() == fatigue,
                        "The actual paid field retaliates, restores its genuinely wounded native ally, and spends exactly two original points once to remove Poison"
                                + "; observed discharges=" + source.discharges() + " returned=" + source.returned()
                                + " remaining=" + source.remainingReturn() + " reprieve=" + source.authorityReserved(REPRIEVE)
                                + " sentence=" + source.authorityReserved(SENTENCE) + " poison=" + scene.ally.hasEffect(MobEffects.POISON)
                                + " allyHealth=" + scene.ally.getHealth() + " fatigue=" + fatigue + "->" + scene.fixture.fatigue()
                                + " leaseValid=" + source.leaseValid() + " sourceRemoved=" + source.isRemoved()
                                + " nativeTick=" + helper.getLevel().getGameTime());
                var second = scene.opponent(scene.origin.add(2, 0, 2));
                scene.harmAndPoison(second);
                scene.later(22, () -> {
                    helper.assertTrue(source.discharges() == 2 && scene.ally.hasEffect(MobEffects.POISON)
                                    && source.authorityReserved(REPRIEVE) && !source.authorityReserved(SENTENCE)
                                    && Math.abs(source.remainingReturn() - (32 - source.returned() - 6)) < .001,
                            "A later real ally wound from another offender can receive ordinary earned aid but cannot refill or repeat the original one-use reprieve");
                    scene.finish();
                });
            });
        });
    }

    @GameTest(template="formation_arena", batch="monarch_judgment_authority_sentence", timeoutTicks=120)
    public static void completeNativeSentenceUsesTheActualAggressorAndExpiresThroughNativeControl(GameTestHelper helper) {
        var scene = new Scene(helper);
        scene.start(true, () -> {
            var source = scene.cast();
            scene.later(4, () -> scene.harmAndPoison(scene.fixture.target));
            scene.later(23, () -> {
                helper.assertTrue(source.authorityReserved(REPRIEVE) && source.authorityReserved(SENTENCE)
                                && PowerOperations.controlled(scene.fixture.target, "root") && !scene.ally.hasEffect(MobEffects.POISON)
                                && Math.abs(source.remainingReturn() - (32 - source.returned() - 6)) < .001,
                        "Positive original ally restitution funds one resisted twenty-tick sentence on its same recorded aggressor, sharing the finite Verdict budget");
                scene.later(22, () -> {
                    helper.assertTrue(!PowerOperations.controlled(scene.fixture.target, "root") && source.authorityReserved(SENTENCE)
                                    && source.leaseValid() && scene.fixture.cooldown(MonarchTechniques.JUDGMENT_DOMAIN),
                            "The actual native root expires naturally while the same paid source retains its consumed allowance and original cooldown");
                    scene.finish();
                });
            });
        });
    }

    @GameTest(template="formation_arena", batch="monarch_judgment_authority_veto", timeoutTicks=100)
    public static void nativePoisonRemovalVetoAndSourceRetirementPreventLaterSentenceOrRefund(GameTestHelper helper) {
        var scene = new Scene(helper);
        scene.start(true, () -> {
            var source = scene.cast(); int[] callbacks = {0};
            Consumer<MobEffectEvent.Remove> veto = event -> {
                if (event.getEntity() != scene.ally || !event.getEffect().equals(MobEffects.POISON)) return;
                callbacks[0]++; event.setCanceled(true); PowerCombat.clear(scene.fixture.hunter);
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, MobEffectEvent.Remove.class, veto);
            scene.cleanup.add(() -> NeoForge.EVENT_BUS.unregister(veto));
            scene.later(4, () -> scene.harmAndPoison(scene.fixture.target));
            scene.later(23, () -> {
                helper.assertTrue(callbacks[0] == 1 && scene.ally.hasEffect(MobEffects.POISON)
                                && source.authorityReserved(REPRIEVE) && !source.authorityReserved(SENTENCE)
                                && source.isRemoved() && !source.leaseValid() && !PowerOperations.controlled(scene.fixture.target, "root")
                                && Math.abs(source.remainingReturn() - (32 - source.returned() - 4)) < .001,
                        "The real native removal callback cancels the cleanse and retires its exact source; its prior debit is retained and no later sentence escapes through the callback");
                double remaining = source.remainingReturn();
                scene.later(23, () -> {
                    helper.assertTrue(callbacks[0] == 1 && source.remainingReturn() == remaining && !source.authorityReserved(SENTENCE),
                            "Natural later ticks never repeat, refund or revive a retired field's attempted Authority action");
                    scene.finish();
                });
            });
        });
    }

    @GameTest(template="formation_arena", batch="monarch_judgment_authority_immune", timeoutTicks=100)
    public static void nativeControlImmunityDeniesSentenceWithoutChangingTheExistingPaidAid(GameTestHelper helper) {
        var scene = new Scene(helper);
        scene.start(true, () -> {
            scene.fixture.target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            var source = scene.cast();
            scene.later(4, () -> scene.harmAndPoison(scene.fixture.target));
            scene.later(23, () -> {
                helper.assertTrue(source.authorityReserved(REPRIEVE) && !source.authorityReserved(SENTENCE)
                                && !PowerOperations.controlled(scene.fixture.target, "root")
                                && !scene.ally.hasEffect(MobEffects.POISON)
                                && Math.abs(source.remainingReturn() - (32 - source.returned() - 4)) < .001,
                        "The unchanged native full control resistance blocks the sentence before its reservation while preserving actual paid retaliation, aid and one reprieve");
                scene.finish();
            });
        });
    }

    private static final class Scene implements AutoCloseable {
        final GameTestHelper helper; final PowerPolicy original; final AuthoritySettings originalAuthority;
        final List<LivingEntity> extras = new ArrayList<>(); final List<Runnable> cleanup = new ArrayList<>();
        final HashSet<ChunkPos> forced = new HashSet<>();
        final TreeMap<Long,List<Runnable>> actions = new TreeMap<>();
        ManagedFamilyFixture fixture; Wolf ally; Vec3 origin; boolean closed;
        PvpBatchFixture.Registration registration;
        Scene(GameTestHelper helper) {
            this.helper=helper; original=PowerPolicyServer.policy(helper.getLevel().getServer());
            originalAuthority=PowerPolicyServer.authorityLedger(helper.getLevel().getServer()).settings();
        }
        void start(boolean complete, Runnable ready) {
            registration=PvpBatchFixture.observe(helper,false,this::close);
            helper.onEachTick(()->guarded(()->{
                long now=helper.getLevel().getGameTime();
                while(!closed&&!actions.isEmpty()&&actions.firstKey()<=now)
                    for(var work:actions.pollFirstEntry().getValue())work.run();
            }));
            guarded(() -> {
                var families=new LinkedHashMap<>(original.families()); var sans=families.get("sans");
                families.put("sans",new PowerPolicy.FamilyRule(PowerPolicy.Availability.SHARED,sans.rarity(),sans.playerWeight(),sans.npcWeight(),
                        true,false,new PowerPolicy.MasteryRule(PowerPolicy.MasteryMode.UNRESTRICTED,PowerMastery.TRANSCENDENT)));
                policy(new PowerPolicy(families,original.playerPools(),original.npcPools(),original.npcMastery(),original.playerStart(),MonarchRules.legacy()));
                fixture=new ManagedFamilyFixture(helper,PowerFamily.SANS);
                var ability=PowerCatalog.get().abilities().get(MonarchTechniques.JUDGMENT_DOMAIN);
                helper.assertTrue(fixture.prepareForAbility(ability),"The opted-in native NPC Judgment keeps its actual claim and does not receive a player System");
                policy(PowerPolicyServer.policy(fixture.hunter.getServer()).withMonarchs(new MonarchRules(MonarchRules.Mode.LIVING_WORLD,false,0)));
                authority(new AuthoritySettings(true,true,true,true,originalAuthority.discoveryChancePerMillion(),originalAuthority.npcAccess()));
                var portfolio=PowerProgression.get(fixture.hunter).orElseThrow();var progress=portfolio.families().get("sans");
                var certificates=new HashSet<>(progress.completed());
                certificates.addAll(List.of(MonarchLineages.VERDICT,MonarchLineages.GUARD,MonarchLineages.DISCIPLINE,MonarchResearch.JUDGMENT_AID));
                helper.assertTrue(SocietyPowerAccess.updatePortfolio(fixture.hunter,portfolio.revision(),portfolio.progress("sans",
                                new FamilyProgress(progress.earned(),certificates,progress.evidence(),progress.legacyAbilities(),progress.lastOutcomeTick()))),
                        "Existing research certificates are explicit effect prerequisites; they never stand in for the separate Authority journal");
                for(int x=2;x<=23;x++)for(int z=2;z<=23;z++)helper.setBlock(new BlockPos(x,1,z),Blocks.STONE);
                origin=helper.absoluteVec(new Vec3(12.5,2,12.5));
                for(var offset:List.of(new Vec3(-8,0,-8),new Vec3(8,0,-8),new Vec3(-8,0,8),new Vec3(8,0,8))){
                    var chunk=new ChunkPos(BlockPos.containing(origin.add(offset)));
                    if(!helper.getLevel().getForcedChunks().contains(chunk.toLong())){helper.getLevel().setChunkForced(chunk.x,chunk.z,true);forced.add(chunk);}
                }
                place(fixture.hunter,origin);fixture.hunter.setNoGravity(true);
                fixture.hunter.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);fixture.hunter.setHealth(1024);
                fixture.hunter.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
                prepareTarget(fixture.target);place(fixture.target,origin.add(0,0,3));fixture.hunter.setTarget(fixture.target);
                var profile=(SocietyHunterProfile)fixture.profile;profile.presenceX=origin.x;profile.presenceY=origin.y;profile.presenceZ=origin.z;
                ally=EntityType.WOLF.create(helper.getLevel());helper.assertTrue(ally!=null,"A real native tameable ally is available");
                ally.setTame(true,true);ally.setOwnerUUID(fixture.hunter.getUUID());ally.setNoAi(true);ally.setNoGravity(true);
                ally.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);ally.setHealth(200);ally.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
                place(ally,origin.add(1.5,0,0));helper.assertTrue(helper.getLevel().addFreshEntity(ally),"The original ally enters its actual native level");extras.add(ally);
                helper.assertTrue(PowerTargets.ally(fixture.hunter,ally)&&MonarchResearch.has(fixture.hunter,MonarchResearch.JUDGMENT_AID),
                        "The live original NPC field can aid this genuine wounded ally under the unchanged native relationship and earned-certificate rules");
                MonarchAuthorityRuntimeFixture.attuned(helper,fixture.hunter);
                var partial=MonarchAuthorityRuntimeFixture.beginSyntheticStage(helper,fixture.hunter,Stage.PARTIAL);
                later(2,()->{partial.finish(helper);if(!complete){ready.run();return;}
                    var full=MonarchAuthorityRuntimeFixture.beginSyntheticStage(helper,fixture.hunter,Stage.COMPLETE);
                    later(2,()->{full.finish(helper);ready.run();});});
            });
        }
        MonarchJudgmentDomain cast(){
            int fatigue=fixture.fatigue();var ability=PowerCatalog.get().abilities().get(MonarchTechniques.JUDGMENT_DOMAIN);
            helper.assertTrue(PowerEngine.castNpc(fixture.hunter,ability)&&fixture.fatigue()>fatigue&&fixture.cooldown(ability.id()),
                    "The NPC's one actual original field is paid through native fatigue and its existing cooldown: "+fixture.diagnostic(ability.id()));
            var fields=helper.getLevel().getEntitiesOfClass(MonarchJudgmentDomain.class,fixture.hunter.getBoundingBox().inflate(8),f->f.ownedBy(fixture.hunter));
            helper.assertTrue(fields.size()==1&&fields.getFirst().leaseValid()&&MonarchJudgmentDomain.ownsPaidSource(fixture.hunter,null),
                    "One original live controller owns the exact committed payment and the additional finite allowances");
            // This case isolates the paid field's async accounting, rather than
            // conflating it with a later unrelated native movement debit. The
            // actual cast, owner, effects, deadlines and strict assertions stay.
            cleanup.add(ControlledNativeDecisionScope.hold(fixture.hunter));
            return fields.getFirst();
        }
        void harmAndPoison(LivingEntity enemy){
            float before=ally.getHealth();helper.assertTrue(ally.hurt(enemy.damageSources().mobAttack(enemy),8)&&ally.getHealth()<before,
                    "A real attributed native hostile hit creates the actual patient wound used by the original Verdict receipt owner");
            helper.assertTrue(ally.addEffect(new MobEffectInstance(MobEffects.POISON,400)),"The ally has one actual removable native negative effect");
        }
        LivingEntity opponent(Vec3 at){var enemy=EntityType.HUSK.create(helper.getLevel());helper.assertTrue(enemy!=null,"A second actual hostile exists");
            prepareTarget(enemy);place(enemy,at);helper.assertTrue(helper.getLevel().addFreshEntity(enemy),"The second hostile enters the native level");extras.add(enemy);return enemy;}
        void prepareTarget(LivingEntity enemy){enemy.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);enemy.setHealth(1024);
            enemy.getAttribute(Attributes.ARMOR).setBaseValue(0);enemy.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0);
            if(enemy instanceof net.minecraft.world.entity.Mob mob)mob.setNoAi(true);enemy.setNoGravity(true);}
        void place(LivingEntity entity,Vec3 at){entity.setPos(at);entity.setDeltaMovement(Vec3.ZERO);entity.fallDistance=0;}
        void later(long ticks,Runnable work){actions.computeIfAbsent(helper.getLevel().getGameTime()+ticks,key->new ArrayList<>()).add(work);}
        void guarded(Runnable work){if(closed)return;try{work.run();}catch(RuntimeException|Error failure){close();throw failure;}}
        void policy(PowerPolicy policy){var server=helper.getLevel().getServer();PowerPolicyServer.update(server,PowerPolicyServer.revision(server),policy);
            helper.assertTrue(PowerPolicyServer.policy(server).equals(policy),"The fixture preserves the original policy owner");}
        void authority(AuthoritySettings settings){var server=helper.getLevel().getServer();var ledger=PowerPolicyServer.authorityLedger(server);if(ledger.settings().equals(settings))return;
            helper.assertTrue(PowerPolicyServer.updateAuthorityLedger(server,PowerPolicyServer.revision(server),ledger,ledger.withSettings(settings)),"The fixture uses the exact durable stage policy owner");}
        void finish(){close();helper.succeed();}
        @Override public void close(){if(closed)return;closed=true;
            PvpBatchFixture.cleanupAll(()->cleanup.forEach(Runnable::run),()->{if(fixture!=null)fixture.close();},()->extras.forEach(LivingEntity::discard),
                    ()->forced.forEach(c->helper.getLevel().setChunkForced(c.x,c.z,false)),()->authority(originalAuthority),()->policy(original),()->{if(registration!=null)registration.close();});}
    }
}
