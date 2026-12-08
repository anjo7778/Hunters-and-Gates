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
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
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

    @GameTest(template="empty",batch="huntersgates_storage_recovery",timeoutTicks=240)
    public static void lostPublicLockerConsumesActualNativeBarrelDropAndRestoresEmptyOnce(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.STORAGE_RECOVERY_TEMPLATE_POLICY)){
            var pos=MunicipalRepairSupply.locker(f.source);author(f,pos.below());
            CityReconstruction.observe(f.level,List.of(pos));var job=pending(f,pos);var before=accounts(f);var old=f.origin;
            h.assertTrue(f.level.destroyBlock(pos,true),"The declared native destruction really removes the original public inventory");
            var drops=storageDrops(f);var barrels=drops.stream().filter(e->e.getItem().is(Items.BARREL)).toList();
            try{
                h.assertTrue(barrels.size()==1&&barrels.getFirst().getItem().getCount()==1
                        &&f.source.identity().equals(barrels.getFirst().getTarget())
                        &&drops.stream().filter(e->e.getItem().is(Items.GOLD_INGOT)).mapToInt(e->e.getItem().getCount()).sum()==5,
                        "Native destruction supplies one actual public barrel drop and the five actual original contents, never a snapshot grant");
                f.at(f.source,pos);f.advance();assertPaidOnce(h,f,job,before,1);
                h.assertTrue(barrels.getFirst().isRemoved()&&f.level.getBlockEntity(pos) instanceof BarrelBlockEntity restored
                        &&restored!=old&&restored.isEmpty()&&restored.getCustomName()==null
                        &&drops.stream().filter(e->e.getItem().is(Items.GOLD_INGOT)).mapToInt(e->e.getItem().getCount()).sum()==5,
                        "The existing engineer consumes that exact surviving barrel once; the replacement is empty and actual lost contents remain native drops");
                var paid=accounts(f);f.advance();h.assertTrue(accounts(f).equals(paid)&&job.restored()==1,
                        "Completed storage recovery cannot replay its material, fee or wage");
            }finally{drops.forEach(net.minecraft.world.entity.Entity::discard);}
        }h.succeed();
    }

    @GameTest(template="empty",batch="huntersgates_storage_recovery",timeoutTicks=240)
    public static void lostPublicLockerNeverClaimsPrivateUnmarkedOrForeignBarrels(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.STORAGE_RECOVERY_TEMPLATE_POLICY)){
            var pos=MunicipalRepairSupply.locker(f.source);var job=damage(f,pos);var before=accounts(f);
            var privateDrop=new net.minecraft.world.entity.item.ItemEntity(f.level,pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,new ItemStack(Items.BARREL));
            h.assertTrue(f.level.addFreshEntity(privateDrop),"The negative control contains a real but unmarked private barrel");
            try{
                f.at(f.source,pos);f.advance();
                h.assertTrue(!job.complete()&&job.cursor()==0&&privateDrop.getItem().getCount()==1&&accounts(f).equals(before),
                        "A nearby plain private item cannot authorize public recovery or any payment");
                // Declared malformed authority only: never native acceptance.
                privateDrop.setTarget(f.source.identity());var marker=new net.minecraft.nbt.CompoundTag();marker.putInt("schema",1);
                marker.putString("facility",f.source.id());marker.putString("infrastructure","0".repeat(64));
                privateDrop.getPersistentData().put("huntersgates_municipal_storage_drop",marker);
                f.advance();h.assertTrue(!job.complete()&&privateDrop.getItem().getCount()==1&&f.level.getBlockEntity(pos)==null&&accounts(f).equals(before),
                        "A foreign original-plan marker cannot supply a replacement, duplicate a lost inventory or spend money");
            }finally{privateDrop.discard();}
        }h.succeed();
    }

    @GameTest(template="empty",batch="huntersgates_storage_recovery",timeoutTicks=240)
    public static void lostPublicLockerRetainsOriginalNativeSalvageIdentityAcrossCheckpoint(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.STORAGE_RECOVERY_TEMPLATE_POLICY)){
            var pos=MunicipalRepairSupply.locker(f.source);author(f,pos.below());
            CityReconstruction.observe(f.level,List.of(pos));var job=pending(f,pos);var before=accounts(f);
            h.assertTrue(f.level.destroyBlock(pos,true),"Native destruction supplies the original salvage input");
            var drops=new java.util.ArrayList<>(storageDrops(f));
            try{
                var original=drops.stream().filter(e->e.getItem().is(Items.BARREL)).findFirst().orElseThrow();
                var id=original.getUUID();var tag=new net.minecraft.nbt.CompoundTag();
                h.assertTrue(original.save(tag),"The original native ItemEntity serializes its exact identity, target and authority");
                original.discard();
                var loaded=net.minecraft.world.entity.EntityType.loadEntityRecursive(tag,f.level,e->e);
                h.assertTrue(loaded instanceof net.minecraft.world.entity.item.ItemEntity&&loaded.getUUID().equals(id)
                        &&f.level.addFreshEntity(loaded),"Only the original serialized native salvage returns to this declared checkpoint component");
                drops.add((net.minecraft.world.entity.item.ItemEntity)loaded);f.origin=null;job=f.checkpoint(job);
                f.at(f.source,pos);f.advance();assertPaidOnce(h,f,job,before,1);
                h.assertTrue(loaded.isRemoved()&&f.level.getBlockEntity(pos) instanceof BarrelBlockEntity restored&&restored.isEmpty(),
                        "The retained original salvage and repair complete once after native NBT and Society decoding; no new source inventory is seeded");
            }finally{drops.forEach(net.minecraft.world.entity.Entity::discard);}
        }h.succeed();
    }

    private static List<net.minecraft.world.entity.item.ItemEntity> storageDrops(NativeSocietyMunicipalWaterReturnGameTests.Fixture f){
        return f.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new net.minecraft.world.phys.AABB(MunicipalRepairSupply.locker(f.source)).inflate(4));
    }

    @GameTest(template="empty",batch="huntersgates_workshop_autonomy",timeoutTicks=240)
    public static void autonomousTerminalIntakeBuysOnlyCurrentNativeIngredientsOnce(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_AUTONOMY_TEMPLATE_POLICY);var seller=TestHunters.unawakened(h)){
            var terminal=f.source.terminal();var job=damage(f,terminal);
            var before=accounts(f);long wallet=PlayerGuildFunds.balance(seller.player);
            seller.player.setShiftKeyDown(true);seller.player.setPos(Vec3.atBottomCenterOf(MunicipalRepairSupply.locker(f.source).north(2)));
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.DIAMOND));
            h.assertTrue(!MunicipalSupplyIntake.recoverTerminalStock(seller.player,f.source.id()).ok()&&accounts(f).equals(before),
                    "A lost terminal cannot authorize unrelated stock");
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.OAK_LOG,2));
            h.assertTrue(MunicipalSupplyIntake.recoverTerminalStock(seller.player,f.source.id()).ok()
                    &&seller.player.getMainHandItem().getCount()==1&&count(f.origin,Items.OAK_LOG)==1
                    &&!MunicipalSupplyIntake.recoverTerminalStock(seller.player,f.source.id()).ok(),
                    "Exactly one actual prerequisite log is bought for the current terminal, without buying it twice");
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.BOOKSHELF,2));
            h.assertTrue(MunicipalSupplyIntake.recoverTerminalStock(seller.player,f.source.id()).ok()
                    &&seller.player.getMainHandItem().getCount()==1&&count(f.origin,Items.BOOKSHELF)==1
                    &&!MunicipalSupplyIntake.recoverTerminalStock(seller.player,f.source.id()).ok()
                    &&PlayerGuildFunds.balance(seller.player)==wallet+8&&f.state.publicBalance(0)==before.treasury()-8,
                    "The original treasury and native wallet settle one needed bookshelf and log, with exact live stock preventing repeat purchases");
            var bought=accounts(f);f.at(f.source,bench(f.source));f.advance();f.advance();f.advance();
            h.assertTrue(count(f.origin,Items.LECTERN)==1&&accounts(f).equals(bought),"Paid original ingredients craft the real replacement without another purchase or fee");
            f.at(f.source,terminal);f.advance();assertPaidOnce(h,f,job,bought,1);
            h.assertTrue(f.state.totalGold()+PlayerGuildFunds.balance(seller.player)==before.total()+wallet
                    &&!MunicipalSupplyIntake.recoverTerminalStock(seller.player,f.source.id()).ok(),
                    "Completed terminal recovery conserves all original money and closes its emergency material intake");
        }h.succeed();
    }

    @GameTest(template="empty",batch="huntersgates_workshop_autonomy",timeoutTicks=240)
    public static void autonomousBenchCraftsNativePrerequisiteAndKeepsRepairCustodyAcrossSave(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_AUTONOMY_TEMPLATE_POLICY)){
            var bench=bench(f.source);var job=damage(f,bench);var before=accounts(f);
            var modified=new ItemStack(Items.OAK_LOG);modified.set(DataComponents.CUSTOM_NAME,Component.literal("Held private timber"));
            f.origin.setItem(0,modified);f.at(f.source,bench);f.advance();
            h.assertTrue(!job.complete()&&ItemStack.matches(modified,f.origin.getItem(0))&&accounts(f).equals(before),
                    "Named timber cannot satisfy the public native recipe");
            f.origin.setItem(0,new ItemStack(Items.OAK_LOG));
            f.at(f.source,MunicipalRepairSupply.locker(f.source));f.advance();
            h.assertTrue(count(f.origin,Items.OAK_LOG)==1&&count(f.origin,Items.OAK_PLANKS)==0&&accounts(f).equals(before),
                    "A saved assignment does not craft without actual attendance at its native work point");
            f.at(f.source,bench);f.advance();
            h.assertTrue(count(f.origin,Items.OAK_LOG)==0&&count(f.origin,Items.OAK_PLANKS)==4
                    &&count(f.origin,Items.CRAFTING_TABLE)==0&&!job.complete()&&job.cursor()==0&&accounts(f).equals(before),
                    "One original log becomes the full registered native plank output without a wage, fee or repair credit");
            job=f.checkpoint(job);f.advance();
            h.assertTrue(count(f.origin,Items.OAK_PLANKS)==0&&count(f.origin,Items.CRAFTING_TABLE)==1
                    &&job.cursor()==0&&accounts(f).equals(before),"The saved original repair crafts one bench from four actual planks using the native 2x2 recipe");
            f.advance();assertPaidOnce(h,f,job,before,1);
            h.assertTrue(f.level.getBlockState(bench).is(Blocks.CRAFTING_TABLE)&&count(f.origin,Items.CRAFTING_TABLE)==0
                    &&f.origin.getItem(4).is(Items.GOLD_INGOT)&&f.origin.getItem(4).getCount()==5,
                    "The existing owner consumes that one crafted bench and preserves unrelated stock");
            var paid=accounts(f);job=f.checkpoint(job);f.advance();
            h.assertTrue(job.complete()&&accounts(f).equals(paid)&&count(f.origin,Items.OAK_PLANKS)==0,
                    "Reopening cannot replay a prerequisite batch, repair material or payment");
        }h.succeed();
    }

    @GameTest(template="empty",batch="huntersgates_workshop_autonomy",timeoutTicks=240)
    public static void autonomousTerminalCraftsExactNativeInputsAndReturnsNoDestroyedBook(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_AUTONOMY_TEMPLATE_POLICY)){
            var terminal=f.source.terminal();var old=(LecternBlockEntity)f.level.getBlockEntity(terminal);
            old.setBook(new ItemStack(Items.WRITABLE_BOOK));
            f.level.setBlock(terminal,f.level.getBlockState(terminal).setValue(LecternBlock.HAS_BOOK,true),18);
            var job=damage(f,terminal);var before=accounts(f);
            f.origin.setItem(0,new ItemStack(Items.OAK_LOG));
            var named=new ItemStack(Items.BOOKSHELF);named.set(DataComponents.CUSTOM_NAME,Component.literal("Private shelf"));
            f.origin.setItem(1,named);f.at(f.source,bench(f.source));f.advance();
            h.assertTrue(count(f.origin,Items.OAK_LOG)==1&&ItemStack.matches(named,f.origin.getItem(1))&&accounts(f).equals(before),
                    "A missing plain bookshelf prevents speculative plank production for a terminal");
            f.origin.setItem(1,new ItemStack(Items.BOOKSHELF));
            f.advance();job=f.checkpoint(job);f.advance();f.advance();
            h.assertTrue(!job.complete()&&job.cursor()==0&&count(f.origin,Items.LECTERN)==1
                    &&count(f.origin,Items.OAK_LOG)==0&&count(f.origin,Items.BOOKSHELF)==0
                    &&count(f.origin,Items.OAK_PLANKS)==1&&count(f.origin,Items.OAK_SLAB)==2&&accounts(f).equals(before),
                    "The original bench makes complete native plank and slab batches, consumes four slabs and one bookshelf, and retains every surplus item: lectern="+count(f.origin,Items.LECTERN)+" logs="+count(f.origin,Items.OAK_LOG)+" shelves="+count(f.origin,Items.BOOKSHELF)+" planks="+count(f.origin,Items.OAK_PLANKS)+" slabs="+count(f.origin,Items.OAK_SLAB)+" job="+job.cursor()+"/"+job.complete()+" money="+accounts(f)+" expected="+before);
            f.at(f.source,terminal);f.advance();assertPaidOnce(h,f,job,before,1);
            h.assertTrue(count(f.origin,Items.LECTERN)==0&&f.level.getBlockEntity(terminal) instanceof LecternBlockEntity restored
                    &&restored!=old&&restored.getBook().isEmpty(),"The actual replacement terminal is empty and never replays its destroyed book");
            var paid=accounts(f);f.advance();
            h.assertTrue(accounts(f).equals(paid)&&count(f.origin,Items.OAK_PLANKS)==1&&count(f.origin,Items.OAK_SLAB)==2,
                    "Completed reconstruction cannot repeat crafting or consume retained native surplus");
        }h.succeed();
    }

    @GameTest(template="empty",batch="huntersgates_workshop_autonomy",timeoutTicks=240)
    public static void autonomousFurnaceConsumesEightRealStoneAndCannotCraftAtMissingBench(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_AUTONOMY_TEMPLATE_POLICY)){
            var furnace=MunicipalOreYard.furnace(f.source);var job=damage(f,furnace);var before=accounts(f);
            f.origin.setItem(0,new ItemStack(Items.COBBLESTONE,8));var bench=bench(f.source);
            var original=f.level.getBlockState(bench);f.level.setBlock(bench,Blocks.AIR.defaultBlockState(),18);
            f.at(f.source,bench);f.advance();
            h.assertTrue(count(f.origin,Items.COBBLESTONE)==8&&count(f.origin,Items.FURNACE)==0&&accounts(f).equals(before),
                    "A 3x3 native recipe cannot operate while its actual bench is missing");
            f.level.setBlock(bench,original,18);f.advance();
            h.assertTrue(count(f.origin,Items.COBBLESTONE)==0&&count(f.origin,Items.FURNACE)==1&&!job.complete()&&accounts(f).equals(before),
                    "Eight original cobblestone become one registered furnace with no substitute recipe or money mutation");
            f.at(f.source,furnace);f.advance();assertPaidOnce(h,f,job,before,1);
            h.assertTrue(f.level.getBlockEntity(furnace) instanceof FurnaceBlockEntity restored&&restored.isEmpty()
                    &&count(f.origin,Items.FURNACE)==0,"Original reconstruction installs the crafted furnace with empty native custody");
        }h.succeed();
    }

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

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void destroyedOriginalTerminalCanBeRebuiltThroughOneRestrictedNativeSale(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY);var seller=TestHunters.unawakened(h)){
            var terminal=f.source.terminal();var locker=MunicipalRepairSupply.locker(f.source);
            var expected=f.level.getBlockState(terminal);
            h.assertTrue(expected.is(Blocks.LECTERN)&&f.level.getBlockEntity(terminal) instanceof LecternBlockEntity,
                    "The real authored original terminal has a native lectern owner");
            seller.player.setPos(Vec3.atBottomCenterOf(locker.north(2)));
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.LECTERN,2));
            seller.player.setShiftKeyDown(true);
            var before=accounts(f);long wallet=PlayerGuildFunds.balance(seller.player);
            h.assertTrue(!MunicipalSupplyIntake.recoverTerminalStock(seller.player,f.source.id()).ok()
                    &&accounts(f).equals(before)&&count(f.origin,Items.LECTERN)==0,
                    "An intact terminal cannot authorize emergency stock");
            var original=(LecternBlockEntity)f.level.getBlockEntity(terminal);
            original.setBook(new ItemStack(Items.WRITABLE_BOOK));
            f.level.setBlock(terminal,expected.setValue(LecternBlock.HAS_BOOK,true),18);
            h.assertTrue(!original.getBook().isEmpty(),"The original native terminal actually holds a book before damage");
            var job=damage(f,terminal);
            h.assertTrue(job.blocks().size()==1&&job.blocks().getFirst().block().equals("minecraft:lectern")
                    &&f.level.getBlockState(terminal).isAir()&&f.level.getBlockEntity(terminal)==null,
                    "The original block record survives, not its native book inventory");
            seller.player.setShiftKeyDown(false);
            h.assertTrue(!MunicipalSupplyIntake.recoverTerminalStock(seller.player,f.source.id()).ok()
                    &&!MunicipalSupplyIntake.quote(seller.player,f.source.id()).available(),
                    "A lost terminal cannot authorize ordinary intake or an unrequested emergency sale");
            seller.player.setShiftKeyDown(true);
            seller.player.setPos(Vec3.atBottomCenterOf(locker.offset(100,0,0)));
            h.assertTrue(!MunicipalSupplyIntake.recoverTerminalStock(seller.player,f.source.id()).ok(),"Remote recovery sale is denied");
            seller.player.setPos(Vec3.atBottomCenterOf(locker.north(2)));
            var modified=new ItemStack(Items.LECTERN);modified.set(DataComponents.CUSTOM_NAME,Component.literal("Declared modified terminal"));
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,modified);
            h.assertTrue(!MunicipalSupplyIntake.recoverTerminalStock(seller.player,f.source.id()).ok()
                    &&accounts(f).equals(before)&&PlayerGuildFunds.balance(seller.player)==wallet,
                    "Modified replacement stock is denied without paying or consuming it");
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.LECTERN,2));
            var recovered=MunicipalSupplyIntake.recoverTerminalStock(seller.player,f.source.id());
            h.assertTrue(recovered.ok()
                    &&seller.player.getMainHandItem().getCount()==1&&count(f.origin,Items.LECTERN)==1
                    &&f.state.publicBalance(0)==before.treasury()-12&&PlayerGuildFunds.balance(seller.player)==wallet+12,
                    "The surviving original stock owner buys exactly one plain replacement at the existing development intake price: "+recovered+" held="+seller.player.getMainHandItem().getCount()+" stored="+count(f.origin,Items.LECTERN)+" money="+accounts(f)+" wallet="+PlayerGuildFunds.balance(seller.player)+" previous="+wallet);
            h.assertTrue(!MunicipalSupplyIntake.recoverTerminalStock(seller.player,f.source.id()).ok()
                    &&count(f.origin,Items.LECTERN)==1,"Retained stock prevents repeating the emergency purchase");
            f.at(f.source,terminal);f.advance();var after=accounts(f);
            h.assertTrue(job.complete()&&job.restored()==1&&job.repairCargo()==null&&count(f.origin,Items.LECTERN)==0
                    &&f.level.getBlockState(terminal).equals(expected)
                    &&f.level.getBlockEntity(terminal) instanceof LecternBlockEntity restored
                    &&restored!=original&&restored.getBook().isEmpty()
                    &&after.treasury()==before.treasury()-13&&after.cash()+after.wages()==before.cash()+before.wages()+1
                    &&after.sales()==before.sales()&&after.wages()==before.wages()+45
                    &&after.workerGold()==before.workerGold()+45
                    &&after.total()+PlayerGuildFunds.balance(seller.player)==before.total()+wallet,
                    "The original engineer consumes one actual lectern and restores an empty terminal, settling the existing fee and wage once without book or cash duplication");
            f.advance();h.assertTrue(accounts(f).equals(after)&&!MunicipalSupplyIntake.recoverTerminalStock(seller.player,f.source.id()).ok(),
                    "A completed terminal repair cannot replay the sale, replacement or payment");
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
        // An exterior terminal also inspects native neighbor shapes. This
        // component explicitly loads that scene; production never requests it.
        for(int x=Math.floorDiv(position.getX()-2,16);x<=Math.floorDiv(position.getX()+2,16);x++)
            for(int z=Math.floorDiv(position.getZ()-2,16);z<=Math.floorDiv(position.getZ()+2,16);z++)f.level.getChunk(x,z);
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
