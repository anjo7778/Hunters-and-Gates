package com.huntersandgates.families.teleportation.gametest;

import com.huntersandgates.families.teleportation.*;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.*;
import com.huntersandgates.test.FamilyTestFixture;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class TeleportationMasteryGameTests {
    @GameTest(template="formation_arena",timeoutTicks=25000,batch="spatial_arrival_journey")
    public static void sixStagesRequireActualBlinkHitsReturnsDisplacedStrikesAndDefensiveCircuitArrivals(GameTestHelper h){new Journey(h).start();}
    private static final class Journey {
        final GameTestHelper h;final FamilyTestFixture fixture;final double level;final String rank;
        LivingEntity target;Vec3 origin,departure;int stage=1,index;boolean gravity,physics;
        Journey(GameTestHelper h){this.h=h;fixture=FamilyTestFixture.awakened(h);level=fixture.state().Level;rank=NativeHunterAccess.rank(fixture.player);}
        void start(){guard(()->{
            for(int x=4;x<=25;x++)for(int z=4;z<=25;z++){
                h.setBlock(new BlockPos(x,1,z),Blocks.STONE);for(int y=2;y<=5;y++)h.setBlock(new BlockPos(x,y,z),Blocks.AIR);
            }
            var pos=h.absolutePos(new BlockPos(8,2,8));origin=new Vec3(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
            fixture.player.setPos(origin);fixture.player.setNoGravity(true);h.getLevel().addNewPlayer(fixture.player);for(int i=0;i<61;i++)fixture.player.tick();
            fixture.state().Intelligence=100;PowerProfiles.assignForTest(fixture.player,PowerFamily.fromId("teleportation").orElseThrow());net.solocraft.util.CooldownManager.set(fixture.player,"mana_refresh",12000);
            gravity=fixture.player.isNoGravity();physics=fixture.player.noPhysics;
            h.assertTrue(progress().earned()==PowerMastery.BEGINNER,"Teleportation begins with no seeded mastery evidence");next();
        });}
        FamilyProgress progress(){return PowerProgression.get(fixture.player).orElseThrow().families().get("teleportation");}
        MasteryChallenge challenge(){return PowerMasteryCatalog.challenges("teleportation").stream().filter(c->c.unlocks()==PowerMastery.values()[stage]).findFirst().orElseThrow();}
        void next(){guard(()->{
            fixture.player.connection.teleport(origin.x,origin.y,origin.z,0,0);fixture.player.setDeltaMovement(Vec3.ZERO);fixture.player.setHealth(fixture.player.getMaxHealth());
            target=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(stage==PowerMastery.MASTER.ordinal()?14:8,2,11));target.setNoGravity(true);((Mob)target).setNoAi(true);
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);target.setHealth(500);departure=fixture.player.position();
            if(stage==PowerMastery.INTERMEDIATE.ordinal()) {cast("teleportation_1",true);h.runAfterDelay(12,this::finish);}
            else if(stage==PowerMastery.ADVANCED.ordinal()){
                cast("teleportation_2",true);
                h.runAfterDelay(110,()->guard(()->{fixture.player.move(MoverType.SELF,new Vec3(6,0,0));departure=fixture.player.position();cast("teleportation_2",false);h.runAfterDelay(2,this::finish);}));
            }else if(stage==PowerMastery.TRANSCENDENT.ordinal()){
                cast("teleportation_instant_circuit",true);h.runAfterDelay(25,()->guard(()->guardAndArrive("teleportation_linked_blink")));
            }else{
                cast("teleportation_safe_anchor",true);h.runAfterDelay(25,()->guard(()->{
                    fixture.player.move(MoverType.SELF,new Vec3(6,0,0));departure=fixture.player.position();
                    if(stage==PowerMastery.MASTER.ordinal())guardAndArrive("teleportation_displaced_strike");
                    else {aimAtTarget();cast("teleportation_displaced_strike",false);h.runAfterDelay(2,this::finish);}
                }));
            }
        });}
        void guardAndArrive(String ability){
            cast("teleportation_blink_guard",false);
            h.runAfterDelay(2,()->guard(()->{
                float health=fixture.player.getHealth();fixture.player.hurt(fixture.player.damageSources().mobAttack(target),4);
                h.assertTrue(fixture.player.getHealth()==health,"An actual hostile native hit consumes the finite Blink Guard before its follow-up");
                h.runAfterDelay(23,()->guard(()->{aimAtTarget();departure=fixture.player.position();cast(ability,false);h.runAfterDelay(2,this::finish);}));
            }));
        }
        void aimAtTarget(){var d=target.getEyePosition().subtract(fixture.player.getEyePosition());float yaw=(float)Math.toDegrees(Math.atan2(-d.x,d.z));fixture.player.setYRot(yaw);fixture.player.setYHeadRot(yaw);fixture.player.setXRot(0);}
        void cast(String id,boolean independentSetup){
            if(independentSetup){PowerCombat.clear(fixture.player);AbilityCooldowns.clear(fixture.player,"huntersgates",id);fixture.state().Mana=HunterMana.maximum(fixture.player);fixture.state().MP=fixture.state().Mana;}
            double mana=HunterMana.current(fixture.player);HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId(id).name());
            h.assertTrue(HunterMana.current(fixture.player)<mana&&AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",id),"Each retained preparation/guard/arrival pays through native registry without intermediate resource or deadline reset: "+id);
        }
        void finish(){guard(()->{
            if(stage==PowerMastery.INTERMEDIATE.ordinal()||stage==PowerMastery.EXPERT.ordinal()||stage==PowerMastery.MASTER.ordinal())h.assertTrue(target.getHealth()<500,"Actual hostile native damage confirms the authored blink/strike milestone");
            else h.assertTrue(fixture.player.position().distanceToSqr(departure)>=4,"An actual native teleport, rather than fixture placement, confirms the return or defensive arrival");
            h.assertTrue(fixture.player.isNoGravity()==gravity&&fixture.player.noPhysics==physics,"Every journey interaction preserves native actor gravity and collision flags");
            if(stage==PowerMastery.EXPERT.ordinal()||stage==PowerMastery.MASTER.ordinal()||stage==PowerMastery.TRANSCENDENT.ordinal()){
                var books=TeleportationModule.books(fixture.player);h.assertTrue(books.size()==1&&books.getFirst().arrivals()==1,"One separately paid native action uses the original prepared pose allocation");
                if(stage==PowerMastery.TRANSCENDENT.ordinal())h.assertTrue(books.getFirst().frames().size()==2,"Defensive arrival exercises the actual earned Master signature circuit");
            }
            target.discard();PowerCombat.clear(fixture.player);index++;var c=challenge();var evidence=progress().evidence().get(c.id());
            h.assertTrue(progress().completed().contains(c.id())||evidence!=null&&evidence.outcomes()>=index,"The exact stable Teleportation milestone receives its real native useful event: "+c.id()+" #"+index+" "+progress());
            if(index<c.outcomes()){h.runAfterDelay(index%2==0?650:Math.max(125,c.minimumInterval()+30),this::next);return;}
            h.assertTrue(progress().earned()==PowerMastery.values()[stage],"Individual Teleportation mastery earns each stage in order");
            var saved=PowerPortfolioNbt.read(PowerPortfolioNbt.write(PowerProgression.get(fixture.player).orElseThrow()));h.assertTrue(saved.families().get("teleportation").equals(progress()),"Stable earned Teleportation milestones survive the native codec");
            h.runAfterDelay(25,()->guard(()->{
                PowerProfiles.ensureAwakening(fixture.player);
                String owned=switch(PowerMastery.values()[stage]){case INTERMEDIATE->"teleportation_safe_anchor";case ADVANCED,EXPERT->"teleportation_displaced_strike";case MASTER->"teleportation_instant_circuit";default->"teleportation_perfect_arrival";};
                h.assertTrue(NativeHunterAccess.hasLearned(fixture.player,PowerAbilities.byId(owned).name()),"Ordinary native profile synchronization learns or retains the genuinely earned technique");
                if(++stage<PowerMastery.values().length){index=0;h.runAfterDelay(650,this::next);return;}
                h.assertTrue(progress().completed().size()==5&&fixture.state().Level==level&&NativeHunterAccess.rank(fixture.player).equals(rank)&&!NativeHunterAccess.isSystemPlayer(fixture.player),"Individual mastery grants no native level, rank, System or Authority");close();h.succeed();
            }));
        });}
        void guard(Runnable action){try{action.run();}catch(Throwable error){close();throw error;}}
        void close(){PowerCombat.clear(fixture.player);if(target!=null)target.discard();fixture.close();}
    }
}
