package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.ui.CityTerminalNetwork;
import com.huntersandgates.city.ui.CityTerminalPortal;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.life.LifeState;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native terminal transactions over disposable facilities, an explicit saved
 * employee arrival and exact consignment inputs. Production, worker commuting,
 * generated buildings and world rejoin are separate acceptance contracts. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyWorkshopTerminalGameTests {
    private static final String BATCH="society_workshop_terminal";

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void workshopTerminalSecondPageBuysTheOriginalIndexedLotOnce(GameTestHelper helper)throws Exception {
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true);
                var source=TestHunters.unawakened(helper);var buyer=TestHunters.unawakened(helper)) {
            var seller=consignor(fixture);
            try {
                var ledger=SocietyServices.state(fixture.level.getServer()).commerce();
                var originals=consign(helper,fixture,source,seller,8);
                var point=counterPoint(fixture);staff(helper,fixture,point);
                buyer.state().golds=1_000_000_000_000L;buyer.player.setPos(Vec3.atBottomCenterOf(point));
                var ordered=ledger.lots().stream().sorted(Comparator.comparingLong((CommerceState.Lot lot)->lot.endsCycle)
                        .thenComparing(lot->lot.id)).toList();
                var before=ledger.toTag();long gold=PlayerGuildFunds.balance(buyer.player);var position=buyer.player.position();
                var first=read(buyer.player,fixture.workshop,0);
                helper.assertTrue(first.total()>CityTerminalNetwork.PAGE_SIZE&&first.rows().stream().flatMap(row->row.actions().stream())
                                .anyMatch(action->action.verb().equals("institution_open"))
                                &&first.rows().stream().flatMap(row->row.actions().stream()).anyMatch(action->action.verb().equals("market_open")),
                        "Existing institution choices and the original Market entry remain alongside a paged equipment counter");
                var second=read(buyer.player,fixture.workshop,CityTerminalNetwork.PAGE_SIZE);
                var displayed=second.rows().stream().filter(row->row.actions().stream()
                        .anyMatch(action->action.verb().equals("equipment_buy"))).toList();
                helper.assertTrue(second.offset()==CityTerminalNetwork.PAGE_SIZE&&displayed.size()>1
                                &&second.rows().stream().flatMap(row->row.actions().stream()).noneMatch(action->action.verb().equals("shop_buy")),
                        "The second service page contains genuine equipment offers without workshop supply purchases");
                var token=UUID.fromString(equipment(displayed.getFirst()).target());
                for(var row:displayed) {
                    var action=equipment(row);int index=Integer.parseInt(action.value());
                    helper.assertTrue(UUID.fromString(action.target()).equals(token)&&index>=0&&index<ordered.size()
                                    &&row.title().contains(ordered.get(index).title),
                            "All displayed offers share one quote and retain their original counter index");
                }
                helper.assertTrue(before.equals(ledger.toTag())&&gold==PlayerGuildFunds.balance(buyer.player)
                                &&position.equals(buyer.player.position()),
                        "Paging only quotes existing consignments; it does not move items, gold or the customer");
                var selected=displayed.getLast();var action=equipment(selected);int index=Integer.parseInt(action.value());
                int localIndex=second.rows().indexOf(selected);
                helper.assertTrue(index>=CityTerminalNetwork.PAGE_SIZE&&index!=localIndex&&index!=second.offset()+localIndex,
                        "The exercised counter index differs from both its displayed page slot and its global service row");
                var lot=ordered.get(index);long price=lot.reserve;var exact=originals.get(lot.id);
                helper.assertTrue(selected.lines().stream().anyMatch(line->line.contains(price+" gold")),
                        "The selected row displays the original lot's total price");
                var bought=act(buyer.player,second,action);
                helper.assertTrue(bought.message().contains("Purchased for "+price+" native gold")
                                &&PlayerGuildFunds.balance(buyer.player)==gold-price
                                &&lot.owner.equals(CommerceState.Owner.player(buyer.player.getUUID()))
                                &&lot.status==CommerceState.LotStatus.STORED&&buyer.player.getMainHandItem().isEmpty(),
                        "The posted page-two quote purchases before refresh and leaves the exact item in its original warehouse");
                helper.assertTrue(ledger.lots().size()==8&&ordered.stream().filter(other->other!=lot)
                                .allMatch(other->other.owner.equals(CommerceState.Owner.hunter(seller.hunterId))
                                        &&other.status==CommerceState.LotStatus.FIXED_PRICE)
                                &&ledger.payments().size()==1&&ledger.payments().getFirst().amount==price
                                &&ledger.payments().getFirst().owner.equals(CommerceState.Owner.hunter(seller.hunterId)),
                        "Only the indexed consignment changes owners and its seller receives exactly one funded payable");
                var afterPurchase=ledger.toTag();
                denied(helper,act(buyer.player,second,action),buyer.player,ledger,afterPurchase,gold-price,"expired",
                        "Replaying the displayed purchase cannot debit again or consume another lot");
                helper.assertTrue(CommerceService.claimLot(buyer.player,fixture.data,ledger,lot.id).ok()
                                &&ItemStack.matches(exact,buyer.player.getMainHandItem())
                                &&!CommerceService.claimLot(buyer.player,fixture.data,ledger,lot.id).ok(),
                        "The existing warehouse returns the original name and damage exactly once");
            } finally {fixture.data.allHunterProfiles().remove(seller);}
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void workshopTerminalRejectsChangedQuotesStaffAndLocationWithoutDebit(GameTestHelper helper)throws Exception {
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true);
                var source=TestHunters.unawakened(helper);var buyer=TestHunters.unawakened(helper)) {
            var seller=consignor(fixture);
            try {
                var server=fixture.level.getServer();var services=SocietyServices.state(server);var ledger=services.commerce();
                var originals=consign(helper,fixture,source,seller,1);var lot=ledger.lots().getFirst();
                var point=counterPoint(fixture);var worker=staff(helper,fixture,point);
                buyer.state().golds=1_000_000_000_000L;buyer.player.setPos(Vec3.atBottomCenterOf(point));
                long gold=PlayerGuildFunds.balance(buyer.player),sellerGold=seller.marketGold;
                var before=ledger.toTag();var stale=read(buyer.player,fixture.workshop,0);var staleAction=equipment(stale);
                var refreshed=read(buyer.player,fixture.workshop,0);
                helper.assertTrue(!staleAction.target().equals(equipment(refreshed).target()),
                        "Refreshing the terminal obtains a new one-use native counter quote");
                denied(helper,act(buyer.player,stale,staleAction),buyer.player,ledger,before,gold,"expired",
                        "A quote from the previous render cannot buy after refresh");

                var staffed=read(buyer.player,fixture.workshop,0);setCityField(worker,"routine",CityLifeState.Routine.HOME);
                denied(helper,act(buyer.player,staffed,equipment(staffed)),buyer.player,ledger,before,gold,"changed",
                        "The actual employee leaving duty invalidates the displayed purchase");
                setCityField(worker,"routine",CityLifeState.Routine.WORKING);
                var local=read(buyer.player,fixture.workshop,0);buyer.player.setPos(Vec3.atCenterOf(fixture.hotel.entrance()));
                denied(helper,act(buyer.player,local,equipment(local)),buyer.player,ledger,before,gold,"changed",
                        "Posting an old workshop action from another facility cannot charge the customer");
                buyer.player.setPos(Vec3.atBottomCenterOf(point));

                var regional=read(buyer.player,fixture.workshop,0);long cycle=fixture.data.getSimulationCycle();
                services.life().observe(seller.hunterId,cycle,0,0,true,false,1,LifeState.Routine.AVAILABLE);
                denied(helper,act(buyer.player,regional,equipment(regional)),buyer.player,ledger,before,gold,"consignment",
                        "A changed seller region invalidates the exact local consignment without moving escrow");
                services.life().observe(seller.hunterId,cycle,0,0,true,false,0,LifeState.Routine.AVAILABLE);
                var current=read(buyer.player,fixture.workshop,0);long foreignGold=PlayerGuildFunds.balance(source.player);
                denied(helper,act(source.player,current,equipment(current)),source.player,ledger,before,foreignGold,"expired",
                        "Another native player cannot spend the customer's counter token");
                helper.assertTrue(PlayerGuildFunds.balance(buyer.player)==gold&&seller.marketGold==sellerGold,
                        "Every denied request preserves both native accounts");

                var bought=act(buyer.player,current,equipment(current));long price=lot.reserve;
                helper.assertTrue(bought.message().contains("Purchased for "+price+" native gold")
                                &&PlayerGuildFunds.balance(buyer.player)==gold-price&&ledger.payments().size()==1
                                &&ledger.payments().getFirst().amount==price
                                &&ledger.payments().getFirst().owner.equals(CommerceState.Owner.hunter(seller.hunterId)),
                        "Restored local eligibility permits the original customer's still-current exact quote");
                helper.assertTrue(CommerceService.claimLot(buyer.player,fixture.data,ledger,lot.id).ok()
                                &&ItemStack.matches(originals.get(lot.id),buyer.player.getMainHandItem()),
                        "The successful recovery uses the native warehouse for the same component-bearing item");
                CommerceService.advance(server,fixture.data,ledger,cycle,1);
                helper.assertTrue(seller.marketGold==sellerGold+price&&ledger.payments().isEmpty(),
                        "The original commerce settlement credits the Hunter's native wallet with the exact payable");
                CommerceService.advance(server,fixture.data,ledger,cycle,1);
                helper.assertTrue(seller.marketGold==sellerGold+price&&ledger.payments().isEmpty()
                                &&read(buyer.player,fixture.workshop,0).rows().stream().flatMap(row->row.actions().stream())
                                        .noneMatch(action->action.verb().equals("equipment_buy")),
                        "Settlement cannot replay and the sold counter does not generate replacement equipment");
            } finally {fixture.data.allHunterProfiles().remove(seller);}
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void workshopTerminalEmptyCountersKeepRetailStockAndPurchasesSeparate(GameTestHelper helper)throws Exception {
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true,FacilityKind.SUPERMARKET,FacilityKind.RESTAURANT);
                var customer=TestHunters.unawakened(helper)) {
            var ledger=SocietyServices.state(fixture.level.getServer()).commerce();var point=counterPoint(fixture);
            customer.state().golds=1_000;customer.player.setPos(Vec3.atBottomCenterOf(point));
            helper.assertTrue(fixture.state.restock(fixture.workshop.id(),fixture.data.getSimulationCycle()),
                    "The explicit workshop has real funded raw supply stock before its terminal is inspected");
            var stock=fixture.state.business(fixture.workshop.id()).stock();
            helper.assertTrue(stock.getOrDefault(CityLifeState.Good.IRON_INGOT,0)>0
                            &&stock.getOrDefault(CityLifeState.Good.STICK,0)>0,
                    "Unavailable raw-supply purchases cannot be explained by zero workshop stock");
            var unattended=read(customer.player,fixture.workshop,0);
            helper.assertTrue(unattended.rows().stream().flatMap(row->row.lines().stream()).anyMatch(line->line.contains("on-duty"))
                            &&unattended.rows().stream().flatMap(row->row.actions().stream())
                                    .noneMatch(action->Set.of("equipment_buy","shop_buy").contains(action.verb())),
                    "An unattended workshop explains its unavailable counter and offers no purchase action");
            staff(helper,fixture,point);var empty=read(customer.player,fixture.workshop,0);
            helper.assertTrue(empty.rows().stream().flatMap(row->row.lines().stream()).anyMatch(line->line.contains("no eligible"))
                            &&empty.rows().stream().flatMap(row->row.actions().stream())
                                    .noneMatch(action->Set.of("equipment_buy","shop_buy").contains(action.verb())),
                    "A staffed but empty counter reports the original owner's empty-stock state without manufacturing offers");
            var before=ledger.toTag();long gold=PlayerGuildFunds.balance(customer.player);
            denied(helper,act(customer.player,empty,new CityTerminalNetwork.Action("Invalid quote","equipment_buy",UUID.randomUUID().toString(),"0")),
                    customer.player,ledger,before,gold,"expired","An empty counter cannot accept a fabricated quote");
            helper.assertTrue(ledger.lots().isEmpty()&&fixture.state.business(fixture.workshop.id()).stock().equals(stock)
                            &&customer.player.getInventory().countItem(Items.IRON_INGOT)==0
                            &&customer.player.getInventory().countItem(Items.STICK)==0,
                    "Workshop reads and denied checkout preserve raw supply, item custody and native gold");

            var retail=InfrastructureServer.planFor(fixture.level).orElseThrow().facilities().stream()
                    .filter(facility->Set.of(FacilityKind.SHOP,FacilityKind.SUPERMARKET,FacilityKind.RESTAURANT).contains(facility.kind())).toList();
            helper.assertTrue(retail.size()==3,"The explicit fixture covers each existing ordinary retail kind");
            for(var facility:retail) {
                customer.player.setPos(Vec3.atCenterOf(facility.entrance()));
                var business=fixture.state.business(facility.id());int units=business.stock().get(CityLifeState.Good.BREAD);
                int carried=customer.player.getInventory().countItem(Items.BREAD);long cash=fixture.state.totalGold();
                long balance=PlayerGuildFunds.balance(customer.player);var page=read(customer.player,facility,0);
                var buy=page.rows().stream().flatMap(row->row.actions().stream())
                        .filter(action->action.verb().equals("shop_buy")&&action.target().equals("bread")).findFirst().orElseThrow();
                var bought=act(customer.player,page,buy);long price=CityLifeState.Good.BREAD.price();
                helper.assertTrue(bought.message().contains("Purchased")&&PlayerGuildFunds.balance(customer.player)==balance-price
                                &&customer.player.getInventory().countItem(Items.BREAD)==carried+1
                                &&business.stock().get(CityLifeState.Good.BREAD)==units-1&&fixture.state.totalGold()==cash+price,
                        "The "+facility.kind()+" terminal retains its finite native-stock purchase and exact wallet settlement");
            }
        }
        helper.succeed();
    }

    private static SocietyHunterProfile consignor(NativeSocietyCityLifeGameTests.Fixture fixture) {
        var seller=new SocietyHunterProfile(UUID.randomUUID(),null,"Terminal Consignor","E","Fighter");
        seller.level=1;seller.potential=50;seller.awakeningPower=100;seller.powerCeiling=500;seller.marketGold=1_000;seller.markIndependent();
        com.nexshey.huntersociety.hunter.HunterProgressionRules.recalculatePower(seller);fixture.data.putHunterProfile(seller);
        var life=SocietyServices.state(fixture.level.getServer()).life();long cycle=fixture.data.getSimulationCycle();
        life.enroll(seller.hunterId,LifeState.Career.HUNTER,LifeState.Specialty.FRONTLINE,"Terminal consignment input",false,25,false,cycle,0,0);
        life.observe(seller.hunterId,cycle,0,0,true,false,0,LifeState.Routine.AVAILABLE);
        return seller;
    }
    private static Map<UUID,ItemStack> consign(GameTestHelper helper,NativeSocietyCityLifeGameTests.Fixture fixture,
            TestHunters source,SocietyHunterProfile seller,int count) {
        var server=fixture.level.getServer();var ledger=SocietyServices.state(server).commerce();var originals=new LinkedHashMap<UUID,ItemStack>();
        for(int index=0;index<count;index++) {
            var sword=new ItemStack(Items.IRON_SWORD);sword.setDamageValue(7+index);
            sword.set(DataComponents.CUSTOM_NAME,Component.literal("Original counter sword "+index));
            source.player.setItemSlot(EquipmentSlot.MAINHAND,sword.copy());
            var listed=CommerceService.openFixedPrice(source.player,fixture.data,ledger,1,3);
            helper.assertTrue(listed.ok()&&CommerceService.buyFixedPriceHunter(server,fixture.data,ledger,seller.hunterId,listed.id(),1).ok()
                            &&CommerceService.claimProceeds(source.player,fixture.data,ledger).ok()
                            &&CommerceService.openHunterFixedPrice(server,fixture.data,ledger,seller.hunterId,listed.id()).ok(),
                    "Exact fixture item "+index+" enters the Hunter's original warehouse through funded native purchases and resale");
            originals.put(listed.id(),sword.copy());
        }
        return Map.copyOf(originals);
    }
    private static BlockPos counterPoint(NativeSocietyCityLifeGameTests.Fixture fixture) {
        var point=fixture.workshop.entrance().relative(Direction.SOUTH,2);
        fixture.level.setBlock(point.below(),Blocks.SMOOTH_STONE.defaultBlockState(),3);
        fixture.level.setBlock(point,Blocks.AIR.defaultBlockState(),3);fixture.level.setBlock(point.above(),Blocks.AIR.defaultBlockState(),3);
        return point;
    }
    private static CityLifeState.Civilian staff(GameTestHelper helper,NativeSocietyCityLifeGameTests.Fixture fixture,BlockPos point)throws Exception {
        var worker=fixture.state.civilians().stream().filter(person->person.job()!=CityLifeState.Job.STUDENT
                &&person.job()!=CityLifeState.Job.RETIRED&&person.workplace().isEmpty()).findFirst().orElseThrow();
        helper.assertTrue(fixture.state.employ(worker.id(),fixture.workshop.id()),"An existing civilian takes the actual workshop job");
        // Explicit saved arrival is setup, not evidence of an autonomous commute.
        setCityField(worker,"location",fixture.workshop.id());setCityField(worker,"routine",CityLifeState.Routine.WORKING);
        var body=EntityType.VILLAGER.create(fixture.level);helper.assertTrue(body!=null,"Native employee body is available");
        body.setUUID(worker.id());body.setNoAi(true);body.setNoGravity(true);body.setPos(Vec3.atBottomCenterOf(point));
        body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
        helper.assertTrue(fixture.level.addFreshEntity(body),"The assigned employee has a real loaded local body");
        return worker;
    }
    private static void setCityField(CityLifeState.Civilian person,String name,Object value)throws Exception {
        var field=CityLifeState.Civilian.class.getDeclaredField(name);field.setAccessible(true);field.set(person,value);
    }
    private static CityTerminalNetwork.Snapshot read(ServerPlayer player,InfrastructurePlan.Facility facility,int offset) {
        return CityTerminalPortal.handle(player,new CityTerminalNetwork.Request(0,facility.id(),CityTerminalNetwork.Section.SERVICES,offset,"read","","",0));
    }
    private static CityTerminalNetwork.Snapshot act(ServerPlayer player,CityTerminalNetwork.Snapshot page,CityTerminalNetwork.Action action) {
        return CityTerminalPortal.handle(player,new CityTerminalNetwork.Request(0,page.facility(),page.section(),page.offset(),
                action.verb(),action.target(),action.value(),page.revision()));
    }
    private static CityTerminalNetwork.Action equipment(CityTerminalNetwork.Row row) {
        return row.actions().stream().filter(action->action.verb().equals("equipment_buy")).findFirst().orElseThrow();
    }
    private static CityTerminalNetwork.Action equipment(CityTerminalNetwork.Snapshot page) {
        return page.rows().stream().flatMap(row->row.actions().stream()).filter(action->action.verb().equals("equipment_buy")).findFirst().orElseThrow();
    }
    private static void denied(GameTestHelper helper,CityTerminalNetwork.Snapshot reply,ServerPlayer player,CommerceState ledger,
            CompoundTag before,long gold,String message,String reason) {
        helper.assertTrue(reply.message().contains(message)&&PlayerGuildFunds.balance(player)==gold&&before.equals(ledger.toTag()),reason);
    }
}
