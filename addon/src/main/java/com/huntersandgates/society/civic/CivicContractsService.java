package com.huntersandgates.society.civic;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.civic.CivicContractsState.*;
import com.huntersandgates.society.civic.CivicState.*;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.huntersandgates.currency.WorldCredits;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.entity.HunterEntity;

/** Escrow pays actual case work; corruption requires an actual close-range paid encounter. */
final class CivicContractsService {
    private CivicContractsService() {}
    static CivicService.ContractResult fund(ServerPlayer player,UUID caseId,long amount) {
        var server = player.getServer(); CountryServer.requireThread(server); var services = SocietyServices.state(server);
        if (services == null) return fail("Association records are unavailable.");
        var state = services.civic(); var pending = state.investigation(caseId);
        if (state.crimeIntensity() == 0 || pending == null || !pending.awaitingWork())
            return fail("Choose an actual reported case that has not yet been worked.");
        if (!mayRead(player,pending)) return fail("This private case is not available to you.");
        long cycle = Math.max(0,SocietyServices.nativeData(server).getSimulationCycle());
        if (!pending.canResolve(cycle)) return fail("This case is unavailable for review at this time.");
        UUID id = CivicState.derived(player.getUUID(),"investigation_bounty:" + caseId,cycle);
        if (amount < 1 || amount > 1_000_000 || !state.contracts().canFund(id,cycle)) return fail(money(player.server, "Choose 1–1,000,000 Credits for one available investigation contract."));
        Bounty bounty = new Bounty(id,player.getUUID(),caseId,amount,cycle,Status.OPEN,null,-1);
        if (!WorldCredits.spend(player,amount)) return fail(money(player.server, "You do not have enough Credits for this investigation bounty."));
        state.contracts().funded(bounty); SocietyServices.changed(server);
        com.huntersandgates.history.NativeStoryObjectives.investigationChanged(server,id);
        return ok("Funded " + amount + money(player.server, " Credits for actual investigation work. The verdict does not affect the reward."),id);
    }
    static CivicService.ContractResult refund(ServerPlayer player,UUID id) {
        var server = player.getServer(); CountryServer.requireThread(server); var services = SocietyServices.state(server);
        if (services == null) return fail("Association records are unavailable.");
        Bounty bounty = services.civic().contracts().bounty(id);
        if (bounty == null || !bounty.sponsor().equals(player.getUUID()) || bounty.status() == Status.PAID || bounty.status() == Status.REFUNDED)
            return fail("There is no refundable investigation escrow belonging to you.");
        Investigation investigation = services.civic().investigation(bounty.caseId());
        if (bounty.status() == Status.OPEN && investigation != null && investigation.reviewedCycle() >= bounty.createdCycle()
                && investigation.investigator() != null) return fail("That investigation has been worked; its funded reward belongs to the investigator.");
        if (WorldCredits.legacyActive(server) && WorldCredits.balance(player) > 9_007_199_254_740_991L - bounty.amount())
            return fail("Your native wallet cannot receive this exact refund yet.");
        long cycle = Math.max(0,SocietyServices.nativeData(server).getSimulationCycle());
        if (!WorldCredits.add(player,bounty.amount())) return fail(money(player.server, "Your Credits account cannot receive this refund yet; the escrow is retained."));
        services.civic().contracts().settled(id,Status.REFUNDED,null,cycle);
        SocietyServices.changed(server);
        com.huntersandgates.history.NativeStoryObjectives.investigationChanged(server,id);
        return ok(money(player.server, "Returned the unspent investigation escrow to your Credits account."),id);
    }
    static void advance(MinecraftServer server,HunterSocietySavedData data,CivicState state,long cycle) {
        for (Bounty bounty : state.contracts().bounties()) {
            if (bounty.status() != Status.OPEN || bounty.createdCycle() > cycle) continue;
            Investigation work = state.investigation(bounty.caseId());
            if (work != null && work.reviewedCycle() > cycle) continue;
            if (work != null && work.reviewedCycle() >= bounty.createdCycle() && work.investigator() != null) {
                var investigator = data.getHunterProfile(work.investigator());
                if (investigator != null && work.investigator().equals(investigator.hunterId)
                        && investigator.marketGold >= 0 && investigator.marketGold <= Long.MAX_VALUE - bounty.amount()) {
                    investigator.marketGold += bounty.amount(); state.contracts().settled(bounty.id(),Status.PAID,investigator.hunterId,cycle); data.setDirty();
                    com.huntersandgates.history.NativeStoryObjectives.investigationChanged(server,bounty.id());
                }
            } else if (state.crimeIntensity() == 0 || work == null || work.terminal() || cycle - bounty.createdCycle() >= 7)
                state.contracts().settled(bounty.id(),Status.REFUNDABLE,null,cycle);
        }
        state.reviewCoverUps(cycle);
    }
    static List<CivicService.CaseView> cases(ServerPlayer viewer,CivicState state) {
        boolean administrator = CountryServer.canEdit(viewer);
        return state.investigations().stream().filter(c -> !c.terminal() && mayRead(viewer,c)).limit(128)
                .map(c -> new CivicService.CaseView(c.id(),
                        state.identifiableInCase(c.subject(), viewer.getUUID(), administrator)
                                ? state.registration(c.subject()).name() : "Anonymous Hunter",
                        c.country(),c.offense(),c.status(),
                        state.crimeIntensity() > 0 && c.awaitingWork(),
                        state.crimeIntensity() > 0 && c.subject().equals(viewer.getUUID()))).toList();
    }
    static List<CivicService.BountyView> bounties(ServerPlayer viewer,CivicState state) {
        boolean owner = CountryServer.canEdit(viewer);
        return state.contracts().bounties().stream().filter(b -> owner || b.sponsor().equals(viewer.getUUID()))
                .map(b -> new CivicService.BountyView(b.id(),b.caseId(),b.amount(),b.status().name(),
                        b.sponsor().equals(viewer.getUUID()) && (b.status() == Status.OPEN || b.status() == Status.REFUNDABLE),
                        state.identifiableInCase(b.recipient(), viewer.getUUID(), owner)
                                ? state.registration(b.recipient()).name() : "")).toList();
    }
    static List<CivicService.OfficialView> officials(ServerPlayer player,UUID caseId) {
        var services = SocietyServices.state(player.getServer()); if (services == null || services.civic().crimeIntensity() == 0) return List.of();
        var investigation = services.civic().investigation(caseId);
        if (investigation == null || investigation.terminal() || !investigation.subject().equals(player.getUUID())) return List.of();
        var data = SocietyServices.nativeData(player.getServer());
        return services.civic().offices().stream().filter(o -> o.country() == investigation.country() && o.department() == Department.INVESTIGATIONS)
                .flatMap(o -> o.staff().stream()).distinct().filter(id -> receptive(player,data,services.civic(),id))
                .map(id -> new CivicService.OfficialView(id,services.civic().registration(id).name(),200)).toList();
    }
    static CivicService.ContractResult bribe(ServerPlayer player,UUID caseId,UUID officialId) {
        var server = player.getServer(); CountryServer.requireThread(server); var services = SocietyServices.state(server);
        if (services == null || officials(player,caseId).stream().noneMatch(o -> o.id().equals(officialId)))
            return fail("No receptive assigned official is present within six blocks of you.");
        var state = services.civic(); var data = SocietyServices.nativeData(server); var official = data.getHunterProfile(officialId);
        long cycle = Math.max(0,data.getSimulationCycle()); UUID id = CivicState.derived(player.getUUID(),"bribe:" + caseId + ":" + officialId,cycle);
        Investigation pending = state.investigation(caseId);
        if (pending == null || !pending.canResolve(cycle)) return fail("This case is unavailable for review at this time.");
        if (!state.contracts().canBribe(id,cycle) || official.marketGold < 0 || official.marketGold > Long.MAX_VALUE - 200)
            return fail("This official cannot accept that payment.");
        var body = (HunterEntity) player.serverLevel().getEntity(official.presenceEntityId);
        List<UUID> witnesses = CivicEvents.witnesses(player.serverLevel(),player,body.position()).stream()
                .filter(w -> !w.equals(player.getUUID()) && !w.equals(officialId)).limit(8).toList();
        Bribe payment = new Bribe(id,player.getUUID(),officialId,caseId,200,cycle,witnesses,false);
        if (!WorldCredits.spend(player,200)) return fail(money(player.server, "This corrupt official asks for 200 Credits."));
        official.marketGold += 200; state.contracts().bribed(payment); state.resolve(caseId,true,cycle);
        int country = state.registration(officialId).country();
        for (UUID witness : witnesses) {
            state.report(CivicState.derived(id,"bribed_official",cycle),officialId,country,Offense.BRIBERY,witness,Source.WITNESS,cycle);
            state.report(CivicState.derived(id,"bribe_payer",cycle),player.getUUID(),country,Offense.BRIBERY,witness,Source.WITNESS,cycle);
        }
        SocietyServices.changed(server); return ok(money(player.server, "The official took 200 Credits and dismissed the case. Witnessed corruption can reopen it and lead to new warrants."),id);
    }
    private static boolean receptive(ServerPlayer player,HunterSocietySavedData data,CivicState state,UUID id) {
        SocietyHunterProfile profile = data.getHunterProfile(id); Registration registration = state.registration(id);
        if (profile == null || registration == null || registration.concealed() || profile.canonical || profile.status != HunterLifeStatus.ACTIVE
                || !profile.isOperationallyIdle() || profile.morality > 30 || profile.greed < 65 || profile.injuryDaysRemaining > 0
                || profile.presenceEntityId == null) return false;
        var entity = player.serverLevel().getEntity(profile.presenceEntityId);
        return entity instanceof HunterEntity body && body.isAlive() && body.distanceToSqr(player) <= 36 && body.hasLineOfSight(player)
                && HunterPresenceManager.profileFor(data,body) == profile;
    }
    private static boolean mayRead(ServerPlayer viewer,Investigation value) {
        return CountryServer.canEdit(viewer) || value.subject().equals(viewer.getUUID())
                || value.evidence().stream().anyMatch(e -> e.witness().equals(viewer.getUUID()));
    }
    private static CivicService.ContractResult fail(String message) { return new CivicService.ContractResult(false,message,null); }
    private static CivicService.ContractResult ok(String message,UUID id) { return new CivicService.ContractResult(true,message,id); }
    /** Format only payment-owned literal fragments before any name or identity is concatenated. */
    private static String money(net.minecraft.server.MinecraftServer server, String template) {
        return com.huntersandgates.society.WorldCurrencyLabels.forCurrency(template,
                com.huntersandgates.currency.WorldCredits.displaysCredits(server));
    }

}
