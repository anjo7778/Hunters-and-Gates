package com.huntersandgates.society.commerce;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.network.SocietyView;
import com.huntersandgates.society.mixin.GuildOffersAccessor;
import com.nexshey.huntersociety.data.GuildMemberGrade;
import com.nexshey.huntersociety.data.GuildStrategy;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterRecruitmentOffer;
import com.nexshey.huntersociety.data.HunterRecruitmentOfferStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.economy.GuildEconomyRules;
import com.nexshey.huntersociety.economy.GuildTreasuryManager;
import com.nexshey.huntersociety.market.FreeAgentMarket;
import com.nexshey.huntersociety.market.HunterRecruitmentContractManager;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.guild.GuildData;
import net.solocraft.guild.GuildSavedData;
import static com.huntersandgates.society.commerce.OrganizationsState.*;

/** Adds missing succession and regional offices around the native guild owner, contract manager and treasury. */
public final class GuildOrganizationService {
    public static final long BRANCH_SETUP=500;
    public static final long BRANCH_DAILY=25;
    public record BranchView(int country,String name,String status,String lastRecruitment,boolean mayClose){}
    public record OrganizationView(UUID guildId,String name,String leader,String politics,List<BranchView> branches,boolean maySponsor,String financialStatus){}
    private GuildOrganizationService(){}

    /** Exactly one queued native guild per work unit; no second daily guild simulator. */
    static void advanceOne(MinecraftServer server,HunterSocietySavedData data,CommerceState commerce,long cycle){
        OrganizationsState state=commerce.organizations;GuildSavedData guilds=GuildSavedData.get(server.overworld());
        if(state.cursor>=state.pending.size()&&cycle>state.pendingCycle){
            state.pending.clear();guilds.allGuilds().stream().map(g->g.id).filter(Objects::nonNull).sorted()
                    .limit(MAX_GUILDS).forEach(state.pending::add);state.cursor=0;state.pendingCycle=cycle;
            state.organizations.values().removeIf(org->{
                if(guilds.getGuild(org.guildId)!=null)return false;
                org.branches.values().forEach(branch->withdraw(data,org.guildId,branch,"Guild no longer exists"));return true;
            });commerce.changed();
        }
        UUID guildId=state.nextGuild(cycle);
        if(guildId==null)return;
        // Old saves can have completed guilds in the processed prefix. Drain without replaying them.
        var org=state.organization(guildId);
        if(state.cursor<state.pending.size() || org!=null && org.lastCycle<state.pendingCycle)
            reconcileGuild(server,data,commerce,guildId,state.pendingCycle);
        org=state.organization(guildId);
        boolean deferred=org!=null && org.lastCycle<state.pendingCycle && guilds.getGuild(guildId)!=null;
        if(state.finishGuild(deferred))commerce.changed();
    }

    /** Trusted server operation; public for native integration and deterministic replay tests. */
    public static void reconcileGuild(MinecraftServer server,HunterSocietySavedData data,CommerceState commerce,UUID guildId,long cycle){
        thread(server);if(cycle<0)return;GuildSavedData guilds=GuildSavedData.get(server.overworld());GuildData guild=guilds.getGuild(guildId);
        if(guild==null)return;OrganizationsState state=commerce.organizations;
        Organization org=state.organizations.get(guildId);
        if(org==null){if(state.organizations.size()>=MAX_GUILDS)return;org=new Organization(guildId);state.organizations.put(guildId,org);}
        if(cycle<org.lastCycle)return;
        // Release obsolete commitments before reviewing the shared payroll budget for any office.
        for (Branch branch : org.branches.values()) {
            var offer = branch.offer == null ? null : data.getHunterRecruitmentOffer(branch.offer);
            if (offer == null || offer.status == null || !offer.isOpen() || offer.hunterId == null) continue;
            var candidate = data.getHunterProfile(offer.hunterId);
            var pending = currentOffer(data, offer, candidate);
            if (pending.shouldWithdraw(guild.id, branch,
                    candidate == null ? null : candidate.hunterId, candidate == null ? null : candidate.slrGuildId,
                    guild.getHunter(offer.hunterId) != null, cycle)) {
                withdraw(data, guild.id, branch, pending.deceased() ? "Candidate died" : cycle > offer.expiresCycle
                        ? "Regional offer expired" : "Candidate already joined a guild");
            }
        }
        // A native signing later on the same day can invalidate an earlier quote.
        // Detect a same-day transfer without running the office or charging it twice.
        if (org.raidMandate() != null) {
            UUID deputy = org.raidMandate().deputy();
            var profile = data.getHunterProfile(deputy);
            boolean dead = (profile != null && deputy.equals(profile.hunterId) && profile.status == HunterLifeStatus.DEAD)
                    || com.huntersandgates.society.life.HunterMortality.recorded(data, deputy);
            // Temporary unavailability is not a change of office. Require a matching roster and profile.
            boolean knownOffice = profile != null && deputy.equals(profile.hunterId)
                    && guild.id.equals(profile.slrGuildId) && guild.getHunter(deputy) != null && profile.guildGrade != null;
            if (org.reconcileRaidMandate(guild.ownerUUID, dead ? deputy : null)
                    || (knownOffice && org.reconcileRaidOffice(deputy, profile.guildGrade == GuildMemberGrade.VICE_MASTER,
                            profile.joinedGuildCycle, profile.lastPromotionCycle, cycle))) {
                commerce.changed();
                data.setDirty(); // A same-cycle revocation can return before the daily save marker.
            }
        }
        if(cycle==org.lastCycle)return;
        UUID previousLeader=org.leader;
        boolean sameOwner=Objects.equals(org.observedOwner,guild.ownerUUID);
        // A rostered incumbent can be temporarily unreadable. Leave this cycle open for retry.
        if (sameOwner && previousLeader != null && !playerOwned(server,guild,data)
                && guild.getHunter(previousLeader) != null
                && rosterProfile(previousLeader, data.getHunterProfile(previousLeader)) == null
                && !com.huntersandgates.society.life.HunterMortality.recorded(data, previousLeader))
            return;
        if(!sameOwner){
            org.observedOwner=guild.ownerUUID;org.leader=null;org.challenger=null;org.resolveChallenge=-1;
            org.fiscal=GuildFiscalRecovery.initial();
        }
        List<SocietyHunterProfile> members=members(guild,data);
        if(playerOwned(server,guild,data)){
            org.leader=null;org.challenger=null;org.resolveChallenge=-1;org.outcome="Player ownership preserved";
        }else if(data.getProfile(guildId)!=null){
            org.fiscal=org.fiscal.observe(cycle,Math.max(0,GuildTreasuryManager.balance(guild,data)),nativePayroll(guild,data));
            SocietyHunterProfile incumbent=find(members,org.leader);
            if(incumbent==null){
                // A departing leader's name is not a succession instruction.
                SocietyHunterProfile named=find(members, resolveLeader(guild, sameOwner ? org : null, members));
                SocietyHunterProfile successor=named!=null?named:members.stream().max(Comparator.comparingInt(GuildOrganizationService::leadership)
                        .thenComparing(p->p.hunterId)).orElse(null);
                if(successor!=null)appoint(guild,org,members,successor,cycle,org.leader==null?"Leadership reconciled":"Successor elected after vacancy");
                else{org.leader=null;org.challenger=null;org.resolveChallenge=-1;org.outcome="Vacant; no living guild member";}
            }else{
                projectLeader(guild,org,members,incumbent);
                if(!incumbent.canonical)politics(guild,org,members,incumbent,cycle);
                else{org.challenger=null;org.resolveChallenge=-1;}
            }
            maybeOpenAutonomousBranch(server,data,commerce,guild,org,cycle);
        }
        for(Branch branch:org.branches.values())workBranch(server,data,commerce,guild,branch,cycle);
        if(sameOwner&&previousLeader!=null&&org.leader!=null&&!previousLeader.equals(org.leader))
            publishLeadership(server,guild,org,cycle);
        org.lastCycle=cycle;commerce.changed();data.setDirty();guilds.markDirty();
        if (org.leader != null && data.getProfile(guildId) != null)
            com.huntersandgates.history.NativeChronicleRuntime.observeGuild(server, data, guildId, cycle);
        if (sameOwner && previousLeader != null && org.leader != null && !previousLeader.equals(org.leader))
            com.huntersandgates.history.NativeChronicleRuntime.guildSuccession(
                    server, data, guild.id, previousLeader, org.leader, cycle);
    }

