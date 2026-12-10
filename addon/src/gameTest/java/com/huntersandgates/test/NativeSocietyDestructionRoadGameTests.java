package com.huntersandgates.test;

import com.huntersandgates.destruction.DestructionLedger;
import com.huntersandgates.destruction.DestructionPolicy;
import com.huntersandgates.destruction.DestructionProfile;
import com.huntersandgates.destruction.DestructionSavedData;
import com.huntersandgates.destruction.DestructionService;
import com.huntersandgates.integration.WorldIntegrationEvent;
import com.huntersandgates.integration.WorldIntegrationEvents;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.roads.RoadConstructionPlan;
import com.huntersandgates.transport.roads.RoadConstructionServer;
import com.huntersandgates.transport.roads.RoadSurfacePalette;
import com.huntersandgates.transport.service.DestructionRoadProjection;
import com.huntersandgates.transport.service.RoadVehicleRoute;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Actual native block writes, wallet and owner codecs in the existing bounded
 * road fixture. This is not a generated-world or separate-process journey receipt. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyDestructionRoadGameTests {
    private NativeSocietyDestructionRoadGameTests() {}

    @GameTest(template="empty",timeoutTicks=2400,batch="huntersgates_native_destruction_road")
    public static void recordedRoadDamageSurvivesOwnerReloadAndOnlyFundedPhysicalRepairReleasesItsSource(GameTestHelper helper) throws Exception {
        var journal = DestructionJournalFixtureScope.open(helper.getLevel());
        final NativeTransportRecoveryGameTests.Fixture fixture;
        try {fixture = new NativeTransportRecoveryGameTests.Fixture(helper);}
        catch(Exception|Error failure){try{journal.close();}catch(Throwable cleanup){failure.addSuppressed(cleanup);}throw failure;}
        Runnable cleanup=()->{try{fixture.close();}finally{journal.close();}};
        long started = System.nanoTime();
        NativeFixtureReadiness.run(helper,"native_destruction_road",fixture::entityChunksReady,2200,()->{
            var server = fixture.level.getServer();
            var originalPolicy = DestructionService.data(server).ledger().policy();
            try {
                fixture.publish(helper);
                exercise(helper,fixture);
            } finally {
                try {var data = DestructionService.data(server); data.ledger().policy(originalPolicy); data.setDirty();}
                finally {cleanup.run();}
            }
            helper.succeed();
        },cleanup,()->NativeFixtureReadiness.describe(fixture.level,fixture.chunks,fixture.garage.groundY()+1,started));
    }

    @GameTest(template="empty",timeoutTicks=100,batch="huntersgates_native_destruction_scope")
    public static void destructionFixtureRestoresOriginalNativeJournalAndSessionAfterFailure(GameTestHelper helper)throws Exception {
        var server=helper.getLevel().getServer();
        var original=DestructionService.data(server);var before=original.save(new CompoundTag(),helper.getLevel().registryAccess());
        boolean interrupted=false;
        try(var viewer=TestHunters.unawakened(helper)){
            DestructionService.snapshot(viewer.player);
            try(var scope=DestructionJournalFixtureScope.open(helper.getLevel())){
                var copy=DestructionService.data(server);
                helper.assertTrue(copy!=original&&scope.original()==original,"Only the test's isolated owner may receive temporary journal changes");
                copy.ledger().policy(copy.ledger().policy().withRepairDelay(copy.ledger().policy().repairDelayTicks()==0?1:0));copy.setDirty();
                DestructionService.snapshot(viewer.player);
                helper.assertTrue(scope.independentSession(),"The fixture cannot advance the original destruction session");
                throw new IllegalStateException("intentional fixture interruption");
            }catch(IllegalStateException expected){
                helper.assertTrue(expected.getMessage().equals("intentional fixture interruption"),"Only the deliberate component interruption is handled");
                interrupted=true;
            }
        }
        helper.assertTrue(interrupted&&DestructionService.data(server)==original
                        &&before.equals(original.save(new CompoundTag(),helper.getLevel().registryAccess())),
                "Failure cleanup restores the exact original owner and journal bytes without retiring any preexisting entry");
        helper.succeed();
    }

    private static void exercise(GameTestHelper h,NativeTransportRecoveryGameTests.Fixture f) {
        var level=f.level;var server=level.getServer();
        var plan=RoadConstructionServer.planFor(level).orElseThrow();
        var path=new RoadVehicleRoute(plan).route(new Point((int)Math.floor(f.pickup.x),(int)Math.floor(f.pickup.z)),
                new Point(f.garage.entrance().getX(),f.garage.entrance().getZ())).orElseThrow();
        var sample=originalRepairSample(h,f,plan,path);
        var point=new Vec3(sample.x(),sample.y(),sample.z());
        var pavement=BlockPos.containing(sample.x(),sample.y()-1e-7,sample.z());
        var column=plan.surface(pavement.getX(),pavement.getZ()).orElseThrow();
        var original=level.getBlockState(pavement);
        h.assertTrue(original.equals(RoadSurfacePalette.legacy().surface(column,pavement.getX(),pavement.getZ()))
                        &&RoadConstructionServer.traversableLoaded(level,pavement.getX(),pavement.getZ())
                        &&AutomobilityAdapter.clearRoad(level,plan,point,2.5,3),
                "The actual production-kernel fixture has its original completed and physically clear road column");
        var state=TransportService.state(server);
        String cell=RoadVehicleRoute.cell(pavement.getX(),pavement.getZ());
        var route=new TransportState.Route("destruction/"+UUID.randomUUID(),"test/start","test/end",TransportState.Mode.BUS,
                0,64,4,20,1,TransportState.ServiceStatus.READY,"fixture-existing-ledger",List.of(cell));
        state.register(route);
        var account=new TransportState.Actor(TransportState.ActorKind.CIVILIAN,UUID.randomUUID());
        long cycle=SocietyServices.nativeData(server).getSimulationCycle();
        var trip=state.book(UUID.randomUUID(),account,TransportState.Purpose.COMMUTE,List.of(route),cycle,"");
        var saved=DestructionService.data(server);
        saved.ledger().policy(DestructionPolicy.defaults().withMode(DestructionPolicy.Mode.REALISTIC)
                .withPlayerProperty(true).withAutomaticPublicRepairs(false).withBudgets(256,4096).withRepairDelay(0));saved.setDirty();
        var attacker=h.spawnWithNoFreeWill(EntityType.ZOMBIE,new BlockPos(1,2,1));
        attacker.setNoGravity(true);attacker.moveTo(point.x+5,point.y,point.z+5,0,0);
        try {
            DestructionService.impact(attacker,UUID.randomUUID(),Vec3.atCenterOf(pavement),DestructionProfile.BEAM,.25,1024);
            DestructionService.process(server);
        } finally {attacker.discard();}
        var entry=saved.ledger().activeEntry(DestructionService.key(level,pavement)).orElseThrow();
        h.assertTrue(BlockPos.of(entry.key().position()).equals(pavement)&&DestructionRoadProjection.cell(entry).equals(cell),
                "The original journal's active native coordinate codec closes the same physical road cell");
        h.assertTrue(entry.status()==DestructionLedger.Status.DAMAGED&&level.getBlockState(pavement).isAir(),
                "The original attack owner actually removed the recorded road block; no journal entry was synthesized");
        boolean routeDenied=!state.available(route),physicalDenied=!AutomobilityAdapter.clearRoad(level,plan,point,2.5,3);
        if(!routeDenied||!physicalDenied) {
            var observedState=state;var observedJournal=saved;
            new NativeFailureObservation(h.testInfo.getTestName(),line->
                    org.slf4j.LoggerFactory.getLogger(NativeFailureObservation.class).info(line)).capture(()->
                    roadFailure(f,observedState,observedJournal,entry,plan,pavement,column,point,original,route,routeDenied,physicalDenied));
        }
        h.assertTrue(routeDenied&&physicalDenied,
                "Both the native physical clearance and existing route ledger deny the actual hole");
        UUID other=UUID.randomUUID();
        WorldIntegrationEvents.publish(server,new WorldIntegrationEvent.IncidentRoadClosure(entry.incident(),pavement.getX(),pavement.getZ(),0));
        WorldIntegrationEvents.publish(server,new WorldIntegrationEvent.IncidentRoadClosure(other,pavement.getX(),pavement.getZ(),0));
        state.closeRoad(cell,true);
        WorldIntegrationEvents.publish(server,new WorldIntegrationEvent.IncidentRoadRelease(entry.incident()));
        h.assertTrue(!state.available(route),"Releasing the combat incident cannot reopen its independently recorded destruction");
        state.holdObserved(trip.id(),cycle+1000);state.advanceOffscreen(trip.id(),cycle+1001);
        h.assertTrue(state.trip(trip.id()).status()==TransportState.Status.DISRUPTED&&state.trip(trip.id()).elapsed()==0
                        &&state.trip(trip.id()).refundable()==4&&state.refund(account)==0&&state.revenue(0)==0,
                "Observed waiting and offscreen progression keep the original escrow without fabricated travel or refunds");
        long revision=state.changes();
        state=reloadOwners(f);
        saved=DestructionService.data(server);
        h.assertTrue(state.changes()==revision&&saved.ledger().entry(entry.id()).orElseThrow().equals(entry)
                        &&!state.available(route)&&state.trip(trip.id()).refundable()==4,
                "Actual native owner NBT reload and startup reconciliation preserve original journal, restriction and escrow idempotently");
        var forged=new DestructionLedger.Entry(entry.id(),entry.incident(),entry.actor(),entry.key(),entry.original(),entry.damaged(),
                entry.createdTick(),entry.lastDamageTick(),DestructionLedger.Status.RESTORED);
        WorldIntegrationEvents.publish(server,new WorldIntegrationEvent.DestructionObserved(forged,saved.ledger().changes(),cycle,false));
        h.assertTrue(!state.available(route)&&saved.ledger().entry(entry.id()).orElseThrow().status()==DestructionLedger.Status.DAMAGED,
                "A forged restoration observation cannot mutate either authoritative owner");
        long funds=PlayerGuildFunds.balance(f.owner.player);
        String sponsorship=DestructionService.sponsor(f.owner.player,entry.incident());
        int visits=(saved.ledger().entries().size()+31)/32+1;
        for(int i=0;i<visits;i++)DestructionService.processRepairs(server);
        var restored=saved.ledger().entry(entry.id()).orElseThrow();
        long afterFunds=PlayerGuildFunds.balance(f.owner.player);
        if(restored.status()!=DestructionLedger.Status.RESTORED||saved.ledger().paidRestoration(entry.id()).isEmpty()
                ||!level.getBlockState(pavement).equals(original)||afterFunds!=funds-1){
            var observedJournal=saved;
            new NativeFailureObservation(h.testInfo.getTestName(),line->
                org.slf4j.LoggerFactory.getLogger(NativeFailureObservation.class).info(line)).capture(()->
                    repairFailure(f,observedJournal,restored,pavement,original,funds,afterFunds,sponsorship,visits));
        }
        h.assertTrue(restored.status()==DestructionLedger.Status.RESTORED&&saved.ledger().paidRestoration(entry.id()).isPresent()
                        &&level.getBlockState(pavement).equals(original)&&afterFunds==funds-1,
                "One real native wallet debit funds the actual original block restoration and its exact existing receipt");
        h.assertTrue(AutomobilityAdapter.clearRoad(level,plan,point,2.5,3)&&!state.available(route),
                "Physical repair removes only destruction's restriction; manual and other incident restrictions remain");
        WorldIntegrationEvents.publish(server,new WorldIntegrationEvent.IncidentRoadRelease(other));
        h.assertTrue(!state.available(route),"The final independent manual closure is still authoritative");
        state.closeRoad(cell,false);h.assertTrue(state.available(route),"Only each source's own release makes this service available");
        var publishedRoad=f.roads.remove(level);
        try {
            WorldIntegrationEvents.publish(server,new WorldIntegrationEvent.DestructionObserved(restored,saved.ledger().changes(),cycle,false));
            h.assertTrue(!state.available(route),"A missing published road owner cannot turn paid status into physical road proof");
        } finally {f.roads.put(level,publishedRoad);}
        WorldIntegrationEvents.publish(server,new WorldIntegrationEvent.DestructionObserved(restored,saved.ledger().changes(),cycle,false));
        h.assertTrue(state.available(route)&&level.getEntity(f.entity)==f.original&&!f.original.isRemoved()
                        &&PlayerGuildFunds.balance(f.owner.player)==funds-1,
                "Current road evidence releases the same source with the original native body and exactly one debit");
        state.advanceOffscreen(trip.id(),cycle+1002);
        h.assertTrue(state.trip(trip.id()).elapsed()==1&&state.trip(trip.id()).refundable()==4,
                "Reopening does not credit the time the actual damaged road was unavailable");
    }

    /** Prefer the original sample, then inspect only its already constructed route
     * prefix. Nearby native actors remain untouched and retain their repair veto. */
    private static RoadVehicleRoute.Sample originalRepairSample(GameTestHelper h,NativeTransportRecoveryGameTests.Fixture f,
            RoadConstructionPlan plan,RoadVehicleRoute.Path path) {
        double preferred=Math.min(24,path.distance()/2.0);
        int inspected=0,roadRejected=0,dangerRejected=0,occupiedRejected=0;
        RoadVehicleRoute.Sample selected=null;
        for(int step=0;step<=Math.ceil(preferred);step++) {
            var sample=path.sample(Math.max(0,preferred-step),2);inspected++;
            var pavement=BlockPos.containing(sample.x(),sample.y()-1e-7,sample.z());
            var column=plan.surface(pavement.getX(),pavement.getZ()).orElse(null);
            var chunk=f.level.getChunkSource().getChunkNow(pavement.getX()>>4,pavement.getZ()>>4);
            if(column==null||chunk==null
                    ||!chunk.getBlockState(pavement).equals(RoadSurfacePalette.legacy().surface(column,pavement.getX(),pavement.getZ()))
                    ||!RoadConstructionServer.traversableLoaded(f.level,pavement.getX(),pavement.getZ())
                    ||!AutomobilityAdapter.clearRoad(f.level,plan,new Vec3(sample.x(),sample.y(),sample.z()),2.5,3)) {
                roadRejected++;continue;
            }
            // Observe the same native danger and occupancy prerequisites as repairWork before causing damage.
            if(!f.level.getEntitiesOfClass(Mob.class,new AABB(pavement).inflate(16),mob->mob.isAlive()
                    &&(mob.getTarget()!=null||mob.getType().getCategory()==MobCategory.MONSTER
                    ||mob.getPersistentData().hasUUID("hs_gate_break_id"))).isEmpty()) {dangerRejected++;continue;}
            if(!f.level.getEntities((Entity)null,new AABB(pavement),entity->entity instanceof LivingEntity
                    ||entity.canBeCollidedWith()).isEmpty()) {occupiedRejected++;continue;}
            selected=sample;break;
        }
        var evidence=Map.<String,Object>of("trigger","original_repair_column_selection","preferred_distance",preferred,
                "selected_distance",selected==null?-1:selected.distance(),"candidates_inspected",inspected,
                "road_rejected",roadRejected,"danger_rejected",dangerRejected,"occupied_rejected",occupiedRejected);
        new NativeFailureObservation(h.testInfo.getTestName(),line->
                org.slf4j.LoggerFactory.getLogger(NativeFailureObservation.class).info(line)).capture(()->evidence);
        h.assertTrue(selected!=null,"The existing route prefix through the original sample must contain an original completed road column safe for funded repair: "+evidence);
        return selected;
    }

    /** Failure-only existing-owner and loaded-body facts at the original repair assertion. */
    @SuppressWarnings("unchecked")
    private static Map<String,?> repairFailure(NativeTransportRecoveryGameTests.Fixture f,DestructionSavedData saved,
            DestructionLedger.Entry entry,BlockPos pavement,net.minecraft.world.level.block.state.BlockState original,
            long before,long after,String sponsorship,int visits){
        var row=new java.util.LinkedHashMap<String,Object>();var level=f.level;var server=level.getServer();
        row.put("trigger","original_funded_repair_assertion");row.put("game_time",level.getGameTime());
        row.put("entry_id",entry.id());row.put("entry_incident",entry.incident().toString());row.put("entry_status",entry.status().name());
        row.put("pavement",List.of(pavement.getX(),pavement.getY(),pavement.getZ()));row.put("last_damage_tick",entry.lastDamageTick());
        row.put("paid_restoration_present",saved.ledger().paidRestoration(entry.id()).isPresent());
        var chunk=level.getChunkSource().getChunkNow(pavement.getX()>>4,pavement.getZ()>>4);
        row.put("pavement_chunk_loaded",chunk!=null);
        if(chunk!=null){row.put("current_block",com.huntersandgates.destruction.DestructionBlockStates.encode(chunk.getBlockState(pavement)));
            row.put("original_block_restored",chunk.getBlockState(pavement).equals(original));}
        row.put("funds_before",before);row.put("funds_after",after);row.put("sponsor_response",sponsorship);row.put("repair_visits",visits);
        row.put("payer_registered_original",server.getPlayerList().getPlayer(f.owner.player.getUUID())==f.owner.player);
        row.put("journal_entries",saved.ledger().entries().size());row.put("repair_delay",saved.ledger().policy().repairDelayTicks());
        row.put("per_tick_mutations",saved.ledger().policy().perTickMutations());row.put("per_tick_inspections",saved.ledger().policy().perTickInspections());
        row.put("gate_incident",saved.isGateIncident(entry.incident()));
        var jobs=saved.ledger().jobs().stream().filter(job->job.incident().equals(entry.incident())).limit(4).toList();
        row.put("matching_jobs",jobs.size());
        for(int i=0;i<jobs.size();i++)row.put("job_"+i,jobs.get(i).toString());
        var unsafe=new java.util.ArrayList<net.minecraft.world.entity.Mob>();
        level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(net.minecraft.world.entity.Mob.class),new net.minecraft.world.phys.AABB(pavement).inflate(16),
            mob->mob.isAlive()&&(mob.getTarget()!=null||mob.getType().getCategory()==net.minecraft.world.entity.MobCategory.MONSTER
                ||mob.getPersistentData().hasUUID("hs_gate_break_id")),unsafe,16);
        row.put("unsafe_mob_count_up_to_16",unsafe.size());
        for(int i=0;i<Math.min(4,unsafe.size());i++){var mob=unsafe.get(i);row.put("unsafe_mob_"+i,
            mob.getStringUUID()+"/"+net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType())+"/"+mob.position()+"/target="+(mob.getTarget()==null?"none":mob.getTarget().getStringUUID()));}
        var occupants=new java.util.ArrayList<net.minecraft.world.entity.Entity>();
        level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(net.minecraft.world.entity.Entity.class),new net.minecraft.world.phys.AABB(pavement),
            entity->entity instanceof net.minecraft.world.entity.LivingEntity||entity.canBeCollidedWith(),occupants,8);
        row.put("pavement_occupants_up_to_8",occupants.size());
        for(int i=0;i<Math.min(2,occupants.size());i++){var entity=occupants.get(i);row.put("pavement_occupant_"+i,entity.getStringUUID()+"/"+entity.getType()+"/"+entity.position());}
        try{
            var sessions=DestructionService.class.getDeclaredField("SESSIONS");sessions.setAccessible(true);
            var session=((Map<MinecraftServer,?>)sessions.get(null)).get(server);row.put("session_present",session!=null);
            if(session!=null)for(String name:List.of("tick","inspected","mutated","repairCursor","queued","repairing")){
                var field=session.getClass().getDeclaredField(name);field.setAccessible(true);row.put("session_"+name,field.get(session));
            }
        }catch(ReflectiveOperationException failure){row.put("session_observation_failure",failure.getClass().getName());}
        return row;
    }

    /** Reads only the fixture's existing owners and loaded column before cleanup.
     * It neither reconciles the journal nor opens a missing native save owner. */
    private static Map<String,?> roadFailure(NativeTransportRecoveryGameTests.Fixture f,TransportState state,
            DestructionSavedData journal,DestructionLedger.Entry entry,
            com.huntersandgates.transport.roads.RoadConstructionPlan plan,BlockPos pavement,
            com.huntersandgates.transport.roads.RoadConstructionPlan.Column column,Vec3 point,
            net.minecraft.world.level.block.state.BlockState original,TransportState.Route route,
            boolean routeDenied,boolean physicalDenied) {
        var facts=new java.util.LinkedHashMap<String,Object>();
        facts.put("route_denied",routeDenied);facts.put("physical_denied",physicalDenied);
        facts.put("game_time",f.level.getGameTime());facts.put("dimension",f.level.dimension().location().toString());
        facts.put("pavement",List.of(pavement.getX(),pavement.getY(),pavement.getZ()));
        facts.put("sample",List.of(point.x,point.y,point.z));
        facts.put("column_floor_y",column.floorY());facts.put("column_surface_y",column.surfaceY());
        facts.put("column_shoulder",column.shoulder());facts.put("plan_fingerprint",plan.fingerprint());
        facts.put("published_plan_same",RoadConstructionServer.planFor(f.level).orElse(null)==plan);
        facts.put("route",route.id());facts.put("route_cell",route.roadEdges().getFirst());
        facts.put("entry_id",entry.id());facts.put("entry_incident",entry.incident().toString());
        facts.put("entry_dimension",entry.key().dimension());facts.put("entry_position",entry.key().position());
        facts.put("entry_status",entry.status().name());facts.put("entry_original",entry.original());
        facts.put("journal_revision",journal.ledger().changes());
        facts.put("journal_current_entry_equal",journal.ledger().entry(entry.id()).filter(entry::equals).isPresent());
        facts.put("original_matches_entry",com.huntersandgates.destruction.DestructionBlockStates.encode(original).equals(entry.original()));
        String cell=DestructionRoadProjection.cell(entry);
        facts.put("entry_cell",cell);facts.put("effective_cell_closed",state.closedRoadEdges().contains(cell));
        facts.put("transport_revision",state.changes());facts.put("projection_ready",state.destructionProjectionReady());
        var chunk=f.level.getChunkSource().getChunkNow(pavement.getX()>>4,pavement.getZ()>>4);
        facts.put("column_chunk_loaded",chunk!=null);
        if(chunk!=null) {
            facts.put("current_block",com.huntersandgates.destruction.DestructionBlockStates.encode(chunk.getBlockState(pavement)));
            facts.put("current_column_traversable",RoadConstructionServer.traversableLoaded(f.level,pavement.getX(),pavement.getZ()));
        }
        var cache=((com.huntersandgates.society.mixin.WorkshopDataStorageAccessor)(Object)f.level.getDataStorage()).huntersgates$cachedData();
        var nativeOwner=cache.get("hunter_society");
        facts.put("cached_society_owner_same",nativeOwner==f.society.data);
        facts.put("cached_journal_same",cache.get(DestructionSavedData.NAME)==journal);
        var services=nativeOwner instanceof SocietyServicesCarrier carrier?carrier.hg$getServices():null;
        facts.put("cached_transport_same",services!=null&&services.transport()==state);
        facts.put("cached_services_quarantined",nativeOwner instanceof SocietyServicesCarrier carrier&&carrier.hg$getQuarantinedServices()!=null);
        facts.put("native_society_cycle",f.society.data.getSimulationCycle());
        try {
            var closed=TransportState.class.getDeclaredField("closedRoadEdges");closed.setAccessible(true);
            var sources=(java.util.Set<?>)closed.get(state);
            facts.put("exact_destruction_source_closed",sources.contains("destruction/"+DestructionRoadProjection.source(entry)+"/"+cell));
        } catch(ReflectiveOperationException failure) {facts.put("source_observation_failure",failure.getClass().getName());}
        return facts;
    }

    @SuppressWarnings("unchecked")
    private static TransportState reloadOwners(NativeTransportRecoveryGameTests.Fixture f) {
        try {
            var server=f.level.getServer();var original=DestructionService.data(server);
            var restored=DestructionSavedData.load(original.save(new CompoundTag(),f.level.registryAccess()),f.level.registryAccess());
            f.level.getDataStorage().set(DestructionSavedData.NAME,restored);
            var dataField=DestructionService.class.getDeclaredField("DATA");dataField.setAccessible(true);
            ((Map<MinecraftServer,DestructionSavedData>)dataField.get(null)).put(server,restored);
            var nativeReload=NativeSocietyCityLifeGameTests.load(f.society.data.save(new CompoundTag(),f.level.registryAccess()),f.level.registryAccess());
            f.society.carrier.hg$setServices(((SocietyServicesCarrier)(Object)nativeReload).hg$getServices());
            return TransportService.state(server);
        } catch (Exception failure) {throw new AssertionError("Native owner reload failed",failure);}
    }
}
