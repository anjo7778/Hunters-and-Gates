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
import java.util.List;
import java.util.Objects;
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
    public record OrganizationView(UUID guildId,String name,String leader,String politics,List<BranchView> branches,boolean maySponsor){}
    private GuildOrganizationService(){}

    /** Exactly one queued native guild per work unit; no second daily guild simulator. */
    static void advanceOne(MinecraftServer server,HunterSocietySavedData data,CommerceState commerce,long cycle){
        OrganizationsState state=commerce.organizations;GuildSavedData guilds=GuildSavedData.get(server.overworld());
        if(state.cursor>=state.pending.size()&&cycle>state.pendingCycle){
            state.pending.clear();guilds.allGuilds().stream().map(g->g.id).filter(Objects::nonNull).sorted()
                    .limit(MAX_GUILDS).forEach(state.pending::add);state.cursor=0;state.pendingCycle=cycle;
            state.organizations.values().removeIf(org->{
                if(guilds.getGuild(org.guildId)!=null)return false;
                org.branches.values().forEach(branch->withdraw(data,branch,"Guild no longer exists"));return true;
            });commerce.changed();
        }
        if(state.cursor<state.pending.size()){
            UUID guildId=state.pending.get(state.cursor++);reconcileGuild(server,data,commerce,guildId,state.pendingCycle);commerce.changed();
        }
    }

    /** Trusted server operation; public for native integration and deterministic replay tests. */
    public static void reconcileGuild(MinecraftServer server,HunterSocietySavedData data,CommerceState commerce,UUID guildId,long cycle){
        thread(server);if(cycle<0)return;GuildSavedData guilds=GuildSavedData.get(server.overworld());GuildData guild=guilds.getGuild(guildId);
        if(guild==null)return;OrganizationsState state=commerce.organizations;
        Organization org=state.organizations.get(guildId);
        if(org==null){if(state.organizations.size()>=MAX_GUILDS)return;org=new Organization(guildId);state.organizations.put(guildId,org);}
        if(cycle<=org.lastCycle)return;
        if(!Objects.equals(org.observedOwner,guild.ownerUUID)){
            org.observedOwner=guild.ownerUUID;org.leader=null;org.challenger=null;org.resolveChallenge=-1;
        }
        List<SocietyHunterProfile> members=members(guild,data);
        if(playerOwned(server,guild,data)){
            org.leader=null;org.challenger=null;org.resolveChallenge=-1;org.outcome="Player ownership preserved";
        }else if(data.getProfile(guildId)!=null){
            SocietyHunterProfile incumbent=find(members,org.leader);
            if(incumbent==null){
                SocietyHunterProfile named=members.stream().filter(p->Objects.equals(p.name,guild.ownerName)).findFirst().orElse(null);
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
        org.lastCycle=cycle;commerce.changed();data.setDirty();guilds.markDirty();
    }

    /** Read-only identity for civic policy; a synthetic native owner UUID is never mistaken for a hunter. */
    public static UUID leaderId(MinecraftServer server,UUID guildId){
        var services=SocietyServices.state(server);if(services==null)return null;
        var data=SocietyServices.nativeData(server);GuildData guild=GuildSavedData.get(server.overworld()).getGuild(guildId);
        if(guild==null||playerOwned(server,guild,data))return null;
        var members=members(guild,data);Organization org=services.commerce().organizations.organization(guildId);
        SocietyHunterProfile selected=org==null?null:find(members,org.leader);
        if(selected==null)selected=members.stream().filter(p->Objects.equals(p.name,guild.ownerName)).findFirst().orElse(null);
        return selected==null?null:selected.hunterId;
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
        if(!GuildTreasuryManager.spend(guild,BRANCH_SETUP,data,GuildTreasuryManager.FlowKind.OPERATIONS))return failure("The guild treasury needs "+BRANCH_SETUP+" gold; operating each funded day costs another "+BRANCH_DAILY+".");
        if(org==null){org=new Organization(guild.id);org.observedOwner=guild.ownerUUID;commerce.organizations.organizations.put(guild.id,org);}
        org.branches.put(country,new Branch(country,cycle));commerce.changed();data.setDirty();
        return success("Regional recruitment office opened for 500 guild gold. Funded days cost 25; native signing bonuses and salaries are additional.",guild.id);
    }
    public static CommerceService.Result closeBranch(ServerPlayer player,HunterSocietySavedData data,CommerceState commerce,UUID guildId,int country){
        thread(player.server);GuildData guild=GuildSavedData.get(player.server.overworld()).getGuild(guildId);
        if(guild==null||!Objects.equals(guild.ownerUUID,player.getUUID()))return failure("Only the native guild owner may close this office.");
        Organization org=commerce.organizations.organizations.get(guildId);Branch branch=org==null?null:org.branches.get(country);
        if(branch==null)return failure("This regional office does not exist.");
        withdraw(data,branch,"Regional office closed");org.branches.remove(country);commerce.changed();data.setDirty();
        return success("Regional office closed. Unaccepted offers were withdrawn; completed native contracts remain valid.",guildId);
    }

    /** Called from the native interest-score calculation immediately before its own acceptance/payment path. */
    public static boolean permitsOffer(MinecraftServer server,HunterSocietySavedData data,HunterRecruitmentOffer offer){
        var services=SocietyServices.state(server);if(services==null)return true;var state=services.commerce().organizations;
        if(!state.ownedOffers.contains(offer.id))return true;
        Organization org=state.organizations.get(offer.guildId);if(org==null)return false;
        CountryState countries=countries(server);if(countries==null)return false;Integer home=countries.guildCountry(offer.guildId);
        for(Branch branch:org.branches.values())if(offer.id.equals(branch.offer)){
            var citizen=countries.citizen(offer.hunterId);GuildData guild=GuildSavedData.get(server.overworld()).getGuild(offer.guildId);
            return branch.funded&&home!=null&&guild!=null&&citizen!=null&&citizen.active()&&citizen.residence()==branch.country
                    &&lawful(countries,home,branch.country)&&GuildTreasuryManager.canSpend(guild,BRANCH_DAILY,data);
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
            GuildData guild=guilds.getGuild(org.guildId);if(guild==null)continue;var leader=data.getHunterProfile(org.leader);
            List<BranchView> branches=org.branches.values().stream().map(b->new BranchView(b.country,
                    countries!=null&&b.country<countries.countries().size()?countries.country(b.country).name():"Region "+(b.country+1),
                    b.funded?"OPEN":"SUSPENDED",b.outcome,Objects.equals(guild.ownerUUID,player.getUUID()))).toList();
            rows.add(new OrganizationView(guild.id,guild.name,publicLeader(player,guild,org,leader),
                    org.challenger==null?org.outcome:"Leadership vote scheduled for day "+org.resolveChallenge,branches,CommerceService.canGuildSponsor(player.server,data,guild.id)));
        }return List.copyOf(rows);
    }

    private static String publicLeader(ServerPlayer viewer,GuildData guild,Organization org,SocietyHunterProfile leader){
        var services=SocietyServices.state(viewer.server);
        UUID id=org.leader!=null?org.leader:guild.ownerUUID;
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
        return new SocietyView.GuildPanel(publicLeader(viewer,guild,org,org.leader==null?null:data.getHunterProfile(org.leader)),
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
        if(!mayManageMember(player.server,guild,member,civic)||!managedGrade(grade)||member.guildGrade==grade
                ||!member.guildGrade.name().equals(expected))return failure("The native member or administrative grade changed, or is not available for management.");
        long cycle=Math.max(0,data.getSimulationCycle());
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
    private static void politics(GuildData guild,Organization org,List<SocietyHunterProfile> members,SocietyHunterProfile incumbent,long cycle){
        if(org.challenger!=null){
            if(cycle<org.resolveChallenge)return;SocietyHunterProfile challenger=find(members,org.challenger);
            if(challenger!=null&&!challenger.canonical){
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
        var challenger=members.stream().filter(p->!p.hunterId.equals(incumbent.hunterId)&&!p.canonical&&p.ambition>=75&&p.loyalty<=60
                        &&p.guildGrade!=null&&p.guildGrade.weight()>=GuildMemberGrade.OFFICER.weight()
                        &&cycle>=p.joinedGuildCycle&&cycle-p.joinedGuildCycle>=12&&leadership(p)>leadership(incumbent))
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
        guild.ownerName=leader.name;leader.guildGrade=GuildMemberGrade.GUILD_MASTER;
        for(var member:members)if(!member.hunterId.equals(org.leader)&&member.guildGrade==GuildMemberGrade.GUILD_MASTER)member.guildGrade=GuildMemberGrade.VICE_MASTER;
    }
    private static int leadership(SocietyHunterProfile p){
        return (p.guildGrade==null?0:p.guildGrade.weight()*12)+clamp(p.professionalReputation)/4+clamp(p.reliability)/3
                +clamp(p.discipline)/4+(int)Math.clamp(p.wins,0,100)*2+Math.clamp(p.publicReputation,-100,100)/5;
    }
    private static List<SocietyHunterProfile> members(GuildData guild,HunterSocietySavedData data){
        return guild.hunters.stream().limit(50).map(h->data.getHunterProfile(h.id)).filter(Objects::nonNull)
                .filter(p->guild.id.equals(p.slrGuildId)&&p.status!=HunterLifeStatus.DEAD&&p.status!=HunterLifeStatus.RETIRED&&!p.retirementRequested)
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
                ||GuildTreasuryManager.balance(guild,data)<25_000)return;
        CountryState countries=countries(server);if(countries==null)return;Integer home=countries.guildCountry(guild.id);if(home==null)return;
        for(var country:countries.countries())if(country.id()!=home&&!org.branches.containsKey(country.id())&&lawful(countries,home,country.id())){
            openBranch(server,data,commerce,guild,country.id(),cycle);return;
        }
    }
    private static void workBranch(MinecraftServer server,HunterSocietySavedData data,CommerceState commerce,GuildData guild,Branch branch,long cycle){
        if(cycle<=branch.lastWorkCycle)return;branch.lastWorkCycle=cycle;CountryState countries=countries(server);Integer home=countries==null?null:countries.guildCountry(guild.id);
        if(home==null||!lawful(countries,home,branch.country)){
            branch.funded=false;branch.outcome="Suspended by regional travel policy";withdraw(data,branch,branch.outcome);return;
        }
        if(!GuildTreasuryManager.spend(guild,BRANCH_DAILY,data,GuildTreasuryManager.FlowKind.OPERATIONS)){
            branch.funded=false;branch.outcome="Suspended: treasury cannot cover office costs";withdraw(data,branch,branch.outcome);return;
        }
        branch.funded=true;
        HunterRecruitmentOffer previous=branch.offer==null?null:data.getHunterRecruitmentOffer(branch.offer);
        if(previous!=null){branch.outcome="Native recruitment: "+previous.status.name();if(previous.isOpen())return;}
        if(guild.hunters.size()>=50||branch.lastOfferCycle>=0&&cycle-branch.lastOfferCycle<7||cycle>Long.MAX_VALUE-12)return;
        var profile=data.getProfile(guild.id);if(profile!=null&&guild.hunters.size()>=Math.max(8,profile.targetRosterSize))return;
        var candidates=commerce.pendingHunters.isEmpty()?data.allHunterProfiles().stream().map(p->p.hunterId).sorted().limit(CommerceState.MAX_ACTORS).toList():commerce.pendingHunters;
        for(int visited=0;visited<Math.min(64,candidates.size());visited++){
            if(branch.candidateCursor>=candidates.size())branch.candidateCursor=0;
            var candidate=data.getHunterProfile(candidates.get(branch.candidateCursor++));
            if(candidate==null||candidate.canonical||!candidate.isFreeAgent()||!candidate.isAvailable()||candidate.retirementRequested)continue;
            var citizen=countries.citizen(candidate.hunterId);
            if(citizen==null||!citizen.active()||citizen.residence()!=branch.country||data.findOpenRecruitmentOffer(guild.id,candidate.hunterId)!=null)continue;
            long signing=Math.clamp(FreeAgentMarket.askingPrice(candidate),1,CommerceState.MAX_PRICE);
            long salary=HunterRecruitmentContractManager.expectedSalary(guild,candidate,GuildMemberGrade.MEMBER,data);
            if(salary<1||salary>CommerceState.MAX_PRICE||!GuildTreasuryManager.canSpend(guild,signing,data)
                    ||GuildEconomyRules.contractHealth(guild,data,salary)==GuildEconomyRules.ContractHealth.UNSUSTAINABLE)continue;
            UUID oldOffer=branch.offer;
            if(previous!=null&&!previous.isOpen())branch.offer=null;
            if(!makeOfferRoom(data,commerce.organizations)){branch.offer=oldOffer;return;}
            HunterRecruitmentOffer offer=new HunterRecruitmentOffer(UUID.randomUUID(),candidate.hunterId,guild.id);
            offer.createdCycle=cycle;offer.updatedCycle=cycle;offer.decisionCycle=cycle+HunterRecruitmentContractManager.thinkingDays(candidate);
            offer.expiresCycle=offer.decisionCycle+7;offer.signingBonus=signing;offer.salaryOffer=salary;offer.proposedGrade=GuildMemberGrade.MEMBER;
            offer.status=HunterRecruitmentOfferStatus.THINKING;offer.lastAction="regional_office_offer";
            offer.addHistory("Paid regional office offered a native contract in "+countries.country(branch.country).name());
            data.putHunterRecruitmentOffer(offer);commerce.organizations.ownedOffers.add(offer.id);
            branch.offer=offer.id;branch.lastOfferCycle=cycle;branch.outcome="Funded native offer: "+candidate.name;return;
        }
        branch.outcome="Office operating; seeking eligible local recruits";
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
    private static void withdraw(HunterSocietySavedData data,Branch branch,String reason){
        var offer=branch.offer==null?null:data.getHunterRecruitmentOffer(branch.offer);
        if(offer!=null&&offer.isOpen()){offer.status=HunterRecruitmentOfferStatus.WITHDRAWN;offer.lastAction="regional_office_withdrawn";offer.addHistory(reason);data.putHunterRecruitmentOffer(offer);}
    }
    private static CountryState countries(MinecraftServer server){var saved=CountryServer.data(server);return saved.healthy()?saved.state():null;}
    private static boolean lawful(CountryState countries,int home,int target){return target>=0&&target<countries.countries().size()&&countries.allowsCrossing(home,target,false)&&countries.allowsCrossing(target,home,false);}
    private static int clamp(int value){return Math.clamp(value,0,100);}
    private static CommerceService.Result failure(String message){return new CommerceService.Result(false,message,null);}
    private static CommerceService.Result success(String message,UUID id){return new CommerceService.Result(true,message,id);}
    private static void thread(MinecraftServer server){if(server==null||!server.isSameThread())throw new IllegalStateException("Guild organizations require the owning server thread");}
}
