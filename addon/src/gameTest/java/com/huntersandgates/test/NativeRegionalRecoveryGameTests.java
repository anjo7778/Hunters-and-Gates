package com.huntersandgates.test;

import com.huntersandgates.food.FoodRuntime;
import com.huntersandgates.food.FoodSavedData;
import com.huntersandgates.food.NativeRegionalFoodFreight;
import com.huntersandgates.food.economy.FoodEconomy;
import com.huntersandgates.food.economy.RegionalShipment;
import com.huntersandgates.food.economy.RegionalSupplyRoute;
import com.huntersandgates.integration.NativeEntityRegistration;
import com.huntersandgates.mixin.NativeEntitySectionsAccessor;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.transport.service.BusinessFreightManifest;
import com.huntersandgates.transport.service.TransportCodec;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.VehicleRecoveryService;
import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import com.huntersandgates.transport.vehicle.RoadTrafficServer;
import io.github.foundationgames.automobility.automobile.attachment.RearAttachmentType;
import io.github.foundationgames.automobility.entity.AutomobileEntity;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.entity.Visibility;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.huntersandgates.food.economy.RegionalShipment.CargoPhase.*;
import static com.huntersandgates.food.economy.RegionalShipment.DriverLeg.*;

/** Declared original-owner recovery records and actual native section/body
 * lifecycle controls. The supplied pending job is a fixture, not evidence of
 * payment, primary-file ordering, a driven road, a tow or a process restart. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeRegionalRecoveryGameTests {
    private NativeRegionalRecoveryGameTests(){}

    @GameTest(template="empty",batch="huntersgates_regional_recovery_views",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+40)
    public static void hiddenOriginalVehicleCannotErasePendingRegionalRecoveryOrQualifyAsAbsent(GameTestHelper helper)throws Exception{
        NativeSocietyCityLifeGameTests.whenResidenceReady(helper,(fixture,observer)->{
            var level=fixture.level;var server=level.getServer();
            var active=FoodRuntime.class.getDeclaredField("ACTIVE");active.setAccessible(true);
            @SuppressWarnings("unchecked") var foodOwners=(Map<MinecraftServer,FoodSavedData>)active.get(null);
            var food=new FoodSavedData();var previousFood=foodOwners.put(server,food);
            UUID registration=UUID.randomUUID(),entity=UUID.randomUUID(),incident=UUID.randomUUID();
            var position=Vec3.atBottomCenterOf(fixture.apartment.entrance()).add(4,0,0);
            var chunk=new ChunkPos(BlockPos.containing(position));
            var sections=((NativeEntitySectionsAccessor)(Object)level).huntersgates$nativeEntitySections();
            AutomobileEntity original=null,lookalike=null;
            try{
                var state=TransportService.state(server);
                original=AutomobilityAdapter.create(level,entity,"huntersgates:city_taxi",position,0,true);
                original.getPersistentData().putUUID(AutomobilityAdapter.VEHICLE_TAG,registration);
                original.getPersistentData().putLong("huntersgates_generation",1);
                original.setRearAttachment(RearAttachmentType.CHEST);
                var cargo=new ItemStack(Items.DIAMOND,7);
                cargo.set(DataComponents.CUSTOM_NAME,Component.literal("Declared original pending recovery cargo"));
                ((Container)original.getRearAttachment()).setItem(0,cargo.copy());
                var nativeBody=AutomobilityAdapter.capture(original);
                var parked=vehicle(registration,entity,fixture.apartment.id(),TransportState.VehicleStatus.PARKED,nativeBody);
                state.registerVehicle(parked);
                helper.assertTrue(level.addFreshEntity(original)&&level.getEntity(entity)==original
                                &&NativeEntityRegistration.contains(level,original),
                        "The real native join admits the exact registered original automobile");

                var preserved=nativeBody.copy();preserved.put("HuntersGatesRecovery",pendingJob(registration,incident,fixture.apartment.id()));
                var pending=vehicle(registration,entity,fixture.apartment.id(),TransportState.VehicleStatus.RECOVERING,preserved);
                state.registerVehicle(pending);
                helper.assertTrue(!NativeRegionalFoodFreight.retainsRecoverySnapshot(level,pending),
                        "A healthy Food owner with no matching cargo does not change unrelated recovery policy");
                attachRecovery(helper,fixture,food,registration,incident);
                helper.assertTrue(!food.settings().enabled()&&NativeRegionalFoodFreight.retainsRecoverySnapshot(level,pending)
                                &&!NativeRegionalFoodFreight.retainsRecoverySnapshot(level,
                                    vehicle(registration,entity,fixture.apartment.id(),TransportState.VehicleStatus.RECOVERING,preserved)),
                        "Preservation requires the same current original record, even before a pending primary save can succeed");
                var status=VehicleRecoveryService.status(level,registration);
                helper.assertTrue(status.recovering()&&status.elapsed()==0&&status.duration()==14,
                        "The original recovery owner decodes the declared existing pending job");
                var ledger=TransportCodec.encode(state);var goods=food.economy().toJson();long money=fixture.state.totalGold();
                helper.assertTrue(bodyGate(level,entity),"A visible original may proceed only to the separate checked retirement path");

                lookalike=new AutomobileEntity(level);lookalike.load(nativeBody.copy());lookalike.setUUID(entity);
                RoadTrafficServer.left(level,lookalike);
                helper.assertTrue(!NativeEntityRegistration.contains(level,lookalike)&&ledger.equals(TransportCodec.encode(state))
                                &&level.getEntity(entity)==original,
                        "An unpublished same-UUID lookalike cannot supply native departure evidence or overwrite the pending record");
                lookalike.hitboxes.forEach(Entity::discard);lookalike.discard();lookalike=null;

                try{
                    sections.updateChunkStatus(chunk,Visibility.HIDDEN);
                    helper.assertTrue(level.getEntity(entity)==null&&sections.isLoaded(entity)
                                    &&NativeEntityRegistration.contains(level,original)&&!bodyGate(level,entity),
                            "A real hidden native section owns the unretired UUID and cannot qualify as an absent pickup body");
                    for(int repeat=0;repeat<16;repeat++)RoadTrafficServer.left(level,original);
                    helper.assertTrue(ledger.equals(TransportCodec.encode(state))&&state.vehicle(registration).equals(pending)
                                    &&!original.isRemoved(),
                            "Native visibility loss and repeated departure callbacks preserve the exact pending job and original body");
                }finally{sections.updateChunkStatus(chunk,Visibility.TICKING);}
                helper.assertTrue(level.getEntity(entity)==original&&bodyGate(level,entity)
                                &&ItemStack.matches(((Container)original.getRearAttachment()).getItem(0),cargo),
                        "Native reveal retains the same physical automobile and its exact installed cargo");

                // This is a real native lifecycle removal, not a qualified tow
                // pickup. It exercises the true-absence branch without awarding
                // any job progress or invoking the recovery service clock.
                original.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
                helper.assertTrue(level.getEntity(entity)==null&&!sections.isLoaded(entity)&&bodyGate(level,entity)
                                &&ledger.equals(TransportCodec.encode(state)),
                        "A genuinely released UUID remains retryable while native departure preserves the original pending snapshot");
                var restored=(SocietyServicesCarrier)(Object)NativeSocietyCityLifeGameTests.load(
                        fixture.data.save(new CompoundTag(),level.registryAccess()),level.registryAccess());
                helper.assertTrue(ledger.equals(TransportCodec.encode(restored.hg$getServices().transport()))
                                &&FoodSavedData.load(food.save(new CompoundTag(),level.registryAccess()),level.registryAccess())
                                    .economy().toJson().equals(goods),
                        "The actual original native codecs retain the same pending vehicle job and separate unpaid cargo custody");
                status=VehicleRecoveryService.status(level,registration);
                helper.assertTrue(status.recovering()&&status.elapsed()==0&&status.duration()==14
                                &&goods.equals(food.economy().toJson())&&money==fixture.state.totalGold(),
                        "Section transitions and codec reloads award no tow arrival, payment, inventory or recovery progress");
                destructionControl(helper,fixture,foodOwners);
            }finally{
                sections.updateChunkStatus(chunk,Visibility.TICKING);
                if(lookalike!=null){lookalike.hitboxes.forEach(Entity::discard);lookalike.discard();}
                if(original!=null){original.hitboxes.forEach(Entity::discard);if(!original.isRemoved())original.discard();}
                if(previousFood==null)foodOwners.remove(server);else foodOwners.put(server,previousFood);
            }
        });
    }

    /** Native destruction is materially different from an unloaded view: the
     * original attachment drops inventory before the departure callback. */
    private static void destructionControl(GameTestHelper helper,NativeSocietyCityLifeGameTests.Fixture fixture,
            Map<MinecraftServer,FoodSavedData> foodOwners){
        var level=fixture.level;var server=level.getServer();var state=TransportService.state(server);
        var food=new FoodSavedData();var previous=foodOwners.put(server,food);
        UUID id=UUID.randomUUID(),entity=UUID.randomUUID(),incident=UUID.randomUUID();
        var at=Vec3.atBottomCenterOf(fixture.apartment.entrance()).add(4,0,0);
        var name=Component.literal("Destroyed original regional cargo "+id);
        AutomobileEntity body=null;
        try{
            body=AutomobilityAdapter.create(level,entity,"huntersgates:city_taxi",at,0,true);
            body.getPersistentData().putUUID(AutomobilityAdapter.VEHICLE_TAG,id);
            body.getPersistentData().putLong("huntersgates_generation",1);
            body.setRearAttachment(RearAttachmentType.CHEST);
            var cargo=new ItemStack(Items.DIAMOND,7);cargo.set(DataComponents.CUSTOM_NAME,name);
            ((Container)body.getRearAttachment()).setItem(0,cargo);
            var snapshot=AutomobilityAdapter.capture(body);
            state.registerVehicle(vehicle(id,entity,fixture.apartment.id(),TransportState.VehicleStatus.PARKED,snapshot));
            helper.assertTrue(level.addFreshEntity(body)&&NativeEntityRegistration.contains(level,body),
                    "A separate declared destruction control uses the actual registered native automobile");
            snapshot.put("HuntersGatesRecovery",pendingJob(id,incident,fixture.apartment.id()));
            var pending=vehicle(id,entity,fixture.apartment.id(),TransportState.VehicleStatus.RECOVERING,snapshot);
            state.registerVehicle(pending);attachRecovery(helper,fixture,food,id,incident);
            helper.assertTrue(NativeRegionalFoodFreight.retainsRecoverySnapshot(level,pending),
                    "The pending record would be preserved for a non-destroying departure");
            var goods=food.economy().toJson();long money=fixture.state.totalGold();
            body.destroyAutomobile(false,Entity.RemovalReason.KILLED);
            int dropped=level.getEntitiesOfClass(ItemEntity.class,new net.minecraft.world.phys.AABB(at,at).inflate(12),
                    item->item.getItem().is(Items.DIAMOND)&&name.equals(item.getItem().get(DataComponents.CUSTOM_NAME)))
                    .stream().mapToInt(item->item.getItem().getCount()).sum();
            var wreck=state.vehicle(id);
            helper.assertTrue(body.isRemoved()&&dropped==7&&wreck.status()==TransportState.VehicleStatus.WRECKED
                            &&wreck.nativeData().isEmpty()&&!VehicleRecoveryService.status(level,id).recovering(),
                    "Genuine native destruction drops the original chest contents and cannot retain a second recoverable inventory snapshot");
            helper.assertTrue(goods.equals(food.economy().toJson())&&money==fixture.state.totalGold(),
                    "Actual destruction cannot become a delivered invoice, returned source stock or additional payment");
        }finally{
            if(body!=null){body.hitboxes.forEach(Entity::discard);if(!body.isRemoved())body.discard();}
            level.getEntitiesOfClass(ItemEntity.class,new net.minecraft.world.phys.AABB(at,at).inflate(12),
                    item->name.equals(item.getItem().get(DataComponents.CUSTOM_NAME))).forEach(Entity::discard);
            foodOwners.put(server,previous);
        }
    }

    private static boolean bodyGate(ServerLevel level,UUID entity)throws ReflectiveOperationException{
        var gate=NativeRegionalFoodFreight.class.getDeclaredMethod("pickupBodyVisibleOrReleased",ServerLevel.class,UUID.class);
        gate.setAccessible(true);return (boolean)gate.invoke(null,level,entity);
    }
    private static TransportState.Vehicle vehicle(UUID id,UUID entity,String garage,TransportState.VehicleStatus status,CompoundTag data){
        return new TransportState.Vehicle(id,new TransportState.Actor(TransportState.ActorKind.PUBLIC,new UUID(0,1)),
                "huntersgates:city_taxi",garage,status,entity,null,null,-1,0,true,Set.of(),120,83,data.toString());
    }
    private static CompoundTag pendingJob(UUID vehicle,UUID incident,String destination){
        // Exact legacy-road receipt fixture; the live native decoder above is
        // authoritative. No native-road evidence or actual fare is fabricated.
        var job=new CompoundTag();job.putInt("schema",2);job.putUUID("vehicle",vehicle);job.putUUID("incident",incident);
        job.putString("road","f".repeat(64));job.putString("destination",destination);job.putInt("country",0);
        job.putLong("paid",42);job.putLong("duration",14);job.putLong("elapsed",0);job.putLong("last",0);job.putLong("generation",1);
        var references=new ListTag();references.add(StringTag.valueOf("cell/0/0"));job.put("references",references);return job;
    }
    private static void attachRecovery(GameTestHelper helper,NativeSocietyCityLifeGameTests.Fixture fixture,FoodSavedData food,
            UUID vehicle,UUID incident){
        var economy=food.economy();String source="recovery_fixture:warehouse";UUID driver=UUID.randomUUID();
        var dock=fixture.shop.entrance().west(80);var transfer=dock.west(8);
        economy.addBusiness(source,FoodEconomy.BusinessKind.WAREHOUSE,"Declared recovery source",point(dock),1000,64,0);
        economy.addCitizen(driver,"Declared recovery driver",FoodEconomy.CitizenKind.CIVILIAN,point(dock),30);
        economy.assignWorker(driver,source,FoodEconomy.WorkerRole.DRIVER,0,0);
        helper.assertTrue(economy.importStock(source,"minecraft:bread",4),"Only four finite declared source loaves enter this record fixture");
        economy.tick(0,64,FoodEconomy.UNLOADED);
        var route=new RegionalSupplyRoute(fixture.state.infrastructureFingerprint(),"recovery_fixture","e".repeat(64),source,
                fixture.shop.id(),"food","native-parking/"+"a".repeat(64),"native-parking/"+"b".repeat(64),
                point(dock),point(transfer),point(transfer.north(8)),point(fixture.shop.entrance().west(16)),point(fixture.shop.entrance()),10);
        helper.assertTrue(economy.enrollRegionalRoute(route),"The original Food owner accepts the declared canonical route identity");
        var manifest=economy.requestCitySupply(source,fixture.shop.id(),route.doorway(),"minecraft:bread",4,100);
        helper.assertTrue(manifest!=null&&economy.attachRegionalShipment(manifest,route,fixture.state.civilians().iterator().next().id()),
                "The finite original manifest retains one explicit fixture receiver identity");
        var cargo=economy.regionalShipment(manifest.sequence()).orElseThrow();
        cargo=advance(helper,economy,cargo,cargo.with(TO_ORIGIN,TO_TERMINAL,null,null));
        cargo=advance(helper,economy,cargo,cargo.with(AT_ORIGIN,AT_TERMINAL,null,null));
        var identity=BusinessFreightManifest.from(manifest,route.originParking(),route.destinationParking());
        var carrier=new RegionalShipment.Carrier(identity.tripId(),identity.cargo(),route.originParking(),route.destinationParking());
        cargo=advance(helper,economy,cargo,cargo.with(LOADING,AT_TERMINAL,null,carrier));
        cargo=advance(helper,economy,cargo,cargo.with(CARRIER,AT_TERMINAL,null,carrier));
        var recovery=new RegionalShipment.Recovery(carrier.trip(),carrier.cargo(),carrier.origin(),carrier.destination(),vehicle,incident,1,"");
        advance(helper,economy,cargo,cargo.with(RECOVERY,AT_TERMINAL,recovery,carrier));
    }
    private static RegionalShipment advance(GameTestHelper helper,FoodEconomy economy,RegionalShipment before,RegionalShipment after){
        helper.assertTrue(economy.advanceRegionalShipment(before,after),"Declared fixture custody must obey the original state transitions");return after;
    }
    private static FoodEconomy.Position point(BlockPos position){
        return new FoodEconomy.Position("minecraft:overworld",position.getX(),position.getY(),position.getZ());
    }
}
