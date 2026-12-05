package com.huntersandgates.immersion;

import com.huntersandgates.evolution.time.OfflineCalendarServer;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.civic.GateRightsState.GateKey;
import com.huntersandgates.society.mixin.NativeNpcMiningInvokers;
import com.huntersandgates.tournament.TournamentService;
import com.nexshey.huntersociety.compat.DungeonExpansionCompatibility;
import com.nexshey.huntersociety.data.GateMiningOperation;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyGuildProfile;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.economy.GuildTreasuryManager;
import com.nexshey.huntersociety.gate.GateEntryManager;
import com.nexshey.huntersociety.gate.GateOperationsManager;
import com.nexshey.huntersociety.guild.GuildStorageManager;
import com.nexshey.huntersociety.guild.NpcGuildBootstrap;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Items;
import net.solocraft.guild.GuildData;
import net.solocraft.guild.GuildGateHelper;
import net.solocraft.guild.GuildHunter;
import net.solocraft.guild.GuildSavedData;
import net.solocraft.guild.GuildTeam;
import static com.huntersandgates.immersion.NativeNpcMiningSession.End;

/** Prospective permission only. Original SLHS owns all money, extraction, cargo and completion. */
public final class NativeNpcMiningAdmission {
    public static final int MAX_SESSIONS = 256, MAX_OPERATIONS = 512, MAX_TEAMS = 50;
    private static final Map<MinecraftServer, LinkedHashMap<UUID, Binding>> BINDINGS = new IdentityHashMap<>();
    private static final Map<MinecraftServer, LinkedHashMap<UUID, Rejected>> REJECTED = new IdentityHashMap<>();
    private static final Map<MinecraftServer, String> NOTICES = new IdentityHashMap<>();
    private static final Map<MinecraftServer, Integer> CURSORS = new IdentityHashMap<>();
    private static final ThreadLocal<Advance> ADVANCE = new ThreadLocal<>();
    private static final ThreadLocal<Binding> CLEANUP = new ThreadLocal<>();
    private NativeNpcMiningAdmission() {}

    public static final class Claim {
        private final MinecraftServer server;
        private final HunterSocietySavedData data;
        private final GuildSavedData guilds;
        private final GuildData guild;
        private final SocietyGuildProfile profile;
        private final SocietyServicesState services;
        private final Entity gate;
        private final long tick, cycle, balance, cost, revision;
        private boolean consumed;
        private Claim(MinecraftServer server, HunterSocietySavedData data, GuildSavedData guilds, GuildData guild,
                      SocietyGuildProfile profile, SocietyServicesState services, Entity gate, long balance, long cost) {
            this.server=server; this.data=data; this.guilds=guilds; this.guild=guild; this.profile=profile;
            this.services=services; this.gate=gate; this.balance=balance; this.cost=cost;
            tick=server.overworld().getGameTime(); cycle=data.getSimulationCycle(); revision=services.miningPolicyRevision();
        }
    }
    private record Member(UUID id, GuildHunter entry, SocietyHunterProfile profile) {}
    /** No owner/crew references are invented when a saved admission cannot be authenticated. */
    private record Rejected(GateMiningOperation operation, NativeNpcMiningSession session, End reason) {}
    private static final class Binding {
        final MinecraftServer server;
        final HunterSocietySavedData data;
        final GuildSavedData guilds;
        final SocietyServicesState services;
        final GateMiningOperation operation;
        final NativeNpcMiningSession session;
        final GuildData guild;
        final SocietyGuildProfile profile;
        final GuildTeam team;
        final List<Member> members;
        boolean retired;
        Binding(MinecraftServer server, HunterSocietySavedData data, GuildSavedData guilds,
                SocietyServicesState services, GateMiningOperation operation, NativeNpcMiningSession session,
                GuildData guild, SocietyGuildProfile profile, GuildTeam team, List<Member> members) {
            this.server=server; this.data=data; this.guilds=guilds; this.services=services;
            this.operation=operation; this.session=session; this.guild=guild; this.profile=profile;
            this.team=team; this.members=List.copyOf(members);
        }
    }
    public static final class Advance {
        private final Binding binding;
        private final Advance previous;
        private final boolean permitted;
        private Advance(Binding binding, Advance previous, boolean permitted) {
            this.binding=binding; this.previous=previous; this.permitted=permitted;
        }
        public boolean permitted() { return permitted; }
    }