    /** Read current native salary commitments; duplicates and an oversized native roster fail closed. */
    private static long nativePayroll(GuildData guild,HunterSocietySavedData data){
        if(guild.hunters.size()>50)return Long.MAX_VALUE;
        var ids=new java.util.HashSet<UUID>();long total=0;
        for(var member:guild.hunters){
            if(member==null||member.id==null||!ids.add(member.id))return Long.MAX_VALUE;
            var profile=data.getHunterProfile(member.id);
            if(profile==null||!member.id.equals(profile.hunterId)||!guild.id.equals(profile.slrGuildId))return Long.MAX_VALUE;
            if(profile.status==HunterLifeStatus.DEAD||profile.status==HunterLifeStatus.RETIRED)continue;
            long salary=profile.dailySalary;
            if(salary<0||salary>Long.MAX_VALUE-total)return Long.MAX_VALUE;
            total+=salary;
        }
        return total;
    }

    /** New optional extension expenses must preserve native payroll. Player ownership is unchanged. */
    public static boolean permitsDiscretionarySpending(MinecraftServer server,HunterSocietySavedData data,GuildData guild,long amount){
        return permitsDiscretionarySpending(server,data,guild,amount,null);
    }

    private static boolean permitsDiscretionarySpending(MinecraftServer server,HunterSocietySavedData data,
                                                         GuildData guild,long amount,UUID settling){
        thread(server);
        if(guild==null||amount<0)return false;
        var services=SocietyServices.state(server);if(services==null)return false;
        var org=services.commerce().organizations.organization(guild.id);
        var offers = recruitmentCommitments(data, guild, org);
        return offers != null && discretionaryBudget(server, data, guild, org, amount, settling, offers);
    }

    private static boolean discretionaryBudget(MinecraftServer server, HunterSocietySavedData data, GuildData guild,
                                                Organization org, long amount, UUID settling,
                                                List<GuildFiscalRecovery.OpenOffer> offers) {
        // Keep owner discretion when there is no outstanding recruitment obligation.
        if (playerOwned(server, guild, data)) {
            if (offers.isEmpty() && settling == null) return true;
        } else if (data.getProfile(guild.id) == null) return false;
        return coversBudget(data, guild, org, amount, settling, offers);
    }

    private static boolean permitsBudget(HunterSocietySavedData data, GuildData guild, Organization org,
                                         long amount, UUID settling) {
        var offers = recruitmentCommitments(data, guild, org);
        return offers != null && coversBudget(data, guild, org, amount, settling, offers);
    }

    private static boolean coversBudget(HunterSocietySavedData data, GuildData guild, Organization org,
                                        long amount, UUID settling, List<GuildFiscalRecovery.OpenOffer> offers) {
        // Only the office signing its own offer may include those exact terms in proposed spend.
        if (settling != null && (org == null || org.branches.values().stream()
                .noneMatch(branch -> settling.equals(branch.offer)))) return false;
        long payroll = nativePayroll(guild, data);
        if (payroll == Long.MAX_VALUE) return false;
        var recovery = org == null ? GuildFiscalRecovery.initial() : org.fiscal;
        return recovery.permitsWithOffers(GuildTreasuryManager.balance(guild, data), payroll, amount,
                data.getSimulationCycle(), offers, settling);
    }

    /** Read the native map once, including home offers. Null means incomplete proof, never free money. */
    private static List<GuildFiscalRecovery.OpenOffer> recruitmentCommitments(HunterSocietySavedData data,
                                                                             GuildData guild, Organization org) {
        if (!((Object) data instanceof GuildOffersAccessor access)) return null;
        var offers = access.huntersgates$recruitmentOffers();
        if (offers == null || guild.id == null || org != null && !guild.id.equals(org.guildId)) return null;
        var offices = new HashMap<UUID, Branch>();
        if (org != null) for (var branch : org.branches.values()) {
            if (branch.offer == null) continue;
            var linked = data.getHunterRecruitmentOffer(branch.offer);
            if (linked == null || linked != offers.get(branch.offer) || !guild.id.equals(linked.guildId)
                    || offices.put(branch.offer, branch) != null) return null;
        }
        long cycle = data.getSimulationCycle();
        var open = new ArrayList<GuildFiscalRecovery.OpenOffer>();
        for (var entry : offers.entrySet()) {
            var offer = entry.getValue();
            if (offer == null || offer.guildId == null) return null;
            if (!guild.id.equals(offer.guildId)) continue;
            var branch = offices.get(entry.getKey());
            if (offer.status == null) return null;
            if (branch == null && !offer.isOpen()) continue; // Unlinked native history carries no pending terms.
            var status = RegionalOffer.funding(regionalOffer(offer), entry.getKey(), guild.id, branch, cycle);
            if (status == RegionalOffer.Funding.UNVERIFIED) return null;
            if (status == RegionalOffer.Funding.RELEASED) continue;
            if (offer.signingBonus < 0 || offer.salaryOffer < 0
                    || offer.signingBonus > Long.MAX_VALUE - offer.salaryOffer) return null;
            if (branch == null) {
                // Native-only offers have no regional withdrawal authority. Reserve the open terms as recorded.
                open.add(new GuildFiscalRecovery.OpenOffer(offer.id, offer.expiresCycle, offer.signingBonus, offer.salaryOffer));
                continue;
            }
            var candidate = data.getHunterProfile(offer.hunterId);
            var commitment = currentOffer(data, offer, candidate).commitment(guild.id, branch,
                    candidate == null ? null : candidate.hunterId, candidate == null ? null : candidate.slrGuildId,
                    guild.getHunter(offer.hunterId) != null, cycle, offer.signingBonus, offer.salaryOffer);
            if (commitment != null) open.add(commitment);
        }
        return open;
    }

