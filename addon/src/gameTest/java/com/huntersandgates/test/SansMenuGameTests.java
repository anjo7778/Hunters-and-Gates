package com.huntersandgates.test;

import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.families.sans.*;
import com.huntersandgates.families.sans.gametest.SansQualificationFixture;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import io.netty.buffer.Unpooled;
import java.util.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** The production menu is a readout, never a second permission or payment owner. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class SansMenuGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=90,batch="class_job_sansmenugametests_d8dd7bcd1de4")
    public static void sansMenuCastCommandPaysAffordablePhantomQuoteAndRefusesUnaffordableRetry(GameTestHelper h)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        try(var f=FormationGameTests.prepare(h,PowerMastery.ADVANCED)){
            var player=f.player;String id="gaster_blaster";
            f.state().Level=48;f.state().prevLevel=48;PowerProfiles.ensureAwakening(player);
            f.state().Mana=HunterMana.maximum(player);
            net.solocraft.util.CooldownManager.set(player,"mana_refresh",12000);
            h.assertTrue(SansBlasterProfiles.preferred(player,SansBlasterProfiles.Profile.PHANTOM),
                    "The actual level 48 Advanced owner has earned the Phantom preference");
            AbilityCooldowns.clear(player,"huntersgates",id);
            var ability=PowerCatalog.get().abilities().get(id);
            int standard=HunterMana.cost(player,PowerAbilities.byId(id).cost());
            int quoted=NativeCastCommits.previewPlayerMana(player,ability);
            int balance=quoted+(standard-quoted)/2;
            h.assertTrue(quoted==SansBlasterProfiles.weightedPrice(standard,.70)&&balance>quoted&&balance<standard,
                    "The fixture has enough for the displayed Phantom quote but strictly less than the original Standard cost");
            f.state().MP=balance;
            var displayed=row(SansMenuNetwork.snapshot(player,false),id);
            h.assertTrue(displayed.mana()==quoted&&displayed.lock().isBlank()&&displayed.learned()
                    &&HunterMana.current(player)==balance&&!HunterMana.isFree(player),
                    "The real menu enables the learned affordable Phantom cast for a paying survival owner");
            var command=player.createCommandSourceStack().withPermission(0).withSuppressedOutput();
            h.assertTrue(!command.hasPermission(1),"The panel command fixture has no operator permission");
            var dispatcher=player.server.getCommands().getDispatcher();
            var receipts=new ArrayList<NativeCastCommits.Receipt>();
            try{
                try(var watch=NativeCastCommits.observe(player,20,receipts::add).orElseThrow()){
                    h.assertTrue(dispatcher.execute("hunterpowers cast "+id,command)==1,
                            "The exact panel command at permission level 0 reaches the native registry at the displayed affordable price");
                }
                var sources=player.serverLevel().getEntitiesOfClass(PowerConstructEntity.class,player.getBoundingBox().inflate(12),
                        source->source.ownedBy(player)&&source.sourceAbility().equals(id)&&source.kind()==PowerConstructEntity.BLASTER);
                int cooldown=AbilityCooldowns.remainingTicks(player,"huntersgates",id);
                h.assertTrue(receipts.size()==1&&receipts.getFirst().paidAmount()==quoted
                        &&HunterMana.current(player)==balance-quoted&&cooldown>0
                        &&sources.size()==1&&PowerCombat.activeConstructs(player)==1&&sources.getFirst().renderAdmitted()
                        &&sources.getFirst().blasterProfile()==SansBlasterProfiles.Profile.PHANTOM,
                        "The command pays exactly one native Phantom quote, admits one owned source, and starts only its real cooldown");
                h.assertTrue(dispatcher.execute("hunterpowers cast "+id,command)==0
                        &&HunterMana.current(player)==balance-quoted&&PowerCombat.activeConstructs(player)==1
                        &&AbilityCooldowns.remainingTicks(player,"huntersgates",id)==cooldown,
                        "A same-tick cooldown refusal cannot spend again, duplicate its source, or restart recovery");

                PowerCombat.clear(player);AbilityCooldowns.clear(player,"huntersgates",id);f.state().MP=quoted-1;
                var refused=new ArrayList<NativeCastCommits.Receipt>();
                try(var watch=NativeCastCommits.observe(player,20,refused::add).orElseThrow()){
                    h.assertTrue(dispatcher.execute("hunterpowers cast "+id,command)==0,
                            "The same command at permission level 0 still refuses an unaffordable Phantom cast");
                }
                h.assertTrue(refused.isEmpty()&&HunterMana.current(player)==quoted-1
                        &&PowerCombat.activeConstructs(player)==0&&!AbilityCooldowns.isOnCooldown(player,"huntersgates",id),
                        "Unaffordable refusal produces no payment receipt, resource change, source, or free cooldown");
            }finally{PowerCombat.clear(player);}
        }h.succeed();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=90,batch="class_job_sansmenugametests_c8df1b6c0d2f")
    public static void sansMenuReadoutPreservesNativeStateAndMatchesActualProfilePayments(GameTestHelper h){
        try(var f=FormationGameTests.prepare(h,PowerMastery.TRANSCENDENT)){
            f.state().Level=100;f.state().prevLevel=100;PowerProfiles.ensureAwakening(f.player);
            f.state().Mana=HunterMana.maximum(f.player);f.state().MP=f.state().Mana;
            net.solocraft.util.CooldownManager.set(f.player,"mana_refresh",12000);
            h.assertTrue(SansBlasterProfiles.preferred(f.player,SansBlasterProfiles.Profile.TITAN)
                    &&SansSustainedProfiles.select(f.player,SansSustainedProfiles.Mode.ARMOR,true),"Explicit eligible preferences prepare the displayed native quotes");
            AbilityCooldowns.set(f.player,"huntersgates","gaster_blaster",137);
            var progression=f.player.getData(PowerProfiles.PROGRESSION).copy();var trial=JudgmentTrialStore.read(f.player);
            var session=PowerCombat.castSession(f.player);var learned=learned(f.player);var clocks=clocks(f.player);
            var nativeJob=net.solocraft.api.vessel.VesselRegistry.of(f.player);String rank=NativeHunterAccess.rank(f.player);
            double balance=HunterMana.current(f.player),maximum=HunterMana.maximum(f.player),level=f.state().Level;
            int branches=SansQualification.branchMask(f.player),sources=PowerCombat.activeConstructs(f.player);
            h.assertTrue(!SansQualification.newTranscendent(f.player),"Old Transcendent mastery alone has not supplied the independent new entitlement");
            var snapshot=SansMenuNetwork.snapshot(f.player,true);
            for(var ability:PowerCatalog.get().abilities().values())if(ability.family().equals("sans"))
                h.assertTrue(NativeCastCommits.previewPlayerMana(f.player,ability)==row(snapshot,ability.id()).mana(),"Every displayed cost uses the same native next-cast quote");
            var bytes=new RegistryFriendlyByteBuf(Unpooled.buffer(),h.getLevel().registryAccess());
            try{
                SansMenuNetwork.State.CODEC.encode(bytes,snapshot);
                h.assertTrue(SansMenuNetwork.State.CODEC.decode(bytes).equals(snapshot)&&!bytes.isReadable(),"The actual bounded native menu codec preserves the full owner-scoped snapshot");
            }finally{bytes.release();}
            h.assertTrue(HunterMana.current(f.player)==balance&&HunterMana.maximum(f.player)==maximum&&f.state().Level==level
                    &&PowerCombat.castSession(f.player).equals(session)&&PowerCombat.activeConstructs(f.player)==sources
                    &&f.player.getData(PowerProfiles.PROGRESSION).equals(progression)&&JudgmentTrialStore.read(f.player).equals(trial)
                    &&learned(f.player).equals(learned)&&clocks(f.player).equals(clocks)&&SansQualification.branchMask(f.player)==branches
                    &&net.solocraft.api.vessel.VesselRegistry.of(f.player).equals(nativeJob)&&NativeHunterAccess.rank(f.player).equals(rank)
                    &&!SansQualification.newTranscendent(f.player),"Repeated preview, snapshot, and codec work changes no native resources, cooldowns, session, skills, job, rank, or qualification");
            var expectedRoots=new TreeSet<>(com.huntersandgates.families.sans.ranged.RangedLegacyRoutes.legacyIds());
            h.assertTrue(expectedRoots.size()==71&&expectedRoots.containsAll(List.of("monarch_judgment_domain","monarch_judgment_manifestation")),
                    "The exact historical readout roster retains all 69 preserved Sans roots and both Monarch Judgment techniques");
            h.assertTrue(expectedRoots.add(com.huntersandgates.families.sans.ranged.RangedUtilityRules.EYE)
                            &&expectedRoots.add(com.huntersandgates.families.sans.ranged.RangedUtilityRules.BREAK_FREE)&&expectedRoots.size()==73,
                    "The two explicit utility roots extend the historical roster without replacing or reusing an original ID");
            var displayedRoots=new TreeSet<String>();snapshot.abilities().forEach(ability->displayedRoots.add(ability.id()));
            h.assertTrue(snapshot.owner().equals(f.player.getUUID())&&snapshot.world().equals(h.getLevel().dimension().location())
                    &&snapshot.abilities().size()==73&&displayedRoots.equals(expectedRoots),
                    "The actual owner-scoped readout includes exactly every preserved root, both Monarch Judgment techniques and both explicit utility roots");
            int titan=SansBlasterProfiles.weightedPrice(HunterMana.cost(f.player,PowerAbilities.byId("gaster_blaster").cost()),2.75);
            h.assertTrue(row(snapshot,"gaster_blaster").mana()==titan&&row(snapshot,"gaster_blaster").cooldown()>0,
                    "The Titan price and existing native recovery are displayed without restarting the clock");
            h.assertTrue(row(snapshot,"sans_gaster_constellation").mana()==Math.ceil(maximum*.10),"Constellation deployment remains fixed native ten-percent despite the selected Titan profile");
            h.assertTrue(row(snapshot,"sans_bone_armor").mana()==HunterMana.cost(f.player,PowerAbilities.byId("sans_bone_armor").cost()),
                    "Selecting sustained Armor preserves its original native admission quote");
            h.assertTrue(row(snapshot,"sans_absolute_dominion").lock().contains("Authority")
                    &&row(snapshot,"sans_absolute_dominion").lock().contains("Unavailable")
                    &&(snapshot.availableProfiles()&(1<<SansSustainedProfiles.Mode.AUTHORITY.ordinal()))==0
                    &&!SansQualification.trueAuthority(f.player),"Unavailable genuine native Authority has an explicit reason and no selectable new profile");

            AbilityCooldowns.clear(f.player,"huntersgates","gaster_blaster");
            paid(h,f,"gaster_blaster",titan);PowerCombat.clear(f.player);
            f.state().MP=maximum;paid(h,f,"sans_bone_armor",row(snapshot,"sans_bone_armor").mana());PowerCombat.clear(f.player);
            SansQualificationFixture.newTranscendent(f.player);PowerProfiles.ensureAwakening(f.player);f.state().MP=maximum;
            var qualified=SansMenuNetwork.snapshot(f.player,false);
            h.assertTrue(row(qualified,"sans_gaster_constellation").lock().isBlank(),"Only the explicit independent qualification fixture unlocks the new source");
            paid(h,f,"sans_gaster_constellation",row(qualified,"sans_gaster_constellation").mana());PowerCombat.clear(f.player);
        }h.succeed();
    }
    private static SansMenuNetwork.Ability row(SansMenuNetwork.State state,String id){return state.abilities().stream().filter(row->row.id().equals(id)).findFirst().orElseThrow();}
    private static Map<String,Boolean> learned(ServerPlayer p){
        var values=new TreeMap<String,Boolean>();for(var a:PowerCatalog.get().abilities().values())if(a.family().equals("sans"))values.put(a.id(),NativeHunterAccess.hasLearned(p,a.name()));return Map.copyOf(values);
    }
    private static Map<String,Integer> clocks(ServerPlayer p){
        var values=new TreeMap<String,Integer>();for(var a:PowerCatalog.get().abilities().values())if(a.family().equals("sans"))values.put(a.id(),AbilityCooldowns.remainingTicks(p,"huntersgates",a.id()));return Map.copyOf(values);
    }
    private static void paid(GameTestHelper h,TestHunters f,String id,int quoted){
        var receipts=new ArrayList<NativeCastCommits.Receipt>();double before=HunterMana.current(f.player);
        try(var watch=NativeCastCommits.observe(f.player,20,receipts::add).orElseThrow()){HunterAbilityRegistry.cast(f.player,PowerCatalog.get().abilities().get(id).name());}
        h.assertTrue(receipts.size()==1&&receipts.getFirst().paidAmount()==quoted&&before-HunterMana.current(f.player)==quoted
                &&AbilityCooldowns.isOnCooldown(f.player,"huntersgates",id),"Actual native "+id+" admission commits exactly the displayed price and its own cooldown");
    }
}