    public static Claim beforeClaim(MinecraftServer server, GuildData guild, SocietyGuildProfile profile, Entity gate) {
        if (!thread(server) || guild == null || profile == null || gate == null || gate.level() != server.overworld()) return null;
        var data = HunterSocietySavedData.get(server.overworld());
        var services = ProfessionDutyService.existingServices(data);
        var guilds = GuildSavedData.get(server.overworld());
        if (!ready(server,data) || services == null || !services.autonomousMining()
                || guild.id == null || guilds.getGuild(guild.id) != guild || data.getProfile(guild.id) != profile
                || !NativeMiningWork.autonomousGuild(server,data,guild) || data.getGateMiningOperation(gate.getUUID()) != null
                || !gateAvailable(server,gate,services) || !operationCapacity(data)) return null;
        if (!capacity(server,gate.getUUID())) {
            notice(server,"NPC mining admission reached its 256 distinct-gate limit for this server session. Existing work remains native; new claims receive no automatic crew until a normal server restart.");
            return null;
        }
        int rank = DungeonExpansionCompatibility.gateRank(gate);
        if (!supported(rank)) return null;
        long cost = GateOperationsManager.claimCost(rank), balance = GuildTreasuryManager.balance(guild,data);
        if (cost <= 0 || balance < cost) return null;
        return new Claim(server,data,guilds,guild,profile,services,gate,balance,cost);
    }

    /** Called only around an actual successful original claimForNpc invocation. */
    public static void claimed(Claim claim) {
        if (claim == null || claim.consumed) return;
        claim.consumed=true;
        MinecraftServer server=claim.server;
        if (!thread(server)) return;
        var data=claim.data; var guild=claim.guild;
        GateMiningOperation op=data.getGateMiningOperation(claim.gate.getUUID());
        if (data!=HunterSocietySavedData.get(server.overworld()) || claim.guilds!=GuildSavedData.get(server.overworld())
                || claim.guilds.getGuild(guild.id)!=guild || data.getProfile(guild.id)!=claim.profile
                || ProfessionDutyService.existingServices(data)!=claim.services || !claim.services.autonomousMining()
                || claim.services.miningPolicyRevision()!=claim.revision || server.overworld().getGameTime()!=claim.tick
                || data.getSimulationCycle()!=claim.cycle || !ready(server,data)
                || !NativeMiningWork.autonomousGuild(server,data,guild) || op==null || !read(op).absent()
                || !guild.id.equals(op.guildId) || op.claimedAtTick!=claim.tick || op.lastMineTick!=claim.tick
                || op.active || op.billingPlayerId!=null || op.teamId!=null || !op.crewIds.isEmpty() || op.startCycle!=-1
                || op.stored!=0 || op.sessionCrystals!=0 || op.sessionAccidents!=0 || !supported(op.gateRank)
                || op.reserve!=GateOperationsManager.reserveForRank(op.gateRank)
                || op.gateRank!=DungeonExpansionCompatibility.gateRank(claim.gate)
                || GuildTreasuryManager.balance(guild,data)!=claim.balance-claim.cost
                || !currentGate(server,op,guild,claim.services) || !operationCapacity(data) || !capacity(server,op.gateId)) return;
        var selected = select(server,data,claim.services,guild,op.gateRank);
        if (selected==null) { notice(server,"The latest fresh claim was paid, but no existing eligible mining team was available."); return; }
        var team=selected.team();
        var session=new NativeNpcMiningSession(UUID.randomUUID(),op.gateId,guild.id,guild.ownerUUID,team.id,
                team.memberIds,claim.tick,claim.tick,claim.cycle,claim.revision,End.NONE);
        var binding=new Binding(server,data,claim.guilds,claim.services,op,session,guild,claim.profile,team,selected.members());
        // These are the original native session fields. There is no biller surrogate,
        // prepaid interval, new balance, resource output or experience award here.
        op.teamId=team.id; op.teamName=team.name; op.setCrew(session.crew()); op.active=true;
        op.lastMineTick=claim.tick; op.startCycle=claim.cycle; op.sessionCrystals=0; op.sessionAccidents=0;
        ((NativeNpcMiningCarrier)(Object)op).hg$setNpcMining(NativeNpcMiningStorage.issued(session));
        var rejected=REJECTED.get(server); if (rejected!=null) rejected.remove(op.gateId);
        bindings(server).put(op.gateId,binding);
        NativeNpcMiningInvokers.hg$restore(claim.guilds,data,guild,op);
        claim.guilds.markDirty(); data.setDirty();
        notice(server,"A fresh paid claim admitted one existing native mining team; original extraction costs and cadence apply.");
    }
    private record Selected(GuildTeam team,List<Member> members) {}
    private static Selected select(MinecraftServer server,HunterSocietySavedData data,SocietyServicesState services,GuildData guild,int rank) {
        if (guild.teams.isEmpty() || guild.teams.size()>MAX_TEAMS || guild.hunters.size()>NativeNpcMiningSession.MAX_CREW) return null;
        var teamIds=new HashSet<UUID>(); var entryIds=new HashSet<UUID>();
        var committed=committedCrew(data,null);
        if (committed==null) return null;
        for (var entry:guild.hunters) if (entry==null || entry.id==null || !entryIds.add(entry.id)) return null;
        for (var team:guild.teams) if (team==null || team.id==null || !teamIds.add(team.id)) return null;
        for (var team:guild.teams) {
            if (!roster(team.memberIds) || team.memberIds.size()<GateOperationsManager.miningTeamMinimumForRank(rank)
                    || guild.getDeploymentForTeam(team.id)!=null
                    || !GuildTreasuryManager.canSpend(guild,GateOperationsManager.miningOperatingCost(rank,team.memberIds.size()),data)) continue;
            var members=new ArrayList<Member>(); boolean eligible=true;
            for (UUID id:team.memberIds) {
                var entry=guild.getHunter(id); var profile=data.getHunterProfile(id);
                if (entry==null || NativeNpcMiningInvokers.hg$isBusy(entry) || profile==null || !profile.isAvailable()
                        || !worker(server,data,services,guild,profile) || committed.contains(id)) { eligible=false; break; }
                members.add(new Member(id,entry,profile));
            }
            if (eligible) return new Selected(team,List.copyOf(members));
        }
        return null;
    }

