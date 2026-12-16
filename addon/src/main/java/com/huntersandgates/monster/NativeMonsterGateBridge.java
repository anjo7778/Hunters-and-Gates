package com.huntersandgates.monster;

import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.history.NativeStoryRuntime;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.society.NativeSocietyCountryBridge;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.solocraft.entity.HunterEntity;
import net.solocraft.guild.GuildData;
import net.solocraft.guild.GuildGateHelper;
import net.solocraft.guild.GuildSavedData;

/** Connects verified native escapes and native response rosters to persistent ecology. */
public final class NativeMonsterGateBridge {
    public static final String INCIDENT = "hs_gate_break_id";
    public static final String RESPONDER = "hs_gate_break_responder";
    public static final int COALITION_LIMIT = 24;
    private static final int WATCH_LIMIT = 4096;
    private static final int WORK_PER_TICK = 8;
    private record Context(MinecraftServer server, NativeMonsterIncident incident, java.util.Set<UUID> rescueRequests) {}
    private static final ThreadLocal<Deque<Context>> CONTEXT = ThreadLocal.withInitial(ArrayDeque::new);
    private static final Map<MinecraftServer, LinkedHashMap<UUID, Mob>> WATCHED = new WeakHashMap<>();
    private record PendingDeath(LivingDeathEvent event, NativeStoryRuntime.PendingDeath story,
            com.huntersandgates.society.civic.SMonsterDefeat defeat) {}
    private static final Map<MinecraftServer, LinkedHashMap<UUID, PendingDeath>> DEATHS = new WeakHashMap<>();
    private static final Map<MinecraftServer, Map<UUID, Long>> REINFORCEMENT = new WeakHashMap<>();
    private static final Map<MinecraftServer, EmergencyDispatchQueue> DISPATCHES = new WeakHashMap<>();
    private static final Map<MinecraftServer, Map<UUID, LinkedHashMap<UUID, Mob>>> LOADED_THREATS = new WeakHashMap<>();
    private NativeMonsterGateBridge() {}

