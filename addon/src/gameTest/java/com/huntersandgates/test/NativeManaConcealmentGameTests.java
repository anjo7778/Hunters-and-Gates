package com.huntersandgates.test;

import com.huntersandgates.evolution.combat.ManaConcealmentRules;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerEvolution;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerAbilities;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.progression.PowerProgression;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;
import static com.huntersandgates.test.NativeSupernaturalCombatGameTests.PolicyScope;

/** Original native payments, target selection and health damage; no minted concealment proof. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeManaConcealmentGameTests {
    private static final String VEIL=ManaConcealmentRules.ID,SENSE="telepathy_1";
    private NativeManaConcealmentGameTests() {}

    @GameTest(template="formation_arena",batch="huntersgates_mana_concealment_admission",setupTicks=4,timeoutTicks=60)
    public static void concealmentRequiresEarnedMasteryIndependentPolicyAndOneRealNativePayment(GameTestHelper h) {
        try(var scope=new PolicyScope(h,false);var actor=prepare(h,"nen",PowerMastery.BEGINNER,8,8);
            var guarded=prepare(h,"nen",PowerMastery.INTERMEDIATE,12,8)) {
            var receipts=new ArrayList<NativeCastCommits.Receipt>();
            try(var watch=NativeCastCommits.observe(actor.player,40,receipts::add).orElseThrow()) {
                double mana=HunterMana.current(actor.player);
                cast(actor,VEIL);
                h.assertTrue(!PowerEvolution.canUse(actor.player,ability(VEIL))&&!NativeHunterAccess.hasLearned(actor.player,ability(VEIL).name())
                        &&receipts.isEmpty()&&!PowerRuntime.manaVeiled(actor.player)&&HunterMana.current(actor.player)==mana,
                        "Disabled installation neither learns, pays for nor creates concealment");
                scope.enabled(true);PowerProfiles.ensureAwakening(actor.player);cast(actor,VEIL);
                h.assertTrue(!PowerEvolution.canUse(actor.player,ability(VEIL))&&receipts.isEmpty(),"A Beginner cannot obtain the Intermediate expression from enabling the policy");
                mastery(h,actor,"nen",PowerMastery.INTERMEDIATE);
                h.assertTrue(NativeHunterAccess.hasLearned(actor.player,ability(VEIL).name())&&!PowerEngine.execute(actor.player,ability(VEIL))
                        &&!PowerRuntime.manaVeiled(actor.player),"Earned learning cannot let a direct engine call mint its native payment");
                actor.state().MP=0;cast(actor,VEIL);
                h.assertTrue(receipts.isEmpty()&&!PowerRuntime.manaVeiled(actor.player)&&HunterMana.current(actor.player)==0,
                        "Insufficient original mana creates no concealment or receipt");
                actor.state().MP=HunterMana.maximum(actor.player);actor.player.setGameMode(GameType.CREATIVE);cast(actor,VEIL);
                h.assertTrue(receipts.isEmpty()&&!PowerRuntime.manaVeiled(actor.player),"A free creative execution cannot supply a paid concealment lease");
                actor.player.setGameMode(GameType.SURVIVAL);PowerProfiles.ensureAwakening(actor.player);
                PowerProfiles.ensureAwakening(guarded.player);cast(guarded,"nen_1");
                int guardStates=PowerRuntime.activeCount(guarded.player);double guardMana=HunterMana.current(guarded.player);cast(guarded,VEIL);
                h.assertTrue(guardStates>0&&!PowerRuntime.manaVeiled(guarded.player)&&PowerRuntime.activeCount(guarded.player)==guardStates
                        &&HunterMana.current(guarded.player)==guardMana,"An existing native defense must settle; denied concealment neither removes it nor spends another cost");
                paid(h,actor,receipts);
                double after=HunterMana.current(actor.player);cast(actor,VEIL);
                h.assertTrue(receipts.size()==1&&HunterMana.current(actor.player)==after&&PowerRuntime.activeCount(actor.player)==1,
                        "Repeated input preserves the one original cost, cooldown and timed owner");
                scope.enabled(false);
                h.assertTrue(!PowerRuntime.manaVeiled(actor.player)&&!PowerEvolution.canUse(actor.player,ability(VEIL)),
                        "Policy withdrawal immediately invalidates the physical signal projection without returning mana");
            }
        }h.succeed();
    }

    @GameTest(template="formation_arena",batch="huntersgates_mana_concealment_interrupt",setupTicks=4,timeoutTicks=70)
    public static void realDamageAndPaidExpressionsEndConcealmentWhileCanceledHitsCannot(GameTestHelper h) {
        try(var scope=new PolicyScope(h,true);var injured=prepare(h,"nen",PowerMastery.INTERMEDIATE,6,8);
            var expressive=prepare(h,"nen",PowerMastery.INTERMEDIATE,10,8)) {
            var enemy=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(6,2,11));enemy.setNoAi(true);enemy.setNoGravity(true);
            try {
                var receipts=new ArrayList<NativeCastCommits.Receipt>();
                try(var watch=NativeCastCommits.observe(injured.player,40,receipts::add).orElseThrow()) {
                    paid(h,injured,receipts);
                    injured.player.getAttribute(Attributes.ARMOR).setBaseValue(0);injured.player.getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(0);
                    Consumer<LivingIncomingDamageEvent> veto=event->{if(event.getEntity()==injured.player&&event.getSource().getEntity()==enemy)event.setCanceled(true);};
                    NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,false,LivingIncomingDamageEvent.class,veto);
                    float before=injured.player.getHealth();
                    try {injured.player.hurt(injured.player.damageSources().mobAttack(enemy),4);} finally {NeoForge.EVENT_BUS.unregister(veto);}
                    h.assertTrue(injured.player.getHealth()==before&&PowerRuntime.manaVeiled(injured.player),"A canceled native hit does not fabricate revealing health damage");
                    h.assertTrue(injured.player.hurt(injured.player.damageSources().mobAttack(enemy),4)
                            &&injured.player.getHealth()<before&&!PowerRuntime.manaVeiled(injured.player)
                            &&AbilityCooldowns.isOnCooldown(injured.player,"huntersgates",VEIL),
                            "An actual hostile native injury ends concentration while retaining its paid cooldown");
                }
                var expressions=new ArrayList<NativeCastCommits.Receipt>();
                try(var watch=NativeCastCommits.observe(expressive.player,40,expressions::add).orElseThrow()) {
                    paid(h,expressive,expressions);double before=HunterMana.current(expressive.player);cast(expressive,"nen_1");
                    h.assertTrue(expressions.size()==2&&expressions.getLast().abilityId().equals("nen_1")
                            &&HunterMana.current(expressive.player)==before-expressions.getLast().paidAmount()
                            &&!PowerRuntime.manaVeiled(expressive.player)&&PowerRuntime.activeCount(expressive.player)>0,
                            "A later actual paid expression ends only the veil and retains its original useful defense");
                }
            }finally{enemy.discard();}
        }h.succeed();
    }

    @GameTest(template="formation_arena",batch="huntersgates_mana_concealment_sprint",setupTicks=4,timeoutTicks=60)
    public static void actualSprintingAndNativeOwnerTicksRetireTheOriginalConcealmentLease(GameTestHelper h) {
        var scope=new PolicyScope(h,true);var moving=prepare(h,"nen",PowerMastery.INTERMEDIATE,8,8);
        var receipts=new ArrayList<NativeCastCommits.Receipt>();var watch=NativeCastCommits.observe(moving.player,40,receipts::add).orElseThrow();
        var registration=PvpBatchFixture.observe(h,false,()->{watch.close();PowerCombat.clear(moving.player);moving.close();scope.close();});
        try {
            paid(h,moving,receipts);moving.player.setSprinting(true);
            h.assertTrue(!PowerRuntime.manaVeiled(moving.player),"Actual sprinting makes concentration invalid immediately");
            moving.player.setSprinting(false);
            h.assertTrue(!PowerRuntime.manaVeiled(moving.player)&&PowerRuntime.activeCount(moving.player)==0,
                    "Reversing an already observed invalid condition in the same action cannot revive its spent lease");
            h.runAfterDelay(2,()->{try{
                moving.player.setSprinting(false);
                h.assertTrue(!PowerRuntime.manaVeiled(moving.player)&&PowerRuntime.activeCount(moving.player)==0,
                        "Actual original owner ticks retire the invalid lease; stopping the sprint cannot revive it");
                h.succeed();
            }finally{registration.close();}});
        }catch(RuntimeException|Error failure){registration.close();throw failure;}
    }

    @GameTest(template="formation_arena",batch=PvpBatchFixture.CONCEALMENT_BATCH,setupTicks=4,timeoutTicks=270)
    public static void originalPaidSensingUsesMasteryAndCloseContactCountersThenVeilExpiresOnNativeTicks(GameTestHelper h) {
        new SensingTrial(h).start();
    }

    private static final class SensingTrial {
        final GameTestHelper h;final List<TestHunters> actors=new ArrayList<>();final List<NativeCastCommits.Subscription> watches=new ArrayList<>();
        final List<List<NativeCastCommits.Receipt>> receipts=new ArrayList<>();PolicyScope scope;PvpBatchFixture.Registration registration;boolean closed;
        SensingTrial(GameTestHelper h){this.h=h;}
        void start(){
            registration=PvpBatchFixture.observe(h,true,this::close);
            try {
                scope=new PolicyScope(h,true);
                int[][] positions={{8,8},{8,14},{12,12},{4,12}};
                PowerMastery[] stages={PowerMastery.INTERMEDIATE,PowerMastery.BEGINNER,PowerMastery.INTERMEDIATE,PowerMastery.ADVANCED};
                for(int i=0;i<4;i++){
                    var f=TestHunters.opposing(h);actors.add(f);f.observeNativePresences();f.observeNativePlayerTicks();
                    configure(h,f,i==0?"nen":"telepathy",stages[i],positions[i][0],positions[i][1]);f.acknowledgeNativeTeleports();
                    receipts.add(new ArrayList<NativeCastCommits.Receipt>());
                }
                h.runAfterDelay(65,()->guard(this::sense));
            }catch(RuntimeException|Error failure){close();throw failure;}
        }
        void sense(){
            var hidden=actors.getFirst();
            // Disclosed starting mana, after real native network/player ticks
            // initialize capacity and consume spawn grace. No manual player
            // ticks, post-cast refill or status removal advances this trial.
            for(var actor:actors){
                double maximum=HunterMana.maximum(actor.player);
                h.assertTrue(Double.isFinite(maximum)&&maximum>0&&actor.state().Mana==maximum,
                        "Actual network/player ticks initialized native mana: cached="+actor.state().Mana+" maximum="+maximum);
                actor.state().MP=maximum;
            }
            for(int i=0;i<actors.size();i++)watches.add(NativeCastCommits.observe(actors.get(i).player,200,receipts.get(i)::add).orElseThrow());
            for(int i=1;i<4;i++)h.assertTrue(NativeHunterAccess.isValidTarget(actors.get(i).player,hidden.player)
                    &&actors.get(i).player.hasLineOfSight(hidden.player)&&actors.get(i).player.distanceToSqr(hidden.player)>4,
                    "Each real logged-in opposing Hunter passes original PvP, distance and visibility gates after actual spawn grace");
            paid(h,hidden,receipts.getFirst());
            double health=hidden.player.getHealth(),mana=HunterMana.current(hidden.player);
            for(int i=1;i<=2;i++){
                var sensor=actors.get(i);double before=HunterMana.current(sensor.player);cast(sensor,SENSE);
                h.assertTrue(receipts.get(i).size()==1&&HunterMana.current(sensor.player)==before-receipts.get(i).getFirst().paidAmount()
                        &&!hidden.player.hasEffect(MobEffects.GLOWING)&&PowerRuntime.manaVeiled(hidden.player),
                        "A real paid lower/equal-mastered sense marks its other visible hostiles without discovering the concealed native target");
            }
            var stronger=actors.get(3);double before=HunterMana.current(stronger.player);cast(stronger,SENSE);
            h.assertTrue(receipts.get(3).size()==1&&HunterMana.current(stronger.player)==before-receipts.get(3).getFirst().paidAmount()
                    &&hidden.player.hasEffect(MobEffects.GLOWING)&&PowerRuntime.manaVeiled(hidden.player)
                    &&hidden.player.getHealth()==health&&HunterMana.current(hidden.player)==mana,
                    "Strictly stronger actual sensing discovers the target without damage, a second concealed-resource debit or loss of original ownership");
            h.runAfterDelay(103,()->guard(()->{
                h.assertTrue(PowerRuntime.manaVeiled(hidden.player)&&!hidden.player.hasEffect(MobEffects.GLOWING),
                        "The original observed mark expires naturally while the longer paid veil remains: veiled="+PowerRuntime.manaVeiled(hidden.player)+" active="+PowerRuntime.activeCount(hidden.player)+" glow="+(hidden.player.hasEffect(MobEffects.GLOWING)?hidden.player.getEffect(MobEffects.GLOWING).getDuration():-1)+" playerTick="+hidden.player.tickCount+" gameTime="+h.getLevel().getGameTime());
                var near=actors.get(1);place(h,near,8,9);near.acknowledgeNativeTeleports();
                double prior=HunterMana.current(near.player);cast(near,SENSE);
                h.assertTrue(receipts.get(1).size()==2&&HunterMana.current(near.player)==prior-receipts.get(1).getLast().paidAmount()
                        &&hidden.player.hasEffect(MobEffects.GLOWING)&&PowerRuntime.manaVeiled(hidden.player),
                        "Within two actual blocks, the original lower-mastered paid sense counters concealment");
                h.runAfterDelay(60,()->guard(()->{
                    h.assertTrue(!PowerRuntime.manaVeiled(hidden.player)&&PowerRuntime.activeCount(hidden.player)==0
                            &&AbilityCooldowns.isOnCooldown(hidden.player,"huntersgates",VEIL)&&receipts.getFirst().size()==1,
                            "Actual server ticks expire the one finite lease without renewing payment or shortening the original cooldown");
                    h.succeed();close();
                }));
            }));
        }
        void guard(Runnable action){try{action.run();}catch(RuntimeException|Error failure){close();throw failure;}}
        void close(){if(closed)return;closed=true;watches.forEach(NativeCastCommits.Subscription::close);for(var f:actors){PowerCombat.clear(f.player);f.close();}
            if(scope!=null)scope.close();if(registration!=null)registration.close();}
    }

    static TestHunters prepare(GameTestHelper h,String family,PowerMastery stage,int x,int z){
        var f=TestHunters.awakened(h);configure(h,f,family,stage,x,z);h.getLevel().addNewPlayer(f.player);
        // Native setup grace is consumed only for the synchronous component fixtures above.
        // The opposing sensory trial instead logs in and waits actual server ticks.
        for(int i=0;i<61;i++)f.player.tick();f.acknowledgeNativeTeleports();f.state().MP=HunterMana.maximum(f.player);return f;
    }
    static void configure(GameTestHelper h,TestHunters f,String family,PowerMastery stage,int x,int z){
        place(h,f,x,z);f.player.setNoGravity(true);f.state().Intelligence=100;
        PowerProfiles.assignForTest(f.player,PowerFamily.fromId(family).orElseThrow());mastery(h,f,family,stage);
        f.state().MP=HunterMana.maximum(f.player);net.solocraft.util.CooldownManager.set(f.player,"mana_refresh",12000);
    }
    static void mastery(GameTestHelper h,TestHunters f,String family,PowerMastery stage){
        var portfolio=PowerProgression.get(f.player).orElseThrow();var progress=portfolio.families().get(family);
        var next=portfolio.progress(family,progress.preserveLegacy(stage,progress.legacyAbilities()));
        if(!next.equals(portfolio))h.assertTrue(PowerProgression.updatePlayer(f.player,portfolio.revision(),next),"Controlled existing mastery prerequisite is installed on the original profile");
        PowerProfiles.ensureAwakening(f.player);
    }
    static void place(GameTestHelper h,TestHunters actor,int x,int z){
        var point=h.absolutePos(new BlockPos(x,2,z));actor.player.connection.teleport(point.getX()+.5,point.getY(),point.getZ()+.5,0,0);
        actor.player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
    }
    static PowerCatalog.Ability ability(String id){return PowerCatalog.get().abilities().get(id);}
    static void cast(TestHunters actor,String id){HunterAbilityRegistry.cast(actor.player,PowerAbilities.byId(id).name());}
    static void paid(GameTestHelper h,TestHunters actor,List<NativeCastCommits.Receipt> receipts){
        double before=HunterMana.current(actor.player);int count=receipts.size();cast(actor,VEIL);
        h.assertTrue(receipts.size()==count+1&&receipts.getLast().abilityId().equals(VEIL)
                &&receipts.getLast().paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA&&receipts.getLast().paidAmount()>0
                &&HunterMana.current(actor.player)==before-receipts.getLast().paidAmount()&&PowerRuntime.manaVeiled(actor.player)
                &&PowerRuntime.activeCount(actor.player)==1&&AbilityCooldowns.isOnCooldown(actor.player,"huntersgates",VEIL)
                &&!actor.player.isInvisible(),"One real registry cast owns the exact original mana debit, cooldown and finite non-invisible concealment lease: receipts="+receipts.size()+" prior="+count
                        +" paid="+(receipts.size()>count?receipts.getLast().paidAmount():-1)+" beforeMana="+before+" afterMana="+HunterMana.current(actor.player)
                        +" veiled="+PowerRuntime.manaVeiled(actor.player)+" active="+PowerRuntime.activeCount(actor.player)
                        +" cooldown="+AbilityCooldowns.remainingTicks(actor.player,"huntersgates",VEIL)+" invisible="+actor.player.isInvisible()
                        +" mastery="+PowerProgression.effective(actor.player,"nen")+" admitted="+PowerEvolution.canUse(actor.player,ability(VEIL))
                        +" learned="+NativeHunterAccess.hasLearned(actor.player,ability(VEIL).name())+" free="+HunterMana.isFree(actor.player)
                        +" continuing="+com.huntersandgates.evolution.combat.ManaConcealmentRuntime.continues(actor.player)
                        +" family="+PowerProfiles.family(actor.player)+" sprint="+actor.player.isSprinting()+" sleeping="+actor.player.isSleeping()
                        +" usingItem="+actor.player.isUsingItem()+" passenger="+actor.player.isPassenger()+" nativeTick="+actor.player.tickCount);
    }
}
