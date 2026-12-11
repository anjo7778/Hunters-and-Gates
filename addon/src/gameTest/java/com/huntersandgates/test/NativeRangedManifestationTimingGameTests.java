package com.huntersandgates.test;

import com.huntersandgates.families.sans.ranged.*;
import com.huntersandgates.monarch.input.MonarchInputArbiter;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.api.skill.HunterSkills;

/** Actual configured-Alpha2 payment/lifecycle components from the explicitly
 * supplied historical Job holder. No adoption version, Authority certificate,
 * cast funding, controller lease, live MP or native clock is injected. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeRangedManifestationTimingGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=1400,batch="alpha2_manifestation_renew_before_older_source")
    public static void realRenewalPrecedesOlderPersistentWorkUsingBonusCapacity(GameTestHelper helper){
        new TimingRun(helper,false).start();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=1400,batch="alpha2_manifestation_due_reserve_refusal")
    public static void realReserveRefusalEndsTheSourceBeforeDependentWorkWithoutRefund(GameTestHelper helper){
        new TimingRun(helper,true).start();
    }

    private static final class TimingRun implements AutoCloseable {
        final GameTestHelper helper;
        final NativeLastJudgmentFixtures fixture;
        final boolean refusal;
        final List<NativeCastCommits.Receipt> entries=new ArrayList<>();
        final List<String> dueEntityOrder=new ArrayList<>();
        final Consumer<ServerTickEvent.Pre> pre=this::beforeEntities;
        final Consumer<ServerTickEvent.Post> post=this::afterServer;
        final Consumer<EntityTickEvent.Pre> entityPre=this::beforeEntity;
        final Consumer<EntityTickEvent.Post> entityPost=this::afterEntity;
        RangedManifestationController manifestation;
        RangedGasterController gaster;
        RangedBoneController bones;
        Ravager target;
        RangedManifestationController.DamageBoost retainedBoost;
        Throwable callbackFailure;
        int phase,entryTick=-1,dueTick=-1,baseBones,bonusBones,refusalCooldown;
        boolean closed,preObserved,olderSourceObserved,olderSourceSurvived,manifestationEntityObserved,reserveInstalled;
        double refusalMana;
        FamilyExecution.ManifestationDebit renewal;

        TimingRun(GameTestHelper helper,boolean refusal){
            this.helper=helper;this.refusal=refusal;fixture=NativeLastJudgmentFixtures.open(helper);
        }
        void start(){
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,ServerTickEvent.Pre.class,pre);
            NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class,post);
            NeoForge.EVENT_BUS.addListener(EntityTickEvent.Pre.class,entityPre);
            NeoForge.EVENT_BUS.addListener(EntityTickEvent.Post.class,entityPost);
            helper.testInfo.addListener(new GameTestListener(){
                public void testStructureLoaded(GameTestInfo info){}
                public void testPassed(GameTestInfo info,GameTestRunner runner){close();}
                public void testFailed(GameTestInfo info,GameTestRunner runner){close();}
                public void testAddedForRerun(GameTestInfo old,GameTestInfo next,GameTestRunner runner){close();}
            });
            helper.onEachTick(this::tick);
        }
        void tick(){
            if(closed)return;
            if(callbackFailure!=null)helper.fail("Original native timing observation failed: "+callbackFailure);
            fixture.tick();var player=fixture.player;
            helper.assertTrue(player.isAlive()&&!player.isRemoved()&&!player.isCreative()&&!player.isSpectator(),
                    "The actual paid Survival body remains alive; no native resource or clock reset occurs");
            if(phase==0){
                if(!fixture.ready()||!learned("gaster_blaster")||!learned("bone_barrage")||!learned(RangedManifestationRules.ROOT))return;
                prepareChoices();
                var development=RangedEarnedDevelopment.current(player);baseBones=development.bonePoints;
                bonusBones=RangedManifestationRules.enhancedCapacity(baseBones,384,RangedManifestationRules.Intensity.LOW);
                helper.assertTrue(development==RangedDevelopmentLimits.INTERMEDIATE&&baseBones==8&&bonusBones==9,
                        "Only the original level40 historical native Job baseline is present; no mastery or Authority is supplied");
                if(!refusal)prepareTarget();
                entryTick=player.server.getTickCount();dueTick=entryTick+RangedManifestationRules.INTERVAL_TICKS;
                double before=HunterMana.current(player);
                try(var watch=NativeCastCommits.observe(player,1,entries::add).orElseThrow()){
                    if(!refusal)RangedPlayerControls.intent(player,new MonarchInputArbiter.Intent(
                            MonarchInputArbiter.Action.PERSISTENT,MonarchInputArbiter.Kind.PRESS,1));
                    var original=PowerCatalog.get().abilities().get(RangedManifestationRules.ROOT);
                    helper.assertTrue(HunterAbilityRegistry.cast(player,original.name()),"The original learned Manifestation root pays its native entry");
                }
                helper.assertTrue(entries.size()==(refusal?1:2)&&entries.stream().allMatch(r->
                                r.paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA&&r.paidAmount()>0&&!r.borrowed()
                                        &&r.actorId().equals(player.getUUID()))
                                &&before-HunterMana.current(player)==entries.stream().mapToInt(NativeCastCommits.Receipt::paidAmount).sum(),
                        "The original registry commits exactly the requested positive native entry debits");
                manifestation=onlyManifestation();
                if(!refusal){
                    var originals=player.serverLevel().getEntitiesOfClass(RangedGasterController.class,player.getBoundingBox().inflate(64),s->s.ownedBy(player));
                    helper.assertTrue(originals.size()==1&&originals.getFirst().persistent(),"The ordinary persistent input creates one actual paid Gaster source");
                    gaster=originals.getFirst();
                    helper.assertTrue(gaster.getId()<manifestation.getId(),"The dependent source really precedes Manifestation in native creation order");
                }
                phase=1;return;
            }
            if(phase==1){
                var live=RangedManifestationController.observe(player).orElse(null);
                if(live==null)return;
                helper.assertTrue(live.active()&&live.continuingPayments()==0&&live.paidThroughNativeTick()==dueTick,
                        "The first actual entry funds exactly its original twenty-native-tick interval");
                retainedBoost=PowerCombat.manifestationBoost(player,100).orElseThrow();
                if(!refusal){
                    helper.assertTrue(RangedEarnedDevelopment.limits(player,RangedEarnedDevelopment.current(player)).bones()==bonusBones,
                            "One current paid Low source provides the ninth bone point");
                    var original=PowerCatalog.get().abilities().get("bone_barrage");double before=HunterMana.current(player);
                    var paid=new ArrayList<NativeCastCommits.Receipt>();
                    try(var watch=NativeCastCommits.observe(player,1,paid::add).orElseThrow()){
                        helper.assertTrue(HunterAbilityRegistry.cast(player,original.name()),"The original paid Bone root admits the exact nine-point wave");
                    }
                    helper.assertTrue(paid.size()==1&&paid.getFirst().paidAmount()>0&&before-HunterMana.current(player)==paid.getFirst().paidAmount(),
                            "Bonus capacity never substitutes for the bone attack's own positive native debit");
                    var originals=player.serverLevel().getEntitiesOfClass(RangedBoneController.class,player.getBoundingBox().inflate(64),s->s.ownedBy(player));
                    helper.assertTrue(originals.size()==1,"One original finite bone source owns the bonus occupancy");bones=originals.getFirst();
                    helper.assertTrue(RangedCombatRuntime.current(player).orElseThrow().capacity().occupied().bones()==bonusBones,
                            "Actual paid occupied capacity exceeds the unenhanced limit at the renewal boundary");
                    // Pause requests affect future volleys only. The already
                    // paid charge and continuing native maintenance remain.
                    RangedPlayerControls.intent(player,new MonarchInputArbiter.Intent(
                            MonarchInputArbiter.Action.PERSISTENT,MonarchInputArbiter.Kind.PRESS,2));
                    helper.assertTrue(gaster.paused(),"Ordinary deployment pause retains its paid source and upkeep");
                }
                phase=2;return;
            }
            if(player.server.getTickCount()<=dueTick)return;
            helper.assertTrue(preObserved,"The actual native server Pre phase was observed at the exact paid deadline");
            if(refusal){
                helper.assertTrue(reserveInstalled&&manifestation.isRemoved()&&manifestation.continuingDebits().isEmpty()
                                &&RangedManifestationController.observe(player).isEmpty()&&!retainedBoost.current()
                                &&PowerCombat.manifestationBoost(player,100).isEmpty(),
                        "A real reserve refusal closes the old funded source without later free output or a forged renewal");
                helper.assertTrue(RangedCombatRuntime.current(player).orElseThrow().capacity().occupied().sources()==0,
                        "Failed upkeep releases its original shared source capacity");
            }else{
                helper.assertTrue(olderSourceObserved&&olderSourceSurvived&&manifestationEntityObserved
                                &&dueEntityOrder.equals(List.of("gaster","manifestation")),
                        "The older Gaster actually ticks first, survives, and never depends on Manifestation entity ordering");
                helper.assertTrue(renewal!=null&&manifestation.continuingDebits().size()==1
                                &&manifestation.continuingDebits().getFirst()==renewal,
                        "The later Manifestation entity tick cannot repeat the real Pre-phase debit");
                helper.assertTrue(bones!=null&&!bones.isRemoved()&&RangedCombatRuntime.current(player).orElseThrow().capacity().occupied().bones()==bonusBones,
                        "The native regression still uses actual occupied bonus capacity; it did not evade the case by retiring the wave");
            }
            helper.assertTrue(RangedJobTrial.completedNativeJob(player)
                            &&PowerPolicyServer.lastJudgmentInheritance(player.server,player.getUUID()).isEmpty(),
                    "Payment timing does not manufacture an earned encounter or later Authority");
            close();helper.succeed();
        }
        boolean learned(String id){var ability=PowerCatalog.get().abilities().get(id);return ability!=null&&HunterSkills.hasLearned(fixture.player,ability.name());}
        void prepareChoices(){
            var old=RangedPreferencesStore.read(fixture.player).preferences().orElseThrow();
            var next=new RangedPreferences(old.revision(),new RangedPreferences.Gaster(RangedPreferences.Formation.WING,
                    RangedPreferences.Firing.SINGLE,RangedPreferences.BlasterType.STANDARD,1,.05,
                    RangedPreferences.Targeting.AUTO,RangedPreferences.Persistence.FOLLOW),
                    new RangedPreferences.Bones(RangedPreferences.BonePattern.WAVE,RangedPreferences.RandomStyle.TACTICAL,
                            RangedPreferences.BoneSize.STANDARD,RangedPreferences.BoneColor.WHITE,9,.05),
                    old.gravity(),old.utility(),RangedPreferences.Authority.MANIFESTATION,RangedPreferences.Spending.BALANCED,0,false);
            helper.assertTrue(RangedPreferencesStore.update(fixture.player,old.revision(),next).status()==RangedPreferencesStore.Status.SAVED,
                    "Only ordinary character-owned manual choices are saved; no source or payment is stored");
        }
        void prepareTarget(){
            // Disposable flat corridor keeps the payment test independent of
            // normal-world terrain. The hostile retains native AI and health.
            for(int x=0;x<=11;x++)for(int z=0;z<=24;z++){
                helper.setBlock(new BlockPos(x,2,z),Blocks.STONE);
                for(int y=3;y<=7;y++)helper.setBlock(new BlockPos(x,y,z),Blocks.AIR);
            }
            target=EntityType.RAVAGER.create(helper.getLevel());helper.assertTrue(target!=null,"Original native hostile target");
            target.setPos(fixture.home.add(0,0,16));target.setPersistenceRequired();
            helper.assertTrue(helper.getLevel().addFreshEntity(target)&&!target.isNoAi()&&!target.isInvulnerable()
                            &&!target.isNoGravity()&&!target.noPhysics,"Target uses original native health, AI and collision");
        }
        RangedManifestationController onlyManifestation(){
            var originals=fixture.player.serverLevel().getEntitiesOfClass(RangedManifestationController.class,
                    fixture.player.getBoundingBox().inflate(4),s->s.ownedBy(fixture.player));
            helper.assertTrue(originals.size()==1,"One original native paid Manifestation body");return originals.getFirst();
        }
        void beforeEntities(ServerTickEvent.Pre event){
            if(closed||entryTick<0||event.getServer()!=fixture.player.server||event.getServer().getTickCount()!=dueTick)return;
            observe(()->{
                preObserved=true;
                if(refusal){
                    require(reserveInstalled&&manifestation.isRemoved()&&manifestation.continuingDebits().isEmpty(),
                            "Unpayable upkeep must retire before any dependent world entity ticks");
                    require(HunterMana.current(fixture.player)==refusalMana
                                    &&AbilityCooldowns.remainingTicks(fixture.player,"huntersgates",RangedManifestationRules.ROOT)==refusalCooldown,
                            "Actual failed upkeep neither charges, refunds nor rewinds the original native cooldown");
                }else{
                    var receipts=manifestation.continuingDebits();require(receipts.size()==1,"Exactly one real renewal must precede world work");
                    renewal=receipts.getFirst();require(renewal.nativeTick()==dueTick&&renewal.paidMana()>0
                                    &&renewal.beforeMana()-renewal.afterMana()==renewal.paidMana(),
                            "The early interval has an exact positive native bank debit at its original deadline");
                    require(RangedManifestationController.observe(fixture.player).orElseThrow().active(),"A paid current interval must already be active");
                }
            });
        }
        void beforeEntity(EntityTickEvent.Pre event){
            if(closed||refusal||entryTick<0||fixture.player.server.getTickCount()!=dueTick)return;
            if(event.getEntity()==gaster)observe(()->{
                dueEntityOrder.add("gaster");olderSourceObserved=true;
                require(preObserved&&renewal!=null&&gaster.continuingDebits().isEmpty(),
                        "The original Manifestation debit is observed before this older source's first upkeep");
                require(RangedCombatRuntime.current(fixture.player).orElseThrow().capacity().occupied().bones()==bonusBones,
                        "The older source faces genuine over-base occupied capacity at its actual native tick");
            });
            else if(event.getEntity()==manifestation)dueEntityOrder.add("manifestation");
        }
        void afterEntity(EntityTickEvent.Post event){
            if(closed||refusal||entryTick<0||fixture.player.server.getTickCount()!=dueTick)return;
            if(event.getEntity()==gaster)observe(()->{
                var receipts=gaster.continuingDebits();require(!gaster.isRemoved()&&gaster.fundedActive()&&receipts.size()==1,
                        "Older persistent source must survive its real same-tick maintenance under renewed bonus capacity");
                var paid=receipts.getFirst();require(paid.nativeTick()==dueTick&&paid.paidMana()>0
                                &&paid.beforeMana()-paid.afterMana()==paid.paidMana(),"The persistent source still pays its own exact native maintenance");
                olderSourceSurvived=true;
            });
            else if(event.getEntity()==manifestation)observe(()->{
                require(manifestation.continuingDebits().size()==1&&manifestation.continuingDebits().getFirst()==renewal,
                        "Entity work cannot debit again after the original early renewal");manifestationEntityObserved=true;
            });
        }
        void afterServer(ServerTickEvent.Post event){
            if(closed||!refusal||entryTick<0||event.getServer()!=fixture.player.server||event.getServer().getTickCount()!=dueTick-1)return;
            observe(()->{
                require(manifestation!=null&&RangedManifestationController.observe(fixture.player).orElseThrow().active(),
                        "The funded first interval remains active before the protected-reserve choice");
                refusalMana=HunterMana.current(fixture.player);
                var old=RangedPreferencesStore.read(fixture.player).preferences().orElseThrow();
                var protectedBank=new RangedPreferences(old.revision(),old.gaster(),old.bones(),old.gravity(),old.utility(),
                        old.authority(),old.spending(),refusalMana,old.automaticDodge());
                require(RangedPreferencesStore.update(fixture.player,old.revision(),protectedBank).status()==RangedPreferencesStore.Status.SAVED,
                        "Ordinary reserve preference protects the actual remaining bank without writing MP");
                refusalCooldown=AbilityCooldowns.remainingTicks(fixture.player,"huntersgates",RangedManifestationRules.ROOT);
                require(HunterMana.current(fixture.player)==refusalMana,"Changing reserve is not a native resource mutation");reserveInstalled=true;
            });
        }
        void observe(Runnable callback){try{callback.run();}catch(RuntimeException|Error failure){if(callbackFailure==null)callbackFailure=failure;}}
        static void require(boolean condition,String reason){if(!condition)throw new AssertionError(reason);}
        @Override public void close(){
            if(closed)return;closed=true;
            NeoForge.EVENT_BUS.unregister(pre);NeoForge.EVENT_BUS.unregister(post);NeoForge.EVENT_BUS.unregister(entityPre);NeoForge.EVENT_BUS.unregister(entityPost);
            try{
                if(gaster!=null&&!gaster.isRemoved())gaster.discard();if(bones!=null&&!bones.isRemoved())bones.discard();
                if(manifestation!=null&&!manifestation.isRemoved())manifestation.discard();if(target!=null&&!target.isRemoved())target.discard();
            }finally{fixture.close();}
        }
    }
}