    private static boolean escaped(Entity entity) {
        return entity instanceof Mob && !(entity instanceof HunterEntity)
                && !entity.getType().is(GuildGateHelper.PORTAL_TAG)
                && entity.getPersistentData().hasUUID(INCIDENT)
                && !entity.getPersistentData().getBoolean(RESPONDER);
    }
    private static boolean firstParty(Mob mob) {
        return "huntersgates".equals(BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getNamespace());
    }
    private static BlockPos origin(Mob mob) {
        var tag = mob.getPersistentData();
        return new BlockPos(tag.getInt("hs_gate_break_origin_x"), tag.getInt("hs_gate_break_origin_y"),
                tag.getInt("hs_gate_break_origin_z"));
    }
    /** Called after the native owner has actually tagged an escaped, already spawned mob. */
    public static void observed(Mob mob, UUID incident, int rank, String name, BlockPos origin) {
        if (!(mob.level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD
                || !level.getServer().isSameThread() || !escaped(mob) || !mob.isAlive()
                || !incident.equals(mob.getPersistentData().getUUID(INCIDENT))) return;
        if (firstParty(mob)) return; // This body already belongs to the colony roster.
        if (MonsterSocietyServer.retiredEscape(level.getServer(), incident, mob.getUUID())) {
            mob.discard(); return;
        }
        MonsterSocietyServer.observeEscape(level, mob, incident, rank, name, origin);
        watch(level.getServer(), mob);
    }
    private static void watch(MinecraftServer server, Mob mob) {
        var watched = WATCHED.computeIfAbsent(server, ignored -> new LinkedHashMap<>());
        if (watched.size() < WATCH_LIMIT || watched.containsKey(mob.getUUID())) watched.put(mob.getUUID(), mob);
        indexThreat(server,mob);
    }
    private static void indexThreat(MinecraftServer server, Mob mob) {
        if (!escaped(mob)) return;
        var index = LOADED_THREATS.computeIfAbsent(server, ignored -> new HashMap<>());
        UUID incident = mob.getPersistentData().getUUID(INCIDENT);
        var members = index.get(incident);
        if (members != null && members.containsKey(mob.getUUID())) { members.put(mob.getUUID(),mob); return; }
        if (members == null && index.size() >= MonsterDisasters.MAX_INCIDENTS || members != null && members.size() >= 256
                || index.values().stream().mapToInt(Map::size).sum() >= WATCH_LIMIT) return;
        if (members == null) { members = new LinkedHashMap<>(); index.put(incident,members); }
        members.put(mob.getUUID(),mob);
    }
    private static void unindexThreat(MinecraftServer server, Mob mob) {
        var index = LOADED_THREATS.get(server);
        if (index == null || !mob.getPersistentData().hasUUID(INCIDENT)) return;
        UUID incident = mob.getPersistentData().getUUID(INCIDENT);
        var members = index.get(incident);
        if (members != null) { members.remove(mob.getUUID()); if (members.isEmpty()) index.remove(incident); }
    }
    /** Persisted death/transfer tombstones reject an old body before world admission or native loot/combat. */
    public static boolean rejectStaleJoin(Entity entity) {
        return escaped(entity) && entity instanceof Mob mob && !firstParty(mob)
                && mob.level() instanceof ServerLevel level && level.getServer().isSameThread()
                && MonsterSocietyServer.retiredEscape(level.getServer(),mob.getPersistentData().getUUID(INCIDENT),mob.getUUID());
    }
    /** Fresh joins are observed only after admission, so a cancelled join creates no observation. */
    public static void joined(Entity entity) {
        if (escaped(entity) && entity instanceof Mob mob
                && mob.level() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) {
            if (!firstParty(mob)) watch(level.getServer(), mob);
            else indexThreat(level.getServer(),mob);
        }
    }
    public static void left(Entity entity) {
        if (!(entity.level() instanceof ServerLevel level) || !escaped(entity)) return;
        var watched = WATCHED.get(level.getServer());
        if (watched != null) watched.remove(entity.getUUID());
        unindexThreat(level.getServer(),(Mob)entity);
        if (entity.getRemovalReason() == Entity.RemovalReason.KILLED) {
            var deaths = DEATHS.get(level.getServer());
            var pending = deaths == null ? null : deaths.get(entity.getUUID());
            confirmedDeath(level, (Mob) entity, pending == null ? null : pending.event());
        }
        // Chunk unload, travel, or discard is not evidence of a death.
    }
    public static void deathPending(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level) || !escaped(event.getEntity())) return;
        var deaths = DEATHS.computeIfAbsent(level.getServer(), ignored -> new LinkedHashMap<>());
        if (deaths.size() < WATCH_LIMIT) {
            NativeStoryRuntime.PendingDeath story = null;
            if (level.dimension() == Level.OVERWORLD && level.getServer().isSameThread() &&
                    event.getEntity() instanceof Mob mob && !firstParty(mob) &&
                    event.getSource().getEntity() instanceof ServerPlayer actor && actor.level() == level &&
                    net.neoforged.fml.ModList.get().isLoaded("hunter_society")) {
                story = NativeStoryRuntime.prepare(actor, mob.getPersistentData().getUUID(INCIDENT), mob.getUUID());
            }
            com.huntersandgates.society.civic.SMonsterDefeat defeat=null;
            if (event.getEntity() instanceof Mob mob && !firstParty(mob)
                    && net.neoforged.fml.ModList.get().isLoaded("hunter_society")) {
                try {
                    defeat=com.huntersandgates.society.NativeSMonsterDefeat.pending(level,mob,event,
                            mob.getPersistentData().getUUID(INCIDENT));
                } catch (RuntimeException failure) {
                    com.mojang.logging.LogUtils.getLogger().warn("S-rank observation unavailable",failure);
                }
            }
            deaths.put(event.getEntity().getUUID(), new PendingDeath(event, story, defeat));
        }
    }
    public static void tick(MinecraftServer server) {
        if (server.overworld() == null || !server.isSameThread()) return;
        var deaths = DEATHS.get(server);
        if (deaths != null) for (int work = 0; work < WORK_PER_TICK && !deaths.isEmpty(); work++) {
            var entry = deaths.pollFirstEntry(); var pending = entry.getValue(); var event = pending.event();
            // Read the final cancellation state after all event subscribers have run.
            if (!event.isCanceled() && event.getEntity().isDeadOrDying()
                    && event.getEntity().level() instanceof ServerLevel level) {
                confirmedDeath(level, (Mob) event.getEntity(),event);
                // KILLED removal can post the casualty earlier. Only decide after all death subscribers
                // have finished, using the original tracked episode and the ledger's exact final receipt.
                if (pending.defeat()!=null && escaped(event.getEntity())) {
                    try {
                        com.huntersandgates.society.NativeSMonsterDefeat.confirmed(level,event,pending.defeat(),
                                event.getEntity().getPersistentData().getUUID(INCIDENT));
                    } catch (RuntimeException failure) {
                        com.mojang.logging.LogUtils.getLogger().warn("S-rank confirmation unavailable",failure);
                    }
                }
                // The native casualty ledger, not this event alone, proves completion.
                if (pending.story() != null) NativeStoryRuntime.confirmed(server, pending.story());
            }
        }
        var watched = WATCHED.get(server);
        if (watched == null || server.overworld().getGameTime() % 20 != 0) return;
        int admitted = Math.min(WORK_PER_TICK, watched.size());
        for (int work = 0; work < admitted && !watched.isEmpty(); work++) {
            var entry = watched.pollFirstEntry(); Mob mob = entry.getValue();
            if (!(mob.level() instanceof ServerLevel level) || mob.isRemoved() || !mob.isAlive()
                    || level.dimension() != Level.OVERWORLD || level.getEntity(mob.getUUID()) != mob || !escaped(mob)) {
                unindexThreat(server,mob); continue;
            }
            UUID incident = mob.getPersistentData().getUUID(INCIDENT);
            if (MonsterSocietyServer.retiredEscape(server, incident, mob.getUUID())) { mob.discard(); continue; }
            indexThreat(server,mob);
            MonsterSocietyServer.observeEscape(level, mob, incident,
                    Math.clamp(mob.getPersistentData().getInt("hs_gate_break_rank"), 1, 9),
                    mob.getPersistentData().getString("hs_gate_break_gate_name"), origin(mob));
            if (!MonsterSocietyServer.tryAdoptEscape(level, mob, incident) && !mob.isRemoved())
                watched.put(entry.getKey(), mob);
        }
    }
    private static void confirmedDeath(ServerLevel level, Mob mob, LivingDeathEvent event) {
        UUID incident = mob.getPersistentData().getUUID(INCIDENT);
        if (firstParty(mob)) {
            MonsterSocietyServer.colonyThreatDied(level,incident,mob.getUUID());
            return;
        }
        // Only a genuine transition of an existing tracked native escape can
        // contribute to an optional private objective. The ecology owner still
        // handles every native death regardless of private eligibility.
        var server=level.getServer();
        var saved=MonsterSocietyServer.existingData(server);
        var before=saved==null?null:saved.state().disasters().incident(incident).orElse(null);
        int episode=before!=null&&before.detected()
                &&before.members().stream().anyMatch(m->m.id().equals(mob.getUUID())
                    &&m.status()==MonsterDisasters.MemberStatus.TRACKED)?before.civilEpisode():-1;
        MonsterSocietyServer.escapeDied(level,incident,mob.getUUID());
        if(episode>=0&&event!=null&&event.getEntity()==mob&&!event.isCanceled()&&mob.isDeadOrDying()
                &&event.getSource().getEntity() instanceof net.minecraft.server.level.ServerPlayer player
                &&player.serverLevel()==level){
            com.huntersandgates.endgame.PrivateSystemObjectives.confirmEscape(player,incident,episode,mob.getUUID());
        }
    }
    /** Only a proven outbreak descendant may use this; its population is already reserved by its lease. */
    public static void attachColonyThreat(Mob mob, UUID incident, int rank, String name, BlockPos origin) {
        if (!(mob.level() instanceof ServerLevel) || incident == null || origin == null || !firstParty(mob)) return;
        var tag = mob.getPersistentData();
        tag.putUUID(INCIDENT, incident); tag.putInt("hs_gate_break_rank", Math.clamp(rank, 1, 9));
        tag.putString("hs_gate_break_gate_name", name == null ? "Persistent infestation" : name);
        tag.putInt("hs_gate_break_origin_x", origin.getX()); tag.putInt("hs_gate_break_origin_y", origin.getY());
        tag.putInt("hs_gate_break_origin_z", origin.getZ());
        indexThreat(((ServerLevel)mob.level()).getServer(),mob);
    }
    /** Native scans gain real loaded descendants outside the original gate's radius, never synthetic targets. */
    public static List<Mob> loadedThreats(ServerLevel level, UUID incident, List<Mob> nativeThreats) {
        if (incident == null) return nativeThreats; // Preserve the initial provenance scan exactly.
        var result = new LinkedHashMap<UUID,Mob>();
        for (Mob mob : nativeThreats) if (validThreat(level,incident,mob) && result.size() < 64) result.put(mob.getUUID(),mob);
        var index = LOADED_THREATS.get(level.getServer());
        var members = index == null ? null : index.get(incident);
        if (members != null) for (Mob mob : members.values()) {
            if (result.size() >= 64) break;
            if (validThreat(level,incident,mob)) result.put(mob.getUUID(),mob);
        }
        return List.copyOf(result.values());
    }
    private static boolean validThreat(ServerLevel level, UUID incident, Mob mob) {
        return mob != null && mob.isAlive() && !mob.isRemoved() && mob.level() == level && escaped(mob)
                && incident.equals(mob.getPersistentData().getUUID(INCIDENT)) && level.hasChunkAt(mob.blockPosition())
                && level.getEntity(mob.getUUID()) == mob;
    }

    private static EmergencyDispatchQueue dispatches(MinecraftServer server){
        if(!server.isSameThread())throw new IllegalStateException("Emergency dispatch requires server thread");
        return DISPATCHES.computeIfAbsent(server,ignored->new EmergencyDispatchQueue());
    }
    public static void observeDispatch(MinecraftServer server,NativeMonsterIncident incident){
        dispatches(server).observe(incident.hg$monsterId(),server.overworld().getGameTime(),
                incident.hg$monsterResolved(),incident.hg$monsterResponders(),incident.hg$monsterGuild());
    }
    /** Server-internal observation of the real native roster, never the historical deployment census. */
    public static EmergencyDispatchQueue.View responseView(MinecraftServer server,UUID id){
        return dispatches(server).view(id,server.overworld().getGameTime());
    }
    /** Called only by the authenticated owner action (or native integration fixtures). */
    public static boolean requestReinforcement(MinecraftServer server,UUID id){
        return requestReinforcement(server,id,null);
    }
    public static boolean requestReinforcement(MinecraftServer server,UUID id,UUID selected){
        if(server==null||id==null||!server.isSameThread())return false;
        var saved=MonsterSocietyServer.existingData(server);
        if(saved==null)return false;
        var ledger=saved.state().disasters();var incident=ledger.incident(id).orElse(null);
        return incident!=null&&incident.detected()&&!incident.nativeResolved()
                &&incident.rank()>=1&&incident.rank()<=9&&!ledger.canResolve(saved.state(),id)
                &&(selected==null||reinforcementChoices(server,incident).stream().anyMatch(c->c.id().equals(selected)))
                &&dispatches(server).request(id,server.overworld().getGameTime(),selected);
    }
    /** Owner-only projection of a bounded, read-only subset of real available NPCs.
     * No country enrollment, anchors, assignments or other mutations occur here. */
    public static List<com.huntersandgates.society.network.IncidentOperationsView.Candidate> reinforcementChoices(
            MinecraftServer server,MonsterDisasters.Incident incident){
        if(server==null||incident==null||!server.isSameThread()||!incident.detected()||incident.nativeResolved())return List.of();
        var saved=MonsterSocietyServer.existingData(server);
        if(saved==null||saved.state().disasters().canResolve(saved.state(),incident.id())||incident.rank()<1||incident.rank()>9)return List.of();
        long now=server.overworld().getGameTime();var queue=dispatches(server);var response=queue.view(incident.id(),now);
        if(!response.canRequest()||response.roster().size()>=COALITION_LIMIT)return List.of();
        var data=HunterSocietySavedData.get(server.overworld());
        if(rosterPower(data,response.roster())>=HunterProgressionRules.gateTeamPower(WorldClassThreats.responseRank(saved.state(),incident.id(),incident.rank())))return List.of();
        var anchor=incident.anchor();
        var destination=responseOrigin(server.overworld(),new BlockPos(anchor.x(),anchor.y(),anchor.z()),incident.id());
        if(!policyAvailable(server,destination))return List.of();
        var landing=safeAnchor(server.overworld(),destination,response.roster().size());
        if(landing==null)return List.of();
        var countries=CountryServer.data(server).state();
        int target=countries.countryAt(destination.getX(),destination.getZ()),land=countries.countryAt(landing.getX(),landing.getZ());
        if(target<0||land<0)return List.of();
        UUID primary=queue.primaryGuild(incident.id(),now);
        var candidates=new ArrayList<SocietyHunterProfile>();
        int examined=0,guildsExamined=0;
        for(var guild:GuildSavedData.get(server.overworld()).allGuilds()){
            if(examined>=256||guildsExamined++>=256)break;
            if(guild==null||guild.id.equals(primary))continue;
            var source=countries.guildCountry(guild.id);
            if(source==null||!countries.allowsCrossing(source,target,true)||!countries.allowsCrossing(source,land,true))continue;
            var gp=data.getProfile(guild.id);if(gp!=null&&gp.recoveryDaysRemaining>0)continue;
            for(var member:guild.hunters){
                if(examined++>=256)break;
                var profile=member==null?null:data.getHunterProfile(member.id);
                if(profile!=null&&guild.id.equals(profile.slrGuildId)&&profile.isAvailable()
                        && SocietyServicesCarrier.travelAllowsNewResponse((SocietyServicesCarrier)(Object)data, profile.hunterId)
                        &&profile.status!=HunterLifeStatus.DEAD&&profile.status!=HunterLifeStatus.RETIRED
                        &&!response.roster().contains(profile.hunterId)&&!candidates.contains(profile))candidates.add(profile);
            }
        }
        candidates.sort(Comparator.comparingLong((SocietyHunterProfile p)->p.power).reversed().thenComparing(p->p.hunterId));
        return candidates.stream().limit(com.huntersandgates.society.network.IncidentOperationsView.MAX_CANDIDATES)
                .map(p->new com.huntersandgates.society.network.IncidentOperationsView.Candidate(
                        p.hunterId,displayField(p.name,80,"Hunter"),displayField(p.rank,16,"Unknown"))).toList();
    }
    private static String displayField(String value,int max,String fallback){
        if(value==null)return fallback;
        String text=value.codePoints().filter(ch->!Character.isISOControl(ch)&&ch!=0xa7)
                .collect(StringBuilder::new,StringBuilder::appendCodePoint,StringBuilder::append).toString().strip();
        if(text.isBlank())return fallback;
        if(text.length()<=max)return text;
        int end=max;if(Character.isHighSurrogate(text.charAt(end-1)))end--;
        return text.substring(0,end);
    }
    private static long rosterPower(HunterSocietySavedData data,List<UUID> roster){
        long total=0;
        for(UUID id:roster){
            var profile=data.getHunterProfile(id);
            if(profile!=null&&profile.status!=HunterLifeStatus.DEAD)total=plus(total,Math.max(1L,profile.power));
        }
        return total;
    }
    /** Request withdrawal of the exact currently loaded, recorded response members. */
    public static boolean requestWithdrawal(MinecraftServer server,UUID id){
        if(server==null||id==null||!server.isSameThread())return false;
        var queue=dispatches(server);long now=server.overworld().getGameTime();var response=queue.view(id,now);
        if(!response.canRecall())return false;
        return queue.requestRecall(id,now,NativeWithdrawalService.recallable(server,id,response.roster()));
    }
    /** Cancel a request before its native callback consumes it. Never touch an existing native roster. */
    public static boolean cancelReinforcement(MinecraftServer server,UUID id){
        if(server==null||id==null||!server.isSameThread())return false;
        return dispatches(server).cancel(id,server.overworld().getGameTime());
    }
    public static void beginResponse(MinecraftServer server, NativeMonsterIncident incident) {
        NativeWithdrawalService.restoreHistory(server,HunterSocietySavedData.get(server.overworld()),incident);
        observeDispatch(server,incident);
        CONTEXT.get().push(new Context(server, incident, HunterRescueRequests.observing(server,incident.hg$monsterId())));
    }
    public static void endResponse() {
        var contexts = CONTEXT.get(); if (!contexts.isEmpty()) contexts.pop();
        if (contexts.isEmpty()) CONTEXT.remove();
    }
    /** Restore only an already observed native result, then let the native linger/release lifecycle finish normally. */
    public static boolean restoreRecordedResolution(MinecraftServer server, NativeMonsterIncident incident, long now) {
        if (incident.hg$monsterResolved()) {observeDispatch(server,incident);return true;}
        var saved = MonsterSocietyServer.existingData(server);
        if (saved == null) return false;
        var ledger = saved.state().disasters();
        if (!ledger.incident(incident.hg$monsterId()).map(MonsterDisasters.Incident::nativeResolved).orElse(false)
                || !ledger.canResolve(saved.state(),incident.hg$monsterId())) return false;
        incident.hg$monsterSetResolved(true); incident.hg$monsterSetResolvedAt(now);
        observeDispatch(server,incident);
        return true;
    }
    /** Preserve the original native chooser, filtering only unlawful or unresolved crossings. */
    public static Collection<GuildData> lawfulCandidates(Collection<GuildData> candidates) {
        Context context = CONTEXT.get().peek();
        if (context == null) return candidates;
        BlockPos destination = responseOrigin(context.server().overworld(),context.incident().hg$monsterOrigin(),context.incident().hg$monsterId());
        if (!policyAvailable(context.server(), destination)) return List.of();
        var saved = CountryServer.data(context.server()); long before = saved.state().changes();
        int target = saved.state().countryAt(destination.getX(), destination.getZ());
        var allowed = candidates.stream().filter(guild -> guild != null && saved.state().allowsCrossing(
                NativeSocietyCountryBridge.registerGuild(context.server(), saved.state(), guild.id), target, true)).toList();
        if (saved.state().changes() != before) saved.setDirty();
        return allowed;
    }
    private static boolean policyAvailable(MinecraftServer server, BlockPos origin) {
        if (server == null || origin == null || !server.isSameThread()) return false;
        var saved = CountryServer.data(server);
        return saved.healthy() && saved.state().countryAt(origin.getX(), origin.getZ()) >= 0;
    }
    public static boolean mayAnchor(MinecraftServer server, SocietyHunterProfile profile, BlockPos target, UUID incident) {
        if (profile == null || target == null || incident == null || NativeWithdrawalService.held(profile) || !policyAvailable(server, target)) return false;
        // A continuing response retains the same native identity; readiness only gates new assignments.
        if (profile.status == HunterLifeStatus.DEAD || profile.status == HunterLifeStatus.RETIRED
                || (!profile.isAvailable() && !incident.equals(profile.presenceGroupId))) return false;
        var saved = CountryServer.data(server); var state = saved.state(); long before = state.changes();
        int source = -1;
        if (profile.slrGuildId != null) source = NativeSocietyCountryBridge.registerGuild(server, state, profile.slrGuildId);
        else if (state.citizen(profile.hunterId) != null) source = state.citizen(profile.hunterId).residence();
        boolean allowed = source >= 0 && state.allowsCrossing(source, state.countryAt(target.getX(), target.getZ()), true);
        if (state.changes() != before) saved.setDirty();
        return allowed && server.overworld().hasChunkAt(target);
    }
    public static void responseObserved(MinecraftServer server, NativeMonsterIncident incident, boolean resolved) {
        observeDispatch(server,incident);
        MonsterSocietyServer.nativeResponse(server, incident.hg$monsterId(),
                List.copyOf(incident.hg$monsterHistoricalResponders()), resolved && incident.hg$monsterResolved());
        var context=CONTEXT.get().peek();
        if(!resolved && context!=null && context.server()==server && context.incident()==incident)
            HunterRescueRequests.nativeObserved(server,incident,context.rescueRequests());
        if (resolved && incident.hg$monsterResolved()) {
            var retry = REINFORCEMENT.get(server); if (retry != null) retry.remove(incident.hg$monsterId());
        }
    }
    /** Pool existing lawful guild members for SS+ incidents; native combat, injuries and result settlement still own them. */
    public static void reinforce(MinecraftServer server, HunterSocietySavedData data, NativeMonsterIncident incident) {
        long now = server.overworld().getGameTime();
        var dispatch=dispatches(server);UUID id=incident.hg$monsterId();
        boolean requested=dispatch.pending(id,now);
        if(incident.hg$monsterResolved()){observeDispatch(server,incident);return;}
        var recall=dispatch.recallTargets(id,now);
        if(!recall.isEmpty()){
            int withdrawn=NativeWithdrawalService.consume(server,data,incident,recall);
            dispatch.completeRecall(id,now,withdrawn);responseObserved(server,incident,false);
            return; // automatic reinforcement can run independently on subsequent native cycles
        }
        if(!requested&&incident.hg$monsterRank()<7)return;
        if(requested){
            var saved=MonsterSocietyServer.existingData(server);
            var current=saved==null?null:saved.state().disasters().incident(id).orElse(null);
            if(current==null||!current.detected()||current.nativeResolved()
                    ||incident.hg$monsterRank()<1||incident.hg$monsterRank()>9
                    ||saved.state().disasters().canResolve(saved.state(),id)){
                dispatch.complete(id,now,0);return;
            }
        }
        if(!policyAvailable(server,responseOrigin(server.overworld(),incident.hg$monsterOrigin(),id))){
            if(requested)dispatch.complete(id,now,0);
            return;
        }
        var retry = REINFORCEMENT.computeIfAbsent(server, ignored -> new HashMap<>());
        if (retry.size() >= 256 && !retry.containsKey(incident.hg$monsterId())) return;
        Long previous = retry.get(incident.hg$monsterId());
        if (previous != null && now >= previous && now - previous < 200) return;
        retry.put(incident.hg$monsterId(), now);
        int before=incident.hg$monsterResponders().size();
        UUID selected=requested?dispatch.requestedHunter(id,now):null;
        // A selected Hunter may have joined during the original native chooser.
        // Otherwise only that identity may be appended by this command.
        if(selected==null||!incident.hg$monsterResponders().contains(selected))reinforceEligible(server,data,incident,selected);
        if(requested)dispatch.complete(id,now,selected==null?Math.max(0,incident.hg$monsterResponders().size()-before):
                incident.hg$monsterResponders().contains(selected)?1:0);
        observeDispatch(server,incident);
    }
    private static void reinforceEligible(MinecraftServer server,HunterSocietySavedData data,NativeMonsterIncident incident,UUID selected){
        long required = HunterProgressionRules.gateTeamPower(responseRank(server,incident));
        long existing = rosterPower(data,incident.hg$monsterResponders());
        if (existing >= required || incident.hg$monsterResponders().size() >= COALITION_LIMIT) return;
        var candidates = new ArrayList<SocietyHunterProfile>();
        var guilds = GuildSavedData.get(server.overworld());
        int candidatesExamined = 0;
        for (GuildData guild : lawfulCandidates(guilds.allGuilds())) {
            if (candidatesExamined >= 256) break;
            if (guild.id.equals(incident.hg$monsterGuild())) continue;
            var gp = data.getProfile(guild.id);
            if (gp != null && gp.recoveryDaysRemaining > 0) continue;
            for (var member : guild.hunters) {
                if (candidatesExamined++ >= 256) break;
                var profile = member == null ? null : data.getHunterProfile(member.id);
                if (profile != null && profile.slrGuildId != null && profile.slrGuildId.equals(guild.id)
                        && profile.isAvailable() && !incident.hg$monsterResponders().contains(profile.hunterId)
                        && SocietyServicesCarrier.travelAllowsNewResponse((SocietyServicesCarrier)(Object)data, profile.hunterId)
                        && (selected==null||selected.equals(profile.hunterId))
                        && !candidates.contains(profile)) candidates.add(profile);
            }
        }
        candidates.sort(Comparator.comparingLong((SocietyHunterProfile p) -> p.power).reversed()
                .thenComparing(p -> p.hunterId));
        int examined = 0;
        for (var profile : candidates) {
            if (existing >= required || incident.hg$monsterResponders().size() >= COALITION_LIMIT || examined++ >= 48) break;
            BlockPos anchor = responseAnchor(server.overworld(), incident.hg$monsterOrigin(), incident.hg$monsterResponders().size());
            if (anchor == null || !mayAnchor(server, profile, anchor, incident.hg$monsterId())
                    || !HunterPresenceManager.anchorProfileAt(server, profile, anchor, incident.hg$monsterId())) continue;
            profile.operationalState = HunterOperationalState.TRAVELING_TO_GATE;
            profile.lastOutcome = "international_gate_break_response";
            incident.hg$monsterResponders().add(profile.hunterId);
            if (!incident.hg$monsterHistoricalResponders().contains(profile.hunterId))
                incident.hg$monsterHistoricalResponders().add(profile.hunterId);
            if (profile.presenceEntityId != null && server.overworld().getEntity(profile.presenceEntityId) instanceof HunterEntity hunter) {
                hunter.getPersistentData().putBoolean(RESPONDER, true);
                hunter.getPersistentData().putUUID(INCIDENT, incident.hg$monsterId());
            }
            existing = plus(existing, Math.max(1L, profile.power)); data.setDirty();
        }
        responseObserved(server, incident, false);
    }
    /** A stronger response budget for a witnessed, actually active exceptional disaster.
     * Native incident rank, human progression, current entities and rewards are unchanged. */
    public static int responseRank(MinecraftServer server,NativeMonsterIncident incident){
        int original=incident.hg$monsterRank();
        var saved=MonsterSocietyServer.existingData(server);
        return saved==null||incident.hg$monsterResolved()?original:
            WorldClassThreats.responseRank(saved.state(),incident.hg$monsterId(),original);
    }
    private static long plus(long a, long b) { return b > Long.MAX_VALUE - a ? Long.MAX_VALUE : a + b; }
    public static BlockPos responseAnchor(ServerLevel level, BlockPos origin, int index) {
        if (level == null || origin == null) return null;
        Context context = CONTEXT.get().peek();
        if (context != null && context.server() == level.getServer()) {
            origin = responseOrigin(level,origin,context.incident().hg$monsterId());
        }
        return safeAnchor(level, origin, index);
    }
    private static BlockPos responseOrigin(ServerLevel level, BlockPos origin, UUID incident) {
        var threats=loadedThreats(level,incident,List.of());
        Mob nearest=threats.stream().min(Comparator.comparingDouble(m -> m.blockPosition().distSqr(origin))).orElse(null);
        Context context=CONTEXT.get().peek();
        if(context!=null&&context.server()==level.getServer()&&incident.equals(context.incident().hg$monsterId())
                &&context.incident().hg$monsterResponders().isEmpty()){
            var preferred=HunterRescueRequests.preferredOrigin(level,incident,nearest,threats);
            if(preferred!=null)return preferred;
        }
        return nearest == null ? origin : nearest.blockPosition();
    }
    private static BlockPos safeAnchor(ServerLevel level, BlockPos origin, int index) {
        if (level == null || origin == null) return null;
        int[][] offsets = {{6,0},{-6,0},{0,6},{0,-6},{5,5},{-5,5},{5,-5},{-5,-5}};
        for (int step = 0; step < offsets.length; step++) {
            int[] offset = offsets[Math.floorMod(index + step, offsets.length)];
            for (int dy = -1; dy <= 2; dy++) {
                BlockPos feet = origin.offset(offset[0], dy, offset[1]);
                if (!level.hasChunkAt(feet) || !level.hasChunkAt(feet.offset(-2,0,-2))
                        || !level.hasChunkAt(feet.offset(2,0,2)) || !level.hasChunkAt(feet.offset(-2,0,2))
                        || !level.hasChunkAt(feet.offset(2,0,-2)) || !level.getWorldBorder().isWithinBounds(feet)
                        || feet.getY() <= level.getMinBuildHeight() || feet.getY() + 2 >= level.getMaxBuildHeight()) continue;
                if (!level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP)
                        || !level.getFluidState(feet).isEmpty() || !level.getFluidState(feet.above()).isEmpty()) continue;
                AABB body = new AABB(feet.getX()+.2, feet.getY(), feet.getZ()+.2,
                        feet.getX()+.8, feet.getY()+1.95, feet.getZ()+.8);
                if (PowerCombat.isLoadedAndUnobstructed(level, null, body)) return feet;
            }
        }
        return null;
    }
    public static void stopped(MinecraftServer server) {
        WATCHED.remove(server); DEATHS.remove(server); REINFORCEMENT.remove(server); DISPATCHES.remove(server); LOADED_THREATS.remove(server); CONTEXT.remove();
        HunterRescueRequests.stopped(server);
    }
}
