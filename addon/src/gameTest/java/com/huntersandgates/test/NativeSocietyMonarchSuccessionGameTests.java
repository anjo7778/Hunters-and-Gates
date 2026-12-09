package com.huntersandgates.test;

import com.huntersandgates.monarch.*;
import com.huntersandgates.policy.*;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.society.*;
import com.huntersandgates.test.equipment.MonarchAuthorityRuntimeFixture;
import java.util.*;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import com.nexshey.huntersociety.data.*;
import net.solocraft.util.VesselClaimSavedData;

/** Earlier mastery/awakening are explicit fixtures. Real native deaths,
 * original claims, periodic reconciliation and new-character admission are observed. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeSocietyMonarchSuccessionGameTests {
    @GameTest(template="empty",batch="monarch_npc_succession",timeoutTicks=700)
    public static void allNinePermanentNpcDeathsReopenOnlyTheirSlotsAndSuccessorsStartFresh(GameTestHelper helper){
        var server=helper.getLevel().getServer();var original=PowerPolicyServer.policy(server);
        var fixtures=new ArrayList<ManagedFamilyFixture>();boolean[] closed={false};
        Runnable cleanup=()->{if(closed[0])return;closed[0]=true;
            try{for(var f:fixtures){VesselClaimSavedData.get(server.overworld()).release(((SocietyHunterProfile)f.profile).hunterId);f.close();}}
            finally{PowerPolicyServer.update(server,PowerPolicyServer.revision(server),original);}};
        PvpBatchFixture.observe(helper,false,cleanup);
        record Previous(String identity,String key,ManagedFamilyFixture fixture,NativeMonarchState state,PowerHolder holder,AuthorityLedger.Progress progress){}
        var previous=new ArrayList<Previous>();
        try{
            var families=new LinkedHashMap<>(original.families());
            for(var definition:MonarchRoster.definitions()){
                var family=definition.npcFamilyId();var rule=families.get(family);
                families.put(family,new PowerPolicy.FamilyRule(PowerPolicy.Availability.SHARED,rule.rarity(),rule.playerWeight(),rule.npcWeight(),true,false,
                        new PowerPolicy.MasteryRule(PowerPolicy.MasteryMode.UNRESTRICTED,PowerMastery.TRANSCENDENT)));
            }
            PowerPolicyServer.update(server,PowerPolicyServer.revision(server),new PowerPolicy(families,original.playerPools(),original.npcPools(),
                    original.npcMastery(),original.playerStart(),new MonarchRules(MonarchRules.Mode.LIVING_WORLD,false,0)));
            var claims=VesselClaimSavedData.get(server.overworld());var view=(NativeVesselClaimView)(Object)claims;
            for(var definition:MonarchRoster.definitions()){
                var f=new ManagedFamilyFixture(helper,PowerFamily.fromId(definition.npcFamilyId()).orElseThrow(),"S");fixtures.add(f);
                NativeSocietyMonarchFixtures.qualify(helper,f.hunter,definition.id());
                MonarchAuthorityRuntimeFixture.attuned(helper,f.hunter);
                var profile=(SocietyHunterProfile)f.profile;var holder=PowerHolder.nativeHunter(profile.hunterId);
                var key=MonarchNativeAccess.claimKey(definition).orElseThrow();
                previous.add(new Previous(definition.id(),key,f,((NativeGrowthCarrier)f.profile).hg$getMonarch(),holder,
                        PowerPolicyServer.authorityLedger(server).progress(holder,definition.id()).orElseThrow()));
            }
            NativeSocietyMonarchAccess.releasePermanentlyDeadClaims(server);
            for(int index=0;index<previous.size();index++){
                var old=previous.get(index);var f=old.fixture();var profile=(SocietyHunterProfile)f.profile;
                helper.assertTrue(view.hg$holdsClaim(old.key(),profile.hunterId),"Reconciliation preserves every living original Monarch slot");
                helper.assertTrue(f.hunter.hurt(f.hunter.damageSources().genericKill(),Float.MAX_VALUE)
                        &&profile.status==HunterLifeStatus.DEAD,"The original native death owner permanently records the actual NPC death: "+old.identity());
                previous.set(index,new Previous(old.identity(),old.key(),f,((NativeGrowthCarrier)f.profile).hg$getMonarch(),old.holder(),old.progress()));
            }
            long started=server.overworld().getGameTime();
            helper.onEachTick(()->{
                if(closed[0])return;
                try{
                    if(previous.stream().anyMatch(p->view.hg$holdsClaim(p.key(),p.holder().id()))){
                        helper.assertTrue(server.overworld().getGameTime()-started<=210,"The real periodic NPC succession callback reopens dead holders' slots");return;
                    }
                    for(var old:previous){
                        helper.assertTrue(((NativeGrowthCarrier)old.fixture().profile).hg$getMonarch().equals(old.state())
                                &&PowerPolicyServer.authorityLedger(server).progress(old.holder(),old.identity()).orElseThrow().equals(old.progress()),
                                "The deceased character's original history is preserved under its own identity");
                        var definition=MonarchRoster.byId(old.identity()).orElseThrow();
                        var next=new ManagedFamilyFixture(helper,PowerFamily.fromId(definition.npcFamilyId()).orElseThrow(),"S");fixtures.add(next);
                        var holder=PowerHolder.nativeHunter(((SocietyHunterProfile)next.profile).hunterId);
                        helper.assertTrue(!holder.equals(old.holder())&&NativeSocietyMonarchAccess.candidate(server,(SocietyHunterProfile)next.profile).isEmpty()
                                &&PowerPolicyServer.authorityLedger(server).progress(holder,old.identity()).isEmpty(),
                                "A new character begins without the old candidate or Authority progress");
                        NativeSocietyMonarchFixtures.qualify(helper,next.hunter,old.identity());
                        var nextState=((NativeGrowthCarrier)next.profile).hg$getMonarch();
                        helper.assertTrue(view.hg$holdsClaim(old.key(),holder.id())&&claims.count(old.key())==1
                                &&nextState.hunterId().equals(holder.id())&&nextState.retainers().stream().noneMatch(r->old.state().retainers().stream().anyMatch(prior->prior.id().equals(r.id())))
                                &&PowerPolicyServer.authorityLedger(server).progress(holder,old.identity()).isEmpty()
                                &&!MonarchAuthorityTrials.partialQualified(next.hunter)&&!MonarchAuthorityTrials.completeQualified(next.hunter)
                                &&!MonarchDisclosure.displayed(server,holder,old.identity()),
                                "A separately awakened successor owns only its new concealed identity and must earn its own Authority: "+old.identity());
                        NativeSocietyMonarchAccess.releasePermanentlyDeadClaims(server);
                        helper.assertTrue(view.hg$holdsClaim(old.key(),holder.id()),"Replaying the old death cannot release a living successor's claim");
                    }
                    com.mojang.logging.LogUtils.getLogger().info("HG_MONARCH_NPC_SUCCESSION identities=9 actual_native_deaths=9 distinct_successors=9 inherited_authority=0");
                    cleanup.run();helper.succeed();
                }catch(Throwable failure){cleanup.run();throw failure;}
            });
        }catch(Throwable failure){cleanup.run();throw failure;}
    }

    @GameTest(template="empty",batch="monarch_npc_succession_preservation",timeoutTicks=150)
    public static void unloadingOrQuarantinedDeathCannotReleaseAnNpcMonarchClaim(GameTestHelper helper){
        try(var f=new ManagedFamilyFixture(helper,PowerFamily.fromId("creation").orElseThrow(),"S")){
            var server=helper.getLevel().getServer();var profile=(SocietyHunterProfile)f.profile;
            var claims=VesselClaimSavedData.get(server.overworld());var view=(NativeVesselClaimView)(Object)claims;
            NativeSocietyMonarchFixtures.qualify(helper,f.hunter,"creation");
            var key=MonarchNativeAccess.claimKey(MonarchRoster.byId("creation").orElseThrow()).orElseThrow();
            try{
                f.hunter.discard();NativeSocietyMonarchAccess.releasePermanentlyDeadClaims(server);
                helper.assertTrue(profile.status!=HunterLifeStatus.DEAD&&view.hg$holdsClaim(key,profile.hunterId),
                        "Removing an ordinary physical presence is not permanent death");
                // Explicit malformed/dead saved-record control, never an actual death claim.
                profile.status=HunterLifeStatus.DEAD;var carrier=(NativeGrowthCarrier)f.profile;
                var malformed=new net.minecraft.nbt.CompoundTag();malformed.putString("future","preserve");
                carrier.hg$setQuarantinedMonarch(malformed);
                NativeSocietyMonarchAccess.releasePermanentlyDeadClaims(server);
                helper.assertTrue(view.hg$holdsClaim(key,profile.hunterId)&&carrier.hg$getQuarantinedMonarch().equals(malformed),
                        "A quarantined original record cannot free a claimed identity or be silently rewritten");
            }finally{claims.release(profile.hunterId);}
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="monarch_player_death_keeps_identity",timeoutTicks=150)
    public static void actualPlayerDeathAndRespawnKeepOriginalMonarchClaimAndAttunement(GameTestHelper helper){
        try(var scene=new MonarchAuthorityAdmissionGameTests.Scene(helper,"evolution")){
            scene.transcendent();var player=scene.fixture.player;var server=player.server;
            MonarchAuthorityRuntimeFixture.attuned(helper,player);
            var before=PowerPolicyServer.authorityLedger(server).progress(scene.holder(),"evolution").orElseThrow();
            var key=MonarchNativeAccess.claimKey(MonarchRoster.byId("evolution").orElseThrow()).orElseThrow();
            var view=(NativeVesselClaimView)(Object)VesselClaimSavedData.get(server.overworld());
            helper.assertTrue(player.hurt(player.damageSources().genericKill(),Float.MAX_VALUE)&&player.isDeadOrDying(),
                    "The original registered survival player actually dies");
            NativeSocietyMonarchAccess.releasePermanentlyDeadClaims(server);
            helper.assertTrue(view.hg$holdsClaim(key,player.getUUID()),"Actual player death does not free a Monarch slot");
            var respawned=server.getPlayerList().respawn(player,false,net.minecraft.world.entity.Entity.RemovalReason.KILLED);
            try{
                helper.assertTrue(respawned!=player&&respawned.getUUID().equals(player.getUUID())&&respawned.isAlive()
                        &&MonarchNativeAccess.identity(respawned).filter("evolution"::equals).isPresent()
                        &&view.hg$holdsClaim(key,respawned.getUUID())
                        &&PowerPolicyServer.authorityLedger(server).progress(scene.holder(),"evolution").orElseThrow().equals(before),
                        "The real PlayerList respawn preserves original Monarch identity, native claim and earned attunement");
            }finally{server.getPlayerList().remove(respawned);respawned.discard();}
        }
        helper.succeed();
    }
}
