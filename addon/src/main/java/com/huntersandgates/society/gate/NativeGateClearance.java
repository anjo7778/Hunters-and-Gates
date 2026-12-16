package com.huntersandgates.society.gate;

import com.huntersandgates.assessment.GateCombatReadiness;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.civic.GateRightsState.*;
import com.huntersandgates.society.life.HunterMortality;
import com.huntersandgates.society.life.LifeService;
import com.huntersandgates.society.raid.GateRaidRoster.*;
import com.nexshey.huntersociety.compat.DungeonExpansionCompatibility;
import com.nexshey.huntersociety.data.*;
import com.nexshey.huntersociety.gate.GateRaidPartyManager;
import java.util.*;
import net.minecraft.network.chat.Component;
import com.nexshey.huntersociety.gate.GateEntryManager;
import com.huntersandgates.society.civic.SoloSClearance.Action;
import com.huntersandgates.society.civic.SoloSClearance.Evidence;
import com.huntersandgates.society.civic.SoloSClearance.Achievement;
import com.huntersandgates.society.civic.SoloSClearance.Outcome;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.solocraft.guild.*;
import static com.huntersandgates.society.gate.GateClearance.*;

/** Alpha 3 review profile. Only called on new entries. Never charge, enter or cancel an active raid here. */
public final class NativeGateClearance {
    private NativeGateClearance() {}
    public static boolean enabled() {
        return Boolean.getBoolean("huntersgates.alpha3.raidClearance");
    }
    private static final String RESERVATION="huntersgates:public_raid_v1";
    static Gate assessed(Entity gate) {
        var tag=GateAssessmentService.read(gate);
        if (tag==null && gate.getPersistentData().contains(GateAssessmentService.KEY)) return null;
        int rank=tag!=null ? tag.getInt("reported") : DungeonExpansionCompatibility.gateRank(gate);
        return rank>=1 && rank<=6 ? Gate.assessed(rank) : null;
    }
    // Display only the public assessment. A missing report must never reveal the underlying rank.
    static Gate publicAssessment(Entity gate) {
        var tag = GateAssessmentService.read(gate);
        int rank = tag == null ? 0 : tag.getInt("reported");
        return rank >= 1 && rank <= 6 ? Gate.assessed(rank) : null;
    }
    private static final class Application {
        final ServerPlayer player;
        final Entity gate;
        final Route route;
        final List<Member> crew=new ArrayList<>();
        final List<SocietyHunterProfile> helpers=new ArrayList<>();
        final List<String> issues=new ArrayList<>();
        final List<String> risks=new ArrayList<>();
        final Gate rank;
        com.huntersandgates.society.civic.SoloSClearance.Decision decision;
        Application(ServerPlayer p,Entity g,Route path) {
            player=p; gate=g; route=path; rank=assessed(g);
        }
        void add(UUID id, boolean human, UUID guild, boolean living, boolean available, boolean reserved) {
            var services=SocietyServices.state(player.server);
            var license=services==null ? null : services.civic().registration(id);
            boolean active=license!=null && license.player()==human && license.status()==CivicState.LicenseStatus.ACTIVE;
            if (active) {
                var access=GateAccessService.memberRights(gate,id,guild,route==Route.SOLO ? Mode.SOLO : Mode.PARTY);
                if (!access.allowed() && issues.isEmpty()) issues.add(access.reason());
            }
            var h=new Hunter(id,active ? Rank.registered(license.rank()):Rank.UNKNOWN,living,active,available,reserved);
            crew.add(new Member(h,human,active ? license.registeredCycle():-1,active ? license.evaluatedCycle():-1,guild));
        }
        void human(ServerPlayer p) {
            if (p==null) {issues.add("A Hunter is offline.");return;}
            var permit=GateAccessService.authorize(p,gate,route==Route.SOLO?Mode.SOLO:Mode.PARTY);
            if (!permit.allowed()) issues.add(permit.reason());
            var guild=GuildSavedData.get(p.server.overworld()).getGuildForPlayer(p.getUUID());
            add(p.getUUID(),true,guild==null?null:guild.id,p.isAlive(),!p.isRemoved() && !p.isSpectator()
                    && p.serverLevel()==gate.level() && p.server.getPlayerList().getPlayer(p.getUUID())==p,
                    p.getPersistentData().hasUUID("hs_active_gate"));
        }
        void npc(SocietyHunterProfile p,UUID guild) {
            if(p==null || p.hunterId==null) {issues.add("Missing helper identity.");return;}
            var data=SocietyServices.nativeData(player.server);
            boolean current=data.getHunterProfile(p.hunterId)==p && Objects.equals(p.slrGuildId,guild)
                    && (guild!=null || p.isIndependent()) && p.status==HunterLifeStatus.ACTIVE
                    && !p.retirementRequested && p.injuryDaysRemaining<=0 && LifeService.permitsCombat(p);
            boolean contract=p.hasActivePublicContractReservation(player.server.overworld().getGameTime());
            boolean own=contract && route==Route.INDEPENDENT_HELP
                    && p.publicContractReservationMatches(player.getUUID(),gate.getUUID());
            boolean busy=(contract && !own) || p.independentActivityGroupId!=null || p.hasIndependentWorldActivity();
            add(p.hunterId,false,guild,p.status!=HunterLifeStatus.DEAD && !HunterMortality.recorded(data,p.hunterId),
                    current && (route!=Route.INDEPENDENT_HELP || own && p.isAvailable()),busy);
            helpers.add(p);
        }
        Plan plan() {
            if(rank==null) return null;
            var authority=GateAccessService.authority(gate);
            if(authority==null)return null;
            return new Plan(gate.getUUID(),gate.level().dimension().location().toString(),rank,
                    player.getUUID(),route,null,authority,crew);
        }
        String combatRisk() {
            if(!helpers.isEmpty() && !LifeService.partyCompatible(helpers)) risks.add("Helper conflict.");
            return String.join(" ",risks);
        }
        CivicState.Permit finish(int capacity,String stamp,Consent consent) {
            var plan=plan();
            if(plan==null)return CivicState.Permit.deny("The Association needs a valid Gate assessment and current records.");
            var result=inspect(plan,capacity,String.join(" ",issues),combatRisk(),consent,stamp);
            return result.cleared() ? CivicState.Permit.allow() : CivicState.Permit.deny(result.explanation());
        }
    }

