package com.huntersandgates.test;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.power.*;
import com.huntersandgates.test.extensions.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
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
        Pair(GameTestHelper h,boolean enabled){this.h=h;this.enabled=enabled;}
        void start(){
            registration=PvpBatchFixture.observe(h,enabled,this::close);
            try{
                encloseOriginalPair();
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
            }catch(RuntimeException|Error error){close();throw error;}
        }
        private void encloseOriginalPair(){
            // Explicit initial scene geometry, entirely inside the existing
            // 32x16x32 arena. Keep both original bodies and their three-block
            // separation; native opaque blocks isolate their real target query.
            // No foreign entity is removed and no targeting rule is overridden.
            for(int x=4;x<=12;x++)for(int y=1;y<=6;y++)for(int z=2;z<=13;z++)
                if(x==4||x==12||y==1||y==6||z==2||z==13)
                    h.setBlock(new BlockPos(x,y,z),Blocks.STONE);
            h.setBlock(new BlockPos(4,4,7),Blocks.GLOWSTONE);
        }
        private String target(net.minecraft.world.entity.LivingEntity entity){
            if(entity==null)return "none";
            String type=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
            return entity.getUUID()+"/"+type.substring(0,Math.min(64,type.length()))+"@"+entity.blockPosition().toShortString();
        }
        private String observedState(){
            // Read the pinned native tag directly; remainingTicks may clear
            // expired cooldown metadata and is not a passive diagnostic getter.
            return "tick="+caster.player.level().getGameTime()+"/hp="+patient.player.getHealth()
                    +"/mp="+HunterMana.current(caster.player)+"/raw_max="+caster.state().Mana
                    +"/native_max="+HunterMana.maximum(caster.player)
                    +"/cooldown_deadline="+caster.player.getPersistentData().getLong("cd_huntersgates:"+TETHER);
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
                double range=ability.steps().getFirst().number("range",14);
                var selected=PowerTargets.aimed(caster.player,range);
                var candidates=PowerTargets.hostiles(caster.player,range,16).stream()
                        .filter(t->t.getEyePosition().subtract(caster.player.getEyePosition()).normalize().dot(PowerTargets.aim(caster.player))>.55)
                        .limit(4).map(this::target).toList();
                String initial=observedState(),scene="selected="+target(selected)+"/candidates="+candidates;
                h.assertTrue(selected==(enabled?patient.player:null),
                        "The declared two-player scene has the exact original native target for its PvP policy; "+scene+"; "+initial);
                var opponentContext=new FamilyGameTestProbe.Context(h,caster.player,patient.player,ability,false);
                if(enabled){
                    h.assertTrue(FamilyPrerequisiteRunner.nativeReady(opponentContext,ability)&&NativeHunterAccess.hasLearned(caster.player,PowerAbilities.byId(TETHER).name()),"The real opponent enters a learned native-ready action");
                    boolean cast=HunterAbilityRegistry.cast(caster.player,PowerAbilities.byId(TETHER).name());
                    h.assertTrue(HunterMana.current(caster.player)<before&&AbilityCooldowns.isOnCooldown(caster.player,"huntersgates",TETHER),
                            "Real PvP tether paid once: returned="+cast+" hp="+health+"->"+patient.player.getHealth()+" mana="+before+"->"+HunterMana.current(caster.player)
                            +" cooldown="+AbilityCooldowns.remainingTicks(caster.player,"huntersgates",TETHER)+" target="+NativeHunterAccess.isValidTarget(caster.player,patient.player)
                            +" range="+caster.player.distanceTo(patient.player)+" los="+PowerCombat.hasLoadedLineOfSight(caster.player,patient.player));
                    h.assertTrue(patient.player.getHealth()<health&&HunterMana.current(caster.player)==before-HunterMana.cost(caster.player,PowerAbilities.byId(TETHER).cost())
                            &&HunterMana.current(patient.player)==other,"A genuine opponent cast produces native damage and spends only its own real mana once"
                                    +"; "+scene+"; before="+initial+"; after="+observedState());
                }else{
                    boolean cast=HunterAbilityRegistry.cast(caster.player,PowerAbilities.byId(TETHER).name());
                    h.assertTrue(patient.player.getHealth()==health&&HunterMana.current(caster.player)==before
                            &&!AbilityCooldowns.isOnCooldown(caster.player,"huntersgates",TETHER),
                            "Disabled PvP denies the real cast with no damage, resource payment or cooldown"
                                    +"; returned="+cast+"; "+scene+"; before="+initial+"; after="+observedState());
                }
            }finally{close();}
            h.succeed();
        }
        void close(){
            if(closed)return;closed=true;
            try{PvpBatchFixture.cleanupAll(()->{if(caster!=null)PowerCombat.clear(caster.player);},()->{if(caster!=null)caster.close();},
                    ()->{if(patient!=null)PowerCombat.clear(patient.player);},()->{if(patient!=null)patient.close();});}
            finally{if(registration!=null)registration.close();}
        }
    }
}
