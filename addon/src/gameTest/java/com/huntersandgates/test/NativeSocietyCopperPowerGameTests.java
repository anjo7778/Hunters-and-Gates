package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Explicit native material-state components. The fixture supplies the original
 * feeds and meter cells; these tests do not accelerate or claim natural aging,
 * manufacture replacement stock, or qualify a walked construction journey. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyCopperPowerGameTests {
    private static final String BATCH="huntersgates_municipal_copper_power";
    private NativeSocietyCopperPowerGameTests(){}

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    public static void intactCopperSurfacesKeepOriginalFeedAndMeterCapacityWithoutRewritingBlocks(GameTestHelper h)throws Exception{
        try(var f=new NativeSocietyCityLifeGameTests.Fixture(h,true,true,FacilityKind.GOVERNMENT,FacilityKind.SUPERMARKET,FacilityKind.RESTAURANT);
                var customer=TestHunters.unawakened(h)){
            var level=f.level;var server=level.getServer();var plan=InfrastructureServer.planFor(level).orElseThrow();
            var source=plan.powerFacilities().stream().filter(x->x.kind()==FacilityKind.GOVERNMENT).findFirst().orElseThrow();
            authorCells(h,level,plan);
            customer.state().golds=1_000;customer.player.setPos(Vec3.atCenterOf(f.shop.entrance()));
            long money=f.state.totalGold()+PlayerGuildFunds.balance(customer.player),wallet=PlayerGuildFunds.balance(customer.player);
            int bread=f.state.business(f.shop.id()).stock().get(CityLifeState.Good.BREAD);
            var copper=plan.powerFacilities().stream().flatMap(x->MunicipalPowerFixtures.cells(x).stream())
                    .filter(cell->cell.block()==Blocks.COPPER_BLOCK).toList();
            h.assertTrue(copper.size()==6,"The fixture declares three original source conductors and three original consumer meters");
            for(Block variant:variants()){
                for(var cell:copper)level.setBlock(cell.position(),variant.defaultBlockState(),18);
                var reading=MunicipalPowerService.reading(server,f.shop.id());
                h.assertTrue(reading.available()&&reading.capacity()==6&&reading.allocated()==5
                        &&f.state.municipalPowerObservation(source.id())==7,
                        "Each actual full-copper surface preserves all three original feeds and the same bounded consumer allocation");
                for(var consumer:plan.powerFacilities())if(MunicipalPowerFixtures.consumer(consumer.kind()))
                    h.assertTrue(MunicipalPowerService.reading(server,consumer.id()).available()
                            &&f.state.municipalPowerObservation(consumer.id())==1,
                            "The same full-copper material rule applies to original native consumer meters");
                for(var cell:copper)h.assertTrue(level.getBlockState(cell.position()).equals(variant.defaultBlockState()),
                        "Reading capacity never resets oxidation, removes wax or replaces the actual native block");
                h.assertTrue(f.state.totalGold()+PlayerGuildFunds.balance(customer.player)==money
                        &&PlayerGuildFunds.balance(customer.player)==wallet
                        &&f.state.business(f.shop.id()).stock().get(CityLifeState.Good.BREAD)==bread,
                        "Utility observations alone cannot move money or retail stock");
            }
            h.assertTrue(CityLifeService.buyGoods(customer.player,f.shop.id(),"bread",1).ok()
                    &&PlayerGuildFunds.balance(customer.player)==wallet-4
                    &&f.state.business(f.shop.id()).stock().get(CityLifeState.Good.BREAD)==bread-1
                    &&f.state.totalGold()+PlayerGuildFunds.balance(customer.player)==money,
                    "Actual ordinary retail still transfers one existing bread item and its exact four-gold price with aged or waxed conductors");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    public static void missingOrForeignCopperShapesAndOtherFeedMaterialsStillDenyService(GameTestHelper h)throws Exception{
        try(var f=new NativeSocietyCityLifeGameTests.Fixture(h,true,true,FacilityKind.GOVERNMENT,FacilityKind.SUPERMARKET,FacilityKind.RESTAURANT);
                var customer=TestHunters.unawakened(h)){
            var level=f.level;var server=level.getServer();var plan=InfrastructureServer.planFor(level).orElseThrow();
            var source=plan.powerFacilities().stream().filter(x->x.kind()==FacilityKind.GOVERNMENT).findFirst().orElseThrow();
            authorCells(h,level,plan);
            customer.state().golds=1_000;customer.player.setPos(Vec3.atCenterOf(f.shop.entrance()));
            long money=f.state.totalGold()+PlayerGuildFunds.balance(customer.player),wallet=PlayerGuildFunds.balance(customer.player);
            int bread=f.state.business(f.shop.id()).stock().get(CityLifeState.Good.BREAD);
            var feeds=MunicipalPowerFixtures.cells(source).stream().filter(cell->cell.block()==Blocks.COPPER_BLOCK&&cell.bit()<2).toList();
            for(Block foreign:List.of(Blocks.AIR,Blocks.CUT_COPPER,Blocks.EXPOSED_CUT_COPPER,Blocks.WAXED_CUT_COPPER,
                    Blocks.CUT_COPPER_SLAB,Blocks.COPPER_GRATE,Blocks.COPPER_BULB,Blocks.IRON_BLOCK)){
                for(var cell:feeds)level.setBlock(cell.position(),foreign.defaultBlockState(),18);
                var reading=MunicipalPowerService.reading(server,f.shop.id());
                h.assertTrue(!reading.available()&&reading.capacity()==2&&reading.allocated()==2
                        &&f.state.municipalPowerObservation(source.id())==4,
                        "Missing original copper or another shape/metal cannot supply two lost feeds or oversubscribe the one remaining feed");
                h.assertTrue(!CityLifeService.buyGoods(customer.player,f.shop.id(),"bread",1).ok()
                        &&PlayerGuildFunds.balance(customer.player)==wallet
                        &&f.state.business(f.shop.id()).stock().get(CityLifeState.Good.BREAD)==bread
                        &&f.state.totalGold()+PlayerGuildFunds.balance(customer.player)==money,
                        "A real capacity denial retains actual player funds and shop inventory");
                for(var cell:feeds)h.assertTrue(level.getBlockState(cell.position()).is(foreign),
                        "Denied utility admission never overwrites a missing or foreign feed cell");
            }
            authorCells(h,level,plan);
            var redstone=MunicipalPowerFixtures.cells(source).stream().filter(cell->cell.block()==Blocks.REDSTONE_BLOCK).toList();
            for(var cell:redstone)level.setBlock(cell.position(),Blocks.EXPOSED_COPPER.defaultBlockState(),18);
            h.assertTrue(MunicipalPowerService.reading(server,f.shop.id()).capacity()==0,
                    "Full aged copper still cannot replace the separate original redstone source material");
            authorCells(h,level,plan);
            var iron=MunicipalPowerFixtures.cells(f.shop).stream().filter(cell->cell.block()==Blocks.IRON_BLOCK).findFirst().orElseThrow();
            level.setBlock(iron.position(),Blocks.WAXED_OXIDIZED_COPPER.defaultBlockState(),18);
            h.assertTrue(!MunicipalPowerService.reading(server,f.shop.id()).available()
                    &&f.state.municipalPowerObservation(f.shop.id())==0,
                    "Aged or waxed copper cannot replace the original iron meter component");
            h.assertTrue(f.state.totalGold()+PlayerGuildFunds.balance(customer.player)==money
                    &&PlayerGuildFunds.balance(customer.player)==wallet
                    &&f.state.business(f.shop.id()).stock().get(CityLifeState.Good.BREAD)==bread,
                    "All denied material substitutions leave the original accounts and stock unchanged");
        }h.succeed();
    }

    private static List<Block> variants(){return List.of(Blocks.COPPER_BLOCK,Blocks.EXPOSED_COPPER,Blocks.WEATHERED_COPPER,
            Blocks.OXIDIZED_COPPER,Blocks.WAXED_COPPER_BLOCK,Blocks.WAXED_EXPOSED_COPPER,
            Blocks.WAXED_WEATHERED_COPPER,Blocks.WAXED_OXIDIZED_COPPER);}
    private static void authorCells(GameTestHelper h,net.minecraft.server.level.ServerLevel level,InfrastructurePlan plan){
        for(var facility:plan.powerFacilities())for(var cell:MunicipalPowerFixtures.cells(facility)){
            var p=cell.position();var expected=ModernFacilityTemplates.block(facility,p.getX(),p.getY(),p.getZ());
            h.assertTrue(expected!=null&&expected.is(cell.block()),"Fixture inputs remain the original authored feed or meter cells");
            level.setBlock(p,expected,18);
        }
    }
}
