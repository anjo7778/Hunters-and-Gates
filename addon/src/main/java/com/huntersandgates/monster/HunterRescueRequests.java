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
    public record Quote(UUID incident,UUID threat) {
        public Quote {Objects.requireNonNull(incident);Objects.requireNonNull(threat);}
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
                &&player.level().dimension().equals(Level.OVERWORLD)&&player.isAlive()&&!player.isRemoved()
                &&!player.isSpectator()&&!TrainingService.active(player)&&!TournamentSuppression.limited(player);
    }
    private static boolean actualThreat(ServerPlayer player,Mob mob,Quote quote,boolean requireTarget){
        if(!eligible(player)||mob==null||mob instanceof HunterEntity||mob.getType().is(GuildGateHelper.PORTAL_TAG)
                ||mob.isRemoved()||!mob.isAlive()||mob.level()!=player.level()
                ||player.serverLevel().getEntity(mob.getUUID())!=mob||!player.serverLevel().hasChunkAt(mob.blockPosition())
                ||player.distanceToSqr(mob)>RANGE*RANGE||requireTarget&&mob.getTarget()!=player
                ||!mob.getPersistentData().hasUUID(NativeMonsterGateBridge.INCIDENT)
                ||mob.getPersistentData().getBoolean(NativeMonsterGateBridge.RESPONDER)
                ||!quote.threat().equals(mob.getUUID())
                ||!quote.incident().equals(mob.getPersistentData().getUUID(NativeMonsterGateBridge.INCIDENT)))return false;
        var saved=MonsterSocietyServer.existingData(player.server);
        var incident=saved==null?null:saved.state().disasters().incident(quote.incident()).orElse(null);
        return incident!=null&&!incident.nativeResolved()&&incident.members().stream().anyMatch(m->
                m.id().equals(quote.threat())&&m.status()==MonsterDisasters.MemberStatus.TRACKED);
    }
    /** Only a physically witnessed, tracked escaped mob currently targeting the caller qualifies. */
    public static Quote quote(ServerPlayer player){
        if(!eligible(player))return null;
        var active=requests(player.server);
        if(active.containsKey(player.getUUID())||active.size()>=MAX_ACTIVE)return null;
        var countries=CountryServer.data(player.server);
        if(!countries.healthy()||countries.state().countryAt(player.getX(),player.getZ())<0)return null;
        return player.serverLevel().getEntitiesOfClass(Mob.class,player.getBoundingBox().inflate(RANGE),
                mob->mob.getTarget()==player&&mob.getPersistentData().hasUUID(NativeMonsterGateBridge.INCIDENT))
                .stream().sorted(Comparator.comparingDouble((Mob m)->m.distanceToSqr(player)).thenComparing(Mob::getUUID))
                .limit(32).map(m->{
                    var q=new Quote(m.getPersistentData().getUUID(NativeMonsterGateBridge.INCIDENT),m.getUUID());
                    return actualThreat(player,m,q,true)&&!m.isInvisibleTo(player)&&PowerCombat.hasLoadedLineOfSight(player,m)?q:null;
                }).filter(Objects::nonNull).findFirst().orElse(null);
    }
    public static boolean request(ServerPlayer player,Quote expected){
        if(expected==null||!expected.equals(quote(player)))return false;
        long now=player.server.overworld().getGameTime();
        if(now<0||now>Long.MAX_VALUE-TIMEOUT)return false;
        var saved=MonsterSocietyServer.existingData(player.server);
        if(saved==null)return false;
        // Report a real witness; the native gate-break manager retains responsibility
        // for discovery, qualification, assignment, transport and combat.
        var ledger=saved.state().disasters();
        long day=MonsterSocietyServer.outcomeDay(player.server,saved,expected.incident());
        if(ledger.witness(expected.incident(),day)){ledger.refresh(saved.state(),day);saved.setDirty();}
        requests(player.server).put(player.getUUID(),new Request(player,expected,now));
        return true;
    }
    public static Pending pending(ServerPlayer player){
        var active=ACTIVE.get(player.server);
        var request=active==null?null:active.get(player.getUUID());
        return request==null||request.patient!=player?null:new Pending(request.id,request.started,request.acknowledged,request.assigned);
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
            if(!incident.equals(request.quote.incident()))continue;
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
    /** Invoked only after the actual native response chooser returns. */
    static void nativeObserved(MinecraftServer server,NativeMonsterIncident incident){
        var active=ACTIVE.get(server);if(active==null)return;
        for(var request:active.values()){
            if(!request.quote.incident().equals(incident.hg$monsterId()))continue;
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
            else if(incident==null||now<r.started||now-r.started>=TIMEOUT)ended="The assistance request expired or the response record is unavailable.";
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
