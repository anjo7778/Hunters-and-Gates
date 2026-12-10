package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.CityLifeState.HunterJourney;
import com.huntersandgates.citylife.CityLifeState.JourneyKind;
import com.huntersandgates.citylife.CityLifeState.JourneyStage;
import com.huntersandgates.citylife.CityLifeState.Position;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.mixin.CityHunterPresenceInvoker;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.gate.GateEntryManager;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.solocraft.entity.HunterEntity;

/** Bounded travel attachments to native gate assignments. Native operations, identities and gold remain authoritative. */
public final class HunterCityTravel {
    private static final String RAID_WALKING="huntersgates:raid_travel";
    private static final String RAID_DURATION="huntersgates:raid_duration";
    private static final ThreadLocal<UUID> SPAWNING=new ThreadLocal<>();
    /** Actual Path objects only, for the existing ten-tick precise-work cadence.
     * Per-level weak body identities; at most the original64 civilian views.
     * This neither advances a Path nor owns any position or durable journey. */
    static final int ENDPOINT_HANDOFF_TICKS=10;
    static record EndpointPath(net.minecraft.world.level.pathfinder.Path path,BlockPos target,long tick){
        EndpointPath{
            if(!exactEndpoint(path,target)||path.isDone())throw new IllegalArgumentException("Require a genuine unfinished exact native endpoint path");
            target=target.immutable();
        }
        boolean completed(BlockPos requested,long now){
            long elapsed=now-tick;
            return target.equals(requested)&&now>tick&&elapsed>0&&elapsed<=ENDPOINT_HANDOFF_TICKS
                    &&exactEndpoint(path,requested)&&path.isDone();
        }
    }
    private static final java.util.Map<ServerLevel,java.util.WeakHashMap<net.minecraft.world.entity.Mob,EndpointPath>> ENDPOINT_PATHS=new java.util.WeakHashMap<>();
    private static boolean exactEndpoint(net.minecraft.world.level.pathfinder.Path path,BlockPos target){
        return path!=null&&path.canReach()&&path.getTarget().equals(target)&&path.getEndNode()!=null&&path.getEndNode().asBlockPos().equals(target);
    }
    private static void forgetEndpoint(ServerLevel level,net.minecraft.world.entity.Mob actor){
        var paths=ENDPOINT_PATHS.get(level);if(paths!=null)paths.remove(actor);
    }
    static void stopped(MinecraftServer server){ENDPOINT_PATHS.keySet().removeIf(level->level.getServer()==server);}

    private HunterCityTravel() {}

