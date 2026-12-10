package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.NativePedestrianSupport;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.food.NativeRegionalFoodFreight;
import com.huntersandgates.integration.WorldClockDomains;
import com.huntersandgates.integration.SimulationWorkBudget;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Server-thread implementation; all distant work runs under the existing Society coordinator. */
public final class CityLifeService {
    public record ShopOffer(String id,String label,String item,long price,int available){}
    public static final String CIVILIAN_TAG = "huntersgates:civilian";
    public enum RegionalFreightMove { ARRIVED, MOVING, BLOCKED, UNAVAILABLE }
    private static final int REGIONAL_FREIGHT_WALK=24;
    private static final double REGIONAL_FREIGHT_ARRIVAL=1.4;
    private static final int NATIVE_LOCAL_WALK=96;
    private static final Map<MinecraftServer, Long> LAST_TICK = new WeakHashMap<>();
    private static final Map<MinecraftServer, Set<UUID>> MATERIALIZED = new WeakHashMap<>();
    private CityLifeService() {}

    public static CityLifeState state(MinecraftServer server) {
        CountryServer.requireThread(server); var services = SocietyServices.state(server); return services == null ? null : services.cityLife();
    }
    /** Visible lookup excludes hidden/pending sections. Their known UUID still owns the body. */
    public static boolean mayPublishView(ServerLevel level,UUID identity,BlockPos position){
        var sections=((com.huntersandgates.society.mixin.CityEntitySectionsAccessor)(Object)level).hg$entitySections();
        return !sections.isLoaded(identity)&&sections.areEntitiesLoaded(new net.minecraft.world.level.ChunkPos(position).toLong())
                &&level.isPositionEntityTicking(position);
    }
    private static boolean knownView(ServerLevel level,UUID identity){
        return ((com.huntersandgates.society.mixin.CityEntitySectionsAccessor)(Object)level).hg$entitySections().isLoaded(identity);
    }
    /** Native transit asks for the existing person, then supplies its own real seat and boarding check. */
    public static Villager prepareTransitPassenger(ServerLevel level,UUID civilianId,UUID tripId,BlockPos boarding){
        if(NativeRegionalFoodFreight.receiverReserved(level.getServer(),civilianId))return null;
        var city=state(level.getServer());var person=city==null?null:city.civilian(civilianId);
        var transport=com.huntersandgates.transport.service.TransportService.state(level.getServer());
        var ticket=transport==null?null:transport.trip(tripId);
        var route=ticket==null?null:transport.route(ticket.currentRoute());
        if(!level.dimension().equals(Level.OVERWORLD)||person==null||person.health<=0||city.density()==0
                ||!tripId.equals(person.trip)||ticket==null||ticket.terminal()||route==null
                ||ticket.actor().kind()!=com.huntersandgates.transport.service.TransportState.ActorKind.CIVILIAN
                ||!ticket.actor().id().equals(civilianId)||boarding==null||!level.hasChunkAt(boarding))return null;
        Entity existing=level.getEntity(civilianId);
        if(existing==null){
            if(knownView(level,civilianId))return null;
            var origin=InfrastructureServer.facility(level,route.origin()).orElse(null);
            BlockPos at=person.position==null?origin==null?null:origin.entrance():new BlockPos(person.position.x(),person.position.y(),person.position.z());
            var active=MATERIALIZED.computeIfAbsent(level.getServer(),ignored->new java.util.LinkedHashSet<>());
            active.removeIf(id->!knownView(level,id));
            if(at==null||active.size()>=city.density()||!HunterCityTravel.nearPlayer(level,Vec3.atBottomCenterOf(at),96))return null;
            if(!safeSpawn(level,at,null)){Vec3 safe=HunterCityTravel.safeExit(level,Vec3.atBottomCenterOf(at));at=safe==null?null:BlockPos.containing(safe);}
            if(at==null)return null;
            existing=createView(level,person,at,tripId);
        }
        if(!(existing instanceof Villager body)||!existing.isAlive()||!existing.getPersistentData().getBoolean(CIVILIAN_TAG)
                ||!validPassenger(level,existing,person))return null;
        person.position=new Position(body.getBlockX(),body.getBlockY(),body.getBlockZ());
        person.health=Math.clamp((int)Math.ceil(body.getHealth()),1,20);
        MATERIALIZED.computeIfAbsent(level.getServer(),ignored->new java.util.LinkedHashSet<>()).add(civilianId);
        if(!body.isPassenger())HunterCityTravel.navigateTransit(level,body,boarding);
        city.changed();SocietyServices.changed(level.getServer());return body;
    }
    public static Villager transitBody(ServerLevel level,UUID civilianId){
        Entity body=level.getEntity(civilianId);
        return body instanceof Villager villager&&body.isAlive()&&body.getPersistentData().getBoolean(CIVILIAN_TAG)?villager:null;
    }
    /** Select an existing paid retail employee or workshop engineer at the original premises. This
     * read never publishes a missing body or changes an ordinary assignment. */
    public static boolean regionalFreightReceiverAvailable(ServerLevel level,UUID id,String facility){
        if(level==null||id==null||facility==null||!level.getServer().isSameThread()
                ||!level.dimension().equals(Level.OVERWORLD))return false;
        var city=state(level.getServer());var site=InfrastructureServer.facility(level,facility).orElse(null);
        var body=transitBody(level,id);
        return city!=null&&city.regionalFreightEmployee(id,facility)&&site!=null
                &&city.hasFundedWork(id,cycle(level.getServer()))
                &&regionalFreightUnassigned(level,id)
                &&InfrastructureServer.isReady(level,facility)
                &&!NativeRegionalFoodFreight.receiverReserved(level.getServer(),id)
                &&regionalFreightBody(level,body)&&!body.getBrain().isActive(Activity.PANIC)
                &&body.distanceToSqr(Vec3.atBottomCenterOf(site.entrance()))<=REGIONAL_FREIGHT_WALK*REGIONAL_FREIGHT_WALK
                &&(site.footprint().contains(body.getBlockX(),body.getBlockZ())
                    &&body.getY()>=site.minimumY()&&body.getY()<=site.maximumY()
                    ||body.distanceToSqr(Vec3.atBottomCenterOf(site.entrance()))<=REGIONAL_FREIGHT_ARRIVAL*REGIONAL_FREIGHT_ARRIVAL);
    }
    /** Before an independent Food reservation, capture the eligible original
     * employee's actual view in the existing City owner. The caller must save
     * and verify that owner before attaching cargo to this identity. */
    public static Position captureRegionalFreightReceiver(ServerLevel level,UUID id,String facility){
        if(!regionalFreightReceiverAvailable(level,id,facility))return null;
        var city=state(level.getServer());var person=city.civilian(id);var body=transitBody(level,id);
        var position=new Position(body.getBlockX(),body.getBlockY(),body.getBlockZ());
        int health=Math.clamp((int)Math.ceil(body.getHealth()),1,20);
        if(!position.equals(person.position)||health!=person.health){
            person.position=position;person.health=health;city.changed();SocietyServices.changed(level.getServer());
        }
        return position;
    }
    /** Move only the exact reserved original employee along the bounded
     * terminal/store walk. Actual native navigation and body distance own
     * progress; absent chunks, panic and failed paths never credit arrival. */
    public static RegionalFreightMove moveRegionalFreightReceiver(ServerLevel level,UUID id,String facility,
            BlockPos storeEntrance,BlockPos parkingService,BlockPos target){
        if(level==null||id==null||facility==null||storeEntrance==null||parkingService==null||target==null
                ||!level.getServer().isSameThread()||!level.dimension().equals(Level.OVERWORLD))return RegionalFreightMove.UNAVAILABLE;
        var city=state(level.getServer());var site=InfrastructureServer.facility(level,facility).orElse(null);
        var body=transitBody(level,id);
        if(!NativeRegionalFoodFreight.receiverReserved(level.getServer(),id,facility))return RegionalFreightMove.UNAVAILABLE;
        if(city==null||!city.regionalFreightEmployee(id,facility)||site==null||!storeEntrance.equals(site.entrance())
                ||!regionalFreightUnassigned(level,id)
                ||!InfrastructureServer.isReady(level,facility)||!regionalFreightBody(level,body)
                ||!target.equals(storeEntrance)&&!target.equals(parkingService)
                ||storeEntrance.distSqr(parkingService)>REGIONAL_FREIGHT_WALK*REGIONAL_FREIGHT_WALK)
            return holdRegionalFreight(body,RegionalFreightMove.UNAVAILABLE);
        retainRegionalFreightBody(level.getServer(),city,city.civilian(id));
        if(body.getBrain().isActive(Activity.PANIC))return RegionalFreightMove.BLOCKED;
        Vec3 point=Vec3.atBottomCenterOf(target);
        if(body.distanceToSqr(point)>REGIONAL_FREIGHT_WALK*REGIONAL_FREIGHT_WALK)
            return holdRegionalFreight(body,RegionalFreightMove.BLOCKED);
        if(!regionalFreightSearchLoaded(level,body,target))return holdRegionalFreight(body,RegionalFreightMove.UNAVAILABLE);
        if(!(safeSpawn(level,storeEntrance,body)
                ||nativePedestrianPremises(level,city,facility)&&safeNativePedestrianCell(level,storeEntrance,body))
                ||!safeSpawn(level,parkingService,body)
                ||!com.huntersandgates.transport.roads.RoadFurnitureServer.mayCross(level,body.position(),point))
            return holdRegionalFreight(body,RegionalFreightMove.BLOCKED);
        if(body.distanceToSqr(point)<=REGIONAL_FREIGHT_ARRIVAL*REGIONAL_FREIGHT_ARRIVAL)
            return holdRegionalFreight(body,RegionalFreightMove.ARRIVED);
        com.huntersandgates.integration.ManagedWorkforceBrain.configure(level,body);
        body.getBrain().setActiveActivityIfPossible(Activity.IDLE);
        body.getBrain().setMemory(MemoryModuleType.WALK_TARGET,new WalkTarget(target,.65f,0));
        if((body.getNavigation().isDone()||body.tickCount%10==0)
                &&!body.getNavigation().moveTo(point.x,point.y,point.z,.65))
            return holdRegionalFreight(body,RegionalFreightMove.BLOCKED);
        return RegionalFreightMove.MOVING;
    }
    private static boolean regionalFreightBody(ServerLevel level,Villager body){
        return body!=null&&body.isAlive()&&!body.isRemoved()&&!body.isPassenger()&&!body.isNoAi()
                &&body.getHealth()>=16&&level.hasChunkAt(body.blockPosition())&&level.isPositionEntityTicking(body.blockPosition())
                &&!body.getPersistentData().hasUUID(com.huntersandgates.transport.vehicle.AutomobilityAdapter.TRIP_TAG);
    }
    private static boolean regionalFreightUnassigned(ServerLevel level,UUID id){
        var transport=com.huntersandgates.transport.service.TransportService.state(level.getServer());
        return transport!=null&&transport.activeMedicalCrew(id)==null&&transport.trips().stream().noneMatch(t->!t.terminal()
                &&t.actor().kind()==com.huntersandgates.transport.service.TransportState.ActorKind.CIVILIAN&&t.actor().id().equals(id));
    }
    private static boolean regionalFreightSearchLoaded(ServerLevel level,Villager body,BlockPos target){
        int minX=Math.min(body.getBlockX()-40,target.getX()-8),maxX=Math.max(body.getBlockX()+40,target.getX()+8);
        int minZ=Math.min(body.getBlockZ()-40,target.getZ()-8),maxZ=Math.max(body.getBlockZ()+40,target.getZ()+8);
        for(int x=Math.floorDiv(minX,16);x<=Math.floorDiv(maxX,16);x++)
            for(int z=Math.floorDiv(minZ,16);z<=Math.floorDiv(maxZ,16);z++)if(level.getChunkSource().getChunkNow(x,z)==null)return false;
        return true;
    }
    private static RegionalFreightMove holdRegionalFreight(Villager body,RegionalFreightMove outcome){
        if(body!=null&&!body.getBrain().isActive(Activity.PANIC)){
            body.getNavigation().stop();body.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);body.getBrain().eraseMemory(MemoryModuleType.PATH);
        }
        return outcome;
    }
    /** CityLife views are intentionally transient. A reservation retains an
     * existing/hidden original, or republishes that same biography only at its
     * last observed saved cell after the native entity owner released its UUID.
     * Missing or obstructed positions never fall back to a delivery endpoint. */
    private static void retainRegionalFreightBody(MinecraftServer server,CityLifeState city,Civilian person){
        var level=server.overworld();var body=transitBody(level,person.id);
        if(body!=null){
            var position=new Position(body.getBlockX(),body.getBlockY(),body.getBlockZ());
            int health=Math.clamp((int)Math.ceil(body.getHealth()),1,20);
            if(!position.equals(person.position)||health!=person.health){
                person.position=position;person.health=health;city.changed();SocietyServices.changed(server);
            }
            MATERIALIZED.computeIfAbsent(server,ignored->new java.util.LinkedHashSet<>()).add(person.id);
        }else if(knownView(level,person.id))
            MATERIALIZED.computeIfAbsent(server,ignored->new java.util.LinkedHashSet<>()).add(person.id);
        else{
            // Ordinary entity saving excludes CIVILIAN_TAG views. Holding a
            // reservation must not suppress their original restoration path
            // forever after an unload or process restart.
            if(city.density<=0||person.health<16||person.position==null
                    ||!city.regionalFreightEmployee(person.id,person.workplace)
                    ||!NativeRegionalFoodFreight.receiverReserved(server,person.id,person.workplace)
                    ||!regionalFreightUnassigned(level,person.id)
                    ||!InfrastructureServer.isReady(level,person.workplace))return;
            var active=MATERIALIZED.computeIfAbsent(server,ignored->new java.util.LinkedHashSet<>());
            active.removeIf(id->!knownView(level,id));
            if(active.size()>=city.density)return;
            var at=new BlockPos(person.position.x(),person.position.y(),person.position.z());
            if(!level.hasChunkAt(at)||!level.isPositionEntityTicking(at)
                    ||!mayPublishView(level,person.id,at)||!(safeSpawn(level,at,null)
                        ||nativePedestrianPremises(level,city,person.workplace)&&safeNativeSavedCell(level,at))
                    ||!HunterCityTravel.nearPlayer(level,Vec3.atBottomCenterOf(at),96))return;
            if(createView(level,person,at,null)!=null)active.add(person.id);
        }
    }
    /** A native roadside responder stays with the original incident. The
     * transient view may return only at its last observed scene cell; the
     * station is not a replacement spawn or a competing travel destination. */
    private static void retainNativeRoadsideBody(MinecraftServer server,CityLifeState city,Civilian person){
        var level=server.overworld();var body=transitBody(level,person.id);
        var active=MATERIALIZED.computeIfAbsent(server,ignored->new java.util.LinkedHashSet<>());
        if(body!=null){
            var position=new Position(body.getBlockX(),body.getBlockY(),body.getBlockZ());
            int health=Math.clamp((int)Math.ceil(body.getHealth()),1,20);
            if(!position.equals(person.position)||health!=person.health){
                person.position=position;person.health=health;city.changed();SocietyServices.changed(server);
            }
            active.add(person.id);
            // The original response owns both navigation and its operational
            // hold, including injury, unavailable terrain and panic priority.
            CityDisasterService.physicalResponse(level,city,person,body);
            return;
        }
        if(knownView(level,person.id)){active.add(person.id);return;}
        if(city.density<=0||person.health<16||person.position==null||person.trip!=null
                ||!regionalFreightUnassigned(level,person.id))return;
        active.removeIf(id->!knownView(level,id));
        if(active.size()>=city.density)return;
        var at=new BlockPos(person.position.x(),person.position.y(),person.position.z());
        if(!level.hasChunkAt(at)||!level.isPositionEntityTicking(at)
                ||!mayPublishView(level,person.id,at)||!safeNativeSavedCell(level,at)
                ||!HunterCityTravel.nearPlayer(level,Vec3.atBottomCenterOf(at),96))return;
        if(createView(level,person,at,null)!=null)active.add(person.id);
    }
    /** A failed physical service leaves the original person at its safe local
     * exit. A later ticket starts from that scene, with no completed arrival. */
    public static void interruptedTransit(ServerLevel level,UUID civilianId,UUID tripId,Vec3 position){
        var city=state(level.getServer());var person=city==null?null:city.civilian(civilianId);
        var ticket=com.huntersandgates.transport.service.TransportService.trip(level.getServer(),tripId);
        if(person==null||!tripId.equals(person.trip)||ticket==null||!ticket.terminal()
                ||ticket.actor().kind()!=com.huntersandgates.transport.service.TransportState.ActorKind.CIVILIAN
                ||!ticket.actor().id().equals(civilianId))return;
        var body=transitBody(level,civilianId);
        if(position==null)position=body!=null?body.position():person.position==null?null:
                new Vec3(person.position.x()+.5,person.position.y(),person.position.z()+.5);
        if(body!=null){body.stopRiding();body.setNoAi(false);body.getNavigation().stop();
            body.getPersistentData().remove(com.huntersandgates.transport.vehicle.AutomobilityAdapter.TRIP_TAG);
            person.health=Math.clamp((int)Math.ceil(body.getHealth()),0,20);}
        if(position!=null){
            var nearby=nearestTransitEntrance(level,position);if(nearby!=null)person.location=nearby.id();
            person.position=new Position((int)Math.floor(position.x),(int)Math.floor(position.y),(int)Math.floor(position.z));
        }
        person.trip=null;person.lastRoutineSlot=-1;person.nextTravelTick=safeAdd(level.getGameTime(),200);
        city.changed();SocietyServices.changed(level.getServer());
    }
    static InfrastructurePlan.Facility nearestTransitEntrance(ServerLevel level,Vec3 position){
        var plan=InfrastructureServer.planFor(level).orElse(null);if(plan==null)return null;
        return plan.facilities().stream().filter(f->InfrastructureServer.isReady(level,f.id()))
                .min(Comparator.comparingDouble((InfrastructurePlan.Facility f)->position.distanceToSqr(Vec3.atBottomCenterOf(f.entrance())))
                        .thenComparing(InfrastructurePlan.Facility::id)).orElse(null);
    }
    /** The native transit registry supplies its actual car pose. Only the view
     * is retired at distance; the civilian, wallet and native rider survive. */
    public static Villager nativeTransitPosition(ServerLevel level,UUID civilianId,UUID tripId,Vec3 position,boolean observed,boolean arrived){
        if(NativeRegionalFoodFreight.receiverReserved(level.getServer(),civilianId))return null;
        var city=state(level.getServer());var person=city==null?null:city.civilian(civilianId);
        var transport=com.huntersandgates.transport.service.TransportService.state(level.getServer());
        var ticket=transport==null?null:transport.trip(tripId);
        if(person==null||person.health<=0||!tripId.equals(person.trip)||ticket==null
                ||ticket.actor().kind()!=com.huntersandgates.transport.service.TransportState.ActorKind.CIVILIAN
                ||!ticket.actor().id().equals(civilianId)||ticket.terminal()&&!arrived)return null;
        Villager body=transitBody(level,civilianId);
        if(!arrived&&(!observed||city.density()==0)){
            if(body!=null){com.huntersandgates.transport.service.MtrNpcPassengers.restore(body);discardView(level.getServer(),person);body=null;}
        }else if(body==null&&observed){
            var active=MATERIALIZED.computeIfAbsent(level.getServer(),ignored->new java.util.LinkedHashSet<>());
            active.removeIf(id->!knownView(level,id));
            if(active.size()<city.density()&&!knownView(level,civilianId)&&level.hasChunkAt(BlockPos.containing(position))
                    &&level.noCollision(new AABB(position.x-.3,position.y,position.z-.3,position.x+.3,position.y+1.95,position.z+.3)))
                body=createView(level,person,BlockPos.containing(position),tripId);
        }
        if(body!=null){
            person.health=Math.clamp((int)Math.ceil(body.getHealth()),1,20);
            MATERIALIZED.computeIfAbsent(level.getServer(),ignored->new java.util.LinkedHashSet<>()).add(civilianId);
            if(arrived&&ticket.terminal())body.getPersistentData().remove(com.huntersandgates.transport.vehicle.AutomobilityAdapter.TRIP_TAG);
        }
        person.position=new Position((int)Math.floor(position.x),(int)Math.floor(position.y),(int)Math.floor(position.z));
        city.changed();SocietyServices.changed(level.getServer());return body;
    }
    /** Visible waiting and boarding cannot be bypassed by a distant-cycle completion. */
    public static boolean mayAdvanceOffscreen(MinecraftServer server,UUID tripId){
        var transport=com.huntersandgates.transport.service.TransportService.state(server);
        var ticket=transport==null?null:transport.trip(tripId);
        if(ticket==null||ticket.actor().kind()!=com.huntersandgates.transport.service.TransportState.ActorKind.CIVILIAN)return true;
        if(transport.options().trafficDensity()==0)return true;
        var city=state(server);var person=city==null?null:city.civilian(ticket.actor().id());
        if(person==null||!tripId.equals(person.trip))return false;
        if(city.density()==0)return true;
        var level=server.overworld();Entity actual=level.getEntity(person.id);
        Vec3 point=actual!=null?actual.position():person.position!=null?new Vec3(person.position.x()+.5,person.position.y(),person.position.z()+.5):null;
        if(actual==null){var transfer=CityGrowthRoadTransfer.unobservedOrigin(level,transport,ticket);if(transfer!=null)point=transfer;}
        if(actual==null&&ticket.elapsed()>0)point=com.huntersandgates.transport.service.TransportService.currentRoadPosition(server,tripId).orElse(point);
        if(point==null){var origin=InfrastructureServer.facility(level,ticket.origin()).orElse(null);if(origin==null)return false;point=Vec3.atBottomCenterOf(origin.entrance());}
        return !HunterCityTravel.nearPlayer(level,point,96);
    }
    public static void advance(MinecraftServer server, HunterSocietySavedData nativeData, CityLifeState state, long cycle, int budget) {
        CountryServer.requireThread(server);
        ServerLevel level = server.overworld(); long now = level.getGameTime();
        if (LAST_TICK.getOrDefault(server, -1L) == now) return;
        LAST_TICK.put(server, now);
        CityWorkCargoRecovery.flush(level,state);
        var plan = InfrastructureServer.planFor(level).orElse(null);
        if (plan == null || !state.bind(plan.fingerprint())) return;
        if(now%20==0){
            MunicipalPowerService.refresh(level,state,plan);
            MunicipalWaterService.refresh(level,state,plan);
            MunicipalWaterMaintenance.observe(level,state,plan,cycle);
            CityDevelopment.advance(level,state,cycle);
        }
        var slice = SimulationWorkBudget.citySlice(budget, System.nanoTime());
        int work = slice.maxWork();
        List<InfrastructurePlan.Facility> facilities = plan.facilities();
        for (int i = 0; slice.allows(i, facilities.size()); i++) {
            if (state.facilityCursor >= facilities.size()) state.facilityCursor = 0;
            var facility = facilities.get(state.facilityCursor++);
            if (InfrastructureServer.isReady(level, facility.id())){
                state.registerFacility(facility.id(), facility.kind().name(),facility.countryId(), facility.cityId(), facility.address());
                staffEssential(server,state,facility.id(),plan);
                if(facility.kind()==FacilityKind.PARK)CityHistoryRuntime.hunterMemorial(level,state,facility,cycle);
            }
        }
        List<Civilian> people = new ArrayList<>(state.civilians.values());
        for (int i = 0; slice.allows(i, people.size()); i++) {
            if (state.personCursor >= people.size()) state.personCursor = 0;
            processPerson(server, state, people.get(state.personCursor++), cycle, now, plan);
        }
        List<Business> shops=new ArrayList<>(state.businesses.values());
        for(int i=0;slice.allows(i, shops.size());i++){
            if(state.businessCursor>=shops.size())state.businessCursor=0;
            var shop=shops.get(state.businessCursor++);
            var property=state.property(shop.facility);
            if(property!=null&&(!property.kind.equals("WORKSHOP")||InfrastructureServer.isReady(level,shop.facility)))
                state.restock(shop.facility,cycle);
        }
        if(now%20==0){processIncidents(server, state, cycle, plan, Math.min(2, work));
            CityReconstruction.advance(level,state,cycle,8);CityFreightService.advance(server,state,cycle,8);}
        TrainingService.tick(server, state);
        HunterCityTravel.advance(server,nativeData,state,cycle,work);
        state.changed(); // Cursors and actual entity locations are part of the same checkpoint.
    }
    private static void staffEssential(MinecraftServer server,CityLifeState state,String facility,InfrastructurePlan plan){
        Business business=state.business(facility);Property property=state.property(facility);
        if(business==null||property==null||!business.employees.isEmpty()||!Set.of(Job.DOCTOR,Job.POLICE,Job.FIREFIGHTER).contains(business.job))return;
        Civilian recruit=state.civilians.values().stream().filter(c->c.country==property.country&&c.city==property.city&&c.health>0
                &&c.job==Job.CLERK&&c.routine!=Routine.RESPONDING&&c.routine!=Routine.EVACUATING&&c.routine!=Routine.SHELTERED
                &&!NativeRegionalFoodFreight.receiverReserved(server,c.id)
                &&nativeEmploymentReachable(server.overworld(),state,c,plan,facility))
                .min(Comparator.comparingInt((Civilian c)->c.workplace.isEmpty()?0:1).thenComparing(Civilian::id)).orElse(null);
        if(recruit==null)return;Business old=state.business(recruit.workplace);if(old!=null)old.employees.remove(recruit.id);
        recruit.workplace="";state.employ(recruit.id,facility);recruit.lastRoutineSlot=-1;
    }

    private static void processPerson(MinecraftServer server, CityLifeState state, Civilian person, long cycle,
                                      long now, InfrastructurePlan plan) {
        if (person.health <= 0) { person.routine = Routine.DECEASED; discardView(server, person); return; }
        if(NativeRegionalFoodFreight.receiverReserved(server,person.id)){retainRegionalFreightBody(server,state,person);return;}
        if(CityMedicalResponse.reserved(server,state,person))return;
        if(CityDisasterService.nativeRegionalRoadsideResponder(server.overworld(),state,person)){
            retainNativeRoadsideBody(server,state,person);return;
        }
        if(CityRepairCrew.duty(server.overworld(),state,person)){materialize(server,state,person,plan);return;}
        if(CityDevelopment.duty(server.overworld(),state,person)){materialize(server,state,person,plan);return;}
        if(CityHousingDemand.duty(server.overworld(),state,person)){materialize(server,state,person,plan);return;}
        if (person.workplace.isEmpty()&&person.job!=Job.STUDENT&&person.job!=Job.RETIRED) {
            state.businesses.values().stream().filter(b -> b.country == person.country && b.employees.size() < 8
                    &&nativeEmploymentReachable(server.overworld(),state,person,plan,b.facility))
                    .sorted(Comparator.comparingInt((Business b) -> state.property(b.facility).city == person.city ? 0 : 1)
                            .thenComparingInt(b->Set.of(Job.DOCTOR,Job.POLICE,Job.FIREFIGHTER).contains(b.job)&&b.employees.isEmpty()?0:1)
                            .thenComparingInt(b->b.employees.size()).thenComparing(Business::facility))
                    .limit(8).anyMatch(b -> state.employ(person.id, b.facility));
        }
        if(person.trip!=null)updateTrip(server,state,person);
        if(person.routine==Routine.RECOVERING&&person.trip==null&&person.recoveryUntil>=0&&person.recoveryUntil<=cycle){
            var clinic=state.business(person.location);var property=state.property(person.location);
            if(clinic!=null&&property!=null&&Set.of("HOSPITAL","CLINIC").contains(property.kind)&&clinic.cash<=CityLifeState.MAX_MONEY-8){
                boolean paid=person.gold>=8;
                if(paid)person.gold-=8;
                else if(state.publicBalance(person.country)>=8){state.publicFunds.put(person.country,state.publicBalance(person.country)-8);paid=true;}
                if(paid){clinic.cash+=8;
                    Entity view=server.overworld().getEntity(person.id);
                    applyCivilianCare(state,person,view instanceof Villager patient?patient:null,cycle,false);
                }
            }
        }
        var routineClock = WorldClockDomains.routines(now, server.overworld().getDayTime());
        long slot = routineClock.pollSlot();
        if (person.trip == null && person.lastRoutineSlot != slot && person.routine != Routine.EVACUATING && person.routine != Routine.SHELTERED&&person.routine!=Routine.RESPONDING) {
            person.lastRoutineSlot = slot;
            int dayPart = routineClock.dayPart();
            String destination;
            if (person.recoveryUntil >= 0) {
                destination = nearest(state, person.country, person.city, Set.of("HOSPITAL", "CLINIC"), person.home);
                person.routine = Routine.RECOVERING;
            } else if ((dayPart==0||dayPart==1)&&person.job==Job.STUDENT){
                destination=nearest(state,person.country,person.city,Set.of("SCHOOL","UNIVERSITY"),person.home);person.routine=Routine.STUDYING;
            } else if ((dayPart == 0 || dayPart == 1) && !person.workplace.isEmpty()) {
                destination = person.workplace; person.routine = Routine.COMMUTING;
            } else if (dayPart == 2) {
                destination = nearest(state, person.country, person.city,
                        person.lastNeedsCycle < cycle ? Set.of("SHOP", "SUPERMARKET", "RESTAURANT") : Set.of("PARK", "CINEMA"), person.home);
                person.routine = Routine.SHOPPING;
            } else { destination = person.home; person.routine = Routine.HOME; }
            travel(server, state, person, destination);
        }
        if(person.trip==null&&!person.destination.isEmpty())travel(server,state,person,person.destination);
        if (person.trip != null) updateTrip(server, state, person);
        // A pending departure is not an arrival. Retain the scheduled purpose
        // while the original transport owner waits for a route or retry.
        // A failed trip can also invalidate this slot; let the next pass reschedule.
        boolean settled = person.trip == null && person.destination.isEmpty() && person.lastRoutineSlot == slot;
        // Being at an employer does not replace a settled shopping/home
        // purpose. Only an actual work routine can admit original payroll.
        if (settled && person.location.equals(person.workplace) && !person.workplace.isEmpty()
                && (person.routine==Routine.COMMUTING||person.routine==Routine.WORKING) && person.recoveryUntil < 0
                &&(!plan.nativePlan()||person.destination.isEmpty()&&nativeAtPremises(server.overworld(),state,person,plan,person.workplace))) {
            person.routine = Routine.WORKING;
            if(state.payWork(person.id, cycle)){
                com.huntersandgates.society.commerce.DutyArmamentService.procureCivilian(server,person.id,cycle);
                if(InfrastructureServer.isReady(server.overworld(),person.workplace)){
                    var property=state.property(person.workplace);
                    if(property!=null&&!plan.facility(person.workplace).map(InfrastructurePlan.Facility::municipalRepairSupplier).orElse(false)
                            &&(!"WORKSHOP".equals(property.kind())
                            ||com.huntersandgates.society.commerce.WorkshopScheduler.mayTransferCityWorkshop(server,person.workplace)))
                        state.tryAcquireBusiness(person.id,person.workplace);
                }
            }
        }
        if(settled&&person.routine==Routine.SHOPPING
                &&(!plan.nativePlan()||person.destination.isEmpty()&&nativeAtPremises(server.overworld(),state,person,plan,person.location))){
            if(MunicipalPowerService.allowsOrdinaryRetail(server.overworld(),state,plan,person.location)
                    &&MunicipalWaterService.allowsOrdinaryRetail(server.overworld(),state,plan,person.location))
                state.purchaseNecessities(person.id,person.location,cycle);
            if(CityVehicleDemand.purchaseAtDealer(server,state,person,plan)){person.routine=Routine.HOME;travel(server,state,person,person.home);}
            else {String dealer=CityVehicleDemand.shoppingDestination(server,state,person,plan);if(!dealer.isEmpty()&&!dealer.equals(person.location))travel(server,state,person,dealer);}
        }
        materialize(server, state, person, plan);
    }

    static void travel(MinecraftServer server, CityLifeState state, Civilian person, String destination) {
        if(NativeRegionalFoodFreight.receiverReserved(server,person.id))return;
        var plan=InfrastructureServer.planFor(server.overworld()).orElse(null);
        if(plan!=null&&plan.nativePlan()&&person.trip==null){
            if(destination.equals(person.location)&&nativeAtPremises(server.overworld(),state,person,plan,destination)){
                person.destination="";if(person.routine==Routine.EVACUATING)person.routine=Routine.SHELTERED;return;
            }
            person.destination=destination;
            // Native public passenger routes remain closed. This bounded
            // local walk uses the existing person/body and actual navigation;
            // a routine clock cannot update location or award arrival.
            nativeLocalWalk(server.overworld(),state,person,plan,transitBody(server.overworld(),person.id));
            return;
        }
        if (destination.equals(person.location)) { person.destination = ""; if(person.routine==Routine.EVACUATING)person.routine=Routine.SHELTERED; return; }
        person.destination = destination;
        long now=server.overworld().getGameTime();if(now<person.nextTravelTick)return;person.nextTravelTick=safeAdd(now,200);
        var result = com.huntersandgates.transport.service.TransportService.requestTrip(server, person.id,
                com.huntersandgates.transport.service.TransportState.ActorKind.CIVILIAN, person.location, destination,
                person.routine == Routine.EVACUATING||person.routine==Routine.RESPONDING ? com.huntersandgates.transport.service.TransportState.Purpose.EMERGENCY
                        : person.routine == Routine.SHOPPING ? com.huntersandgates.transport.service.TransportState.Purpose.SHOP
                        : com.huntersandgates.transport.service.TransportState.Purpose.COMMUTE,
                Math.min(person.gold, 100));
        if (result.ok()) {
            person.trip=result.tripId();Entity view=server.overworld().getEntity(person.id);
            if(view!=null&&view.getPersistentData().getBoolean(CIVILIAN_TAG))
                view.getPersistentData().putUUID(com.huntersandgates.transport.vehicle.AutomobilityAdapter.TRIP_TAG,person.trip);
            state.changed();
        }
    }
    private static boolean nativeLocalPending(Civilian person,InfrastructurePlan plan){
        return plan!=null&&plan.nativePlan()&&person.trip==null&&!person.destination.isEmpty();
    }
    /** Bind the shared locomotion policy only to a registered native home
     * profile. This is an ownership check, independent of the current body
     * position, loaded terrain and transient destination/readiness. */
    private static void configureNativeRoutine(ServerLevel level,CityLifeState state,Civilian person,
            Villager body,InfrastructurePlan plan){
        if(plan==null||!plan.nativePlan()||!plan.fingerprint().equals(state.infrastructureFingerprint()))return;
        var home=plan.facility(person.home).orElse(null);
        if(home==null||!home.nativeStorefront()||home.kind()!=FacilityKind.HOUSE
                ||!state.nativeHomeFounded(home.id()))return;
        if(!person.workplace.isEmpty()){
            var employer=plan.facility(person.workplace).orElse(null);
            if(employer==null||!employer.nativeStorefront()||state.business(employer.id())==null
                    ||!home.site().equals(employer.site())
                    ||home.entrance().distSqr(employer.entrance())>NATIVE_LOCAL_WALK*NATIVE_LOCAL_WALK)return;
        }
        com.huntersandgates.integration.ManagedWorkforceBrain.configure(level,body);
    }
    private static boolean nativeLocalPair(ServerLevel level,CityLifeState state,Civilian person,
            InfrastructurePlan plan,String source,String destination){
        if(plan==null||!plan.nativePlan()||!plan.fingerprint().equals(state.infrastructureFingerprint()))return false;
        var from=plan.facility(source).orElse(null);var to=plan.facility(destination).orElse(null);
        var property=state.property(destination);
        return from!=null&&to!=null&&from.nativeStorefront()&&to.nativeStorefront()
                &&from.site().equals(to.site())&&from.countryId()==person.country&&from.cityId()==person.city
                &&from.entrance().distSqr(to.entrance())<=NATIVE_LOCAL_WALK*NATIVE_LOCAL_WALK
                &&InfrastructureServer.isReady(level,source)&&InfrastructureServer.isReady(level,destination)
                &&property!=null&&property.mayEnter(person.id,cycle(level.getServer()));
    }
    private static boolean nativeEmploymentReachable(ServerLevel level,CityLifeState state,Civilian person,
            InfrastructurePlan plan,String employer){
        if(!plan.nativePlan())return true;
        if(person.trip!=null||!person.destination.isEmpty()
                ||!nativeLocalPair(level,state,person,plan,person.home,employer)
                ||!nativeLocalPair(level,state,person,plan,person.location,employer))return false;
        var body=transitBody(level,person.id);
        return body==null||body.distanceToSqr(Vec3.atBottomCenterOf(plan.facility(employer).orElseThrow().entrance()))
                <=NATIVE_LOCAL_WALK*NATIVE_LOCAL_WALK;
    }
    /** Native wages and shopping use the actual original body at a ready
     * premises. The saved location field alone is not physical work evidence. */
    private static boolean nativeAtPremises(ServerLevel level,CityLifeState state,Civilian person,
            InfrastructurePlan plan,String destination){
        var site=plan.facility(destination).orElse(null);var body=transitBody(level,person.id);var property=state.property(destination);
        return site!=null&&site.nativeStorefront()&&InfrastructureServer.isReady(level,destination)
                &&property!=null&&property.mayEnter(person.id,cycle(level.getServer()))
                &&regionalFreightBody(level,body)&&!body.getBrain().isActive(Activity.PANIC)
                &&(body.distanceToSqr(Vec3.atBottomCenterOf(site.entrance()))<=REGIONAL_FREIGHT_ARRIVAL*REGIONAL_FREIGHT_ARRIVAL
                    ||site.footprint().contains(body.getBlockX(),body.getBlockZ())&&body.getY()>=site.minimumY()&&body.getY()<=site.maximumY());
    }
    private static void nativeLocalWalk(ServerLevel level,CityLifeState state,Civilian person,
            InfrastructurePlan plan,Villager body){
        if(!nativeLocalPending(person,plan)||body==null)return;
        person.position=new Position(body.getBlockX(),body.getBlockY(),body.getBlockZ());
        person.health=Math.clamp((int)Math.ceil(body.getHealth()),0,20);
        if(state.density==0||!regionalFreightBody(level,body)||body.getBrain().isActive(Activity.PANIC)
                ||!nativeLocalPair(level,state,person,plan,person.location,person.destination)){
            holdRegionalFreight(body,RegionalFreightMove.BLOCKED);return;
        }
        var target=plan.facility(person.destination).orElseThrow().entrance();var point=Vec3.atBottomCenterOf(target);
        if(body.distanceToSqr(point)>NATIVE_LOCAL_WALK*NATIVE_LOCAL_WALK
                ||!regionalFreightSearchLoaded(level,body,target)||!safeNativePedestrianCell(level,target,body)
                ||!com.huntersandgates.transport.roads.RoadFurnitureServer.mayCross(level,body.position(),point)){
            holdRegionalFreight(body,RegionalFreightMove.BLOCKED);return;
        }
        if(body.distanceToSqr(point)<=REGIONAL_FREIGHT_ARRIVAL*REGIONAL_FREIGHT_ARRIVAL){
            holdRegionalFreight(body,RegionalFreightMove.ARRIVED);
            person.location=person.destination;person.destination="";
            if(person.routine==Routine.EVACUATING)person.routine=Routine.SHELTERED;
            state.changed();SocietyServices.changed(level.getServer());return;
        }
        com.huntersandgates.integration.ManagedWorkforceBrain.configure(level,body);
        body.getBrain().setActiveActivityIfPossible(Activity.IDLE);
        body.getBrain().setMemory(MemoryModuleType.WALK_TARGET,new WalkTarget(target,.65f,0));
        if((body.getNavigation().isDone()||body.tickCount%10==0)&&!body.getNavigation().moveTo(point.x,point.y,point.z,.65))
            holdRegionalFreight(body,RegionalFreightMove.BLOCKED);
    }
    static void updateTrip(MinecraftServer server, CityLifeState state, Civilian person) {
        var trip = com.huntersandgates.transport.service.TransportService.trip(server, person.trip);
        if (trip == null) { person.trip = null; person.destination = ""; person.lastRoutineSlot = -1; state.changed(); return; }
        String status = trip.status().name();
        if (status.equals("ARRIVED") || status.equals("COMPLETED")) {
            person.location = person.destination; person.destination = ""; person.trip = null; person.position = null;
            if (person.routine == Routine.EVACUATING) person.routine = Routine.SHELTERED;
            state.changed();
        } else if (status.equals("CANCELLED") || status.equals("FAILED")) {
            person.destination = ""; person.trip = null; person.lastRoutineSlot = -1; state.changed();
        }
    }

    /** An identity has one view UUID. No view creates another biography, wallet, or native Hunter profile. */
    private static void materialize(MinecraftServer server, CityLifeState state, Civilian person, InfrastructurePlan plan) {
        if(NativeRegionalFoodFreight.receiverReserved(server,person.id)){retainRegionalFreightBody(server,state,person);return;}
        if(CityDisasterService.nativeRegionalRoadsideResponder(server.overworld(),state,person)){
            retainNativeRoadsideBody(server,state,person);return;
        }
        ServerLevel level = server.overworld();
        Set<UUID> active = MATERIALIZED.computeIfAbsent(server, ignored -> new java.util.LinkedHashSet<>());
        Entity existing = level.getEntity(person.id);
        // A hidden section is still the native owner. Do not allocate a speculative second body.
        if(existing==null&&knownView(level,person.id)){active.add(person.id);return;}
        if (existing != null && (!(existing instanceof Villager) || !existing.getPersistentData().getBoolean(CIVILIAN_TAG))) return;
        var location = plan.facility(person.location).orElse(null);
        if(nativeLocalPending(person,plan)){
            if(existing==null&&state.density>0&&location!=null){
                // First publication is at the original premises; later
                // publication uses only the last observed saved position.
                // Never replace an unavailable position with the destination.
                var employer=plan.facility(person.destination).orElse(null);
                // The first body still starts at its original home. An
                // arbitrary room point must not strand it outside the same
                // 96-block body/target limit that owns the actual walk.
                var at=person.position==null?activityPoint(level,location,person.id,null,
                        candidate->employer!=null&&Vec3.atBottomCenterOf(candidate).distanceToSqr(Vec3.atBottomCenterOf(employer.entrance()))
                            <=NATIVE_LOCAL_WALK*NATIVE_LOCAL_WALK)
                        :new BlockPos(person.position.x(),person.position.y(),person.position.z());
                active.removeIf(id->!knownView(level,id));
                if(at!=null&&active.size()<state.density
                        &&(person.position==null?safeSpawn(level,at,null):safeNativeSavedCell(level,at))
                        &&HunterCityTravel.nearPlayer(level,Vec3.atBottomCenterOf(at),96))
                    existing=createView(level,person,at,null);
            }
            if(existing instanceof Villager walker&&walker.isAlive()){
                active.add(person.id);nativeLocalWalk(level,state,person,plan,walker);
            }
            return;
        }
        if(person.trip!=null&&existing==null&&state.density>0){
            var transport=com.huntersandgates.transport.service.TransportService.state(server);
            var ticket=transport==null?null:transport.trip(person.trip);
            var route=ticket==null?null:transport.route(ticket.currentRoute());
            if(ticket!=null&&!ticket.terminal()&&!ticket.materialized()&&route!=null
                    &&route.mode()==com.huntersandgates.transport.service.TransportState.Mode.WALK){
                var origin=plan.facility(route.origin()).orElse(null);
                var transfer=CityGrowthRoadTransfer.unobservedOrigin(level,transport,ticket);
                BlockPos spawn=transfer!=null?BlockPos.containing(transfer):person.position==null?origin==null?null:origin.entrance():new BlockPos(person.position.x(),person.position.y(),person.position.z());
                if(ticket.elapsed()>0){var progress=com.huntersandgates.transport.service.TransportService.currentRoadPosition(server,person.trip).orElse(null);if(progress!=null)spawn=BlockPos.containing(progress);}
                active.removeIf(id->!knownView(level,id));
                if(spawn!=null&&active.size()<state.density&&HunterCityTravel.nearPlayer(level,Vec3.atBottomCenterOf(spawn),96)){
                    if(!safeSpawn(level,spawn,null)){Vec3 safe=HunterCityTravel.safeExit(level,Vec3.atBottomCenterOf(spawn));spawn=safe==null?null:BlockPos.containing(safe);}
                    if(spawn!=null)existing=createView(level,person,spawn,person.trip);
                }
            }
        }
        if(person.trip!=null&&existing instanceof Villager traveler&&validPassenger(level,existing,person)){
            person.position=new Position(existing.getBlockX(),existing.getBlockY(),existing.getBlockZ());
            person.health=Math.clamp((int)Math.ceil(traveler.getHealth()),1,20);
            if(existing.isPassenger()){active.add(person.id);return;}
            if(state.density==0||!HunterCityTravel.nearPlayer(level,existing.position(),96)){discardView(server,person);return;}
            active.add(person.id);
            var ticket=com.huntersandgates.transport.service.TransportService.trip(server,person.trip);
            if(walkPhysical(level,traveler,person))return;
            if(!ticket.materialized()){
                var service=com.huntersandgates.transport.service.TransportService.state(server).route(ticket.currentRoute());
                if(service!=null&&net.neoforged.fml.ModList.get().isLoaded("mtr")
                        &&com.huntersandgates.transport.service.MtrJourneyServer.nativeMode(service.mode())){
                    var network=com.huntersandgates.transport.service.RailInfrastructureServer.planFor(level).orElse(null);
                    var stop=network==null?null:network.stop(service.origin()).orElse(null);
                    if(stop!=null)HunterCityTravel.navigateTransit(level,traveler,stop.boarding());
                    return;
                }
                var origin=service==null?null:plan.facility(service.origin()).orElse(null);
                if(origin!=null&&level.hasChunkAt(origin.entrance())){
                    Vec3 point=Vec3.atBottomCenterOf(origin.entrance());
                    if(!com.huntersandgates.transport.roads.RoadFurnitureServer.mayCross(level,traveler.position(),point))traveler.getNavigation().stop();
                    else if(traveler.distanceToSqr(point)>4){traveler.setNoAi(false);traveler.getNavigation().moveTo(point.x,point.y,point.z,.8);}
                }
            }
            return;
        }
        // A visible responder is already at a real scene. The remote station
        // may unload after the worker leaves; it does not own the scene's view.
        if(person.trip==null&&state.density>0&&existing instanceof Villager responder&&responder.isAlive()
                &&level.hasChunkAt(responder.blockPosition())&&HunterCityTravel.nearPlayer(level,responder.position(),64)
                &&(CityDisasterService.physicalResponse(level,state,person,responder)
                    ||CityRepairCrew.physicalResponse(level,state,person,responder)
                    ||CityDevelopment.physicalResponse(level,state,person,responder)
                    ||MunicipalRegionalProduction.physicalResponse(level,state,person,responder)
                    ||CityHousingDemand.physicalResponse(level,state,person,responder))){
            active.add(person.id);
            person.position=new Position(responder.getBlockX(),responder.getBlockY(),responder.getBlockZ());
            person.health=Math.clamp((int)Math.ceil(responder.getHealth()),1,20);
            return;
        }
        if (location == null || person.trip != null || state.density == 0) { discardView(server, person); return; }
        BlockPos destination = location.entrance();
        Vec3 actualPosition=existing==null?Vec3.atCenterOf(destination):existing.position();
        boolean nearby = level.players().stream().anyMatch(p -> !p.isSpectator() && p.distanceToSqr(actualPosition) <= 64 * 64);
        if (!nearby || !level.hasChunkAt(destination)) { discardView(server, person); return; }
        if (existing instanceof Villager villager) {
            active.add(person.id);
            person.position = new Position(villager.getBlockX(), villager.getBlockY(), villager.getBlockZ());
            person.health = Math.clamp((int)Math.ceil(villager.getHealth()), 1, 20);
            BlockPos counterPoint=CityCounterActivity.destination(level,state,location,person,villager);
            boolean nativeRoutine=nativePedestrianPremises(level,state,person.location);
            // An indoor room must not move an original native employee out
            // of the same body/target envelope used by its next home/work
            // walk. The actual counter remains authoritative when present;
            // an unavailable counter holds instead of selecting another.
            BlockPos workplacePoint=counterPoint==null?activityPoint(level,location,person.id,villager,
                    candidate->!nativeRoutine||nativeRoutineCell(plan,person,candidate)):counterPoint;
            if(nativeRoutine&&workplacePoint!=null&&!nativeRoutineCell(plan,person,workplacePoint)){
                villager.getNavigation().stop();return;
            }
            double arrivalDistance=counterPoint==null?4:1;
            if(workplacePoint!=null&&!com.huntersandgates.transport.roads.RoadFurnitureServer.mayCross(level,villager.position(),Vec3.atBottomCenterOf(workplacePoint)))villager.getNavigation().stop();
            else if(workplacePoint!=null&&villager.getNavigation().isDone()&&villager.distanceToSqr(Vec3.atBottomCenterOf(workplacePoint))>arrivalDistance)
                villager.getNavigation().moveTo(workplacePoint.getX()+.5,workplacePoint.getY(),workplacePoint.getZ()+.5,.65);
            return;
        }
        active.removeIf(id -> !knownView(level,id));
        if (active.size() >= state.density) return;
        BlockPos spawn=person.position==null?null:new BlockPos(person.position.x(),person.position.y(),person.position.z());
        if(spawn!=null&&nativePedestrianPremises(level,state,person.location)){
            // A working/resting native resident retains the same observed
            // cell as an in-flight commuter. Canonical upper stair support
            // is legitimate; an unavailable saved cell holds publication
            // instead of substituting another point in the premises.
            if(spawn.distSqr(destination)>128*128||!safeNativeSavedCell(level,spawn))return;
        }else if(spawn==null||spawn.distSqr(destination)>128*128||!safeSpawn(level,spawn,null))
            spawn=activityPoint(level,location,person.id,null);
        if(spawn==null)return;
        Villager villager=createView(level,person,spawn,null);
        if(villager!=null){active.add(person.id);person.position=new Position(spawn.getX(),spawn.getY(),spawn.getZ());}
    }
    private static Villager createView(ServerLevel level,Civilian person,BlockPos spawn,UUID trip){
        if(!mayPublishView(level,person.id,spawn))return null;
        Villager villager = EntityType.VILLAGER.create(level); if (villager == null) return null;
        villager.setUUID(person.id); villager.setCustomName(Component.literal(person.name + " · " + person.job.name().toLowerCase(Locale.ROOT)));
        villager.setCustomNameVisible(false); villager.setPersistenceRequired(); villager.setHealth(person.health);
        villager.setVillagerData(villager.getVillagerData().setProfession(profession(person.job)).setLevel(1));
        villager.setCanPickUpLoot(false); villager.getPersistentData().putBoolean(CIVILIAN_TAG, true);
        if(trip!=null)villager.getPersistentData().putUUID(com.huntersandgates.transport.vehicle.AutomobilityAdapter.TRIP_TAG,trip);
        villager.moveTo(spawn.getX()+.5,spawn.getY(),spawn.getZ()+.5,0,0);
        return level.addFreshEntity(villager)?villager:null;
    }
    public static void tickPhysical(Entity entity){
        if(!(entity instanceof Villager villager)||!(entity.level() instanceof ServerLevel level)||entity.tickCount%10!=0
                ||!entity.getPersistentData().getBoolean(CIVILIAN_TAG))return;
        var state=state(level.getServer());var person=state==null?null:state.civilian(entity.getUUID());
        // A restored working/resting body has the same original movement
        // owner as a commuter. Rebind only the actual loaded original view
        // if vanilla replaced its brain; configure is cached per brain.
        if(person!=null&&person.health>0&&transitBody(level,person.id)==villager)
            configureNativeRoutine(level,state,person,villager,InfrastructureServer.planFor(level).orElse(null));
        if(person!=null&&NativeRegionalFoodFreight.receiverReserved(level.getServer(),person.id)){
            retainRegionalFreightBody(level.getServer(),state,person);return;
        }
        if(person!=null&&CityMedicalResponse.tickDispatchCrew(level,state,person,villager))return;
        if(person!=null&&CityDisasterService.nativeRegionalRoadsideResponder(level,state,person)){
            retainNativeRoadsideBody(level.getServer(),state,person);return;
        }
        if(person!=null&&(CityDisasterService.physicalResponse(level,state,person,villager)
                ||CityRepairCrew.physicalResponse(level,state,person,villager)
                ||CityDevelopment.physicalResponse(level,state,person,villager)
                ||MunicipalRegionalProduction.physicalResponse(level,state,person,villager)
                    ||CityHousingDemand.physicalResponse(level,state,person,villager))){state.changed();SocietyServices.changed(level.getServer());return;}
        var plan=person==null?null:InfrastructureServer.planFor(level).orElse(null);
        if(person!=null&&nativeLocalPending(person,plan)){
            nativeLocalWalk(level,state,person,plan,villager);state.changed();SocietyServices.changed(level.getServer());return;
        }
        if(person==null||person.health<=0||person.trip==null||!validPassenger(level,entity,person))return;
        if(walkPhysical(level,villager,person)){state.changed();SocietyServices.changed(level.getServer());}
    }
    /** Returns true for a walking leg even while a signal, departure or loaded terrain makes it wait. */
    private static boolean walkPhysical(ServerLevel level,Villager body,Civilian person){
        var transport=com.huntersandgates.transport.service.TransportService.state(level.getServer());
        var ticket=transport==null||person.trip==null?null:transport.trip(person.trip);
        var route=ticket==null?null:transport.route(ticket.currentRoute());
        if(ticket==null||ticket.terminal()||route==null||route.mode()!=com.huntersandgates.transport.service.TransportState.Mode.WALK)return false;
        if(body.isPassenger()||ticket.materialized())return true;
        person.position=new Position(body.getBlockX(),body.getBlockY(),body.getBlockZ());
        var destination=InfrastructureServer.facility(level,route.destination()).orElse(null);
        if(destination==null||!InfrastructureServer.isReady(level,destination.id())||com.huntersandgates.transport.service.TransportService.clock(level.getServer())<ticket.departureCycle())return true;
        body.setNoAi(false);
        Vec3 point=Vec3.atBottomCenterOf(destination.entrance());
        Vec3 waypoint=CityWalking.waypoint(level,body,ticket,point);
        if(body.distanceToSqr(point)<=16){
            body.getNavigation().stop();
            if(com.huntersandgates.transport.service.TransportService.completeWalk(level.getServer(),ticket.actor(),ticket.id())){
                var state=state(level.getServer());updateTrip(level.getServer(),state,person);
                if(person.trip==null)body.getPersistentData().remove(com.huntersandgates.transport.vehicle.AutomobilityAdapter.TRIP_TAG);
            }
        }else HunterCityTravel.navigate(level,body,waypoint);
        return true;
    }
    /** Original native indoor activity retains the existing96-block body
     * bound to both habitual endpoints. This reads the same saved facilities;
     * it does not move a person, extend a walk, change a target or load terrain. */
    private static boolean nativeRoutineCell(InfrastructurePlan plan,Civilian person,BlockPos candidate){
        if(plan==null||person==null||candidate==null)return false;
        var home=plan.facility(person.home).orElse(null);
        if(home==null||!home.nativeStorefront()
                ||Vec3.atBottomCenterOf(candidate).distanceToSqr(Vec3.atBottomCenterOf(home.entrance()))>NATIVE_LOCAL_WALK*NATIVE_LOCAL_WALK)return false;
        if(person.workplace.isEmpty())return true;
        var employer=plan.facility(person.workplace).orElse(null);
        return employer!=null&&employer.nativeStorefront()
                &&Vec3.atBottomCenterOf(candidate).distanceToSqr(Vec3.atBottomCenterOf(employer.entrance()))<=NATIVE_LOCAL_WALK*NATIVE_LOCAL_WALK;
    }
    private static BlockPos activityPoint(ServerLevel level,InfrastructurePlan.Facility facility,UUID identity,Entity ignored){
        return activityPoint(level,facility,identity,ignored,candidate->true);
    }
    private static BlockPos activityPoint(ServerLevel level,InfrastructurePlan.Facility facility,UUID identity,Entity ignored,
            java.util.function.Predicate<BlockPos> eligible){
        List<InfrastructurePlan.Room> rooms=facility.rooms().stream().filter(r->!r.kind().equals("combat_arena")&&!r.kind().equals("runway")).toList();
        int seed=Math.floorMod(identity.hashCode(),10_000);
        for(int attempt=0;attempt<32;attempt++){
            BlockPos candidate;
            if(!rooms.isEmpty()&&attempt<24){var room=rooms.get((seed+attempt)%rooms.size());
                int width=Math.max(1,room.maxX()-room.minX()-1),depth=Math.max(1,room.maxZ()-room.minZ()-1);
                candidate=new BlockPos(room.minX()+1+Math.floorMod(seed*13+attempt*7,width),room.minY(),room.minZ()+1+Math.floorMod(seed*7+attempt*11,depth));
            }else candidate=facility.entrance().relative(facility.facing(),(attempt-24)/3).relative(facility.facing().getClockWise(),(attempt%3)-1);
            if(eligible.test(candidate)&&safeSpawn(level,candidate,ignored))return candidate;
        }
        return eligible.test(facility.entrance())&&safeSpawn(level,facility.entrance(),ignored)?facility.entrance():null;
    }
    /** Reuse the original bounded room candidates. A housing move needs an
     * interior cell and an exact actual native path, within the existing
     * local walking bound. Missing terrain or a blocked room holds the move. */
    static BlockPos housingActivityPoint(ServerLevel level,InfrastructurePlan.Facility facility,UUID identity,Villager body){
        return activityPoint(level,facility,identity,body,candidate->{
            if(!facility.usableBounds().contains(Vec3.atBottomCenterOf(candidate))
                    ||body.distanceToSqr(Vec3.atBottomCenterOf(candidate))>NATIVE_LOCAL_WALK*NATIVE_LOCAL_WALK)return false;
            int minX=Math.min(body.getBlockX(),candidate.getX())-8,maxX=Math.max(body.getBlockX(),candidate.getX())+8;
            int minZ=Math.min(body.getBlockZ(),candidate.getZ())-8,maxZ=Math.max(body.getBlockZ(),candidate.getZ())+8;
            for(int x=Math.floorDiv(minX,16);x<=Math.floorDiv(maxX,16);x++)
                for(int z=Math.floorDiv(minZ,16);z<=Math.floorDiv(maxZ,16);z++)if(!level.hasChunk(x,z))return false;
            var path=body.getNavigation().createPath(candidate,0);
            return path!=null&&path.canReach()&&path.getTarget().equals(candidate)&&path.getEndNode()!=null
                    &&path.getEndNode().asBlockPos().equals(candidate);
        });
    }
    static boolean safeSpawn(ServerLevel level, BlockPos pos,Entity ignored) {
        AABB body=new AABB(pos.getX()+.2,pos.getY(),pos.getZ()+.2,pos.getX()+.8,pos.getY()+1.95,pos.getZ()+.8);
        return level.hasChunkAt(pos) && level.hasChunkAt(pos.above()) && level.hasChunkAt(pos.below())
                && level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),net.minecraft.core.Direction.UP)
                && level.noCollision(ignored,body)&&!level.containsAnyLiquid(body)
                &&level.getEntities(ignored,body,e->e.isAlive()&&e instanceof net.minecraft.world.entity.LivingEntity).isEmpty();
    }
    /** A ready native pedestrian target may stand on one exact canonical
     * upper stair tread. Existing full-support success remains first. This
     * checks a cell, never searches for or chooses a different floor. */
    private static boolean safeNativePedestrianCell(ServerLevel level,BlockPos pos,Entity ignored){
        if(safeSpawn(level,pos,ignored))return true;
        if(!level.hasChunkAt(pos)||!level.hasChunkAt(pos.above())||!level.hasChunkAt(pos.below()))return false;
        var surface=NativePedestrianSupport.straightStairSurface16(level,pos.below());
        if(surface.isEmpty()||surface.getAsInt()!=pos.getY()*16)return false;
        var body=new AABB(pos.getX()+.2,pos.getY(),pos.getZ()+.2,pos.getX()+.8,pos.getY()+1.95,pos.getZ()+.8);
        return level.noCollision(ignored,body)&&!level.containsAnyLiquid(body)
                &&level.getEntities(ignored,body,e->e.isAlive()&&e instanceof net.minecraft.world.entity.LivingEntity).isEmpty();
    }
    /** Native in-flight views may only return at the original recorded cell.
     * A lower-half stair position still collides after integer quantization;
     * no caller may lift that cell to the upper tread or substitute a target. */
    private static boolean safeNativeSavedCell(ServerLevel level,BlockPos savedCell){
        return safeNativePedestrianCell(level,savedCell,null);
    }
    /** A durable cargo reservation can outlive a route or mapping change. It
     * does not itself authorize the additional native stair support policy. */
    private static boolean nativePedestrianPremises(ServerLevel level,CityLifeState city,String facility){
        var plan=InfrastructureServer.planFor(level).orElse(null);
        return plan!=null&&plan.nativePlan()&&plan.fingerprint().equals(city.infrastructureFingerprint())
                &&plan.facility(facility).filter(InfrastructurePlan.Facility::nativeStorefront).isPresent();
    }
    private static VillagerProfession profession(Job job) { return switch (job) {
        case DOCTOR, NURSE, RESEARCHER -> VillagerProfession.CLERIC;
        case TEACHER, STUDENT, INSTRUCTOR -> VillagerProfession.LIBRARIAN;
        case ENGINEER -> VillagerProfession.TOOLSMITH; case COOK -> VillagerProfession.BUTCHER;
        case POLICE, FIREFIGHTER, SOLDIER -> VillagerProfession.ARMORER; case RESOURCE_CLERK -> VillagerProfession.TOOLSMITH; default -> VillagerProfession.NONE;
    }; }
    static void discardView(MinecraftServer server, Civilian person) {
        if(person.health>0&&NativeRegionalFoodFreight.receiverReserved(server,person.id))return;
        if(person.health>0&&CityDisasterService.nativeRegionalRoadsideResponder(server.overworld(),state(server),person))return;
        if(person.health>0&&nativeLocalPending(person,InfrastructureServer.planFor(server.overworld()).orElse(null)))return;
        Entity view = server.overworld().getEntity(person.id);
        if (view != null && view.getPersistentData().getBoolean(CIVILIAN_TAG)) {
            if (view instanceof net.minecraft.world.entity.LivingEntity living && living.isAlive()) person.health = Math.clamp((int)Math.ceil(living.getHealth()),1,20);
            person.position = new Position(view.getBlockX(),view.getBlockY(),view.getBlockZ());
            com.huntersandgates.society.commerce.DutyArmamentService.release(view);
            view.discard();
        }
        Set<UUID> ids = MATERIALIZED.get(server); if (ids != null&&!knownView(server.overworld(),person.id)) ids.remove(person.id);
    }
    public static void joined(ServerLevel level, Entity entity) {
        if(entity.getPersistentData().hasUUID("hs_gate_break_id")){
            var tag=entity.getPersistentData();
            observedGateBreak(level,tag.getUUID("hs_gate_break_id"),new BlockPos(tag.getInt("hs_gate_break_origin_x"),tag.getInt("hs_gate_break_origin_y"),tag.getInt("hs_gate_break_origin_z")));
        }
        if (!entity.getPersistentData().getBoolean(CIVILIAN_TAG)) return;
        CityLifeState state = state(level.getServer());
        Civilian person = state == null ? null : state.civilian(entity.getUUID());
        if (person == null || person.health <= 0 || person.trip != null&&!validPassenger(level,entity,person) || !level.dimension().equals(Level.OVERWORLD)) { entity.discard(); return; }
        if(entity instanceof Villager villager){villager.setHealth(person.health);villager.setCustomName(Component.literal(person.name+" · "+person.job.name().toLowerCase(Locale.ROOT)));
            villager.setVillagerData(villager.getVillagerData().setProfession(profession(person.job)).setLevel(1));villager.setCanPickUpLoot(false);
            // Native storefront commuters use the original CityLife schedule.
            // Legacy city residents retain ordinary vanilla sleep and jobs;
            // their worksite-specific behavior remains owned by its service.
            configureNativeRoutine(level,state,person,villager,InfrastructureServer.planFor(level).orElse(null));}
        MATERIALIZED.computeIfAbsent(level.getServer(), ignored -> new java.util.LinkedHashSet<>()).add(person.id);
    }
    public static void leaving(ServerLevel level,Entity entity){
        if(!(entity instanceof Villager civilian)||!entity.getPersistentData().getBoolean(CIVILIAN_TAG))return;
        var state=state(level.getServer());var person=state==null?null:state.civilian(entity.getUUID());
        if(person!=null){person.position=new Position(entity.getBlockX(),entity.getBlockY(),entity.getBlockZ());
            person.health=Math.clamp((int)Math.ceil(civilian.getHealth()),0,20);
            CityWorkCargoRecovery.confirmedDeath(level,state,person,civilian);
            state.changed();SocietyServices.changed(level.getServer());}
        // NeoForge also fires this event on visibility loss, before native section retirement.
        // Retain that ownership in the density cap until the native UUID is actually released.
        var active=MATERIALIZED.get(level.getServer());if(active!=null&&!knownView(level,entity.getUUID()))active.remove(entity.getUUID());
    }
    /** Same-call proof handed to the original native road owner at its actual
     * destination. It is neither a saved arrival nor a replacement body. Native
     * dismount must finish before any passenger fare can be settled. */
    public static final class NativeRoadArrival {
        private final ServerLevel level;
        private final CityLifeState city;
        private final Civilian person;
        private final TransportState transport;
        private final TransportState.Trip ticket;
        private final TransportState.Route route;
        private final TransportState.Vehicle registration;
        private final Entity vehicle;
        private final Villager body;
        private final UUID primary;
        private final String location;
        private Vec3 nativeExit;
        private boolean completed;

        private NativeRoadArrival(ServerLevel level,CityLifeState city,Civilian person,TransportState transport,
                                  TransportState.Trip ticket,TransportState.Route route,TransportState.Vehicle registration,
                                  Entity vehicle,Villager body,UUID primary){
            this.level=level;this.city=city;this.person=person;this.transport=transport;this.ticket=ticket;
            this.route=route;this.registration=registration;this.vehicle=vehicle;this.body=body;
            this.primary=primary;this.location=person.location;
        }
        private boolean owners(){
            return !completed&&state(level.getServer())==city&&TransportService.state(level.getServer())==transport
                    &&city.civilian(person.id)==person&&person.health>0&&ticket.id().equals(person.trip)
                    &&route.destination().equals(person.destination)&&location.equals(person.location)
                    &&body.level()==level&&vehicle.level()==level&&body.isAlive()&&!body.isRemoved()&&!vehicle.isRemoved()
                    &&level.getEntity(person.id)==body&&level.getEntity(registration.entityId())==vehicle
                    &&body.getPersistentData().getBoolean(CIVILIAN_TAG)
                    &&body.getPersistentData().hasUUID(AutomobilityAdapter.TRIP_TAG)
                    &&ticket.id().equals(body.getPersistentData().getUUID(AutomobilityAdapter.TRIP_TAG))
                    &&vehicle.getPersistentData().hasUUID(AutomobilityAdapter.VEHICLE_TAG)
                    &&registration.id().equals(vehicle.getPersistentData().getUUID(AutomobilityAdapter.VEHICLE_TAG))
                    &&vehicle.getPersistentData().hasUUID(AutomobilityAdapter.TRIP_TAG)
                    &&primary.equals(vehicle.getPersistentData().getUUID(AutomobilityAdapter.TRIP_TAG));
        }
        private boolean pending(){
            return owners()&&ticket.equals(transport.trip(ticket.id()))&&route.equals(transport.route(ticket.currentRoute()))
                    &&registration.equals(transport.vehicle(registration.id()));
        }
        private boolean detached(){
            return nativeExit!=null&&!body.isPassenger()&&!vehicle.getPassengers().contains(body)
                    &&body.position().equals(nativeExit)&&level.hasChunkAt(body.blockPosition());
        }
        private boolean attendedTaxiEntrance(){
            if(route.mode()!=TransportState.Mode.TAXI)return true;
            var destination=InfrastructureServer.facility(level,route.destination()).orElse(null);
            return destination!=null&&nativeExit!=null
                    &&nativeExit.distanceToSqr(Vec3.atBottomCenterOf(destination.entrance()))<=16;
        }
        /** An actual cancelled EntityMountEvent leaves the original ticket,
         * passenger marker and vehicle available to the existing boarding retry. */
        public boolean dismount(){
            CountryServer.requireThread(level.getServer());
            if(nativeExit!=null||!pending()||body.getVehicle()!=vehicle||!vehicle.getPassengers().contains(body))return false;
            body.stopRiding(); // Original LivingEntity/vehicle collision-aware dismount; no position write here.
            if(body.isPassenger()||vehicle.getPassengers().contains(body))return false;
            nativeExit=body.position();
            return readyToComplete();
        }
        public boolean readyToComplete(){
            CountryServer.requireThread(level.getServer());
            return pending()&&detached()&&attendedTaxiEntrance();
        }
        /** Called immediately after the original pure complete-all loop, before
         * any other native passenger callback. Only its exact new final receipt
         * can release this same body back to the existing civilian owner. */
        public boolean complete(long cycle){
            CountryServer.requireThread(level.getServer());
            var expected=new TransportState.Trip(ticket.id(),ticket.actor(),ticket.purpose(),ticket.origin(),ticket.destination(),
                    ticket.routes(),ticket.leg(),TransportState.Status.ARRIVED,ticket.createdCycle(),ticket.departureCycle(),cycle,
                    route.duration(),ticket.paid(),ticket.refundable()-Math.min(ticket.refundable(),route.fare()),null,
                    ticket.cargo(),false,cycle);
            var currentVehicle=transport.vehicle(registration.id());
            if(!owners()||!detached()||!attendedTaxiEntrance()||!expected.equals(transport.trip(ticket.id()))||!route.equals(transport.route(ticket.currentRoute()))
                    ||currentVehicle==null||!registration.entityId().equals(currentVehicle.entityId())
                    ||!registration.model().equals(currentVehicle.model()))return false;
            completed=true;
            body.setNoAi(false);
            body.getPersistentData().remove(AutomobilityAdapter.TRIP_TAG);
            person.location=route.destination();person.destination="";person.trip=null;
            person.position=new Position(body.getBlockX(),body.getBlockY(),body.getBlockZ());
            person.health=Math.clamp((int)Math.ceil(body.getHealth()),1,20);
            if(person.routine==Routine.EVACUATING)person.routine=Routine.SHELTERED;
            MATERIALIZED.computeIfAbsent(level.getServer(),ignored->new java.util.LinkedHashSet<>()).add(person.id);
            city.changed();SocietyServices.changed(level.getServer());return true;
        }
    }

    /** Only an existing final, materialized road seat with the actual native
     * passenger edge can prepare a handoff. Offscreen terminal receipts, crew
     * assignments and transfer legs cannot manufacture one. */
    public static NativeRoadArrival prepareRoadArrival(ServerLevel level,TransportState transport,TransportState.Trip ticket,
                                                       Entity vehicle,Entity passenger){
        CountryServer.requireThread(level.getServer());
        if(!level.dimension().equals(Level.OVERWORLD)||transport==null||TransportService.state(level.getServer())!=transport
                ||ticket==null||!ticket.equals(transport.trip(ticket.id()))||ticket.actor().kind()!=TransportState.ActorKind.CIVILIAN
                ||ticket.terminal()||!ticket.materialized()||ticket.leg()+1!=ticket.routes().size()
                ||!(passenger instanceof Villager body)||vehicle==null
                ||!BuiltInRegistries.ENTITY_TYPE.getKey(vehicle.getType()).equals(ResourceLocation.parse("automobility:automobile")))return null;
        var city=state(level.getServer());var person=city==null?null:city.civilian(ticket.actor().id());
        var route=transport.route(ticket.currentRoute());var registration=transport.vehicle(ticket.vehicle());
        if(person==null||route==null||registration==null||!route.destination().equals(ticket.destination())
                ||!ticket.actor().id().equals(body.getUUID())||!registration.entityId().equals(vehicle.getUUID())
                ||!roadSeat(transport,ticket,registration)||body.getVehicle()!=vehicle||!vehicle.getPassengers().contains(body)
                ||!vehicle.getPersistentData().hasUUID(AutomobilityAdapter.TRIP_TAG))return null;
        UUID primary=vehicle.getPersistentData().getUUID(AutomobilityAdapter.TRIP_TAG);
        var first=transport.trip(primary);
        if(TransportState.sharedRoad(registration)){
            if(first==null||!roadSeat(transport,first,registration)||!first.currentRoute().equals(ticket.currentRoute())
                    ||first.departureCycle()!=ticket.departureCycle())return null;
        }else if(!primary.equals(ticket.id()))return null;
        var handoff=new NativeRoadArrival(level,city,person,transport,ticket,route,registration,vehicle,body,primary);
        return handoff.pending()?handoff:null;
    }

    /** Native automobiles may collect nearby mobs themselves. A registered city vehicle
     * may collect this original civilian only for its current authoritative seat or crew duty. */
    static boolean mayBoardRoadVehicle(ServerLevel level,Entity rider,Entity vehicle){
        if(!(rider instanceof Villager body)||!body.getPersistentData().getBoolean(CIVILIAN_TAG)||vehicle==null
                ||!BuiltInRegistries.ENTITY_TYPE.getKey(vehicle.getType()).equals(ResourceLocation.parse("automobility:automobile")))return true;
        var transport=TransportService.state(level.getServer());
        var tag=vehicle.getPersistentData();
        TransportState.Vehicle registration;
        if(tag.hasUUID(AutomobilityAdapter.VEHICLE_TAG)){
            registration=transport==null?null:transport.vehicle(tag.getUUID(AutomobilityAdapter.VEHICLE_TAG));
            if(registration==null)return false;
        }else{
            // Original registered native views can predate the optional vehicle marker.
            registration=transport==null?null:transport.vehicles().stream()
                    .filter(v->v.entityId().equals(vehicle.getUUID())).findFirst().orElse(null);
            if(registration==null)return true; // Unmanaged native vehicles retain their own rules.
        }
        var city=state(level.getServer());var person=city==null?null:city.civilian(body.getUUID());
        if(person==null||person.health()<=0||!body.isAlive()||body.isRemoved()||vehicle.isRemoved()
                ||body.level()!=level||vehicle.level()!=level||level.getEntity(body.getUUID())!=body
                ||!registration.entityId().equals(vehicle.getUUID())||level.getEntity(registration.entityId())!=vehicle)return false;
        var ticket=person.trip()==null?null:transport.trip(person.trip());
        if(validPassenger(level,body,person)&&roadSeat(transport,ticket,registration))return true;
        var crew=transport.activeMedicalCrew(person.id());
        return person.trip()==null&&registration.model().equals("huntersgates:ambulance")
                &&roadSeat(transport,crew,registration)&&CityMedicalResponse.assignedCrew(crew,body);
    }
    private static boolean roadSeat(TransportState transport,TransportState.Trip ticket,TransportState.Vehicle vehicle){
        if(ticket==null||ticket.terminal()||!ticket.materialized()||!vehicle.id().equals(ticket.vehicle())
                ||vehicle.status()!=TransportState.VehicleStatus.TRAVELLING)return false;
        var route=transport.route(ticket.currentRoute());
        return route!=null&&(route.mode()==TransportState.Mode.TAXI||route.mode()==TransportState.Mode.BUS||route.mode()==TransportState.Mode.CAR)
                &&(TransportState.sharedRoad(vehicle)||ticket.id().equals(vehicle.trip()));
    }
    private static boolean validPassenger(ServerLevel level,Entity entity,Civilian person){
        String marker=com.huntersandgates.transport.vehicle.AutomobilityAdapter.TRIP_TAG;
        if(person.trip==null||!entity.getPersistentData().hasUUID(marker)||!person.trip.equals(entity.getPersistentData().getUUID(marker)))return false;
        var trip=com.huntersandgates.transport.service.TransportService.trip(level.getServer(),person.trip);
        return trip!=null&&!trip.terminal()&&trip.actor().kind()==com.huntersandgates.transport.service.TransportState.ActorKind.CIVILIAN&&trip.actor().id().equals(person.id);
    }
    public static void injured(ServerLevel level, net.minecraft.world.entity.LivingEntity entity) {
        if (!entity.getPersistentData().getBoolean(CIVILIAN_TAG)) return;
        CityLifeState state = state(level.getServer()); Civilian person = state == null ? null : state.civilian(entity.getUUID());
        if (person == null) return;
        person.health = Math.clamp((int)Math.ceil(entity.getHealth()),0,20);
        if (person.health == 0) { person.routine = Routine.DECEASED; person.trip = null; }
        else if (person.health < 16) { person.recoveryUntil = safeAdd(cycle(level.getServer()),1); person.routine = Routine.RECOVERING; person.lastRoutineSlot = -1; }
        state.changed(); SocietyServices.changed(level.getServer());
    }

    public static Outcome purchase(ServerPlayer player, String id, long expectedVersion) {
        CityLifeState state = state(player.server); Property p = state == null ? null : state.property(id);
        if (p == null || !InfrastructureServer.isReady(player.server.overworld(), id)) return fail("This furnished property is not ready.");
        if (p.version != expectedVersion || !p.listed || p.owner.kind() != OwnerKind.PUBLIC || p.price < 1 || p.renter != null&&p.rentalUntil>cycle(player.server))
            return fail("This listing has changed or is no longer available.");
        if (state.publicBalance(p.country) > CityLifeState.MAX_MONEY - p.price || state.externalInflow > CityLifeState.MAX_MONEY - p.price)
            return fail("The property account cannot receive this payment.");
        if (!PlayerGuildFunds.spend(player,p.price)) return fail("The completed property costs " + p.price + money(player, " Credits."));
        state.creditPublic(p.country,p.price); p.owner = Owner.player(player.getUUID()); p.listed = false;
        p.renter=null;p.rentalUntil=-1;
        p.guests.clear(); p.locked = true; p.version++; state.changed(); SocietyServices.changed(player.server);
        giveKeycard(player,p);
        return ok("Purchased " + p.address + ". The existing furnished building and storage are yours.",id);
    }
    public static Outcome sell(ServerPlayer player, String id, long expectedVersion) {
        CityLifeState state = state(player.server); Property p = state == null ? null : state.property(id);
        if (p == null || p.version != expectedVersion || !p.mayManage(player.getUUID()) || p.renter != null&&p.rentalUntil>cycle(player.server))
            return fail("Only the current owner can sell a property without an active rental.");
        long price = p.price * 4 / 5;
        if (price < 1 || state.publicBalance(p.country) < price || state.externalOutflow > CityLifeState.MAX_MONEY - price
                || PlayerGuildFunds.balance(player) > CityLifeState.MAX_MONEY - price) return fail("The estate service cannot fund that sale now.");
        if (!PlayerGuildFunds.add(player,price)) return fail("Your native wallet could not receive the sale price.");
        state.spendPublic(p.country,price); p.owner = Owner.publicOwner(p.country); p.listed = true; p.guests.clear(); p.locked = true;
        p.renter=null;p.rentalUntil=-1;
        p.version++; state.changed(); SocietyServices.changed(player.server);
        return ok("Sold for " + price + money(player, " Credits. Ownership of the building and its remaining contents transferred together."),id);
    }
    public static Outcome rent(ServerPlayer player, String id, int days, long expectedVersion) {
        CityLifeState state = state(player.server); Property p = state == null ? null : state.property(id); long cycle = cycle(player.server);
        if (p == null || !InfrastructureServer.isReady(player.server.overworld(),id) || p.version != expectedVersion || days < 1 || days > 30
                || p.nightlyRent < 1 || p.owner.kind() != OwnerKind.PUBLIC || p.renter != null && p.rentalUntil > cycle)
            return fail("Choose an available furnished rental for 1–30 society days.");
        long fee = p.nightlyRent * days;
        if (cycle > Long.MAX_VALUE-days || state.publicBalance(p.country) > CityLifeState.MAX_MONEY-fee
                || state.externalInflow > CityLifeState.MAX_MONEY-fee || !PlayerGuildFunds.spend(player,fee)) return fail("This stay costs " + fee + money(player, " Credits."));
        state.creditPublic(p.country,fee); p.renter = player.getUUID(); p.rentalUntil = cycle + days; p.version++;
        state.changed(); SocietyServices.changed(player.server); giveKeycard(player,p);
        return ok("Rental access lasts until society day " + p.rentalUntil + ". Stored belongings are never deleted when the stay ends.",id);
    }
    /** Exact property version and explicit membership change from a phone quote. */
    public static Outcome accessQuoted(ServerPlayer player,String id,long version,UUID guest,boolean allow){
        CountryServer.requireThread(player.server);
        var state=state(player.server);var p=state==null?null:state.property(id);
        var plan=InfrastructureServer.planFor(player.server.overworld()).orElse(null);
        if(player.server.getPlayerList().getPlayer(player.getUUID())!=player||!player.isAlive()||player.isRemoved()||player.isSpectator()
                ||p==null||plan==null||!plan.fingerprint().equals(state.infrastructureFingerprint())
                ||!InfrastructureServer.isReady(player.server.overworld(),id)||plan.facility(id).isEmpty()
                ||p.version!=version||version==Long.MAX_VALUE||!p.mayManage(player.getUUID())||guest==null||guest.equals(player.getUUID())
                ||p.guests.contains(guest)==allow||allow&&player.server.getPlayerList().getPlayer(guest)==null)
            return fail("The property owner, version or named guest permission changed.");
        return access(player,id,guest,allow);
    }
    public static Outcome access(ServerPlayer player,String id,UUID guest,boolean allow) {
        CityLifeState state = state(player.server);
        if (state == null || !state.grant(player.getUUID(),id,guest,allow)) return fail("Only the property owner can change a guest's access; at most 32 guests are supported.");
        SocietyServices.changed(player.server); return ok(allow ? "Guest access granted." : "Guest access revoked.",id);
    }
    public static boolean mayUse(ServerPlayer player, BlockPos position, boolean alterBuilding) {
        CityLifeState state = state(player.server); if (state == null) return true;
        var plan = InfrastructureServer.planFor(player.serverLevel()).orElse(null); if (plan == null) return true;
        var facility = plan.at(position.getX(),position.getY(),position.getZ()).orElse(null); if (facility == null) return true;
        if(facility.publicPassage(position))return !alterBuilding;
        if(!alterBuilding&&position.equals(facility.terminal()))return true;
        Property property = state.property(facility.id()); if (property == null) return false;
        return alterBuilding ? property.mayManage(player.getUUID()) : property.mayEnter(player.getUUID(),cycle(player.server));
    }
    public static boolean canUseGarage(ServerPlayer player,String id){
        if(InfrastructureServer.facility(player.server.overworld(),id).map(com.huntersandgates.city.infrastructure.InfrastructurePlan.Facility::nativeParking).orElse(false))return false;
        CityLifeState state=state(player.server);Property property=state==null?null:state.property(id);
        if(property==null||!Set.of("GARAGE","PARKING","HANGAR","SERVICE_AREA","DEALERSHIP","MANSION","PENTHOUSE").contains(property.kind)
                ||!InfrastructureServer.isReady(player.server.overworld(),id))return false;
        return property.mayEnter(player.getUUID(),cycle(player.server));
    }
    public static Outcome install(ServerPlayer player,String id,Equipment equipment,Grade grade) {
        CityLifeState state = state(player.server); Property property = state == null ? null : state.property(id);
        var facility = InfrastructureServer.facility(player.server.overworld(),id).orElse(null);
        if (property == null || facility == null || !property.mayManage(player.getUUID()) || !facility.kind().training()
                || !InfrastructureServer.isReady(player.server.overworld(),id)) return fail("Buy a completed private training facility before installing equipment.");
        if (grade.ordinal() > property.grade.ordinal()+1) return fail("Install facility containment one grade at a time.");
        if (property.equipment.contains(equipment) && grade.ordinal() <= property.grade.ordinal()) return fail("This equipment and containment grade are already installed.");
        long fee = (grade.ordinal()+1L)*1_000;
        if (state.publicBalance(property.country)>CityLifeState.MAX_MONEY-fee || state.externalInflow>CityLifeState.MAX_MONEY-fee || !PlayerGuildFunds.spend(player,fee)) return fail("The professional installation costs " + fee + money(player, " Credits."));
        state.creditPublic(property.country,fee); property.equipment.add(equipment);
        if (grade.ordinal()>property.grade.ordinal()) property.grade=grade;
        property.version++; state.changed(); SocietyServices.changed(player.server);
        return ok("Equipment installed in the existing reserved room. Facility containment: " + property.grade + ".",id);
    }
    /** An offscreen native specialist buys a finite amount from an actual staffed
     * registered workshop. Cross-ledger gold is explicitly recorded as city inflow. */
    public static boolean purchaseWorkshopSupply(MinecraftServer server,UUID smithId,Good good,int count){
        CountryServer.requireThread(server);
        if(good==null||!good.workshopSupply()||count<1||count>8)return false;
        var services=SocietyServices.state(server);
        var plan=InfrastructureServer.planFor(server.overworld()).orElse(null);
        if(services==null||plan==null)return false;
        var state=services.cityLife();if(!plan.fingerprint().equals(state.infrastructureFingerprint()))return false;
        var data=SocietyServices.nativeData(server);var smith=data.getHunterProfile(smithId);var life=services.life().person(smithId);
        if(smith==null||smith.status!=com.nexshey.huntersociety.data.HunterLifeStatus.ACTIVE||smith.retirementRequested
                ||smith.injuryDaysRemaining>0||!smith.isOperationallyIdle()||life==null||!life.active()||life.dead()
                ||life.career()!=com.huntersandgates.society.life.LifeState.Career.BLACKSMITH||life.country()<0)return false;
        long price=good.price()*count;
        if(smith.marketGold<0||smith.marketGold/4<price||state.externalInflow>CityLifeState.MAX_MONEY-price)return false;
        for(var shop:state.businesses.values()){
            var property=state.property(shop.facility);
            if(property==null||!property.kind.equals("WORKSHOP")||property.country!=life.country()
                    ||property.owner.kind()==OwnerKind.PLAYER||property.locked
                    ||!InfrastructureServer.isReady(server.overworld(),shop.facility)||plan.facility(shop.facility).isEmpty()
                    ||shop.stock.getOrDefault(good,0)<count||shop.cash>CityLifeState.MAX_MONEY-price||shop.totalSales>Long.MAX_VALUE-price)continue;
            boolean staffed=shop.employees.stream().map(state::civilian).anyMatch(c->c!=null&&c.health>0&&c.trip==null
                    &&c.routine==Routine.WORKING&&shop.facility.equals(c.location)&&shop.facility.equals(c.workplace));
            if(!staffed)continue;
            smith.marketGold-=price;shop.cash+=price;shop.totalSales+=price;shop.stock.put(good,shop.stock.get(good)-count);
            state.externalInflow+=price;state.changed();data.setDirty();return true;
        }
        return false;
    }
    public static List<ShopOffer> shopOffers(MinecraftServer server,String id){
        CityLifeState state=state(server);Business shop=state==null?null:state.business(id);if(shop==null||state.ordinaryRetailRepairPending(id))return List.of();
        if(!MunicipalPowerService.reading(server,id).available()||!MunicipalWaterService.reading(server,id).available())return List.of();
        return shop.stock.entrySet().stream().map(e->new ShopOffer(e.getKey().name().toLowerCase(Locale.ROOT),e.getKey().label(),e.getKey().item(),e.getKey().price(),e.getValue())).toList();
    }
    public static Outcome buyGoods(ServerPlayer player,String id,String offer,int count){
        CountryServer.requireThread(player.server);
        CityLifeState state=state(player.server);Business shop=state==null?null:state.business(id);Good good;
        Property property=state==null?null:state.property(id);
        try{good=Good.valueOf(offer.toUpperCase(Locale.ROOT));}catch(IllegalArgumentException ex){return fail("Choose an advertised shop item.");}
        if(!player.isAlive()||player.isRemoved()||player.isSpectator()||shop==null||property==null
                ||!Set.of("SHOP","SUPERMARKET","RESTAURANT").contains(property.kind)||!good.admitted(property.kind)
                ||!property.mayEnter(player.getUUID(),cycle(player.server))||!nearService(player,id)
                ||count<1||count>16||shop.stock.getOrDefault(good,0)<count)return fail("That shop does not have the requested stock available.");
        if(state.ordinaryRetailRepairPending(id))return fail("Ordinary retail is paused while public repairs await inspection or restoration.");
        var power=MunicipalPowerService.reading(player.server,id);
        if(!power.available())return fail("Ordinary retail temporarily unavailable: "+power.status().message());
        var water=MunicipalWaterService.reading(player.server,id);
        if(!water.available())return fail("Ordinary retail temporarily unavailable: "+water.status().message());
        var item=net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(good.item()));
        if(item==Items.AIR||count>new ItemStack(item).getMaxStackSize())return fail("The original shop item is unavailable.");
        int slot=player.getInventory().getFreeSlot();if(slot<0)return fail("Keep one inventory slot empty for the complete purchase.");
        long cost=good.price()*count;if(shop.cash>CityLifeState.MAX_MONEY-cost||shop.totalSales>Long.MAX_VALUE-cost
                ||state.externalInflow>CityLifeState.MAX_MONEY-cost||!PlayerGuildFunds.spend(player,cost))return fail("This purchase costs "+cost+money(player, " Credits."));
        player.getInventory().setItem(slot,new ItemStack(item,count));shop.stock.put(good,shop.stock.get(good)-count);shop.cash+=cost;shop.totalSales+=cost;
        state.externalInflow+=cost;state.changed();SocietyServices.changed(player.server);
        return ok("Purchased "+count+" "+good.label()+" for "+cost+money(player, " Credits."),id);
    }
    public static Outcome medicalCare(ServerPlayer player,String id){
        CountryServer.requireThread(player.server);
        CityLifeState state=state(player.server);Property property=state==null?null:state.property(id);
        if(property==null||!Set.of("HOSPITAL","CLINIC").contains(property.kind)||!nearService(player,id))return fail("Visit a commissioned hospital or clinic for treatment.");
        return settleMedicalCare(player,state,property,false);
    }
    /** Only the authenticated on-scene response owner may enter this package-private
     * settlement without ordinary clinic proximity. Both paths share the same saved daily limit. */
    static Outcome settleMedicalCare(ServerPlayer player,CityLifeState state,Property property,boolean field){
        CountryServer.requireThread(player.server);
        long cycle=cycle(player.server);
        if(state!=state(player.server)||state.property(property.id)!=property
                ||!Set.of("HOSPITAL","CLINIC").contains(property.kind))
            return fail("Medical account unavailable.");
        if(player.getHealth()>=player.getMaxHealth()||!player.isAlive()||player.isRemoved()||player.isSpectator()
                ||TrainingService.active(player)||com.huntersandgates.tournament.TournamentSuppression.limited(player)
                ||state.recoveryUsedCycle.getOrDefault(player.getUUID(),-1L)>=cycle)
            return fail("Medical recovery treats an actual injury once per society day.");
        state.recoveryUsedCycle.entrySet().removeIf(e->e.getValue()<cycle-30);
        long fee=CityMedicalResponse.FARE;
        if(state.recoveryUsedCycle.size()>=4_096&&!state.recoveryUsedCycle.containsKey(player.getUUID())
                ||!state.publicFunds.containsKey(property.country)||state.publicBalance(property.country)>CityLifeState.MAX_MONEY-fee
                ||state.externalInflow>CityLifeState.MAX_MONEY-fee||!PlayerGuildFunds.spend(player,fee))
            return fail(money(player, "Medical treatment costs 40 Credits."));
        if(!state.creditPublic(property.country,fee))throw new IllegalStateException("Preflighted medical settlement changed on the server thread");
        state.recoveryUsedCycle.put(player.getUUID(),cycle);
        player.heal(Math.min(8,player.getMaxHealth()-player.getHealth()));state.changed();SocietyServices.changed(player.server);
        return ok((field?"On-scene medical care":"Medical care")+" restored up to eight health. The treatment is recorded for this society day.",property.id);
    }
    /** Ordinary civilian care and sponsored emergency care share the same health/recovery owner. */
    private static void applyCivilianCare(CityLifeState state,Civilian person,Villager patient,long cycle,boolean sheltered) {
        person.health=Math.min(20,person.health+4);
        if(patient!=null)patient.setHealth(person.health);
        person.recoveryUntil=person.health<20?safeAdd(cycle,1):-1;
        if(person.health==20&&!sheltered){person.routine=Routine.HOME;person.lastRoutineSlot=-1;}
        state.changed();
    }

    record RescueTarget(Incident incident,Civilian person,Villager body,String destination) {}
    private static final java.util.Set<String> SAFE_DESTINATIONS=Set.of("SCHOOL","GOVERNMENT","HOTEL","HOSPITAL","CLINIC");

    private static String evacuationDestination(Incident incident,Civilian person){
        return person.health<16?incident.hospital:incident.shelter;
    }
    private static boolean safeEvacuationDestination(ServerLevel level,CityLifeState state,Incident incident,String destination){
        if(destination.isEmpty())return false;
        var facility=InfrastructureServer.facility(level,destination).orElse(null);
        var property=state.property(destination);
        return facility!=null&&property!=null&&facility.countryId()==incident.country&&
                property.country==incident.country&&SAFE_DESTINATIONS.contains(property.kind)&&
                property.owner.kind()==OwnerKind.PUBLIC&&property.renter==null&&!property.locked&&
                InfrastructureServer.isReady(level,destination);
    }

    /** The player initiates evacuation of an actual nearby affected civilian using the normal trip owner. */
    static RescueTarget rescueTarget(ServerPlayer player,CityLifeState state,Incident incident){
        if(incident==null||state.incident(incident.id)!=incident||incident.status!=IncidentStatus.EVACUATING||
                incident.nativeResolved||!Level.OVERWORLD.equals(player.level().dimension()))return null;
        var level=player.serverLevel();
        var scene=new BlockPos(incident.position.x(),incident.position.y(),incident.position.z());
        if(player.distanceToSqr(Vec3.atCenterOf(scene))>64*64)return null;
        var transport=com.huntersandgates.transport.service.TransportService.state(player.server);
        if(transport==null)return null;
        var occupiedTravelers=new java.util.HashSet<UUID>();
        for(var trip:transport.trips())if(!trip.terminal()&&trip.actor().kind()==
                com.huntersandgates.transport.service.TransportState.ActorKind.CIVILIAN)occupiedTravelers.add(trip.actor().id());
        var otherIncidentPeople=new java.util.HashSet<UUID>();
        for(var other:state.incidents.values())if(other!=incident&&other.status!=IncidentStatus.CLOSED){
            otherIncidentPeople.addAll(other.affected);otherIncidentPeople.addAll(other.workers);
        }
        for(UUID id:incident.affected){
            var person=state.civilian(id);
            if(person==null||person.health<=0||person.trip!=null||person.routine==Routine.SHELTERED||
                    person.routine==Routine.RESPONDING||person.routine==Routine.DECEASED||
                    level.getGameTime()<person.nextTravelTick)continue;
            String destination=evacuationDestination(incident,person);
            if(destination.equals(person.location)||!safeEvacuationDestination(level,state,incident,destination))continue;
            // Do not commandeer a person whose native trip already exists or who belongs to another active evacuation.
            if(occupiedTravelers.contains(id)||otherIncidentPeople.contains(id))continue;
            var origin=InfrastructureServer.facility(level,person.location).orElse(null);
            if(origin==null||!InfrastructureServer.isReady(level,origin.id()))continue;
            var view=level.getEntity(id);
            if(!(view instanceof Villager body)||!body.isAlive()||body.isRemoved()||body.isPassenger()||
                    !body.getPersistentData().getBoolean(CIVILIAN_TAG)||
                    !level.hasChunkAt(body.blockPosition())||Math.ceil(body.getHealth())!=person.health||
                    body.distanceToSqr(player)>8*8||body.distanceToSqr(Vec3.atCenterOf(scene))>64*64||
                    (!origin.usableBounds().contains(body.position())&&body.distanceToSqr(Vec3.atCenterOf(origin.entrance()))>16*16)||
                    !com.huntersandgates.power.PowerCombat.hasLoadedLineOfSight(player,body))continue;
            return new RescueTarget(incident,person,body,destination);
        }
        return null;
    }

    /** Uses the existing emergency booking, civilian trip identity and native movement paths. */
    static com.huntersandgates.transport.service.TransportState.Trip dispatchRescue(ServerPlayer player,
            CityLifeState state,RescueTarget target){
        var current=rescueTarget(player,state,target.incident());
        if(!target.equals(current)||!player.isAlive()||player.isRemoved()||player.isCreative()||
                player.isSpectator()||TrainingService.active(player))return null;
        var person=target.person();
        // The normal dispatcher already owns this person's evacuation. No teleport, route override or new fee.
        person.routine=Routine.EVACUATING;
        travel(player.server,state,person,target.destination());
        state.changed();SocietyServices.changed(player.server);
        if(person.trip==null)return null;
        var trip=com.huntersandgates.transport.service.TransportService.trip(player.server,person.trip);
        return trip!=null&&trip.actor().kind()==com.huntersandgates.transport.service.TransportState.ActorKind.CIVILIAN&&
                trip.actor().id().equals(person.id)&&trip.purpose()==com.huntersandgates.transport.service.TransportState.Purpose.EMERGENCY&&
                trip.destination().equals(target.destination())&&!trip.terminal()?trip:null;
    }

    /** In-person confirmation uses the same completed native ticket, actual civilian and commissioned destination. */
    static boolean rescueArrival(ServerPlayer player,CityLifeState state,Incident incident,
            com.huntersandgates.history.StoryObjectives.RescueTicket claim){
        if(incident==null||state.incident(incident.id)!=incident||!incident.affected.contains(claim.civilian()))return false;
        var trip=com.huntersandgates.transport.service.TransportService.trip(player.server,claim.trip());
        if(trip==null||trip.status()!=com.huntersandgates.transport.service.TransportState.Status.ARRIVED||
                trip.purpose()!=com.huntersandgates.transport.service.TransportState.Purpose.EMERGENCY||
                trip.actor().kind()!=com.huntersandgates.transport.service.TransportState.ActorKind.CIVILIAN||
                !trip.actor().id().equals(claim.civilian())||
                !com.huntersandgates.history.StoryObjectives.rescueDestination(trip.destination()).equals(claim.destination())||
                !trip.destination().equals(incident.hospital)&&!trip.destination().equals(incident.shelter))return false;
        var level=player.serverLevel();var person=state.civilian(claim.civilian());
        if(person==null||person.health<=0||person.trip!=null||!person.destination.isEmpty()||
                !person.location.equals(trip.destination())||
                !safeEvacuationDestination(level,state,incident,trip.destination())||!nearService(player,trip.destination()))return false;
        var facility=InfrastructureServer.facility(level,trip.destination()).orElseThrow();
        var view=level.getEntity(person.id);
        return view instanceof Villager body&&body.isAlive()&&!body.isRemoved()&&!body.isPassenger()&&
                body.getPersistentData().getBoolean(CIVILIAN_TAG)&&level.hasChunkAt(body.blockPosition())&&
                Math.ceil(body.getHealth())==person.health&&
                (facility.usableBounds().contains(body.position())||body.distanceToSqr(Vec3.atCenterOf(facility.entrance()))<=4*4)&&
                body.distanceToSqr(player)<=8*8&&com.huntersandgates.power.PowerCombat.hasLoadedLineOfSight(player,body);
    }

    record AidTarget(Incident incident,Civilian person,Villager patient,Property property,Business clinic) {}
    /** The actual living, arrived and injured patient is selected on the server, not by a supplied UUID. */
    static AidTarget aidTarget(ServerPlayer player,CityLifeState state,Incident incident,long cycle) {
        if(incident==null||state.incident(incident.id)!=incident||
                incident.status==IncidentStatus.REPORTED||incident.status==IncidentStatus.CLOSED||
                incident.hospital.isEmpty()||!nearService(player,incident.hospital))return null;
        var level=player.serverLevel();
        var facility=InfrastructureServer.facility(level,incident.hospital).orElse(null);
        var property=state.property(incident.hospital);var clinic=state.business(incident.hospital);
        if(facility==null||property==null||clinic==null||property.owner.kind()!=OwnerKind.PUBLIC||
                property.renter!=null||property.locked||property.country!=incident.country||
                !Set.of("HOSPITAL","CLINIC").contains(property.kind)||
                clinic.cash>CityLifeState.MAX_MONEY-8||state.externalInflow>CityLifeState.MAX_MONEY-8)return null;
        for(UUID id:incident.affected){
            var person=state.civilian(id);
            if(person==null||person.health<=0||person.health>=20||person.trip!=null||
                    !person.destination.isEmpty()||!person.location.equals(incident.hospital)||
                    person.routine!=Routine.SHELTERED&&person.routine!=Routine.RECOVERING||
                    person.recoveryUntil<0||person.recoveryUntil>cycle)continue;
            var view=level.getEntity(id);
            if(!(view instanceof Villager patient)||!patient.isAlive()||patient.isRemoved()||
                    !patient.getPersistentData().getBoolean(CIVILIAN_TAG)||
                    !level.hasChunkAt(patient.blockPosition())||!facility.usableBounds().contains(patient.position())||
                    Math.ceil(patient.getHealth())!=person.health||patient.getMaxHealth()<Math.min(20,person.health+4)||
                    patient.distanceToSqr(player)>8*8||
                    !com.huntersandgates.power.PowerCombat.hasLoadedLineOfSight(player,patient))continue;
            return new AidTarget(incident,person,patient,property,clinic);
        }
        return null;
    }

    /** Explicit sponsor pays the ordinary eight-gold treatment fee once; no patient's or public gold is taken. */
    static boolean sponsorCivilianCare(ServerPlayer player,CityLifeState state,AidTarget target,long cycle) {
        var current=aidTarget(player,state,target.incident(),cycle);
        if(!target.equals(current)||!player.isAlive()||player.isRemoved()||player.isCreative()||
                player.isSpectator()||TrainingService.active(player)||!PlayerGuildFunds.spend(player,8))return false;
        var person=target.person();var patient=target.patient();
        int oldHealth=person.health;float oldBody=patient.getHealth();
        long oldRecovery=person.recoveryUntil,oldSlot=person.lastRoutineSlot;Routine oldRoutine=person.routine;
        boolean committed=false;
        try {
            applyCivilianCare(state,person,patient,cycle,oldRoutine==Routine.SHELTERED);
            if(patient.getHealth()<=oldBody||patient.getHealth()!=person.health)return false;
            target.clinic().cash+=8;state.externalInflow+=8;state.changed();
            committed=true;SocietyServices.changed(player.server);
            return true;
        } finally {
            if(!committed){
                person.health=oldHealth;person.recoveryUntil=oldRecovery;person.lastRoutineSlot=oldSlot;person.routine=oldRoutine;
                patient.setHealth(oldBody);state.changed();SocietyServices.changed(player.server);
                if(!PlayerGuildFunds.add(player,8))throw new IllegalStateException("Native wallet could not refund failed treatment");
            }
        }
    }

    static boolean nearService(ServerPlayer player,String id){
        var facility=InfrastructureServer.facility(player.serverLevel(),id).orElse(null);
        return facility!=null&&InfrastructureServer.isReady(player.serverLevel(),id)
                &&(facility.usableBounds().contains(player.position())||player.distanceToSqr(Vec3.atCenterOf(facility.terminal()))<=16*16);
    }
    private static ItemStack keycard(ServerPlayer player,Property property){
        ItemStack card=new ItemStack(Items.PAPER);card.set(DataComponents.CUSTOM_NAME,Component.literal("Keycard · "+property.address));
        CompoundTag tag=new CompoundTag();tag.putString("facility",property.id);tag.putUUID("holder",player.getUUID());
        tag.putLong("version",property.version);card.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));return card;
    }
    public static boolean explicitKeycardAccess(ServerPlayer player,Property p){
        return p!=null&&(p.mayManage(player.getUUID())||player.getUUID().equals(p.renter)&&cycle(player.server)<p.rentalUntil
                ||p.guests.contains(player.getUUID()));
    }
    public static boolean carriesCurrentKeycard(ServerPlayer player,Property p){
        if(!explicitKeycardAccess(player,p))return false;
        for(int i=0;i<player.getInventory().getContainerSize();i++){
            var stack=player.getInventory().getItem(i);
            if(!stack.is(Items.PAPER))continue;
            var tag=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
            if(tag.hasUUID("holder")&&player.getUUID().equals(tag.getUUID("holder"))&&p.id.equals(tag.getString("facility"))
                    &&tag.contains("version",net.minecraft.nbt.Tag.TAG_LONG)&&tag.getLong("version")==p.version)return true;
        }
        return false;
    }
    public static Outcome replaceKeycard(ServerPlayer player,String id,long version){
        CountryServer.requireThread(player.server);
        var state=state(player.server);var p=state==null?null:state.property(id);
        var plan=InfrastructureServer.planFor(player.server.overworld()).orElse(null);
        if(player.server.getPlayerList().getPlayer(player.getUUID())!=player||!player.isAlive()||player.isRemoved()||player.isSpectator()
                ||p==null||p.version!=version||!explicitKeycardAccess(player,p)||plan==null
                ||!plan.fingerprint().equals(state.infrastructureFingerprint())||plan.facility(id).isEmpty()
                ||!InfrastructureServer.isReady(player.server.overworld(),id))return fail("No current named property access.");
        if(carriesCurrentKeycard(player,p))return fail("You already carry the current native keycard.");
        // Refresh a matching obsolete card in place instead of repeatedly minting paper.
        for(int i=0;i<player.getInventory().getContainerSize();i++){
            var stack=player.getInventory().getItem(i);
            if(!stack.is(Items.PAPER)||stack.getCount()!=1)continue;
            var tag=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
            if(tag.hasUUID("holder")&&player.getUUID().equals(tag.getUUID("holder"))&&p.id.equals(tag.getString("facility"))
                    &&tag.contains("version",net.minecraft.nbt.Tag.TAG_LONG)){
                player.getInventory().setItem(i,keycard(player,p));return ok("Refreshed your existing native keycard; actual access is checked against the deed.",id);
            }
        }
        var card=keycard(player,p);
        if(!player.getInventory().add(card))return fail("No inventory space; no keycard issued.");
        return ok("Issued a current native keycard; the deed, guest or rental record remains the actual access authority.",id);
    }
    private static void giveKeycard(ServerPlayer player,Property property) {
        ItemStack card=keycard(player,property);
        if(!player.getInventory().add(card))player.drop(card,false);
    }

    public static void observedGateBreak(ServerLevel level,UUID incident,BlockPos origin){
        if(!level.dimension().equals(Level.OVERWORLD)||incident==null||origin==null||origin.getY()<-64||origin.getY()>319)return;
        var plan=InfrastructureServer.planFor(level).orElse(null);var countries=CountryServer.data(level.getServer());
        if(plan==null||!countries.healthy())return;int country=countries.state().countryAt(origin.getX(),origin.getZ());if(country<0)return;
        var nearest=plan.facilities().stream().filter(f->f.countryId()==country)
                .min(Comparator.comparingDouble(f->f.entrance().distSqr(origin))).orElse(null);if(nearest==null)return;
        CityLifeState state=state(level.getServer());if(state==null)return;
        state.reportIncident(incident,IncidentKind.GATE_BREAK,country,nearest.cityId(),"native-gate-break:"+incident,new Position(origin.getX(),origin.getY(),origin.getZ()),cycle(level.getServer()));
        SocietyServices.changed(level.getServer());
    }
    public static void resolvedGateBreak(MinecraftServer server,UUID incident){
        CityLifeState state=state(server);if(state!=null){state.resolveNativeIncident(incident);
            IncidentIntegrationEvents.release(server,incident);SocietyServices.changed(server);}
    }
    private static void processIncidents(MinecraftServer server,CityLifeState state,long cycle,InfrastructurePlan plan,int budget) {
        List<Incident> incidents = new ArrayList<>(state.incidents.values());
        for (int work=0;work<Math.min(budget,incidents.size());work++) {
            if (state.incidentCursor>=incidents.size()) state.incidentCursor=0;
            Incident incident=incidents.get(state.incidentCursor++);
            CityHistoryEvents.incident(server,incident,cycle);
            if (incident.status==IncidentStatus.CLOSED) continue;
            IncidentIntegrationEvents.reconcile(server,incident);
            if(CityDisasterService.nativeRegionalRoadsideResponse(server.overworld(),state,incident,cycle)){
                CityHistoryEvents.incident(server,incident,cycle);continue;
            }
            if (incident.status==IncidentStatus.REPORTED) {
                incident.shelter=nearest(state,incident.country,incident.city,Set.of("SCHOOL","GOVERNMENT","HOTEL"),"");
                incident.hospital=nearest(state,incident.country,incident.city,Set.of("HOSPITAL","CLINIC"),"");
                incident.responder=nearest(state,incident.country,incident.city,
                        incident.kind==IncidentKind.FIRE?Set.of("FIRE_STATION")
                                :incident.kind==IncidentKind.ROAD_ACCIDENT?Set.of("POLICE"):Set.of("POLICE","FIRE_STATION"),"");
                if (incident.shelter.isEmpty()||incident.hospital.isEmpty()||incident.responder.isEmpty()) {
                    CityDisasterService.observeClearedRoadAccident(server.overworld(),state,incident);
                    continue;
                }
                state.civilians.values().stream().filter(c->c.country==incident.country&&c.city==incident.city&&c.health>=16
                        &&(Set.of(Job.DOCTOR,Job.NURSE,Job.POLICE,Job.FIREFIGHTER).contains(c.job)
                                ||c.job==Job.SOLDIER&&(incident.kind==IncidentKind.GATE_BREAK||incident.kind==IncidentKind.ESCAPED_MONSTER))
                        &&c.routine!=Routine.RESPONDING&&!NativeRegionalFoodFreight.receiverReserved(server,c.id))
                        .sorted(Comparator.comparingInt(c->incident.kind==IncidentKind.FIRE&&c.job==Job.FIREFIGHTER
                                ||incident.kind==IncidentKind.ROAD_ACCIDENT&&c.job==Job.POLICE
                                ||(incident.kind==IncidentKind.GATE_BREAK||incident.kind==IncidentKind.ESCAPED_MONSTER)
                                  &&(c.job==Job.POLICE||c.job==Job.SOLDIER)?0:1))
                        .limit(8).forEach(c->incident.workers.add(c.id));
                state.civilians.values().stream().filter(c->c.country==incident.country&&c.city==incident.city&&c.health>0&&!incident.workers.contains(c.id)
                        &&!NativeRegionalFoodFreight.receiverReserved(server,c.id))
                        .limit(64).forEach(c->incident.affected.add(c.id));
                incident.status=IncidentStatus.EVACUATING; incident.changedCycle=cycle;
            }
            for(UUID id:incident.workers){Civilian worker=state.civilian(id);if(worker==null||worker.health<=0||NativeRegionalFoodFreight.receiverReserved(server,id))continue;
                if(worker.trip!=null){updateTrip(server,state,worker);if(worker.trip!=null)continue;}
                worker.routine=Routine.RESPONDING;travel(server,state,worker,Set.of(Job.DOCTOR,Job.NURSE).contains(worker.job)?incident.hospital
                        :incident.kind==IncidentKind.FIRE&&worker.job==Job.FIREFIGHTER
                                ||incident.kind==IncidentKind.ROAD_ACCIDENT&&worker.job==Job.POLICE?incident.responder:incident.shelter);
                if(worker.trip==null&&worker.destination.isEmpty()){
                    worker.routine=Routine.WORKING;state.payWork(worker.id,cycle);worker.routine=Routine.RESPONDING;
                }
            }
            if (incident.status==IncidentStatus.EVACUATING) {
                int dispatched=0;
                for (UUID id:incident.affected) {
                    Civilian civilian=state.civilian(id); if (civilian==null||civilian.health<=0||NativeRegionalFoodFreight.receiverReserved(server,id))continue;
                    if(civilian.trip!=null){updateTrip(server,state,civilian);if(civilian.trip!=null)continue;}
                    if(civilian.routine==Routine.SHELTERED)continue;
                    civilian.routine=Routine.EVACUATING; travel(server,state,civilian,civilian.health<16?incident.hospital:incident.shelter);
                    if (++dispatched>=8) break;
                }
                if (incident.affected.stream().map(state::civilian).allMatch(c->c==null||c.health<=0||c.routine==Routine.SHELTERED)) {
                    incident.status=IncidentStatus.RESPONDING; incident.changedCycle=cycle;
                }
            }
            CityDisasterService.advance(server.overworld(),state,incident);
            if (incident.status==IncidentStatus.RESPONDING && incident.nativeResolved) {
                incident.status=IncidentStatus.RECOVERY; incident.changedCycle=cycle;
            }
            if (incident.status==IncidentStatus.RECOVERY && cycle>incident.changedCycle) {
                for (UUID id:incident.affected) releaseResponder(state,incident,id);
                for(UUID id:incident.workers)releaseResponder(state,incident,id);
                incident.status=IncidentStatus.CLOSED; incident.changedCycle=cycle;
            }
            CityHistoryEvents.incident(server,incident,cycle);
        }
    }
    private static void releaseResponder(CityLifeState state,Incident incident,UUID id){
        Civilian c=state.civilian(id);if(c==null||c.health<=0)return;
        boolean other=state.incidents.values().stream().anyMatch(i->i!=incident&&i.status!=IncidentStatus.CLOSED&&(i.affected.contains(id)||i.workers.contains(id)));
        if(!other){c.routine=c.recoveryUntil>=0?Routine.RECOVERING:Routine.HOME;c.lastRoutineSlot=-1;}
    }
    static String nearest(CityLifeState state,int country,int city,Set<String> kinds,String fallback) {
        return state.properties.values().stream().filter(p->p.country==country&&kinds.contains(p.kind))
                .sorted(Comparator.comparingInt((Property p)->p.city==city?0:1).thenComparing(Property::id)).map(Property::id).findFirst().orElse(fallback);
    }
    public static long balanceCivilian(MinecraftServer server,UUID id) { var state=state(server); var p=state==null?null:state.civilian(id); return p==null?0:p.gold; }
    public static boolean spendCivilian(MinecraftServer server,UUID id,long amount) { var state=state(server); boolean ok=state!=null&&state.spendCivilian(id,amount); if(ok)SocietyServices.changed(server); return ok; }
    public static boolean creditCivilian(MinecraftServer server,UUID id,long amount) { var state=state(server); boolean ok=state!=null&&state.creditCivilian(id,amount); if(ok)SocietyServices.changed(server); return ok; }
    public static long balanceBusiness(MinecraftServer server,UUID id) { var state=state(server); return state==null?0:state.balanceBusiness(id); }
    public static boolean spendBusiness(MinecraftServer server,UUID id,long amount) { var state=state(server); boolean ok=state!=null&&state.spendBusiness(id,amount); if(ok)SocietyServices.changed(server); return ok; }
    public static boolean creditBusiness(MinecraftServer server,UUID id,long amount) { var state=state(server); boolean ok=state!=null&&state.creditBusiness(id,amount); if(ok)SocietyServices.changed(server); return ok; }
    public static boolean spendPublic(MinecraftServer server,int country,long amount) { var state=state(server); boolean ok=state!=null&&state.spendPublic(country,amount); if(ok)SocietyServices.changed(server); return ok; }
    public static boolean creditPublic(MinecraftServer server,int country,long amount) { var state=state(server); boolean ok=state!=null&&state.creditPublic(country,amount); if(ok)SocietyServices.changed(server); return ok; }
    public static long cycle(MinecraftServer server) { return WorldClockDomains.serviceCycle(SocietyServices.nativeData(server).getSimulationCycle()); }
    public static void stopped(MinecraftServer server) { LAST_TICK.remove(server); MATERIALIZED.remove(server); HunterCityTravel.stopped(server); CityPropertyAccess.stopped(server);TrainingService.stopped(server);CityMedicalResponse.stopped(server);MunicipalRawSupply.stopped(server.overworld());MunicipalTimberSupply.stopped(server.overworld());MunicipalRegionalStoneSupply.stopped(server.overworld()); }
    private static long safeAdd(long value,long amount) { return value>Long.MAX_VALUE-amount?Long.MAX_VALUE:value+amount; }
    static Outcome fail(String message) { return new Outcome(false,message,null); }
    static Outcome ok(String message,String id) { return new Outcome(true,message,id); }
    /** Currency-only literal fragments are formatted before names, addresses or item text are joined. */
    private static String money(ServerPlayer player, String template) {
        return com.huntersandgates.society.WorldCurrencyLabels.forCurrency(template,
                com.huntersandgates.currency.WorldCredits.displaysCredits(player));
    }

}
