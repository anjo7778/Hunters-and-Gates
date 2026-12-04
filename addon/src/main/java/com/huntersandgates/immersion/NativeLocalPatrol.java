package com.huntersandgates.immersion;

import com.huntersandgates.country.CountryModel.City;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.ui.CityInstitutionService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.monster.GateEmergencyAdvisory;
import com.huntersandgates.monster.MonsterSocietyServer;
import com.huntersandgates.monster.MonsterCivilDefense;
import com.huntersandgates.monster.MonsterTerrain;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.tournament.TournamentService;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.solocraft.entity.HunterEntity;

/** Native local patrol and noncombat emergency assembly. No spawn, teleport, combat dispatch or chunk tickets. */
public final class NativeLocalPatrol {
    private record Context(HunterSocietySavedData data,SocietyServicesState services,
                           UUID id,int country,CountryState countries,City city,
                           InfrastructurePlan.Facility workplace,List<GateEmergencyAdvisory.Report> reports) {
        String workplaceId(){return workplace==null?"":workplace.id();}
    }
    private static final class Route {
        final UUID id;
        final int country,city;
        final String workplace;
        final BlockPos anchor;
        final List<EmergencyStagingPolicy.Site> hazards;
        boolean staged;
        int cursor;
        long next;
        Path ownedPath;
        BlockPos goal;
        double startX,startZ;
        long started;
        Route(Context c,HunterEntity body) {
            id=c.id();country=c.country();city=c.city().id();workplace=c.workplaceId();anchor=body.blockPosition();
            hazards=nearbyReportedSites(c.reports(),anchor);
            cursor=Math.floorMod(id.hashCode(),8);
        }
        boolean emergency(){return !hazards.isEmpty();}
    }
    private static final class Budget {
        long tick=Long.MIN_VALUE;
        int used;
        boolean take(long now) {
            if(tick!=now){tick=now;used=0;}
            if(used>=LocalPatrolPolicy.STARTS_PER_TICK)return false;
            used++;return true;
        }
    }
    private static final Map<HunterEntity,Route> ROUTES=new WeakHashMap<>();
    private static final Map<MinecraftServer,Budget> BUDGETS=new WeakHashMap<>();
    private NativeLocalPatrol() {}

    public static boolean publicPatroller(SocietyServicesState services,UUID id) {
        if(ProfessionDutyService.publicDuty(services,id)!=ProfessionDutyService.Duty.SECURITY_ADVISORY)return false;
        var life=services.life().person(id);
        if(life==null||life.canonical())return false;
        return life.career()==LifeState.Career.POLICE_OFFICER||life.career()==LifeState.Career.SOLDIER
                ||life.career()==LifeState.Career.ASSOCIATION
                    &&services.civic().publicStaffDepartment(id)==CivicState.Department.EMERGENCY_RESPONSE;
    }

    private static boolean inCity(City city,BlockPos pos) {
        return Math.abs((long)pos.getX()-city.x())<=city.radius()
                &&Math.abs((long)pos.getZ()-city.z())<=city.radius();
    }
    private static Context context(HunterEntity body,ServerLevel level) {
        if(!level.dimension().equals(Level.OVERWORLD)||!body.isAlive()||body.isRemoved()
                ||body.isNoAi()||body.isPassenger()||body.isInWater()||body.isOnFire()
                ||body.getLastDamageSource()!=null||body.getTarget()!=null
                ||!HunterPresenceManager.isSocietyCombatant(body))return null;
        var server=level.getServer();
        var data=HunterSocietySavedData.get(server.overworld());
        var profile=HunterPresenceManager.profileFor(data,body);
        var services=ProfessionDutyService.existingServices(data);
        if(profile==null||profile.canonical||!publicPatroller(services,profile.hunterId))return null;
        int country=services.civic().registration(profile.hunterId).country();
        if(ProfessionDutyService.availableBody(server,data,profile,country)!=body
                ||CommerceService.securityReserved(profile.hunterId))return null;
        var saved=CountryServer.data(server);
        if(!saved.healthy()||country<0||country>=saved.state().config().countryCount())return null;
        var countries=saved.state();
        long cycle=Math.max(0,data.getSimulationCycle());
        if(services.civic().crimeIntensity()>0&&services.civic().wanted(profile.hunterId,country,countries,cycle))
            return null;
        // The original city core and Phase 4's physically reserved annexes
        // share the same city identity. Never fight native transport navigation.
        var cityState=services.cityLife();
        var journey=cityState.hunterJourney(profile.hunterId);
        if(journey!=null&&!journey.terminal())return null;
        City city=countries.country(country).cities().stream().filter(s->inCity(s,body.blockPosition()))
                .findFirst().orElse(null);
        InfrastructurePlan.Facility workplace=null;
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(plan!=null){
            var candidate=CityInstitutionService.workplace(plan,profile.hunterId,country,
                    services.life().person(profile.hunterId).career().name()).orElse(null);
            if(candidate!=null&&InfrastructureServer.isReady(level,candidate.id())
                    &&candidate.footprint().contains(body.getBlockX(),body.getBlockZ())){
                var property=cityState.property(candidate.id());
                if(property!=null&&property.owner().kind()==CityLifeState.OwnerKind.PUBLIC&&property.renter()==null){
                    workplace=candidate;
                    int cityId=candidate.cityId();
                    city=countries.country(country).cities().stream().filter(site->site.id()==cityId).findFirst().orElse(null);
                }
            }
        }
        if(city==null)return null;
        var monsters=MonsterSocietyServer.existingData(server);
        List<GateEmergencyAdvisory.Report> reports=List.of();
        if(monsters!=null){
            var snapshot=MonsterCivilDefense.currentPublicReports(server);
            // During initialization or an unavailable advisory tick, do not
            // mistake a missing public snapshot for a confirmed all-clear.
            if(snapshot.isEmpty())return null;
            reports=snapshot.get();
        }
        return new Context(data,services,profile.hunterId,country,countries,city,workplace,reports);
    }

