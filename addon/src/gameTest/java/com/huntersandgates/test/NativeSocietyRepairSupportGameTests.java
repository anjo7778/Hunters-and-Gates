package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Atomic native repair/custody controls with finite fixture stock and explicit
 * body endpoints. Codec readback is not a walked journey or a new-JVM reopen. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyRepairSupportGameTests {
    private static final String BATCH="huntersgates_citylife_recorded_support";

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void recordedFloorAndDoorUseTwoRealInputsAndTwoFeesWithoutReordering(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h)){
            var job=f.damage();var id=job.id();var order=job.blocks();long observed=job.observedCycle();
            f.destination.setItem(0,new ItemStack(f.floorItem));f.destination.setItem(1,new ItemStack(Items.IRON_DOOR));
            long treasury=f.state.publicBalance(0),money=f.state.totalGold();
            h.assertTrue(f.advance()==0&&job.supportIndex()==2&&job.cursor()==0&&job.restored()==0
                    &&job.paidAhead().isEmpty()&&f.level.getBlockState(f.floor).isAir(),"Selecting the exact retained floor is not physical or paid progress");
            f.attend(job,f.floor);
            h.assertTrue(f.advance()==1&&job.supportIndex()==-1&&job.cursor()==0&&job.restored()==0&&job.paidAhead().equals(Set.of(2))
                    &&f.level.getBlockState(f.floor).equals(f.floorState)&&f.level.getBlockState(f.point).isAir()
                    &&count(f.destination,f.floorItem)==0&&count(f.destination,Items.IRON_DOOR)==1
                    &&f.state.publicBalance(0)==treasury-1&&f.state.totalGold()==money
                    &&f.state.ordinaryRetailRepairPending(f.shop.id()),"One actual floor input and its separate work fee leave the original door prefix pending");
            h.assertTrue(CityReconstruction.supplyStatus(f.level,f.state,f.shop).stream().anyMatch(s->s.contains("additional supporting floors physically restored and paid: 1")),
                    "The terminal distinguishes paid physical support from the unchanged inspected prefix");
            long workerGold=f.worker.gold();job=f.reload(id);
            h.assertTrue(job.blocks().equals(order)&&job.observedCycle()==observed&&job.cursor()==0&&job.restored()==0
                    &&job.paidAhead().equals(Set.of(2)),"Codec readback retains the original order and separate actual support receipt");
            h.assertTrue(f.advance()==1&&job.complete()&&job.cursor()==3&&job.restored()==2&&job.paidAhead().isEmpty()
                    &&job.blocks().equals(order)&&f.level.getBlockState(f.point).is(Blocks.IRON_DOOR)
                    &&f.level.getBlockState(f.point.above()).is(Blocks.IRON_DOOR)&&f.destination.isEmpty()
                    &&f.state.publicBalance(0)==treasury-2&&f.state.totalGold()==money&&f.worker.gold()==workerGold
                    &&!f.state.ordinaryRetailRepairPending(f.shop.id()),"The door uses its own item and fee; its already paid floor joins the saved prefix without another wage or write");
            h.assertTrue(f.advance()==0&&f.state.publicBalance(0)==treasury-2&&f.state.totalGold()==money,
                    "Repeated same-cycle calls do not replay either material or either work fee");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void futureSupportUsesOriginalIntakeCourierCustodyAndDeliverySettlement(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h);var seller=TestHunters.unawakened(h)){
            var job=f.damage();var id=job.id();f.destination.setItem(0,new ItemStack(Items.IRON_DOOR));f.advance();
            var terminal=f.source.terminal();f.level.setBlock(terminal,ModernFacilityTemplates.block(f.source,terminal.getX(),terminal.getY(),terminal.getZ()),3);
            seller.state().golds=100;seller.player.setPos(Vec3.atCenterOf(terminal));
            long treasury=f.state.publicBalance(0),money=f.state.totalGold(),wallet=PlayerGuildFunds.balance(seller.player);
            seller.player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.IRON_DOOR));
            h.assertTrue(!MunicipalSupplyIntake.quote(seller.player,f.source.id()).available(),"The blocked head door is not a second intake demand while its retained floor is selected");
            seller.player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(f.floorItem));
            var quote=MunicipalSupplyIntake.quote(seller.player,f.source.id());long price=f.floorPrice();
            h.assertTrue(quote.available()&&quote.item().equals(f.floorKey())&&quote.count()==1&&quote.total()==price/2,
                    "The existing supplier quote requests exactly the missing original floor at its unchanged price");
            h.assertTrue(MunicipalSupplyIntake.sell(seller.player,f.source.id(),quote.item(),quote.count(),quote.total()).ok()
                    &&seller.player.getMainHandItem().isEmpty()&&count(f.origin,f.floorItem)==1,"Actual native player stock enters the original finite supplier barrel");
            f.advance();f.duty();
            h.assertTrue(job.repairCargo()!=null&&job.repairCargo().cursor()==2&&job.repairCargo().item().equals(f.floorKey())
                    &&count(f.origin,f.floorItem)==0&&count(f.destination,f.floorItem)==0&&f.state.publicBalance(0)==treasury-price/2,
                    "Physical pickup retains exactly one unpaid future-index item and does not settle delivery early");
            var cargo=job.repairCargo();job=f.reload(id);
            h.assertTrue(job.repairCargo().equals(cargo)&&job.supportIndex()==2&&job.cursor()==0,"The selected original record and its actual cargo survive codec readback together");
            f.endpoint(f.shop,MunicipalRepairSupply.locker(f.shop));f.duty();
            h.assertTrue(job.repairCargo()==null&&count(f.destination,f.floorItem)==1&&f.state.publicBalance(0)==treasury-price/2-price,
                    "Actual destination attendance inserts the original floor and settles its original delivery once");
            f.attend(job,f.floor);f.advance();f.advance();
            h.assertTrue(job.complete()&&job.restored()==2&&f.destination.isEmpty()&&f.origin.isEmpty()
                    &&f.state.publicBalance(0)==treasury-price/2-price-2&&f.state.totalGold()+PlayerGuildFunds.balance(seller.player)==money+wallet,
                    "Intake, one finite delivery and the two separate native work fees conserve the city and native seller wallets");
            f.advance();h.assertTrue(f.state.publicBalance(0)==treasury-price/2-price-2,"Receipt replay cannot repeat delivery or labor settlement");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void externallyRestoredFloorRetainsFutureCargoUntilPhysicalReturn(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h)){
            var job=f.damage();var id=job.id();f.origin.setItem(0,new ItemStack(f.floorItem));f.destination.setItem(0,new ItemStack(Items.IRON_DOOR));
            long treasury=f.state.publicBalance(0),money=f.state.totalGold();f.advance();f.duty();
            h.assertTrue(job.repairCargo()!=null&&job.repairCargo().cursor()==2&&f.origin.isEmpty(),"One actual original support item is in the native engineer's saved custody");
            f.endpoint(f.shop,MunicipalRepairSupply.locker(f.shop));
            // A second declared finite fixture item is external help. The
            // existing carried item must neither disappear nor be paid twice.
            f.destination.setItem(1,new ItemStack(f.floorItem));
            h.assertTrue(f.sponsorTarget(job)==null,"Even available worksite stock cannot sponsor selected support while unpaid future cargo remains");
            var external=f.destination.removeItem(1,1);h.assertTrue(external.getCount()==1&&external.is(f.floorItem),"External restoration takes its own actual native input");
            f.level.setBlock(f.floor,f.floorState,18);f.advance();
            h.assertTrue(job.supportIndex()==2&&job.repairCargo()!=null&&job.paidAhead().isEmpty()&&job.cursor()==0
                    &&f.state.publicBalance(0)==treasury,"External support cannot erase, pay or credit the still-carried future item");
            f.release(job);job=f.reload(id);
            h.assertTrue(job.repairWorker()==null&&job.repairCargo()!=null&&job.repairCargo().cursor()==2&&job.supportIndex()==2,
                    "Released-worker recovery retains the future cargo selection through codec readback");
            f.endpoint(f.source,MunicipalRepairSupply.locker(f.source));f.duty();
            h.assertTrue(job.repairCargo()==null&&count(f.origin,f.floorItem)==1&&job.supportIndex()==2,
                    "Only real source attendance returns the same input; the ordinary repair pass still owns selection clearing");
            f.duty();h.assertTrue(count(f.origin,f.floorItem)==1,"A repeated recovery call cannot duplicate returned stock");
            f.advance();h.assertTrue(job.supportIndex()==-1&&job.cursor()==0&&job.paidAhead().isEmpty(),"External support clears selection without acquiring a paid floor receipt");
            f.attend(job,f.point);f.advance();
            h.assertTrue(job.complete()&&job.restored()==1&&f.state.publicBalance(0)==treasury-1&&f.state.totalGold()==money
                    &&count(f.origin,f.floorItem)==1&&f.destination.isEmpty(),"Only the actual door repair is paid; the unused supplier input remains physically returned");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void multipleDoorsRetainSeparatePaidFloorsUntilTheirOriginalRecords(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h)){
            var second=f.point.east(3);var secondFloor=second.below();var secondState=f.originalFloor(second);
            f.placeDoor(f.point);f.placeDoor(second);f.level.setBlock(f.floor,f.floorState,18);f.level.setBlock(secondFloor,secondState,18);
            var job=f.record(List.of(f.point,second,f.floor,secondFloor));var order=job.blocks();
            f.removeDoor(f.point);f.removeDoor(second);f.level.setBlock(f.floor,Blocks.AIR.defaultBlockState(),18);f.level.setBlock(secondFloor,Blocks.AIR.defaultBlockState(),18);
            f.destination.setItem(0,new ItemStack(Items.IRON_DOOR,2));f.destination.setItem(1,new ItemStack(f.floorItem));f.destination.setItem(2,new ItemStack(secondState.getBlock().asItem()));
            long treasury=f.state.publicBalance(0),money=f.state.totalGold();f.advance();f.attend(job,f.floor);f.advance();
            h.assertTrue(job.paidAhead().equals(Set.of(2))&&job.cursor()==0,"The first floor remains a distinct paid original record");
            f.advance();
            if(!job.paidAhead().contains(3)){h.assertTrue(job.cursor()==1&&job.supportIndex()==3,"The second door can select only its own later recorded support");f.attend(job,secondFloor);f.advance();}
            h.assertTrue(job.cursor()==1&&job.restored()==1&&job.paidAhead().equals(Set.of(2,3))&&f.state.publicBalance(0)==treasury-3,
                    "Two independent paid floor receipts coexist without broadening the old prefix invariant");
            job=f.reload(job.id());h.assertTrue(job.blocks().equals(order)&&job.paidAhead().equals(Set.of(2,3)),"Both retained original support receipts survive codec readback");
            f.attend(job,second);f.advance();
            h.assertTrue(job.complete()&&job.restored()==4&&job.cursor()==4&&job.paidAhead().isEmpty()&&job.blocks().equals(order)
                    &&f.state.publicBalance(0)==treasury-4&&f.state.totalGold()==money&&f.destination.isEmpty()
                    &&f.level.getBlockState(f.point.above()).is(Blocks.IRON_DOOR)&&f.level.getBlockState(second.above()).is(Blocks.IRON_DOOR),
                    "Each door and each original floor uses exactly its own material and fee before receipts join the unchanged order");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void unsafeUpperDoorCellPreventsSupportAdmissionAndSpending(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h)){
            var job=f.damage();f.destination.setItem(0,new ItemStack(f.floorItem));f.destination.setItem(1,new ItemStack(Items.IRON_DOOR));
            long treasury=f.state.publicBalance(0);f.level.setBlock(f.point.above(),Blocks.GOLD_BLOCK.defaultBlockState(),18);f.advance();
            h.assertTrue(job.supportIndex()==-1&&job.cursor()==0&&job.paidAhead().isEmpty()&&f.level.getBlockState(f.floor).isAir()
                    &&count(f.destination,f.floorItem)==1&&f.state.publicBalance(0)==treasury,"A foreign upper half is inspected before missing lower support and cannot admit floor work");
            f.level.setBlock(f.point.above(),Blocks.AIR.defaultBlockState(),18);
            var occupant=EntityType.HUSK.create(f.level);occupant.setNoAi(true);occupant.setNoGravity(true);occupant.setPos(Vec3.atBottomCenterOf(f.point.above()));
            h.assertTrue(f.level.addFreshEntity(occupant),"A real native body occupies the upper work cell");
            try{f.advance();h.assertTrue(job.supportIndex()==-1&&job.cursor()==0&&job.restored()==0&&f.level.getBlockState(f.floor).isAir()
                    &&count(f.destination,f.floorItem)==1&&count(f.destination,Items.IRON_DOOR)==1&&f.state.publicBalance(0)==treasury,
                    "All-cell occupancy safety precedes support selection, inventory reservation and payment");}
            finally{occupant.discard();}
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void selectedSupportStillNeedsFiniteStockAndActualWorkerAttendance(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h)){
            var job=f.damage();f.destination.setItem(0,new ItemStack(Items.IRON_DOOR));long treasury=f.state.publicBalance(0),money=f.state.totalGold();
            f.advance();f.advance();
            h.assertTrue(job.supportIndex()==2&&job.cursor()==0&&job.restored()==0&&job.paidAhead().isEmpty()&&f.level.getBlockState(f.floor).isAir()
                    &&f.origin.isEmpty()&&count(f.destination,Items.IRON_DOOR)==1&&f.state.publicBalance(0)==treasury,
                    "A selected saved support record and funded treasury cannot generate its missing native material");
            f.destination.setItem(1,new ItemStack(f.floorItem));f.advance();
            h.assertTrue(job.repairWorker()!=null&&f.body.distanceToSqr(Vec3.atCenterOf(f.floor))>36&&job.cursor()==0&&job.paidAhead().isEmpty()
                    &&f.level.getBlockState(f.floor).isAir()&&count(f.destination,f.floorItem)==1&&f.state.publicBalance(0)==treasury&&f.state.totalGold()==money,
                    "An assigned distant native engineer cannot restore or consume support remotely");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void missingUnrecordedFloorCannotBecomeInferredRepairWork(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h)){
            f.placeDoor(f.point);f.level.setBlock(f.floor,f.floorState,18);var job=f.record(List.of(f.point,f.point.above()));var order=job.blocks();
            f.removeDoor(f.point);f.level.setBlock(f.floor,Blocks.AIR.defaultBlockState(),18);
            f.destination.setItem(0,new ItemStack(f.floorItem));f.destination.setItem(1,new ItemStack(Items.IRON_DOOR));
            long treasury=f.state.publicBalance(0),money=f.state.totalGold();f.advance();f.endpoint(f.shop,f.floor);f.advance();
            h.assertTrue(job.supportIndex()==-1&&job.cursor()==0&&job.restored()==0&&job.paidAhead().isEmpty()&&job.blocks().equals(order)&&order.size()==2
                    &&f.level.getBlockState(f.floor).isAir()&&f.level.getBlockState(f.point).isAir()&&count(f.destination,f.floorItem)==1
                    &&count(f.destination,Items.IRON_DOOR)==1&&f.state.publicBalance(0)==treasury&&f.state.totalGold()==money,
                    "Available material, native attendance and the authored template cannot invent an absent original supporting-floor record");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void sponsorshipPaysDistinctSupportAndDoorTargetsWithoutReplayingEither(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h);var actor=TestHunters.awakened(h)){
            var job=f.damage();f.destination.setItem(0,new ItemStack(f.floorItem));f.destination.setItem(1,new ItemStack(Items.IRON_DOOR));f.advance();
            actor.state().golds=100;actor.player.setPos(Vec3.atBottomCenterOf(f.stance(f.shop,f.floor)));
            long wallet=PlayerGuildFunds.balance(actor.player),treasury=f.state.publicBalance(0),money=f.state.totalGold(),workerGold=f.worker.gold();
            var support=f.sponsorTarget(job);h.assertTrue(support!=null&&number(support,"cursor")==2&&number(support,"headCursor")==0,
                    "The ordinary sponsor target names the selected retained floor and unchanged original door head");
            h.assertTrue(f.sponsor(actor.player,support)&&job.cursor()==0&&job.restored()==0&&job.paidAhead().equals(Set.of(2))
                    &&PlayerGuildFunds.balance(actor.player)==wallet-1&&f.state.publicBalance(0)==treasury,
                    "One actual floor item and the sponsor's one gold fund only the selected floor");
            h.assertTrue(!f.sponsor(actor.player,support)&&PlayerGuildFunds.balance(actor.player)==wallet-1,"A stale support target cannot spend or restore again");
            var door=f.sponsorTarget(job);h.assertTrue(door!=null&&number(door,"cursor")==0&&number(door,"headCursor")==0&&f.sponsor(actor.player,door),
                    "The next sponsor action uses the distinct original door target and its separate material and fee");
            h.assertTrue(!f.sponsor(actor.player,door)&&f.advance()==0&&job.complete()&&job.restored()==2&&job.paidAhead().isEmpty()
                    &&f.destination.isEmpty()&&PlayerGuildFunds.balance(actor.player)==wallet-2&&f.state.publicBalance(0)==treasury
                    &&f.worker.gold()==workerGold&&f.state.totalGold()+PlayerGuildFunds.balance(actor.player)==money+wallet,
                    "Original records acknowledge both already-paid native results without a public fee, employee wage or sponsor replay");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void supportCallbacksRefundOnlyCompleteRollbackAndHoldRetainedFragments(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h);var actor=TestHunters.awakened(h)){
            var job=f.damage();f.destination.setItem(0,new ItemStack(f.floorItem));f.destination.setItem(1,new ItemStack(Items.IRON_DOOR));f.advance();
            actor.state().golds=100;actor.player.setPos(Vec3.atBottomCenterOf(f.stance(f.shop,f.floor)));
            long wallet=PlayerGuildFunds.balance(actor.player),treasury=f.state.publicBalance(0),money=f.state.totalGold();
            var target=f.sponsorTarget(job);h.assertTrue(target!=null,"The actual selected floor has finite stock before native callback controls");
            boolean[] removed={false};
            Consumer<BlockEvent.NeighborNotifyEvent> remove=event->{if(!removed[0]&&event.getLevel()==f.level&&event.getPos().equals(f.floor)&&f.level.getBlockState(f.floor).is(f.floorState.getBlock())){
                removed[0]=true;f.level.setBlock(f.floor,Blocks.AIR.defaultBlockState(),18);
            }};
            NeoForge.EVENT_BUS.addListener(BlockEvent.NeighborNotifyEvent.class,remove);
            try{h.assertTrue(!f.sponsor(actor.player,target),"A floor removed during its own native update cannot receive completion credit");}
            finally{NeoForge.EVENT_BUS.unregister(remove);}
            h.assertTrue(removed[0]&&f.level.getBlockState(f.floor).isAir()&&count(f.destination,f.floorItem)==1&&job.supportIndex()==2
                    &&job.cursor()==0&&job.restored()==0&&job.paidAhead().isEmpty()&&PlayerGuildFunds.balance(actor.player)==wallet
                    &&f.state.publicBalance(0)==treasury&&f.state.totalGold()==money&&!flag(job,"writing")&&!flag(f.state,"reconstructionCommit"),
                    "A complete rollback returns the exact actual input and sponsor gold without a receipt and releases both callback guards");
            boolean[] changed={false};int[] reentrant={-1};
            Consumer<BlockEvent.NeighborNotifyEvent> replace=event->{if(!changed[0]&&event.getLevel()==f.level&&event.getPos().equals(f.floor)&&f.level.getBlockState(f.floor).is(f.floorState.getBlock())){
                changed[0]=true;reentrant[0]=CityReconstruction.advance(f.level,f.state,f.cycle+1,8);f.level.setBlock(f.floor,Blocks.GOLD_BLOCK.defaultBlockState(),18);
            }};
            NeoForge.EVENT_BUS.addListener(BlockEvent.NeighborNotifyEvent.class,replace);
            try{h.assertTrue(!f.sponsor(actor.player,target),"A changed native floor fragment cannot be claimed as the original support");}
            finally{NeoForge.EVENT_BUS.unregister(replace);}
            h.assertTrue(changed[0]&&reentrant[0]==0&&f.level.getBlockState(f.floor).is(Blocks.GOLD_BLOCK)&&count(f.destination,f.floorItem)==0
                    &&job.supportIndex()==2&&job.cursor()==0&&job.restored()==0&&job.paidAhead().isEmpty()
                    &&PlayerGuildFunds.balance(actor.player)==wallet&&f.state.publicBalance(0)==treasury&&f.state.totalGold()==money
                    &&!flag(job,"writing")&&!flag(f.state,"reconstructionCommit"),
                    "An unrollbackable foreign fragment keeps consumed material, refunds the unpaid sponsor and blocks callback reentry");
            f.origin.setItem(0,new ItemStack(f.floorItem));f.destination.setItem(2,new ItemStack(f.floorItem));
            f.advance();f.advance();h.assertTrue(f.procurement(job)==null&&f.sponsorTarget(job)==null,"A retained changed support does not authorize fresh acquisition or sponsored work");
            job=f.reload(job.id());f.advance();
            h.assertTrue(job.supportIndex()==2&&job.cursor()==0&&job.restored()==0&&job.paidAhead().isEmpty()&&job.repairCargo()==null
                    &&f.level.getBlockState(f.floor).is(Blocks.GOLD_BLOCK)&&count(f.origin,f.floorItem)==1&&count(f.destination,f.floorItem)==1
                    &&count(f.destination,Items.IRON_DOOR)==1&&f.procurement(job)==null&&f.state.publicBalance(0)==treasury&&f.state.totalGold()==money
                    &&CityReconstruction.supplyStatus(f.level,f.state,f.shop).stream().anyMatch(s->s.contains("Repair held")),
                    "Repeated calls and codec readback preserve the actual fragment and the unchanged unpaid original inspection hold");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void destroyedPaidSupportCannotBePurchasedOrChargedAgainUnderItsReceipt(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h)){
            var job=f.damage();f.destination.setItem(0,new ItemStack(f.floorItem));f.destination.setItem(1,new ItemStack(Items.IRON_DOOR));
            long treasury=f.state.publicBalance(0),money=f.state.totalGold();f.advance();f.attend(job,f.floor);f.advance();
            h.assertTrue(job.paidAhead().equals(Set.of(2))&&f.state.publicBalance(0)==treasury-1,"The actual support has its single paid receipt before explicit fixture redamage");
            f.level.setBlock(f.floor,Blocks.AIR.defaultBlockState(),18);f.destination.setItem(2,new ItemStack(f.floorItem));f.origin.setItem(0,new ItemStack(f.floorItem));
            f.advance();job=f.reload(job.id());f.advance();
            h.assertTrue(job.cursor()==0&&job.restored()==0&&job.supportIndex()==-1&&job.paidAhead().equals(Set.of(2))&&!job.complete()
                    &&f.level.getBlockState(f.floor).isAir()&&f.level.getBlockState(f.point).isAir()&&count(f.destination,f.floorItem)==1
                    &&count(f.origin,f.floorItem)==1&&count(f.destination,Items.IRON_DOOR)==1&&f.state.publicBalance(0)==treasury-1&&f.state.totalGold()==money,
                    "A missing paid support remains an inspection hold; its retained receipt cannot authorize a second original input or fee");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void callbackCannotSpendAnotherJobsSharedFinalTreasuryGold(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h)){
            var first=f.damage();var other=f.point.east(4);f.level.setBlock(other,Blocks.OAK_FENCE.defaultBlockState(),18);
            var second=f.record(List.of(other));f.level.setBlock(other,Blocks.AIR.defaultBlockState(),18);f.addEngineer();
            f.destination.setItem(0,new ItemStack(f.floorItem));f.destination.setItem(1,new ItemStack(Items.IRON_DOOR));f.destination.setItem(2,new ItemStack(Items.OAK_FENCE));
            f.advance();h.assertTrue(first.repairWorker()!=null&&second.repairWorker()!=null&&!first.repairWorker().equals(second.repairWorker()),
                    "Two distinct existing native engineers reserve two actual jobs through the same original workshop");
            f.attendAny(first,f.floor);f.attendAny(second,other);
            // Explicit finite accounting fixture: move existing public cash
            // into its existing provider, leaving one gold. No money is added.
            f.moveExistingTreasury(1);long money=f.state.totalGold();int[] nested={-1};boolean[] fired={false};
            Consumer<BlockEvent.NeighborNotifyEvent> callback=event->{if(!fired[0]&&event.getLevel()==f.level&&event.getPos().equals(f.floor)&&f.level.getBlockState(f.floor).is(f.floorState.getBlock())){
                fired[0]=true;nested[0]=CityReconstruction.advance(f.level,f.state,f.cycle+1,8);
            }};
            NeoForge.EVENT_BUS.addListener(BlockEvent.NeighborNotifyEvent.class,callback);
            try{h.assertTrue(CityReconstruction.advance(f.level,f.state,f.cycle+1,2)==1,"The bounded outer pass restores one actual selected support");}
            finally{NeoForge.EVENT_BUS.unregister(callback);}
            h.assertTrue(fired[0]&&nested[0]==0&&f.state.publicBalance(0)==0&&f.state.totalGold()==money
                    &&first.paidAhead().equals(Set.of(2))&&first.cursor()==0&&second.cursor()==0&&second.restored()==0
                    &&f.level.getBlockState(other).isAir()&&count(f.destination,Items.OAK_FENCE)==1&&count(f.destination,f.floorItem)==0
                    &&!flag(first,"writing")&&!flag(second,"writing")&&!flag(f.state,"reconstructionCommit"),
                    "A native callback cannot spend the same final treasury gold through another job, consume its material or retain a guard");
            // Transfer one already-existing provider gold back to the same
            // treasury; the next ordinary one-item pass reaches job B first.
            f.moveExistingTreasury(1);
            h.assertTrue(CityReconstruction.advance(f.level,f.state,f.cycle+1,1)==1&&second.complete()&&second.restored()==1
                    &&f.level.getBlockState(other).is(Blocks.OAK_FENCE)&&count(f.destination,Items.OAK_FENCE)==0
                    &&f.state.publicBalance(0)==0&&f.state.totalGold()==money&&first.paidAhead().equals(Set.of(2)),
                    "After the outer commit returns, ordinary sequential scheduling can process the second funded job exactly once");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void sponsorCallbackCannotReenterAnotherJobSharingItsProvider(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h);var firstActor=TestHunters.awakened(h);var secondActor=TestHunters.awakened(h)){
            var first=f.damage();var other=f.point.east(4);f.level.setBlock(other,Blocks.OAK_FENCE.defaultBlockState(),18);
            var second=f.record(List.of(other));f.level.setBlock(other,Blocks.AIR.defaultBlockState(),18);
            f.destination.setItem(0,new ItemStack(f.floorItem));f.destination.setItem(1,new ItemStack(Items.IRON_DOOR));f.destination.setItem(2,new ItemStack(Items.OAK_FENCE));f.advance();
            firstActor.state().golds=100;secondActor.state().golds=100;
            firstActor.player.setPos(Vec3.atBottomCenterOf(f.stance(f.shop,f.floor)));secondActor.player.setPos(Vec3.atBottomCenterOf(f.stance(f.shop,other)));
            var firstTarget=f.sponsorTarget(first);var secondTarget=f.sponsorTarget(second);
            h.assertTrue(firstTarget!=null&&secondTarget!=null,"Both actual material-backed sponsored jobs are available before the outer commit");
            long firstWallet=PlayerGuildFunds.balance(firstActor.player),secondWallet=PlayerGuildFunds.balance(secondActor.player),
                    company=f.state.business(f.source.id()).cash(),treasury=f.state.publicBalance(0),money=f.state.totalGold();
            boolean[] fired={false},nestedPaid={true},nestedTarget={true};
            Consumer<BlockEvent.NeighborNotifyEvent> callback=event->{if(!fired[0]&&event.getLevel()==f.level&&event.getPos().equals(f.floor)&&f.level.getBlockState(f.floor).is(f.floorState.getBlock())){
                fired[0]=true;
                try{nestedTarget[0]=f.sponsorTarget(second)!=null;nestedPaid[0]=f.sponsor(secondActor.player,secondTarget);}
                catch(Exception failure){throw new AssertionError("Nested original sponsor entry failed",failure);}
            }};
            NeoForge.EVENT_BUS.addListener(BlockEvent.NeighborNotifyEvent.class,callback);
            try{h.assertTrue(f.sponsor(firstActor.player,firstTarget),"The outer sponsor pays for its one actual native floor");}
            finally{NeoForge.EVENT_BUS.unregister(callback);}
            h.assertTrue(fired[0]&&!nestedTarget[0]&&!nestedPaid[0]&&PlayerGuildFunds.balance(firstActor.player)==firstWallet-1
                    &&PlayerGuildFunds.balance(secondActor.player)==secondWallet&&f.state.business(f.source.id()).cash()==company+1
                    &&f.state.publicBalance(0)==treasury&&f.state.totalGold()==money+1&&second.cursor()==0&&second.restored()==0
                    &&f.level.getBlockState(other).isAir()&&count(f.destination,Items.OAK_FENCE)==1&&!flag(f.state,"reconstructionCommit"),
                    "A callback cannot start a second sponsor commit against the shared provider or touch the second native wallet/input");
            h.assertTrue(f.sponsor(secondActor.player,secondTarget)&&second.complete()&&second.restored()==1
                    &&PlayerGuildFunds.balance(secondActor.player)==secondWallet-1&&f.state.business(f.source.id()).cash()==company+2
                    &&count(f.destination,Items.OAK_FENCE)==0&&f.state.publicBalance(0)==treasury
                    &&f.state.totalGold()+PlayerGuildFunds.balance(firstActor.player)+PlayerGuildFunds.balance(secondActor.player)==money+firstWallet+secondWallet,
                    "The same valid second target can commit normally after the first returns, conserving both native wallets and provider cash");
        }h.succeed();
    }

    private static BlockState door(DoubleBlockHalf half){return Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING,Direction.NORTH).setValue(DoorBlock.HALF,half).setValue(DoorBlock.OPEN,true);}
    private static int count(BarrelBlockEntity barrel,Item item){int n=0;for(int i=0;i<barrel.getContainerSize();i++)if(barrel.getItem(i).is(item))n+=barrel.getItem(i).getCount();return n;}
    private static int number(Object target,String field)throws Exception{var getter=target.getClass().getDeclaredMethod(field);getter.setAccessible(true);return (int)getter.invoke(target);}
    private static boolean flag(Object target,String name)throws Exception{var field=target.getClass().getDeclaredField(name);field.setAccessible(true);return field.getBoolean(target);}
    private static void field(Object target,String name,Object value)throws Exception{var field=target.getClass().getDeclaredField(name);field.setAccessible(true);field.set(target,value);}
    private static final class Fixture implements AutoCloseable {
        final NativeSocietyCityLifeGameTests.Fixture original;final GameTestHelper helper;
        final ServerLevel level;CityLifeState state;CityLifeState.Civilian worker;
        final InfrastructurePlan.Facility shop,source;final BarrelBlockEntity origin,destination;
        final Villager body;final BlockPos point,floor;final BlockState floorState;final Item floorItem;final long cycle;
        final java.util.ArrayList<Villager> extraBodies=new java.util.ArrayList<>();
        Fixture(GameTestHelper h)throws Exception{
            helper=h;original=new NativeSocietyCityLifeGameTests.Fixture(h,true,InfrastructurePlan.STRUCTURAL_REPAIR_TEMPLATE_POLICY,true,FacilityKind.GOVERNMENT);
            level=original.level;state=original.state;shop=original.shop;source=InfrastructureServer.planFor(level).orElseThrow().repairSupplier().orElseThrow();
            origin=locker(source);destination=locker(shop);origin.clearContent();destination.clearContent();
            point=new BlockPos(shop.footprint().minX()+8,shop.groundY()+1,shop.footprint().minZ()+8);floor=point.below();
            floorState=originalFloor(point);floorItem=floorState.getBlock().asItem();floorPrice();cycle=CityLifeService.cycle(level.getServer());
            worker=state.civilians().stream().filter(c->c.job()!=CityLifeState.Job.STUDENT&&c.workplace().isEmpty()).findFirst().orElseThrow();
            h.assertTrue(state.employ(worker.id(),source.id()),"An existing civilian becomes the original public supplier's engineer");
            body=EntityType.VILLAGER.create(level);body.setUUID(worker.id());body.setNoAi(true);body.setNoGravity(true);body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
            for(int x=-2;x<=5;x++)for(int z=-2;z<=2;z++){
                var p=point.offset(x,0,z);level.setBlock(p.below(),Blocks.SMOOTH_STONE.defaultBlockState(),18);
                level.setBlock(p,Blocks.AIR.defaultBlockState(),18);level.setBlock(p.above(),Blocks.AIR.defaultBlockState(),18);
            }
            endpoint(source,MunicipalRepairSupply.locker(source));h.assertTrue(level.addFreshEntity(body),"The same original engineer has one real native body");
        }
        BlockState originalFloor(BlockPos lower){var p=lower.below();return ModernFacilityTemplates.block(shop,p.getX(),p.getY(),p.getZ());}
        long floorPrice(){return switch(floorKey()){
            case "minecraft:white_concrete","minecraft:gray_concrete","minecraft:light_blue_stained_glass" -> 8;
            case "minecraft:smooth_stone" -> 6;
            case "minecraft:smooth_quartz" -> 12;
            default -> throw new AssertionError("Fixture floor is outside the original priced structural palette: "+floorKey());
        };}
        String floorKey(){return BuiltInRegistries.ITEM.getKey(floorItem).toString();}
        private BarrelBlockEntity locker(InfrastructurePlan.Facility f){var p=MunicipalRepairSupply.locker(f);level.setBlock(p,ModernFacilityTemplates.block(f,p.getX(),p.getY(),p.getZ()),3);return (BarrelBlockEntity)level.getBlockEntity(p);}
        void placeDoor(BlockPos lower){level.setBlock(lower,door(DoubleBlockHalf.LOWER),18);level.setBlock(lower.above(),door(DoubleBlockHalf.UPPER),18);}
        void removeDoor(BlockPos lower){level.setBlock(lower,Blocks.AIR.defaultBlockState(),18);level.setBlock(lower.above(),Blocks.AIR.defaultBlockState(),18);}
        CityLifeState.RepairJob damage(){placeDoor(point);level.setBlock(floor,floorState,18);var job=record(List.of(point,point.above(),floor));removeDoor(point);level.setBlock(floor,Blocks.AIR.defaultBlockState(),18);return job;}
        CityLifeState.RepairJob record(List<BlockPos> points){Set<UUID> before=state.repairs().stream().map(CityLifeState.RepairJob::id).collect(Collectors.toSet());CityReconstruction.observe(level,points);var job=state.repairs().stream().filter(j->!before.contains(j.id())).findFirst().orElseThrow();helper.assertTrue(job.blocks().size()==points.size(),"Every dependency is an actual retained original record, not an inferred template addition");return job;}
        int advance(){return CityReconstruction.advance(level,state,cycle+1,8);}
        CityLifeState.RepairJob reload(UUID id){state=CityLifeCodec.decode(CityLifeCodec.encode(state));worker=state.civilian(body.getUUID());return state.repairs().stream().filter(j->j.id().equals(id)).findFirst().orElseThrow();}
        void attend(CityLifeState.RepairJob job,BlockPos target)throws Exception{helper.assertTrue(job.repairWorker()!=null&&job.repairWorker().equals(worker.id()),"The ordinary repair owner reserved the actual fixture engineer");endpoint(shop,target);}
        void addEngineer()throws Exception{
            var person=state.civilians().stream().filter(c->c.job()!=CityLifeState.Job.STUDENT&&c.workplace().isEmpty()).findFirst().orElseThrow();
            helper.assertTrue(state.employ(person.id(),source.id()),"A second actual existing civilian works for the same original provider");
            var view=EntityType.VILLAGER.create(level);view.setUUID(person.id());view.setNoAi(true);view.setNoGravity(true);view.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
            endpoint(person,view,source,MunicipalRepairSupply.locker(source));helper.assertTrue(level.addFreshEntity(view),"The second engineer has its own original native identity");extraBodies.add(view);
        }
        void attendAny(CityLifeState.RepairJob job,BlockPos target)throws Exception{
            var person=job.repairWorker()==null?null:state.civilian(job.repairWorker());
            helper.assertTrue(person!=null&&level.getEntity(person.id()) instanceof Villager,"The existing owner reserved a physically represented engineer");
            endpoint(person,(Villager)level.getEntity(person.id()),shop,target);
        }
        @SuppressWarnings("unchecked") void moveExistingTreasury(long amount)throws Exception{
            long total=state.totalGold();var provider=state.business(source.id());long cash=provider.cash()+state.publicBalance(0)-amount;
            helper.assertTrue(amount>=0&&cash>=0&&cash<=CityLifeState.MAX_MONEY,"The financial fixture only transfers already existing finite gold");
            field(provider,"cash",cash);var funds=CityLifeState.class.getDeclaredField("publicFunds");funds.setAccessible(true);((java.util.Map<Integer,Long>)funds.get(state)).put(0,amount);
            helper.assertTrue(state.totalGold()==total,"The explicit treasury/provider fixture transfer creates no money");
        }
        BlockPos stance(InfrastructurePlan.Facility f,BlockPos target){return new BlockPos(target.getX(),Math.max(f.groundY()+1,target.getY()),target.getZ()-2);}
        void endpoint(InfrastructurePlan.Facility f,BlockPos target)throws Exception{
            endpoint(worker,body,f,target);
        }
        void endpoint(CityLifeState.Civilian person,Villager view,InfrastructurePlan.Facility f,BlockPos target)throws Exception{
            helper.assertTrue(person.trip()==null,"Endpoint fixtures cannot erase an active native trip");field(person,"location",f.id());field(person,"destination","");field(person,"routine",CityLifeState.Routine.WORKING);
            var standing=stance(f,target);level.setBlock(standing.below(),Blocks.SMOOTH_STONE.defaultBlockState(),18);level.setBlock(standing,Blocks.AIR.defaultBlockState(),18);level.setBlock(standing.above(),Blocks.AIR.defaultBlockState(),18);view.setPos(Vec3.atBottomCenterOf(standing));
        }
        void duty()throws Exception{var m=Class.forName("com.huntersandgates.citylife.CityRepairCrew").getDeclaredMethod("duty",ServerLevel.class,CityLifeState.class,CityLifeState.Civilian.class);m.setAccessible(true);m.invoke(null,level,state,worker);}
        void release(CityLifeState.RepairJob job)throws Exception{var m=Class.forName("com.huntersandgates.citylife.CityRepairCrew").getDeclaredMethod("release",ServerLevel.class,CityLifeState.class,CityLifeState.RepairJob.class);m.setAccessible(true);m.invoke(null,level,state,job);}
        Object procurement(CityLifeState.RepairJob job)throws Exception{var m=Class.forName("com.huntersandgates.citylife.CityRepairProcurement").getDeclaredMethod("destination",ServerLevel.class,CityLifeState.class,CityLifeState.RepairJob.class);m.setAccessible(true);return m.invoke(null,level,state,job);}
        Object sponsorTarget(CityLifeState.RepairJob job)throws Exception{var m=CityReconstruction.class.getDeclaredMethod("sponsorTarget",ServerLevel.class,CityLifeState.class,CityLifeState.RepairJob.class,long.class);m.setAccessible(true);return m.invoke(null,level,state,job,cycle+1);}
        boolean sponsor(ServerPlayer player,Object target)throws Exception{var m=CityReconstruction.class.getDeclaredMethod("sponsor",ServerPlayer.class,CityLifeState.class,target.getClass(),long.class);m.setAccessible(true);return (boolean)m.invoke(null,player,state,target,cycle+1);}
        @Override public void close(){extraBodies.forEach(Villager::discard);body.discard();original.close();}
    }
}
