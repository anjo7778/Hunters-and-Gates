package com.huntersandgates.test.client;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.ui.CityTerminalNetwork;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.transport.aircraft.SimplePlanesAdapter;
import com.huntersandgates.transport.service.PrivateAircraftService;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import xyz.przemyk.simpleplanes.client.ClientEventHandler;
import xyz.przemyk.simpleplanes.client.render.PlaneRenderer;
import xyz.przemyk.simpleplanes.entities.PlaneEntity;
import xyz.przemyk.simpleplanes.upgrades.engines.furnace.FurnaceEngineUpgrade;

/** Real terminal purchases and native client flight controls in the normally
 * generated world. Only the unmounted observer may be relocated. No aircraft
 * position, velocity, rotation, flight packet or physics tick is supplied here. */
public final class RenderedPrivateAircraftJourneys {
    private static final org.slf4j.Logger LOG=com.mojang.logging.LogUtils.getLogger();
    private static final int MAX_ENDPOINT_CHUNKS=512;
    private final RenderedModernRoadJourneys.Harness h;
    private final RenderedModernRoadJourneys terminal;
    private final Minecraft mc;
    private final Queue<ChunkPos> exploration=new ArrayDeque<>();
    private final Aircraft hangar=new Aircraft("private_hangar_plane",SimplePlanesAdapter.PLANE,FacilityKind.HANGAR);
    private final Aircraft helicopter=new Aircraft("private_helicopter",SimplePlanesAdapter.HELICOPTER,FacilityKind.HELIPAD);
    private final Aircraft plane=new Aircraft("private_plane",SimplePlanesAdapter.PLANE,FacilityKind.AIRPORT);
    private final List<Aircraft> aircraft=List.of(hangar,helicopter,plane);
    private volatile Vec3 viewpoint;
    private volatile Flight activeFlight;
    private int endpointRequests;

    private static final class Aircraft {
        final String name,model;final FacilityKind kind;
        volatile InfrastructurePlan.Facility facility;
        volatile UUID owner,id,entity;
        volatile int clientId=-1;
        Set<UUID> before=Set.of();
        long propertyPrice,propertyGoldBefore,propertyGoldAfter,purchasePrice,goldBefore,goldAfter;
        TransportState.Vehicle saved;
        Map<String,Object> renderer=Map.of();
        Frame collected;
        Flight flight;
        Aircraft(String name,String model,FacilityKind kind){this.name=name;this.model=model;this.kind=kind;}
    }
    private record Frame(long tick,UUID entity,Vec3 position,Vec3 motion,float pitch,float yaw,
                         int health,int maximum,int throttle,int fuel,int burn,int fuelCost,boolean ground,boolean pilot){}

    public RenderedPrivateAircraftJourneys(RenderedModernRoadJourneys.Harness harness,RenderedModernRoadJourneys terminal){
        h=harness;this.terminal=terminal;mc=h.mc();NeoForge.EVENT_BUS.addListener(this::clientTick);
    }

    public void appendJourneysAndGallery(){
        for(Aircraft entry:aircraft)appendJourneyAndGallery(entry);
        appendCheckpoint();
    }
    public void appendHangarJourneyAndGallery(){appendJourneyAndGallery(hangar);}
    public void appendHelicopterJourneyAndGallery(){appendJourneyAndGallery(helicopter);}
    public void appendPlaneJourneyAndGallery(){appendJourneyAndGallery(plane);}
    private void appendJourneyAndGallery(Aircraft entry){
        appendPurchase(entry);
        appendCollection(entry,entry.name+(entry==hangar?"":"_parked"),false);
        if(entry!=hangar)appendFlight(entry);
        appendStorage(entry,false);
    }
    public void appendCheckpoint(){
        h.serverAction("checkpoint the three personally purchased native aircraft",p->{
            require(activeFlight==null&&!p.isPassenger(),"A private aircraft journey remains active at the save boundary");
            var state=TransportService.state(p.server);
            for(Aircraft entry:aircraft){entry.saved=state.vehicle(entry.id);require(entry.saved!=null
                    &&entry.saved.status()==TransportState.VehicleStatus.STORED&&entry.saved.owner().id().equals(p.getUUID())
                    &&!entry.saved.nativeData().isBlank()&&p.serverLevel().getEntity(entry.entity)==null,"Private aircraft was not stored exactly once");}
            h.receipt("private_aircraft_gallery",Map.of("owner_uuid",p.getUUID().toString(),"owned_count",aircraft.size(),
                    "vehicles",aircraft.stream().map(this::galleryReceipt).toList(),"endpoint_chunk_requests",endpointRequests,
                    "route_preload_requests",0,"acquisition","Actual property, personal purchase, collection and storage terminal widgets"));
        });
    }