    /** Owner-only raid instructions. The server generates a fresh revision even for a reappointment.
     * Pass the displayed Organization.raidPolicyRevision(), including after revocation. */
    public static CommerceService.Result setRaidDelegation(ServerPlayer principal, UUID guildId, UUID expected,
            GuildRaidMandate.Mode mode, UUID deputy, long expires, long perRaidLimit, long extraReserve) {
        var server = principal.server;
        thread(server);
        if (guildId == null) return failure("Choose a current guild.");
        var guild = GuildSavedData.get(server.overworld()).getGuild(guildId);
        if (guild == null || !guildId.equals(guild.id) || !principal.getUUID().equals(guild.ownerUUID) || mode == null)
            return failure("Only the current guild owner may change raid delegation.");
        var data = SocietyServices.nativeData(server);
        var services = SocietyServices.state(server);
        var org = services == null ? null : services.commerce().organizations.organization(guildId);
        if (org == null || !guild.ownerUUID.equals(org.observedOwner)
                || !Objects.equals(expected, org.raidPolicyRevision()))
            return failure("Guild ownership or raid instructions changed. Refresh before continuing.");
        GuildRaidMandate next = null;
        if (mode != GuildRaidMandate.Mode.MANUAL) {
            long now = data.getSimulationCycle();
            if (now < 0 || expires <= now || perRaidLimit < 0 || extraReserve < 0
                    || deputy == null || deputy.equals(guild.ownerUUID) || !guild.canOperate(deputy)
                    || !eligibleDeputy(server, data, guild, services.civic(), deputy, now))
                return failure("Select an available vice master and valid raid limits.");
            next = new GuildRaidMandate(UUID.randomUUID(), guildId, guild.ownerUUID,
                    deputy, mode, now, expires, perRaidLimit, extraReserve);
        }
        if (!org.replaceRaidMandate(expected, next))
            return failure("Raid instructions changed or are already manual. Refresh before continuing.");
        services.commerce().changed();
        data.setDirty();
        return success(mode == GuildRaidMandate.Mode.MANUAL ? "Raid delegation revoked." : "Raid limits saved.",
                org.raidPolicyRevision());
    }

    private static boolean eligibleDeputy(MinecraftServer server, HunterSocietySavedData data, GuildData guild,
                                          CivicState civic, UUID deputy, long issued) {
        var license = civic.registration(deputy);
        if (license == null || license.player() || license.status() != CivicState.LicenseStatus.ACTIVE) return false;
        var member = data.getHunterProfile(deputy);
        return member != null && deputy.equals(member.hunterId) && member.guildGrade == GuildMemberGrade.VICE_MASTER
                && joinedBy(member, issued) && member.lastPromotionCycle <= issued
                && member.injuryDaysRemaining <= 0 && !com.huntersandgates.society.life.HunterMortality.recorded(data, deputy)
                && mayManageMember(server, guild, member, civic);
    }

    /**
     * Check the whole current operations quote immediately before the native dispatcher commits.
     * The caller owns the unique deployment, team, Gate, risk and permissions. Never use at settlement.
     */
    public static boolean permitsDelegatedRaid(MinecraftServer server, UUID guildId, UUID deputy,
                                                UUID revision, long quotedCost) {
        return reviewDelegatedRaid(server, guildId, deputy, revision, quotedCost)
                == GuildRaidMandate.Decision.WITHIN_LIMITS;
    }

    /** Private owner report for a server quote. Recompute for display and never cache as authority. */
    public static Optional<GuildRaidMandate.Alert> raidNotice(ServerPlayer viewer, UUID guildId, UUID deputy,
                                                             UUID revision, long quotedCost) {
        var server = viewer.server;
        thread(server);
        if (guildId == null) return Optional.empty();
        var guild = GuildSavedData.get(server.overworld()).getGuild(guildId);
        if (guild == null || !guildId.equals(guild.id) || !viewer.getUUID().equals(guild.ownerUUID))
            return Optional.empty();
        return raidAdvice(server, guild, deputy, revision, quotedCost)
                .map(reason -> new GuildRaidMandate.Alert(reason, deputy == null || !guild.canOperate(deputy)));
    }

    private static Optional<GuildRaidMandate.Notice> raidAdvice(MinecraftServer server, GuildData guild, UUID deputy,
                                                                UUID revision, long quotedCost) {
        var services = SocietyServices.state(server);
        var org = services == null ? null : services.commerce().organizations.organization(guild.id);
        if (org == null || !Objects.equals(guild.ownerUUID, org.observedOwner)) return Optional.empty();
        var data = SocietyServices.nativeData(server);
        return Optional.of(GuildRaidMandate.notice(org, revision, guild.id, guild.ownerUUID, deputy,
                data.getSimulationCycle(), quotedCost,
                issued -> eligibleDeputy(server, data, guild, services.civic(), deputy, issued),
                amount -> permitsBudget(data, guild, org, amount, null)));
    }

    /** Only a current, eligible and funded proposal may be referred for a fresh owner decision. */
    public static GuildRaidMandate.Decision reviewDelegatedRaid(MinecraftServer server, UUID guildId, UUID deputy,
                                                                UUID revision, long quotedCost) {
        thread(server);
        var refused = GuildRaidMandate.Decision.REFUSED;
        if (guildId == null || deputy == null || revision == null || quotedCost < 0) return refused;
        var guild = GuildSavedData.get(server.overworld()).getGuild(guildId);
        if (guild == null || !guildId.equals(guild.id) || !guild.canOperate(deputy)) return refused;
        return raidAdvice(server, guild, deputy, revision, quotedCost).map(reason -> reason.decision).orElse(refused);
    }

    private static void publishLeadership(MinecraftServer server,GuildData guild,Organization org,long cycle){
        var services=SocietyServices.state(server);var regions=countries(server);
        Integer home=regions==null?null:regions.guildCountry(guild.id);
        if(services==null||home==null)return;
        // Do not expose the new leader's private identity or internal political motives.
        String name=guild.name==null?"Hunter Guild":guild.name.replaceAll("[\\p{Cntrl}§]"," ").strip();
        if(name.isBlank())name="Hunter Guild";
        name=name.substring(0,Math.min(80,name.length()));
        var civic=services.civic();
        civic.publishOrganization(com.huntersandgates.society.civic.CivicState.derived(guild.id,"native_leadership:"+org.leader,cycle),
                com.huntersandgates.society.civic.CivicState.Topic.GUILD_LEADERSHIP,guild.id,name,home,cycle,
                "A new guild master was appointed through the recorded native leadership process.");
    }

    /** Read-only identity for civic policy; a synthetic native owner UUID is never mistaken for a hunter. */
    public static UUID leaderId(MinecraftServer server,UUID guildId){
        var services=SocietyServices.state(server);if(services==null)return null;
        var data=SocietyServices.nativeData(server);GuildData guild=GuildSavedData.get(server.overworld()).getGuild(guildId);
        if(guild==null||playerOwned(server,guild,data))return null;
        return resolveLeader(guild, services.commerce().organizations.organization(guildId), members(guild,data));
    }

    private static UUID resolveLeader(GuildData guild, Organization org, List<SocietyHunterProfile> members) {
        var living = new HashMap<UUID,String>();
        for (var member : members) living.put(member.hunterId, member.name);
        return OrganizationsState.currentLeader(org, guild.ownerUUID, guild.ownerName, living);
    }

