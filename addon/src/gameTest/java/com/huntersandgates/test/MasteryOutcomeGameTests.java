package com.huntersandgates.test;

import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Historical empty research checkpoint of an actually qualified earlier Soul Warden; original misses, temporary victims,3useful hits and500tick cap remain. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class MasteryOutcomeGameTests {
    @GameTest(template="empty",timeoutTicks=500,batch="class_job_soul_warden_historical_research")public static void realNativeBoneHitsEarnIndividualMasteryButMissesAndTemporaryVictimsDoNot(GameTestHelper h){new Trial(h).start();}
    private static final class Trial {
        final GameTestHelper h;final TestHunters fixture;LivingEntity target;final double level;final String rank;final boolean system;
        Trial(GameTestHelper h){this.h=h;fixture=TestHunters.awakened(h);fixture.qualifyJob(h,com.huntersandgates.monarch.MonarchTechniques.JUDGMENT_MANIFESTATION);fixture.loadEmptyArchivedJobResearch(h);system=fixture.state().Player;level=fixture.state().Level;rank=NativeHunterAccess.rank(fixture.player);}
        void start(){guard(()->{
            var p=fixture.player;var pos=h.absolutePos(new BlockPos(3,2,1));p.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);p.setYRot(0);p.setXRot(0);p.setNoGravity(true);h.getLevel().addNewPlayer(p);
            fixture.state().Intelligence=100;PowerProfiles.ensureAwakening(p);cast();
            h.runAfterDelay(75,()->guard(()->{
                h.assertTrue(progress().evidence().isEmpty()&&progress().earned()==PowerMastery.BEGINNER,"An actual projectile cast that hits nothing earns no mastery");
                spawn(true);cast();h.runAfterDelay(12,()->guard(()->{
                    h.assertTrue(target.getHealth()<500&&progress().evidence().isEmpty(),"Actual damage to a temporary summon grants no mastery");
                    target.discard();h.runAfterDelay(80,()->hit(0));
                }));
            }));
        });}
        void hit(int index){guard(()->{
            spawn(false);cast();h.runAfterDelay(12,()->guard(()->{
                h.assertTrue(target.getHealth()<500,"Real native Bone Barrage must hit the hostile in the test corridor");target.discard();
                if(index<2){h.runAfterDelay(85,()->hit(index+1));return;}
                h.assertTrue(progress().earned()==PowerMastery.INTERMEDIATE&&progress().completed().contains("sans_intermediate"),"Three confirmed, spaced outcomes against distinct hostiles complete the authored Bone Geometry milestone");
                h.assertTrue(fixture.state().Level==level&&NativeHunterAccess.rank(fixture.player).equals(rank)&&NativeHunterAccess.isSystemPlayer(fixture.player)==system,"Earning family mastery leaves native level, rank and System ownership unchanged");
                h.assertTrue(!NativeHunterAccess.hasLearned(fixture.player,PowerAbilities.byId("sans_blaster_wall").name()),"Intermediate mastery cannot unlock a Master signature");
                close();h.succeed();
            }));
        });}
        FamilyProgress progress(){return PowerProgression.get(fixture.player).orElseThrow().families().get("sans");}
        void spawn(boolean temporary){
            target=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(3,2,4));target.setNoGravity(true);target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);target.setHealth(500);
            if(temporary){target.getPersistentData().putString("huntersgates_summoner",UUID.randomUUID().toString());target.getPersistentData().putBoolean("huntersgates_temporary_summon",true);}
        }
        void cast(){
            PowerCombat.clear(fixture.player);AbilityCooldowns.clear(fixture.player,"huntersgates","bone_barrage");fixture.state().MP=HunterMana.maximum(fixture.player);
            HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId("bone_barrage").name());
            h.assertTrue(AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates","bone_barrage"),"Native SLR accepts the actual projectile cast");
        }
        void guard(Runnable action){try{action.run();}catch(Throwable failure){close();throw failure;}}
        void close(){PowerCombat.clear(fixture.player);if(target!=null)target.discard();fixture.close();}
    }
}
