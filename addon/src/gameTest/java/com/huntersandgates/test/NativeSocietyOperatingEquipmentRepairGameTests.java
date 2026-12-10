package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exact native equipment/reentrancy cases. These deliberately local sponsor
 * fixtures do not claim engineer travel; the separate operating repair journey
 * observes actual native movement and supplier custody. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyOperatingEquipmentRepairGameTests {
    private static final String BATCH="huntersgates_operating_equipment_repair";

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void recordedOperatingMachinesRestoreOnlyEmptyShellsFromRealPlainItems(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h);var actor=TestHunters.awakened(h)){
            actor.state().golds=100;
            for(var pos:List.of(MunicipalPlantFixtures.furnace(f.plant,0),MunicipalWaterFixtures.filterStorage(f.plant))){
                f.author(f.plant,pos);
                var original=f.level.getBlockEntity(pos);var inventory=(Container)original;
                inventory.setItem(0,new ItemStack(Items.DIAMOND,5));
                if(original instanceof FurnaceBlockEntity furnace){
                    furnace.setItem(1,new ItemStack(Items.COAL,2));
                    f.level.setBlock(pos,f.level.getBlockState(pos).setValue(AbstractFurnaceBlock.LIT,true),18);
                }
                var job=f.record(pos);
                h.assertTrue(job.blocks().size()==1&&!job.blocks().getFirst().properties().containsValue("true"),
                        "A recorded native shell retains no active burn/open state or inventory metadata");
                f.level.setBlock(pos,Blocks.AIR.defaultBlockState(),18);
                actor.player.setPos(Vec3.atBottomCenterOf(pos.south(2)));
                h.assertTrue(f.target(job)==null,"A real replacement item is required before sponsored machine work");
                Item required=original instanceof FurnaceBlockEntity?Items.FURNACE:Items.BARREL;
                var named=new ItemStack(required);named.set(DataComponents.CUSTOM_NAME,Component.literal("retained private equipment"));
                f.stock.setItem(0,named);
                h.assertTrue(f.target(job)==null,"Custom component-bearing equipment is not consumed as a plain municipal input");
                f.stock.setItem(1,new ItemStack(required));
                long wallet=PlayerGuildFunds.balance(actor.player),treasury=f.state.publicBalance(0);
                long money=f.state.totalGold(),cash=f.company.cash(),sales=f.company.totalSales(),inflow=f.state.externalInflow();
                h.assertTrue(f.sponsor(actor.player,job),"The existing sponsor path performs one finite equipment repair");
                var repaired=f.level.getBlockEntity(pos);var expected=ModernFacilityTemplates.block(f.plant,pos.getX(),pos.getY(),pos.getZ());
                BlockEntity empty=required==Items.FURNACE?new FurnaceBlockEntity(pos,expected):new BarrelBlockEntity(pos,expected);
                h.assertTrue(repaired!=null&&repaired!=original&&((Container)repaired).isEmpty()
                                &&repaired.saveWithoutMetadata(f.level.registryAccess()).equals(empty.saveWithoutMetadata(f.level.registryAccess()))
                                &&f.level.getBlockState(pos).equals(expected),
                        "Native reconstruction creates a fresh empty entity without lost stock, fuel, recipe progress or inventory identity");
                h.assertTrue(job.complete()&&job.restored()==1&&f.stock.getItem(1).isEmpty()
                                &&ItemStack.isSameItemSameComponents(f.stock.getItem(0),named)
                                &&PlayerGuildFunds.balance(actor.player)==wallet-1&&f.state.publicBalance(0)==treasury
                                &&f.company.cash()==cash+1&&f.company.totalSales()==sales&&f.state.totalGold()==money+1
                                &&f.state.externalInflow()==inflow+1,
                        "Exactly one actual item and one sponsor gold settle; unrelated stock and the public treasury remain intact");
                h.assertTrue(f.target(job)==null&&!MunicipalGeneration.burning(f.level,MunicipalPlantFixtures.furnace(f.plant,0)),
                        "A completed shell cannot replay payment or generate energy without new real inputs");
                var reopened=CityLifeCodec.decode(CityLifeCodec.encode(f.state));
                h.assertTrue(reopened.repairs().stream().filter(j->j.id().equals(job.id())).findFirst().orElseThrow().restored()==1,
                        "The original repair codec retains one paid completion without a new equipment inventory ledger");
                f.stock.clearContent();
            }
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void nativeEquipmentCallbacksRetainForeignInventoryAndNeverDuplicateMaterial(GameTestHelper h)throws Exception{
        for(int mutation=0;mutation<4;mutation++)try(var f=new Fixture(h);var actor=TestHunters.awakened(h)){
            int change=mutation;actor.state().golds=100;
            var pos=MunicipalPlantFixtures.furnace(f.plant,0);var authored=f.level.getBlockState(pos);
            var job=f.record(pos);f.level.setBlock(pos,Blocks.AIR.defaultBlockState(),18);
            f.stock.setItem(0,new ItemStack(Items.FURNACE));actor.player.setPos(Vec3.atBottomCenterOf(pos.south(2)));
            long wallet=PlayerGuildFunds.balance(actor.player),treasury=f.state.publicBalance(0),cash=f.company.cash();
            boolean[] fired={false};BlockEntity[] retained={null};
            Consumer<BlockEvent.NeighborNotifyEvent> callback=event->{
                if(fired[0]||event.getLevel()!=f.level||!event.getPos().equals(pos)||!f.level.getBlockState(pos).is(Blocks.FURNACE))return;
                fired[0]=true;
                h.assertTrue(CityReconstruction.advance(f.level,f.state,f.cycle+1,8)==0,
                        "Native equipment notification cannot nest another reconstruction/material settlement");
                if(change==0)f.level.setBlock(pos,Blocks.AIR.defaultBlockState(),18);
                else if(change==1){
                    var entity=(FurnaceBlockEntity)f.level.getBlockEntity(pos);entity.setItem(0,new ItemStack(Items.DIAMOND));
                    retained[0]=entity;
                }else if(change==2){
                    var replacement=new FurnaceBlockEntity(pos,authored);f.level.setBlockEntity(replacement);retained[0]=replacement;
                }else f.level.destroyBlock(pos,true);
            };
            NeoForge.EVENT_BUS.addListener(BlockEvent.NeighborNotifyEvent.class,callback);
            try{h.assertTrue(!f.sponsor(actor.player,job),"A removed, changed or replaced native entity receives no completion fee");}
            finally{NeoForge.EVENT_BUS.unregister(callback);}
            h.assertTrue(fired[0]&&job.cursor()==0&&job.restored()==0&&PlayerGuildFunds.balance(actor.player)==wallet
                            &&f.state.publicBalance(0)==treasury&&f.company.cash()==cash,
                    "Failed native work refunds the sponsor and retains the unpaid original cursor");
            if(change==0)h.assertTrue(f.level.getBlockState(pos).isAir()&&f.level.getBlockEntity(pos)==null&&count(f.stock,Items.FURNACE)==1,
                    "Only a proven return to air refunds the actual reserved furnace item");
            else if(change==3)h.assertTrue(f.level.getBlockState(pos).isAir()&&count(f.stock,Items.FURNACE)==0
                            &&f.level.getEntitiesOfClass(ItemEntity.class,new AABB(pos).inflate(2),e->e.getItem().is(Items.FURNACE))
                                .stream().mapToInt(e->e.getItem().getCount()).sum()==1,
                    "Native destruction drops the one consumed furnace; returning another repair item would duplicate it");
            else h.assertTrue(f.level.getBlockEntity(pos)==retained[0]&&count(f.stock,Items.FURNACE)==0
                            &&(change!=1||((FurnaceBlockEntity)retained[0]).getItem(0).is(Items.DIAMOND)),
                    "Filled or replaced entities survive conditional rollback; the retained physical shell keeps its consumed input");
        }
        h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void equipmentRecoveryPreservesLegacyPrivateAndChangedCells(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h);var actor=TestHunters.awakened(h)){
            actor.state().golds=100;int originalJobs=f.state.repairs().size();
            var legacyPos=new BlockPos(f.legacy.footprint().minX()+16,f.legacy.groundY()+1,f.legacy.footprint().minZ()+17);
            f.level.setBlock(legacyPos,Blocks.FURNACE.defaultBlockState(),18);
            var homeStock=MunicipalRepairSupply.locker(f.home);f.author(f.home,homeStock);
            var arbitrary=MunicipalWaterFixtures.filterStorage(f.plant).east(2);f.level.setBlock(arbitrary,Blocks.BARREL.defaultBlockState(),18);
            CityReconstruction.observe(f.level,List.of(legacyPos,homeStock,arbitrary));
            h.assertTrue(f.state.repairs().size()==originalJobs,"Legacy machines, private residences and arbitrary barrels do not enter equipment recovery");
            var hotelStock=MunicipalRepairSupply.locker(f.hotel);var hotelRepair=f.record(hotelStock);
            h.assertTrue(hotelRepair.facility().equals(f.hotel.id())&&hotelRepair.blocks().getFirst().block().equals("minecraft:barrel"),
                    "A public hotel remains a public service worksite; private household exclusions do not remove its original stock locker");
            var pos=MunicipalPlantFixtures.furnace(f.plant,0);var job=f.record(pos);f.level.setBlock(pos,Blocks.AIR.defaultBlockState(),18);
            f.stock.setItem(0,new ItemStack(Items.FURNACE));actor.player.setPos(Vec3.atBottomCenterOf(pos.south(2)));
            var property=f.state.property(f.plant.id());var owner=property.owner();
            field(property,"owner",CityLifeState.Owner.player(actor.player.getUUID()));h.assertTrue(f.target(job)==null,"Private source ownership holds repair without consuming stock");
            field(property,"owner",owner);field(property,"locked",true);h.assertTrue(f.target(job)==null,"A locked public source holds repair");
            field(property,"locked",false);field(property,"renter",actor.player.getUUID());h.assertTrue(f.target(job)==null,"A rented public source holds repair");
            field(property,"renter",null);f.author(f.plant,pos);var replacement=f.level.getBlockEntity(pos);
            ((FurnaceBlockEntity)replacement).setItem(0,new ItemStack(Items.EMERALD));
            h.assertTrue(f.target(job)==null&&f.level.getBlockEntity(pos)==replacement&&count(f.stock,Items.FURNACE)==1,
                    "An intervening actual replacement inventory is preserved without material consumption");
            var unloaded=f.remote;
            var remotePos=MunicipalPlantFixtures.furnace(unloaded,0);
            var unitType=Class.forName("com.huntersandgates.citylife.MunicipalRepairUnit");
            var resolve=unitType.getDeclaredMethod("resolve",InfrastructurePlan.Facility.class,BlockPos.class,BlockState.class);resolve.setAccessible(true);
            var unit=resolve.invoke(null,unloaded,remotePos,ModernFacilityTemplates.block(unloaded,remotePos.getX(),remotePos.getY(),remotePos.getZ()));
            var blocked=unitType.getDeclaredMethod("blocked",ServerLevel.class,InfrastructurePlan.Facility.class,unit.getClass());blocked.setAccessible(true);
            h.assertTrue(!f.level.hasChunkAt(remotePos)&&blocked.invoke(null,f.level,unloaded,unit)!=null&&!f.level.hasChunkAt(remotePos),
                    "Inspecting a declared unloaded equipment site does not load its original or neighboring chunks");
        }h.succeed();
    }

    static int count(Container container,Item item){int n=0;for(int i=0;i<container.getContainerSize();i++)if(container.getItem(i).is(item))n+=container.getItem(i).getCount();return n;}
    static void field(Object object,String name,Object value)throws ReflectiveOperationException{var field=object.getClass().getDeclaredField(name);field.setAccessible(true);field.set(object,value);}

    static final class Fixture implements AutoCloseable {
        final NativeSocietyCityLifeGameTests.Fixture original;
        final ServerLevel level;final CityLifeState state;final InfrastructurePlan plan;
        final InfrastructurePlan.Facility plant,source,home,hotel,legacy,remote;
        final BarrelBlockEntity stock;final CityLifeState.Business company;final long cycle;
        Fixture(GameTestHelper h)throws Exception{
            original=new NativeSocietyCityLifeGameTests.Fixture(h,false);level=original.level;state=original.state;
            state.density(0);
            int x=1_250_000+Math.floorMod(h.absolutePos(BlockPos.ZERO).getX(),64)*1024;
            int z=1_250_000+Math.floorMod(h.absolutePos(BlockPos.ZERO).getZ(),64)*1024;
            plant=facility(FacilityKind.GOVERNMENT,1,x,z,InfrastructurePlan.OPERATING_UTILITY_TEMPLATE_POLICY);
            source=facility(FacilityKind.WORKSHOP,1,x+64,z,InfrastructurePlan.OPERATING_SUPPLIER_TEMPLATE_POLICY);
            home=facility(FacilityKind.HOUSE,1,x+128,z,InfrastructurePlan.OPERATING_UTILITY_TEMPLATE_POLICY);
            var shop=facility(FacilityKind.SHOP,1,x+192,z,InfrastructurePlan.OPERATING_UTILITY_TEMPLATE_POLICY);
            hotel=facility(FacilityKind.HOTEL,1,x+256,z,InfrastructurePlan.OPERATING_UTILITY_TEMPLATE_POLICY);
            legacy=facility(FacilityKind.GOVERNMENT,0,x,z+128,InfrastructurePlan.POWER_TEMPLATE_POLICY);
            var legacyShop=facility(FacilityKind.SHOP,0,x+64,z+128,InfrastructurePlan.POWER_TEMPLATE_POLICY);
            remote=facility(FacilityKind.GOVERNMENT,2,1_920_000,1_920_000,InfrastructurePlan.OPERATING_UTILITY_TEMPLATE_POLICY);
            var remoteShop=facility(FacilityKind.SHOP,2,1_920_064,1_920_000,InfrastructurePlan.OPERATING_UTILITY_TEMPLATE_POLICY);
            var all=List.of(legacy,legacyShop,plant,source,home,shop,hotel,remote,remoteShop);
            var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);constructor.setAccessible(true);
            plan=(InfrastructurePlan)constructor.newInstance(7L,"a".repeat(64),"b".repeat(64),all,List.of(),List.of());
            var saved=InfrastructureSavedData.create(plan);state.bind(plan.fingerprint());
            for(var f:all){
                var box=f.footprint();boolean loaded=f.cityId()!=2;
                for(int cx=Math.floorDiv(box.minX()-2,16);cx<=Math.floorDiv(box.maxX()+2,16);cx++)
                    for(int cz=Math.floorDiv(box.minZ()-2,16);cz<=Math.floorDiv(box.maxZ()+2,16);cz++){
                        if(loaded)level.getChunk(cx,cz);if(plan.reservesChunk(cx,cz))saved.markComplete(cx,cz);
                    }
                state.registerFacility(f.id(),f.kind().name(),f.countryId(),f.cityId(),f.address());
                if(!loaded)continue;
                for(var cell:MunicipalPowerFixtures.cells(f))author(f,cell.position());
                if(f.municipalOperatingUtilities())author(f,MunicipalRepairSupply.locker(f));
                if(f.municipalRepairSupplier())author(f,MunicipalRepairSupply.locker(f));
                var entrance=f.entrance();level.setBlock(entrance.below(),Blocks.SMOOTH_STONE.defaultBlockState(),18);
                level.setBlock(entrance,Blocks.AIR.defaultBlockState(),18);level.setBlock(entrance.above(),Blocks.AIR.defaultBlockState(),18);
            }
            author(plant,MunicipalWaterFixtures.filterStorage(plant));
            original.active.put(level,saved);stock=(BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(plant));
            company=state.business(source.id());cycle=CityLifeService.cycle(level.getServer());
        }
        void author(InfrastructurePlan.Facility f,BlockPos pos){
            var block=ModernFacilityTemplates.block(f,pos.getX(),pos.getY(),pos.getZ());
            if(block.hasBlockEntity()&&level.getBlockEntity(pos)!=null)level.setBlock(pos,Blocks.AIR.defaultBlockState(),18);
            level.setBlock(pos,block,18);
        }
        CityLifeState.RepairJob record(BlockPos pos){
            var before=new HashSet<UUID>();state.repairs().forEach(j->before.add(j.id()));CityReconstruction.observe(level,List.of(pos));
            return state.repairs().stream().filter(j->!before.contains(j.id())).findFirst().orElseThrow();
        }
        Object target(CityLifeState.RepairJob job)throws ReflectiveOperationException{
            var method=CityReconstruction.class.getDeclaredMethod("sponsorTarget",ServerLevel.class,CityLifeState.class,CityLifeState.RepairJob.class,long.class);
            method.setAccessible(true);return method.invoke(null,level,state,job,cycle+1);
        }
        boolean sponsor(ServerPlayer player,CityLifeState.RepairJob job)throws ReflectiveOperationException{
            var target=target(job);if(target==null)return false;
            var method=CityReconstruction.class.getDeclaredMethod("sponsor",ServerPlayer.class,CityLifeState.class,target.getClass(),long.class);
            method.setAccessible(true);return (boolean)method.invoke(null,player,state,target,cycle+1);
        }
        @Override public void close(){original.close();}
    }
    static InfrastructurePlan.Facility facility(FacilityKind kind,int city,int x,int z,String policy){
        var box=new InfrastructurePlan.Footprint(x,z,x+kind.width()-1,z+kind.depth()-1);
        // The original household model inhabits the reserved second house.
        return new InfrastructurePlan.Facility("f/0/"+city+"/"+kind.name().toLowerCase(Locale.ROOT)+"/"+(kind==FacilityKind.HOUSE?1:0),new SiteKey(0,city),kind,
                box,80,Direction.NORTH,policy,InfrastructurePlan.rooms(kind,box,80));
    }
}