    private static Application independent(ServerPlayer p, Entity gate,List<SocietyHunterProfile> helpers) {
        var a=new Application(p,gate,Route.INDEPENDENT_HELP);
        a.human(p);
        if (helpers==null || helpers.isEmpty()) a.issues.add("Request a new team.");
        else for(var helper:helpers) a.npc(helper,null);
        return a;
    }
    public static void remember(ServerPlayer p,Entity gate,List<SocietyHunterProfile> helpers,int capacity) {
        if(!enabled())return;
        forget(p);
        var a=independent(p,gate,helpers);
        var plan=a.plan();
        var result=preview(plan,capacity,String.join(" ",a.issues),a.combatRisk());
        if(result.stamp()!=null) p.getPersistentData().putString(RESERVATION,result.stamp());
        // Never send the membership stamp, member records or an unreported Gate rank.
        String feedback=plan!=null && publicAssessment(gate)==plan.assessed()
                ? result.feedback() : "Check the Gate in person for a current Association assessment.";
        p.sendSystemMessage(Component.literal(feedback));
    }
    public static void forget(ServerPlayer p) {
        if(enabled())p.getPersistentData().remove(RESERVATION);
    }
    public static CivicState.Permit independentStart(ServerPlayer p,Entity gate,List<SocietyHunterProfile> helpers,int max) {
        return independent(p,gate,helpers).finish(max,p.getPersistentData().getString(RESERVATION),null);
    }
    public static CivicState.Permit start(ServerPlayer p,Entity gate,GuildData guild,List<GuildHunter> helpers,String type,int max) {
        var route=switch(type==null?"":type) {
            case "SOLO" -> Route.SOLO;
            case "GUILD_PARTY" -> Route.GUILD_HELP;
            case "PLAYER_PARTY" -> Route.LOBBY;
            default -> null;
        };
        if(route==null || helpers==null) return CivicState.Permit.deny("Unrecognized raid roster.");
        var a=new Application(p,gate,route);
        if(route==Route.LOBBY) {
            var members=GateRaidPartyManager.lobbyMemberIds(gate);
            if(members.size()!=GateRaidPartyManager.lobbyPlayerCount(gate))
                return CivicState.Permit.deny("Party membership changed. Recheck the lobby.");
            for(UUID id:members) a.human(p.server.getPlayerList().getPlayer(id));
            max=GateRaidPartyManager.lobbyMaxPlayers(gate)+helpers.size();
        } else a.human(p);
        for(var h:helpers) {
            if(h==null || h.id==null || guild==null || guild.id==null)
                return CivicState.Permit.deny("Guild team unavailable.");
            a.npc(SocietyServices.nativeData(p.server).getHunterProfile(h.id),guild.id);
        }
        if(route==Route.SOLO) return soloStart(a);
        return a.finish(max,null,null);
    }
    /** Native join assessment (including its distance and invitation checks) ran first.
     * Existing members keep the native re-entry route. New reinforcements require a fresh group assessment. */
    public static CivicState.Permit join(ServerPlayer player,Entity gate) {
        if(GateRaidPartyManager.isActiveMember(gate,player.getUUID()))return CivicState.Permit.allow();
        var occupants=OccupiedRaid.read(gate.getPersistentData());
        if(occupants==null)return CivicState.Permit.deny("The current raid roster could not be verified.");
        var a=new Application(player,gate,Route.LOBBY);
        var server=player.server;
        var data=SocietyServices.nativeData(server);
        var guilds=GuildSavedData.get(server.overworld());
        a.human(player);
        for(var row:occupants.members()){
            var id=row.id();
            if(row.kind()==OccupiedRaid.Kind.PLAYER){
                var member=server.getPlayerList().getPlayer(id);
                if(member==null)return CivicState.Permit.deny("A registered party member is offline.");
                var tag=member.getPersistentData();
                boolean assigned=tag.hasUUID("hs_active_gate");
                boolean conflict=assigned && (!tag.getUUID("hs_active_gate").equals(gate.getUUID())
                        || !tag.hasUUID("hs_active_gate_party_id")
                        || !tag.getUUID("hs_active_gate_party_id").equals(occupants.party()));
                var guild=guilds.getGuildForPlayer(id);
                a.add(id,true,guild==null?null:guild.id,member.isAlive(),!member.isSpectator() && !member.isRemoved(),conflict);
            } else {
                var p=data.getHunterProfile(id);
                if(p==null || !id.equals(p.hunterId))return CivicState.Permit.deny("A raid helper is missing.");
                boolean independent=row.kind()==OccupiedRaid.Kind.INDEPENDENT_HUNTER;
                boolean current=independent ? p.slrGuildId==null && p.isIndependent()
                        : p.slrGuildId!=null && p.slrGuildId.equals(GateEntryManager.occupiedGuildId(gate));
                boolean conflict=p.independentActivityGateId!=null && !gate.getUUID().equals(p.independentActivityGateId);
                a.add(id,false,p.slrGuildId,p.status!=HunterLifeStatus.DEAD && !HunterMortality.recorded(data,id),
                        current && p.status==HunterLifeStatus.ACTIVE && !p.retirementRequested
                        && p.injuryDaysRemaining<=0 && LifeService.permitsCombat(p),conflict);
                a.helpers.add(p);
            }
        }
        // Count only places the native join check actually admitted. Do not infer extra slots.
        return a.finish(a.crew.size(),null,null);
    }
    private static final ThreadLocal<SoloApplication> REQUEST=new ThreadLocal<>();
    /** Private check only. Never grant or consume an application from a status read. */
    public static String advice(ServerPlayer p,Entity gate) {
        var a=solo(p,gate);
        var problem=soloAssessment(a,false);
        if(!a.issues.isEmpty())return a.issues.getFirst();
        if(a.crew.size()!=1 || !a.crew.getFirst().hunter().issues().isEmpty())
            return "Verify your active Hunter license and availability.";
        String result=a.decision!=null?SoloApplication.describe(a.decision):"";
        if(a.decision!=null && a.decision.action()==Action.DENY)return result;
        return result+(result.isEmpty()?"":" ")+(problem.isEmpty()?"Use the normal solo action. Rights and readiness are checked again on entry.":problem);
    }
    private static Application solo(ServerPlayer p, Entity gate) {
        var a=new Application(p,gate,Route.SOLO);
        a.human(p);
        return a;
    }
    private static String soloAssessment(Application a,boolean request) {
        var p=a.player;
        var gate=a.gate;
        var plan=a.plan();
        if(plan==null)return "The Association could not verify this Gate.";
        if(!p.server.isSameThread() || p.serverLevel().dimension()!=Level.OVERWORLD
                || p.serverLevel()!=gate.level() || gate.isRemoved() || p.serverLevel().getEntity(gate.getUUID())!=gate
                || p.distanceToSqr(gate)>256 || !p.hasLineOfSight(gate) || !GuildGateHelper.isDeployableGate(gate))
            return "Stand in view of this Gate within 16 blocks.";
        var profile=SocietyServices.nativeData(p.server).getPlayerProfile(p.getUUID());
        if(profile==null)return "No verified Hunter career.";
        if(plan.assessed()==Gate.S) {
            var civic=SocietyServices.state(p.server).civic();
            var facts=new ArrayList<Evidence>();
            var exam=com.huntersandgates.city.ui.ImportedDeskRouting.assessment(p,civic);
            if (exam!=null) facts.add(exam);
            if(profile.soloGateClears>0 && profile.highestSoloGateRank>=5 && profile.highestSoloGateRank<=9)
                facts.add(new Achievement(p.getUUID(),profile.highestSoloGateRank==5?
                        com.huntersandgates.society.civic.SoloSClearance.Route.SOLO_A_CLEAR:
                        com.huntersandgates.society.civic.SoloSClearance.Route.OTHER_ACHIEVEMENT,true));
            var saved=com.huntersandgates.monster.MonsterSocietyServer.existingData(p.server);
            var decision=SoloApplication.decide(civic,plan,facts,saved==null ? null : saved.state().disasters());
            a.decision=decision;
            if(decision.action()==Action.DENY)return SoloApplication.describe(decision);
            if(!request && decision.action()==Action.ELIGIBLE_ONCE && REQUEST.get()==null)
                return "Apply explicitly with /huntergates solo apply.";
            if(request)p.sendSystemMessage(Component.literal(SoloApplication.describe(decision)));
        } else {
            if(profile.soloGateClears<=0 && profile.partyGateClears<=0)
                return "Present a verified Gate clear before applying for exceptional solo entry.";
            if(!request && REQUEST.get()==null)return "Apply explicitly with /huntergates solo apply.";
        }
        return physicalSolo(p,gate);
    }

