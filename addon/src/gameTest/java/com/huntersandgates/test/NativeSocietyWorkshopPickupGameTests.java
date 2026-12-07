package com.huntersandgates.test;

import com.huntersandgates.citylife.CityEquipmentCounter;
import com.huntersandgates.citylife.CityLifeCodec;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.mixin.WorkshopDataStorageAccessor;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Explicit counter/arrival fixtures exercise native custody and the registered commands.
 * They do not certify natural generation, commuting or a full server restart. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyWorkshopPickupGameTests {
    private static final String BATCH="huntersgates_city_terminal";

    @GameTest(template="empty",batch=BATCH,timeoutTicks=180)
    public static void workshopPickupCommandCollectsOnePaidNativeConsignment(GameTestHelper helper)throws Exception{
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true);
            var source=TestHunters.unawakened(helper);var buyer=TestHunters.unawakened(helper);
            var staff=new StaffedCounter(helper,fixture,buyer);
            var consignment=new Consignment(helper,fixture,source)){
            var paid=buy(helper,fixture,buyer,consignment);
            var ledger=SocietyServices.state(buyer.player.server).commerce();
            var view=CityEquipmentCounter.open(buyer.player,fixture.workshop.id());
            helper.assertTrue(view.open()&&view.rows().isEmpty()&&view.token()==null
                            &&view.pickups().size()==1&&view.pickups().getFirst().id().equals(consignment.id),
                    "The sole paid lot is surfaced even when sale stock and the purchase lease are empty");
            var reopened=command(buyer,"huntercity equipment "+quote(fixture.workshop.id()));
            helper.assertTrue(reopened.result()==1&&clicks(reopened.packets()).contains(paid.pickupCommand()),
                    "The normal counter command recovers the same collection button after checkout");
            helper.assertTrue(command(buyer,paid.pickupCommand()).result()==1
                            &&matchingItems(buyer,consignment.original)==1
                            &&ledger.lot(consignment.id).status==CommerceState.LotStatus.CLAIMED
                            &&ledger.lot(consignment.id).stack.isEmpty()
                            &&PlayerGuildFunds.balance(buyer.player)==paid.balanceAfter(),
                    "The emitted collection command delivers the exact original components once without another debit");
            helper.assertTrue(command(buyer,paid.pickupCommand()).result()==0
                            &&matchingItems(buyer,consignment.original)==1
                            &&ledger.payments().size()==1&&ledger.payments().getFirst().amount==paid.price(),
                    "Replaying collection creates neither another item nor another seller payable");
            CommerceService.advance(buyer.player.server,fixture.data,ledger,fixture.data.getSimulationCycle(),8);
            CommerceService.advance(buyer.player.server,fixture.data,ledger,fixture.data.getSimulationCycle(),8);
            helper.assertTrue(consignment.seller.marketGold==paid.sellerGoldBefore()+paid.price()
                            &&ledger.payments().isEmpty()&&PlayerGuildFunds.balance(buyer.player)==paid.balanceAfter()
                            &&CityEquipmentCounter.open(buyer.player,fixture.workshop.id()).pickups().isEmpty(),
                    "The native seller receives the one funded payment and collection never manufactures replacement stock");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=180)
    public static void fullInventoryPreservesPickupThroughNativeOwnerReloadAndRetry(GameTestHelper helper)throws Exception{
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true);
            var source=TestHunters.unawakened(helper);var buyer=TestHunters.unawakened(helper);
            var staff=new StaffedCounter(helper,fixture,buyer);
            var consignment=new Consignment(helper,fixture,source)){
            var paid=buy(helper,fixture,buyer,consignment);
            for(int slot=0;slot<buyer.player.getInventory().items.size();slot++)
                buyer.player.getInventory().setItem(slot,new ItemStack(Items.COBBLESTONE,64));
            var originalLedger=SocietyServices.state(buyer.player.server).commerce();
            denied(helper,buyer,paid.pickupCommand(),originalLedger,consignment.id,"A full inventory retains the complete original lot and funded payment");
            var loaded=NativeSocietyCityLifeGameTests.load(fixture.data.save(new CompoundTag(),fixture.level.registryAccess()),fixture.level.registryAccess());
            var restored=((SocietyServicesCarrier)(Object)loaded).hg$getServices();
            helper.assertTrue(restored!=null&&((SocietyServicesCarrier)(Object)loaded).hg$getQuarantinedServices()==null,
                    "The actual native saved-data loader recovers the services without migration or quarantine");
            var storage=(WorkshopDataStorageAccessor)(Object)fixture.level.getDataStorage();
            var cached=storage.huntersgates$cachedData();var previous=cached.get("hunter_society");
            helper.assertTrue(previous==fixture.data,"The retry replaces the actual existing native cached owner for this disposable fixture");
            try{
                cached.put("hunter_society",loaded);
                var ledger=SocietyServices.state(buyer.player.server).commerce();
                helper.assertTrue(SocietyServices.nativeData(buyer.player.server)==loaded&&ledger==restored.commerce()
                                &&ledger!=originalLedger&&ledger.lot(consignment.id).status==CommerceState.LotStatus.STORED
                                &&ledger.lot(consignment.id).stack.equals(originalLedger.lot(consignment.id).stack)
                                &&CityEquipmentCounter.quotedFacility(buyer.player,paid.purchaseToken()).isEmpty(),
                        "Retry uses the reloaded authoritative owner and exact sole escrow, with no purchase lease");
                buyer.player.getInventory().setItem(0,ItemStack.EMPTY);
                var reopened=command(buyer,"huntercity equipment "+quote(fixture.workshop.id()));
                helper.assertTrue(reopened.result()==1&&clicks(reopened.packets()).contains(paid.pickupCommand())
                                &&command(buyer,paid.pickupCommand()).result()==1
                                &&matchingItems(buyer,consignment.original)==1
                                &&PlayerGuildFunds.balance(buyer.player)==paid.balanceAfter()
                                &&ledger.payments().size()==1&&ledger.payments().getFirst().amount==paid.price(),
                        "Freeing one slot and reopening the normal counter collects the saved item without another purchase");
                var claimed=NativeSocietyCityLifeGameTests.load(loaded.save(new CompoundTag(),fixture.level.registryAccess()),fixture.level.registryAccess());
                cached.put("hunter_society",claimed);
                var claimedLedger=SocietyServices.state(buyer.player.server).commerce();
                helper.assertTrue(claimedLedger.lot(consignment.id).status==CommerceState.LotStatus.CLAIMED
                                &&claimedLedger.lot(consignment.id).stack.isEmpty()
                                &&command(buyer,paid.pickupCommand()).result()==0
                                &&matchingItems(buyer,consignment.original)==1
                                &&PlayerGuildFunds.balance(buyer.player)==paid.balanceAfter(),
                        "The actual reloaded claim tombstone prevents replay after another native owner save/load");
            }finally{cached.put("hunter_society",previous);}
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=180)
    public static void workshopPickupRejectsForeignAndUnavailableCounterWithoutMutation(GameTestHelper helper)throws Exception{
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true);
            var source=TestHunters.unawakened(helper);var buyer=TestHunters.unawakened(helper);
            var staff=new StaffedCounter(helper,fixture,buyer);
            var consignment=new Consignment(helper,fixture,source)){
            var paid=buy(helper,fixture,buyer,consignment);var ledger=SocietyServices.state(buyer.player.server).commerce();
            source.player.setPos(buyer.player.position());
            helper.assertTrue(CityEquipmentCounter.open(source.player,fixture.workshop.id()).open(),"The foreign claimant has a genuinely available local counter");
            denied(helper,source,paid.pickupCommand(),ledger,consignment.id,"A nearby different player cannot claim the buyer's native lot");

            source.player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.IRON_SWORD));
            var foreign=CommerceService.openFixedPrice(source.player,fixture.data,ledger,1,3);
            helper.assertTrue(foreign.ok()&&CommerceService.cancelFixedPrice(source.player,fixture.data,ledger,foreign.id(),1).ok(),
                    "The foreign warehouse entry is an actual deposited and withdrawn original held item");
            var view=CityEquipmentCounter.open(buyer.player,fixture.workshop.id());
            helper.assertTrue(view.pickups().size()==1&&view.pickups().getFirst().id().equals(consignment.id),
                    "Personal pickup rows do not expose another player's stored custody");
            denied(helper,buyer,claim(fixture,foreign.id()),ledger,foreign.id(),"Forging a foreign lot ID cannot bypass native ownership");
            buyer.player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.IRON_SWORD));
            var listed=CommerceService.openFixedPrice(buyer.player,fixture.data,ledger,1,3);
            helper.assertTrue(listed.ok(),"The nonstored control is a real active listing owned by the buyer");
            denied(helper,buyer,claim(fixture,listed.id()),ledger,listed.id(),"An owned active listing is not a claimable warehouse item");

            field(staff.worker,"routine",CityLifeState.Routine.HOME);
            denied(helper,buyer,paid.pickupCommand(),ledger,consignment.id,"An off-duty employee cannot authorize pickup");
            field(staff.worker,"routine",CityLifeState.Routine.WORKING);
            staff.body.setPos(Vec3.atCenterOf(fixture.hotel.entrance()));
            denied(helper,buyer,paid.pickupCommand(),ledger,consignment.id,"Saved employment cannot replace a physically present employee");
            staff.body.setPos(Vec3.atBottomCenterOf(staff.point));
            buyer.player.setPos(Vec3.atCenterOf(fixture.hotel.entrance()));
            denied(helper,buyer,paid.pickupCommand(),ledger,consignment.id,"Leaving the counter prevents remote collection");
            buyer.player.setPos(Vec3.atBottomCenterOf(staff.point));
            var property=fixture.state.property(fixture.workshop.id());var owner=property.owner();boolean locked=property.locked();
            try{
                field(property,"owner",new CityLifeState.Owner(CityLifeState.OwnerKind.PLAYER,source.player.getUUID()));field(property,"locked",true);
                denied(helper,buyer,paid.pickupCommand(),ledger,consignment.id,"A private workshop does not expose the public staffed pickup service");
            }finally{field(property,"owner",owner);field(property,"locked",locked);}
            try{
                buyer.player.setGameMode(GameType.SPECTATOR);
                denied(helper,buyer,paid.pickupCommand(),ledger,consignment.id,"Spectator mode cannot withdraw physical native custody");
            }finally{buyer.player.setGameMode(GameType.SURVIVAL);}
            helper.assertTrue(CityEquipmentCounter.open(buyer.player,fixture.workshop.id()).open()
                            &&command(buyer,paid.pickupCommand()).result()==1&&matchingItems(buyer,consignment.original)==1
                            &&PlayerGuildFunds.balance(buyer.player)==paid.balanceAfter(),
                    "Restoring the actual access and employee conditions makes the same retained original claimable");
        }
        helper.succeed();
    }

    private record Command(int result,List<Packet<?>> packets){}
    private record Paid(long price,long balanceAfter,long sellerGoldBefore,UUID purchaseToken,String pickupCommand){}

    private static Paid buy(GameTestHelper helper,NativeSocietyCityLifeGameTests.Fixture fixture,TestHunters buyer,Consignment item)throws Exception{
        buyer.state().golds=1_000_000_000_000L;
        var ledger=SocietyServices.state(buyer.player.server).commerce();long before=PlayerGuildFunds.balance(buyer.player);
        long price=ledger.lot(item.id).reserve,sellerGold=item.seller.marketGold;
        var menu=command(buyer,"huntercity equipment "+quote(fixture.workshop.id()));
        var buttons=clicks(menu.packets()).stream().filter(c->c.startsWith("/huntercity equipmentbuy ")).toList();
        helper.assertTrue(menu.result()==1&&buttons.size()==1,"The registered counter command exposes the one real Hunter consignment purchase");
        String button=buttons.getFirst();UUID token=UUID.fromString(button.split(" ")[2]);
        var bought=command(buyer,button);
        var claims=clicks(bought.packets()).stream().filter(c->c.startsWith("/huntercity equipmentclaim ")&&c.endsWith(item.id.toString())).toList();
        helper.assertTrue(bought.result()==1&&claims.size()==1&&ledger.lot(item.id).owner.equals(CommerceState.Owner.player(buyer.player.getUUID()))
                        &&ledger.lot(item.id).status==CommerceState.LotStatus.STORED
                        &&PlayerGuildFunds.balance(buyer.player)==before-price&&ledger.payments().size()==1
                        &&ledger.payments().getFirst().owner.equals(CommerceState.Owner.hunter(item.seller.hunterId))
                        &&ledger.payments().getFirst().amount==price,
                "One native checkout transfers sole custody, one funded seller payment and an actual collection command button");
        return new Paid(price,before-price,sellerGold,token,claims.getFirst());
    }

    private static Command command(TestHunters actor,String command)throws Exception{
        actor.drainOutboundPackets();
        int result=actor.player.server.getCommands().getDispatcher().execute(command.startsWith("/")?command.substring(1):command,
                actor.player.createCommandSourceStack().withPermission(0));
        return new Command(result,actor.drainOutboundPackets());
    }
    private static List<String> clicks(List<Packet<?>> packets){
        var commands=new ArrayList<String>();
        for(var packet:packets)if(packet instanceof ClientboundSystemChatPacket chat)clicks(chat.content(),commands);
        return List.copyOf(commands);
    }
    private static void clicks(Component text,List<String> commands){
        var click=text.getStyle().getClickEvent();
        if(click!=null&&click.getAction()==ClickEvent.Action.RUN_COMMAND)commands.add(click.getValue());
        for(var child:text.getSiblings())clicks(child,commands);
    }
    private static String quote(String value){return "\""+value+"\"";}
    private static String claim(NativeSocietyCityLifeGameTests.Fixture fixture,UUID lot){return "huntercity equipmentclaim "+quote(fixture.workshop.id())+" "+lot;}
    private static int matchingItems(TestHunters actor,ItemStack expected){return (int)actor.player.getInventory().items.stream().filter(stack->ItemStack.matches(stack,expected)).count();}
    private static void denied(GameTestHelper helper,TestHunters actor,String request,CommerceState ledger,UUID id,String message)throws Exception{
        var lot=ledger.lot(id);var original=lot.stack.copy();var owner=lot.owner;var status=lot.status;
        long changes=ledger.changes(),gold=PlayerGuildFunds.balance(actor.player);String city=CityLifeCodec.encode(SocietyServices.state(actor.player.server).cityLife());
        var inventory=actor.player.getInventory().items.stream().map(ItemStack::copy).toList();
        helper.assertTrue(command(actor,request).result()==0&&lot.stack.equals(original)&&lot.owner.equals(owner)&&lot.status==status
                        &&ledger.changes()==changes&&PlayerGuildFunds.balance(actor.player)==gold
                        &&city.equals(CityLifeCodec.encode(SocietyServices.state(actor.player.server).cityLife())),message);
        for(int slot=0;slot<inventory.size();slot++)helper.assertTrue(ItemStack.matches(inventory.get(slot),actor.player.getInventory().getItem(slot)),message+"; inventory unchanged");
    }
    private static void field(Object object,String name,Object value)throws Exception{var field=object.getClass().getDeclaredField(name);field.setAccessible(true);field.set(object,value);}

    private static final class Consignment implements AutoCloseable{
        final NativeSocietyCityLifeGameTests.Fixture fixture;final SocietyHunterProfile seller;final ItemStack original;final UUID id;
        Consignment(GameTestHelper helper,NativeSocietyCityLifeGameTests.Fixture fixture,TestHunters source)throws Exception{
            this.fixture=fixture;var server=fixture.level.getServer();var services=SocietyServices.state(server);var ledger=services.commerce();long cycle=fixture.data.getSimulationCycle();
            seller=new SocietyHunterProfile(UUID.randomUUID(),null,"Pickup consigning Hunter","E","Fighter");
            seller.level=1;seller.potential=50;seller.awakeningPower=100;seller.powerCeiling=500;seller.marketGold=1000;seller.markIndependent();
            com.nexshey.huntersociety.hunter.HunterProgressionRules.recalculatePower(seller);fixture.data.putHunterProfile(seller);
            try{
                services.life().enroll(seller.hunterId,com.huntersandgates.society.life.LifeState.Career.HUNTER,com.huntersandgates.society.life.LifeState.Specialty.FRONTLINE,"Pickup fixture",false,25,false,cycle,0,0);
                services.life().observe(seller.hunterId,cycle,0,0,true,false,0,com.huntersandgates.society.life.LifeState.Routine.AVAILABLE);
                original=new ItemStack(Items.IRON_SWORD);original.setDamageValue(7);original.set(DataComponents.CUSTOM_NAME,Component.literal("Original workshop pickup sword"));
                source.player.setItemSlot(EquipmentSlot.MAINHAND,original.copy());var deposited=CommerceService.openFixedPrice(source.player,fixture.data,ledger,1,3);
                helper.assertTrue(deposited.ok()&&CommerceService.buyFixedPriceHunter(server,fixture.data,ledger,seller.hunterId,deposited.id(),1).ok()
                                &&CommerceService.claimProceeds(source.player,fixture.data,ledger).ok()
                                &&CommerceService.openHunterFixedPrice(server,fixture.data,ledger,seller.hunterId,deposited.id()).ok(),
                        "A real held item passes through original native escrow, Hunter ownership and local consignment");
                id=deposited.id();
            }catch(Exception|Error failure){fixture.data.allHunterProfiles().remove(seller);throw failure;}
        }
        @Override public void close(){fixture.data.allHunterProfiles().remove(seller);}
    }

    private static final class StaffedCounter implements AutoCloseable{
        final NativeSocietyCityLifeGameTests.Fixture fixture;final CityLifeState.Civilian worker;final BlockPos point;
        final Map<BlockPos,BlockState> blocks=new LinkedHashMap<>();Villager body;
        StaffedCounter(GameTestHelper helper,NativeSocietyCityLifeGameTests.Fixture fixture,TestHunters buyer)throws Exception{
            this.fixture=fixture;point=fixture.workshop.entrance().relative(Direction.SOUTH,2);
            worker=fixture.state.civilians().stream().filter(c->c.job()!=CityLifeState.Job.STUDENT&&c.job()!=CityLifeState.Job.RETIRED&&c.workplace().isEmpty()).findFirst().orElseThrow();
            try{
                for(var at:List.of(point.below(),point,point.above())){
                    var state=fixture.level.getBlockState(at);helper.assertTrue(!state.hasBlockEntity()&&fixture.level.getBlockEntity(at)==null,"Disposable counter setup preserves any original block entity");blocks.put(at,state);
                }
                fixture.level.setBlock(point.below(),Blocks.SMOOTH_STONE.defaultBlockState(),3);fixture.level.setBlock(point,Blocks.AIR.defaultBlockState(),3);fixture.level.setBlock(point.above(),Blocks.AIR.defaultBlockState(),3);
                buyer.player.setPos(Vec3.atBottomCenterOf(point));helper.assertTrue(fixture.state.employ(worker.id(),fixture.workshop.id()),"An existing civilian takes the actual workshop employment");
                // Explicit saved arrival plus loaded body; this is not commuting acceptance.
                field(worker,"location",fixture.workshop.id());field(worker,"routine",CityLifeState.Routine.WORKING);
                body=EntityType.VILLAGER.create(fixture.level);helper.assertTrue(body!=null,"The native employee body can be created");body.setUUID(worker.id());body.setNoAi(true);body.setNoGravity(true);
                body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);body.setPos(Vec3.atBottomCenterOf(point));
                helper.assertTrue(fixture.level.addFreshEntity(body)&&CityEquipmentCounter.open(buyer.player,fixture.workshop.id()).open(),"The pickup fixture has a real loaded on-duty employee and valid local access");
            }catch(Exception|Error failure){try{close();}catch(RuntimeException|Error cleanup){failure.addSuppressed(cleanup);}throw failure;}
        }
        @Override public void close(){if(body!=null)body.discard();for(var block:blocks.entrySet())fixture.level.setBlock(block.getKey(),block.getValue(),3);}
    }
}
