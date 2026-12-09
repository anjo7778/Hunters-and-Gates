package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Authored finite endpoint controls only. Native ticking/walking and output
 * belong to the separate original-style material timing journeys. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeMunicipalMaterialIntakeGameTests {
    private NativeMunicipalMaterialIntakeGameTests(){}
    @GameTest(template="empty",batch="huntersgates_material_intake",timeoutTicks=240)
    public static void currentQuartzWorkBuysOnlyOneActualRawBlockFromNativeWalletOwner(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.MATERIAL_PROCESSING_TEMPLATE_POLICY);var seller=TestHunters.unawakened(h)){
            damage(f);
            seller.player.setPos(Vec3.atBottomCenterOf(f.source.terminal()));
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.QUARTZ_BLOCK,2));
            long wallet=PlayerGuildFunds.balance(seller.player),publicMoney=f.state.publicBalance(0);
            var quote=MunicipalSupplyIntake.quote(seller.player,f.source.id());
            h.assertTrue(quote.available()&&quote.item().equals("minecraft:quartz_block")&&quote.count()==1&&quote.total()==2,
                    "One actual missing original quartz work block authorizes exactly one finite raw input");
            h.assertTrue(MunicipalSupplyIntake.sell(seller.player,f.source.id(),quote.item(),quote.count(),quote.total()).ok()
                    &&seller.player.getMainHandItem().getCount()==1&&count(f,Items.QUARTZ_BLOCK)==1
                    &&PlayerGuildFunds.balance(seller.player)==wallet+2&&f.state.publicBalance(0)==publicMoney-2,
                    "Native held stock, original municipal funds and the seller's native wallet settle the one real input");
            h.assertTrue(!MunicipalSupplyIntake.quote(seller.player,f.source.id()).available()
                    &&!MunicipalSupplyIntake.sell(seller.player,f.source.id(),quote.item(),quote.count(),quote.total()).ok()
                    &&PlayerGuildFunds.balance(seller.player)==wallet+2&&f.state.publicBalance(0)==publicMoney-2,
                    "Standing actual stock prevents a repeated purchase or payment");
        }h.succeed();
    }
    @GameTest(template="empty",batch="huntersgates_material_intake_legacy",timeoutTicks=240)
    public static void previousWorkshopPolicyDoesNotAcquireMaterialProcessingOnLoad(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.STORAGE_RECOVERY_TEMPLATE_POLICY);var seller=TestHunters.unawakened(h)){
            damage(f);seller.player.setPos(Vec3.atBottomCenterOf(f.source.terminal()));
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.QUARTZ_BLOCK,2));
            long wallet=PlayerGuildFunds.balance(seller.player),publicMoney=f.state.publicBalance(0);
            h.assertTrue(!f.source.municipalMaterialProcessing()&&!MunicipalSupplyIntake.quote(seller.player,f.source.id()).available()
                    &&count(f,Items.QUARTZ_BLOCK)==0&&seller.player.getMainHandItem().getCount()==2
                    &&PlayerGuildFunds.balance(seller.player)==wallet&&f.state.publicBalance(0)==publicMoney,
                    "Saved v7 keeps its exact authority and cannot buy a newly introduced raw material");
        }h.succeed();
    }
    @GameTest(template="empty",batch="huntersgates_material_intake_cooking",timeoutTicks=240)
    public static void originalRawBlockAlreadyInNativeFurnacePreventsDuplicateProcurement(GameTestHelper h)throws Exception{
        try(var f=fixture(h,InfrastructurePlan.MATERIAL_PROCESSING_TEMPLATE_POLICY);var seller=TestHunters.unawakened(h)){
            damage(f);var furnace=(FurnaceBlockEntity)f.level.getBlockEntity(MunicipalOreYard.furnace(f.source));
            // Explicit finite existing inventory, not a cooking/arrival claim.
            furnace.setItem(0,new ItemStack(Items.QUARTZ_BLOCK));
            seller.player.setPos(Vec3.atBottomCenterOf(f.source.terminal()));
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.QUARTZ_BLOCK,2));
            h.assertTrue(!MunicipalSupplyIntake.quote(seller.player,f.source.id()).available()
                    &&furnace.getItem(0).getCount()==1&&seller.player.getMainHandItem().getCount()==2&&count(f,Items.QUARTZ_BLOCK)==0,
                    "An actual matching input already cooking belongs to the current demand and cannot authorize another raw purchase");
        }h.succeed();
    }
    private static NativeSocietyMunicipalWaterReturnGameTests.Fixture fixture(GameTestHelper h,String policy)throws Exception{
        var f=new NativeSocietyMunicipalWaterReturnGameTests.Fixture(h,policy);
        try{
            for(var position:List.of(f.source.terminal(),MunicipalOreYard.furnace(f.source)))
                f.level.setBlock(position,ModernFacilityTemplates.block(f.source,position.getX(),position.getY(),position.getZ()),18);
            return f;
        }catch(Exception|Error failure){f.close();throw failure;}
    }
    private static void damage(NativeSocietyMunicipalWaterReturnGameTests.Fixture f){
        var at=new BlockPos(f.civic.footprint().minX()+7,f.civic.groundY(),f.civic.footprint().minZ()+7);
        var original=ModernFacilityTemplates.block(f.civic,at.getX(),at.getY(),at.getZ());
        f.h.assertTrue(original!=null&&original.is(Blocks.SMOOTH_QUARTZ),"The input demand refers to an original native authored quartz floor");
        f.level.setBlock(at,original,18);CityReconstruction.observe(f.level,List.of(at));f.level.setBlock(at,Blocks.AIR.defaultBlockState(),18);
        f.h.assertTrue(f.state.repairs().stream().anyMatch(j->j.facility().equals(f.civic.id())&&!j.complete()),"Original pre-damage observation retained the funded pending public repair");
    }
    private static int count(NativeSocietyMunicipalWaterReturnGameTests.Fixture f,net.minecraft.world.item.Item item){
        int count=0;for(int i=0;i<f.origin.getContainerSize();i++)if(f.origin.getItem(i).is(item))count+=f.origin.getItem(i).getCount();return count;
    }
}