    /** Null means the untouched original path. A marked NPC session must validate before native restoration. */
    public static Advance enter(MinecraftServer server,GateMiningOperation op) {
        if (op==null) return null;
        boolean known=observeDisplacement(server,op);
        if (op.billingPlayerId!=null || read(op).absent() && !known) return null;
        Binding binding=validated(server,op);
        if (binding==null) return new Advance(null,null,false);
        Advance scope=new Advance(binding,ADVANCE.get(),true); ADVANCE.set(scope); return scope;
    }
    public static void exit(Advance scope) {
        if (scope==null || !scope.permitted) return;
        try {
            if (!scope.binding.operation.active || scope.binding.operation.startCycle<0) terminal(scope.binding,End.NATIVE_COMPLETION);
            else {
                End reason=invalid(scope.binding);
                if (reason!=null) close(scope.binding,reason);
            }
        } finally { if (scope.previous==null) ADVANCE.remove(); else ADVANCE.set(scope.previous); }
    }
    /** Untouched original comparison except within the exact marked native advance scope. */
    public static boolean permitsNotifier(ServerPlayer notifier,MinecraftServer server,GateMiningOperation op) {
        Advance scope=ADVANCE.get();
        if (scope==null || !scope.permitted || scope.binding.server!=server || scope.binding.operation!=op)
            return notifier!=null;
        if (scope.binding.retired) return false;
        End reason=invalid(scope.binding);
        if (reason!=null) {
            // Latch before original settlement callbacks. A subsequently restored
            // owner cannot revive this already-observed invalid payment scope.
            close(scope.binding,reason);
            return false;
        }
        return true;
    }

