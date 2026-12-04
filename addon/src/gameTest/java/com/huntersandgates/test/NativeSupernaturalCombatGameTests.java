package com.huntersandgates.test;

import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.evolution.EvolutionPolicy;
import com.huntersandgates.evolution.EvolutionPolicyData;
import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.evolution.combat.SupernaturalCombatRuntime;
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
import com.nexshey.huntersociety.combat.HunterCombatAIManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Real native payments and server ticks, with no receipt issuer, replacement damage or fake death. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeSupernaturalCombatGameTests {
    private static final String PRESSURE="reinforcement_presence",BREAK=SupernaturalCombatRuntime.LIMIT_BREAK;
    private NativeSupernaturalCombatGameTests() {}

    @GameTest(template="formation_arena",batch="huntersgates_supernatural_pressure",setupTicks=4,timeoutTicks=110)
    public static void optionalPressureRequiresPaymentAwarenessAndStrengthAndReleasesOnlyItsStatuses(GameTestHelper h){
        var scope=new PolicyScope(h,false);var f=prepare(h,"reinforcement",PowerMastery.EXPERT);
        var bodies=new ArrayList<LivingEntity>();var receipts=new ArrayList<NativeCastCommits.Receipt>();
        var watch=NativeCastCommits.observe(f.player,100,receipts::add).orElseThrow();
        var registration=PvpBatchFixture.observe(h,false,()->{watch.close();bodies.forEach(LivingEntity::discard);PowerCombat.clear(f.player);f.close();scope.close();});
        try{
            h.assertTrue(!PowerEvolution.canUse(f.player,ability(PRESSURE))&&!PowerEvolution.canUse(f.player,ability(BREAK))
                    &&!NativeHunterAccess.hasLearned(f.player,ability(PRESSURE).name())
                    &&!NativeHunterAccess.hasLearned(f.player,ability(BREAK).name()),"Installing the catalog neither learns nor admits disabled optional techniques");
            double baseline=HunterMana.current(f.player);cast(f,PRESSURE);
            h.assertTrue(receipts.isEmpty()&&PowerRuntime.activeCount(f.player)==0&&HunterMana.current(f.player)==baseline,"Disabled registry invocation has no payment or active effect");
            scope.enabled(true);PowerProfiles.ensureAwakening(f.player);
            h.assertTrue(NativeHunterAccess.hasLearned(f.player,ability(PRESSURE).name()),"Enabling the world feature admits an already-earned Expert technique through original learning");
            f.state().Vitality=1000;f.state().Strength=1000;f.player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);f.player.setHealth(1000);
            var weak=hostile(h,f.player,8,11,20);bodies.add(weak);
            var resilient=hostile(h,f.player,10,10,1024);resilient.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(2048);
            resilient.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);bodies.add(resilient);
            var concealed=hostile(h,f.player,6,10,20);concealed.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY,200));bodies.add(concealed);
            var covered=hostile(h,f.player,12,8,20);bodies.add(covered);
            for(int y=2;y<6;y++)for(int z=7;z<=10;z++)h.setBlock(new BlockPos(11,y,z),Blocks.STONE);
            var ally=h.spawnWithNoFreeWill(EntityType.WOLF,new BlockPos(7,2,8));ally.setOwnerUUID(f.player.getUUID());ally.setTame(true,false);ally.setNoGravity(true);bodies.add(ally);
            h.assertTrue(!PowerEngine.execute(f.player,ability(PRESSURE))&&PowerRuntime.activeCount(f.player)==0,"A direct useful engine call cannot invent the required native payment");
            f.state().MP=0;cast(f,PRESSURE);h.assertTrue(receipts.isEmpty()&&PowerRuntime.activeCount(f.player)==0,"An unaffordable pressure invocation creates no deferred source");
            f.state().MP=HunterMana.maximum(f.player);double paidBefore=HunterMana.current(f.player);cast(f,PRESSURE);
            h.assertTrue(receipts.size()==1&&receipts.getFirst().paidAmount()>0&&HunterMana.current(f.player)==paidBefore-receipts.getFirst().paidAmount()
                    &&AbilityCooldowns.isOnCooldown(f.player,"huntersgates",PRESSURE)&&PowerRuntime.activeCount(f.player)==1,"One actual paid registry commit owns one finite domain and native cooldown");
            long delay=21-h.getLevel().getGameTime()%20;
            h.runAfterDelay(delay,()->{
                try{
                    h.assertTrue(weak.hasEffect(MobEffects.WEAKNESS)&&weak.getEffect(MobEffects.WEAKNESS).getAmplifier()==0,"An aware hostile with the actual strength disadvantage receives controlled Weakness I");
                    h.assertTrue(!resilient.hasEffect(MobEffects.WEAKNESS)&&!concealed.hasEffect(MobEffects.WEAKNESS)
                            &&!covered.hasEffect(MobEffects.WEAKNESS)&&!ally.hasEffect(MobEffects.WEAKNESS),"Strength, concealment, walls and native ownership protect other occupants");
                    h.assertTrue(weak.getHealth()==weak.getMaxHealth(),"Pressure does not invent health damage or a stun");
                    weak.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,200,2));weak.setPos(f.player.position().add(0,0,9));
                    scope.enabled(false);
                    h.runAfterDelay(2,()->{try{
                        h.assertTrue(PowerRuntime.activeCount(f.player)==0&&!PowerEvolution.canUse(f.player,ability(PRESSURE)),"Policy withdrawal revokes the actual timed lease");
                        h.assertTrue(weak.hasEffect(MobEffects.WEAKNESS)&&weak.getEffect(MobEffects.WEAKNESS).getAmplifier()==2,"Cleanup preserves the later foreign potion contribution");
                        h.succeed();
                    }finally{registration.close();}});
                }catch(RuntimeException|Error error){registration.close();throw error;}
            });
        }catch(RuntimeException|Error error){registration.close();throw error;}
    }

    @GameTest(template="formation_arena",batch="huntersgates_supernatural_limit_break",setupTicks=4,timeoutTicks=220)
    public static void lastReserveUsesRealEnemyInjuryThenPaidBoostAndCostlyNativeRecovery(GameTestHelper h){
        var scope=new PolicyScope(h,true);var f=prepare(h,"reinforcement",PowerMastery.EXPERT);
        var enemy=hostile(h,f.player,8,11,1000);var receipts=new ArrayList<NativeCastCommits.Receipt>();
        var watch=NativeCastCommits.observe(f.player,200,receipts::add).orElseThrow();
        var registration=PvpBatchFixture.observe(h,false,()->{watch.close();enemy.discard();PowerCombat.clear(f.player);f.close();scope.close();});
        try{
            h.assertTrue(NativeHunterAccess.hasLearned(f.player,ability(BREAK).name())&&!PowerEngine.execute(f.player,ability(BREAK)),"Earned learning alone is not a critical injury or paid limit break");
            f.player.getAttribute(Attributes.ARMOR).setBaseValue(0);f.player.getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(0);
            f.player.setHealth(f.player.getMaxHealth()*.5f);
            Consumer<LivingIncomingDamageEvent> veto=event->{if(event.getEntity()==f.player&&event.getSource().getEntity()==enemy)event.setCanceled(true);};
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,false,LivingIncomingDamageEvent.class,veto);
            try{f.player.hurt(f.player.damageSources().mobAttack(enemy),f.player.getMaxHealth()*.28f);}finally{NeoForge.EVENT_BUS.unregister(veto);}
            h.assertTrue(SupernaturalCombatRuntime.breakOpportunity(f.player)==null,"Canceled native damage cannot manufacture an injury opportunity");
            float before=f.player.getHealth();
            h.assertTrue(f.player.hurt(f.player.damageSources().mobAttack(enemy),f.player.getMaxHealth()*.28f)
                    &&before-f.player.getHealth()>=f.player.getMaxHealth()*.2f&&f.player.getHealth()<=f.player.getMaxHealth()*.3f,"An actual unblocked enemy hit creates the defined danger state");
            h.assertTrue(SupernaturalCombatRuntime.breakOpportunity(f.player)!=null,"The exact real health-loss window is available before casting");
            h.assertTrue(!PowerEngine.execute(f.player,ability(BREAK))&&PowerRuntime.activeCount(f.player)==0,"Even genuine danger cannot bypass the native cast boundary");
            double mana=HunterMana.current(f.player);cast(f,BREAK);
            var key=ResourceLocation.fromNamespaceAndPath("huntersgates",BREAK);
            h.assertTrue(receipts.size()==1&&HunterMana.current(f.player)==mana-receipts.getFirst().paidAmount()
                    &&receipts.getFirst().paidAmount()>0&&AbilityCooldowns.remainingTicks(f.player,"huntersgates",BREAK)>=2399
                    &&f.player.getAttribute(Attributes.ATTACK_DAMAGE).hasModifier(key)
                    &&SupernaturalCombatRuntime.breakOpportunity(f.player)==null,"One real native spend consumes the injury opportunity, installs the original attribute buff and retains the two-minute cooldown");
            double after=HunterMana.current(f.player);cast(f,BREAK);
            h.assertTrue(HunterMana.current(f.player)==after&&receipts.size()==1,"Repeated input cannot spend or activate a second reserve");
            h.runAfterDelay(83,()->{
                try{
                    h.assertTrue(!f.player.getAttribute(Attributes.ATTACK_DAMAGE).hasModifier(key)
                            &&f.player.hasEffect(MobEffects.WEAKNESS)&&f.player.getEffect(MobEffects.WEAKNESS).getAmplifier()==1,"Natural buff expiry restores the attribute and starts the owned native Weakness II recovery");
                    f.player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,240,3));
                    h.runAfterDelay(82,()->{try{
                        h.assertTrue(PowerRuntime.activeCount(f.player)==0&&f.player.hasEffect(MobEffects.WEAKNESS)
                                &&f.player.getEffect(MobEffects.WEAKNESS).getAmplifier()==3
                                &&AbilityCooldowns.remainingTicks(f.player,"huntersgates",BREAK)>2000,"Recovery settles without deleting a foreign potion or shortening the paid native cooldown");
                        h.succeed();
                    }finally{registration.close();}});
                }catch(RuntimeException|Error error){registration.close();throw error;}
            });
        }catch(RuntimeException|Error error){registration.close();throw error;}
    }

    @GameTest(template="formation_arena",batch=PvpBatchFixture.ENABLED_BATCH,setupTicks=4,timeoutTicks=260)
    public static void paidOpposingProjectilesClashAndRealOpposingDomainsContestOnlyTheirOverlap(GameTestHelper h){new OpposingTrial(h).start();}

    @GameTest(template="empty",batch="huntersgates_supernatural_native_payment",timeoutTicks=60)
    public static void originalManagedDecisionProvesFatigueAndCannotReuseAPaymentAfterSessionCleanup(GameTestHelper h){
        try(var scope=new PolicyScope(h,true);var f=NativeSocietyCombatGameTests.fixture(h,PowerFamily.fromId("fire").orElseThrow())){
            var receipts=new ArrayList<NativeCastCommits.Receipt>();
            int fatigue=f.hunter().getPersistentData().getInt(HunterCombatAIManager.TAG_FATIGUE);
            try(var watch=NativeCastCommits.observe(f.hunter(),40,receipts::add).orElseThrow()){
                f.hunter().getPersistentData().putLong(HunterCombatAIManager.TAG_LAST_DECISION,h.getLevel().getGameTime()-20);
                HunterCombatAIManager.tickEntity(f.hunter());
                h.assertTrue(receipts.size()==1&&receipts.getFirst().paymentKind()==NativeCastCommits.PaymentKind.MANAGED_FATIGUE
                        &&receipts.getFirst().paidAmount()>0&&f.hunter().getPersistentData().getInt(HunterCombatAIManager.TAG_FATIGUE)==fatigue+receipts.getFirst().paidAmount(),"The original managed AI commits actual fatigue exactly once, without a player mana account");
                var bodies=constructs(f.hunter());
                PowerEngine.StepLease lease;
                if(!bodies.isEmpty())lease=constructLease(bodies.getFirst());
                else lease=PowerRuntime.domainsNear(f.observer().player).stream().filter(d->d.actor()==f.hunter()).findFirst().orElseThrow().lease();
                h.assertTrue(NativeCastCommits.paidLease(f.hunter(),lease),"The real native source retains its own exact committed fatigue proof");
                var unproven=PowerEngine.lease(f.hunter(),receipts.getFirst().abilityId(),receipts.getFirst().ability().steps().getFirst());
                h.assertTrue(!NativeCastCommits.paidLease(f.hunter(),unproven),"An outside lease cannot borrow an earlier native cast identity");
                PowerCombat.clear(f.hunter());h.assertTrue(!NativeCastCommits.paidLease(f.hunter(),lease),"Session cleanup retires the exact old proof permission");
            }
        }h.succeed();
    }

    private static final class OpposingTrial {
        final GameTestHelper h;TestHunters first,second;PolicyScope scope;PvpBatchFixture.Registration registration;
        NativeCastCommits.Subscription firstWatch,secondWatch;final List<NativeCastCommits.Receipt> firstReceipts=new ArrayList<>(),secondReceipts=new ArrayList<>();
        PowerConstructEntity a,b;float originalA,originalB;LivingEntity earlierVictim,overlap,outside;boolean closed;int scenario;
        OpposingTrial(GameTestHelper h){this.h=h;}
        void start(){
            registration=PvpBatchFixture.observe(h,true,this::close);
            try{
                scope=new PolicyScope(h,true);first=TestHunters.opposing(h);second=TestHunters.opposing(h);
                first.observeNativePresences();second.observeNativePresences();
                configure(h,first,"fire",PowerMastery.BEGINNER,6);configure(h,second,"ice",PowerMastery.BEGINNER,14);
                first.acknowledgeNativeTeleports();second.acknowledgeNativeTeleports();
                h.runAfterDelay(65,()->{try{
                    h.assertTrue(NativeHunterAccess.isValidTarget(first.player,second.player)&&NativeHunterAccess.isValidTarget(second.player,first.player),"Real logged-in opposing Hunters pass actual native PvP protection after spawn grace");
                    beginScenario();
                }catch(RuntimeException|Error error){close();throw error;}});
            }catch(RuntimeException|Error error){close();throw error;}
        }
        void beginScenario(){
            reset();scope.enabled(scenario!=1);
            observeCurrentSession();
            if(scenario==3)second.player.setYRot(0);
            if(scenario==4){first.state().party="hg_clash_allies";second.state().party="hg_clash_allies";}
            if(scenario==5)earlierVictim=hostile(h,first.player,8,8,1000);
            double firstMana=HunterMana.current(first.player),secondMana=HunterMana.current(second.player);
            int beforeA=firstReceipts.size(),beforeB=secondReceipts.size();
            cast(first,"fire_1");
            double firstAfter=HunterMana.current(first.player);
            if(scenario==2)h.assertTrue(PowerEngine.execute(second.player,ability("ice_1")),"The trusted uncommitted helper creates its ordinary existing projectile for the denial case");
            else cast(second,"ice_1");
            a=only(h,first.player);b=only(h,second.player);originalA=a.remainingImpact();originalB=b.remainingImpact();
            h.assertTrue(firstReceipts.size()==beforeA+1&&firstAfter==firstMana-firstReceipts.getLast().paidAmount()
                    &&firstAfter==HunterMana.current(first.player),"First trajectory has its own exact one-time native payment: scenario="+scenario
                    +", receipts="+beforeA+"->"+firstReceipts.size()+", before="+firstMana+", after="+firstAfter
                    +", afterOpponent="+HunterMana.current(first.player)+", paid="+(firstReceipts.isEmpty()?0:firstReceipts.getLast().paidAmount()));
            h.assertTrue(scenario==2?secondReceipts.size()==beforeB&&HunterMana.current(second.player)==secondMana
                    :secondReceipts.size()==beforeB+1&&HunterMana.current(second.player)==secondMana-secondReceipts.getLast().paidAmount(),"Second source's real payment or its absence is independently observed: scenario="+scenario
                    +", receipts="+beforeB+"->"+secondReceipts.size()+", before="+secondMana+", after="+HunterMana.current(second.player)
                    +", paid="+(secondReceipts.isEmpty()?0:secondReceipts.getLast().paidAmount()));
            h.runAfterDelay(5,()->{try{
                if(scenario==0){
                    h.assertTrue(a.clashCount()==1&&b.clashCount()==1&&b.isRemoved()&&a.remainingImpact()==originalA-originalB
                            &&b.remainingImpact()==0,"Opposing paid native trajectories consume equal finite impact and leave only the stronger residue");
                    float health=second.player.getHealth();
                    h.runAfterDelay(4,()->{try{
                        h.assertTrue(a.isRemoved()&&second.player.getHealth()<health,"The real residual projectile continues into the original native damaging hit");nextScenario();
                    }catch(RuntimeException|Error error){close();throw error;}});
                }else{
                    h.assertTrue(a.clashCount()==0&&b.clashCount()==0,"Disabled, unpaid, parallel, allied and earlier-victim trajectories cannot fabricate a clash: "+scenario);
                    if(scenario==5)h.assertTrue(a.isRemoved()&&earlierVictim.getHealth()<earlierVictim.getMaxHealth(),"An actual closer native victim is hit before any later possible projectile contact");
                    else h.assertTrue(a.remainingImpact()==originalA&&b.remainingImpact()==originalB,"Denied contact preserves each original impact budget");
                    nextScenario();
                }
            }catch(RuntimeException|Error error){close();throw error;}});
        }
        void nextScenario(){scenario++;if(scenario<6)beginScenario();else domains();}
        void reset(){
            PowerCombat.clear(first.player);PowerCombat.clear(second.player);
            if(earlierVictim!=null){earlierVictim.discard();earlierVictim=null;}
            first.state().party="";second.state().party="";
            place(h,first.player,8,6);place(h,second.player,8,14);first.player.setYRot(0);second.player.setYRot(180);
            first.player.setXRot(0);second.player.setXRot(0);first.player.clearFire();second.player.clearFire();
            first.player.removeAllEffects();second.player.removeAllEffects();first.player.setHealth(first.player.getMaxHealth());second.player.setHealth(second.player.getMaxHealth());
            first.state().MP=HunterMana.maximum(first.player);second.state().MP=HunterMana.maximum(second.player);
            AbilityCooldowns.clear(first.player,"huntersgates","fire_1");AbilityCooldowns.clear(second.player,"huntersgates","ice_1");
        }
        void observeCurrentSession(){
            // reset() retires the old native session, including its observers.
            // Arm before the next real cast, not after receiving a payment.
            if(firstWatch!=null)firstWatch.close();
            if(secondWatch!=null)secondWatch.close();
            firstWatch=NativeCastCommits.observe(first.player,190,firstReceipts::add).orElseThrow();
            secondWatch=NativeCastCommits.observe(second.player,190,secondReceipts::add).orElseThrow();
        }
        void domains(){
            reset();scope.enabled(true);place(h,first.player,5,8);place(h,second.player,11,8);
            observeCurrentSession();
            int beforeFirst=firstReceipts.size(),beforeSecond=secondReceipts.size();
            double manaFirst=HunterMana.current(first.player),manaSecond=HunterMana.current(second.player);
            overlap=hostile(h,first.player,8,8,1000);outside=hostile(h,first.player,2,8,1000);
            cast(first,"fire_2");cast(second,"ice_2");
            h.assertTrue(firstReceipts.size()==beforeFirst+1&&secondReceipts.size()==beforeSecond+1
                    &&HunterMana.current(first.player)==manaFirst-firstReceipts.getLast().paidAmount()
                    &&HunterMana.current(second.player)==manaSecond-secondReceipts.getLast().paidAmount(),
                    "Both domain sources record their own exact native payments in the new session");
            var fire=PowerRuntime.domainsNear(second.player).stream().filter(d->d.actor()==first.player).findFirst().orElseThrow().lease();
            var ice=PowerRuntime.domainsNear(first.player).stream().filter(d->d.actor()==second.player).findFirst().orElseThrow().lease();
            h.assertTrue(NativeCastCommits.paidLease(first.player,fire)&&NativeCastCommits.paidLease(second.player,ice),"Both overlapping domains belong to actual separate native paid commits");
            h.assertTrue(SupernaturalCombatRuntime.domainFraction(first.player,overlap,fire)==0&&SupernaturalCombatRuntime.domainFraction(second.player,overlap,ice)==0
                    &&SupernaturalCombatRuntime.domainFraction(first.player,outside,fire)==1,"Equal Fire and Ice suppress only their contested overlap");
            long delay=21-h.getLevel().getGameTime()%20;
            h.runAfterDelay(delay,()->{try{
                h.assertTrue(overlap.getHealth()==overlap.getMaxHealth()&&!overlap.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)&&!overlap.isOnFire()
                        &&outside.getHealth()<outside.getMaxHealth(),"Real native pulses preserve the contested occupant while the outside flame continues to damage");
                PowerCombat.clear(second.player);
                h.assertTrue(SupernaturalCombatRuntime.domainFraction(first.player,overlap,fire)==1,"Removing the opposing original source immediately releases the remaining domain");
                h.runAfterDelay(21,()->{try{
                    h.assertTrue(overlap.getHealth()<overlap.getMaxHealth(),"The surviving paid domain resumes its own original native pulse");h.succeed();
                }finally{close();}});
            }catch(RuntimeException|Error error){close();throw error;}});
        }
        void close(){
            if(closed)return;closed=true;
            if(firstWatch!=null)firstWatch.close();if(secondWatch!=null)secondWatch.close();
            if(earlierVictim!=null)earlierVictim.discard();if(overlap!=null)overlap.discard();if(outside!=null)outside.discard();
            if(first!=null){PowerCombat.clear(first.player);first.close();}if(second!=null){PowerCombat.clear(second.player);second.close();}
            if(scope!=null)scope.close();if(registration!=null)registration.close();
        }
    }

    private static TestHunters prepare(GameTestHelper h,String family,PowerMastery stage){
        var f=TestHunters.awakened(h);configure(h,f,family,stage,8);h.getLevel().addNewPlayer(f.player);
        for(int i=0;i<61;i++)f.player.tick();
        f.state().MP=HunterMana.maximum(f.player);return f;
    }
    private static void configure(GameTestHelper h,TestHunters f,String family,PowerMastery stage,int z){
        place(h,f.player,8,z);f.player.setNoGravity(true);f.player.setYRot(0);f.player.setXRot(0);
        f.state().Intelligence=100;PowerProfiles.assignForTest(f.player,PowerFamily.fromId(family).orElseThrow());
        var portfolio=PowerProgression.get(f.player).orElseThrow();var progress=portfolio.families().get(family);
        var next=portfolio.progress(family,progress.preserveLegacy(stage,progress.legacyAbilities()));
        if(!next.equals(portfolio))h.assertTrue(PowerProgression.updatePlayer(f.player,portfolio.revision(),next),"Fixture sets earned mastery only, without XP, rank or ability entitlements");
        PowerProfiles.ensureAwakening(f.player);f.state().MP=HunterMana.maximum(f.player);
        net.solocraft.util.CooldownManager.set(f.player,"mana_refresh",12000);
    }
    private static void place(GameTestHelper h,LivingEntity actor,int x,int z){
        var point=h.absolutePos(new BlockPos(x,2,z));actor.setPos(point.getX()+.5,point.getY(),point.getZ()+.5);actor.setDeltaMovement(Vec3.ZERO);
    }
    private static Mob hostile(GameTestHelper h,LivingEntity actor,int x,int z,float health){
        var mob=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(x,2,z));mob.setNoGravity(true);mob.setNoAi(true);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);mob.setHealth(health);mob.setTarget(actor);return mob;
    }
    private static PowerCatalog.Ability ability(String id){return PowerCatalog.get().abilities().get(id);}
    private static void cast(TestHunters actor,String id){HunterAbilityRegistry.cast(actor.player,PowerAbilities.byId(id).name());}
    private static List<PowerConstructEntity> constructs(LivingEntity actor){return actor.level().getEntitiesOfClass(PowerConstructEntity.class,actor.getBoundingBox().inflate(40),e->e.ownedBy(actor)&&!e.isRemoved());}
    private static PowerConstructEntity only(GameTestHelper h,LivingEntity actor){var list=constructs(actor);h.assertTrue(list.size()==1,"Expected one real native projectile, got "+list.size());return list.getFirst();}
    private static PowerEngine.StepLease constructLease(PowerConstructEntity entity){
        try{var field=PowerConstructEntity.class.getDeclaredField("lease");field.setAccessible(true);return (PowerEngine.StepLease)field.get(entity);}
        catch(ReflectiveOperationException failure){throw new AssertionError(failure);}
    }
    /** Test-only saved-policy owner isolation. No production world is adopted or enabled. */
    private static final class PolicyScope implements AutoCloseable {
        final MinecraftServer server;final Map<MinecraftServer,EvolutionPolicyData> cache;final EvolutionPolicyData before,saved=new EvolutionPolicyData();final boolean existed;boolean closed;
        @SuppressWarnings("unchecked") PolicyScope(GameTestHelper h,boolean enabled){
            server=h.getLevel().getServer();
            try{var field=EvolutionPolicyServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);cache=(Map<MinecraftServer,EvolutionPolicyData>)field.get(null);}
            catch(ReflectiveOperationException failure){throw new AssertionError(failure);}
            existed=cache.containsKey(server);before=cache.get(server);cache.put(server,saved);enabled(enabled);
        }
        void enabled(boolean value){saved.change(saved.policy().revision(),EvolutionPolicy.Feature.SUPERNATURAL_COMBAT,value);}
        @Override public void close(){if(closed)return;closed=true;if(existed)cache.put(server,before);else cache.remove(server);}
    }
}
