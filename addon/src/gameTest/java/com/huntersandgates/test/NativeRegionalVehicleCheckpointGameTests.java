package com.huntersandgates.test;

import com.huntersandgates.integration.NativeEntityRegistration;
import com.huntersandgates.mixin.NativeEntitySectionsAccessor;
import com.huntersandgates.transport.service.RegionalVehicleCheckpoint;
import com.huntersandgates.transport.service.TransportCodec;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import com.huntersandgates.transport.vehicle.NativeRegionalVehicleCheckpoint;
import io.github.foundationgames.automobility.automobile.attachment.RearAttachmentType;
import io.github.foundationgames.automobility.entity.AutomobileEntity;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.entity.Visibility;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Actual native NBT, attachment and registration controls using a declared
 * original-body snapshot. Independent Food/Society authorization is tested
 * separately; these controls do not claim a collision, disk restart or tow. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeRegionalVehicleCheckpointGameTests {
    @GameTest(template="empty",batch="huntersgates_regional_vehicle_checkpoint",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+40)
    public static void staleNativeBodyRestoresExactCheckpointBeforeHiddenRegistrationWithoutInventoryDrops(GameTestHelper helper)throws Exception{
        NativeSocietyCityLifeGameTests.whenResidenceReady(helper,(fixture,observer)->{
            var level=fixture.level;var state=TransportService.state(level.getServer());
            var manager=((NativeEntitySectionsAccessor)(Object)level).huntersgates$nativeEntitySections();
            UUID id=UUID.randomUUID(),entity=UUID.randomUUID(),incident=UUID.randomUUID(),trip=UUID.randomUUID();
            var originalPosition=Vec3.atBottomCenterOf(fixture.apartment.entrance()).add(3,0,0);
            var checkpointPosition=originalPosition.add(4,0,0);var chunk=new ChunkPos(BlockPos.containing(checkpointPosition));
            var cargo=new ItemStack(Items.DIAMOND,7);cargo.set(DataComponents.CUSTOM_NAME,Component.literal("Original checkpoint inventory "+id));
            AutomobileEntity original=null,incoming=null,duplicate=null;
            try{
                original=AutomobilityAdapter.create(level,entity,"huntersgates:city_taxi",originalPosition,25,true);
                original.getPersistentData().putUUID(AutomobilityAdapter.VEHICLE_TAG,id);
                original.getPersistentData().putLong(RegionalVehicleCheckpoint.GENERATION,1);
                original.getPersistentData().putUUID(AutomobilityAdapter.TRIP_TAG,trip);
                original.setRearAttachment(RearAttachmentType.CHEST);((Container)original.getRearAttachment()).setItem(0,cargo.copy());
                var stale=AutomobilityAdapter.capture(original);
                state.registerVehicle(vehicle(id,entity,fixture.apartment.id(),stale));
                helper.assertTrue(level.addFreshEntity(original)&&NativeEntityRegistration.contains(level,original),
                        "The declared source body first obtains real original native registration");
                // Explicit fixture observation, not a claim of driven progress.
                original.setPos(checkpointPosition);original.getPersistentData().putUUID(RegionalVehicleCheckpoint.ACCIDENT,incident);
                helper.assertTrue(NativeRegionalVehicleCheckpoint.markObserved(original,id,incident,1,trip),
                        "Only the actual registered stopped body can install its checkpoint marker");
                original.getPersistentData().remove(AutomobilityAdapter.TRIP_TAG);
                var saved=AutomobilityAdapter.capture(original);
                var parked=vehicle(id,entity,fixture.apartment.id(),saved);state.registerVehicle(parked);
                // A cancelled live owner can precede its final successful
                // primary save, while the actual body's old trip tag remains.
                // This fixture supplies no independent detach authority.
                original.getPersistentData().putUUID(AutomobilityAdapter.TRIP_TAG,trip);
                helper.assertTrue(NativeRegionalVehicleCheckpoint.retainsDetachedSnapshot(original,parked),
                        "An exact original detached snapshot is preserved while the same body's stale trip tag awaits its primary barrier");
                var beforeLeave=TransportCodec.encode(state);
                original.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
                helper.assertTrue(!manager.isLoaded(entity)&&beforeLeave.equals(TransportCodec.encode(state))
                                &&!net.minecraft.nbt.TagParser.parseTag(state.vehicle(id).nativeData()).getCompound("NeoForgeData").contains(AutomobilityAdapter.TRIP_TAG),
                        "Native unload releases its UUID without recapturing the stale trip tag over the original detached snapshot");
                parked=state.vehicle(id);var ledger=TransportCodec.encode(state);long money=fixture.state.totalGold();
                incoming=new AutomobileEntity(level);incoming.load(stale.copy());
                var sameIncoming=incoming;int loaded=level.getChunkSource().getLoadedChunksCount();var forced=Set.copyOf(level.getForcedChunks());
                manager.updateChunkStatus(chunk,Visibility.HIDDEN);
                helper.assertTrue(NativeRegionalVehicleCheckpoint.reconcile(level,incoming,parked,saved)
                                &&incoming==sameIncoming&&incoming.position().equals(checkpointPosition)
                                &&!incoming.getPersistentData().contains(AutomobilityAdapter.TRIP_TAG)
                                &&level.getEntity(entity)==null&&!manager.isLoaded(entity),
                        "The same unpublished incoming object restores saved actual position and the detached ticket without publishing another body");
                helper.assertTrue(level.addFreshEntity(incoming)&&NativeEntityRegistration.contains(level,incoming)
                                &&manager.isLoaded(entity)&&level.getEntity(entity)==null,
                        "The original manager alone admits that same object into its HIDDEN saved-position section");
                duplicate=new AutomobileEntity(level);duplicate.load(stale.copy());var rejected=AutomobilityAdapter.capture(duplicate);
                helper.assertTrue(!NativeRegionalVehicleCheckpoint.reconcile(level,duplicate,parked,saved)
                                &&rejected.equals(AutomobilityAdapter.capture(duplicate))&&NativeEntityRegistration.contains(level,incoming),
                        "An actual HIDDEN UUID owner prevents replay into an unpublished same-UUID duplicate");
                manager.updateChunkStatus(chunk,Visibility.TICKING);
                helper.assertTrue(level.getEntity(entity)==incoming&&ItemStack.matches(((Container)incoming.getRearAttachment()).getItem(0),cargo)
                                &&loaded==level.getChunkSource().getLoadedChunksCount()&&forced.equals(Set.copyOf(level.getForcedChunks())),
                        "Native reveal retains the exact same body and seven original items without a chunk request");
                int dropped=level.getEntitiesOfClass(ItemEntity.class,new AABB(checkpointPosition,checkpointPosition).inflate(12),
                        item->cargo.get(DataComponents.CUSTOM_NAME).equals(item.getItem().get(DataComponents.CUSTOM_NAME)))
                        .stream().mapToInt(item->item.getItem().getCount()).sum();
                helper.assertTrue(dropped==0&&ledger.equals(TransportCodec.encode(state))&&money==fixture.state.totalGold(),
                        "Reconciliation runs no attachment removal, invoice/payment, trip progress, or recovery arrival");
            }finally{
                manager.updateChunkStatus(chunk,Visibility.TICKING);
                for(var body:new AutomobileEntity[]{duplicate,incoming,original})if(body!=null){body.hitboxes.forEach(Entity::discard);if(!body.isRemoved())body.discard();}
            }
        });
    }

    @GameTest(template="empty",batch="huntersgates_regional_vehicle_checkpoint",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+40)
    public static void matchingNativeMarkerPreservesLaterObservationAndConflictsRemainUnpublished(GameTestHelper helper)throws Exception{
        NativeSocietyCityLifeGameTests.whenResidenceReady(helper,(fixture,observer)->{
            var level=fixture.level;UUID id=UUID.randomUUID(),entity=UUID.randomUUID(),incident=UUID.randomUUID(),trip=UUID.randomUUID();
            var position=Vec3.atBottomCenterOf(fixture.apartment.entrance()).add(3,0,0);
            AutomobileEntity observed=null,later=null,conflict=null;
            try{
                observed=AutomobilityAdapter.create(level,entity,"huntersgates:city_taxi",position,20,true);
                observed.getPersistentData().putUUID(AutomobilityAdapter.VEHICLE_TAG,id);
                observed.getPersistentData().putLong(RegionalVehicleCheckpoint.GENERATION,1);
                observed.getPersistentData().putUUID(AutomobilityAdapter.TRIP_TAG,trip);
                observed.getPersistentData().putUUID(RegionalVehicleCheckpoint.ACCIDENT,incident);
                var saved=AutomobilityAdapter.capture(observed);var marker=new RegionalVehicleCheckpoint.Marker(id,incident,1,trip);
                saved.getCompound("NeoForgeData").put(RegionalVehicleCheckpoint.KEY,RegionalVehicleCheckpoint.encode(marker));
                saved.getCompound("NeoForgeData").remove(AutomobilityAdapter.TRIP_TAG);
                var parked=vehicle(id,entity,fixture.apartment.id(),saved);
                later=new AutomobileEntity(level);later.load(saved.copy());later.setPos(position.add(1,-.25,2));
                later.setRearAttachment(RearAttachmentType.CHEST);((Container)later.getRearAttachment()).setItem(0,new ItemStack(Items.EMERALD,3));
                var actualPosition=later.position();var actualRear=AutomobilityAdapter.capture(later).getCompound("rearAttachment").copy();
                helper.assertTrue(NativeRegionalVehicleCheckpoint.reconcile(level,later,parked,saved)
                                &&later.position().equals(actualPosition)&&AutomobilityAdapter.capture(later).getCompound("rearAttachment").equals(actualRear),
                        "A matching native marker preserves a later original pose and attachment state instead of replaying an earlier snapshot");
                conflict=new AutomobileEntity(level);conflict.load(saved.copy());
                conflict.getPersistentData().getCompound(RegionalVehicleCheckpoint.KEY).putUUID("incident",UUID.randomUUID());
                var before=AutomobilityAdapter.capture(conflict);
                helper.assertTrue(!NativeRegionalVehicleCheckpoint.reconcile(level,conflict,parked,saved)
                                &&before.equals(AutomobilityAdapter.capture(conflict))&&level.getEntity(entity)==null,
                        "A different checkpoint marker is a conflict and cannot publish, mutate or replace the incoming body");
                helper.assertTrue(!NativeRegionalVehicleCheckpoint.markObserved(observed,id,incident,1,trip),
                        "An unpublished stopped lookalike cannot manufacture an observed checkpoint marker");
            }finally{
                for(var body:new AutomobileEntity[]{conflict,later,observed})if(body!=null){body.hitboxes.forEach(Entity::discard);if(!body.isRemoved())body.discard();}
            }
        });
    }
    private static TransportState.Vehicle vehicle(UUID id,UUID entity,String garage,CompoundTag data){
        return new TransportState.Vehicle(id,new TransportState.Actor(TransportState.ActorKind.PUBLIC,new UUID(0,1)),
                "huntersgates:city_taxi",garage,TransportState.VehicleStatus.PARKED,entity,null,null,-1,0,true,Set.of(),120,83,data.toString());
    }
    private NativeRegionalVehicleCheckpointGameTests(){}
}