    /** A request can skip only the ordinary roster. Neither a denial nor proximity sets this marker. */
    private static final ThreadLocal<GateIncident.Intent> EXPLICIT=new ThreadLocal<>();

    private static String physicalSolo(ServerPlayer p,Entity gate) {
        if(!GateCombatReadiness.prepared(p.getHealth(),p.getMaxHealth(),NativeHunterAccess.mana(p),
                NativeHunterAccess.maxMana(p),p.getFoodData().getFoodLevel()))return "Recover before attempting a solo raid.";
        var snapshot=GateEntryManager.buildSnapshot(p,gate,"");
        if(!snapshot.getBoolean("valid") || !snapshot.getBoolean("soloAllowed") ||
                !snapshot.getBoolean("soloPowerRequirement") || snapshot.getBoolean("occupied"))
            return "Native solo readiness is required. A payment cannot replace it.";
        return "";
    }

    private static int eligibleSite(Application a) {
        ServerPlayer p=a.player;
        Entity g=a.gate;
        Plan plan=a.plan();
        if(plan==null || plan.assessed()==Gate.S || plan.route()!=Route.SOLO ||
                !a.issues.isEmpty() || !a.risks.isEmpty() || !a.helpers.isEmpty()
                || !p.server.isSameThread() || p.serverLevel().dimension()!=Level.OVERWORLD
                || p.serverLevel()!=g.level() || g.isRemoved() || p.serverLevel().getEntity(g.getUUID())!=g
                || !GuildGateHelper.isDeployableGate(g) || p.distanceToSqr(g)>256 || !p.hasLineOfSight(g)
                || GateRaidPartyManager.hasLobby(g) || GateIncident.marked(p.getPersistentData()))return -1;
        int rank=DungeonExpansionCompatibility.gateRank(g);
        if(rank<1 || rank>=6 || !physicalSolo(p,g).isEmpty())return -1;
        var data=SocietyServices.nativeData(p.server);
        var state=SocietyServices.state(p.server);
        if(state==null || data.getPlayerProfile(p.getUUID())==null
                || !state.civic().canReportEntry(p.getUUID(),data.getSimulationCycle()))return -1;
        return GateAccessService.publicSite(g);
    }