    public void appendReloadVerification(){
        h.serverAction("verify exact native aircraft records after the common world reopen",p->{
            var state=TransportService.state(p.server);
            for(Aircraft entry:aircraft)require(entry.saved!=null&&entry.saved.equals(state.vehicle(entry.id))
                    &&p.serverLevel().getEntity(entry.entity)==null,"Reopen changed an aircraft owner, key, native component, inventory or UUID");
            h.receipt("private_aircraft_reload",Map.of("owner_uuid",p.getUUID().toString(),"exact_vehicle_records",aircraft.size(),
                    "registrations",aircraft.stream().map(a->a.id.toString()).toList(),
                    "native_entities",aircraft.stream().map(a->a.entity.toString()).toList(),
                    "native_data_sha256",aircraft.stream().map(a->sha256(a.saved.nativeData())).toList(),"duplicate_body_count",0));
        });
        appendCollection(helicopter,"reopened_private_helicopter",true);
        appendStorage(helicopter,true);
        h.action("release native private aircraft inputs",this::releaseKeys);
    }

    private void appendPurchase(Aircraft entry){
        h.serverAction("select an actual generated "+entry.kind,p->{
            require(activeFlight==null&&!p.isPassenger(),"Cannot move an active pilot to another facility");
            entry.owner=p.getUUID();var life=CityLifeService.state(p.server);
            // City services register a property only after ordinary endpoint
            // construction. An undiscovered admitted site is still eligible
            // for this fixture's bounded exploration; an owned site is not.
            entry.facility=InfrastructureServer.planFor(p.serverLevel()).orElseThrow().facilities().stream()
                    .filter(f->f.kind()==entry.kind&&(entry.kind==FacilityKind.AIRPORT||life.property(f.id())==null||life.property(f.id()).listed()))
                    .sorted(Comparator.comparing(InfrastructurePlan.Facility::id)).findFirst().orElseThrow(()->new IllegalStateException("No actual purchasable "+entry.kind));
            require(exploration.isEmpty(),"Prior air endpoint exploration remains unfinished");var box=entry.facility.footprint();
            for(int z=box.minZ()>>4;z<=box.maxZ()>>4;z++)for(int x=box.minX()>>4;x<=box.maxX()>>4;x++)exploration.add(new ChunkPos(x,z));
        });
        h.serverAwait("explore only the actual "+entry.kind+" footprint",p->{
            require(activeFlight==null,"A private flight cannot preload route chunks");var next=exploration.poll();if(next==null)return true;
            require(++endpointRequests<=MAX_ENDPOINT_CHUNKS,"Air endpoint exploration exceeded its bound");p.serverLevel().getChunk(next.x,next.z);return exploration.isEmpty();
        });
        h.serverAwait("verify completed native "+entry.kind,p->{
            if(!InfrastructureServer.isReady(p.serverLevel(),entry.facility.id()))return false;
            var property=CityLifeService.state(p.server).property(entry.facility.id());
            return property!=null&&(entry.kind==FacilityKind.AIRPORT||property.listed());
        });
        if(entry.kind!=FacilityKind.AIRPORT){
            terminal.openTerminal(()->entry.facility,CityTerminalNetwork.Section.PROPERTY,entry.name+" property");
            h.serverAction("record the actual "+entry.kind+" asking price",p->{
                var property=CityLifeService.state(p.server).property(entry.facility.id());require(property.listed(),"Air property is no longer listed");
                entry.propertyPrice=property.price();entry.propertyGoldBefore=PlayerGuildFunds.balance(p);
            });
            terminal.uiAction("buy the real "+entry.kind+" property",a->a.verb().equals("buy_property"));
            h.serverAction("verify the paid native air property deed",p->{
                var property=CityLifeService.state(p.server).property(entry.facility.id());entry.propertyGoldAfter=PlayerGuildFunds.balance(p);
                require(property.owner().equals(CityLifeState.Owner.player(p.getUUID()))&&!property.listed()
                        &&entry.propertyGoldBefore-entry.propertyGoldAfter==entry.propertyPrice,"The physical air property purchase or exact gold payment failed");
            });
        }
        terminal.openTerminal(()->entry.facility,CityTerminalNetwork.Section.GARAGE,entry.name+" purchase");
        terminal.uiAction("select the personal native aircraft account",a->a.verb().equals("vehicle_owner")&&a.target().isEmpty());
        h.serverAction("record the aircraft offer and original owner wallet",p->{
            entry.purchasePrice=PrivateAircraftService.OFFERS.stream().filter(o->o.model().equals(entry.model)).findFirst().orElseThrow().price();
            entry.goldBefore=PlayerGuildFunds.balance(p);entry.before=TransportService.state(p.server).vehicles().stream().map(TransportState.Vehicle::id).collect(java.util.stream.Collectors.toSet());
        });
        terminal.uiAction("buy the exact private aircraft offer",a->a.verb().equals("aircraft_buy")&&a.target().equals(entry.model)&&a.value().equals(Long.toString(entry.purchasePrice)));
        h.serverAction("verify one paid private native aircraft registration",p->{
            var created=TransportService.state(p.server).vehicles().stream().filter(v->!entry.before.contains(v.id())&&v.owner().equals(new TransportState.Actor(TransportState.ActorKind.PLAYER,p.getUUID()))).toList();
            require(created.size()==1,"Aircraft purchase did not create precisely one personal registration");var vehicle=created.getFirst();entry.goldAfter=PlayerGuildFunds.balance(p);
            require(vehicle.model().equals(entry.model)&&vehicle.garage().equals(entry.facility.id())&&vehicle.status()==TransportState.VehicleStatus.STORED
                    &&vehicle.purchasePrice()==entry.purchasePrice&&entry.goldBefore-entry.goldAfter==entry.purchasePrice,"Aircraft offer or exact native gold debit changed");
            entry.id=vehicle.id();entry.entity=vehicle.entityId();
        });
    }

