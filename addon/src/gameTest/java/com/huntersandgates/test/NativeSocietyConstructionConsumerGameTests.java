package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.transport.service.*;
import com.huntersandgates.transport.service.TransportState.*;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exact native stock/intake and existing freight ledger components. The
 * declared paid prefix and registered fixture service are explicit inputs;
 * this holder makes no generated-world or native vehicle journey claim. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyConstructionConsumerGameTests {
    private NativeSocietyConstructionConsumerGameTests(){}
    private static void whiteDemand(GameTestHelper h,NativeSocietyMultiCityDevelopmentGameTests.Fixture f)throws Exception{
        f.fundRetailDemand(h,0);CityDevelopment.advance(f.level,f.state,3);
        var target=f.site(0,FacilityKind.SHOP);var project=f.state.development(target.id());
        h.assertTrue(project!=null,"Original funded project exists before any construction input demand");
        var steps=DevelopmentBlueprint.steps(target);var stock=f.stock(0);var company=f.state.business(project.supplier());
        long money=f.state.totalGold();int index=0;
        for(;index<steps.size()&&steps.get(index).item()!=Items.WHITE_CONCRETE;index++){
            var step=steps.get(index);stock.setItem(0,new ItemStack(step.item()));
            h.assertTrue(stock.removeItem(0,1).getCount()==1&&InfrastructureGeneration.placeDevelopmentStep(f.level,target,step),
                    "Explicit finite fixture prefix consumes one native item for each installed original unit");
            NativeSocietyMultiCityDevelopmentGameTests.field(project,"cursor",index+1);
            NativeSocietyMultiCityDevelopmentGameTests.field(project,"escrow",project.escrow()-1);
            NativeSocietyMultiCityDevelopmentGameTests.field(company,"cash",company.cash()+1);
        }
        h.assertTrue(index<steps.size()&&stock.isEmpty()&&f.state.totalGold()==money,
                "Current original white-concrete work remains unpaid and its finite supplier has no sand or concrete");
    }
    private static int sand(BarrelBlockEntity stock){int count=0;for(int i=0;i<stock.getContainerSize();i++)if(stock.getItem(i).is(Items.SAND))count+=stock.getItem(i).getCount();return count;}

    @GameTest(template="empty",batch="huntersgates_construction_consumers",timeoutTicks=400)
    public static void actualRecipeShortageBuysOnlyItsFiniteInputAndRejectsStaleQuotes(GameTestHelper h)throws Exception{
        try(var f=new NativeSocietyMultiCityDevelopmentGameTests.Fixture(h,true);var seller=TestHunters.unawakened(h)){
            var source=f.site(0,FacilityKind.WORKSHOP);seller.player.setPos(Vec3.atBottomCenterOf(source.terminal().north(2)));
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.SAND,64));
            h.assertTrue(CityConstructionSupply.requests(f.level.getServer(),source.id()).isEmpty()
                    &&!MunicipalSupplyIntake.quote(seller.player,source.id()).available(),"No funded work means no speculative raw-input purchase");
            whiteDemand(h,f);
            var requests=CityConstructionSupply.requests(f.level.getServer(),source.id());
            var wanted=requests.stream().filter(r->r.item().equals("minecraft:sand")).findFirst().orElse(null);
            h.assertTrue(wanted!=null&&wanted.count()==4&&wanted.maximumUnitPrice()==1&&requests.size()<=16,
                    "The bounded consumer exposes four real recipe sand inputs before later finished-building offers: "+requests);
            long wallet=PlayerGuildFunds.balance(seller.player),joined=f.state.totalGold()+wallet;
            var quote=MunicipalSupplyIntake.quote(seller.player,source.id());
            h.assertTrue(quote.available()&&quote.count()==4&&quote.total()==4,"Exact current recipe shortage produces one four-sand native quote");
            h.assertTrue(MunicipalSupplyIntake.sell(seller.player,source.id(),quote.item(),quote.count(),quote.total()).ok()
                    &&seller.player.getMainHandItem().getCount()==60&&sand(f.stock(0))==4&&sand(f.stock(1))==0,
                    "Only four actual held inputs move into this supplier; surplus and the other city's stock remain intact");
            h.assertTrue(!MunicipalSupplyIntake.sell(seller.player,source.id(),quote.item(),quote.count(),quote.total()).ok()
                    &&CityConstructionSupply.requests(f.level.getServer(),source.id()).stream().noneMatch(r->r.item().equals("minecraft:sand"))
                    &&f.state.totalGold()+PlayerGuildFunds.balance(seller.player)==joined
                    &&PlayerGuildFunds.balance(seller.player)==wallet+4,"Existing funds and real stock settle once and retire the consumed shortage");
            h.assertTrue(CityLifeCodec.decode(CityLifeCodec.encode(f.state)).totalGold()==f.state.totalGold(),"Actual external purchase remains conserved across strict save reload");
        }h.succeed();
    }

    @GameTest(template="empty",batch="huntersgates_construction_consumers",timeoutTicks=400)
    public static void existingPublicFreightCarriesOneExactRawInputParcelAndCannotUnloadEarly(GameTestHelper h)throws Exception{
        try(var f=new NativeSocietyMultiCityDevelopmentGameTests.Fixture(h,true)){
            whiteDemand(h,f);var server=f.level.getServer();var source=f.site(0,FacilityKind.WORKSHOP);var civic=f.site(0,FacilityKind.GOVERNMENT);
            var donor=(BarrelBlockEntity)f.level.getBlockEntity(MunicipalRepairSupply.locker(civic));
            h.assertTrue(donor!=null&&donor.isEmpty(),"Declared original public donor starts with an empty native reserve");
            donor.setItem(0,new ItemStack(Items.SAND,9));var transport=SocietyServices.state(server).transport();
            transport.register(new Route("fixture/construction_raw_input",civic.id(),source.id(),Mode.FREIGHT_ROAD,0,48,3,1,1,
                    ServiceStatus.READY,"explicit_existing_freight_service",List.of()));
            long funds=f.state.publicBalance(0);CityFreightService.advance(server,f.state,4,8);
            h.assertTrue(f.state.parcels().size()==1,"One actual raw-input shortage books one original public parcel");
            var parcel=f.state.parcels().iterator().next();var trip=transport.trip(parcel.trip());
            h.assertTrue(parcel.municipalPublicSupply()&&trip.paid()==3&&donor.getItem(0).getCount()==5&&sand(f.stock(0))==0
                    &&f.state.publicBalance(0)==funds-3,"Four native sand units and the original three-gold fare enter exact original custody");
            CityFreightService.advance(server,f.state,4,8);
            h.assertTrue(f.state.parcels().size()==1&&sand(f.stock(0))==0&&donor.getItem(0).getCount()==5,
                    "An unarrived ticket cannot release stock or initiate a second outstanding shipment");
            h.assertTrue(CityLifeCodec.decode(CityLifeCodec.encode(f.state)).parcel(parcel.id()).trip().equals(trip.id()),
                    "The exact public parcel and original trip survive the Society save boundary");
            // This is an explicit existing offscreen-ledger component, not
            // a native vehicle movement or generated transport-world claim.
            transport.advanceOffscreen(trip.id(),TransportService.clock(server)+2);
            CityFreightService.advance(server,f.state,5,8);CityFreightService.advance(server,f.state,5,8);
            h.assertTrue(parcel.status()==ParcelStatus.CLAIMED&&sand(f.stock(0))==4&&sand(f.stock(1))==0
                    &&donor.getItem(0).getCount()==5&&transport.trip(trip.id())==null&&f.state.parcels().size()==1,
                    "Only matching arrival releases the four original units once; finite donor surplus is not reseeded or reshipped");
        }h.succeed();
    }
}