    /** Null preserves native behavior in worlds without modern infrastructure; false means actually travelling. */
    public static Boolean request(MinecraftServer server, SocietyHunterProfile profile, UUID operation,
                                  BlockPos target, JourneyKind kind) {
        ServerLevel level=server.overworld();
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(plan==null||profile==null||operation==null||target==null||Math.abs((long)target.getX())>2_000_000
                ||Math.abs((long)target.getZ())>2_000_000||target.getY()<-64||target.getY()>319)return null;
        CityLifeState state=CityLifeService.state(server);
        if(state==null||!state.bind(plan.fingerprint()))return false;
        HunterJourney old=state.hunterJourney(profile.hunterId);
        if(old!=null&&old.operation.equals(operation)&&old.kind==kind){
            if(old.stage==JourneyStage.CANCELLED)return false;
            if(old.stage==JourneyStage.ARRIVED)return true;
            advanceOne(level,SocietyServices.nativeData(server),state,old,CityLifeService.cycle(server));
            return old.stage==JourneyStage.ARRIVED;
        }
        if(old!=null&&!old.terminal())return false;
        if(profile.status!=HunterLifeStatus.ACTIVE)return false;
        if(state.hunterJourneys.size()>=512&&!state.hunterJourneys.containsKey(profile.hunterId)){
            var removable=state.hunterJourneys.values().stream().filter(HunterJourney::terminal)
                    .min(Comparator.comparingLong(j->j.changedCycle)).orElse(null);
            if(removable==null)return false;state.hunterJourneys.remove(removable.hunter);
        }
        HunterEntity view=view(level,profile,old);
        Vec3 position=view!=null?view.position():profile.presenceAnchored?new Vec3(profile.presenceX,profile.presenceY,profile.presenceZ):null;
        var countries=CountryServer.data(server).state();
        var citizen=countries==null?null:countries.citizen(profile.hunterId);
        InfrastructurePlan.Facility origin;
        if(position!=null)origin=nearest(plan,position);
        else if(citizen!=null)origin=plan.facilities().stream().filter(f->f.countryId()==citizen.residence()&&f.cityId()==citizen.city())
                .min(Comparator.comparingInt((InfrastructurePlan.Facility f)->f.kind().name().equals("GUILD_HQ")?0:f.kind().name().equals("ASSOCIATION")?1:2)
                        .thenComparing(InfrastructurePlan.Facility::id)).orElse(null);
        else return false; // No invented origin for an unknown native citizen.
        var destination=nearest(plan,Vec3.atBottomCenterOf(target));
        if(origin==null||destination==null)return false;
        CityVehicleDemand.considerHunter(server,profile,origin);
        long cycle=CityLifeService.cycle(server);
        HunterJourney journey=new HunterJourney(profile.hunterId,operation,kind,origin.id(),destination.id(),
                new Position(target.getX(),target.getY(),target.getZ()),cycle);
        journey.view=view==null?profile.presenceEntityId:view.getUUID();journey.previousGroup=profile.presenceGroupId;
        journey.previousNoAi=view!=null&&view.isNoAi();
        if(position==null){position=Vec3.atBottomCenterOf(origin.entrance());anchor(profile,position,journey.previousGroup,level.getGameTime());}
        journey.walkDueCycle=plus(TransportService.clock(server),walkSeconds(position,Vec3.atBottomCenterOf(origin.entrance())));
        if(origin.id().equals(destination.id())){
            journey.stage=JourneyStage.LAST_MILE;
            journey.walkDueCycle=plus(TransportService.clock(server),walkSeconds(position,Vec3.atBottomCenterOf(target)));
        }
        state.hunterJourneys.put(profile.hunterId,journey);profile.operationalState=HunterOperationalState.TRAVELING_TO_GATE;
        state.changed();SocietyServices.changed(server);
        advanceOne(level,SocietyServices.nativeData(server),state,journey,cycle);
        return journey.stage==JourneyStage.ARRIVED;
    }