    public static CommerceService.Result openBranch(ServerPlayer player,HunterSocietySavedData data,CommerceState commerce,UUID guildId,int country){
        thread(player.server);GuildData guild=GuildSavedData.get(player.server.overworld()).getGuild(guildId);
        if(guild==null||!Objects.equals(guild.ownerUUID,player.getUUID()))return failure("Only the native guild owner may fund a regional office.");
        return openBranch(player.server,data,commerce,guild,country,Math.max(0,data.getSimulationCycle()));
    }
    private static CommerceService.Result openBranch(MinecraftServer server,HunterSocietySavedData data,CommerceState commerce,GuildData guild,int country,long cycle){
        CountryState countries=countries(server);if(countries==null||country<0||country>=countries.countries().size())return failure("The regional registry is unavailable.");
        Integer home=countries.guildCountry(guild.id);
        if(home==null||home==country)return failure("Choose a registered region outside the guild's home region.");
        if(!lawful(countries,home,country))return failure("Both regions must allow ordinary travel for an overseas office.");
        Organization org=commerce.organizations.organizations.get(guild.id);
        if(org!=null&&(org.branches.containsKey(country)||org.branches.size()>=MAX_BRANCHES))return failure("The guild already has this office or has reached its three-office limit.");
        if(org==null&&commerce.organizations.organizations.size()>=MAX_GUILDS)return failure("The regional organization registry is full.");
        if(!permitsDiscretionarySpending(server,data,guild,BRANCH_SETUP))
            return failure("The guild is preserving native payroll during financial recovery.");
        if(!GuildTreasuryManager.spend(guild,BRANCH_SETUP,data,GuildTreasuryManager.FlowKind.OPERATIONS))return failure("The guild treasury needs "+BRANCH_SETUP+money(server, " Credits; operating each funded day costs another ")+BRANCH_DAILY+".");
        if(org==null){org=new Organization(guild.id);org.observedOwner=guild.ownerUUID;commerce.organizations.organizations.put(guild.id,org);}
        org.branches.put(country,new Branch(country,cycle));commerce.changed();data.setDirty();
        return success(money(server, "Regional recruitment office opened for 500 guild Credits. Funded days cost 25; native signing bonuses and salaries are additional."),guild.id);
    }
    public static CommerceService.Result closeBranch(ServerPlayer player,HunterSocietySavedData data,CommerceState commerce,UUID guildId,int country){
        thread(player.server);GuildData guild=GuildSavedData.get(player.server.overworld()).getGuild(guildId);
        if(guild==null||!Objects.equals(guild.ownerUUID,player.getUUID()))return failure("Only the native guild owner may close this office.");
        Organization org=commerce.organizations.organizations.get(guildId);Branch branch=org==null?null:org.branches.get(country);
        if(branch==null)return failure("This regional office does not exist.");
        withdraw(data,guild.id,branch,"Regional office closed");org.branches.remove(country);commerce.changed();data.setDirty();
        return success("Regional office closed. Unaccepted offers were withdrawn; completed native contracts remain valid.",guildId);
    }

    private static RegionalOffer regionalOffer(HunterRecruitmentOffer offer) {
        return new RegionalOffer(offer.id, offer.guildId, offer.hunterId, offer.createdCycle, offer.expiresCycle, offer.isOpen());
    }

    private static RegionalOffer currentOffer(HunterSocietySavedData data, HunterRecruitmentOffer offer,
                                               SocietyHunterProfile candidate) {
        boolean dead = candidate != null && Objects.equals(offer.hunterId, candidate.hunterId) && candidate.status == HunterLifeStatus.DEAD
                || com.huntersandgates.society.life.HunterMortality.recorded(data, offer.hunterId);
        return new RegionalOffer(offer.id, offer.guildId, offer.hunterId, offer.createdCycle, offer.expiresCycle, offer.isOpen(), dead);
    }

    private static boolean recruitable(HunterSocietySavedData data, SocietyHunterProfile hunter) {
        return hunter != null && !hunter.canonical && hunter.isFreeAgent()
                && !com.huntersandgates.society.life.HunterMortality.recorded(data, hunter.hunterId)
                && hunter.isAvailable() && !hunter.retirementRequested;
    }

    /** Compatibility entry point for callers checking a registered offer at the current native cycle. */
    public static boolean permitsOffer(MinecraftServer server, HunterSocietySavedData data, HunterRecruitmentOffer offer) {
        if (offer == null) return true;
        return permitsOffer(server, data, GuildSavedData.get(server.overworld()).getGuild(offer.guildId),
                data.getHunterProfile(offer.hunterId), offer, data.getSimulationCycle());
    }

    /** The native manager owns scoring and payment. Recheck the supplied participants against its current records. */
    public static boolean permitsOffer(MinecraftServer server, HunterSocietySavedData data, GuildData guild,
                                       SocietyHunterProfile hunter, HunterRecruitmentOffer offer, long cycle) {
        if (offer == null) return true;
        var services=SocietyServices.state(server);if(services==null)return true;var state=services.commerce().organizations;
        if(!state.ownedOffers.contains(offer.id))return true;
        if (data != SocietyServices.nativeData(server) || guild == null || !recruitable(data, hunter)
                || data.getHunterRecruitmentOffer(offer.id) != offer
                || data.getHunterProfile(offer.hunterId) != hunter
                || GuildSavedData.get(server.overworld()).getGuild(offer.guildId) != guild) return false;
        Organization org=state.organizations.get(offer.guildId);if(org==null)return false;
        CountryState countries=countries(server);if(countries==null)return false;Integer home=countries.guildCountry(offer.guildId);
        for(Branch branch:org.branches.values())if(offer.id.equals(branch.offer)){
            if (!currentOffer(data, offer, hunter).canConsider(guild.id, branch, hunter.hunterId, hunter.slrGuildId,
                    guild.getHunter(hunter.hunterId) != null, cycle, data.getSimulationCycle())) return false;
            var citizen=countries.citizen(offer.hunterId);
            return home!=null&&citizen!=null&&citizen.active()&&citizen.residence()==branch.country
                    &&lawful(countries,home,branch.country)&&GuildTreasuryManager.canSpend(guild,BRANCH_DAILY,data)
                    &&offer.signingBonus>=0&&offer.salaryOffer>=0&&offer.signingBonus<=Long.MAX_VALUE-offer.salaryOffer
                    &&permitsDiscretionarySpending(server,data,guild,offer.signingBonus+offer.salaryOffer,offer.id);
        }return false;
    }

    /** A public notice may describe only a currently funded and lawful regional office.
     * Does not promise an open recruitment offer or authorize a new contract. */
    public static boolean currentFundedOffice(MinecraftServer server,HunterSocietySavedData data,
                                              CommerceState commerce,UUID guildId,int country,long cycle){
        if(server==null||!server.isSameThread()||data==null||commerce==null||guildId==null||cycle<0)return false;
        CountryState countries=countries(server);
        if(countries==null||country<0||country>=countries.countries().size())return false;
        Integer home=countries.guildCountry(guildId);
        GuildData guild=GuildSavedData.get(server.overworld()).getGuild(guildId);
        var organization=commerce.organizations.organization(guildId);
        if(home==null||home==country||guild==null||organization==null||!lawful(countries,home,country))return false;
        return organization.branches().stream().anyMatch(branch->branch.country==country
                &&branch.funded()&&branch.lastWorkCycle()==cycle);
    }

