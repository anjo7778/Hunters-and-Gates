package com.huntersandgates.test;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.power.*;
import com.huntersandgates.test.extensions.*;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.util.CooldownManager;

/** Genuine survival login/native targeting. No retaliation damage, target override or private PvP tag. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class OpposingPlayerGameTests {
    private static final String TETHER="soul_manipulation_1";

    @GameTest(template="formation_arena",batch=PvpBatchFixture.ENABLED_BATCH,setupTicks=4,timeoutTicks=130)
    public static void enabledBatchAllowsRealPaidOpponentTetherAfterLogin(GameTestHelper h){new Pair(h,true).start();}

    @GameTest(template="formation_arena",batch=PvpBatchFixture.DISABLED_BATCH,setupTicks=4,timeoutTicks=130)
    public static void disabledBatchRejectsTheSameNativePlayerCastWithoutPayment(GameTestHelper h){new Pair(h,false).start();}

    @GameTest(template="empty",batch=PvpBatchFixture.ENABLED_BATCH,timeoutTicks=30)
    public static void incompatibleNestedBatchIsRejectedWithoutChangingNativePolicy(GameTestHelper h){
        int[] closed={0};var registration=PvpBatchFixture.observe(h,true,()->closed[0]++);
        boolean original=PvpBatchFixture.originalPolicy(h.getLevel()),rejected=false;
        try{PvpBatchFixture.disable(h.getLevel());}catch(IllegalStateException expected){rejected=true;}
        h.assertTrue(rejected&&h.getLevel().getServer().isPvpAllowed()&&PvpBatchFixture.originalPolicy(h.getLevel())==original,
                "An incompatible scope fails before toggling the active native PvP policy or replacing its restoration snapshot");
        registration.close();registration.close();h.assertTrue(closed[0]==1,"Explicit, batch and test-listener cleanup share one idempotent registration");h.succeed();
    }

    private static final class Pair {
        final GameTestHelper h;final boolean enabled;FamilyTestFixture caster,patient;PvpBatchFixture.Registration registration;boolean closed;
        final BlockPos origin;final Map<BlockPos,BlockState> chamber=new LinkedHashMap<>();
        LivingEntity selected;boolean selectionObserved;Boolean castReturned;
        Pair(GameTestHelper h,boolean enabled){this.h=h;this.enabled=enabled;origin=h.absolutePos(new BlockPos(8,2,6));}
        void start(){
            registration=PvpBatchFixture.observe(h,enabled,this::close);
            try{
                prepareChamber();
                caster=FamilyTestFixture.opposing(h);patient=FamilyTestFixture.opposing(h);
                caster.observeNativePresences();patient.observeNativePresences();
                h.assertTrue(caster.player.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&patient.player.gameMode.getGameModeForPlayer()==GameType.SURVIVAL
                        &&NativeHunterAccess.isAwakened(caster.player)&&NativeHunterAccess.isAwakened(patient.player),
                        "Both real logged-in players are natively awakened survival participants");
                PowerProfiles.assignForTest(caster.player,PowerFamily.fromId("soul_manipulation").orElseThrow());
                PowerProfiles.assignForTest(patient.player,PowerFamily.fromId("fire").orElseThrow());
                CooldownManager.set(caster.player,"mana_refresh",12000);CooldownManager.set(patient.player,"mana_refresh",12000);
                var at=h.absolutePos(new BlockPos(8,2,6));caster.player.setPos(at.getX()+.5,at.getY(),at.getZ()+.5);
                patient.player.setPos(caster.player.position().add(0,0,3));caster.player.setYRot(0);caster.player.setXRot(0);
                caster.player.setNoGravity(true);patient.player.setNoGravity(true);
                // Wait real server ticks after login. Never clear spawn protection,
                // hurt immunity, native target relations or retaliation state.
                h.runAfterDelay(65,this::cast);
            }catch(RuntimeException|Error error){observe("setup_failure");close();throw error;}
        }
        void cast(){
            if(closed)return;
            try{
                h.assertTrue(h.getLevel().getServer().isPvpAllowed()==enabled,"The dedicated batch retains its requested native PvP state");
                h.assertTrue(NativeHunterAccess.isValidTarget(caster.player,patient.player)==enabled
                        &&NativeHunterAccess.isValidTarget(patient.player,caster.player)==enabled,
                        "Native PvP admission changes through the actual server policy for both awakened opponents");
                // Initial scenario reserves are established only after native
                // login/startup stats settle. No prerequisite has run yet.
                caster.state().Intelligence=100;caster.state().MP=HunterMana.maximum(caster.player);
                patient.state().MP=HunterMana.maximum(patient.player);
                double before=HunterMana.current(caster.player),other=HunterMana.current(patient.player);float health=patient.player.getHealth();
                h.assertTrue(before>=HunterMana.cost(caster.player,PowerAbilities.byId(TETHER).cost()),"The positive and denial cases begin with actual affordable native reserves");
                var ability=PowerCatalog.get().abilities().get(TETHER);
                var opponentContext=new FamilyGameTestProbe.Context(h,caster.player,patient.player,ability,false);
                if(enabled)
                    h.assertTrue(FamilyPrerequisiteRunner.nativeReady(opponentContext,ability)&&NativeHunterAccess.hasLearned(caster.player,PowerAbilities.byId(TETHER).name()),"The real opponent enters a learned native-ready action");
                selected=PowerTargets.aimed(caster.player,14);selectionObserved=true;
                observe("before_cast");
                assertChamber();
                h.assertTrue(selected==(enabled?patient.player:null),
                        "The actual native aim selects only the original opponent when PvP permits, or no target when it denies: "+castOperands());
                boolean cast=HunterAbilityRegistry.cast(caster.player,PowerAbilities.byId(TETHER).name());
                castReturned=cast;observe("after_cast");
                if(enabled){
                    h.assertTrue(HunterMana.current(caster.player)<before&&AbilityCooldowns.isOnCooldown(caster.player,"huntersgates",TETHER),
                            "Real PvP tether paid once: returned="+cast+" hp="+health+"->"+patient.player.getHealth()+" mana="+before+"->"+HunterMana.current(caster.player)
                            +" cooldown="+AbilityCooldowns.remainingTicks(caster.player,"huntersgates",TETHER)+" target="+NativeHunterAccess.isValidTarget(caster.player,patient.player)
                            +" range="+caster.player.distanceTo(patient.player)+" los="+PowerCombat.hasLoadedLineOfSight(caster.player,patient.player));
                    h.assertTrue(patient.player.getHealth()<health&&HunterMana.current(caster.player)==before-HunterMana.cost(caster.player,PowerAbilities.byId(TETHER).cost())
                            &&HunterMana.current(patient.player)==other,"A genuine opponent cast produces native damage and spends only its own real mana once");
                }else{
                    h.assertTrue(patient.player.getHealth()==health&&HunterMana.current(caster.player)==before
                            &&!AbilityCooldowns.isOnCooldown(caster.player,"huntersgates",TETHER),
                            "Disabled PvP denies the real cast with no damage, resource payment or cooldown: hp="+health+"->"+patient.player.getHealth()
                                    +" caster_mana="+before+"->"+HunterMana.current(caster.player)+" patient_mana="+other+"->"+HunterMana.current(patient.player)+" "+castOperands());
                }
            }catch(RuntimeException|Error error){observe("cast_failure");throw error;}
            finally{close();}
            h.succeed();
        }
        AABB chamberVolume(){return new AABB(Vec3.atLowerCornerOf(origin.offset(-1,-1,-1)),Vec3.atLowerCornerOf(origin.offset(2,3,5)));}
        AABB chamberInterior(){return new AABB(Vec3.atLowerCornerOf(origin),Vec3.atLowerCornerOf(origin.offset(1,2,4)));}
        void prepareChamber(){
            // Own only this 64-block shell: 18 existing stone floor cells and
            // 46 original air cells. The helper origin is the structure block,
            // one below the template's NBT origin, so helper y=1 is its floor.
            // Its opaque roof also places fresh heightmap-based native Hunter
            // spawns above the chamber. No entity, policy or spawn setting changes.
            h.assertTrue(h.getLevel().getEntities((Entity)null,chamberVolume(),entity->true).isEmpty(),
                    "The original PvP chamber is empty before either player is created");
            for(int x=-1;x<=1;x++)for(int y=-1;y<=2;y++)for(int z=-1;z<=4;z++){
                if(x==0&&y>=0&&y<=1&&z>=0&&z<=3)continue;
                BlockPos pos=origin.offset(x,y,z);
                h.assertTrue(h.getLevel().hasChunkAt(pos),"The chamber owns only loaded original template cells at "+pos);
                var original=h.getLevel().getBlockState(pos);
                var expected=(y==-1?Blocks.STONE:Blocks.AIR).defaultBlockState();
                h.assertTrue(h.getLevel().getBlockEntity(pos)==null&&original.equals(expected),
                        "The chamber preserves the exact original template state at "+pos+": expected="+expected+" actual="+original);
                chamber.put(pos,original);
            }
            h.assertTrue(chamber.size()==64,"The original PvP chamber owns exactly 64 shell blocks");
            for(var pos:chamber.keySet())h.getLevel().setBlock(pos,Blocks.STONE.defaultBlockState(),3);
        }
        void assertChamber(){
            h.assertTrue(chamber.size()==64&&chamber.keySet().stream().allMatch(pos->h.getLevel().getBlockState(pos).is(Blocks.STONE)),
                    "The original opaque PvP shell remains intact until the native cast");
            h.assertTrue(caster.player.isAlive()&&patient.player.isAlive()&&!caster.player.isRemoved()&&!patient.player.isRemoved()
                            &&h.getLevel().getEntity(caster.player.getUUID())==caster.player&&h.getLevel().getEntity(patient.player.getUUID())==patient.player
                            &&caster.player.position().distanceToSqr(Vec3.atBottomCenterOf(origin))<1.0e-8
                            &&patient.player.position().distanceToSqr(Vec3.atBottomCenterOf(origin).add(0,0,3))<1.0e-8,
                    "The same original survival bodies retain their declared positions through native login ticks");
            h.assertTrue(h.getLevel().getEntitiesOfClass(LivingEntity.class,chamberInterior(),
                            entity->entity!=caster.player&&entity!=patient.player).isEmpty(),
                    "No third living entity occupies the original PvP chamber at the cast");
            h.assertTrue(PowerCombat.hasLoadedLineOfSight(caster.player,patient.player),
                    "The original opposing players retain actual native line of sight inside the opaque shell");
        }
        void observe(String phase){
            try{
                var interior=h.getLevel().getEntitiesOfClass(LivingEntity.class,chamberInterior());
                com.mojang.logging.LogUtils.getLogger().info("HG_PVP_CAST_OBSERVATION phase={} enabled={} test_tick={} game_tick={} server_pvp={} shell_blocks={} caster={} patient={} {} interior_count={} first_four={}",
                        phase,enabled,h.getTick(),h.getLevel().getGameTime(),h.getLevel().getServer().isPvpAllowed(),chamber.size(),
                        entityObservation(caster==null?null:caster.player),entityObservation(patient==null?null:patient.player),castOperands(),
                        interior.size(),interior.stream().limit(4).map(this::entityObservation).toList());
            }catch(RuntimeException failure){com.mojang.logging.LogUtils.getLogger().warn("HG_PVP_CAST_OBSERVATION phase={} observation_error={}",phase,failure.getClass().getName());}
        }
        String castOperands(){
            String result="selection_observed="+selectionObserved+" selected="+entityObservation(selected)+" returned="+castReturned;
            return caster==null||patient==null?result:result+" patient_hp="+patient.player.getHealth()+" caster_mana="+HunterMana.current(caster.player)
                    +" patient_mana="+HunterMana.current(patient.player)+" cooldown="+AbilityCooldowns.remainingTicks(caster.player,"huntersgates",TETHER)
                    +" patient_valid="+NativeHunterAccess.isValidTarget(caster.player,patient.player)+" patient_los="+PowerCombat.hasLoadedLineOfSight(caster.player,patient.player);
        }
        String entityObservation(Entity entity){
            return entity==null?"none":entity.getUUID()+"/"+BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType())+"@"+entity.position()
                    +" ticks="+entity.tickCount+" alive="+entity.isAlive()+" removed="+entity.isRemoved()+" same_body="+(h.getLevel().getEntity(entity.getUUID())==entity);
        }
        void restoreChamber(){
            try{PvpBatchFixture.cleanupAll(chamber.entrySet().stream().map(entry->(Runnable)()->{
                var current=h.getLevel().getBlockState(entry.getKey());
                h.assertTrue(current.equals(Blocks.STONE.defaultBlockState())||current.equals(entry.getValue()),
                        "The fixture leaves a foreign change to its PvP shell untouched at "+entry.getKey()+": "+current);
                h.getLevel().setBlock(entry.getKey(),entry.getValue(),3);
                h.assertTrue(h.getLevel().getBlockState(entry.getKey()).equals(entry.getValue()),
                        "The fixture restores only its original PvP shell block at "+entry.getKey());
            }).toArray(Runnable[]::new));}finally{chamber.clear();}
        }
        void close(){
            if(closed)return;closed=true;
            try{PvpBatchFixture.cleanupAll(()->{if(caster!=null)PowerCombat.clear(caster.player);},()->{if(caster!=null)caster.close();},
                    ()->{if(patient!=null)PowerCombat.clear(patient.player);},()->{if(patient!=null)patient.close();},this::restoreChamber);}
            finally{if(registration!=null)registration.close();}
        }
    }
}