    public static int trespass(ServerPlayer p,Entity g,UUID confirmation) {
        if(!enabled() || !p.server.isSameThread() || REQUEST.get()!=null || EXPLICIT.get()!=null)return 0;
        var a=solo(p,g);
        int site=eligibleSite(a);
        if(site<0 || site>=32 || (confirmation!=null && !confirmation.equals(g.getUUID()))) {
            p.sendSystemMessage(Component.literal("That crossing is unavailable. Check the public Gate, license, readiness and Association services."));
            return 0;
        }
        if(confirmation==null) {
            p.sendSystemMessage(Component.literal("Illegal solo entry opens an Association case and costs one reputation point. No official clear credit. To proceed use /huntergates trespass confirm "+g.getStringUUID()));
            return 1;
        }
        var intent=new GateIncident.Intent(a.plan(),site);
        EXPLICIT.set(intent);
        try {
            GateEntryManager.handleAction(p,g.getStringUUID(),"solo");
            return GateIncident.marked(p.getPersistentData()) ? 1 : 0;
        } finally {EXPLICIT.remove();}
    }

    public static void pending(ServerPlayer p,Entity g) {
        var intent=EXPLICIT.get();
        if(intent!=null && g!=null && p!=null)
            intent.pending(p.getPersistentData(),p.getUUID(),g.getUUID(),SocietyServices.nativeData(p.server).getSimulationCycle());
    }