    /**
     * Preserve an already empty billing field for this exact original NPC claim.
     * This is not work permission: pending, disabled or terminal records must still
     * reach validated()/enter() without first acquiring a synthetic player UUID.
     * The pinned native lookup owns the guarded write. No state is changed here.
     */
    public static boolean preserveNpcBilling(Entity gate,HunterSocietySavedData data,
                                              GateMiningOperation op,GuildData guild) {
        if (gate==null || !(gate.level() instanceof net.minecraft.server.level.ServerLevel level)) return false;
        MinecraftServer server=level.getServer();
        if (!thread(server) || level!=server.overworld() || gate.isRemoved() || op==null || guild==null
                || op.billingPlayerId!=null || data!=HunterSocietySavedData.get(level)
                || level.getEntity(gate.getUUID())!=gate || !gate.getUUID().equals(op.gateId)
                || data.getGateMiningOperation(gate.getUUID())!=op || !guild.id.equals(op.guildId)) return false;
        var guilds=GuildSavedData.get(level);
        if (guilds.getGuild(guild.id)!=guild || !NativeMiningWork.autonomousGuild(server,data,guild)) return false;
        var permission=read(op); var session=permission.session();
        if (permission.quarantined() || session==null || !session.gate().equals(op.gateId)
                || !session.guild().equals(guild.id) || !session.guildOwner().equals(guild.ownerUUID)
                || session.claimTick()!=op.claimedAtTick) return false;

        // Across a JVM restart, the understood marker identifies the same saved
        // claim while native owners/chunks settle. No binding is made here. Once
        // a process has captured references, replacement objects cannot borrow it.
        var registry=BINDINGS.get(server); var binding=registry==null?null:registry.get(op.gateId);
        if (binding!=null && (binding.operation!=op || binding.data!=data || binding.guilds!=guilds
                || binding.guild!=guild || binding.profile!=data.getProfile(guild.id)
                || binding.services!=ProfessionDutyService.existingServices(data)
                || !(binding.session.equals(session)
                    || binding.retired && !session.active() && binding.session.closed(session.end()).equals(session)))) return false;
        var denied=REJECTED.get(server); var rejection=denied==null?null:denied.get(op.gateId);
        if (rejection!=null && (rejection.operation()!=op || session.active()
                || !rejection.session().closed(rejection.reason()).equals(session))) return false;
        return true;
    }
    public static Collection<GateMiningOperation> forRestore(MinecraftServer server,Collection<GateMiningOperation> original) {
        var result=new ArrayList<GateMiningOperation>(original.size());
        for (var op:original) {
            if (op==null) { result.add(null); continue; }
            boolean known=observeDisplacement(server,op);
            if (op.billingPlayerId!=null || read(op).absent() && !known || validated(server,op)!=null) result.add(op);
        }
        return result;
    }
    /** A known live owner cannot become legacy again by deleting its permission or swapping A→B→A. */
    private static boolean observeDisplacement(MinecraftServer server,GateMiningOperation op) {
        if (!thread(server)) return false;
        var registry=BINDINGS.get(server); var binding=registry==null?null:registry.get(op.gateId);
        if (binding==null) {
            var rejected=REJECTED.get(server); var denial=rejected==null?null:rejected.get(op.gateId);
            return denial!=null && denial.operation()==op;
        }
        if (!binding.retired && op.billingPlayerId!=null && binding.operation==op) terminal(binding,End.RIGHTS_CHANGED);
        else if (!binding.retired && (binding.operation!=op || !binding.session.equals(read(op).session()))) close(binding,End.IDENTITY_CHANGED);
        return binding.operation==op;
    }

