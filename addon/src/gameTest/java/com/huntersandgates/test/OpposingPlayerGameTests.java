package com.huntersandgates.test;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.power.*;
import com.huntersandgates.test.extensions.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.util.CooldownManager;

/** Genuine survival login/native targeting. No retaliation damage, target override or private PvP tag. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class OpposingPlayerGameTests {
    private static final String TETHER="super_strength_1"; // retained PvP contract now exercises the ordinary Fighter strike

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
                caster=FamilyTestFixture.opposing(h);patient=FamilyTestFixture.opposing(h);
                caster.observeNativePresences();patient.observeNativePresences();
                h.assertTrue(caster.player.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&patient.player.gameMode.getGameModeForPlayer()==GameType.SURVIVAL
                        &&NativeHunterAccess.isAwakened(caster.player)&&NativeHunterAccess.isAwakened(patient.player),
                        "Both real logged-in players are natively awakened survival participants");
                h.assertTrue(net.solocraft.api.hunter.HunterClassRegistry.assign(patient.player,
                        net.solocraft.api.hunter.HunterClassRegistry.COMBAT_MAGE),"Opposing patient uses its actual native Mage class");
                caster.state().Level=1;caster.state().prevLevel=1;patient.state().Level=1;patient.state().prevLevel=1;
                PowerProfiles.ensureAwakening(caster.player);PowerProfiles.ensureAwakening(patient.player);
                h.assertTrue(!caster.state().Player&&!patient.state().Player&&!caster.player.hasData(PowerProfiles.FAMILY)
                                &&!patient.player.hasData(PowerProfiles.FAMILY),
                        "Native class PvP requires no independent family, System or earlier job grant");
                CooldownManager.set(caster.player,"mana_refresh",12000);CooldownManager.set(patient.player,"mana_refresh",12000);
                var at=h.absolutePos(new BlockPos(8,2,6));caster.player.setPos(at.getX()+.5,at.getY(),at.getZ()+.5);
                patient.player.setPos(caster.player.position().add(0,0,3));caster.player.setYRot(0);caster.player.setXRot(0);
                caster.player.setNoGravity(true);patient.player.setNoGravity(true);
                // Wait real server ticks after login. Never clear spawn protection,
                // hurt immunity, native target relations or retaliation state.
                h.runAfterDelay(65,this::cast);
            }catch(RuntimeException|Error error){close();throw error;}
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
                if(enabled){
                    h.assertTrue(FamilyPrerequisiteRunner.nativeReady(opponentContext,ability)&&NativeHunterAccess.hasLearned(caster.player,PowerAbilities.byId(TETHER).name()),"The real opponent enters a learned native-ready action");
                    boolean cast=HunterAbilityRegistry.cast(caster.player,PowerAbilities.byId(TETHER).name());
                    h.assertTrue(HunterMana.current(caster.player)<before&&AbilityCooldowns.isOnCooldown(caster.player,"huntersgates",TETHER),
                            "Real native Fighter PvP strike paid once: returned="+cast+" hp="+health+"->"+patient.player.getHealth()+" mana="+before+"->"+HunterMana.current(caster.player)
                            +" cooldown="+AbilityCooldowns.remainingTicks(caster.player,"huntersgates",TETHER)+" target="+NativeHunterAccess.isValidTarget(caster.player,patient.player)
                            +" range="+caster.player.distanceTo(patient.player)+" los="+PowerCombat.hasLoadedLineOfSight(caster.player,patient.player));
                    h.assertTrue(patient.player.getHealth()<health&&HunterMana.current(caster.player)==before-HunterMana.cost(caster.player,PowerAbilities.byId(TETHER).cost())
                            &&HunterMana.current(patient.player)==other,"A genuine opponent cast produces native damage and spends only its own real mana once");
                }else{
                    HunterAbilityRegistry.cast(caster.player,PowerAbilities.byId(TETHER).name());
                    h.assertTrue(patient.player.getHealth()==health&&HunterMana.current(caster.player)==before
                            &&!AbilityCooldowns.isOnCooldown(caster.player,"huntersgates",TETHER),
                            "Disabled PvP denies the real cast with no damage, resource payment or cooldown");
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