    public static List<OrganizationView> views(ServerPlayer player,HunterSocietySavedData data,CommerceState commerce){
        CountryState countries=countries(player.server);GuildSavedData guilds=GuildSavedData.get(player.server.overworld());List<OrganizationView> rows=new ArrayList<>();
        for(Organization org:commerce.organizations.organizations.values()){
            GuildData guild=guilds.getGuild(org.guildId);if(guild==null)continue;
            List<BranchView> branches=org.branches.values().stream().map(b->new BranchView(b.country,
                    countries!=null&&b.country<countries.countries().size()?countries.country(b.country).name():"Region "+(b.country+1),
                    b.funded?"OPEN":"SUSPENDED",b.outcome,Objects.equals(guild.ownerUUID,player.getUUID()))).toList();
            rows.add(new OrganizationView(guild.id,guild.name,publicLeader(player,guild,org,data),
                    org.challenger==null?org.outcome:"Leadership vote scheduled for day "+org.resolveChallenge,branches,CommerceService.canGuildSponsor(player.server,data,guild.id),
                    playerOwned(player.server,guild,data)?"Player-managed treasury":switch(org.fiscal.stage()){
                        case HEALTHY -> "Ordinary native treasury operations";
                        case WATCH -> "Treasury under review";
                        case RESTRUCTURING -> "Financial recovery: new discretionary expenses paused";
                    }));
        }return List.copyOf(rows);
    }

    private static String publicLeader(ServerPlayer viewer,GuildData guild,Organization org,HunterSocietySavedData data){
        var services=SocietyServices.state(viewer.server);
        boolean player = playerOwned(viewer.server,guild,data);
        UUID id = player ? guild.ownerUUID : resolveLeader(guild,org,members(guild,data));
        if (id == null) return "Awaiting leadership confirmation";
        var leader = player ? null : data.getHunterProfile(id);
        var registration=services==null||id==null?null:services.civic().registration(id);
        if(registration!=null&&registration.concealed())return "Undisclosed leader";
        if(registration!=null)return safeCardText(registration.name(),160);
        if(leader!=null)return safeCardText(leader.name,160);
        if(Objects.equals(guild.ownerUUID,viewer.getUUID()))return safeCardText(guild.ownerName,160);
        return "Leadership recorded; identity not published";
    }