    /** Only the public witnessed footprint, with a margin covering local route motion. */
    private static List<EmergencyStagingPolicy.Site> nearbyReportedSites(
            List<GateEmergencyAdvisory.Report> reports,BlockPos anchor) {
        double radius=GateEmergencyAdvisory.RADIUS+2*LocalPatrolPolicy.RADIUS;
        return reports.stream().flatMap(report->report.observedAreas().stream())
                .filter(site->{
                    double dx=anchor.getX()+.5-site.x(),dz=anchor.getZ()+.5-site.z();
                    return dx*dx+dz*dz<=radius*radius;
                }).map(site->new EmergencyStagingPolicy.Site(site.x(),site.z()))
                .distinct().sorted(Comparator.comparingInt(EmergencyStagingPolicy.Site::x)
                        .thenComparingInt(EmergencyStagingPolicy.Site::z)).toList();
    }

    private static boolean atStage(HunterEntity body,Route route) {
        return route!=null&&route.staged&&route.goal!=null
                &&body.getNavigation().isDone()
                &&body.distanceToSqr(route.goal.getX()+.5,route.goal.getY(),route.goal.getZ()+.5)<=2.25;
    }

    /** Nearby duty interaction may describe an actual reached assembly point, never a certified shelter. */
    public static boolean assembled(HunterEntity body) {
        if(!(body.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return false;
        Route route=ROUTES.get(body);
        if(!atStage(body,route)||!route.emergency())return false;
        Context c=context(body,level);
        return c!=null&&route.id.equals(c.id())&&route.country==c.country()
                &&route.city==c.city().id()&&route.workplace.equals(c.workplaceId())
                &&route.hazards.equals(nearbyReportedSites(c.reports(),route.anchor))
                &&safe(c,route,level,body,route.goal);
    }

    /** Stop only the path this adapter actually owns, never a replacement native path. */
    private static void release(HunterEntity body,Route route) {
        if(route!=null&&route.ownedPath!=null&&body.getNavigation().getPath()==route.ownedPath)
            body.getNavigation().stop();
        ROUTES.remove(body);
    }
    private static boolean local(Context c,Route route,BlockPos pos) {
        return LocalPatrolPolicy.within(pos.getX()+.5,pos.getY(),pos.getZ()+.5,
                    route.anchor.getX(),route.anchor.getY(),route.anchor.getZ())
                &&(c.workplace()==null?inCity(c.city(),pos):c.workplace().footprint().contains(pos.getX(),pos.getZ()))
                &&c.countries().countryAt(pos.getX()+.5,pos.getZ()+.5)==c.country();
    }
    private static boolean safe(Context c,Route route,ServerLevel level,HunterEntity body,BlockPos pos) {
        if(!local(c,route,pos)||pos.getY()<=level.getMinBuildHeight()||pos.getY()+2>=level.getMaxBuildHeight()
                ||!level.getWorldBorder().isWithinBounds(pos)||!MonsterTerrain.loadedArea(level,pos,1)
                ||TournamentService.protectedBlock(level,pos))return false;
        var floor=level.getBlockState(pos.below());
        if(!floor.isFaceSturdy(level,pos.below(),Direction.UP)
                ||floor.is(Blocks.MAGMA_BLOCK)||floor.is(Blocks.CACTUS)||floor.is(Blocks.POWDER_SNOW)
                ||floor.is(Blocks.CAMPFIRE)||floor.is(Blocks.SOUL_CAMPFIRE))return false;
        if(!level.getBlockState(pos).isAir()||!level.getBlockState(pos.above()).isAir()
                ||!level.getFluidState(pos).isEmpty()||!level.getFluidState(pos.above()).isEmpty())return false;
        AABB moved=body.getBoundingBox().move(pos.getX()+.5-body.getX(),pos.getY()-body.getY(),pos.getZ()+.5-body.getZ());
        return PowerCombat.isLoadedAndUnobstructed(level,body,moved)
                &&!TournamentService.protectedArea(level,moved);
    }
    private static boolean safePath(Context c,Route route,ServerLevel level,HunterEntity body,Path path) {
        if(path==null||!path.canReach()||path.getNodeCount()==0||path.getNodeCount()>LocalPatrolPolicy.MAX_PATH_NODES)
            return false;
        double fromX=body.getX(),fromZ=body.getZ();
        for(int i=Math.max(0,path.getNextNodeIndex());i<path.getNodeCount();i++){
            BlockPos node=path.getNodePos(i);
            if(!safe(c,route,level,body,node))return false;
            double toX=node.getX()+.5,toZ=node.getZ()+.5;
            if(route.emergency()&&!EmergencyStagingPolicy.segmentAllowed(route.startX,route.startZ,
                    fromX,fromZ,toX,toZ,route.hazards))return false;
            fromX=toX;fromZ=toZ;
        }
        return true;
    }

    static void tick(HunterEntity body,ServerLevel level) {
        if(!level.getServer().isSameThread())return;
        Route route=ROUTES.get(body);
        Context c=context(body,level);
        if(c==null){release(body,route);return;}
        long now=level.getGameTime();
        if(route!=null&&(!route.id.equals(c.id())||route.country!=c.country()||route.city!=c.city().id()
                ||!route.workplace.equals(c.workplaceId())||!local(c,route,body.blockPosition())
                ||!route.hazards.equals(nearbyReportedSites(c.reports(),route.anchor)))){
            release(body,route);route=null;
        }
        if(route==null){route=new Route(c,body);ROUTES.put(body,route);}
        var navigation=body.getNavigation();
        // Once physically assembled, do not wander toward danger or issue a
        // second path just for work credit. Native movement remains in control.
        if(route.staged){
            if(atStage(body,route)&&safe(c,route,level,body,route.goal))return;
            route.staged=false;
            route.next=now+LocalPatrolPolicy.REST_TICKS;
        }
        if(route.ownedPath!=null){
            if(navigation.getPath()!=route.ownedPath){
                // Native navigation took over. Do not stop or credit that path.
                route.ownedPath=null;route.next=now+LocalPatrolPolicy.REST_TICKS;return;
            }
            if(navigation.isDone()){
                if(LocalPatrolPolicy.completed(route.startX,route.startZ,body.getX(),body.getY(),body.getZ(),
                        route.goal.getX(),route.goal.getY(),route.goal.getZ(),true)
                        &&(!route.emergency()||EmergencyStagingPolicy.improves(route.startX,route.startZ,
                                body.getX(),body.getZ(),route.hazards))
                        &&safe(c,route,level,body,route.goal)){
                    route.staged=route.emergency();
                    long cycle=Math.max(0,c.data().getSimulationCycle());
                    if(c.services().life().recordProfessionalWork(c.id(),cycle))c.data().setDirty();
                }
                route.ownedPath=null;route.next=now+LocalPatrolPolicy.REST_TICKS;return;
            }
            if(LocalPatrolPolicy.expired(route.started,now)||!safePath(c,route,level,body,route.ownedPath)){
                navigation.stop();route.ownedPath=null;route.next=now+LocalPatrolPolicy.REST_TICKS;
            }
            return;
        }
        if(now<route.next||!navigation.isDone()||!body.onGround())return;
        // Prefer interacting/native movement to a new walking assignment.
        if(level.players().stream().anyMatch(p->p.isAlive()&&!p.isSpectator()&&body.distanceToSqr(p)<=9))return;
        route.next=now+LocalPatrolPolicy.REST_TICKS;
        // Vanilla navigation uses a follow-range-based search region. Decline
        // expensive/unloaded searches; do not change the native attribute.
        double follow=body.getAttributeValue(Attributes.FOLLOW_RANGE);
        if(!Double.isFinite(follow)||follow<=0||follow>48
                ||!MonsterTerrain.loadedArea(level,body.blockPosition(),(int)Math.ceil(follow)+16)
                ||!BUDGETS.computeIfAbsent(level.getServer(),ignored->new Budget()).take(now))return;
        var offset=LocalPatrolPolicy.waypoint(route.cursor++);
        route.startX=body.getX();route.startZ=body.getZ();
        BlockPos goal=null;
        for(int dy:new int[]{0,1,-1}){
            var candidate=route.anchor.offset(offset.x(),dy,offset.z());
            if(body.distanceToSqr(candidate.getX()+.5,candidate.getY(),candidate.getZ()+.5)>=16
                    &&(!route.emergency()||EmergencyStagingPolicy.improves(route.startX,route.startZ,
                            candidate.getX()+.5,candidate.getZ()+.5,route.hazards))
                    &&safe(c,route,level,body,candidate)){goal=candidate;break;}
        }
        if(goal==null)return;
        Path path=navigation.createPath(goal,0);
        if(!safePath(c,route,level,body,path)||!navigation.moveTo(path,.8))return;
        // Record the accepted path by identity. No assumptions about a replaced
        // navigation path, and no work credit just for issuing a command.
        if(navigation.getPath()!=path)return;
        route.ownedPath=path;route.goal=goal;route.started=now;
    }
    static void stopped(MinecraftServer server){
        ROUTES.keySet().removeIf(body->body.getServer()==server);
        BUDGETS.remove(server);
    }
}
