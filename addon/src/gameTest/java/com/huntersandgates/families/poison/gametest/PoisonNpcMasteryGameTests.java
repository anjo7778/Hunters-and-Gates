package com.huntersandgates.families.poison.gametest;

import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.*;
import com.huntersandgates.society.*;
import java.lang.reflect.Method;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.entity.HunterEntity;

/** Real managed NPC outcomes, with natural recovery/cadence between scenarios.
 * Initial aptitude is fixture setup; earned mastery is never seeded or observed
 * through a fabricated evidence event. Optional Society remains optional. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class PoisonNpcMasteryGameTests {
    @GameTestGenerator public static Collection<TestFunction> journeys(){
        if(!ModList.get().isLoaded("hunter_society"))return List.of();
        return List.of(new TestFunction("physical_poison_npc_journey",
                "huntersgates:poison_npc_earns_all_six_mastery_stages","huntersgates:formation_arena",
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
        boolean closed;
        com.huntersandgates.families.poison.AdhesiveGlob bond;
        Journey(GameTestHelper h){this.h=h;}
        Object access(Object owner,String name)throws ReflectiveOperationException{
            Method method=owner.getClass().getDeclaredMethod(name);method.setAccessible(true);return method.invoke(owner);
        }
        Object field(String name)throws ReflectiveOperationException{return profile.getClass().getField(name).get(profile);}
        void start(){guard(()->{
            try{
                Class<?> type=Class.forName("com.huntersandgates.test.NativeSocietyCombatGameTests");
                Method create=type.getDeclaredMethod("fixture",GameTestHelper.class,PowerFamily.class);create.setAccessible(true);
                Object value=create.invoke(null,h,PowerFamily.fromId("poison").orElseThrow());fixture=(AutoCloseable)value;
                actor=(HunterEntity)access(value,"hunter");profile=access(value,"profile");
                ((LivingEntity)access(value,"target")).discard();actor.setTarget(null);
                identity=(UUID)field("hunterId");initialLevel=field("level");initialRank=field("rank");
                var carrier=(NativeGrowthCarrier)profile;var growth=carrier.hg$getGrowth();
                carrier.hg$setGrowth(new NativeGrowthState(growth.hunterId(),growth.growth(),growth.curve(),
                        growth.baseAwakeningPower(),growth.basePowerCeiling(),100,growth.trainingSessions(),
                        growth.raids(),growth.wins(),growth.lastEvaluationCycle(),growth.sequence()));
                h.assertTrue(progress().earned()==PowerMastery.BEGINNER&&progress().completed().isEmpty(),
                        "A fresh native Poison NPC starts with no earned milestones");
                h.assertTrue(SocietyPowerAccess.maximumMastery(actor,"poison").orElseThrow()==PowerMastery.TRANSCENDENT,
                        "The configured native aptitude/policy admits this fixture's six-stage journey");
                home=actor.position();
                for(int x=1;x<16;x++)for(int z=0;z<16;z++)h.setBlock(new BlockPos(x,1,z),Blocks.STONE);
                // Disable unrelated automatic skill choices once. Native weapon
                // behavior, costs, cooldowns and fatigue recovery still run.
                Class<?> ai=Class.forName("com.nexshey.huntersociety.combat.HunterCombatAIManager");
                fatigueKey=(String)ai.getField("TAG_FATIGUE").get(null);
                actor.getPersistentData().putLong((String)ai.getField("TAG_LAST_DECISION").get(null),Long.MAX_VALUE);
                h.runAfterDelay(40,this::nextOutcome);
            }catch(ReflectiveOperationException error){throw new IllegalStateException("Cannot prepare the existing native fixture",error);}
        });}
        FamilyProgress progress(){return PowerProgression.get(actor).orElseThrow().families().get("poison");}
        MasteryChallenge challenge(){return PowerMasteryCatalog.challenges("poison").stream()
                .filter(c->c.unlocks()==PowerMastery.values()[stage]).findFirst().orElseThrow();}
        String source(){
            if(challenge().id().equals("poison_expert"))return "poison_adhesive_venom";
            if(challenge().id().equals("poison_master"))return "poison_corrosive_spit";
            return challenge().abilities().iterator().next();
        }
        void nextOutcome(){guard(()->{
            actor.setPos(home);actor.setDeltaMovement(Vec3.ZERO);actor.setHealth(actor.getMaxHealth());
            target=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(3,2,5));
            target.setPos(home.add(0,0,3));target.setNoGravity(true);
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(2000);target.setHealth(2000);
            actor.setTarget(target);actor.setYRot(0);actor.setXRot(0);retries=0;
            if(challenge().tactics().contains(MasteryEvidence.Tactic.COMBINATION))
                // A late real domain pulse precedes the committed corrosive
                // impact while the original E-rank native cadence matures.
                cast("poison_2",()->cast(source(),this::finishOutcome));
            else cast(source(),this::finishOutcome);
        });}
        void cast(String id,Runnable after){guard(()->{
            var ability=PowerCatalog.get().abilities().get(id);
            var before=NativePowerStorage.state(actor).orElseThrow();
            int fatigue=actor.getPersistentData().getInt(fatigueKey);
            // Controlled fleeing/contact fixture, with no resource/cadence reset.
            if(id.equals("poison_adhesive_venom")||id.equals("poison_corrosive_spit")){
                target.setPos(actor.position().add(0,0,id.equals("poison_adhesive_venom")?7:4.5));
                target.setDeltaMovement(Vec3.ZERO);
            }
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
            if(id.equals("poison_adhesive_venom")){
                var globs=h.getLevel().getEntitiesOfClass(com.huntersandgates.families.poison.AdhesiveGlob.class,
                        actor.getBoundingBox().inflate(24),g->g.ownedBy(actor));
                h.assertTrue(globs.size()==1,"Actual paid input admits one adhesive source");bond=globs.getFirst();
            }
            h.runAfterDelay(24,()->guard(after));
        });}
        void finishOutcome(){guard(()->{
            var c=challenge();var evidence=progress().evidence().get(c.id());
            if(source().equals("poison_adhesive_venom"))h.assertTrue(bond!=null&&bond.heldOnce(),
                    "The native projectile actually binds its eligible grounded hostile");
            else h.assertTrue(target.getHealth()<2000,"Native Poison actually damages its eligible hostile");
            h.assertTrue(progress().completed().contains(c.id())||evidence!=null&&evidence.outcomes()>=index+1,
                    "Only the useful native Poison source advances the authored NPC milestone "+c.id()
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
            h.assertTrue(progress().completed().size()==5,"All five stable Poison NPC milestone IDs are earned");
            close();h.succeed();
        });}
        void guard(Runnable action){try{action.run();}catch(Throwable error){close();throw error;}}
        void close(){if(closed)return;closed=true;if(target!=null)target.discard();
            if(fixture!=null)try{fixture.close();}catch(Exception error){throw new IllegalStateException(error);}}
    }
}
