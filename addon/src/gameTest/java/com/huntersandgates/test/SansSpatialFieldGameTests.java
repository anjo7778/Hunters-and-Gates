package com.huntersandgates.test;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Explicit unrestricted same-job test world with actual native selections and claims.
 * Real logged-in PvP, exact entry mana and live native teleport paths; no arbitrary connection interception. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class SansSpatialFieldGameTests {
    @GameTest(template="formation_arena",batch=PvpBatchFixture.SHARED_JOB_BATCH,setupTicks=4,timeoutTicks=145)
    public static void prisonDeniesPaidAbilityDepartureButPreservesWalkingAndNativeAdminTravel(GameTestHelper h){new Pair(h,false).start();}
    @GameTest(template="formation_arena",batch=PvpBatchFixture.SHARED_JOB_BATCH,setupTicks=4,timeoutTicks=145)
    public static void prisonChecksArrivalAndRespectsFullNativeResistance(GameTestHelper h){new Pair(h,true).start();}
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_sansspatialfieldgametests_2d5553373135")
    public static void absoluteDominionCannotSubstituteLegacyAuthorityForTrueQualification(GameTestHelper h){
        try(var f=FormationGameTests.prepare(h,PowerMastery.TRANSCENDENT)){
            f.state().Level=100;f.state().prevLevel=100;f.state().Player=true;PowerProfiles.ensureAwakening(f.player);
            var ability=PowerCatalog.get().abilities().get("sans_absolute_dominion");
            h.assertTrue(ability!=null&&!SansQualification.trueAuthority(f.player)&&!SansRoadmapRules.eligible(f.player,ability),
                    "Authored Authority root exists but old System status and Transcendent mastery do not invent native Sans attunement");
            f.state().Mana=HunterMana.maximum(f.player);f.state().MP=f.state().Mana;double before=HunterMana.current(f.player);
            HunterAbilityRegistry.cast(f.player,ability.name());
            h.assertTrue(HunterMana.current(f.player)==before&&!AbilityCooldowns.isOnCooldown(f.player,"huntersgates",ability.id())
                    &&h.getLevel().getEntitiesOfClass(SansSpatialFieldController.class,f.player.getBoundingBox().inflate(48),s->s.ownedBy(f.player)).isEmpty(),
                    "Unavailable actual Authority hook fails closed with no source, payment or cooldown");
            PowerCombat.clear(f.player);
        }h.succeed();
    }
    private static final class Pair {
        final GameTestHelper h;final boolean arrival;TestHunters caster,traveller;PvpBatchFixture.Registration registration;boolean closed;
        Pair(GameTestHelper h,boolean arrival){this.h=h;this.arrival=arrival;}
        void start(){
            registration=PvpBatchFixture.observe(h,true,this::close);
            try{
                caster=TestHunters.opposing(h);traveller=TestHunters.opposing(h);
                caster.observeNativePresences();traveller.observeNativePresences();
                prepare(caster);prepare(traveller);
                var claims=net.solocraft.util.VesselClaimSavedData.get(h.getLevel());
                String key=com.huntersandgates.monarch.MonarchNativeAccess.claimKey(com.huntersandgates.monarch.MonarchRoster.byId("judgment").orElseThrow()).orElseThrow();
                h.assertTrue(h.getLevel().getGameRules().getInt(net.solocraft.init.SololevelingModGameRules.SOLO_LEVELING_MONARCH_LIMIT)==4,
                        "Both original spatial pairs use the explicit finite native four-player test-world capacity");
                if(claims.count(key)==4){
                    var refused=java.util.UUID.randomUUID();
                    try{h.assertTrue(!claims.tryClaim(key,refused,4)&&claims.count(key)==4,
                            "The actual native claim ledger still refuses a fifth owner at the configured finite limit");}
                    finally{claims.release(refused);}
                }
                var at=h.absolutePos(new BlockPos(8,2,6));caster.player.setPos(at.getX()+.5,at.getY(),at.getZ()+.5);
                traveller.player.setPos(caster.player.position().add(0,0,4));caster.player.setYRot(0);caster.player.setXRot(0);
                traveller.player.setYRot(0);traveller.player.setXRot(0);
                caster.player.setNoGravity(true);traveller.player.setNoGravity(true);
                h.runAfterDelay(65,this::exercise);
            }catch(RuntimeException|Error error){close();throw error;}
        }
        void prepare(TestHunters f){
            f.qualifyUnrestrictedJob(h,"judgment");
            f.state().Level=95;f.state().prevLevel=95;
            var portfolio=PowerProgression.get(f.player).orElseThrow();var progress=portfolio.families().get("sans");
            var next=portfolio.progress("sans",progress.preserveLegacy(PowerMastery.MASTER,progress.legacyAbilities()));
            h.assertTrue((next.equals(portfolio)||PowerProgression.updatePlayer(f.player,portfolio.revision(),next))
                            &&PowerProgression.earned(f.player,"sans").ordinal()>=PowerMastery.MASTER.ordinal(),
                    "The genuinely selected earlier Soul Warden owns its actual Master class research checkpoint");
            PowerProfiles.ensureAwakening(f.player);PowerProfiles.ensureAwakening(f.player);
            net.solocraft.util.CooldownManager.set(f.player,"mana_refresh",12000);
        }
        void exercise(){
            if(closed)return;
            try{
                h.assertTrue(NativeHunterAccess.isValidTarget(caster.player,traveller.player),"Native PvP policy and login grace genuinely admit opponents");
                for(var f:new TestHunters[]{caster,traveller}){f.state().Mana=HunterMana.maximum(f.player);f.state().MP=f.state().Mana;}
                double mana=HunterMana.current(caster.player);int price=(int)Math.ceil(HunterMana.maximum(caster.player)*.18);
                var ability=PowerCatalog.get().abilities().get("sans_spatial_prison");HunterAbilityRegistry.cast(caster.player,ability.name());
                h.assertTrue(HunterMana.current(caster.player)==mana-price&&AbilityCooldowns.isOnCooldown(caster.player,"huntersgates",ability.id()),"Prison enters through one exact native 18% payment and thirty-second root clock");
                var fields=h.getLevel().getEntitiesOfClass(SansSpatialFieldController.class,caster.player.getBoundingBox().inflate(48),s->s.ownedBy(caster.player));
                h.assertTrue(fields.size()==1,"Exactly one native paid Prison controller");var field=fields.getFirst();
                for(int i=0;i<19;i++)field.tick();h.assertTrue(!field.active(),"The complete one-second charge is retained");field.tick();h.assertTrue(field.active(),"Actual source activates after the tell");
                if(arrival){
                    // This is an ordinary native administrative correction, outside the field. It is intentionally unrestricted.
                    var outside=field.position().add(5,-.1,5);traveller.player.connection.teleport(outside.x,outside.y,outside.z,135,0);
                    traveller.player.setYRot(135);traveller.player.setXRot(0);
                }
                Vec3 before=traveller.player.position();double balance=HunterMana.current(traveller.player);
                HunterAbilityRegistry.cast(traveller.player,PowerCatalog.get().abilities().get("shortcut").name());
                h.assertTrue(traveller.player.position().equals(before)&&HunterMana.current(traveller.player)==balance
                        &&!AbilityCooldowns.isOnCooldown(traveller.player,"huntersgates","shortcut"),
                        arrival?"Active hostile arrival field denies before a native payment":"Active hostile departure field denies before a native payment");
                if(arrival){
                    traveller.player.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
                    HunterAbilityRegistry.cast(traveller.player,PowerCatalog.get().abilities().get("shortcut").name());
                    h.assertTrue(!traveller.player.position().equals(before)&&HunterMana.current(traveller.player)<balance
                            &&AbilityCooldowns.isOnCooldown(traveller.player,"huntersgates","shortcut"),"Full native resistance preserves a genuine paid teleport into the field");
                }else{
                    double speed=traveller.player.getAttributeValue(Attributes.MOVEMENT_SPEED);
                    traveller.player.move(MoverType.SELF,new Vec3(.75,0,0));
                    h.assertTrue(traveller.player.position().distanceTo(before)>.7&&traveller.player.getAttributeValue(Attributes.MOVEMENT_SPEED)==speed
                            &&!PowerOperations.externalMotionBlocked(traveller.player),"Prison leaves walking speed, collision and ordinary movement controls intact");
                    var correction=traveller.player.position().add(-.25,0,0);traveller.player.connection.teleport(correction.x,correction.y,correction.z,0,0);
                    h.assertTrue(traveller.player.position().distanceToSqr(correction)<.001,"Native correction/admin travel is never globally intercepted");
                    field.discard();before=traveller.player.position();HunterAbilityRegistry.cast(traveller.player,PowerCatalog.get().abilities().get("shortcut").name());
                    h.assertTrue(!traveller.player.position().equals(before)&&HunterMana.current(traveller.player)<balance
                            &&AbilityCooldowns.isOnCooldown(traveller.player,"huntersgates","shortcut"),"Source removal immediately releases the same real native teleport path");
                }
            }finally{close();}
            h.succeed();
        }
        void close(){
            if(closed)return;closed=true;
            try{PvpBatchFixture.cleanupAll(()->{if(caster!=null)PowerCombat.clear(caster.player);},()->{if(traveller!=null)PowerCombat.clear(traveller.player);},
                    ()->{if(caster!=null)caster.close();},()->{if(traveller!=null)traveller.close();});}
            finally{if(registration!=null)registration.close();}
        }
    }
}