    public static void advance(MinecraftServer server,HunterSocietySavedData nativeData,CityLifeState state,long cycle,int budget){
        List<HunterJourney> journeys=new ArrayList<>(state.hunterJourneys.values());
        for(int i=0;i<Math.min(Math.clamp(budget,1,16),journeys.size());i++){
            if(state.hunterCursor>=journeys.size())state.hunterCursor=0;
            HunterJourney journey=journeys.get(state.hunterCursor++);
            if(!journey.terminal())advanceOne(server.overworld(),nativeData,state,journey,cycle);
        }
    }
    /** A loaded native body walks on entity ticks; distant progress still belongs to the Society cycle. */
    public static void tickPhysical(HunterEntity hunter){
        if(!(hunter.level() instanceof ServerLevel level)||hunter.tickCount%10!=0||hunter.isRemoved())return;
        var nativeData=SocietyServices.nativeData(level.getServer());
        var profile=HunterPresenceManager.profileFor(nativeData,hunter);
        var state=CityLifeService.state(level.getServer());
        var journey=profile==null||state==null?null:state.hunterJourney(profile.hunterId);
        if(journey==null||journey.terminal()||view(level,profile,journey)!=hunter)return;
        advanceOne(level,nativeData,state,journey,CityLifeService.cycle(level.getServer()));
    }
    private static void advanceOne(ServerLevel level,HunterSocietySavedData nativeData,CityLifeState state,HunterJourney j,long cycle){
        SocietyHunterProfile p=nativeData.getHunterProfile(j.hunter);
        if(p==null||p.status!=HunterLifeStatus.ACTIVE||!operationActive(level,p,j,state)){
            cancel(level,state,j,cycle);return;
        }
        // Native guild reconciliation can refresh RAIDING from its committed roster status.
        if(j.kind==JourneyKind.GUILD_GATE)p.operationalState=HunterOperationalState.TRAVELING_TO_GATE;
        if(j.stage==JourneyStage.TRAVELLING){
            var transport=TransportService.state(level.getServer());var trip=transport==null?null:transport.trip(j.trip);
            if(trip!=null&&(trip.actor().kind()!=TransportState.ActorKind.HUNTER||!trip.actor().id().equals(j.hunter)
                    ||!trip.origin().equals(j.origin)||!trip.destination().equals(j.destination)
                    ||trip.purpose()!=(j.kind==JourneyKind.EMERGENCY?TransportState.Purpose.EMERGENCY:TransportState.Purpose.GATE))){
                // A malformed attachment cannot consume somebody else's arrival or refund.
                j.stage=JourneyStage.CANCELLED;j.changedCycle=cycle;state.changed();return;
            }
            if(trip==null||trip.status()==TransportState.Status.CANCELLED){
                j.trip=null;j.stage=JourneyStage.WAITING;j.nextAttemptTick=plus(level.getGameTime(),200);state.changed();return;
            }
            if(trip.status()!=TransportState.Status.ARRIVED){
                var route=transport.route(trip.currentRoute());
                if(route!=null&&route.mode()==TransportState.Mode.WALK&&!trip.materialized()){
                    var destination=InfrastructureServer.facility(level,route.destination()).orElse(null);
                    HunterEntity body=view(level,p,j);
                    Vec3 current=body==null?new Vec3(p.presenceX,p.presenceY,p.presenceZ):body.position();
                    if(body==null){var transfer=CityGrowthRoadTransfer.unobservedOrigin(level,transport,trip);if(transfer!=null)current=transfer;}
                    if(body==null&&trip.elapsed()>0)current=TransportService.currentRoadPosition(level.getServer(),trip.id()).orElse(current);
                    if(body==null&&nearPlayer(level,current,96))body=spawn(level,p,j,current);
                    if(body!=null&&!body.isPassenger()&&destination!=null&&InfrastructureServer.isReady(level,destination.id())
                            &&TransportService.clock(level.getServer())>=trip.departureCycle()){
                        body.setNoAi(false);body.setTarget(null);
                        Vec3 waypoint=CityWalking.waypoint(level,body,trip,Vec3.atBottomCenterOf(destination.entrance()));
                        if(body.distanceToSqr(Vec3.atBottomCenterOf(destination.entrance()))<=16){
                            body.getNavigation().stop();TransportService.completeWalk(level.getServer(),trip.actor(),trip.id());
                        }else navigate(level,body,waypoint);
                        CityHunterPresenceInvoker.hg$save(p,body,level.getGameTime());SocietyServices.changed(level.getServer());
                    }
                }
                return;
            }
            var destination=InfrastructureServer.facility(level,j.destination).orElse(null);if(destination==null)return;
            HunterEntity view=view(level,p,j);
            if(view==null)anchor(p,Vec3.atBottomCenterOf(destination.entrance()),j.previousGroup,level.getGameTime());
            Vec3 start=view==null?Vec3.atBottomCenterOf(destination.entrance()):view.position();
            j.stage=JourneyStage.LAST_MILE;j.walkDueCycle=plus(TransportService.clock(level.getServer()),walkSeconds(start,target(j)));j.changedCycle=cycle;state.changed();
        }
        if(j.stage==JourneyStage.FIRST_MILE){
            var origin=InfrastructureServer.facility(level,j.origin).orElse(null);if(origin==null)return;
            if(!walk(level,p,j,Vec3.atBottomCenterOf(origin.entrance()),cycle))return;
            j.stage=JourneyStage.WAITING;j.changedCycle=cycle;state.changed();
        }
        if(j.stage==JourneyStage.WAITING){
            if(level.getGameTime()<j.nextAttemptTick)return;
            j.nextAttemptTick=plus(level.getGameTime(),200);
            var ticket=TransportService.requestTrip(level.getServer(),p.hunterId,TransportState.ActorKind.HUNTER,j.origin,j.destination,
                    j.kind==JourneyKind.EMERGENCY?TransportState.Purpose.EMERGENCY:TransportState.Purpose.GATE,Math.max(0,p.marketGold));
            if(ticket.ok()){j.trip=ticket.tripId();j.stage=JourneyStage.TRAVELLING;j.changedCycle=cycle;}
            state.changed();return;
        }
        if(j.stage==JourneyStage.LAST_MILE&&walk(level,p,j,target(j),cycle)){
            j.stage=JourneyStage.ARRIVED;j.changedCycle=cycle;
            p.presenceGroupId=j.operation;p.presenceAmbient=false;p.presenceExpiresTick=0;
            HunterEntity view=view(level,p,j);if(view!=null){view.setNoAi(j.previousNoAi);view.getNavigation().stop();HunterPresenceManager.syncIdentity(p,view,level.getGameTime());}
            state.changed();SocietyServices.changed(level.getServer());
        }
    }
    static boolean operationActive(ServerLevel level,SocietyHunterProfile profile,HunterJourney j,CityLifeState state){
        if(j.kind==JourneyKind.INDEPENDENT_GATE)return j.operation.equals(profile.independentActivityGroupId)
                &&(profile.operationalState==HunterOperationalState.TRAVELING_TO_GATE||profile.operationalState==HunterOperationalState.TRAVELING);
        if(j.kind==JourneyKind.EMERGENCY){var incident=state.incident(j.operation);return incident==null||!incident.nativeResolved;}
        var guild=profile.slrGuildId==null?null:net.solocraft.guild.GuildSavedData.get(level).getGuild(profile.slrGuildId);
        var member=guild==null?null:guild.getHunter(profile.hunterId);
        if(member==null||!"hs_gate_raid".equalsIgnoreCase(member.status))return false;
        Entity gate=level.getEntity(j.operation);
        return gate==null||gate.getPersistentData().getBoolean("hs_live_npc_raid")&&GateEntryManager.occupiedHunterIds(gate).contains(j.hunter);
    }
    private static void cancel(ServerLevel level,CityLifeState state,HunterJourney j,long cycle){
        if(j.trip!=null){var transport=TransportService.state(level.getServer());var trip=transport==null?null:transport.trip(j.trip);
            if(trip!=null&&!trip.terminal()&&trip.materialized())return;
            if(trip!=null&&!trip.terminal())TransportService.cancelTrip(level.getServer(),j.hunter,j.trip);
        }
        var p=SocietyServices.nativeData(level.getServer()).getHunterProfile(j.hunter);HunterEntity view=p==null?null:view(level,p,j);
        if(view!=null){view.setNoAi(j.previousNoAi);view.getNavigation().stop();}
        j.stage=JourneyStage.CANCELLED;j.changedCycle=cycle;state.changed();
    }
    private static boolean walk(ServerLevel level,SocietyHunterProfile profile,HunterJourney j,Vec3 destination,long cycle){
        HunterEntity hunter=view(level,profile,j);
        Vec3 current=hunter==null?new Vec3(profile.presenceX,profile.presenceY,profile.presenceZ):hunter.position();
        if(hunter==null&&nearPlayer(level,current,96))hunter=spawn(level,profile,j,current);
        if(hunter!=null){
            if(!hunter.isAlive()||hunter.isPassenger())return false;
            if(hunter.position().distanceToSqr(destination)<=9){CityHunterPresenceInvoker.hg$save(profile,hunter,level.getGameTime());return true;}
            hunter.setNoAi(false);hunter.setTarget(null);
            if(level.getGameTime()%10==0||hunter.getNavigation().isDone())navigate(level,hunter,destination);
            CityHunterPresenceInvoker.hg$save(profile,hunter,level.getGameTime());return false;
        }
        if(nearPlayer(level,current,96)||nearPlayer(level,destination,96)||TransportService.clock(level.getServer())<j.walkDueCycle)return false;
        anchor(profile,destination,j.previousGroup,level.getGameTime());return true;
    }
    static void navigate(ServerLevel level,net.minecraft.world.entity.Mob hunter,Vec3 destination){
        if(!com.huntersandgates.transport.roads.RoadFurnitureServer.mayCross(level,hunter.position(),destination)){
            hunter.getNavigation().stop();return;
        }
        Vec3 delta=destination.subtract(hunter.position());double distance=delta.length();
        Vec3 next=distance>24?hunter.position().add(delta.scale(24/distance)):destination;
        BlockPos pos=BlockPos.containing(next);if(!level.hasChunkAt(pos))return;
        int y=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,pos.getX(),pos.getZ());
        if(Math.abs(y-hunter.getY())>6&&distance>24)return;
        hunter.getNavigation().moveTo(next.x,distance>24?y:next.y,next.z,1.15);
    }
    /** Keep the real platform height so native navigation can use station and terminal stairs. */
    static void navigateTransit(ServerLevel level,net.minecraft.world.entity.Mob actor,BlockPos boarding){
        navigateTransit(level,actor,boarding,1.5);
    }
    /** Work at the edge of native reach needs a closer final stance than a
     * platform arrival. The ordinary overload keeps its original tolerance. */
    static void navigateTransit(ServerLevel level,net.minecraft.world.entity.Mob actor,BlockPos boarding,double arrivalRadius){
        if(!Double.isFinite(arrivalRadius)||arrivalRadius<=0||arrivalRadius>1.5)throw new IllegalArgumentException("Invalid native arrival radius");
        if(!level.getServer().isSameThread()||actor.level()!=level)throw new IllegalArgumentException("Native transit must use its actual server-thread body");
        var paths=ENDPOINT_PATHS.get(level);long now=level.getGameTime();
        var admitted=paths==null?null:paths.get(actor);
        if(admitted!=null&&(!admitted.target().equals(boarding)||now<admitted.tick()||now-admitted.tick()>ENDPOINT_HANDOFF_TICKS)){
            forgetEndpoint(level,actor);admitted=null;
        }
        if(arrivalRadius==1.5){forgetEndpoint(level,actor);admitted=null;}
        if(actor.isPassenger()||!actor.isAlive()||!level.hasChunkAt(boarding)){forgetEndpoint(level,actor);return;}
        Vec3 destination=Vec3.atBottomCenterOf(boarding);
        if(!com.huntersandgates.transport.roads.RoadFurnitureServer.mayCross(level,actor.position(),destination)){
            forgetEndpoint(level,actor);actor.getNavigation().stop();return;
        }
        actor.setNoAi(false);actor.setTarget(null);
        if(actor.distanceToSqr(destination)<=arrivalRadius*arrivalRadius){forgetEndpoint(level,actor);actor.getNavigation().stop();return;}
        // A path search may inspect neighbouring chunks, but may never request a missing chunk.
        int minX=Math.min(actor.getBlockX(),boarding.getX())-8,maxX=Math.max(actor.getBlockX(),boarding.getX())+8;
        int minZ=Math.min(actor.getBlockZ(),boarding.getZ())-8,maxZ=Math.max(actor.getBlockZ(),boarding.getZ())+8;
        if(maxX-minX>256||maxZ-minZ>256)return;
        for(int x=Math.floorDiv(minX,16);x<=Math.floorDiv(maxX,16);x++)for(int z=Math.floorDiv(minZ,16);z<=Math.floorDiv(maxZ,16);z++)
            if(!level.hasChunk(x,z))return;
        var navigation=actor.getNavigation();boolean precise=arrivalRadius<1.5;
        var path=navigation.getPath();
        // Native path following retires a villager's last node within 0.45
        // on each horizontal axis. Finish only that already-reached exact
        // node through ordinary MoveControl and native collision physics.
        // Brain may replace its active path after native following retires
        // our exact original node in the same tick. Preserve that actual
        // completion for this body/goal only, within the normal control cadence.
        boolean completed=exactEndpoint(path,boarding)&&path.isDone()
                ||admitted!=null&&admitted.completed(boarding,now);
        if(precise&&completed&&actor.onGround()&&actor.distanceToSqr(destination)<=1
                &&preciseFinishingClear(level,actor,boarding,destination)){
            navigation.stop();
            actor.getMoveControl().setWantedPosition(destination.x,destination.y,destination.z,1.05);return;
        }
        if(navigation.isDone()||level.getGameTime()%10==0){
            if(precise){
                navigation.moveTo(destination.x,destination.y,destination.z,0,1.05);
                var requested=navigation.getPath();
                if(exactEndpoint(requested,boarding)&&!requested.isDone()){
                    paths=ENDPOINT_PATHS.computeIfAbsent(level,ignored->new java.util.WeakHashMap<>());
                    if(paths.size()>=64)paths.entrySet().removeIf(entry->entry.getKey().isRemoved()||now<entry.getValue().tick()||now-entry.getValue().tick()>ENDPOINT_HANDOFF_TICKS);
                    if(paths.containsKey(actor)||paths.size()<64)paths.put(actor,new EndpointPath(requested,boarding,now));
                }else forgetEndpoint(level,actor);
            }else navigation.moveTo(destination.x,destination.y,destination.z,1.05);
        }
    }
    /** Preserve the original same-height centering. A construction villager
     * can also finish a retired exact floor node from a native support edge
     * within its ordinary step height inside that same block. Sweep horizontally
     * at the current height, then down at the destination: the combined
     * downward bounding box would include the supporting edge underneath
     * the departing body. Ordinary gravity and collision still move it. */
    private static boolean preciseFinishingClear(ServerLevel level,net.minecraft.world.entity.Mob actor,
                                                 BlockPos boarding,Vec3 destination){
        Vec3 delta=destination.subtract(actor.position());
        var box=actor.getBoundingBox();
        if(Math.abs(delta.y)<.01)return level.noCollision(actor,box.expandTowards(delta));
        if(!(actor instanceof net.minecraft.world.entity.npc.Villager)
                ||delta.y>=0||-delta.y>actor.maxUpStep()||!actor.blockPosition().equals(boarding)
                ||!CityLifeService.safeSpawn(level,boarding,actor))return false;
        var horizontal=box.expandTowards(delta.x,0,delta.z);
        var descent=box.move(delta.x,0,delta.z).expandTowards(0,delta.y,0);
        return level.noCollision(actor,horizontal)&&level.noCollision(actor,descent)
                &&!level.containsAnyLiquid(horizontal)&&!level.containsAnyLiquid(descent)
                &&level.getEntities(actor,horizontal,e->e.isAlive()&&e instanceof net.minecraft.world.entity.LivingEntity).isEmpty()
                &&level.getEntities(actor,descent,e->e.isAlive()&&e instanceof net.minecraft.world.entity.LivingEntity).isEmpty();
    }
    static HunterEntity view(ServerLevel level,SocietyHunterProfile profile,HunterJourney journey){
        Entity existing=profile.presenceEntityId==null?null:level.getEntity(profile.presenceEntityId);
        if(existing==null&&journey!=null&&journey.view!=null)existing=level.getEntity(journey.view);
        if(!(existing instanceof HunterEntity hunter)||hunter.isRemoved())return null;
        var owner=HunterPresenceManager.profileFor(SocietyServices.nativeData(level.getServer()),hunter);
        if(owner==null||!owner.hunterId.equals(profile.hunterId))return null;
        profile.presenceEntityId=hunter.getUUID();if(journey!=null)journey.view=hunter.getUUID();return hunter;
    }
    static HunterEntity spawn(ServerLevel level,SocietyHunterProfile profile,HunterJourney journey,Vec3 position){
        if(!level.hasChunkAt(BlockPos.containing(position))||!HunterPresenceManager.canMaterialize(profile))return null;
        if(view(level,profile,journey)!=null)return view(level,profile,journey);
        UUID savedView=journey.view==null?profile.presenceEntityId:journey.view;
        if(savedView!=null&&!CityLifeService.mayPublishView(level,savedView,BlockPos.containing(position)))return null;
        int present=0;for(Entity existing:level.getAllEntities())if(existing instanceof HunterEntity&&!existing.isRemoved()&&++present>=48)return null;
        anchor(profile,position,journey.previousGroup,level.getGameTime());
        UUID previous=SPAWNING.get();SPAWNING.set(profile.hunterId);
        try{HunterEntity hunter=CityHunterPresenceInvoker.hg$spawn(level,profile,level.getGameTime());
            if(hunter!=null){journey.view=hunter.getUUID();CityLifeService.state(level.getServer()).changed();SocietyServices.changed(level.getServer());}return hunter;
        }finally{if(previous==null)SPAWNING.remove();else SPAWNING.set(previous);}
    }
    public static boolean allowNativeSpawn(ServerLevel level,SocietyHunterProfile profile){
        var state=CityLifeService.state(level.getServer());var journey=state==null?null:state.hunterJourney(profile.hunterId);
        return journey==null||journey.terminal()||journey.stage!=JourneyStage.TRAVELLING||profile.hunterId.equals(SPAWNING.get());
    }
    public static void createdNativeView(ServerLevel level,SocietyHunterProfile profile,Entity created){
        var state=CityLifeService.state(level.getServer());var journey=state==null?null:state.hunterJourney(profile.hunterId);
        if(journey!=null&&created!=null&&journey.view!=null&&level.getEntity(journey.view)==null)created.setUUID(journey.view);
    }
    static void anchor(SocietyHunterProfile p,Vec3 pos,UUID group,long now){
        p.presenceX=pos.x;p.presenceY=pos.y;p.presenceZ=pos.z;p.presenceAnchored=true;p.presenceAmbient=false;
        p.presenceGroupId=group;p.presenceExpiresTick=0;p.presenceLastSeenTick=now;
    }
    static Vec3 target(HunterJourney j){return Vec3.atBottomCenterOf(new BlockPos(j.target.x(),j.target.y(),j.target.z()));}
    static boolean nearPlayer(ServerLevel level,Vec3 position,int radius){return level.players().stream().anyMatch(p->!p.isSpectator()&&p.distanceToSqr(position)<radius*radius);}
    static Vec3 safeExit(ServerLevel level,Vec3 around){
        for(int r=1;r<=4;r++)for(int dx=-r;dx<=r;dx++)for(int dz=-r;dz<=r;dz++){
            if(Math.abs(dx)!=r&&Math.abs(dz)!=r)continue;
            BlockPos pos=BlockPos.containing(around).offset(dx,0,dz);if(!level.hasChunkAt(pos))continue;
            for(int dy=1;dy>=-2;dy--){BlockPos feet=pos.above(dy);Vec3 point=Vec3.atBottomCenterOf(feet);
                if(!level.getFluidState(feet).isEmpty()||!level.getBlockState(feet.below()).isCollisionShapeFullBlock(level,feet.below()))continue;
                if(level.noCollision(new AABB(point.x-.4,point.y,point.z-.4,point.x+.4,point.y+2,point.z+.4)))return point;
            }
        }return null;
    }
    private static InfrastructurePlan.Facility nearest(InfrastructurePlan plan,Vec3 point){return plan.facilities().stream()
            .min(Comparator.comparingDouble((InfrastructurePlan.Facility f)->Vec3.atBottomCenterOf(f.entrance()).distanceToSqr(point)).thenComparing(InfrastructurePlan.Facility::id)).orElse(null);}
    private static long walkSeconds(Vec3 from,Vec3 to){return Math.max(1,(long)Math.ceil(from.distanceTo(to)/4));}
    private static long plus(long value,long amount){return value>Long.MAX_VALUE-amount?Long.MAX_VALUE:value+amount;}
    public static boolean pending(ServerLevel level,List<SocietyHunterProfile> profiles){
        var state=CityLifeService.state(level.getServer());return state!=null&&profiles.stream().anyMatch(p->{var j=state.hunterJourney(p.hunterId);return j!=null&&!j.terminal();});
    }
    public static void guildRaidStarted(ServerLevel level,Entity gate,HunterSocietySavedData data){
        if(InfrastructureServer.planFor(level).isEmpty())return;
        boolean waiting=false;
        for(UUID id:GateEntryManager.occupiedHunterIds(gate)){
            var p=data.getHunterProfile(id);if(p==null)continue;
            Boolean arrived=request(level.getServer(),p,gate.getUUID(),gate.blockPosition(),JourneyKind.GUILD_GATE);
            if(Boolean.FALSE.equals(arrived))waiting=true;
        }
        if(waiting){var tag=gate.getPersistentData();tag.putBoolean(RAID_WALKING,true);
            tag.putLong(RAID_DURATION,Math.max(1,tag.getLong("hs_live_npc_raid_due")-tag.getLong("hs_live_npc_raid_started")));}
    }
    /** Native reservation and operating cost stay committed, but combat time starts only after arrival. */
    public static boolean deferGuildRaid(ServerLevel level,Entity gate,HunterSocietySavedData data,long now){
        var tag=gate.getPersistentData();if(!tag.getBoolean(RAID_WALKING))return false;
        var state=CityLifeService.state(level.getServer());if(state==null)return true;
        boolean waiting=false;
        for(UUID id:GateEntryManager.occupiedHunterIds(gate)){
            var p=data.getHunterProfile(id);if(p==null||p.status!=HunterLifeStatus.ACTIVE)continue;
            var j=state.hunterJourney(id);
            if(j==null||!j.operation.equals(gate.getUUID())||j.stage!=JourneyStage.ARRIVED)waiting=true;
        }
        if(waiting)return true;
        for(UUID id:GateEntryManager.occupiedHunterIds(gate)){var p=data.getHunterProfile(id);if(p!=null&&p.status==HunterLifeStatus.ACTIVE)p.operationalState=HunterOperationalState.RAIDING;}
        tag.putLong("hs_live_npc_raid_started",now);tag.putLong("hs_live_npc_raid_due",plus(now,Math.max(1,tag.getLong(RAID_DURATION))));
        tag.remove(RAID_WALKING);tag.remove(RAID_DURATION);data.setDirty();return true;
    }
}