    /** Only used for already authorized paginated guild records; never returns hidden member wallets or potential. */
    public static SocietyView.GuildPanel dashboard(ServerPlayer viewer,HunterSocietySavedData data,CommerceState commerce,CivicState civic,UUID guildId){
        thread(viewer.server);
        GuildData guild=GuildSavedData.get(viewer.server.overworld()).getGuild(guildId);
        Organization org=commerce.organizations.organization(guildId);
        if(guild==null||org==null)return null;
        boolean owner=Objects.equals(guild.ownerUUID,viewer.getUUID());
        var countries=countries(viewer.server);
        var roster=new ArrayList<SocietyView.GuildMember>();
        for(var member:members(guild,data)){
            var disclosed=civic.publicProfile(member.hunterId).orElse(null);
            if(disclosed==null)continue;
            roster.add(new SocietyView.GuildMember(safeCardText(disclosed.name(),80),safeCardText(disclosed.rank(),16),
                    owner&&member.guildGrade!=null?member.guildGrade.name():"",
                    owner&&mayManageMember(viewer.server,guild,member,civic)?member.hunterId.toString():""));
        }
        var offices=org.branches.values().stream().map(b->new SocietyView.GuildOffice(b.country,
                safeCardText(countries!=null&&b.country<countries.countries().size()?countries.country(b.country).name():"Region "+(b.country+1),128),
                b.funded,safeCardText(b.outcome,256),owner)).toList();
        return new SocietyView.GuildPanel(publicLeader(viewer,guild,org,data),
                safeCardText(org.challenger==null?org.outcome:"Leadership vote scheduled for day "+org.resolveChallenge,256),
                owner,owner?Math.max(0,GuildTreasuryManager.balance(guild,data)):-1,roster,offices,
                owner?administration(viewer.server,guild,data,org,countries):null);
    }
    private static SocietyView.GuildAdministration administration(MinecraftServer server,GuildData guild,HunterSocietySavedData data,
                                                                  Organization org,CountryState countries){
        var living=members(guild,data);
        int available=0,recovering=0,committed=0;long salaries=0;
        for(var p:living){
            if(p.status==HunterLifeStatus.INJURED||p.injuryDaysRemaining>0)recovering++;
            else if(p.isAvailable())available++;else committed++;
            long daily=Math.max(0L,p.dailySalary);
            salaries=daily>Long.MAX_VALUE-salaries?Long.MAX_VALUE:salaries+daily;
        }
        var profile=data.getProfile(guild.id);int target=profile==null?-1:profile.targetRosterSize;
        if(target<0||target>50)target=-1;
        Integer home=countries==null?null:countries.guildCountry(guild.id);
        if(home!=null&&(home<0||home>=countries.countries().size()))home=null;
        var regions=new ArrayList<SocietyView.GuildRegion>();
        if(home!=null)for(var country:countries.countries()){
            int id=country.id();if(id==home)continue;
            boolean travel=lawful(countries,home,id),office=org.branches.containsKey(id);
            boolean emergency=countries.allowsCrossing(home,id,true)&&countries.allowsCrossing(id,home,true);
            regions.add(new SocietyView.GuildRegion(id,safeCardText(country.name(),128),countries.relation(home,id).name(),travel,emergency,office,
                    travel&&!office&&org.branches.size()<MAX_BRANCHES&&GuildTreasuryManager.canSpend(guild,BRANCH_SETUP,data)));
        }
        long upkeep=org.branches.values().stream().filter(b->b.funded).count()*BRANCH_DAILY;
        return new SocietyView.GuildAdministration(home==null?-1:home,home==null?"":safeCardText(countries.country(home).name(),128),
                Math.min(50,guild.hunters.size()),target,Math.min(10000,guild.teams.size()),available,recovering,committed,salaries,upkeep,regions);
    }
    private static boolean managedGrade(GuildMemberGrade grade){
        return grade==GuildMemberGrade.MEMBER||grade==GuildMemberGrade.OFFICER||grade==GuildMemberGrade.VICE_MASTER;
    }
    private static boolean mayManageMember(MinecraftServer server,GuildData guild,SocietyHunterProfile p,CivicState civic){
        return p!=null&&guild.id.equals(p.slrGuildId)&&guild.getHunter(p.hunterId)!=null
                &&p.status==HunterLifeStatus.ACTIVE&&!p.canonical&&!p.retirementRequested&&p.isAvailable()
                &&!p.careerAffiliationOverride&&!p.operatorAffiliationOverride
                &&!p.hasActivePublicContractReservation(server.overworld().getGameTime())&&!p.hasIndependentWorldActivity()
                &&(p.staffRole==null||p.staffRole.isBlank())&&managedGrade(p.guildGrade)
                &&civic.publicProfile(p.hunterId).isPresent();
    }
    /** Native guild owner changes an administrative grade, never a combat rank, contract or salary. */
    public static CommerceService.Result assignMemberGrade(ServerPlayer player,HunterSocietySavedData data,CivicState civic,
                                                             UUID guildId,UUID hunter,String expected,GuildMemberGrade grade){
        thread(player.server);GuildSavedData guilds=GuildSavedData.get(player.server.overworld());var guild=guilds.getGuild(guildId);
        if(guild==null||!Objects.equals(guild.ownerUUID,player.getUUID()))return failure("Only the actual native guild owner may manage officer grades.");
        var member=data.getHunterProfile(hunter);
        if(hunter==null||member==null||!hunter.equals(member.hunterId)
                ||!mayManageMember(player.server,guild,member,civic)||!managedGrade(grade)||member.guildGrade==grade
                ||!member.guildGrade.name().equals(expected))return failure("The native member or administrative grade changed, or is not available for management.");
        long cycle=Math.max(0,data.getSimulationCycle());
        var services=SocietyServices.state(player.server);
        if (services == null || data != SocietyServices.nativeData(player.server) || services.civic() != civic)
            return failure("The guild records changed. Refresh before assigning a grade.");
        var org=services.commerce().organizations.organization(guild.id);
        if (org != null && org.raidMandate() != null && hunter.equals(org.raidMandate().deputy())) {
            org.revokeRaidMandate();
            services.commerce().changed();
        }
        member.guildGrade=grade;member.lastPromotionCycle=cycle;
        member.addCareerEvent("Native guild owner assigned "+grade.name()+" on day "+cycle);
        data.setDirty();guilds.markDirty();
        return success("Native administrative grade updated. Hunter rank, salary and contract are unchanged.",hunter);
    }
    private static String safeCardText(String value,int max){
        if(value==null)return "";
        String text=value.replaceAll("[\\p{Cntrl}§]"," ").strip();
        return text.substring(0,Math.min(max,text.length()));
    }
    // Hunter Society decodes an absent joining date as -1. It cannot prove
    // membership at an earlier ballot or grant. A real day-zero date is valid.
    static boolean joinedBy(SocietyHunterProfile p, long cycle) {
        return p != null && p.joinedGuildCycle >= 0 && p.joinedGuildCycle <= cycle;
    }
    static boolean eligibleOfficer(SocietyHunterProfile p, long opened) {
        return joinedBy(p, opened) && !p.canonical && p.guildGrade != null
                && p.guildGrade.weight() >= GuildMemberGrade.OFFICER.weight()
                && opened - p.joinedGuildCycle >= 12;
    }
    private static void politics(GuildData guild,Organization org,List<SocietyHunterProfile> members,SocietyHunterProfile incumbent,long cycle){
        if(org.challenger!=null){
            if(cycle<org.resolveChallenge)return;SocietyHunterProfile challenger=find(members,org.challenger);
            // A delayed ballot must still belong to an officer from the original membership.
            if(eligibleOfficer(challenger, org.lastChallenge >= 0 ? org.lastChallenge : cycle)){
                int votes=0;for(var voter:members){
                    if(voter.hunterId.equals(challenger.hunterId)||!voter.hunterId.equals(incumbent.hunterId)
                            &&leadership(challenger)+(100-clamp(voter.loyalty))/2+clamp(voter.ambition)/4>leadership(incumbent)+clamp(voter.loyalty)/2)votes++;
                }
                if(votes>members.size()/2)appoint(guild,org,members,challenger,cycle,"Leadership vote: "+votes+" of "+members.size()+" supported a new master");
                else{org.outcome="Leadership vote: incumbent retained by the guild";challenger.careerSatisfaction=Math.max(0,challenger.careerSatisfaction-3);challenger.addCareerEvent("Guild leadership challenge declined on day "+cycle);}
            }else org.outcome="Leadership challenge withdrawn";
            org.challenger=null;org.resolveChallenge=-1;org.lastChallenge=cycle;return;
        }
        if(cycle<org.leaderSince||cycle-org.leaderSince<14||org.lastChallenge>=0&&cycle-org.lastChallenge<14||cycle>Long.MAX_VALUE-2)return;
        var challenger=members.stream().filter(p->!p.hunterId.equals(incumbent.hunterId)&&eligibleOfficer(p,cycle)
                        &&p.ambition>=75&&p.loyalty<=60&&leadership(p)>leadership(incumbent))
                .max(Comparator.comparingInt(GuildOrganizationService::leadership).thenComparing(p->p.hunterId)).orElse(null);
        if(challenger!=null){org.challenger=challenger.hunterId;org.resolveChallenge=cycle+2;org.lastChallenge=cycle;
            org.outcome="Officer requested a leadership vote";challenger.addCareerEvent("Requested a guild leadership vote on day "+cycle);}
    }
    private static void appoint(GuildData guild,Organization org,List<SocietyHunterProfile> members,SocietyHunterProfile successor,long cycle,String reason){
        UUID before=org.leader;org.leader=successor.hunterId;org.leaderSince=cycle;org.challenger=null;org.resolveChallenge=-1;org.outcome=reason;
        projectLeader(guild,org,members,successor);
        if(!Objects.equals(before,successor.hunterId)){successor.lastPromotionCycle=cycle;successor.addCareerEvent(reason+" on day "+cycle);}
    }
    private static void projectLeader(GuildData guild,Organization org,List<SocietyHunterProfile> members,SocietyHunterProfile leader){
        org.reconcileRaidMandate(guild.ownerUUID, null);
        guild.ownerName=leader.name;leader.guildGrade=GuildMemberGrade.GUILD_MASTER;
        for(var member:members)if(!member.hunterId.equals(org.leader)&&member.guildGrade==GuildMemberGrade.GUILD_MASTER)member.guildGrade=GuildMemberGrade.VICE_MASTER;
    }
    private static int leadership(SocietyHunterProfile p){
        return (p.guildGrade==null?0:p.guildGrade.weight()*12)+clamp(p.professionalReputation)/4+clamp(p.reliability)/3
                +clamp(p.discipline)/4+(int)Math.clamp(p.wins,0,100)*2+Math.clamp(p.publicReputation,-100,100)/5;
    }
    /** A mismatched lookup is missing evidence for this seat, even for another officer in the same guild. */
    static SocietyHunterProfile rosterProfile(UUID listed, SocietyHunterProfile resolved) {
        return listed != null && resolved != null && listed.equals(resolved.hunterId) ? resolved : null;
    }