    /** Scope recognition to this exact player session, even on restart. Exit, rescue and loot stay native. */
    public static boolean unapproved(ServerPlayer p) {
        return p!=null && GateIncident.marked(p.getPersistentData());
    }

    private static void incident(ServerPlayer p,Entity gate) {
        var state=SocietyServices.state(p.server);
        var data=SocietyServices.nativeData(p.server);
        var profile=data.getPlayerProfile(p.getUUID());
        if(state==null || profile==null || !GateIncident.commit(state.civic(),p.getUUID(),
                gate.getUUID(),p.getPersistentData(),gate.getPersistentData()))return;
        com.huntersandgates.society.mixin.GateReputationInvoker.huntersgates$entryStanding(
                profile,-1,"illegal_gate_entry",data.getSimulationCycle());
        data.setDirty();
        SocietyServices.changed(p.server);
        p.sendSystemMessage(Component.literal("Unauthorized crossing recorded. Association review pending. No official clear credit."));
    }

    /** No pending privilege is stored on the client, player or Gate. A rejected native attempt is reusable only by reapplying. */
    public static int apply(ServerPlayer p,Entity gate) {
        if(!enabled() || EXPLICIT.get()!=null || REQUEST.get()!=null || !p.server.isSameThread())return 0;
        var a=solo(p,gate);
        var denial=soloAssessment(a,true);
        if(denial.isEmpty()){
            var plan=a.plan();
            var permit=a.finish(1,null,new Consent(Approval.SOLO,plan));
            if(permit.allowed()) {
                var application=SoloApplication.issue(plan,a.decision);
                if(application==null)return 0;
                REQUEST.set(application);
                try {
                    GateEntryManager.handleAction(p,gate.getStringUUID(),"solo");
                    return 1;
                } finally {
                    REQUEST.remove();
                    if (plan.assessed()==Gate.S && a.decision.action()==Action.ELIGIBLE_ONCE)
                        com.huntersandgates.city.ui.ImportedDeskRouting.usedAssessment(p);
                }
            }
            denial=permit.reason();
        }
        p.sendSystemMessage(Component.literal(denial));
        return 0;
    }
    private static CivicState.Permit soloStart(Application a) {
        var intent=EXPLICIT.get();
        if(intent!=null) {
            int site=eligibleSite(a);
            return site>=0 && intent.start(a.plan(),site) ? CivicState.Permit.allow()
                    : CivicState.Permit.deny("The requested crossing changed or is unavailable.");
        }
        String reason=soloAssessment(a,false);
        if(!reason.isEmpty())return CivicState.Permit.deny(reason);
        var plan=a.plan();
        if(plan==null)return CivicState.Permit.deny("Recheck the Gate.");
        var request=REQUEST.get();
        // With no live application soloAssessment admits only verified provisional or permanent S clearance.
        Consent c=request==null ? new Consent(Approval.SOLO,plan) : request.consume(plan);
        return a.finish(1,null,c);
    }

    public static void entered(ServerPlayer p,Entity gate) {
        if(gate!=null && unapproved(p)) {incident(p,gate);return;}
        if(enabled() && gate!=null) SoloEntryRecord.capture(p.getUUID(),gate.getUUID(),
                p.getPersistentData(),gate.getPersistentData());
    }
    public static void forgetSession(net.minecraft.nbt.CompoundTag session) {
        GateIncident.clear(session);
        if(enabled())SoloEntryRecord.clear(session);
    }
    /** Caller is the existing verified career delta callback in finishRaid, after the original credit. */
    public static void completed(ServerPlayer p,NativeGateCredit credit,int rank,boolean solo) {
        if(!enabled() || unapproved(p) || !solo || rank!=6 || credit==null || !p.server.isSameThread())return;
        var verified=SoloEntryRecord.outcome(p.getUUID(),credit.gate(),p.getPersistentData(),solo,rank);
        if(verified==null)return;
        var services=SocietyServices.state(p.server);
        if(services!=null && services.civic().recordSoloS(verified))SocietyServices.changed(p.server);
    }
}
