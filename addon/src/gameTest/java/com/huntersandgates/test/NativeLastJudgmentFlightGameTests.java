package com.huntersandgates.test;

import com.huntersandgates.families.sans.ranged.*;
import com.huntersandgates.monarch.input.MonarchInputArbiter;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.power.NativeCastCommits;
import java.util.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterSkills;

/** Mechanisms begin with the disclosed historical native Job. They do not
 * supply a paid source, movement, renewal, later Authority or stage. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeLastJudgmentFlightGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=500,batch="alpha2_paid_native_flight")
    public static void originalPaidFlightUsesNativeMovementAndRenewsBeforeRelease(GameTestHelper helper){new Run(helper,false).start();}
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=500,batch="alpha2_paid_flight_reserve")
    public static void protectingNativeManaRetiresOnlyTheOriginalFlightPermission(GameTestHelper helper){new Run(helper,true).start();}
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100,batch="alpha2_unfunded_flight")
    public static void copiedFlightShapeAndUnfundedBodyCannotGrantNativeFlight(GameTestHelper helper){
        try(var fixture=TestHunters.unawakened(helper)){
            fixture.observeNativePresences();var owner=fixture.player;
            var original=PowerCatalog.get().abilities().get(RangedFlightRules.ROOT);double mana=HunterMana.current(owner);
            float speed=owner.getAbilities().getFlyingSpeed();boolean prior=owner.mayFly();
            var forged=new PowerCatalog.Ability(original.id(),original.family(),original.name(),original.summary(),original.detail(),original.color(),
                    original.cost(),original.cooldown(),original.tier(),List.of(RangedExecutionDefinitions.FLIGHT),original.requiredMastery());
            helper.assertTrue(!RangedFlightPlanning.available(owner,original)&&RangedNativeAdmission.prepare(owner,original).prepared().isEmpty()
                            &&!PowerEngine.execute(owner,forged),"Copied private movement shape cannot create its missing native Job, skill or debit");
            var body=new RangedFlightController(RangedFlightRegistration.TYPE.get(),helper.getLevel());body.setPos(owner.position());
            helper.assertTrue(helper.getLevel().addFreshEntity(body),"Original unbound negative-fixture body joins");body.tick();
            helper.assertTrue(body.isRemoved()&&owner.mayFly()==prior&&owner.getAbilities().getFlyingSpeed()==speed
                            &&HunterMana.current(owner)==mana&&RangedFlightController.observe(owner).isEmpty(),
                    "An unfunded body cannot alter native flight, speed, bank or ownership");
        }
        helper.succeed();
    }
    private static final class Run implements AutoCloseable {
        final GameTestHelper h;final NativeLastJudgmentFixtures f;final boolean reserve;
        RangedFlightController source;float originalSpeed;int phase,castTick,movements,protectedTick;double protectedBank;
        boolean closed;long gesture;
        Run(GameTestHelper helper,boolean reserve){h=helper;this.reserve=reserve;f=NativeLastJudgmentFixtures.open(helper);}
        void start(){
            h.testInfo.addListener(new GameTestListener(){
                public void testStructureLoaded(GameTestInfo info){}
                public void testPassed(GameTestInfo info,GameTestRunner runner){close();}
                public void testFailed(GameTestInfo info,GameTestRunner runner){close();}
                public void testAddedForRerun(GameTestInfo before,GameTestInfo after,GameTestRunner runner){close();}
            });h.onEachTick(this::tick);
        }
        void tick(){
            if(closed)return;f.tick();var owner=f.player;
            h.assertTrue(owner.isAlive()&&!owner.isCreative()&&!owner.isSpectator()&&!owner.isInvulnerable()&&!owner.noPhysics,
                    "The same native Survival body remains vulnerable and collision-bound");
            if(phase==0){
                var ability=PowerCatalog.get().abilities().get(RangedFlightRules.ROOT);
                if(!f.ready()||!HunterSkills.hasLearned(owner,ability.name()))return;
                h.assertTrue(!owner.mayFly()&&!owner.getAbilities().flying,"Original historical Job is not itself flight permission");
                originalSpeed=owner.getAbilities().getFlyingSpeed();var choices=RangedPreferencesStore.read(owner).preferences().orElseThrow();
                var chosen=new RangedPreferences(choices.revision(),choices.gaster(),choices.bones(),choices.gravity(),RangedPreferences.Utility.LEVITATION,
                        choices.authority(),choices.spending(),0,false);
                h.assertTrue(RangedPreferencesStore.update(owner,choices.revision(),chosen).status()==RangedPreferencesStore.Status.SAVED,
                        "Only normal utility/reserve/automatic-defense choices are selected");
                var receipts=new ArrayList<NativeCastCommits.Receipt>();double before=HunterMana.current(owner);
                try(var observer=NativeCastCommits.observe(owner,1,receipts::add).orElseThrow()){
                    RangedPlayerControls.intent(owner,new MonarchInputArbiter.Intent(MonarchInputArbiter.Action.UTILITY,MonarchInputArbiter.Kind.TAP,++gesture));
                }
                h.assertTrue(receipts.size()==1&&receipts.getFirst().ability()==ability&&receipts.getFirst().paidAmount()>0
                                &&receipts.getFirst().paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA
                                &&before-HunterMana.current(owner)==receipts.getFirst().paidAmount(),
                        "Original utility input must pay one exact native movement admission");
                var bodies=owner.serverLevel().getEntitiesOfClass(RangedFlightController.class,owner.getBoundingBox().inflate(4),s->s.ownedBy(owner));
                h.assertTrue(bodies.size()==1&&bodies.getFirst().fundedActive(),"Exactly one original funded source owns flight");
                source=bodies.getFirst();castTick=owner.server.getTickCount();phase=1;return;
            }
            if(phase==2){
                if(owner.server.getTickCount()==protectedTick)return;
                h.assertTrue(source.isRemoved()&&!owner.mayFly()&&!owner.getAbilities().flying&&RangedFlightController.observe(owner).isEmpty()
                                &&owner.getAbilities().getFlyingSpeed()==originalSpeed&&source.continuingDebits().size()==2,
                        "An unpayable source retires its own native permission before further continuation and restores its owned speed");
                h.assertTrue(HunterMana.current(owner)>=protectedBank,"Retirement cannot charge or lose an extra native interval");
                finish();return;
            }
            var observation=RangedFlightController.observe(owner).orElse(null);
            if(observation==null){h.assertTrue(owner.server.getTickCount()-castTick<=3,"The paid original source must actually enter native flight");return;}
            h.assertTrue(observation.active()&&owner.mayFly()&&owner.getAbilities().flying&&observation.speed()>0
                            &&owner.getAbilities().getFlyingSpeed()==observation.speed()&&!owner.isNoGravity(),
                    "Actual flight uses only the owned native permission and prepaid speed; no gravity or invulnerability override");
            if(movements<4){
                var next=owner.position().add(0,.1,0);
                owner.connection.handleMovePlayer(new ServerboundMovePlayerPacket.PosRot(next.x,next.y,next.z,owner.getYRot(),owner.getXRot(),false));
                movements++;return;
            }
            h.assertTrue(owner.getY()>f.home.y+.2,"Actual ordinary native movement packets lift the original body");
            if(observation.renewals()<2)return;
            var paid=source.continuingDebits();
            h.assertTrue(paid.size()==2&&paid.stream().allMatch(d->d.source().equals(source.getUUID())&&d.paidMana()>0
                            &&d.beforeMana()-d.afterMana()==d.paidMana())
                            &&paid.get(1).nativeTick()-paid.get(0).nativeTick()==RangedFlightRules.INTERVAL_TICKS
                            &&paid.stream().mapToLong(d->d.paidMana()).sum()==observation.upkeepMana(),
                    "Two original positive native debits, exactly one interval apart, precede continuing flight");
            if(reserve){
                protectedBank=HunterMana.current(owner);protectedTick=owner.server.getTickCount();
                var old=RangedPreferencesStore.read(owner).preferences().orElseThrow();
                var selected=new RangedPreferences(old.revision(),old.gaster(),old.bones(),old.gravity(),old.utility(),old.authority(),
                        old.spending(),protectedBank+1000,old.automaticDodge());
                h.assertTrue(RangedPreferencesStore.update(owner,old.revision(),selected).status()==RangedPreferencesStore.Status.SAVED
                                &&HunterMana.current(owner)==protectedBank,"Changing a saved reserve neither drains nor refills native mana");phase=2;return;
            }
            RangedPlayerControls.intent(owner,new MonarchInputArbiter.Intent(MonarchInputArbiter.Action.UTILITY,MonarchInputArbiter.Kind.TAP,++gesture));
            h.assertTrue(source.isRemoved()&&!owner.mayFly()&&!owner.getAbilities().flying
                            &&owner.getAbilities().getFlyingSpeed()==originalSpeed&&RangedFlightController.observe(owner).isEmpty(),
                    "The same native utility toggles off only its original source and restores ordinary flight ownership");
            finish();
        }
        void finish(){
            h.assertTrue(com.huntersandgates.policy.PowerPolicyServer.lastJudgmentInheritance(f.player.server,f.player.getUUID()).isEmpty(),
                    "Paid personal movement never grants Authority or later trial history");close();h.succeed();
        }
        @Override public void close(){if(closed)return;closed=true;try{if(source!=null&&!source.isRemoved())source.discard();}finally{f.close();}}
    }
}