    private static List<SocietyHunterProfile> members(GuildData guild,HunterSocietySavedData data){
        return guild.hunters.stream().limit(50).filter(Objects::nonNull).map(h -> h.id)
                .filter(Objects::nonNull).distinct()
                .map(id -> rosterProfile(id, data.getHunterProfile(id))).filter(Objects::nonNull)
                .filter(p->guild.id.equals(p.slrGuildId)&&p.status!=HunterLifeStatus.DEAD&&p.status!=HunterLifeStatus.RETIRED&&!p.retirementRequested)
                .filter(p -> !com.huntersandgates.society.life.HunterMortality.recorded(data, p.hunterId))
                .sorted(Comparator.comparing(p->p.hunterId)).toList();
    }
    private static SocietyHunterProfile find(List<SocietyHunterProfile> profiles,UUID id){return id==null?null:profiles.stream().filter(p->id.equals(p.hunterId)).findFirst().orElse(null);}
    private static boolean playerOwned(MinecraftServer server,GuildData guild,HunterSocietySavedData data){
        return GuildTreasuryManager.isPlayerOwned(guild.id,data)||guild.ownerUUID!=null&&(data.getPlayerProfile(guild.ownerUUID)!=null||server.getPlayerList().getPlayer(guild.ownerUUID)!=null);
    }
    private static void maybeOpenAutonomousBranch(MinecraftServer server,HunterSocietySavedData data,CommerceState commerce,GuildData guild,Organization org,long cycle){
        var profile=data.getProfile(guild.id);var leader=data.getHunterProfile(org.leader);
        if(profile==null||leader==null||org.branches.size()>=MAX_BRANCHES||guild.hunters.size()<8||leader.ambition<65
                ||cycle<org.leaderSince||cycle-org.leaderSince<14||cycle%14!=Math.floorMod(guild.id.hashCode(),14)
                ||profile.strategy!=GuildStrategy.COMPETITIVE&&profile.strategy!=GuildStrategy.ECONOMIC
                ||GuildTreasuryManager.balance(guild,data)<25_000||!permitsDiscretionarySpending(server,data,guild,BRANCH_SETUP))return;
        CountryState countries=countries(server);if(countries==null)return;Integer home=countries.guildCountry(guild.id);if(home==null)return;
        // Choose an actual recruitment opportunity, not the first lawful country.
        // The existing saved candidate queue bounds this read to 64 native people.
        var candidates=commerce.pendingHunters;
        if(candidates.isEmpty())return;
        var opportunities=new HashMap<Integer,Integer>();
        int start=Math.floorMod(guild.id.hashCode()^Long.hashCode(cycle),candidates.size());
        for(int i=0;i<Math.min(64,candidates.size());i++){
            var candidate=data.getHunterProfile(candidates.get((start+i)%candidates.size()));
            if (!recruitable(data, candidate) || candidate.slrGuildId != null || guild.getHunter(candidate.hunterId) != null) continue;
            var citizen=countries.citizen(candidate.hunterId);
            if(citizen!=null&&citizen.active()&&citizen.residence()!=home
                    &&data.findOpenRecruitmentOffer(guild.id,candidate.hunterId)==null)
                opportunities.merge(citizen.residence(),1,Integer::sum);
        }
        var competingOffices=new HashMap<Integer,Integer>();
        for(var other:commerce.organizations.organizations.values())if(!other.guildId.equals(guild.id))
            for(var branch:other.branches.values())if(branch.funded)competingOffices.merge(branch.country,1,Integer::sum);
        int selected=-1,best=Integer.MIN_VALUE;
        for(var country:countries.countries()){
            int id=country.id(),available=opportunities.getOrDefault(id,0);
            if(id==home||available==0||org.branches.containsKey(id)||!lawful(countries,home,id))continue;
            int score=8*available-2*competingOffices.getOrDefault(id,0);
            if(score>best||(score==best&&id<selected)){best=score;selected=id;}
        }
        if(selected>=0)openBranch(server,data,commerce,guild,selected,cycle);
    }
    private static void workBranch(MinecraftServer server,HunterSocietySavedData data,CommerceState commerce,GuildData guild,Branch branch,long cycle){
        if(cycle<=branch.lastWorkCycle)return;branch.lastWorkCycle=cycle;CountryState countries=countries(server);Integer home=countries==null?null:countries.guildCountry(guild.id);
        if(home==null||!lawful(countries,home,branch.country)){
            branch.funded=false;branch.outcome="Suspended by regional travel policy";withdraw(data,guild.id,branch,branch.outcome);return;
        }
        // Automatic upkeep must not turn a missing receipt into a debit or a withdrawal elsewhere.
        var org = commerce.organizations.organization(guild.id);
        var offers = recruitmentCommitments(data, guild, org);
        if (offers == null) {
            branch.funded = false;
            branch.outcome = "Waiting for recruitment records";
            return;
        }
        if (!discretionaryBudget(server, data, guild, org, BRANCH_DAILY, null, offers)) {
            branch.funded=false;branch.outcome="Suspended: preserving native payroll during recovery";withdraw(data,guild.id,branch,branch.outcome);return;
        }
        if(!GuildTreasuryManager.spend(guild,BRANCH_DAILY,data,GuildTreasuryManager.FlowKind.OPERATIONS)){
            branch.funded=false;branch.outcome="Suspended: treasury cannot cover office costs";withdraw(data,guild.id,branch,branch.outcome);return;
        }
        branch.funded=true;
        HunterRecruitmentOffer previous=branch.offer==null?null:data.getHunterRecruitmentOffer(branch.offer);
        if(previous!=null){branch.outcome="Native recruitment: "+previous.status.name();if(previous.isOpen())return;}
        if(guild.hunters.size()>=50||branch.lastOfferCycle>=0&&cycle-branch.lastOfferCycle<7||cycle>Long.MAX_VALUE-12)return;
        var profile=data.getProfile(guild.id);if(profile!=null&&guild.hunters.size()>=Math.max(8,profile.targetRosterSize))return;
        var candidates=commerce.pendingHunters.isEmpty()?data.allHunterProfiles().stream().map(p->p.hunterId).sorted().limit(CommerceState.MAX_ACTORS).toList():commerce.pendingHunters;
        // Index owned offers only. Recheck funds and policy for the actual applicant
        // before applying the four-guild limit or consulting any alliance.
        var competing = new HashMap<UUID,List<RegionalOffer>>();
        var alliedPeers = new HashMap<UUID,Boolean>();
        var services = SocietyServices.state(server);
        if (services != null && services.commerce() == commerce
                && com.huntersandgates.history.NativeChronicleRuntime.configured(server).isPresent())
            for (UUID owned : commerce.organizations.ownedOffers) {
                var offer = data.getHunterRecruitmentOffer(owned);
                if (offer == null || !offer.isOpen() || offer.expiresCycle < cycle || guild.id.equals(offer.guildId)) continue;
                var other = commerce.organizations.organization(offer.guildId);
                var office = other == null ? null : other.branches.get(branch.country);
                var quote = regionalOffer(offer);
                if (office == null || !owned.equals(offer.id) || !office.funded()
                        || offer.createdCycle > cycle || !quote.belongsTo(offer.guildId, office)) continue;
                competing.computeIfAbsent(offer.hunterId, ignored -> new ArrayList<>()).add(quote);
            }
        for(int visited=0;visited<Math.min(64,candidates.size());visited++){
            if(branch.candidateCursor>=candidates.size())branch.candidateCursor=0;
            var candidate=data.getHunterProfile(candidates.get(branch.candidateCursor++));
            if (!recruitable(data, candidate) || candidate.slrGuildId != null || guild.getHunter(candidate.hunterId) != null) continue;
            var citizen=countries.citizen(candidate.hunterId);
            if(citizen==null||!citizen.active()||citizen.residence()!=branch.country||data.findOpenRecruitmentOffer(guild.id,candidate.hunterId)!=null)continue;
            var competition = RegionalOffer.competition(competing.getOrDefault(candidate.hunterId, List.of()), quote -> {
                var current = data.getHunterRecruitmentOffer(quote.id());
                return current != null && quote.equals(regionalOffer(current))
                        && permitsOffer(server, data, GuildSavedData.get(server.overworld()).getGuild(quote.guild()),
                                candidate, current, cycle);
            }, other -> alliedPeers.computeIfAbsent(other,
                    id -> com.huntersandgates.history.NativeGuildPolitics.allied(server,data,guild.id,id)));
            if (competition.blockedByAlly()) continue;
            long signing=Math.clamp(FreeAgentMarket.askingPrice(candidate),1,CommerceState.MAX_PRICE);
            long salary=HunterRecruitmentContractManager.expectedSalary(guild,candidate,GuildMemberGrade.MEMBER,data);
            if(salary<1||salary>CommerceState.MAX_PRICE)continue;
            var base=new AgentRecruitmentTerms(signing,salary);
            if(!canFundOffer(server,data,guild,base))continue;
            var agent=availableAgent(server,data,guild,cycle);
            var terms=base;
            if(agent!=null){
                var proposed=base.propose(candidate.ambition,candidate.greed,candidate.salarySatisfaction,agent.reliability);
                if(!proposed.equals(base)&&canFundOffer(server,data,guild,proposed))terms=proposed;
            }
            boolean negotiated=!terms.equals(base);
            UUID oldOffer=branch.offer;
            if(previous!=null&&!previous.isOpen())branch.offer=null;
            if(!makeOfferRoom(data,commerce.organizations)){branch.offer=oldOffer;return;}
            HunterRecruitmentOffer offer=new HunterRecruitmentOffer(UUID.randomUUID(),candidate.hunterId,guild.id);
            offer.createdCycle=cycle;offer.updatedCycle=cycle;offer.decisionCycle=cycle+HunterRecruitmentContractManager.thinkingDays(candidate);
            offer.expiresCycle=offer.decisionCycle+7;offer.signingBonus=terms.signingBonus();offer.salaryOffer=terms.salaryOffer();offer.proposedGrade=GuildMemberGrade.MEMBER;
            offer.status=HunterRecruitmentOfferStatus.THINKING;offer.lastAction="regional_office_offer";
            offer.addHistory("Paid regional office offered a native contract in "+countries.country(branch.country).name());
            if(negotiated)offer.addHistory("Available guild contract manager negotiated funded terms; native acceptance is still pending.");
            data.putHunterRecruitmentOffer(offer);commerce.organizations.ownedOffers.add(offer.id);
            if(negotiated && services!=null)services.life().recordProfessionalWork(agent.hunterId,cycle);
            branch.offer=offer.id;branch.lastOfferCycle=cycle;
            branch.outcome=negotiated?"Agent-negotiated native recruitment offer":"Funded native offer: "+candidate.name;
            for (UUID other : competition.rivals()) com.huntersandgates.history.NativeGuildPolitics.contest(server,data,guild.id,other,cycle);
            return;
        }
        branch.outcome="Office operating; seeking eligible local recruits";
    }
    private static boolean canFundOffer(MinecraftServer server,HunterSocietySavedData data,GuildData guild,AgentRecruitmentTerms terms){
        return GuildTreasuryManager.canSpend(guild,terms.signingBonus(),data)
                &&permitsDiscretionarySpending(server,data,guild,terms.firstPayrollCommitment())
                &&GuildEconomyRules.contractHealth(guild,data,terms.salaryOffer())!=GuildEconomyRules.ContractHealth.UNSUSTAINABLE;
    }
    private static SocietyHunterProfile availableAgent(MinecraftServer server,HunterSocietySavedData data,GuildData guild,long cycle){
        var services=SocietyServices.state(server);if(services==null)return null;
        return members(guild,data).stream().filter(p->{
            var person=services.life().person(p.hunterId);
            if(person==null||p.canonical||p.status!=HunterLifeStatus.ACTIVE||p.injuryDaysRemaining>0
                    ||!p.isOperationallyIdle()||p.hasIndependentWorldActivity()
                    ||p.hasActivePublicContractReservation(server.overworld().getGameTime())
                    ||!services.life().canRecordProfessionalWork(p.hunterId,cycle))return false;
            return switch(person.career()){case CIVILIAN,RESEARCHER->true;default->false;};
        }).sorted(Comparator.comparingInt((SocietyHunterProfile p)->p.reliability).reversed()
                .thenComparing(p->p.hunterId)).findFirst().orElse(null);
    }
    private static boolean makeOfferRoom(HunterSocietySavedData data,OrganizationsState state){
        if(state.ownedOffers.size()<MAX_OWNED_OFFERS)return true;
        for(UUID id:List.copyOf(state.ownedOffers)){
            boolean referenced=state.organizations.values().stream().anyMatch(o->o.branches.values().stream().anyMatch(b->id.equals(b.offer)));
            var offer=data.getHunterRecruitmentOffer(id);if(!referenced&&(offer==null||!offer.isOpen())){
                if(offer!=null)((GuildOffersAccessor)(Object)data).huntersgates$recruitmentOffers().remove(id,offer);
                state.ownedOffers.remove(id);return true;
            }
        }return false;
    }
    private static void withdraw(HunterSocietySavedData data, UUID issuer, Branch branch, String reason) {
        var offer = branch.offer == null ? null : data.getHunterRecruitmentOffer(branch.offer);
        if (offer == null || !offer.isOpen() || !regionalOffer(offer).belongsTo(issuer, branch)) return;
        offer.status = HunterRecruitmentOfferStatus.WITHDRAWN;
        offer.lastAction = "regional_office_withdrawn";
        offer.addHistory(reason);
        data.putHunterRecruitmentOffer(offer);
        data.setDirty();
    }
    private static CountryState countries(MinecraftServer server){var saved=CountryServer.data(server);return saved.healthy()?saved.state():null;}
    private static boolean lawful(CountryState countries,int home,int target){return target>=0&&target<countries.countries().size()&&countries.allowsCrossing(home,target,false)&&countries.allowsCrossing(target,home,false);}
    private static int clamp(int value){return Math.clamp(value,0,100);}
    private static CommerceService.Result failure(String message){return new CommerceService.Result(false,message,null);}
    private static CommerceService.Result success(String message,UUID id){return new CommerceService.Result(true,message,id);}
    private static void thread(MinecraftServer server){if(server==null||!server.isSameThread())throw new IllegalStateException("Guild organizations require the owning server thread");}
    /** Format only payment-owned literal fragments before any name or identity is concatenated. */
    private static String money(net.minecraft.server.MinecraftServer server, String template) {
        return com.huntersandgates.society.WorldCurrencyLabels.forCurrency(template,
                com.huntersandgates.currency.WorldCredits.displaysCredits(server));
    }

}