    private void appendCollection(Aircraft entry,String image,boolean reloaded){
        terminal.openTerminal(()->entry.facility,CityTerminalNetwork.Section.GARAGE,image+" collection");
        terminal.uiAction("collect the exact owned native aircraft",a->a.verb().equals("vehicle_collect")&&a.target().equals(entry.id.toString()));
        h.serverAwait("verify the actual "+image+" native entity",p->{
            var registration=TransportService.state(p.server).vehicle(entry.id);require(registration!=null&&registration.status()==TransportState.VehicleStatus.PARKED,"Aircraft collection did not publish the registration");
            var body=p.serverLevel().getEntity(entry.entity);if(body==null)return false;
            require(body instanceof PlaneEntity&&SimplePlanesAdapter.matches((PlaneEntity)body,entry.model),"The collected entity is not the purchased native aircraft model");
            var nativeBody=(PlaneEntity)body;require(nativeBody.engineUpgrade instanceof FurnaceEngineUpgrade,"The purchased aircraft has no actual native furnace engine");
            entry.clientId=body.getId();entry.collected=frame(p,entry);
            if(reloaded){
                var saved=parse(entry.saved.nativeData()).getCompound("upgrades").copy();
                var now=SimplePlanesAdapter.capture(nativeBody).getCompound("upgrades").copy();
                var originalEngine=saved.getCompound("simpleplanes:furnace_engine");var liveEngine=now.getCompound("simpleplanes:furnace_engine");
                int before=originalEngine.getInt("burnTime"),after=liveEngine.getInt("burnTime");
                require(after<=before&&before-after<=(nativeBody.tickCount+2)*nativeBody.getFuelCost(),"Native fuel changed beyond actual elapsed engine ticks after recollection");
                liveEngine.putInt("burnTime",before);
                require(saved.equals(now),"Aircraft recollection changed installed native components, fuel items or cargo");
            }return true;
        });
        h.action("close the private air collection menu",()->h.click("Close"));
        h.serverAction("position the unmounted observer beside "+image,p->{
            require(activeFlight==null&&!p.isPassenger(),"The gallery cannot relocate an active pilot");var body=p.serverLevel().getEntity(entry.entity);require(body!=null,"Native aircraft disappeared before rendering");
            var forward=entry.facility.facing();var side=forward.getClockWise();Vec3 target=body.position().add(0,1.2,0);
            viewpoint=body.position().add(forward.getStepX()*8+side.getStepX()*7,4,forward.getStepZ()*8+side.getStepZ()*7);
            Vec3 look=target.subtract(viewpoint.add(0,p.getEyeHeight(),0));p.setGameMode(GameType.SPECTATOR);
            p.teleportTo(p.serverLevel(),viewpoint.x,viewpoint.y,viewpoint.z,yaw(look),pitch(look));
        });
        h.action("show the actual native private aircraft model",()->{mc.options.hideGui=true;mc.options.setCameraType(CameraType.FIRST_PERSON);});
        h.waitFor(image+" actual native renderer synchronized",()->galleryReady(entry));
        h.waitTicks(image+" native mesh settles",25);h.capture(image,false,()->galleryReady(entry));
        h.action("record the actual native aircraft mesh and textures",()->{
            entry.renderer=renderer(entry);if(reloaded)h.receipt("reopened_private_aircraft_renderer",entry.renderer);
        });
    }