    private static Binding validated(MinecraftServer server,GateMiningOperation op) {
        if (!thread(server) || op==null) return null;
        var permission=read(op);
        if (permission.absent() || permission.quarantined()) return null;
        if (!permission.session().active()) {
            rememberRejection(server,op,permission.session(),permission.session().end());
            return null;
        }
        var rejected=REJECTED.get(server);
        if (rejected!=null && rejected.containsKey(op.gateId)) return null;
        var registry=bindings(server); Binding binding=registry.get(op.gateId);
        if (binding==null) {
            // Initial native owner loading is not a meaningful failed admission.
            // Once these owners are settled, a rejection is terminal rather than
            // an implicit retry when guild/team/profile fields later change back.
            var data=HunterSocietySavedData.get(server.overworld());
            if (!ready(server,data) || !restorationChunkReady(server,op)) return null;
            binding=restoreBinding(server,op,permission.session());
            if (binding==null) { rejectRestore(server,data,op,permission.session()); return null; }
            registry.put(op.gateId,binding);
        }
        if (binding.retired) return null;
        End reason=invalid(binding);
        if (reason!=null) { close(binding,reason); return null; }
        return binding;
    }
    private static void rejectRestore(MinecraftServer server,HunterSocietySavedData data,
                                      GateMiningOperation op,NativeNpcMiningSession session) {
        long now=server.overworld().getGameTime();
        var services=ProfessionDutyService.existingServices(data);
        End reason=session.admittedTick()>now || session.startCycle()>data.getSimulationCycle()
                || op.lastMineTick<session.admittedTick() || op.lastMineTick>now ? End.CLOCK_CHANGED
                : services==null ? End.UNAVAILABLE
                : !services.autonomousMining() || services.miningPolicyRevision()!=session.policyRevision()
                    ? End.POLICY_CHANGED : End.IDENTITY_CHANGED;
        rememberRejection(server,op,session,reason);
        // Only the current understood permission can receive a terminal denial.
        // No finish/release runs without authenticated original owner references;
        // native fields, crew, balances, cargo and quarantined/future-version raw
        // remain untouched. Known future timestamps are retained, never rebased.
        if (data==HunterSocietySavedData.get(server.overworld()) && data.getGateMiningOperation(op.gateId)==op
                && session.equals(read(op).session())) {
            ((NativeNpcMiningCarrier)(Object)op).hg$setNpcMining(NativeNpcMiningStorage.issued(session.closed(reason)));
            data.setDirty();
        }
        notice(server,"A saved NPC mining admission was refused after original owners settled: "
                +reason.name().toLowerCase(java.util.Locale.ROOT).replace('_',' ')+". Original crew and cargo were not reassigned.");
    }
    private static void rememberRejection(MinecraftServer server,GateMiningOperation op,
                                          NativeNpcMiningSession session,End reason) {
        if (capacity(server,op.gateId)) REJECTED.computeIfAbsent(server,ignored->new LinkedHashMap<>())
                .putIfAbsent(op.gateId,new Rejected(op,session,reason));
    }
    /** Readiness is observed; this admission owner never loads a remote production chunk. */
    private static boolean restorationChunkReady(MinecraftServer server,GateMiningOperation op) {
        var level=server.overworld();
        return level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(op.x>>4,op.z>>4))
                && level.isPositionEntityTicking(new net.minecraft.core.BlockPos(op.x,op.y,op.z));
    }
    /** Loaded owners may renew only transient references to the same bounded saved admission. */
    private static Binding restoreBinding(MinecraftServer server,GateMiningOperation op,NativeNpcMiningSession session) {
        var data=HunterSocietySavedData.get(server.overworld()); var guilds=GuildSavedData.get(server.overworld());
        var services=ProfessionDutyService.existingServices(data); var guild=guilds.getGuild(session.guild());
        long now=server.overworld().getGameTime(), cycle=data.getSimulationCycle();
        if (!ready(server,data) || services==null || !capacity(server,op.gateId) || !operationCapacity(data)
                || session.admittedTick()>now || session.startCycle()>cycle || session.policyRevision()>services.policyRevision()
                || data.getGateMiningOperation(session.gate())!=op || !session.gate().equals(op.gateId)
                || !session.guild().equals(op.guildId) || !session.team().equals(op.teamId) || op.billingPlayerId!=null
                || session.claimTick()!=op.claimedAtTick || session.startCycle()!=op.startCycle
                || op.lastMineTick<session.admittedTick() || op.lastMineTick>now || !op.active
                || !session.crew().equals(op.crewIds) || guild==null || !session.guildOwner().equals(guild.ownerUUID)
                || !supported(op.gateRank) || op.reserve<0 || op.stored<0 || op.sessionCrystals<0 || op.sessionAccidents<0) return null;
        var profile=data.getProfile(guild.id); var team=guild.getTeam(session.team());
        if (profile==null || team==null || !session.crew().equals(team.memberIds) || !uniqueGuild(guild)) return null;
        var members=new ArrayList<Member>();
        for (UUID id:session.crew()) {
            var entry=guild.getHunter(id); var person=data.getHunterProfile(id);
            if (entry==null || person==null || !id.equals(person.hunterId) || !guild.id.equals(person.slrGuildId)) return null;
            members.add(new Member(id,entry,person));
        }
        return new Binding(server,data,guilds,services,op,session,guild,profile,team,members);
    }
    private static End invalid(Binding b) {
        if (b.retired || !thread(b.server)) return End.IDENTITY_CHANGED;
        var op=b.operation; var read=read(op); long now=b.server.overworld().getGameTime();
        if (b.data!=HunterSocietySavedData.get(b.server.overworld()) || b.guilds!=GuildSavedData.get(b.server.overworld())
                || b.data.getGateMiningOperation(b.session.gate())!=op || read.quarantined() || !b.session.equals(read.session())
                || ProfessionDutyService.existingServices(b.data)!=b.services || b.guilds.getGuild(b.session.guild())!=b.guild
                || b.data.getProfile(b.session.guild())!=b.profile || b.guild.getTeam(b.session.team())!=b.team
                || !b.session.guildOwner().equals(b.guild.ownerUUID) || !uniqueGuild(b.guild)) return End.IDENTITY_CHANGED;
        if (!b.services.autonomousMining() || b.services.miningPolicyRevision()!=b.session.policyRevision()) return End.POLICY_CHANGED;
        if (!ready(b.server,b.data) || !NativeMiningWork.autonomousGuild(b.server,b.data,b.guild)) return End.UNAVAILABLE;
        if (b.session.admittedTick()>now || op.lastMineTick<b.session.admittedTick() || op.lastMineTick>now
                || b.session.startCycle()>b.data.getSimulationCycle()) return End.CLOCK_CHANGED;
        if (!b.session.gate().equals(op.gateId) || !b.session.guild().equals(op.guildId)
                || !b.session.team().equals(op.teamId) || b.session.claimTick()!=op.claimedAtTick
                || b.session.startCycle()!=op.startCycle || op.billingPlayerId!=null
                || !b.session.crew().equals(op.crewIds) || !b.session.crew().equals(b.team.memberIds)
                || !currentGate(b.server,op,b.guild,b.services)) return End.RIGHTS_CHANGED;
        if (!op.active || op.reserve<0 || op.stored<0 || op.sessionCrystals<0 || op.sessionAccidents<0
                || !operationCapacity(b.data) || b.guild.getDeploymentForTeam(b.team.id)!=null) return End.UNAVAILABLE;
        var committed=committedCrew(b.data,op);
        if (committed==null) return End.UNAVAILABLE;
        for (var member:b.members) if (b.guild.getHunter(member.id())!=member.entry()
                || b.data.getHunterProfile(member.id())!=member.profile()
                || !worker(b.server,b.data,b.services,b.guild,member.profile())
                || member.profile().operationalState!=HunterOperationalState.MINING
                || !"mining".equalsIgnoreCase(member.entry().status)
                || committed.contains(member.id())) return End.UNAVAILABLE;
        return null;
    }

    /** Retire immediately on the first observed invalid state; restoration cannot revive the lease. */
    private static void close(Binding b,End reason) {
        if (b.retired) return;
        b.retired=true;
        var op=b.operation;
        if (ownsSessionFields(b)) {
            Binding previous=CLEANUP.get(); CLEANUP.set(b);
            try {
                NativeNpcMiningInvokers.hg$finish(b.server,op,"npc_"+reason.name().toLowerCase(java.util.Locale.ROOT));
                NativeNpcMiningInvokers.hg$release(b.server,op,false);
                op.active=false; op.lastMineTick=Math.max(0,b.server.overworld().getGameTime());
            } finally { if (previous==null) CLEANUP.remove(); else CLEANUP.set(previous); }
        }
        terminalRecord(b,reason);
        notice(b.server,"An admitted native mining session stopped: "+reason.name().toLowerCase(java.util.Locale.ROOT).replace('_',' ')+". Existing cargo is retained.");
    }
    private static void terminal(Binding b,End reason) { if (!b.retired) { b.retired=true; terminalRecord(b,reason); } }
    private static void terminalRecord(Binding b,End reason) {
        // Unknown, future or externally replaced optional records are never rewritten.
        if (thread(b.server) && b.data==HunterSocietySavedData.get(b.server.overworld())
                && b.data.getGateMiningOperation(b.session.gate())==b.operation
                && b.session.equals(read(b.operation).session())) {
            ((NativeNpcMiningCarrier)(Object)b.operation).hg$setNpcMining(NativeNpcMiningStorage.issued(b.session.closed(reason)));
            b.data.setDirty();
        }
    }
    private static boolean ownsSessionFields(Binding b) {
        var op=b.operation;
        return thread(b.server) && b.data==HunterSocietySavedData.get(b.server.overworld())
                && b.data.getGateMiningOperation(b.session.gate())==op && b.session.equals(read(op).session())
                && b.session.guild().equals(op.guildId) && b.session.team().equals(op.teamId)
                && b.session.claimTick()==op.claimedAtTick && b.session.startCycle()==op.startCycle
                && b.session.crew().equals(op.crewIds) && op.billingPlayerId==null;
    }
    /** Only the explicit invalidation invokes these filters; all other original lookups are unchanged. */
    public static GuildData cleanupGuild(GuildSavedData owner,UUID id,GuildData current) {
        Binding b=CLEANUP.get();
        return b==null ? current : owner==b.guilds && current==b.guild && b.session.guild().equals(id)
                && b.guilds.getGuild(id)==b.guild && b.data.getGateMiningOperation(b.session.gate())==b.operation ? current : null;
    }
    public static SocietyGuildProfile cleanupGuildProfile(HunterSocietySavedData owner,UUID id,SocietyGuildProfile current) {
        Binding b=CLEANUP.get();
        return b==null ? current : owner==b.data && current==b.profile && b.session.guild().equals(id)
                && b.guilds.getGuild(id)==b.guild ? current : null;
    }
    public static SocietyHunterProfile cleanupProfile(HunterSocietySavedData owner,UUID id,SocietyHunterProfile current) {
        Binding b=CLEANUP.get();
        if (b==null) return current;
        for (var member:b.members) if (member.id().equals(id) && owner==b.data && current==member.profile()
                && current==b.data.getHunterProfile(id) && b.guild.getHunter(id)==member.entry()
                && b.session.guild().equals(current.slrGuildId) && current.operationalState==HunterOperationalState.MINING
                && b.guild.getDeploymentForTeam(b.session.team())==null && !anotherMiningTask(b.data,b.operation,id)
                && !current.hasIndependentWorldActivity()
                && !current.hasActivePublicContractReservation(b.server.overworld().getGameTime())) return current;
        return null;
    }
    public static GuildHunter cleanupEntry(GuildData owner,UUID id,GuildHunter current) {
        Binding b=CLEANUP.get();
        if (b==null) return current;
        for (var member:b.members) if (member.id().equals(id) && owner==b.guild && current==member.entry()
                && "mining".equalsIgnoreCase(current.status) && cleanupProfile(b.data,id,member.profile())!=null) return current;
        return null;
    }

    public static void policyChanged(MinecraftServer server) { tick(server); }
    public static void tick(MinecraftServer server) {
        if (!thread(server)) return;
        var registry=BINDINGS.get(server); if (registry==null) return;
        var values=List.copyOf(registry.values()); if (values.isEmpty()) return;
        int cursor=Math.floorMod(CURSORS.getOrDefault(server,0),values.size());
        for (int count=0;count<Math.min(8,values.size());count++) {
            var binding=values.get(cursor); cursor=(cursor+1)%values.size();
            if (binding.retired) continue;
            if (!binding.operation.active || binding.operation.startCycle<0) terminal(binding,End.NATIVE_COMPLETION);
            else { End reason=invalid(binding); if (reason!=null) close(binding,reason); }
        }
        CURSORS.put(server,cursor);
    }
    public static void transferred(MinecraftServer server,UUID gate) {
        if (!thread(server) || gate==null) return;
        var op=HunterSocietySavedData.get(server.overworld()).getGateMiningOperation(gate);
        if (op==null) return;
        var permission=read(op);
        if (permission.absent() || permission.quarantined()) return;
        var registry=BINDINGS.get(server); var binding=registry==null?null:registry.get(gate);
        if (binding!=null) binding.retired=true;
        // The original successful rights transfer has already finished old work.
        // Remove only understood permission, so ordinary new player control is native.
        ((NativeNpcMiningCarrier)(Object)op).hg$setNpcMining(NativeNpcMiningStorage.absent());
        HunterSocietySavedData.get(server.overworld()).setDirty();
    }
    public static String status(MinecraftServer server) {
        return NOTICES.getOrDefault(server,"Only a future successful paid native claim may admit an existing mining team.");
    }
    public static void stopped(MinecraftServer server) { BINDINGS.remove(server); REJECTED.remove(server); NOTICES.remove(server); CURSORS.remove(server); ADVANCE.remove(); CLEANUP.remove(); }

    private static boolean worker(MinecraftServer server,HunterSocietySavedData data,SocietyServicesState services,
                                  GuildData guild,SocietyHunterProfile profile) {
        if (profile==null || profile.hunterId==null || profile.canonical || profile.status!=HunterLifeStatus.ACTIVE
                || profile.injuryDaysRemaining>0 || profile.retirementRequested || !guild.id.equals(profile.slrGuildId)
                || data.getHunterProfile(profile.hunterId)!=profile || profile.hasIndependentWorldActivity()
                || profile.hasActivePublicContractReservation(server.overworld().getGameTime())
                || TournamentService.reserved(profile.hunterId) || CommerceService.securityReserved(profile.hunterId)) return false;
        var journey=services.cityLife().hunterJourney(profile.hunterId);
        return journey==null || journey.terminal();
    }
    private static boolean currentGate(MinecraftServer server,GateMiningOperation op,GuildData guild,SocietyServicesState services) {
        if (!supported(op.gateRank)) return false;
        var data=HunterSocietySavedData.get(server.overworld());
        Entity gate=server.overworld().getEntity(op.gateId);
        return gate!=null && gate.level()==server.overworld() && gateAvailable(server,gate,services)
                // Native isOwnedBy calls persistentOperation, which fills a null
                // biller from guild.ownerUUID. Its existing-operation ownership
                // result is this same guild-ID relation; validation must not write.
                && data.getGateMiningOperation(gate.getUUID())==op
                && GuildSavedData.get(server.overworld()).getGuild(guild.id)==guild && guild.id.equals(op.guildId)
                && DungeonExpansionCompatibility.gateRank(gate)==op.gateRank
                && gate.blockPosition().getX()==op.x && gate.blockPosition().getY()==op.y && gate.blockPosition().getZ()==op.z;
    }
    private static boolean gateAvailable(MinecraftServer server,Entity gate,SocietyServicesState services) {
        return gate!=null && !gate.isRemoved() && server.overworld().getEntity(gate.getUUID())==gate
                && services.civic().gateRights().rule(new GateKey(gate.getUUID(),gate.level().dimension().location().toString()))==null
                && !TournamentService.protectedEntity(gate)
                && !GateEntryManager.isOccupied(gate) && !GuildGateHelper.isGateInteracted(gate)
                && !gate.getPersistentData().getBoolean("hs_gate_entry_pending")
                && !gate.getPersistentData().getBoolean("hs_live_npc_raid");
    }
    private static boolean supported(int rank) {
        return rank>=1 && rank<=9 && GuildStorageManager.crystalForRank(rank)!=null && GuildStorageManager.crystalForRank(rank)!=Items.AIR;
    }
    private static boolean roster(List<UUID> ids) {
        return ids!=null && !ids.isEmpty() && ids.size()<=NativeNpcMiningSession.MAX_CREW
                && !ids.contains(null) && new HashSet<>(ids).size()==ids.size();
    }
    private static boolean uniqueGuild(GuildData guild) {
        if (guild.teams.size()>MAX_TEAMS || guild.hunters.size()>NativeNpcMiningSession.MAX_CREW) return false;
        var teams=new HashSet<UUID>(); var members=new HashSet<UUID>();
        for (var team:guild.teams) if (team==null || team.id==null || !teams.add(team.id)) return false;
        for (var member:guild.hunters) if (member==null || member.id==null || !members.add(member.id)) return false;
        return true;
    }
    private static boolean anotherMiningTask(HunterSocietySavedData data,GateMiningOperation own,UUID member) {
        var committed=committedCrew(data,own); return committed==null || committed.contains(member);
    }
    private static java.util.Set<UUID> committedCrew(HunterSocietySavedData data,GateMiningOperation own) {
        if (!operationCapacity(data)) return null;
        var committed=new HashSet<UUID>();
        for (var op:data.allGateMiningOperations()) if (op!=null && op!=own && op.active) {
            if (op.crewIds.size()>NativeNpcMiningSession.MAX_CREW) return null;
            committed.addAll(op.crewIds);
        }
        return committed;
    }
    private static boolean operationCapacity(HunterSocietySavedData data) { return data.allGateMiningOperations().size()<=MAX_OPERATIONS; }
    private static boolean ready(MinecraftServer server,HunterSocietySavedData data) {
        return thread(server) && !OfflineCalendarServer.blocksNativeSave(server) && NpcGuildBootstrap.isComplete(server)
                && data.isWorldAgeInitialized() && data.getInitialWorldDay()==-1 && data.getSimulationCycle()>=0
                && server.overworld().getGameTime()>=0;
    }
    private static boolean thread(MinecraftServer server) { return server!=null && server.isSameThread() && server.overworld()!=null; }
    private static NativeNpcMiningStorage.Read read(GateMiningOperation op) {
        return ((NativeNpcMiningCarrier)(Object)op).hg$getNpcMining();
    }
    private static LinkedHashMap<UUID,Binding> bindings(MinecraftServer server) {
        return BINDINGS.computeIfAbsent(server,ignored->new LinkedHashMap<>());
    }
    private static boolean capacity(MinecraftServer server,UUID gate) {
        var registry=BINDINGS.get(server); var rejected=REJECTED.get(server);
        if (registry!=null && registry.containsKey(gate) || rejected!=null && rejected.containsKey(gate)) return true;
        int distinct=registry==null?0:registry.size();
        if (rejected!=null) for (UUID id:rejected.keySet()) if (registry==null || !registry.containsKey(id)) distinct++;
        return distinct<MAX_SESSIONS;
    }
    private static void notice(MinecraftServer server,String text) { NOTICES.put(server,text); }
}
