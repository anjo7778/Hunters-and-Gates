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
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Isolated native material/placement cases. Source stock and body endpoints
 * are explicit fixtures; these cases do not certify a walked trip or restart. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyMaterialReconstructionGameTests {
    private static final String BATCH="huntersgates_citylife_material_units";
    private record Example(BlockState state,Item item){}

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void originalShapesRequireFinitePlainStockAndActualEngineerAttendance(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h)){
            var examples=List.of(
                    new Example(Blocks.SMOOTH_QUARTZ_STAIRS.defaultBlockState().setValue(StairBlock.FACING,Direction.EAST).setValue(StairBlock.HALF,Half.TOP),Items.SMOOTH_QUARTZ_STAIRS),
                    new Example(Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState().setValue(SlabBlock.TYPE,SlabType.BOTTOM),Items.SMOOTH_QUARTZ_SLAB),
                    new Example(Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE,SlabType.TOP),Items.SMOOTH_STONE_SLAB),
                    new Example(Blocks.OAK_FENCE.defaultBlockState(),Items.OAK_FENCE));
            for(var example:examples){
                f.reset();var job=f.damage(example.state());long money=f.state.totalGold(),treasury=f.state.publicBalance(0);
                f.advance();h.assertTrue(!job.complete()&&f.level.getBlockState(f.point).isAir()&&f.state.publicBalance(0)==treasury,"Treasury alone cannot restore a recorded native shape");
                var named=new ItemStack(example.item());named.set(DataComponents.CUSTOM_NAME,Component.literal("Retained named stock"));f.destination.setItem(0,named);
                f.advance();h.assertTrue(!job.complete()&&f.destination.getItem(0).has(DataComponents.CUSTOM_NAME),"Component-bearing stock is not stripped or consumed");
                f.destination.setItem(0,new ItemStack(example.item()));f.advance();
                h.assertTrue(!job.complete()&&f.destination.getItem(0).getCount()==1,"Actual material alone cannot replace native engineer attendance");
                f.attend(job,f.point);f.advance();var actual=f.level.getBlockState(f.point);
                h.assertTrue(job.complete()&&actual.is(example.state().getBlock())&&f.destination.isEmpty()
                        &&f.state.publicBalance(0)==treasury-1&&f.state.totalGold()==money,"One original item and one conserved work payment restore the native shape");
                if(actual.getBlock() instanceof StairBlock)h.assertTrue(actual.getValue(StairBlock.FACING)==Direction.EAST&&actual.getValue(StairBlock.HALF)==Half.TOP,"Stair facing and half survive real placement");
                if(actual.getBlock() instanceof SlabBlock)h.assertTrue(actual.getValue(SlabBlock.TYPE)==example.state().getValue(SlabBlock.TYPE),"The original top/bottom slab state is preserved");
                f.advance();h.assertTrue(f.state.publicBalance(0)==treasury-1,"Completed shape work cannot charge again");
            }
            f.reset();var unknown=f.damage(Blocks.DIAMOND_BLOCK.defaultBlockState());long treasury=f.state.publicBalance(0);
            f.advance();h.assertTrue(!unknown.complete()&&f.level.getBlockState(f.point).isAir()&&f.state.publicBalance(0)==treasury
                    &&CityReconstruction.supplyStatus(f.level,f.state,f.shop).stream().anyMatch(s->s.contains("Repair held")),"Unsupported recorded material remains a visible hold instead of the legacy free-material branch");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void doubleSlabUsesTwoActualCourierDeliveriesWithExistingSavedCustody(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h);var seller=TestHunters.unawakened(h)){
            f.reset();var job=f.damage(Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState().setValue(SlabBlock.TYPE,SlabType.DOUBLE));
            var terminal=f.source.terminal();f.level.setBlock(terminal,ModernFacilityTemplates.block(f.source,terminal.getX(),terminal.getY(),terminal.getZ()),3);
            seller.state().golds=100;seller.player.setPos(Vec3.atCenterOf(terminal));seller.player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.SMOOTH_QUARTZ_SLAB,2));
            long wallet=PlayerGuildFunds.balance(seller.player),treasury=f.state.publicBalance(0),money=f.state.totalGold();
            var quote=MunicipalSupplyIntake.quote(seller.player,f.source.id());
            h.assertTrue(quote.available()&&quote.count()==2&&quote.total()==4,"Current double-slab demand admits exactly two real ordinary slab items");
            h.assertTrue(MunicipalSupplyIntake.sell(seller.player,f.source.id(),quote.item(),quote.count(),quote.total()).ok(),"Funded original supplier intake accepts the actual held stack");
            f.advance();
            for(int delivery=0;delivery<2;delivery++){
                f.endpoint(f.source,MunicipalRepairSupply.locker(f.source));f.duty();
                h.assertTrue(job.repairCargo()!=null&&job.repairCargo().item().equals("minecraft:smooth_quartz_slab"),"Each trip retains exactly the original one-item cargo record");
                var recovered=CityLifeCodec.decode(CityLifeCodec.encode(f.state));
                h.assertTrue(recovered.repairs().stream().filter(j->j.id().equals(job.id())).findFirst().orElseThrow().repairCargo().equals(job.repairCargo()),"New original material custody survives the unchanged codec");
                f.endpoint(f.shop,MunicipalRepairSupply.locker(f.shop));f.duty();
                h.assertTrue(job.repairCargo()==null&&count(f.destination,Items.SMOOTH_QUARTZ_SLAB)==delivery+1,"Physical delivery adds one real item and clears only that unpaid cargo");
                if(delivery==0){f.attend(job,f.point);f.advance();h.assertTrue(!job.complete()&&count(f.destination,Items.SMOOTH_QUARTZ_SLAB)==1&&f.level.getBlockState(f.point).isAir(),"One delivered slab cannot recreate a double slab");}
            }
            // Split the exact delivered quantity to exercise multi-slot reservation.
            var delivered=f.destination.removeItem(0,2);h.assertTrue(delivered.getCount()==2,"The two actual delivered slabs are retained for slot redistribution");
            f.destination.setItem(1,delivered.split(1));f.destination.setItem(8,delivered);
            f.attend(job,f.point);f.advance();
            h.assertTrue(job.complete()&&f.level.getBlockState(f.point).getValue(SlabBlock.TYPE)==SlabType.DOUBLE&&f.destination.isEmpty()
                    &&count(f.origin,Items.SMOOTH_QUARTZ_SLAB)==0&&f.state.publicBalance(0)==treasury-13&&f.state.totalGold()==money-4
                    &&PlayerGuildFunds.balance(seller.player)==wallet+4,"Two finite items, two original delivery settlements and one work fee create one double slab with conserved money");
            f.advance();h.assertTrue(f.state.publicBalance(0)==treasury-13,"Double-slab completion cannot replay either item or payment");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void pairedDoorWaitsForRealSupportAndAnUnoccupiedUpperCell(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h)){
            f.reset();f.level.setBlock(f.point,door(DoubleBlockHalf.LOWER),18);f.level.setBlock(f.point.above(),door(DoubleBlockHalf.UPPER),18);
            var floor=ModernFacilityTemplates.block(f.shop,f.point.getX(),f.point.getY()-1,f.point.getZ());f.level.setBlock(f.point.below(),floor,18);
            var job=f.record(List.of(f.point,f.point.above(),f.point.below()));var originalOrder=job.blocks();
            f.level.setBlock(f.point,Blocks.AIR.defaultBlockState(),18);f.level.setBlock(f.point.above(),Blocks.AIR.defaultBlockState(),18);
            f.level.setBlock(f.point.below(),Blocks.AIR.defaultBlockState(),18);f.destination.setItem(0,new ItemStack(Items.IRON_DOOR));f.destination.setItem(1,new ItemStack(floor.getBlock().asItem()));long treasury=f.state.publicBalance(0);
            f.advance();h.assertTrue(!job.complete()&&job.cursor()==0&&job.restored()==0&&job.blocks().equals(originalOrder)&&originalOrder.size()==3
                    &&f.level.getBlockState(f.point.below()).isAir()&&count(f.destination,Items.IRON_DOOR)==1&&f.destination.getItem(1).getCount()==1&&f.state.publicBalance(0)==treasury
                    &&CityReconstruction.supplyStatus(f.level,f.state,f.shop).stream().anyMatch(s->s.contains("native support")),
                    "A later same-job floor record cannot be invented, reordered, consumed or folded into the door fee; missing support remains a visible original hold");
            // A separate explicit fixture actor supplies the real floor item.
            // This is not a claim that the pending dependency was repaired by
            // the reconstruction owner or charged as part of the door unit.
            var support=f.destination.removeItem(1,1);h.assertTrue(support.is(floor.getBlock().asItem())&&support.getCount()==1,"The external support fixture uses its actual native item");
            f.level.setBlock(f.point.below(),floor,18);
            var occupant=EntityType.HUSK.create(f.level);occupant.setNoAi(true);occupant.setNoGravity(true);occupant.setPos(Vec3.atBottomCenterOf(f.point.above()));
            h.assertTrue(f.level.addFreshEntity(occupant),"A real body occupies only the missing upper door cell");
            try{f.advance();h.assertTrue(!job.complete()&&f.level.getBlockState(f.point).isAir()&&count(f.destination,Items.IRON_DOOR)==1&&f.state.publicBalance(0)==treasury,"Both native door cells must be free before any item or work payment is spent");}
            finally{occupant.discard();}
            f.advance();f.attend(job,f.point);f.advance();
            h.assertTrue(job.complete()&&f.level.getBlockState(f.point).is(Blocks.IRON_DOOR)&&f.level.getBlockState(f.point.above()).is(Blocks.IRON_DOOR)
                    &&f.destination.isEmpty()&&f.state.publicBalance(0)==treasury-1,"Ordinary pending repair can finish once actual support and safe occupancy are restored");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void unorderedDoorRecordsConsumeOneDoorAndNeverOverwriteChangedCounterparts(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h)){
            for(boolean upperFirst:List.of(false,true)){
                f.reset();var lower=door(DoubleBlockHalf.LOWER);var upper=door(DoubleBlockHalf.UPPER);var other=f.point.east(3);
                f.level.setBlock(f.point,lower,18);f.level.setBlock(f.point.above(),upper,18);f.level.setBlock(other,Blocks.WHITE_CONCRETE.defaultBlockState(),18);
                var job=f.record(upperFirst?List.of(f.point.above(),other,f.point):List.of(f.point,f.point.above()));
                f.level.setBlock(f.point,Blocks.AIR.defaultBlockState(),18);f.level.setBlock(f.point.above(),Blocks.AIR.defaultBlockState(),18);f.level.setBlock(other,Blocks.AIR.defaultBlockState(),18);
                f.destination.setItem(0,new ItemStack(Items.IRON_DOOR));long treasury=f.state.publicBalance(0),money=f.state.totalGold();
                f.advance();f.attend(job,f.point);f.advance();
                h.assertTrue(f.level.getBlockState(f.point).is(Blocks.IRON_DOOR)&&f.level.getBlockState(f.point.above()).is(Blocks.IRON_DOOR)
                        &&count(f.destination,Items.IRON_DOOR)==0&&f.state.publicBalance(0)==treasury-1,"Either saved half can restore one whole native door from exactly one item and one work fee");
                if(upperFirst){
                    h.assertTrue(!job.complete()&&job.cursor()==1&&job.restored()==1,"Nonadjacent partner records retain their original cursor order and bounded credit");
                    var decoded=CityLifeCodec.decode(CityLifeCodec.encode(f.state)).repairs().stream().filter(j->j.id().equals(job.id())).findFirst().orElseThrow();
                    h.assertTrue(decoded.blocks().equals(job.blocks())&&decoded.cursor()==1,"The unchanged saved job retains its unordered original records");
                    f.destination.setItem(0,new ItemStack(Items.WHITE_CONCRETE));
                    // The unfunded next record released its reservation. This
                    // endpoint fixture returns the same engineer before the
                    // ordinary owner reserves the next supplied work item.
                    f.endpoint(f.source,MunicipalRepairSupply.locker(f.source));f.advance();
                    if(!job.complete()){f.attend(job,other);f.advance();}
                }
                long expected=treasury-(upperFirst?2:1);h.assertTrue(job.complete()&&f.state.publicBalance(0)==expected&&f.state.totalGold()==money,"The already restored counterpart never consumes or pays again");
                f.advance();h.assertTrue(f.state.publicBalance(0)==expected,"Repeated door work is idempotent");
            }
            f.reset();f.level.setBlock(f.point,door(DoubleBlockHalf.LOWER),18);f.level.setBlock(f.point.above(),door(DoubleBlockHalf.UPPER),18);
            var job=f.record(List.of(f.point));f.level.setBlock(f.point,Blocks.AIR.defaultBlockState(),18);f.level.setBlock(f.point.above(),Blocks.GOLD_BLOCK.defaultBlockState(),18);
            f.destination.setItem(0,new ItemStack(Items.IRON_DOOR));long treasury=f.state.publicBalance(0);f.advance();
            h.assertTrue(!job.complete()&&f.level.getBlockState(f.point).isAir()&&f.level.getBlockState(f.point.above()).is(Blocks.GOLD_BLOCK)
                    &&count(f.destination,Items.IRON_DOOR)==1&&f.state.publicBalance(0)==treasury,"A foreign counterpart is preserved and the door remains unpaid pending work");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void failedDoorNeighborUpdateReturnsStockAndSponsorPaymentWithoutLeavingAHalf(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h);var actor=TestHunters.awakened(h)){
            f.reset();f.level.setBlock(f.point,door(DoubleBlockHalf.LOWER),18);f.level.setBlock(f.point.above(),door(DoubleBlockHalf.UPPER),18);
            var job=f.record(List.of(f.point,f.point.above()));f.level.setBlock(f.point,Blocks.AIR.defaultBlockState(),18);f.level.setBlock(f.point.above(),Blocks.AIR.defaultBlockState(),18);
            f.destination.setItem(0,new ItemStack(Items.IRON_DOOR));actor.state().golds=100;actor.player.setPos(Vec3.atBottomCenterOf(f.point.north(2)));
            var prepare=CityReconstruction.class.getDeclaredMethod("sponsorTarget",ServerLevel.class,CityLifeState.class,CityLifeState.RepairJob.class,long.class);prepare.setAccessible(true);
            var target=prepare.invoke(null,f.level,f.state,job,f.cycle+1);h.assertTrue(target!=null,"Actual funded native door target is available before the synchronous failure");
            var sponsor=CityReconstruction.class.getDeclaredMethod("sponsor",net.minecraft.server.level.ServerPlayer.class,CityLifeState.class,target.getClass(),long.class);sponsor.setAccessible(true);
            long wallet=PlayerGuildFunds.balance(actor.player),treasury=f.state.publicBalance(0),money=f.state.totalGold();boolean[] fired={false};
            Consumer<BlockEvent.NeighborNotifyEvent> fail=event->{if(!fired[0]&&event.getLevel()==f.level&&event.getPos().equals(f.point)&&f.level.getBlockState(f.point).is(Blocks.IRON_DOOR)){
                fired[0]=true;f.level.setBlock(f.point,door(DoubleBlockHalf.LOWER).setValue(DoorBlock.OPEN,false),18);f.level.setBlock(f.point.above(),Blocks.AIR.defaultBlockState(),18);
            }};
            NeoForge.EVENT_BUS.addListener(BlockEvent.NeighborNotifyEvent.class,fail);
            try{h.assertTrue(!(boolean)sponsor.invoke(null,actor.player,f.state,target,f.cycle+1),"A missing post-update door half cannot receive work credit");}
            finally{NeoForge.EVENT_BUS.unregister(fail);}
            h.assertTrue(fired[0]&&f.level.getBlockState(f.point).isAir()&&f.level.getBlockState(f.point.above()).isAir()
                    &&count(f.destination,Items.IRON_DOOR)==1&&job.cursor()==0&&job.restored()==0&&PlayerGuildFunds.balance(actor.player)==wallet
                    &&f.state.publicBalance(0)==treasury&&f.state.totalGold()==money,"Conditional rollback removes the surviving changed-open half, returns the real door and refunds the exact sponsor fee");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void changedDoorFragmentRetainsInputWithoutPaymentOrRepeatedDemandAfterReload(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h);var actor=TestHunters.awakened(h)){
            f.reset();f.level.setBlock(f.point,door(DoubleBlockHalf.LOWER),18);f.level.setBlock(f.point.above(),door(DoubleBlockHalf.UPPER),18);
            var job=f.record(List.of(f.point,f.point.above()));f.level.setBlock(f.point,Blocks.AIR.defaultBlockState(),18);f.level.setBlock(f.point.above(),Blocks.AIR.defaultBlockState(),18);
            f.destination.setItem(0,new ItemStack(Items.IRON_DOOR));actor.state().golds=100;actor.player.setPos(Vec3.atBottomCenterOf(f.point.north(2)));
            var prepare=CityReconstruction.class.getDeclaredMethod("sponsorTarget",ServerLevel.class,CityLifeState.class,CityLifeState.RepairJob.class,long.class);prepare.setAccessible(true);
            var target=prepare.invoke(null,f.level,f.state,job,f.cycle+1);h.assertTrue(target!=null,"Actual finite door material is available before the native facing mutation");
            var sponsor=CityReconstruction.class.getDeclaredMethod("sponsor",net.minecraft.server.level.ServerPlayer.class,CityLifeState.class,target.getClass(),long.class);sponsor.setAccessible(true);
            long wallet=PlayerGuildFunds.balance(actor.player),treasury=f.state.publicBalance(0),money=f.state.totalGold();boolean[] fired={false};
            var changed=door(DoubleBlockHalf.LOWER).setValue(DoorBlock.FACING,Direction.SOUTH);
            Consumer<BlockEvent.NeighborNotifyEvent> fail=event->{if(!fired[0]&&event.getLevel()==f.level&&event.getPos().equals(f.point)&&f.level.getBlockState(f.point).is(Blocks.IRON_DOOR)){
                fired[0]=true;f.level.setBlock(f.point,changed,18);f.level.setBlock(f.point.above(),Blocks.AIR.defaultBlockState(),18);
            }};
            NeoForge.EVENT_BUS.addListener(BlockEvent.NeighborNotifyEvent.class,fail);
            try{h.assertTrue(!(boolean)sponsor.invoke(null,actor.player,f.state,target,f.cycle+1),"An incompatible native fragment cannot receive work credit");}
            finally{NeoForge.EVENT_BUS.unregister(fail);}
            h.assertTrue(fired[0]&&f.level.getBlockState(f.point).equals(changed)&&f.level.getBlockState(f.point.above()).isAir()
                    &&count(f.destination,Items.IRON_DOOR)==0&&job.cursor()==0&&job.restored()==0&&PlayerGuildFunds.balance(actor.player)==wallet
                    &&f.state.publicBalance(0)==treasury&&f.state.totalGold()==money,"The changed native half keeps its consumed door input, receives no fee and is not overwritten or falsely credited");
            // Actual further fixture stock must not turn the retained fragment
            // into a repeated input demand. Keep the original saved record.
            f.destination.setItem(1,new ItemStack(Items.IRON_DOOR));f.origin.setItem(0,new ItemStack(Items.IRON_DOOR));
            var destination=Class.forName("com.huntersandgates.citylife.CityRepairProcurement").getDeclaredMethod("destination",ServerLevel.class,CityLifeState.class,CityLifeState.RepairJob.class);destination.setAccessible(true);
            h.assertTrue(destination.invoke(null,f.level,f.state,job)==null&&prepare.invoke(null,f.level,f.state,job,f.cycle+1)==null,"An incompatible pair has neither a fresh courier demand nor a payable sponsored target");
            f.advance();f.advance();
            h.assertTrue(job.cursor()==0&&job.restored()==0&&job.repairCargo()==null&&f.level.getBlockState(f.point).equals(changed)
                    &&count(f.destination,Items.IRON_DOOR)==1&&count(f.origin,Items.IRON_DOOR)==1&&f.state.publicBalance(0)==treasury&&f.state.totalGold()==money
                    &&CityReconstruction.supplyStatus(f.level,f.state,f.shop).stream().anyMatch(s->s.contains("Repair held")),"Later ordinary attempts preserve both further native stock and the same visible original hold");
            var reopened=CityLifeCodec.decode(CityLifeCodec.encode(f.state));var saved=reopened.repairs().stream().filter(j->j.id().equals(job.id())).findFirst().orElseThrow();
            CityReconstruction.advance(f.level,reopened,f.cycle+1,8);
            h.assertTrue(saved.cursor()==0&&saved.restored()==0&&!saved.complete()&&saved.blocks().equals(job.blocks())&&saved.repairCargo()==null
                    &&destination.invoke(null,f.level,reopened,saved)==null&&f.level.getBlockState(f.point).equals(changed)&&f.level.getBlockState(f.point.above()).isAir()
                    &&count(f.destination,Items.IRON_DOOR)==1&&count(f.origin,Items.IRON_DOOR)==1&&reopened.publicBalance(0)==treasury&&reopened.totalGold()==money
                    &&CityReconstruction.supplyStatus(f.level,reopened,f.shop).stream().anyMatch(s->s.contains("Repair held")),"The saved original cursor and retained native pair preserve inspection and material custody across codec reload without a new receipt");
        }h.succeed();
    }

    private static BlockState door(DoubleBlockHalf half){return Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING,Direction.NORTH).setValue(DoorBlock.HALF,half).setValue(DoorBlock.OPEN,true);}
    private static int count(BarrelBlockEntity barrel,Item item){int n=0;for(int i=0;i<barrel.getContainerSize();i++)if(barrel.getItem(i).is(item))n+=barrel.getItem(i).getCount();return n;}
    private static void field(Object target,String name,Object value)throws Exception{var field=target.getClass().getDeclaredField(name);field.setAccessible(true);field.set(target,value);}
    private static final class Fixture implements AutoCloseable {
        final NativeSocietyCityLifeGameTests.Fixture original;
        final ServerLevel level;final CityLifeState state;final InfrastructurePlan.Facility shop,source;
        final BarrelBlockEntity origin,destination;final CityLifeState.Civilian worker;final Villager body;final BlockPos point;final long cycle;
        Fixture(GameTestHelper h)throws Exception{
            original=new NativeSocietyCityLifeGameTests.Fixture(h,true,InfrastructurePlan.STRUCTURAL_REPAIR_TEMPLATE_POLICY,true,FacilityKind.GOVERNMENT);
            level=original.level;state=original.state;shop=original.shop;source=InfrastructureServer.planFor(level).orElseThrow().repairSupplier().orElseThrow();
            origin=locker(source);destination=locker(shop);point=new BlockPos(shop.footprint().minX()+8,shop.groundY()+1,shop.footprint().minZ()+8);cycle=CityLifeService.cycle(level.getServer());
            worker=state.civilians().stream().filter(c->c.job()!=CityLifeState.Job.STUDENT&&c.workplace().isEmpty()).findFirst().orElseThrow();
            h.assertTrue(state.employ(worker.id(),source.id()),"An existing civilian works for the original public supplier");
            body=EntityType.VILLAGER.create(level);body.setUUID(worker.id());body.setNoAi(true);body.setNoGravity(true);body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
            endpoint(source,MunicipalRepairSupply.locker(source));h.assertTrue(level.addFreshEntity(body),"The original engineer has one actual native body");
        }
        private BarrelBlockEntity locker(InfrastructurePlan.Facility f){var p=MunicipalRepairSupply.locker(f);level.setBlock(p,ModernFacilityTemplates.block(f,p.getX(),p.getY(),p.getZ()),3);return (BarrelBlockEntity)level.getBlockEntity(p);}
        void reset()throws Exception{
            origin.clearContent();destination.clearContent();endpoint(source,MunicipalRepairSupply.locker(source));
            for(int x=-2;x<=4;x++)for(int z=-2;z<=2;z++){
                var p=point.offset(x,0,z);level.setBlock(p.below(),Blocks.SMOOTH_STONE.defaultBlockState(),18);
                level.setBlock(p,Blocks.AIR.defaultBlockState(),18);level.setBlock(p.above(),Blocks.AIR.defaultBlockState(),18);
            }
        }
        CityLifeState.RepairJob damage(BlockState block){level.setBlock(point,block,18);var job=record(List.of(point));level.setBlock(point,Blocks.AIR.defaultBlockState(),18);return job;}
        CityLifeState.RepairJob record(List<BlockPos> points){Set<UUID> before=state.repairs().stream().map(CityLifeState.RepairJob::id).collect(Collectors.toSet());CityReconstruction.observe(level,points);return state.repairs().stream().filter(j->!before.contains(j.id())).findFirst().orElseThrow();}
        void advance(){CityReconstruction.advance(level,state,cycle+1,8);}
        void attend(CityLifeState.RepairJob job,BlockPos target)throws Exception{if(job.repairWorker()==null)throw new IllegalStateException("Original reconstruction owner did not reserve the fixture engineer");endpoint(shop,target);}
        void endpoint(InfrastructurePlan.Facility f,BlockPos target)throws Exception{
            field(worker,"location",f.id());field(worker,"destination","");field(worker,"routine",CityLifeState.Routine.WORKING);
            var standing=target.north(2);level.setBlock(standing.below(),Blocks.SMOOTH_STONE.defaultBlockState(),18);level.setBlock(standing,Blocks.AIR.defaultBlockState(),18);level.setBlock(standing.above(),Blocks.AIR.defaultBlockState(),18);body.setPos(Vec3.atBottomCenterOf(standing));
        }
        void duty()throws Exception{var m=Class.forName("com.huntersandgates.citylife.CityRepairCrew").getDeclaredMethod("duty",ServerLevel.class,CityLifeState.class,CityLifeState.Civilian.class);m.setAccessible(true);m.invoke(null,level,state,worker);}
        @Override public void close(){body.discard();original.close();}
    }
}