    private void appendFlight(Aircraft entry){
        h.serverAction("approach the actual native pilot seat",p->{
            require(activeFlight==null&&!p.isPassenger(),"A pilot journey is already active");var body=p.serverLevel().getEntity(entry.entity);require(body!=null,"Owned native aircraft is absent");
            Vec3 at=body.position().add(0,0,-2.6);p.setGameMode(GameType.SURVIVAL);p.teleportTo(p.serverLevel(),at.x,at.y,at.z,0,15);viewpoint=at;
        });
        h.waitFor("native aircraft and survival pilot synchronized",()->clientBody(entry)!=null&&mc.player!=null&&mc.player.position().distanceToSqr(viewpoint)<4&&mc.screen==null);
        h.action("board using the real native entity interaction",()->{releaseKeys();mc.gameMode.interact(mc.player,clientBody(entry),InteractionHand.MAIN_HAND);});
        h.waitFor("real client native pilot seat occupied",()->mc.player!=null&&mc.player.getVehicle()==clientBody(entry));
        h.serverAction("verify the exact registered native pilot before flight",p->{
            Frame start=frame(p,entry);require(start.pilot&&start.ground&&start.throttle==0&&start.health==start.maximum,"The actual survival owner is not safely piloting the registered native aircraft");
            entry.flight=new Flight(entry,start);
        });
        h.action("start native keyboard-controlled private flight",()->{
            mc.options.hideGui=true;mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);activeFlight=entry.flight;
        });
        h.waitFor(entry.name+" actual takeoff",()->flightState(entry)&&entry.flight.airborne);
        h.capture(entry.name+"_airborne",false,()->flightState(entry)&&clientBody(entry)!=null&&clientBody(entry).getY()>entry.flight.start.position.y+3);
        h.waitFor(entry.name+" controlled landing and apron return",()->flightState(entry)&&entry.flight.done);
        h.serverAwait("verify the native private aircraft is landed and stopped",p->{
            Frame end=frame(p,entry);entry.flight.observe(end);
            if(!end.ground||end.throttle!=0||end.motion.lengthSqr()>.0025)return false;
            require(end.pilot&&end.position.distanceToSqr(PrivateAircraftService.collectionPosition(entry.facility))<=12*12,"Native flight did not return to its real authorized apron");
            require(end.health==entry.flight.start.health&&entry.flight.peak>entry.flight.start.position.y+(entry==helicopter?8:5)
                    &&entry.flight.travelled>(entry==helicopter?8:28),"Native flight lacks actual undamaged movement and altitude proof");
            require(end.fuel<entry.flight.start.fuel||end.fuel==entry.flight.start.fuel&&end.burn<entry.flight.start.burn,"The actual native engine did not consume fuel");
            require(entry!=helicopter||entry.flight.maximumYawChange>=20,"Native helicopter steering was never observed");
            entry.flight.end=end;return true;
        });
        h.action("release native controls after landing",()->{releaseKeys();activeFlight=null;mc.options.keyShift.setDown(true);});
        h.waitTicks("ordinary native pilot dismount key",4);
        h.action("release the native dismount key",()->mc.options.keyShift.setDown(false));
        h.waitFor("native client pilot dismounted",()->mc.player!=null&&!mc.player.isPassenger());
        h.serverAction("record the completed actual native private flight",p->{
            require(!p.isPassenger(),"Native server pilot is still mounted");require(PlayerGuildFunds.balance(p)==entry.goldAfter,"Native flight charged the owner a second time");
            h.receipt(entry.name+"_flight",entry.flight.receipt());
        });
        h.action("restore the normal camera after private flight",()->mc.options.setCameraType(CameraType.FIRST_PERSON));
    }

    private void appendStorage(Aircraft entry,boolean reloaded){
        terminal.openTerminal(()->entry.facility,CityTerminalNetwork.Section.GARAGE,entry.name+" storage");
        terminal.uiAction("store the same native aircraft and its contents",a->a.verb().equals("vehicle_store")&&a.target().equals(entry.id.toString()));
        h.serverAction("verify one stored native aircraft and no duplicate body",p->{
            var saved=TransportService.state(p.server).vehicle(entry.id);require(saved.status()==TransportState.VehicleStatus.STORED&&!saved.nativeData().isBlank()
                    &&p.serverLevel().getEntity(entry.entity)==null&&saved.owner().id().equals(entry.owner),"Aircraft storage failed to retain its exact native identity and contents");
            if(reloaded)h.receipt("reopened_private_aircraft_storage",Map.of("registration",entry.id.toString(),"native_entity",entry.entity.toString(),
                    "owner_uuid",entry.owner.toString(),"native_data_sha256",sha256(saved.nativeData()),"duplicate_body_count",0));
        });
        h.action("close the private aircraft storage menu",()->h.click("Close"));
    }

    /** Active native keyboard trial; no aircraft/world mutation. */
    public boolean controlsActive(){return activeFlight!=null&&!activeFlight.done;}

    private void clientTick(ClientTickEvent.Post event){
        Flight flight=activeFlight;if(flight==null)return;
        try{flight.tick();}catch(Throwable failure){flight.failure=failure;releaseKeys();activeFlight=null;}
    }
    private boolean flightState(Aircraft entry){
        if(entry.flight.failure!=null)throw new IllegalStateException("Actual private flight failed: "+entry.name,entry.flight.failure);
        return true;
    }

    /** Keys are ordinary client bindings. The async task only observes immutable
     * authoritative server samples; it never controls the aircraft. */
    private final class Flight {
        final Aircraft entry;final Frame start;final List<Map<String,Object>> samples=new ArrayList<>();
        Frame previous,end;CompletableFuture<Frame> pending;
        Throwable failure;boolean airborne,done;int phase,clientTicks,landingTick,nextThrottleTick;
        double travelled,peak,maximumStep,maximumYawChange,maximumPitch;
        Flight(Aircraft entry,Frame start){this.entry=entry;this.start=start;previous=start;peak=start.position.y;sample(start);}
        void tick(){
            if(done){releaseKeys();return;}require(mc.screen==null,"A native screen interrupted private aircraft control");
            PlaneEntity body=clientBody(entry);require(body!=null&&mc.player!=null&&mc.player.getVehicle()==body,"The real native pilot/body was replaced during flight");
            require(++clientTicks<=2400,"Native private flight did not complete within its bounded trial: "+diagnostics(body));
            if(pending!=null&&pending.isDone()){observe(pending.join());pending=null;}
            if(pending==null&&clientTicks%4==0){var server=mc.getSingleplayerServer();require(server!=null,"Native integrated server disappeared during flight");
                pending=server.submit(()->{var p=server.getPlayerList().getPlayer(entry.owner);require(p!=null,"The actual aircraft owner is absent");return frame(p,entry);});}
            double altitude=body.getY()-start.position.y,distance=body.position().distanceTo(start.position);
            if(phase==0){
                throttle(body,5);ClientEventHandler.moveHeliUpKey.setDown(entry==helicopter);
                setPitch(entry==helicopter?0:body.getXRot()<14?1:0);
                if(altitude>(entry==helicopter?6:5)&&(entry==helicopter||distance>28)){
                    airborne=true;phase=entry==helicopter?1:2;landingTick=clientTicks;setPitch(0);ClientEventHandler.moveHeliUpKey.setDown(false);
                }
            }else if(phase==1){
                throttle(body,5);ClientEventHandler.moveHeliUpKey.setDown(false);setPitch(0);
                double angle=Math.abs(Mth.wrapDegrees(body.getYRot()-start.yaw));mc.options.keyRight.setDown(angle<25);
                if(altitude>9&&angle>=25){mc.options.keyRight.setDown(false);phase=2;landingTick=clientTicks;}
            }else if(phase==2){
                throttle(body,0);ClientEventHandler.moveHeliUpKey.setDown(false);mc.options.keyRight.setDown(false);mc.options.keyLeft.setDown(false);
                setPitch(entry==helicopter?0:body.getXRot()<-4?1:body.getXRot()>-2?-1:0);
                if(body.onGround()&&clientTicks>landingTick+20&&body.getDeltaMovement().lengthSqr()<.0025){setPitch(0);phase=entry==helicopter?4:3;}
            }else if(phase==3){
                require(body.onGround(),"Apron taxi unexpectedly took off");setPitch(0);
                Vec3 delta=PrivateAircraftService.collectionPosition(entry.facility).subtract(body.position());double horizontal=delta.horizontalDistance();
                float error=Mth.wrapDegrees(yaw(delta)-body.getYRot());if(error<-170)error+=360;
                mc.options.keyLeft.setDown(horizontal>9&&error<-4);mc.options.keyRight.setDown(horizontal>9&&error>4);
                throttle(body,horizontal>9?1:0);
                if(horizontal<=10&&body.getThrottle()==0&&body.getDeltaMovement().lengthSqr()<.0025)phase=4;
            }
            if(phase==4){releaseKeys();done=true;}
            if(clientTicks%100==0)LOG.info("Native private aircraft {}: {}",entry.name,diagnostics(body));
        }
        void throttle(PlaneEntity body,int target){
            if(body.getThrottle()==target||clientTicks<nextThrottleTick)return;
            KeyMapping.click((body.getThrottle()<target?ClientEventHandler.throttleUp:ClientEventHandler.throttleDown).getKey());nextThrottleTick=clientTicks+3;
        }
        void observe(Frame frame){
            require(frame.entity.equals(entry.entity)&&frame.pilot,"Authoritative native aircraft identity or pilot changed during flight");
            require(frame.health==start.health,"Actual native flight collided or damaged the aircraft");
            long ticks=frame.tick-previous.tick;require(ticks>=0,"Native flight observation clock moved backwards");
            double step=frame.position.distanceTo(previous.position);require(step<=2+8*ticks,"Aircraft movement exceeds native continuity bounds");
            travelled+=step;maximumStep=Math.max(maximumStep,step);peak=Math.max(peak,frame.position.y);
            maximumYawChange=Math.max(maximumYawChange,Math.abs(Mth.wrapDegrees(frame.yaw-start.yaw)));maximumPitch=Math.max(maximumPitch,Math.abs(frame.pitch));
            previous=frame;if(samples.size()<512&&(samples.isEmpty()||frame.tick-((Number)samples.getLast().get("tick")).longValue()>=5))sample(frame);
        }
        void sample(Frame frame){Map<String,Object> value=new LinkedHashMap<>();value.put("tick",frame.tick);value.put("native_entity",frame.entity.toString());
            value.put("position",point(frame.position));value.put("velocity",point(frame.motion));value.put("throttle",frame.throttle);value.put("pitch",frame.pitch);value.put("yaw",frame.yaw);
            value.put("fuel_items",frame.fuel);value.put("burn_ticks",frame.burn);value.put("health",frame.health);value.put("ground",frame.ground);samples.add(Map.copyOf(value));}
        String diagnostics(PlaneEntity body){return "phase="+phase+" tick="+clientTicks+" position="+body.position()+" velocity="+body.getDeltaMovement()
                +" throttle="+body.getThrottle()+" pitch="+body.getXRot()+" yaw="+body.getYRot()+" ground="+body.onGround()+" peak="+peak+" travel="+travelled;}
        Map<String,Object> receipt(){
            Map<String,Object> value=new LinkedHashMap<>();value.put("owner_uuid",entry.owner.toString());value.put("registration",entry.id.toString());value.put("native_entity",entry.entity.toString());
            value.put("model",entry.model);value.put("facility",entry.facility.id());value.put("start",point(start.position));value.put("end",point(end.position));value.put("peak_altitude",peak);
            value.put("observed_distance",travelled);value.put("native_ticks",end.tick-start.tick);value.put("health_before",start.health);value.put("health_after",end.health);
            value.put("fuel_before",start.fuel);value.put("fuel_after",end.fuel);value.put("burn_ticks_before",start.burn);value.put("burn_ticks_after",end.burn);value.put("native_fuel_cost",end.fuelCost);
            value.put("maximum_yaw_change",maximumYawChange);value.put("maximum_pitch",maximumPitch);value.put("maximum_observed_step",maximumStep);value.put("samples",List.copyOf(samples));
            value.put("input_policy","Native Simple Planes key bindings, ordinary A/D and sneak; authenticated native client handlers send all controls");
            value.put("body_teleports",0);value.put("route_preload_requests",0);value.put("native_engine",FurnaceEngineUpgrade.class.getName());return Map.copyOf(value);
        }
    }

    private Frame frame(ServerPlayer player,Aircraft entry){
        var raw=player.serverLevel().getEntity(entry.entity);require(raw instanceof PlaneEntity,"The authoritative registered aircraft body is absent");var body=(PlaneEntity)raw;
        require(SimplePlanesAdapter.matches(body,entry.model)&&body.getPersistentData().hasUUID(SimplePlanesAdapter.VEHICLE_TAG)
                &&body.getPersistentData().getUUID(SimplePlanesAdapter.VEHICLE_TAG).equals(entry.id),"Native aircraft registration or type changed");
        require(body.engineUpgrade instanceof FurnaceEngineUpgrade,"Native furnace engine is absent");var engine=(FurnaceEngineUpgrade)body.engineUpgrade;
        return new Frame(player.serverLevel().getGameTime(),body.getUUID(),body.position(),body.getDeltaMovement(),body.getXRot(),body.getYRot(),body.getHealth(),body.getMaxHealth(),
                body.getThrottle(),engine.itemStackHandler.getStackInSlot(0).getCount(),engine.burnTime,body.getFuelCost(),body.onGround(),body.getControllingPassenger()==player&&!player.isCreative());
    }
    private PlaneEntity clientBody(Aircraft entry){return mc.level!=null&&mc.level.getEntity(entry.clientId) instanceof PlaneEntity body&&body.getUUID().equals(entry.entity)?body:null;}
    private boolean galleryReady(Aircraft entry){
        var body=clientBody(entry);if(body==null||mc.player==null||mc.screen!=null||mc.player.position().distanceToSqr(viewpoint)>4||!realModel(body))return false;
        return mc.level.clip(new ClipContext(mc.player.getEyePosition(),body.position().add(0,1.2,0),ClipContext.Block.VISUAL,ClipContext.Fluid.NONE,mc.player)).getType()==HitResult.Type.MISS;
    }
    private boolean realModel(PlaneEntity body){return mc.getEntityRenderDispatcher().getRenderer(body) instanceof PlaneRenderer<?>
            &&mc.getResourceManager().getResource(PlaneRenderer.getMaterialTexture(body)).isPresent();}
    private Map<String,Object> renderer(Aircraft entry){
        try{var body=clientBody(entry);require(body!=null&&realModel(body),"Native aircraft model is not actually loaded");var renderer=mc.getEntityRenderDispatcher().getRenderer(body);
            var modelField=PlaneRenderer.class.getDeclaredField("planeEntityModel");modelField.setAccessible(true);var metalField=PlaneRenderer.class.getDeclaredField("planeMetalModel");metalField.setAccessible(true);
            var textureField=PlaneRenderer.class.getDeclaredField("metalTexture");textureField.setAccessible(true);var texture=(ResourceLocation)textureField.get(renderer);
            String model=modelField.get(renderer).getClass().getName(),metal=metalField.get(renderer).getClass().getName();String expected=entry==helicopter?"Helicopter":"LargePlane";
            require(model.endsWith(expected+"Model")&&metal.endsWith(expected+"MetalModel")&&mc.getResourceManager().getResource(texture).isPresent(),"The native aircraft or metal mesh/texture is missing");
            return Map.of("model",entry.model,"native_entity",entry.entity.toString(),"registration",entry.id.toString(),"native_model_class",model,
                    "native_metal_model_class",metal,"native_renderer_class",renderer.getClass().getName(),"material_texture",PlaneRenderer.getMaterialTexture(body).toString(),"metal_texture",texture.toString());
        }catch(ReflectiveOperationException error){throw new IllegalStateException("Cannot inspect the exact native aircraft renderer",error);}
    }
    private Map<String,Object> galleryReceipt(Aircraft entry){
        Map<String,Object> value=new LinkedHashMap<>();value.put("model",entry.model);value.put("registration",entry.id.toString());value.put("native_entity",entry.entity.toString());
        value.put("owner_uuid",entry.owner.toString());value.put("facility",entry.facility.id());value.put("facility_kind",entry.kind.name());value.put("property_price",entry.propertyPrice);
        value.put("property_gold_before",entry.propertyGoldBefore);value.put("property_gold_after",entry.propertyGoldAfter);value.put("purchase_price",entry.purchasePrice);
        value.put("wallet_before",entry.goldBefore);value.put("wallet_after",entry.goldAfter);value.put("native_engine",FurnaceEngineUpgrade.class.getName());value.put("fuel_items",entry.collected.fuel);
        value.put("renderer",entry.renderer);value.put("native_data_sha256",sha256(entry.saved.nativeData()));return Map.copyOf(value);
    }
    private void setPitch(int value){ClientEventHandler.pitchUp.setDown(value>0);ClientEventHandler.pitchDown.setDown(value<0);}
    private void releaseKeys(){
        for(KeyMapping key:List.of(ClientEventHandler.moveHeliUpKey,ClientEventHandler.pitchUp,ClientEventHandler.pitchDown,ClientEventHandler.yawLeft,ClientEventHandler.yawRight,
                ClientEventHandler.throttleUp,ClientEventHandler.throttleDown,mc.options.keyUp,mc.options.keyDown,mc.options.keyLeft,mc.options.keyRight,mc.options.keyJump,mc.options.keyShift))key.setDown(false);
    }
    private static float yaw(Vec3 delta){return(float)Math.toDegrees(Math.atan2(-delta.x,delta.z));}
    private static float pitch(Vec3 delta){return(float)-Math.toDegrees(Math.atan2(delta.y,delta.horizontalDistance()));}
    private static List<Double> point(Vec3 p){return List.of(p.x,p.y,p.z);}
    private static net.minecraft.nbt.CompoundTag parse(String value){try{return net.minecraft.nbt.TagParser.parseTag(value);}catch(Exception error){throw new IllegalStateException("Invalid saved native aircraft",error);}}
    private static String sha256(String text){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));}catch(Exception error){throw new IllegalStateException(error);}}
    private static void require(boolean condition,String message){if(!condition)throw new IllegalStateException(message);}
}
