package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import com.huntersandgates.city.infrastructure.MunicipalOreYard;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.citylife.CityReconstruction;
import com.huntersandgates.citylife.MunicipalRepairSupply;
import com.huntersandgates.citylife.MunicipalSupplyIntake;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.huntersandgates.test.NativeSocietyMunicipalWaterReturnGameTests.count;
import static com.huntersandgates.test.NativeSocietyMunicipalWaterReturnGameTests.field;
import static com.huntersandgates.test.NativeSocietyMunicipalWaterReturnGameTests.read;

/** Finite native endpoint components for the two original workshop assets.
 * Authored damage, exact stock and a positioned NoAI engineer are declared
 * inputs. These cases do not certify natural demand, walking, elapsed native
 * cooking, process restart, or recovery after the source locker is lost. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyWorkshopAssetRepairGameTests {
    private static final String BATCH="huntersgates_workshop_asset_repair";
    private NativeSocietyWorkshopAssetRepairGameTests(){}

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    public static void benchRepairRequiresExactStockAttendanceAndFundingAcrossOriginalSave(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY)){
            var bench=bench(f.source);var job=damage(f,bench);var before=accounts(f);
            f.origin.setItem(1,new ItemStack(Items.OAK_PLANKS,4));
            f.advance();f.duty();
            h.assertTrue(!job.complete()&&job.cursor()==0&&job.restored()==0&&job.repairCargo()==null
                    &&f.level.getBlockState(bench).isAir()&&count(f.origin,Items.CRAFTING_TABLE)==0
                    &&count(f.origin,Items.OAK_PLANKS)==4&&accounts(f).equals(before)
                    &&CityReconstruction.supplyStatus(f.level,f.state,f.source).stream().anyMatch(s->s.contains("minecraft:crafting_table")),
                    "Missing original bench hardware remains visible; raw planks, treasury and a supplier duty cannot manufacture its own replacement or a self-delivery sale");
            var named=new ItemStack(Items.CRAFTING_TABLE);named.set(DataComponents.CUSTOM_NAME,Component.literal("Declared modified bench"));
            f.origin.setItem(0,named);f.at(f.source,bench);f.advance();
            h.assertTrue(!job.complete()&&f.origin.getItem(0).getCount()==1&&ItemStack.matches(f.origin.getItem(0),named)&&accounts(f).equals(before)
                    &&f.level.getBlockState(bench).isAir(),"A modified native item cannot satisfy the exact ordinary hardware input");
            f.origin.setItem(0,new ItemStack(Items.CRAFTING_TABLE));
            f.body.setPos(Vec3.atBottomCenterOf(f.source.entrance().offset(100,0,0)));f.advance();
            h.assertTrue(!job.complete()&&count(f.origin,Items.CRAFTING_TABLE)==1&&accounts(f).equals(before),
                    "Saved workplace and a real item cannot replace the engineer's actual native attendance");
            f.at(f.source,bench);
            long publicFunds=f.state.publicBalance(0),cash=f.company().cash();
            @SuppressWarnings("unchecked") var treasury=(Map<Integer,Long>)read(f.state,"publicFunds");
            treasury.put(0,0L);field(f.company(),"cash",cash+publicFunds);var unfunded=accounts(f);f.advance();
            h.assertTrue(!job.complete()&&count(f.origin,Items.CRAFTING_TABLE)==1&&accounts(f).equals(unfunded)
                    &&unfunded.total()==before.total(),"Unfunded original labor cannot consume hardware or move the cursor");
            treasury.put(0,publicFunds);field(f.company(),"cash",cash);
            job=f.checkpoint(job);
            h.assertTrue(job.cursor()==0&&job.restored()==0&&job.repairCargo()==null
                    &&count(f.origin,Items.CRAFTING_TABLE)==1&&accounts(f).equals(before),
                    "The original Society codec retains the pending hardware record while native stock and money remain their original owners");
            f.advance();assertPaidOnce(h,f,job,before,1);
            h.assertTrue(f.level.getBlockState(bench).is(Blocks.CRAFTING_TABLE)&&count(f.origin,Items.CRAFTING_TABLE)==0
                    &&count(f.origin,Items.OAK_PLANKS)==4&&f.origin.getItem(4).is(Items.GOLD_INGOT)
                    &&f.origin.getItem(4).getCount()==5,"One exact native bench replaces the lost hardware without using or changing unrelated finite stock");
            var paid=accounts(f);job=f.checkpoint(job);f.advance();f.duty();
            h.assertTrue(job.complete()&&job.restored()==1&&accounts(f).equals(paid)&&count(f.origin,Items.CRAFTING_TABLE)==0,
                    "Reloading and repeating completed work cannot replay its item, labor payment, sale or wage");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    public static void furnaceRepairDoesNotReplayDestroyedInventoryFuelOrCooking(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY)){
            var position=MunicipalOreYard.furnace(f.source);var original=(FurnaceBlockEntity)f.level.getBlockEntity(position);
            original.setItem(0,new ItemStack(Items.RAW_IRON));original.setItem(1,new ItemStack(Items.COAL));
            // One explicitly invoked native callback creates the pre-damage
            // process input. This is not an elapsed-time cooking assertion.
            FurnaceBlockEntity.serverTick(f.level,position,f.level.getBlockState(position),original);
            var oldProcess=original.saveWithoutMetadata(f.level.registryAccess());
            h.assertTrue(oldProcess.getInt("BurnTime")>0&&oldProcess.getInt("CookTime")>0
                    &&f.level.getBlockState(position).getValue(FurnaceBlock.LIT),
                    "The threatened native original actually contains raw material and an active cooking process");
            var job=damage(f,position);var before=accounts(f);f.advance();
            h.assertTrue(!job.complete()&&f.level.getBlockState(position).isAir()&&accounts(f).equals(before),
                    "Recorded lit state and old furnace contents do not supply missing replacement hardware");
            f.origin.setItem(0,new ItemStack(Items.FURNACE));job=f.checkpoint(job);f.at(f.source,position);f.advance();
            assertPaidOnce(h,f,job,before,1);
            h.assertTrue(f.level.getBlockEntity(position) instanceof FurnaceBlockEntity,
                    "The actual native writer creates a new ordinary furnace block entity");
            var rebuilt=(FurnaceBlockEntity)f.level.getBlockEntity(position);var rebuiltTag=rebuilt.saveWithoutMetadata(f.level.registryAccess());
            h.assertTrue(rebuilt!=original&&rebuilt.isEmpty()&&!f.level.getBlockState(position).getValue(FurnaceBlock.LIT)
                    &&f.level.getBlockState(position).equals(ModernFacilityTemplates.block(f.source,position.getX(),position.getY(),position.getZ()))
                    &&rebuiltTag.getInt("BurnTime")==0&&rebuiltTag.getInt("CookTime")==0
                    &&rebuiltTag.getCompound("RecipesUsed").isEmpty()&&count(f.origin,Items.FURNACE)==0
                    &&count(f.origin,Items.RAW_IRON)==0&&count(f.origin,Items.COAL)==0&&count(f.origin,Items.IRON_INGOT)==0,
                    "One real hardware item produces only an empty unlit correctly oriented native furnace; no destroyed input, fuel, output, progress or recipe credit is replayed");
            var paid=accounts(f);job=f.checkpoint(job);f.advance();
            h.assertTrue(job.complete()&&accounts(f).equals(paid)&&f.level.getBlockEntity(position)==rebuilt
                    &&rebuiltTag.equals(rebuilt.saveWithoutMetadata(f.level.registryAccess())),
                    "Original save decoding and later inspection preserve the rebuilt native object without inventory or payment replay");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void finishedHardwareIntakePaysItsActualSellerWithoutSupplierSelfSales(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY);var seller=TestHunters.unawakened(h)){
            seller.player.setPos(Vec3.atBottomCenterOf(f.source.terminal().north(2)));
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.FURNACE));
            h.assertTrue(!MunicipalSupplyIntake.quote(seller.player,f.source.id()).available(),
                    "Intact hardware cannot create a speculative replacement purchase");
            var before=accounts(f);long wallet=PlayerGuildFunds.balance(seller.player),joined=before.total()+wallet;
            var bench=bench(f.source);var benchJob=damage(f,bench);
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.CRAFTING_TABLE,2));
            var quote=MunicipalSupplyIntake.quote(seller.player,f.source.id());
            h.assertTrue(quote.available()&&quote.item().equals("minecraft:crafting_table")&&quote.count()==1&&quote.total()==4,
                    "One actual lost canonical bench admits one finished item at the existing four-gold intake quote");
            h.assertTrue(MunicipalSupplyIntake.sell(seller.player,f.source.id(),quote.item(),quote.count(),quote.total()).ok()
                    &&seller.player.getMainHandItem().getCount()==1&&count(f.origin,Items.CRAFTING_TABLE)==1,
                    "A successful ordinary sale transfers exactly one real held bench into the original supplier barrel");
            h.assertTrue(!MunicipalSupplyIntake.sell(seller.player,f.source.id(),quote.item(),quote.count(),quote.total()).ok(),
                    "The consumed demand cannot replay a stale intake quote");
            f.at(f.source,bench);f.advance();
            var furnace=MunicipalOreYard.furnace(f.source);var furnaceJob=damage(f,furnace);
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.FURNACE,2));
            quote=MunicipalSupplyIntake.quote(seller.player,f.source.id());
            h.assertTrue(quote.available()&&quote.item().equals("minecraft:furnace")&&quote.count()==1&&quote.total()==16,
                    "One actual lost canonical furnace admits one finished item at the existing sixteen-gold intake quote");
            h.assertTrue(MunicipalSupplyIntake.sell(seller.player,f.source.id(),quote.item(),quote.count(),quote.total()).ok()
                    &&seller.player.getMainHandItem().getCount()==1&&count(f.origin,Items.FURNACE)==1,
                    "The native seller retains its surplus and only the purchased furnace reaches original stock");
            f.at(f.source,furnace);f.advance();var after=accounts(f);
            h.assertTrue(benchJob.complete()&&benchJob.restored()==1&&furnaceJob.complete()&&furnaceJob.restored()==1
                    &&benchJob.repairCargo()==null&&furnaceJob.repairCargo()==null&&count(f.origin,Items.CRAFTING_TABLE)==0
                    &&count(f.origin,Items.FURNACE)==0&&after.treasury()==before.treasury()-22
                    &&after.cash()+after.wages()==before.cash()+before.wages()+2&&after.sales()==before.sales()
                    &&after.wages()==before.wages()+45&&after.workerGold()==before.workerGold()+45
                    &&PlayerGuildFunds.balance(seller.player)==wallet+20&&after.total()+PlayerGuildFunds.balance(seller.player)==joined,
                    "Two real purchases cost four plus sixteen gold, two attended repairs cost one each, and the same-cycle engineer is paid once; no supplier self-sale or second cargo owner exists");
            h.assertTrue(!MunicipalSupplyIntake.quote(seller.player,f.source.id()).available(),
                    "Completed native hardware no longer admits another finished furnace purchase");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    public static void nativeCallbackPopulatedFurnaceKeepsConsumedInputWithoutWorkCredit(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY)){
            var position=MunicipalOreYard.furnace(f.source);var job=damage(f,position);
            f.origin.setItem(0,new ItemStack(Items.FURNACE));f.at(f.source,position);var before=accounts(f);
            boolean[] fired={false};int[] nested={-1};FurnaceBlockEntity[] changed={null};
            Consumer<BlockEvent.NeighborNotifyEvent> callback=event->{
                if(!fired[0]&&event.getLevel()==f.level&&event.getPos().equals(position)
                        &&f.level.getBlockEntity(position) instanceof FurnaceBlockEntity furnace){
                    fired[0]=true;changed[0]=furnace;furnace.setItem(2,new ItemStack(Items.DIAMOND));furnace.setChanged();
                    nested[0]=CityReconstruction.advance(f.level,f.state,f.cycle+1,8);
                }
            };
            NeoForge.EVENT_BUS.addListener(BlockEvent.NeighborNotifyEvent.class,callback);
            try{f.advance();}finally{NeoForge.EVENT_BUS.unregister(callback);}
            h.assertTrue(fired[0]&&nested[0]==0&&!job.complete()&&job.cursor()==0&&job.restored()==0
                    &&count(f.origin,Items.FURNACE)==0&&f.level.getBlockEntity(position)==changed[0]
                    &&changed[0].getItem(2).is(Items.DIAMOND)&&changed[0].getItem(2).getCount()==1
                    &&accounts(f).equals(before)&&!(boolean)read(f.state,"reconstructionCommit"),
                    "A synchronous native inventory change blocks successful repair and nested work; conservative rollback preserves the changed block entity and its consumed hardware without any payment");
            var contents=changed[0].saveWithoutMetadata(f.level.registryAccess());job=f.checkpoint(job);f.advance();f.advance();
            h.assertTrue(job.restored()==0&&job.repairCargo()==null&&count(f.origin,Items.FURNACE)==0
                    &&f.level.getBlockEntity(position)==changed[0]&&contents.equals(changed[0].saveWithoutMetadata(f.level.registryAccess()))
                    &&accounts(f).equals(before),
                    "Saved inspection may skip occupied work but cannot promote it to restored credit, duplicate the retained item, erase the native inventory or replay fees");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    public static void nonzeroNativeIntegerProcessStateCannotMasqueradeAsPristine(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY)){
            var position=MunicipalOreYard.furnace(f.source);var job=damage(f,position);
            f.origin.setItem(0,new ItemStack(Items.FURNACE));f.at(f.source,position);var before=accounts(f);
            boolean[] fired={false};FurnaceBlockEntity[] changed={null};
            Consumer<BlockEvent.NeighborNotifyEvent> callback=event->{
                if(!fired[0]&&event.getLevel()==f.level&&event.getPos().equals(position)
                        &&f.level.getBlockEntity(position) instanceof FurnaceBlockEntity furnace){
                    fired[0]=true;changed[0]=furnace;
                    // Declared synchronous native-state fault. NeoForge saves
                    // these fields as integers; a narrowing short read would
                    // mistake this nonzero process for a fresh empty machine.
                    var nativeState=furnace.saveWithFullMetadata(f.level.registryAccess());
                    nativeState.putInt("BurnTime",65_536);nativeState.putInt("CookTime",65_536);
                    furnace.loadWithComponents(nativeState,f.level.registryAccess());furnace.setChanged();
                }
            };
            NeoForge.EVENT_BUS.addListener(BlockEvent.NeighborNotifyEvent.class,callback);
            try{f.advance();}finally{NeoForge.EVENT_BUS.unregister(callback);}
            h.assertTrue(fired[0]&&changed[0].isEmpty()&&!f.level.getBlockState(position).getValue(FurnaceBlock.LIT)
                    &&changed[0].saveWithoutMetadata(f.level.registryAccess()).getInt("BurnTime")==65_536
                    &&changed[0].saveWithoutMetadata(f.level.registryAccess()).getInt("CookTime")==65_536,
                    "The control keeps native inventory empty and orientation unchanged while its actual full-width process counters remain nonzero");
            h.assertTrue(!job.complete()&&job.cursor()==0&&job.restored()==0&&job.repairCargo()==null
                    &&f.level.getBlockEntity(position)==changed[0]&&count(f.origin,Items.FURNACE)==0&&accounts(f).equals(before),
                    "Nonzero native integer progress cannot be narrowed into a pristine paid repair; the changed machine retains its consumed item without fees or wage");
            var nativeState=changed[0].saveWithoutMetadata(f.level.registryAccess());job=f.checkpoint(job);f.advance();
            h.assertTrue(job.restored()==0&&f.level.getBlockEntity(position)==changed[0]
                    &&nativeState.equals(changed[0].saveWithoutMetadata(f.level.registryAccess()))
                    &&count(f.origin,Items.FURNACE)==0&&accounts(f).equals(before),
                    "The existing saved owner does not reset a surviving native process, refund its retained material or promote it to paid work");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    public static void survivingFurnaceAndForeignContainerAreNeverRewrittenOrCharged(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY)){
            var bench=bench(f.source);var furnacePos=MunicipalOreYard.furnace(f.source);
            var furnace=(FurnaceBlockEntity)f.level.getBlockEntity(furnacePos);
            furnace.setItem(0,new ItemStack(Items.RAW_IRON,3));furnace.setItem(1,new ItemStack(Items.COAL,2));
            var originalContents=furnace.saveWithoutMetadata(f.level.registryAccess());
            CityReconstruction.observe(f.level,List.of(bench,furnacePos));
            var job=pending(f,bench);f.level.setBlock(bench,Blocks.AIR.defaultBlockState(),18);
            f.level.setBlock(bench,Blocks.BARREL.defaultBlockState(),18);var foreign=(BarrelBlockEntity)f.level.getBlockEntity(bench);
            foreign.setItem(0,new ItemStack(Items.EMERALD,7));var foreignContents=foreign.saveWithoutMetadata(f.level.registryAccess());
            f.origin.setItem(0,new ItemStack(Items.CRAFTING_TABLE));f.origin.setItem(1,new ItemStack(Items.FURNACE));var before=accounts(f);
            f.advance();f.advance();
            h.assertTrue(job.complete()&&job.restored()==0&&job.repairCargo()==null&&accounts(f).equals(before)
                    &&count(f.origin,Items.CRAFTING_TABLE)==1&&count(f.origin,Items.FURNACE)==1
                    &&f.level.getBlockEntity(furnacePos)==furnace&&originalContents.equals(furnace.saveWithoutMetadata(f.level.registryAccess()))
                    &&f.level.getBlockEntity(bench)==foreign&&foreignContents.equals(foreign.saveWithoutMetadata(f.level.registryAccess())),
                    "Observation alone and a foreign occupied work cell cannot authorize a new item write, reset a surviving furnace, erase native storage or earn work and delivery payments");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    public static void onlyOriginalPublicHardwareCanBeRecordedByTheFreshPolicy(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY);var player=TestHunters.unawakened(h)){
            var position=MunicipalOreYard.furnace(f.source);var other=position.east();var bench=bench(f.source);
            h.assertTrue(f.source.municipalWorkshopAssetRepair()&&f.source.municipalRainWaterSupplier()
                    &&f.source.municipalWaterSupplier()&&f.source.municipalOreSupplier()&&f.source.municipalRepairSupplier()
                    &&!f.source.municipalStructuralRepairPilot()&&!f.source.municipalPowerPilot(),
                    "The new supplier retains its existing finite production capabilities without becoming a structural or utility repair cohort");
            f.level.setBlock(position,f.level.getBlockState(position).setValue(FurnaceBlock.FACING,Direction.EAST),18);
            f.level.setBlock(other,Blocks.FURNACE.defaultBlockState(),18);f.level.setBlock(bench,Blocks.STONE.defaultBlockState(),18);
            CityReconstruction.observe(f.level,List.of(position,other,bench,MunicipalRepairSupply.locker(f.source)));
            h.assertTrue(f.state.repairs().isEmpty(),
                    "Wrong orientation, a noncanonical furnace, a changed bench block and the original source inventory cannot become typed hardware repair records");
            author(f,position);author(f,bench);var property=f.state.property(f.source.id());
            field(property,"owner",CityLifeState.Owner.player(player.player.getUUID()));
            CityReconstruction.observe(f.level,List.of(position,bench));
            h.assertTrue(f.state.repairs().isEmpty(),"A fresh template policy does not grant repair authority over newly private native assets");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    public static void olderSupplierKeepsItsOriginalRepairContract(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.RAIN_WATER_SUPPLIER_TEMPLATE_POLICY)){
            var bench=bench(f.source);var furnace=MunicipalOreYard.furnace(f.source);var before=accounts(f);
            CityReconstruction.observe(f.level,List.of(bench,furnace));
            var job=pending(f,bench);
            h.assertTrue(!f.source.municipalWorkshopAssetRepair()&&job.blocks().size()==1
                    &&job.blocks().getFirst().block().equals("minecraft:crafting_table"),
                    "The saved earlier supplier contract still excludes native furnace inventory from observation");
            f.level.setBlock(bench,Blocks.AIR.defaultBlockState(),18);f.advance();var after=accounts(f);
            h.assertTrue(job.complete()&&job.restored()==1&&f.level.getBlockState(bench).is(Blocks.CRAFTING_TABLE)
                    &&count(f.origin,Items.CRAFTING_TABLE)==0&&after.treasury()==before.treasury()-1
                    &&after.cash()==before.cash()+1&&after.sales()==before.sales()&&after.wages()==before.wages()
                    &&after.workerGold()==before.workerGold()&&after.total()==before.total(),
                    "The versioned change preserves the earlier gold-funded noncontainer contract instead of silently changing saved-world materials or wages");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    public static void destroyedSourceLockerHasNoHardwareBootstrapOrInventoryReplay(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY)){
            var furnace=MunicipalOreYard.furnace(f.source);var locker=MunicipalRepairSupply.locker(f.source);
            f.origin.setItem(0,new ItemStack(Items.FURNACE));var before=accounts(f);
            CityReconstruction.observe(f.level,List.of(furnace,locker));var job=pending(f,furnace);
            f.level.setBlock(furnace,Blocks.AIR.defaultBlockState(),18);f.level.setBlock(locker,Blocks.AIR.defaultBlockState(),18);
            f.at(f.source,furnace);f.advance();f.advance();
            h.assertTrue(job.blocks().size()==1&&!job.complete()&&job.cursor()==0&&job.restored()==0&&job.repairCargo()==null
                    &&f.level.getBlockState(furnace).isAir()&&f.level.getBlockState(locker).isAir()
                    &&f.level.getBlockEntity(locker)==null&&accounts(f).equals(before),
                    "A lost original stock owner cannot be regenerated or replaced by a snapshot, item drops, treasury or self-delivery; hardware remains visibly pending");
        }h.succeed();
    }

    @GameTest(template="empty",batch="huntersgates_workshop_intake_recovery",timeoutTicks=240)
    public static void missingTerminalAllowsOnlyInPersonFundedStockRecovery(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY);var seller=TestHunters.unawakened(h)){
            var terminal=f.source.terminal();var locker=MunicipalRepairSupply.locker(f.source);
            var bench=bench(f.source);var job=damage(f,bench);
            // Declare a supported, unobstructed standing point at the actual
            // original barrel. No movement, stock or payment is fabricated.
            f.at(f.source,locker);
            var standing=Vec3.atBottomCenterOf(locker.north(2));
            seller.player.setPos(standing);
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.CRAFTING_TABLE,2));
            h.assertTrue(!MunicipalSupplyIntake.recoveryCounter(seller.player,f.source.id()),
                    "The intact original terminal grants no stock recovery counter");
            f.level.setBlock(terminal,Blocks.STONE.defaultBlockState(),18);
            h.assertTrue(!MunicipalSupplyIntake.recoveryCounter(seller.player,f.source.id())
                    &&!MunicipalSupplyIntake.quote(seller.player,f.source.id()).available(),
                    "A foreign occupied terminal cell cannot grant a replacement access point");
            f.level.setBlock(terminal,Blocks.AIR.defaultBlockState(),18);
            h.assertTrue(MunicipalSupplyIntake.recoveryCounter(seller.player,f.source.id()),
                    "The actual missing original terminal and surviving stock admit in-person recovery");
            var before=accounts(f);long wallet=PlayerGuildFunds.balance(seller.player);
            var quote=MunicipalSupplyIntake.quote(seller.player,f.source.id());
            h.assertTrue(quote.available()&&quote.count()==1&&quote.total()==4
                    &&quote.item().equals("minecraft:crafting_table"),
                    "Recovery uses the original finite live demand and price, not an alternate sale");
            seller.player.setPos(standing.add(12,0,0));
            h.assertTrue(!MunicipalSupplyIntake.sell(seller.player,f.source.id(),quote.item(),quote.count(),quote.total()).ok(),
                    "A stale quote cannot settle away from the original stock counter");
            seller.player.setPos(standing);
            var property=f.state.property(f.source.id());field(property,"locked",true);
            try{h.assertTrue(!MunicipalSupplyIntake.sell(seller.player,f.source.id(),quote.item(),quote.count(),quote.total()).ok(),
                    "A locked source cannot use the recovery quote");}
            finally{field(property,"locked",false);}
            var obstruction=locker.north();var previous=f.level.getBlockState(obstruction);
            f.level.setBlock(obstruction,Blocks.STONE.defaultBlockState(),18);
            try{h.assertTrue(!MunicipalSupplyIntake.recoveryCounter(seller.player,f.source.id()),
                    "A solid obstruction between the seller and original stock denies recovery");}
            finally{f.level.setBlock(obstruction,previous,18);}
            h.assertTrue(accounts(f).equals(before)&&PlayerGuildFunds.balance(seller.player)==wallet
                    &&seller.player.getMainHandItem().getCount()==2&&count(f.origin,Items.CRAFTING_TABLE)==0,
                    "Denied attempts preserve the original wallets, stock, and held item");
            h.assertTrue(MunicipalSupplyIntake.sell(seller.player,f.source.id(),quote.item(),quote.count(),quote.total()).ok()
                    &&seller.player.getMainHandItem().getCount()==1&&count(f.origin,Items.CRAFTING_TABLE)==1,
                    "The recovery counter transfers one real held item into the original native barrel");
            h.assertTrue(!MunicipalSupplyIntake.sell(seller.player,f.source.id(),quote.item(),quote.count(),quote.total()).ok()
                    &&f.state.publicBalance(0)==before.treasury()-4
                    &&PlayerGuildFunds.balance(seller.player)==wallet+4
                    &&f.state.totalGold()+PlayerGuildFunds.balance(seller.player)==before.total()+wallet,
                    "The original quote settles once with exact joined money conservation");
            f.at(f.source,bench);f.advance();
            h.assertTrue(job.complete()&&job.restored()==1&&f.level.getBlockState(bench).is(Blocks.CRAFTING_TABLE)
                    &&count(f.origin,Items.CRAFTING_TABLE)==0&&f.level.getBlockState(terminal).isAir(),
                    "The existing material-backed repair can resume; the fallback does not pretend to rebuild the lost terminal");
            author(f,terminal);
            h.assertTrue(!MunicipalSupplyIntake.recoveryCounter(seller.player,f.source.id()),
                    "Restoring the original terminal removes the exceptional access point");
        }h.succeed();
    }

    @GameTest(template="empty",batch="huntersgates_workshop_stock_recovery",timeoutTicks=240)
    public static void donatedStockBarrelUsesNativePlacementWithoutReplayingLostContents(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY);var seller=TestHunters.unawakened(h)){
            var player=seller.player;var locker=MunicipalRepairSupply.locker(f.source);
            var bench=bench(f.source);var job=damage(f,bench);
            f.origin.setItem(0,new ItemStack(Items.CRAFTING_TABLE));
            f.level.setBlock(locker,Blocks.AIR.defaultBlockState(),18);
            f.at(f.source,locker);
            f.level.setBlock(locker.below(),Blocks.SMOOTH_STONE.defaultBlockState(),18);
            var standing=Vec3.atBottomCenterOf(locker.north(2));
            player.setPos(standing);
            player.setShiftKeyDown(true);
            player.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.BARREL,2));
            var before=accounts(f);long wallet=PlayerGuildFunds.balance(player);
            // Use the original native item placement hook, not setBlock for
            // the replacement. Its actual event owns cancellation and rollback.
            var hit=new net.minecraft.world.phys.BlockHitResult(
                    Vec3.atCenterOf(locker.below()).add(0,.5,0),Direction.UP,locker.below(),false);
            var context=new net.minecraft.world.item.context.UseOnContext(player,InteractionHand.MAIN_HAND,hit);
            var property=f.state.property(f.source.id());
            field(property,"locked",true);
            try{
                net.neoforged.neoforge.common.CommonHooks.onPlaceItemIntoWorld(context);
                h.assertTrue(f.level.getBlockState(locker).isAir()&&f.level.getBlockEntity(locker)==null
                        &&player.getMainHandItem().getCount()==2,"A locked supplier rejects native placement without consuming the donation");
            }finally{field(property,"locked",false);}
            var named=new ItemStack(Items.BARREL,2);
            named.set(DataComponents.CUSTOM_NAME,Component.literal("Not ordinary public stock"));
            player.setItemInHand(InteractionHand.MAIN_HAND,named);
            net.neoforged.neoforge.common.CommonHooks.onPlaceItemIntoWorld(
                    new net.minecraft.world.item.context.UseOnContext(player,InteractionHand.MAIN_HAND,hit));
            h.assertTrue(f.level.getBlockState(locker).isAir()&&ItemStack.matches(player.getMainHandItem(),named),
                    "A component-bearing barrel is not eligible for the placement exception");
            player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.BARREL,2));
            net.neoforged.neoforge.common.CommonHooks.onPlaceItemIntoWorld(
                    new net.minecraft.world.item.context.UseOnContext(player,InteractionHand.MAIN_HAND,hit));
            h.assertTrue(f.level.getBlockEntity(locker) instanceof BarrelBlockEntity
                    &&player.getMainHandItem().getCount()==1,
                    "One actual ordinary donated barrel is consumed by native placement at the original cell");
            var replacement=(BarrelBlockEntity)f.level.getBlockEntity(locker);
            h.assertTrue(replacement!=f.origin&&replacement.isEmpty()&&accounts(f).equals(before)
                    &&PlayerGuildFunds.balance(player)==wallet&&!job.complete()&&job.restored()==0,
                    "The replacement is a fresh empty native inventory with no replay of lost items, money or repair progress");
            // Move to the intact original terminal. Existing funded intake,
            // not the recovery placement, supplies the next actual item.
            player.setPos(Vec3.atBottomCenterOf(f.source.terminal().north(2)));
            player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.CRAFTING_TABLE));
            var quote=MunicipalSupplyIntake.quote(player,f.source.id());
            h.assertTrue(quote.available()&&quote.count()==1&&quote.total()==4,
                    "The original funded material quote resumes against the replacement stock owner");
            h.assertTrue(MunicipalSupplyIntake.sell(player,f.source.id(),quote.item(),quote.count(),quote.total()).ok()
                    &&count(replacement,Items.CRAFTING_TABLE)==1&&player.getMainHandItem().isEmpty(),
                    "A fresh purchase supplies exactly the material actually delivered to the replacement inventory");
            f.at(f.source,bench);f.advance();
            h.assertTrue(job.complete()&&job.restored()==1&&replacement.isEmpty()
                    &&f.level.getBlockState(bench).is(Blocks.CRAFTING_TABLE)
                    &&f.state.totalGold()+PlayerGuildFunds.balance(player)==before.total()+wallet,
                    "The existing crew resumes the original repair with conserved payment and finite new stock");
        }h.succeed();
    }

    @GameTest(template="empty",batch="huntersgates_workshop_tool_recovery",timeoutTicks=240)
    public static void missingMiningToolRequiresCurrentReachableFiniteOreDemand(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY);var seller=TestHunters.unawakened(h)){
            var player=seller.player;
            player.setPos(Vec3.atBottomCenterOf(f.source.terminal().north(2)));
            player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_PICKAXE));
            var ore=MunicipalOreYard.cells(f.source).stream().filter(c->c.resource()==MunicipalOreYard.Resource.IRON).findFirst().orElseThrow();
            author(f,ore.position());
            var rules=f.level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING);
            boolean originalGrief=rules.get();
            rules.set(true,f.level.getServer());
            try{
                f.origin.setItem(1,new ItemStack(Items.IRON_INGOT,2));
                f.origin.setItem(2,new ItemStack(Items.COAL));
                h.assertTrue(!MunicipalSupplyIntake.quote(player,f.source.id()).available(),
                        "Without current funded work, a remaining ore cell cannot create a tool purchase");
                var job=f.dry(f.tanks.getFirst());f.advance();
                var before=accounts(f);long wallet=PlayerGuildFunds.balance(player);
                var quote=MunicipalSupplyIntake.quote(player,f.source.id());
                h.assertTrue(quote.available()&&quote.count()==1&&quote.total()==14&&quote.item().equals("minecraft:iron_pickaxe"),
                        "One current bucket batch missing one ingot can request one actual plain replacement tool");
                var worn=new ItemStack(Items.IRON_PICKAXE);worn.setDamageValue(1);
                f.origin.setItem(0,worn);
                h.assertTrue(!MunicipalSupplyIntake.quote(player,f.source.id()).available(),
                        "An existing usable worn native tool suppresses duplicate procurement");
                f.origin.setItem(0,ItemStack.EMPTY);
                var furnace=(FurnaceBlockEntity)f.level.getBlockEntity(MunicipalOreYard.furnace(f.source));
                furnace.setItem(0,new ItemStack(Items.RAW_IRON));
                h.assertTrue(!MunicipalSupplyIntake.quote(player,f.source.id()).available(),
                        "Actual queued raw input and stored fuel make a new mining tool unnecessary");
                furnace.setItem(0,ItemStack.EMPTY);
                rules.set(false,f.level.getServer());
                h.assertTrue(!MunicipalSupplyIntake.quote(player,f.source.id()).available(),
                        "Native mob griefing permission is not bypassed by a tool quote");
                rules.set(true,f.level.getServer());
                var pos=bench(f.source);
                f.level.setBlock(pos,Blocks.AIR.defaultBlockState(),18);
                try{h.assertTrue(!MunicipalSupplyIntake.quote(player,f.source.id()).available(),
                        "A missing actual original recipe bench cannot authorize a speculative tool");}
                finally{author(f,pos);}
                h.assertTrue(accounts(f).equals(before)&&PlayerGuildFunds.balance(player)==wallet
                        &&player.getMainHandItem().is(Items.IRON_PICKAXE)
                        &&f.state.municipalOreMask(f.source.id())==0,
                        "Quote controls do not extract ore, pay wages or consume a tool");
                h.assertTrue(MunicipalSupplyIntake.sell(player,f.source.id(),quote.item(),quote.count(),quote.total()).ok()
                        &&player.getMainHandItem().isEmpty()&&count(f.origin,Items.IRON_PICKAXE)==1
                        &&!job.complete()&&f.state.municipalOreMask(f.source.id())==0,
                        "The existing sale path transfers exactly one real tool into the original stock without claiming any mining or water work");
                h.assertTrue(!MunicipalSupplyIntake.sell(player,f.source.id(),quote.item(),quote.count(),quote.total()).ok()
                        &&PlayerGuildFunds.balance(player)==wallet+14&&f.state.publicBalance(0)==before.treasury()-14
                        &&f.state.totalGold()+PlayerGuildFunds.balance(player)==before.total()+wallet,
                        "The original public account pays once and joined money remains conserved");
            }finally{rules.set(originalGrief,f.level.getServer());}
        }h.succeed();
    }

    private record Accounts(long treasury,long total,long cash,long sales,long wages,long workerGold){}
    private static Accounts accounts(NativeSocietyMunicipalWaterReturnGameTests.Fixture f){
        var company=f.company();return new Accounts(f.state.publicBalance(0),f.state.totalGold(),company.cash(),company.totalSales(),company.totalWages(),f.worker.gold());
    }
    private static void assertPaidOnce(GameTestHelper h,NativeSocietyMunicipalWaterReturnGameTests.Fixture f,
                                      CityLifeState.RepairJob job,Accounts before,int records){
        var after=accounts(f);
        h.assertTrue(job.complete()&&job.restored()==records&&job.repairWorker()==null&&job.repairCargo()==null&&!job.bucketReturn()
                &&after.treasury()==before.treasury()-records&&after.cash()+after.wages()==before.cash()+before.wages()+records
                &&after.sales()==before.sales()&&after.wages()==before.wages()+45&&after.workerGold()==before.workerGold()+45
                &&after.total()==before.total(),
                "Exactly the original attended work fees and one ordinary wage settle once while all original gold is conserved; local hardware has no courier sale or cargo");
    }
    private static NativeSocietyMunicipalWaterReturnGameTests.Fixture fixture(GameTestHelper h,String policy)throws Exception{
        var f=new NativeSocietyMunicipalWaterReturnGameTests.Fixture(h,policy);
        try{
            author(f,bench(f.source));author(f,MunicipalOreYard.furnace(f.source));author(f,f.source.terminal());return f;
        }catch(Exception|Error failure){f.close();throw failure;}
    }
    private static BlockPos bench(InfrastructurePlan.Facility source){
        return new BlockPos(source.footprint().minX()+9,source.groundY()+1,source.footprint().maxZ()-4);
    }
    private static void author(NativeSocietyMunicipalWaterReturnGameTests.Fixture f,BlockPos position){
        f.level.setBlock(position,ModernFacilityTemplates.block(f.source,position.getX(),position.getY(),position.getZ()),18);
    }
    private static CityLifeState.RepairJob damage(NativeSocietyMunicipalWaterReturnGameTests.Fixture f,BlockPos position){
        CityReconstruction.observe(f.level,List.of(position));f.level.setBlock(position,Blocks.AIR.defaultBlockState(),18);return pending(f,position);
    }
    private static CityLifeState.RepairJob pending(NativeSocietyMunicipalWaterReturnGameTests.Fixture f,BlockPos position){
        var point=new CityLifeState.Position(position.getX(),position.getY(),position.getZ());
        return f.state.repairs().stream().filter(j->j.facility().equals(f.source.id())&&!j.complete()
                &&j.blocks().stream().anyMatch(b->b.position().equals(point))).findFirst().orElseThrow();
    }
}
