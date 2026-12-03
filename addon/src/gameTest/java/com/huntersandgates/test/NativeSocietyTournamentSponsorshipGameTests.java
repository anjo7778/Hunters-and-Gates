package com.huntersandgates.test;

import com.huntersandgates.platform.HumanPotential.Rank;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.tournament.TournamentSavedData;
import com.huntersandgates.tournament.TournamentService;
import com.huntersandgates.tournament.TournamentState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.huntersandgates.currency.WorldCredits;
import java.util.Map;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Recorded-result fixtures exercise real sponsor money and contract settlement, not physical fight acceptance. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyTournamentSponsorshipGameTests {
    @GameTest(template = "empty", batch = "huntersgates_tournament_sponsorship", timeoutTicks = 60)
    public static void recordedArenaResultsUnlockOnlyAnActuallyFundedNativeCampaign(GameTestHelper helper) throws Exception {
        MinecraftServer server = helper.getLevel().getServer(); var nativeData = HunterSocietySavedData.get(server.overworld());
        var carrier = (SocietyServicesCarrier) (Object) nativeData; var priorServices = carrier.hg$getServices(); var priorQuarantine = carrier.hg$getQuarantinedServices();
        var services = new SocietyServicesState(); carrier.hg$setServices(services); carrier.hg$setQuarantinedServices(null);
        var cacheField = TournamentService.class.getDeclaredField("DATA"); cacheField.setAccessible(true);
        @SuppressWarnings("unchecked") var cache = (Map<MinecraftServer, TournamentSavedData>) cacheField.get(null);
        TournamentSavedData previous = cache.get(server); var tournaments = new TournamentState(); cache.put(server, new TournamentSavedData(tournaments));
        var sponsor = new SocietyHunterProfile(UUID.randomUUID(), null, "Actual funded arena sponsor", "E", "Fighter");
        sponsor.level = 1; sponsor.potential = 50; sponsor.awakeningPower = 100; sponsor.powerCeiling = 500; sponsor.marketGold = 10_000;
        sponsor.markIndependent(); HunterProgressionRules.recalculatePower(sponsor); nativeData.putHunterProfile(sponsor);
        long cycle = Math.max(0, nativeData.getSimulationCycle());
        services.life().settings(false, true);
        services.life().enroll(sponsor.hunterId, LifeState.Career.RESEARCHER, LifeState.Specialty.GENERAL, "Study", false, 25, false, cycle, 0, 0);
        services.life().observe(sponsor.hunterId, cycle, 0, 0, true, false, 0, LifeState.Routine.AVAILABLE);
        try (var applicant = TestHunters.awakened(helper); var money = new WorldMoneyWitness(helper)) {
            UUID identity = applicant.player.getUUID(); money.fund(applicant,77);
            var profile = nativeData.getOrCreatePlayerProfile(identity); profile.publicReputation = 0; profile.soloGateClears = 0; profile.partyGateClears = 0;
            services.civic().observe(identity, true, "Arena applicant", 0, "E", CivicState.LicenseStatus.ACTIVE, cycle);
            helper.assertTrue(!CommerceService.requestSponsorship(applicant.player, nativeData, services.commerce(), sponsor.hunterId).ok()
                    && sponsor.marketGold == 10_000 && services.commerce().contracts().isEmpty(), "No gate history or arena record means no sponsorship and no debit");
            var arena = new TournamentState.Arena("minecraft:overworld", 1_000_000, 70, 1_000_000, 8);
            tournaments.registerArena(new TournamentState.ArenaSite(UUID.randomUUID(), "Result fixture only", arena));
            var rules = new TournamentState.Rules(TournamentState.Kind.NATIONAL, TournamentState.Division.OPEN_SUPPRESSED,
                    TournamentState.Format.INDIVIDUAL, Rank.E, 0, 2, 100, 20);
            for (int i = 0; i < 3; i++) {
                UUID event = UUID.randomUUID(); tournaments.create(event, "Recorded result fixture", rules, arena, cycle + i, i, 0);
                tournaments.enroll(event, new TournamentState.Entrant(identity, true, "Arena applicant", 0, null, Rank.E, Rank.E, false, true));
                tournaments.enroll(event, new TournamentState.Entrant(UUID.randomUUID(), false, "Result opponent", 0, null, Rank.E, Rank.E, false, true));
                tournaments.start(event, i * 10L + 1); var match = tournaments.activeMatch(event);
                helper.assertTrue(tournaments.resolve(event, match.id(), identity, TournamentState.Outcome.KNOCKOUT, i * 10L + 2, true), "Fixture records one distinct official result");
            }
            helper.assertTrue(TournamentService.sponsorshipEligible(server, identity) && profile.publicReputation == 0
                    && profile.soloGateClears == 0 && WorldCredits.balance(applicant.player) == 77,
                    "Recorded arena eligibility changes no native rank, gate counter or wallet");
            services.civic().conceal(identity, true);
            helper.assertTrue(!TournamentService.sponsorshipEligible(server, identity), "A public sponsor cannot use a currently concealed result");
            services.civic().conceal(identity, false);
            var funded = CommerceService.requestSponsorship(applicant.player, nativeData, services.commerce(), sponsor.hunterId);
            helper.assertTrue(funded.ok() && sponsor.marketGold == 9500 && WorldCredits.balance(applicant.player) == 77,
                    "Eligible arena results unlock a campaign funded by precisely 500 existing sponsor Credits");
            var contract = services.commerce().contracts().stream().filter(c -> c.id.equals(funded.id())).findFirst().orElseThrow();
            helper.assertTrue(contract.escrow == 500 && contract.status == CommerceState.ContractStatus.ACTIVE
                    && !CommerceService.requestSponsorship(applicant.player, nativeData, services.commerce(), sponsor.hunterId).ok() && sponsor.marketGold == 9500,
                    "The original sponsor cooldown and one escrow prevent repeated funding");
            CommerceService.advance(server, nativeData, services.commerce(), cycle + 1, 8);
            helper.assertTrue(contract.escrow == 500 && !CommerceService.claimProceeds(applicant.player, nativeData, services.commerce()).ok(),
                    "Winning the arena does not manufacture the future gate-clear payout");
            profile.soloGateClears = 1; // Existing native-counter fixture boundary, not an extra production reward.
            CommerceService.advance(server, nativeData, services.commerce(), cycle + 2, 8);
            helper.assertTrue(CommerceService.claimProceeds(applicant.player, nativeData, services.commerce()).ok()
                    && sponsor.marketGold + WorldCredits.balance(applicant.player) == 10_077
                    && contract.escrow == 0 && contract.status == CommerceState.ContractStatus.COMPLETED,
                    "The existing recorded-clear contract transfers the finite escrow and conserves both native wallets");
            CommerceService.advance(server, nativeData, services.commerce(), cycle + 2, 8);
            helper.assertTrue(!CommerceService.claimProceeds(applicant.player, nativeData, services.commerce()).ok(), "Replaying the same cycle cannot pay the sponsorship twice");
            var saved = nativeData.save(new CompoundTag(), helper.getLevel().registryAccess());
            helper.assertTrue(saved.contains(com.huntersandgates.society.SocietyServicesStorage.TAG_KEY), "Native save contains the settled commercial contract");
        } finally {
            nativeData.allHunterProfiles().remove(sponsor); carrier.hg$setServices(priorServices); carrier.hg$setQuarantinedServices(priorQuarantine);
            if (previous == null) cache.remove(server); else cache.put(server, previous); nativeData.setDirty();
        }
        helper.succeed();
    }
}
