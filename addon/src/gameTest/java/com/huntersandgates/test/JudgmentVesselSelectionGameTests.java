package com.huntersandgates.test;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.families.sans.gametest.JudgmentSelectionFixture;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.integration.auras.MonarchAuraBridge;
import com.huntersandgates.integration.auras.SlrAuraPins;
import net.neoforged.fml.ModList;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.vessel.Vessel;
import net.solocraft.api.vessel.VesselRegistry;
import net.solocraft.init.SololevelingModGameRules;
import net.solocraft.util.JobChangeQuestManager;
import net.solocraft.util.VesselClaimSavedData;
import net.solocraft.util.VesselManager;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class JudgmentVesselSelectionGameTests {
    private static String identity(){return JudgmentNativeAccess.SOUL_WARDEN.toString();}
    private static String type(){return Vessel.Kind.MONARCH.legacyType();}
    private static void pending(TestHunters f){
        f.state().Player=true;
        f.state().Level=Math.max(40,f.player.level().getGameRules().getInt(SololevelingModGameRules.SOLO_LEVELING_JOB_CHANGE_LEVEL));
        f.state().prevLevel=f.state().Level;
        f.state().jobtimer=JobChangeQuestManager.STATE_SELECTION;
        f.state().jobadvpoint=JobChangeQuestManager.requiredPoints(f.player);
        f.state().syncPlayerVariables(f.player);
        PowerProfiles.ensureAwakening(f.player);
    }
    @GameTest(template="formation_arena",batch="judgment_native_vessel_selection",setupTicks=4,timeoutTicks=100)
    public static void nativeSelectionRequiresCertificateAndNeverDirectlyGrantsOrReplacesJob(GameTestHelper h){
        var vessel=VesselRegistry.byId(JudgmentNativeAccess.SOUL_WARDEN).orElseThrow();
        h.assertTrue(vessel==JudgmentNativeAccess.definition()&&!vessel.hasLegacyJobId(),
                "Actual native registered stable Soul Warden definition");
        try(var f=FormationGameTests.prepare(h,PowerMastery.BEGINNER)){
            var p=f.player;pending(f);
            var claims=VesselClaimSavedData.get(p.serverLevel());
            int before=claims.count("vessel:"+identity());
            try{
                h.assertTrue(!VesselRegistry.assign(p,vessel),"Direct native assign may not bypass trial");
                JobChangeQuestManager.selectVessel(p,type(),identity());
                h.assertTrue(VesselRegistry.of(p).isEmpty()&&f.state().JOB==0
                        &&claims.count("vessel:"+identity())==before,"Uncertified native selection changes neither ownership nor claims");
                auraReadOnly(h,p,false);
                JudgmentSelectionFixture.certify(p);
                h.assertTrue(JudgmentTrialStore.canRequestNativeJob(p)&&JudgmentVesselClaim.ready(p),
                        "Explicit synthetic certificate setup permits the actual native selection, not a trial playthrough");
                h.assertTrue(!VesselRegistry.assign(p,vessel),"Even a certificate cannot directly grant a native job");
                p.getPersistentData().putBoolean("slr_command_vessel_selection_authorized",true);
                JobChangeQuestManager.selectVessel(p,type(),identity());
                p.getPersistentData().remove("slr_command_vessel_selection_authorized");
                h.assertTrue(f.state().JOB==0,"Operator selection bypass does not issue the protected job");
                JobChangeQuestManager.selectVessel(p,"ruler",identity());
                h.assertTrue(f.state().JOB==0,"Wrong native Vessel kind is rejected");
                var skills=f.state().abilities;double level=f.state().Level;
                double baseHealth=p.getMaxHealth(),baseMana=net.solocraft.api.HunterMana.maximum(p);
                var combat=yesman.epicfight.world.capabilities.EpicFightCapabilities.getServerPlayerPatch(p);
                h.assertTrue(combat!=null,"The native claimant has its actual Epic Fight resource owner");
                double baseStamina=combat.getMaxStamina();
                JobChangeQuestManager.selectVessel(p,type(),identity());
                h.assertTrue(VesselRegistry.of(p).orElse(null)==vessel
                        &&f.state().JOB==VesselRegistry.CUSTOM_VESSEL_LEGACY_MIRROR
                        &&JobChangeQuestManager.isFinished(p)&&!JobChangeQuestManager.isSelectionPending(p)
                        &&claims.count("vessel:"+identity())==before+1,
                        "Actual SLR selection owns the native claim, stable job identity and native quest finish");
                h.assertTrue(f.state().Level==level&&java.util.Objects.equals(skills,f.state().abilities),
                        "Selection does not grant other vessel powers, free levels or native Authority");
                auraReadOnly(h,p,true);
                nativeReconcilePreservesExistingClaim(h,p);
                p.setHealth((float)(baseHealth*.5));f.state().MP=baseMana*.5;combat.setStamina((float)(baseStamina*.5));
                double hp=p.getHealth(),mana=f.state().MP,stamina=combat.getStamina();
                int previousTick=p.tickCount;p.tickCount+=20-Math.floorMod(p.tickCount,20);
                try{
                    SansNativePassives.tick(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(p));
                    h.assertTrue(SansQualification.stage(p)==JudgmentTrialRules.Stage.SOUL_WARDEN,
                            "The actual finished native claim selects the Warden stage");
                    h.assertTrue(Math.abs(p.getMaxHealth()-baseHealth*1.10)<.01
                            &&Math.abs(net.solocraft.api.HunterMana.maximum(p)-baseMana*1.10)<.01
                            &&Math.abs(combat.getMaxStamina()-baseStamina*1.10)<.01,
                            "Actual native Warden maxima gain the canonical ten percent health, mana and stamina");
                    var bonuses=SansPassiveRules.stage(p);
                    h.assertTrue(bonuses.regeneration()==.10&&bonuses.magic()==.08
                            &&Math.abs(SansNativePassives.manaRegenBonus(p)-.20)<.0001
                            &&Math.abs(SansNativePassives.healthRegen(p,1)-1.20)<.0001,
                            "Warden regeneration adds to the ordinary native recovery modifiers and retains eight percent Sans magic");
                    SansNativePassives.tick(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(p));
                    h.assertTrue(p.getHealth()==hp&&f.state().MP==mana&&combat.getStamina()==stamina,
                            "Applying or refreshing actual native stage maxima never refills current health, mana or stamina");
                    h.assertTrue(Math.abs(p.getMaxHealth()-baseHealth*1.10)<.01
                            &&Math.abs(combat.getMaxStamina()-baseStamina*1.10)<.01,
                            "Refreshing stage modifiers never stacks duplicate maxima");
                    h.assertTrue(com.huntersandgates.tournament.TournamentSuppression.begin(p,
                            com.huntersandgates.platform.HumanPotential.Rank.E, java.util.UUID.randomUUID()),
                            "A genuinely claimed native Warden can enter the existing division without replacing its job");
                    try {
                        p.setHealth(7); f.state().MP=123;
                        SansNativePassives.tick(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(p));
                        h.assertTrue(SansPassiveRules.stage(p).health()==.10
                                &&p.getMaxHealth()<=40.001&&net.solocraft.api.HunterMana.maximum(p)<=1000
                                &&f.state().Mana==net.solocraft.api.HunterMana.maximum(p)
                                &&p.getHealth()==7&&f.state().MP==123,
                                "Final native division caps prevail after Warden modifiers without a resource refill");
                    } finally {com.huntersandgates.tournament.TournamentSuppression.end(p);}
                    h.assertTrue(VesselRegistry.of(p).orElse(null)==vessel
                            &&Math.abs(p.getMaxHealth()-baseHealth*1.10)<.01
                            &&Math.abs(net.solocraft.api.HunterMana.maximum(p)-baseMana*1.10)<.01
                            &&p.getHealth()==7&&f.state().MP==123,
                            "Leaving restores actual Warden maxima and preserves its job, spent health and spent mana");
                }finally{p.tickCount=previousTick;}
                JobChangeQuestManager.selectVessel(p,type(),identity());
                h.assertTrue(VesselRegistry.of(p).orElse(null)==vessel&&claims.count("vessel:"+identity())==before+1,
                        "Duplicate native selection is harmless");
            }finally{claims.release(p.getUUID());}
        }
        h.succeed();
    }

    /** Direct calls to the real native lifecycle handler are component regressions;
     * the focused rendered fixture remains responsible for actual world save/rejoin. */
    private static void nativeReconcilePreservesExistingClaim(GameTestHelper h, net.minecraft.server.level.ServerPlayer player) {
        var state = player.getCapability(net.solocraft.network.SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null).orElseThrow();
        var before = state.serializeNBT(player.registryAccess()).copy();
        var persistent = player.getPersistentData().copy();
        var ledger = VesselClaimSavedData.get(player.serverLevel());
        var claims = ledger.save(new CompoundTag(), player.registryAccess()).copy();
        var family = player.getData(PowerProfiles.FAMILY);
        var progression = player.getData(PowerProfiles.PROGRESSION).copy();
        var certificate = JudgmentTrialStore.read(player).orElseThrow();
        for (int i = 0; i < 3; i++) {
            if (i < 2) VesselManager.onPlayerLogin(new PlayerEvent.PlayerLoggedInEvent(player));
            else VesselManager.onPlayerRespawn(new PlayerEvent.PlayerRespawnEvent(player, false));
            h.assertTrue(before.equals(state.serializeNBT(player.registryAccess()))
                            && persistent.equals(player.getPersistentData())
                            && claims.equals(ledger.save(new CompoundTag(), player.registryAccess()))
                            && family.equals(player.getData(PowerProfiles.FAMILY))
                            && progression.equals(player.getData(PowerProfiles.PROGRESSION))
                            && certificate.equals(JudgmentTrialStore.read(player).orElseThrow())
                            && VesselRegistry.of(player).orElse(null) == JudgmentNativeAccess.definition(),
                    "Native login/respawn reconciliation preserves the actual registered owner, whole claim ledger and qualification without regranting");
        }
    }

    @GameTest(template="formation_arena",batch="judgment_native_vessel_selection",setupTicks=4,timeoutTicks=100)
    public static void nativeReconciliationRejectsMalformedMissingAndOtherOwnedClaims(GameTestHelper h) {
        for (String fault : java.util.List.of("unknown_identity", "wrong_namespace", "noncanonical_identity", "wrong_type", "fractional_job", "missing_claim", "other_owner")) {
            try (var f = FormationGameTests.prepare(h, PowerMastery.BEGINNER)) {
                var p = f.player;
                var ledger = VesselClaimSavedData.get(p.serverLevel());
                var before = ledger.save(new CompoundTag(), p.registryAccess()).copy();
                int beforeCount = ledger.count("vessel:" + identity());
                var other = java.util.UUID.randomUUID();
                try {
                    pending(f);
                    JudgmentSelectionFixture.certify(p);
                    JobChangeQuestManager.selectVessel(p, type(), identity());
                    h.assertTrue(VesselRegistry.of(p).orElse(null) == JudgmentNativeAccess.definition()
                                    && ledger.count("vessel:" + identity()) == beforeCount + 1,
                            "Negative reconciliation fixture starts with an actual guarded native claim");
                    var expected = before.copy();
                    // Deliberately corrupt only this disposable fixture after a real native claim.
                    // A count for another UUID or a stale unrelated key must not protect this owner.
                    switch (fault) {
                        case "unknown_identity" -> f.state().vesselIdentity = "huntersgates:unknown_reconcile_fixture";
                        case "wrong_namespace" -> f.state().vesselIdentity = "unregistered_fixture:soul_warden";
                        case "noncanonical_identity" -> f.state().vesselIdentity = " " + identity() + " ";
                        case "wrong_type" -> f.state().vesselType = "ruler";
                        case "fractional_job" -> f.state().JOB = VesselRegistry.CUSTOM_VESSEL_LEGACY_MIRROR + .5;
                        case "missing_claim", "other_owner" -> {
                            ledger.release(p.getUUID());
                            if (fault.equals("other_owner")) {
                                h.assertTrue(ledger.tryClaim("vessel:" + identity(), other, 0), "Explicit negative fixture reserves another native owner");
                                expected = ledger.save(new CompoundTag(), p.registryAccess()).copy();
                            }
                            h.assertTrue(ledger.tryClaim("vessel:huntersgates:stale_reconcile_fixture", p.getUUID(), 0),
                                    "Explicit negative fixture installs this owner's stale unrelated claim");
                        }
                        default -> throw new AssertionError(fault);
                    }
                    var variables = f.state().serializeNBT(p.registryAccess()).copy();
                    VesselManager.onPlayerLogin(new PlayerEvent.PlayerLoggedInEvent(p));
                    h.assertTrue(expected.equals(ledger.save(new CompoundTag(), p.registryAccess()))
                                    && variables.equals(f.state().serializeNBT(p.registryAccess())),
                            "Native invalid-owner cleanup remains active without reassigning or regranting: " + fault);
                } finally {
                    ledger.release(p.getUUID());
                    ledger.release(other);
                }
                h.assertTrue(before.equals(ledger.save(new CompoundTag(), p.registryAccess())), "Negative fixture restores the complete native claim ledger");
            }
        }
        h.succeed();
    }

    @GameTest(template="formation_arena",batch="judgment_native_vessel_selection",setupTicks=4,timeoutTicks=100)
    public static void explicitNativeReleaseAndResetStayAuthoritative(GameTestHelper h) {
        for (boolean reset : new boolean[]{false, true}) {
            try (var f = FormationGameTests.prepare(h, PowerMastery.BEGINNER)) {
                var p = f.player;
                var ledger = VesselClaimSavedData.get(p.serverLevel());
                var before = ledger.save(new CompoundTag(), p.registryAccess()).copy();
                try {
                    pending(f);
                    JudgmentSelectionFixture.certify(p);
                    JobChangeQuestManager.selectVessel(p, type(), identity());
                    h.assertTrue(VesselRegistry.of(p).orElse(null) == JudgmentNativeAccess.definition(), "Actual guarded native claim before explicit release/reset");
                    if (reset) VesselManager.resetPlayer(p);
                    else VesselManager.releaseClaim(p);
                    h.assertTrue(before.equals(ledger.save(new CompoundTag(), p.registryAccess())), "Explicit native release/reset removes the claim");
                    h.assertTrue(reset ? VesselRegistry.of(p).isEmpty() : VesselRegistry.of(p).orElse(null) == JudgmentNativeAccess.definition(),
                            "The original native release/reset retains its own identity semantics");
                    var variables = f.state().serializeNBT(p.registryAccess()).copy();
                    VesselManager.onPlayerLogin(new PlayerEvent.PlayerLoggedInEvent(p));
                    h.assertTrue(before.equals(ledger.save(new CompoundTag(), p.registryAccess()))
                                    && variables.equals(f.state().serializeNBT(p.registryAccess())),
                            "Reconciliation never recreates an absent claim or reassigns a released/reset owner");
                } finally { ledger.release(p.getUUID()); }
            }
        }
        h.succeed();
    }

    /** Optional-provider assertions extend the existing real guarded selection;
     * they never seed a native vessel identity or alter its qualification fixture. */
    private static void auraReadOnly(GameTestHelper h,net.minecraft.server.level.ServerPlayer player,boolean claimed){
        var state=player.getCapability(net.solocraft.network.SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow();
        var before=state.serializeNBT(player.registryAccess()).copy();
        var persisted=player.getPersistentData().copy();
        var ledger=VesselClaimSavedData.get(player.serverLevel());
        var claimsBefore=ledger.save(new net.minecraft.nbt.CompoundTag(),player.registryAccess()).copy();
        h.assertTrue(MonarchAuraBridge.mappedIdentity(player).orElse("").equals(claimed?identity():"")
                &&MonarchAuraBridge.paletteName(player).orElse("").equals(claimed?"BLUE":""),
                "Only the actual registered native Monarch claim supplies its presentation mapping");
        if(ModList.get().isLoaded("slr_aura")){
            try{
                var lookup=Class.forName(SlrAuraPins.TARGET).getMethod("palette",net.minecraft.world.entity.Entity.class);
                Object actual=lookup.invoke(null,player);
                h.assertTrue(actual instanceof Enum<?> e&&e.name().equals("BLUE")&&SlrAuraPins.supported(),
                        "Both original archives and the actual common native lookup injection are required");
                Object red=java.util.Arrays.stream(Class.forName(MonarchAuraBridge.PALETTE_CLASS).getEnumConstants())
                        .filter(value->value instanceof Enum<?> e&&e.name().equals("RED")).findFirst().orElseThrow();
                Object selected=MonarchAuraBridge.overridePalette(player,red);
                h.assertTrue(claimed?selected==actual:selected==red,
                        "Actual canonical claim overrides the control color; family-only state preserves the original");
            }catch(ReflectiveOperationException error){throw new AssertionError("Exact native Aura lookup unavailable",error);}
        }else h.assertTrue(!SlrAuraPins.supported(),"Absent native Auras retains a disabled injection");
        h.assertTrue(before.equals(state.serializeNBT(player.registryAccess()))&&persisted.equals(player.getPersistentData())
                        &&claimsBefore.equals(ledger.save(new net.minecraft.nbt.CompoundTag(),player.registryAccess())),
                "Aura lookup preserves complete native capability, persistent data and native claim ledger");
    }
}
