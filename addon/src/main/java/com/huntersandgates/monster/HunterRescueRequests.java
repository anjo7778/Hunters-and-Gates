package com.huntersandgates.monster;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.citylife.TrainingService;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.tournament.TournamentSuppression;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.solocraft.entity.HunterEntity;
import net.solocraft.guild.GuildGateHelper;

/**
 * An online, owner-scoped priority request for an actual native gate-break
 * threat. Never creates a gate break, dispatches an invented team, changes
 * native qualification, pays a reward, or promises the player's safety.
 */
public final class HunterRescueRequests {
    public static final int RANGE=24;
    public static final long TIMEOUT=2400;
    private static final int MAX_ACTIVE=32;
    /** Server-local observation. No actor or threat identity is sent in the visible phone row. */
    public record Quote(UUID incident,UUID threat,int episode,ServerPlayer caller) {
        public Quote {
            Objects.requireNonNull(incident);Objects.requireNonNull(threat);Objects.requireNonNull(caller);
            if(episode<0)throw new IllegalArgumentException("Missing escape episode");
        }
    }
    static boolean tracked(MonsterDisasters.Incident current, UUID incident, UUID threat, int episode) {
        return current!=null && current.id().equals(incident) && current.civilEpisode()==episode
                && !current.nativeResolved() && current.clearedDay()<0 && current.members().stream()
                .anyMatch(m -> m.id().equals(threat) && m.status()==MonsterDisasters.MemberStatus.TRACKED);
    }
    static boolean activeAt(long start,long now) {
        return start>=0 && now>=start && now-start<TIMEOUT;
    }
    static boolean reportable(MonsterDisasters.Incident current, UUID incident, UUID threat, int episode, long day) {
        return tracked(current,incident,threat,episode) && day>=current.startedDay();
    }
    public record Pending(UUID id,long started,boolean acknowledged,int assigned){
        public Pending{if(started<0||assigned<0||assigned>NativeMonsterGateBridge.COALITION_LIMIT)throw new IllegalArgumentException("Invalid native response status");}
    }
    private static final class Request {
        final UUID id=UUID.randomUUID();
        final ServerPlayer patient;
        final Quote quote;
        final long started;
        boolean acknowledged;
        int assigned;
        Request(ServerPlayer patient,Quote quote,long started){this.patient=patient;this.quote=quote;this.started=started;}
    }
    private static final Map<MinecraftServer,Map<UUID,Request>> ACTIVE=new WeakHashMap<>();
    private HunterRescueRequests(){}
    private static Map<UUID,Request> requests(MinecraftServer server){return ACTIVE.computeIfAbsent(server,s->new LinkedHashMap<>());}
    private static boolean eligible(ServerPlayer player){
        return player!=null&&player.getServer()!=null&&player.getServer().isSameThread()
                &&player.server.getPlayerList().getPlayer(player.getUUID())==player
                &&player.level()==player.server.overworld()&&player.level().dimension().equals(Level.OVERWORLD)
                &&player.isAlive()&&!player.isRemoved()
                &&!player.isSpectator()&&!TrainingService.active(player)&&!TournamentSuppression.limited(player);
    }
    private static boolean actualThreat(ServerPlayer player,Mob mob,Quote quote,boolean requireTarget){
        if(quote.caller()!=player||!eligible(player)||mob==null||mob instanceof HunterEntity||mob.getType().is(GuildGateHelper.PORTAL_TAG)
                ||mob.isRemoved()||!mob.isAlive()||mob.level()!=player.level()
                ||player.serverLevel().getEntity(mob.getUUID())!=mob||!player.serverLevel().hasChunkAt(mob.blockPosition())
                ||player.distanceToSqr(mob)>RANGE*RANGE||requireTarget&&mob.getTarget()!=player
                ||!mob.getPersistentData().hasUUID(NativeMonsterGateBridge.INCIDENT)
                ||mob.getPersistentData().getBoolean(NativeMonsterGateBridge.RESPONDER)
                ||!quote.threat().equals(mob.getUUID())
                ||!quote.incident().equals(mob.getPersistentData().getUUID(NativeMonsterGateBridge.INCIDENT)))return false;
        var saved=MonsterSocietyServer.existingData(player.server);
        var incident=saved==null?null:saved.state().disasters().incident(quote.incident()).orElse(null);
        return tracked(incident,quote.incident(),quote.threat(),quote.episode());
    }
    /** Only a physically witnessed, tracked escaped mob currently targeting the caller qualifies. */
    public static Quote quote(ServerPlayer player){
        if(!eligible(player))return null;
        var active=requests(player.server);
        if(active.containsKey(player.getUUID())||active.size()>=MAX_ACTIVE)return null;
        var countries=CountryServer.data(player.server);
        if(!countries.healthy()||countries.state().countryAt(player.getX(),player.getZ())<0)return null;
        var saved=MonsterSocietyServer.existingData(player.server);
        if(saved==null)return null;
        var ledger=saved.state().disasters();
        long today=MonsterSocietyServer.day(player.server);
        if(today<0)return null;
        return player.serverLevel().getEntitiesOfClass(Mob.class,player.getBoundingBox().inflate(RANGE),
                mob->mob.getTarget()==player&&mob.getPersistentData().hasUUID(NativeMonsterGateBridge.INCIDENT))
                .stream().sorted(Comparator.comparingDouble((Mob m)->m.distanceToSqr(player)).thenComparing(Mob::getUUID))
                .limit(32).map(m->{
                    var id=m.getPersistentData().getUUID(NativeMonsterGateBridge.INCIDENT);
                    var current=ledger.incident(id).orElse(null);
                    if(current==null || today<current.startedDay())return null;
                    var q=new Quote(id,m.getUUID(),current.civilEpisode(),player);
                    return actualThreat(player,m,q,true)&&!m.isInvisibleTo(player)&&PowerCombat.hasLoadedLineOfSight(player,m)?q:null;
                }).filter(Objects::nonNull).findFirst().orElse(null);
    }
    public static boolean request(ServerPlayer player,Quote expected){
        if(expected==null||expected.caller()!=player||!expected.equals(quote(player)))return false;
        long now=player.server.overworld().getGameTime();
        if(now<0||now>Long.MAX_VALUE-TIMEOUT)return false;
        var saved=MonsterSocietyServer.existingData(player.server);
        if(saved==null)return false;
        // Report a real witness; the native gate-break manager retains responsibility
        // for discovery, qualification, assignment, transport and combat.
        var ledger=saved.state().disasters();
        long today=MonsterSocietyServer.day(player.server);
        var current=ledger.incident(expected.incident()).orElse(null);
        if(!reportable(current,expected.incident(),expected.threat(),expected.episode(),today))return false;
        if(ledger.witness(expected.incident(),today)){ledger.refresh(saved.state(),today);saved.setDirty();}
        if(!current.detected())return false;
        var active=requests(player.server);
        if(active.size()>=MAX_ACTIVE||active.putIfAbsent(player.getUUID(),new Request(player,expected,now))!=null)
            return false;
        return true;
    }
    private static boolean current(Request r,MinecraftServer server) {
        if(r.patient.getServer()!=server || !eligible(r.patient)
                || !activeAt(r.started,server.overworld().getGameTime()))return false;
        var body=server.overworld().getEntity(r.quote.threat());
        return body instanceof Mob mob && actualThreat(r.patient,mob,r.quote,false);
    }
    public static Pending pending(ServerPlayer player){
        var active=ACTIVE.get(player.server);
        var request=active==null?null:active.get(player.getUUID());
        return request==null||request.patient!=player||!current(request,player.server)?null:new Pending(request.id,request.started,request.acknowledged,request.assigned);
    }
    public static boolean cancel(ServerPlayer player,UUID expected){
        var active=ACTIVE.get(player.server);
        var r=active==null?null:active.get(player.getUUID());
        return r!=null&&r.patient==player&&r.id.equals(expected)&&active.remove(player.getUUID(),r);
    }
    private static Mob priority(ServerLevel level,UUID incident,List<Mob> threats){
        var active=ACTIVE.get(level.getServer());
        if(active==null||active.isEmpty()||threats.isEmpty())return null;
        // Oldest accepted request first. Preserve the original native roster and
        // all other threats; the hint never moves an existing travel reservation.
        for(var request:active.values()){
            if(!incident.equals(request.quote.incident())||!activeAt(request.started,level.getGameTime()))continue;
            for(var threat:threats)if(actualThreat(request.patient,threat,request.quote,true))return threat;
        }
        return null;
    }
    static BlockPos preferredOrigin(ServerLevel level,UUID incident,Mob ordinary,List<Mob> threats){
        if(ordinary==null)return null;
        var preferred=priority(level,incident,threats);
        if(preferred==null||preferred.blockPosition().distSqr(ordinary.blockPosition())>32*32)return null;
        var saved=CountryServer.data(level.getServer());
        if(!saved.healthy())return null;
        var geography=saved.state();
        int country=geography.countryAt(ordinary.getX(),ordinary.getZ());
        return country>=0&&country==geography.countryAt(preferred.getX(),preferred.getZ())?preferred.blockPosition():null;
    }
    public static List<Mob> prioritizeCombat(ServerLevel level,UUID incident,List<Mob> original){
        var preferred=priority(level,incident,original);
        if(preferred==null||original.isEmpty()||original.getFirst()==preferred)return original;
        var reordered=new ArrayList<>(original);reordered.remove(preferred);reordered.addFirst(preferred);
        return List.copyOf(reordered);
    }
    /** Capture only the requests already present when this native response starts. */
    static Set<UUID> observing(MinecraftServer server,UUID incident) {
        var active=ACTIVE.get(server);
        if(active==null||active.isEmpty())return Set.of();
        var ids=new java.util.HashSet<UUID>();
        for(var r:active.values())
            if(r.quote.incident().equals(incident)&&current(r,server))ids.add(r.id);
        return Set.copyOf(ids);
    }
    /** No credit for a cancelled, replaced, expired or different episode during the chooser. */
    static void nativeObserved(MinecraftServer server,NativeMonsterIncident incident,Set<UUID> observed){
        var active=ACTIVE.get(server);if(active==null||observed.isEmpty()||incident.hg$monsterResolved())return;
        for(var request:active.values()){
            if(!observed.contains(request.id)||!request.quote.incident().equals(incident.hg$monsterId())
                    ||!current(request,server))continue;
            request.acknowledged=true;
            request.assigned=Math.clamp((int)incident.hg$monsterResponders().stream().filter(Objects::nonNull).distinct().count(),0,
                    NativeMonsterGateBridge.COALITION_LIMIT);
        }
    }
    static void tick(MinecraftServer server){
        var active=ACTIVE.get(server);if(active==null||active.isEmpty()||server.overworld().getGameTime()%20!=0)return;
        long now=server.overworld().getGameTime();
        var iterator=active.values().iterator();
        while(iterator.hasNext()){
            var r=iterator.next();var player=r.patient;
            if(!eligible(player)||server.getPlayerList().getPlayer(player.getUUID())!=player){iterator.remove();continue;}
            var saved=MonsterSocietyServer.existingData(server);
            var incident=saved==null?null:saved.state().disasters().incident(r.quote.incident()).orElse(null);
            String ended=null;
            if(incident!=null&&incident.nativeResolved())ended="The native incident has been cleared.";
            else if(incident==null||!activeAt(r.started,now)||incident.civilEpisode()!=r.quote.episode())ended="The assistance request expired or the response record is unavailable.";
            else{
                var threat=server.overworld().getEntity(r.quote.threat());
                if(!(threat instanceof Mob mob)||!actualThreat(player,mob,r.quote,false))
                    ended="The reported local threat is no longer in range; the original incident may remain active.";
            }
            if(ended!=null){iterator.remove();player.sendSystemMessage(Component.literal("Hunter SOS · "+ended));}
        }
    }
    static void stopped(MinecraftServer server){ACTIVE.remove(server);}
}
