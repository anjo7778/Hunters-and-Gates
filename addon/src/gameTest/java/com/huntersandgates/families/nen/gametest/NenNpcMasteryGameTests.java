package com.huntersandgates.families.nen.gametest;

import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.*;
import com.huntersandgates.society.*;
import java.lang.reflect.Method;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.*;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.solocraft.entity.HunterEntity;

/** Real managed NPC outcomes, with natural recovery/cadence between scenarios.
 * Initial aptitude is fixture setup; earned mastery is never seeded or observed
 * through a fabricated evidence event. Optional Society remains optional. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NenNpcMasteryGameTests {
    @GameTestGenerator public static Collection<TestFunction> journeys(){
        if(!ModList.get().isLoaded("hunter_society"))return List.of();
        return List.of(new TestFunction("physical_nen_npc_journey",
                "huntersgates:nen_npc_earns_all_six_mastery_stages","huntersgates:formation_arena",
                30000,4,true,h->new Journey(h).start()));
    }
    private static final class Journey {
        final GameTestHelper h;
        AutoCloseable fixture;
        Object profile;
        HunterEntity actor;
        LivingEntity target;
        Vec3 home;
        UUID identity;
        Object initialLevel,initialRank;
        String fatigueKey;
        int stage=1,index,retries;
        boolean closed,guarded,listening;
        final Consumer<LivingIncomingDamageEvent> guardObserver=event->{
            if(event.getEntity()==actor&&event.getSource().getEntity()==target
                    &&PowerRuntime.activeTechniques(actor,PowerCatalog.Operator.BARRIER).contains("nen_1")
                    &&event.getAmount()>0&&event.getAmount()<=1.001f)guarded=true;
        };
        Journey(GameTestHelper h){this.h=h;}
        Object access(Object owner,String name)throws ReflectiveOperationException{
            Method method=owner.getClass().getDeclaredMethod(name);method.setAccessible(true);return method.invoke(owner);
        }
        Object field(String name)throws ReflectiveOperationException{return profile.getClass().getField(name).get(profile);}
        void start(){guard(()->{
            try{
                Class<?> type=Class.forName("com.huntersandgates.test.NativeSocietyCombatGameTests");
                Method create=type.getDeclaredMethod("fixture",GameTestHelper.class,PowerFamily.class);create.setAccessible(true);
                Object value=create.invoke(null,h,PowerFamily.fromId("nen").orElseThrow());fixture=(AutoCloseable)value;
                actor=(HunterEntity)access(value,"hunter");profile=access(value,"profile");
                ((LivingEntity)access(value,"target")).discard();actor.setTarget(null);
                identity=(UUID)field("hunterId");initialLevel=field("level");initialRank=field("rank");
                var carrier=(NativeGrowthCarrier)profile;var growth=carrier.hg$getGrowth();
                carrier.hg$setGrowth(new NativeGrowthState(growth.hunterId(),growth.growth(),growth.curve(),
                        growth.baseAwakeningPower(),growth.basePowerCeiling(),100,growth.trainingSessions(),
                        growth.raids(),growth.wins(),growth.lastEvaluationCycle(),growth.sequence()));
                h.assertTrue(progress().earned()==PowerMastery.BEGINNER&&progress().completed().isEmpty(),
                        "A fresh native Nen NPC starts with no earned milestones");
                h.assertTrue(SocietyPowerAccess.maximumMastery(actor,"nen").orElseThrow()==PowerMastery.TRANSCENDENT,
                        "The configured native aptitude/policy admits this fixture's six-stage journey");
                home=actor.position();
                NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,LivingIncomingDamageEvent.class,guardObserver);
                listening=true;
                for(int x=1;x<16;x++)for(int z=0;z<16;z++)h.setBlock(new BlockPos(x,1,z),Blocks.STONE);
                // Disable unrelated automatic skill choices once. Native weapon
                // behavior, costs, cooldowns and fatigue recovery still run.
                Class<?> ai=Class.forName("com.nexshey.huntersociety.combat.HunterCombatAIManager");
                fatigueKey=(String)ai.getField("TAG_FATIGUE").get(null);
                actor.getPersistentData().putLong((String)ai.getField("TAG_LAST_DECISION").get(null),Long.MAX_VALUE);
                h.runAfterDelay(40,this::nextOutcome);
            }catch(ReflectiveOperationException error){throw new IllegalStateException("Cannot prepare the existing native fixture",error);}
        });}
        FamilyProgress progress(){return PowerProgression.get(actor).orElseThrow().families().get("nen");}
        MasteryChallenge challenge(){return PowerMasteryCatalog.challenges("nen").stream()
                .filter(c->c.unlocks()==PowerMastery.values()[stage]).findFirst().orElseThrow();}
        String source(){return challenge().abilities().iterator().next();}
        void nextOutcome(){guard(()->{
            actor.setPos(home);actor.setDeltaMovement(Vec3.ZERO);actor.setHealth(actor.getMaxHealth());
            target=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(3,2,5));
            target.setPos(home.add(0,0,3));target.setNoGravity(true);
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(2000);target.setHealth(2000);
            actor.setTarget(target);actor.setYRot(0);actor.setXRot(0);retries=0;guarded=false;
            if(challenge().tactics().contains(MasteryEvidence.Tactic.COMBINATION))
                // An E-rank NPC's native 110-tick cadence exceeds the authored
                // 80-tick combination window for two instantaneous attacks.
                // A real guarded hit late in a sustained screen supplies the
                // defensive opening for En while the original paid cadence matures.
                cast("nen_1",()->h.runAfterDelay(40,()->guardedOpening(0,()->cast(source(),this::finishOutcome))));
            else if(source().equals("nen_1"))cast(source(),()->guardedOpening(0,this::finishOutcome));
            else cast(source(),this::finishOutcome);
        });}
        void guardedOpening(int attempt,Runnable after){guard(()->{
            guarded=false;actor.invulnerableTime=0;
            actor.hurt(actor.damageSources().mobAttack(target),5);
            if(guarded){after.run();return;}
            // Native dodge/guard can legitimately preempt this particular
            // screen. Observe another actual hostile event inside its original
            // paid lifetime; never clear the native defense or assert a receipt.
            h.assertTrue(attempt<3,"A bounded real incoming scenario must reach the active Ren aura");
            h.runAfterDelay(4,()->guardedOpening(attempt+1,after));
        });}
        void cast(String id,Runnable after){guard(()->{
            var ability=PowerCatalog.get().abilities().get(id);
            var before=NativePowerStorage.state(actor).orElseThrow();
            int fatigue=actor.getPersistentData().getInt(fatigueKey);
            long now=actor.getServer().overworld().getGameTime();
            if(!before.ready(id,now)||!PowerEngine.castNpc(actor,ability)){
                h.assertTrue(++retries<80,"Natural native readiness/fatigue must admit "+id+" at "+progress().earned());
                h.runAfterDelay(6,()->cast(id,after));return;
            }
            retries=0;
            var paid=NativePowerStorage.state(actor).orElseThrow();
            h.assertTrue(!paid.ready(id,now)&&paid.hunterId().equals(identity)
                            &&actor.getPersistentData().getInt(fatigueKey)>fatigue,
                    "Every journey action commits actual native fatigue, identity and cooldown");
            h.runAfterDelay(24,()->guard(after));
        });}
        void finishOutcome(){guard(()->{
            var c=challenge();var evidence=progress().evidence().get(c.id());
            if(source().equals("nen_1"))h.assertTrue(guarded,"Ren actually guards a native hostile hit");
            else h.assertTrue(target.hasEffect(net.minecraft.world.effect.MobEffects.GLOWING),
                    "En actually reveals its eligible native hostile");
            h.assertTrue(progress().completed().contains(c.id())||evidence!=null&&evidence.outcomes()>=index+1,
                    "Only the useful native Nen source advances the authored NPC milestone "+c.id()
                            +"; outcome="+(index+1)+"; observed="+(evidence==null?0:evidence.outcomes()));
            target.discard();actor.setTarget(null);PowerCombat.clear(actor);index++;
            if(index<c.outcomes()){h.runAfterDelay(650,this::nextOutcome);return;}
            h.assertTrue(progress().earned()==PowerMastery.values()[stage],"NPC earns each stage in order");
            var state=NativePowerStorage.state(actor).orElseThrow();
            h.assertTrue(NativePowerCodec.read(NativePowerCodec.write(state)).equals(state),
                    "Earned NPC mastery/identity/deadlines survive the native codec");
            if(++stage<PowerMastery.values().length){index=0;h.runAfterDelay(650,this::nextOutcome);return;}
            try{
                h.assertTrue(identity.equals(field("hunterId"))&&initialLevel.equals(field("level"))&&initialRank.equals(field("rank")),
                        "Earned family mastery does not replace native identity, rank or level");
            }catch(ReflectiveOperationException error){throw new IllegalStateException(error);}
            h.assertTrue(progress().completed().size()==5,"All five stable Nen NPC milestone IDs are earned");
            close();h.succeed();
        });}
        void guard(Runnable action){try{action.run();}catch(Throwable error){close();throw error;}}
        void close(){if(closed)return;closed=true;if(target!=null)target.discard();
            if(listening)NeoForge.EVENT_BUS.unregister(guardObserver);
            if(fixture!=null)try{fixture.close();}catch(Exception error){throw new IllegalStateException(error);}}
    }
}
