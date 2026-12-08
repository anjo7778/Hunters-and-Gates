package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.city.ui.CityTerminalNetwork;
import com.huntersandgates.city.ui.CityTerminalPortal;
import com.huntersandgates.citylife.*;
import com.huntersandgates.society.*;
import com.huntersandgates.transport.service.*;
import com.huntersandgates.transport.service.TransportState.*;
import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import com.huntersandgates.transport.vehicle.RoadTrafficServer;
import com.nexshey.huntersociety.data.*;
import io.github.foundationgames.automobility.automobile.attachment.RearAttachmentType;
import io.github.foundationgames.automobility.entity.AutomobileEntity;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.guild.GuildData;
import net.solocraft.guild.GuildHunter;
import net.solocraft.guild.GuildSavedData;

/** Native treasury, item components, dealership and original-body continuity through ownership transfers. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeTransportOwnershipGameTests {
    private NativeTransportOwnershipGameTests(){}
    @GameTest(template="empty",batch="huntersgates_native_vehicle_ownership",timeoutTicks=320)
    public static void usedCarTransfersOriginalPartsAndFiniteGoldToNativeGuildWithoutCargoDuplication(GameTestHelper helper)throws Exception{
        var f=new Fixture(helper);int[] ticks={0};boolean[] done={false};
        helper.onEachTick(()->{
            if(done[0])return;
            try{
                if(!f.ready()){
                    if(++ticks[0]>=280)helper.assertTrue(false,"Owned-vehicle fixture finishes native entity IO and enters ticking status; "+f.readinessDiagnostics(ticks[0]));
                    // Preserve the original false-poll and total native-tick bounds while
                    // allowing asynchronous entity IO to finish through ordinary server work.
                    long sliceEnd=System.nanoTime()+50_000_000L;
                    f.city.level.getServer().managedBlock(()->f.ready()||System.nanoTime()>=sliceEnd);
                    return;
                }
                com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_FIXTURE_READY name=native_vehicle_ownership setup_ticks={} {} ownedForced={}",
                        ticks[0],NativeFixtureReadiness.describe(f.city.level,f.required.stream().map(ChunkPos::toLong).toList(),81,f.preparationStarted),f.forced.size());
                transactions(helper,f);done[0]=true;f.close();helper.succeed();
            }catch(Exception|Error error){done[0]=true;f.close();if(error instanceof Error fatal)throw fatal;throw new RuntimeException(error);}
        });
    }
    @SuppressWarnings("unchecked")
    private static void transactions(GameTestHelper h,Fixture f)throws Exception{
        // The fixture explicitly supplies completed facilities in a disposable
        // non-modern test world. Scope the normal modern activation receipt to
        // this synchronous transaction test; never change production admission.
        var activeField=ModernWorldServer.class.getDeclaredField("ACTIVE");activeField.setAccessible(true);
        var modern=(Map<net.minecraft.server.level.ServerLevel,Boolean>)activeField.get(null);
        Boolean previous=modern.put(f.city.level,true);
        try{transactionsActive(h,f);}
        finally{if(previous==null)modern.remove(f.city.level);else modern.put(f.city.level,previous);}
    }
    private static void hostilePickupControls(GameTestHelper h,Fixture f,UUID id,AutomobileEntity body){
        var level=f.city.level;var server=level.getServer();var state=TransportService.state(server);
        var before=state.vehicle(id);double gold=f.owner.state().golds;
        var hostile=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE
                .get(net.minecraft.resources.ResourceLocation.parse("slrdungeons:kobold_shaman")).create(level);
        h.assertTrue(hostile instanceof net.minecraft.world.entity.monster.Enemy,
                "The regression uses the exact pinned hostile Kobold Shaman observed aboard the hosted city bus");
        AutomobileEntity unmanaged=null;
        try{
            hostile.setPos(body.position().add(1,0,0));
            h.assertTrue(level.addFreshEntity(hostile)&&before.locked(),"The original paid registration is locked and the real native hostile is loaded");
            h.assertTrue(!hostile.startRiding(body,true)&&!hostile.isPassenger()&&body.getPassengers().isEmpty(),
                    "An unkeyed native hostile cannot enter the locked original owned vehicle through the native mount boundary");
            h.assertTrue(f.owner.player.startRiding(body,true),"The actual registered owner can still enter the same locked native body");
            h.assertTrue(!RoadTrafficServer.store(f.owner.player,id).ok()&&state.vehicle(id).equals(before),
                    "Original storage still refuses any actual occupant without changing the registration or native components");
            f.owner.player.stopRiding();
            h.assertTrue(VehicleOwnershipService.keys(f.owner.player,id,true,hostile.getUUID(),true).ok()
                            &&hostile.startRiding(body,true),"An explicitly granted original named key authorizes that exact body");
            h.assertTrue(!RoadTrafficServer.store(f.owner.player,id).ok(),"A keyed occupant must also leave before original native storage");
            hostile.stopRiding();
            h.assertTrue(VehicleOwnershipService.keys(f.owner.player,id,true,hostile.getUUID(),false).ok(),"The actual owner revokes the same named key");
            h.assertTrue(VehicleOwnershipService.keys(f.owner.player,id,false,null,false).ok()
                            &&hostile.startRiding(body,true),"An explicitly unlocked vehicle keeps ordinary native pickup behavior");
            hostile.stopRiding();
            h.assertTrue(VehicleOwnershipService.keys(f.owner.player,id,true,null,false).ok(),"The owner restores the original locked state");
            unmanaged=AutomobilityAdapter.create(level,UUID.randomUUID(),"huntersgates:city_car",body.position().add(6,0,0),0,false);
            h.assertTrue(level.addFreshEntity(unmanaged)&&hostile.startRiding(unmanaged,true),
                    "An ordinary unregistered native automobile keeps its original mounting behavior");
            hostile.stopRiding();
            h.assertTrue(state.vehicle(id).equals(before)&&f.owner.state().golds==gold
                            &&level.getEntity(body.getUUID())==body&&body.getPassengers().isEmpty(),
                    "The same original paid owner/body, stored native components, wear, odometer and finite wallet survive every boarding control");
        }finally{
            f.owner.player.stopRiding();
            if(hostile!=null){hostile.stopRiding();hostile.discard();}
            if(unmanaged!=null){unmanaged.hitboxes.forEach(Entity::discard);unmanaged.discard();}
        }
    }
    private static void transactionsActive(GameTestHelper h,Fixture f)throws Exception{
        var server=f.city.level.getServer();var state=TransportService.state(server);
        f.owner.state().golds=100_000;f.buyer.state().golds=100_000;
        f.owner.player.setPos(Vec3.atBottomCenterOf(f.dealer.entrance()));
        var quoted=com.huntersandgates.phone.PhoneVehicleService.offers(f.owner.player).stream()
                .filter(o->o.choice().action()==com.huntersandgates.phone.PhoneTravel.Action.BUY_VEHICLE
                        &&o.choice().model().equals("huntersgates:city_car")).findFirst().orElseThrow();
        h.assertTrue(quoted.row().fare()==1200&&state.vehicles().isEmpty()&&f.owner.state().golds==100_000,
                "Opening the actual phone dealership catalogue is read-only and quotes the native price");
        h.assertTrue(!com.huntersandgates.phone.PhoneVehicleService.execute(f.buyer.player,quoted).ok()
                &&f.buyer.state().golds==100_000,"Another player cannot execute an owner-bound vehicle offer");
        f.owner.player.setPos(Vec3.atBottomCenterOf(f.parking.entrance()));
        h.assertTrue(!com.huntersandgates.phone.PhoneVehicleService.execute(f.owner.player,quoted).ok()
                &&f.owner.state().golds==100_000,"Leaving the real dealer invalidates its old offer");
        f.owner.player.setPos(Vec3.atBottomCenterOf(f.dealer.entrance()));
        var sale=com.huntersandgates.phone.PhoneVehicleService.execute(f.owner.player,quoted);
        h.assertTrue(sale.ok()&&f.owner.state().golds==98_800,"A real phone dealership acquisition debits exactly 1200 native gold");
        UUID id=sale.tripId(),bodyId=state.vehicle(id).entityId(),serial=UUID.randomUUID();
        f.owner.player.setPos(Vec3.atBottomCenterOf(f.parking.entrance()));
        var collection=com.huntersandgates.phone.PhoneVehicleService.offers(f.owner.player).stream()
                .filter(o->o.choice().action()==com.huntersandgates.phone.PhoneTravel.Action.COLLECT_VEHICLE
                        &&id.equals(o.choice().registration())).findFirst().orElseThrow();
        h.assertTrue(com.huntersandgates.phone.PhoneVehicleService.execute(f.owner.player,collection).ok()
                &&!com.huntersandgates.phone.PhoneVehicleService.execute(f.owner.player,collection).ok(),
                "The phone collects the original registered body through its actual garage and refuses repeated collection");
        var body=(AutomobileEntity)f.city.level.getEntity(bodyId);h.assertTrue(body!=null,"The purchased car is a real native automobile");
        body.getPersistentData().putUUID("fixture_original_serial",serial);body.setRearAttachment(RearAttachmentType.CHEST);
        var item=new ItemStack(Items.DIAMOND,3);item.set(DataComponents.CUSTOM_NAME,Component.literal("Original vehicle cargo"));
        var itemData=new CompoundTag();itemData.putUUID("serial",serial);item.set(DataComponents.CUSTOM_DATA,CustomData.of(itemData));
        ((Container)body.getRearAttachment()).setItem(0,item.copy());
        state.captureVehicle(id,AutomobilityAdapter.capture(body).toString(),777,83,VehicleStatus.PARKED);
        hostilePickupControls(h,f,id,body);
        h.assertTrue(RoadTrafficServer.store(f.owner.player,id).ok(),"Storage captures the real installed chest and exact item stack");
        var storedWithCargo=state.vehicle(id);double sellerMoney=f.owner.state().golds;long publicMoney=f.city.state.publicBalance(0);
        f.owner.player.setPos(Vec3.atBottomCenterOf(f.dealer.entrance()));
        h.assertTrue(VehicleOwnershipService.buybackQuote(f.owner.player,f.dealer.id(),id)<0
                &&!VehicleOwnershipService.sellUsed(f.owner.player,f.dealer.id(),id,1).ok()
                &&state.vehicle(id).equals(storedWithCargo)&&f.owner.state().golds==sellerMoney&&f.city.state.publicBalance(0)==publicMoney,
                "Cargo-bearing buyback is refused without changing inventory, registration or either funded account");
        f.owner.player.setPos(Vec3.atBottomCenterOf(f.parking.entrance()));h.assertTrue(RoadTrafficServer.collect(f.owner.player,id).ok(),"Stored cargo car restores through the production collector");
        body=(AutomobileEntity)f.city.level.getEntity(bodyId);var cargo=(Container)body.getRearAttachment();
        h.assertTrue(cargo.getItem(0).getCount()==3&&ItemStack.isSameItemSameComponents(item,cargo.getItem(0)),"Native storage retains the exact custom item and count");
        cargo.removeItemNoUpdate(0);h.assertTrue(RoadTrafficServer.store(f.owner.player,id).ok(),"The real empty chest remains installed after its cargo is removed");
        h.assertTrue(f.city.level.getEntitiesOfClass(ItemEntity.class,f.parkingBox).stream().noneMatch(e->ItemStack.isSameItemSameComponents(e.getItem(),item)),
                "Managed garage removal never drops a second copy of the original cargo");
        h.assertTrue(VehicleOwnershipService.keys(f.owner.player,id,true,f.buyer.player.getUUID(),true).ok(),"The actual old owner can issue a named key before transfer");
        f.owner.player.setPos(Vec3.atBottomCenterOf(f.dealer.entrance()));long buyback=VehicleOwnershipService.buybackQuote(f.owner.player,f.dealer.id(),id);
        h.assertTrue(buyback==597&&!VehicleOwnershipService.sellUsed(f.owner.player,f.dealer.id(),id,buyback+1).ok(),"Condition-based buyback uses the exact displayed price and rejects a stale quote");
        publicMoney=f.city.state.publicBalance(0);sellerMoney=f.owner.state().golds;
        var buybackOffer=com.huntersandgates.phone.PhoneVehicleService.offers(f.owner.player).stream()
                .filter(o->o.choice().action()==com.huntersandgates.phone.PhoneTravel.Action.SELL_VEHICLE
                        &&id.equals(o.choice().registration())).findFirst().orElseThrow();
        h.assertTrue(buybackOffer.row().fare()==buyback
                &&com.huntersandgates.phone.PhoneVehicleService.execute(f.owner.player,buybackOffer).ok()
                &&!com.huntersandgates.phone.PhoneVehicleService.execute(f.owner.player,buybackOffer).ok()
                &&f.owner.state().golds==sellerMoney+buyback&&f.city.state.publicBalance(0)==publicMoney-buyback,
                "The used dealership pays the actual owner from finite public funds without minting gold");
        var publicCar=state.vehicle(id);
        h.assertTrue(publicCar.entityId().equals(bodyId)&&publicCar.odometer()==777&&publicCar.condition()==83&&publicCar.keys().isEmpty()
                &&publicCar.owner().kind()==ActorKind.PUBLIC&&!VehicleOwnershipService.sellUsed(f.owner.player,f.dealer.id(),id,buyback).ok(),
                "One existing registration becomes used stock, clearing old keys and refusing repeated sale");
        f.buyer.player.setPos(Vec3.atBottomCenterOf(f.dealer.entrance()));var offers=VehicleOwnershipService.used(f.buyer.player,f.dealer.id());
        h.assertTrue(offers.size()==1&&offers.getFirst().registration().equals(id)&&offers.getFirst().price()==846,"The used listing describes the exact existing car, wear and collection address");
        var usedPhone=com.huntersandgates.phone.PhoneVehicleService.offers(f.buyer.player).stream()
                .filter(o->o.choice().action()==com.huntersandgates.phone.PhoneTravel.Action.BUY_USED_VEHICLE
                        &&id.equals(o.choice().registration())).findFirst().orElseThrow();
        h.assertTrue(usedPhone.row().fare()==846&&usedPhone.original().entityId().equals(bodyId)
                &&usedPhone.original().odometer()==777,"The phone used offer binds the exact original registration, mileage and native price");
        var guild=f.guild(f.buyer);long treasury=TransportService.balance(server,new Actor(ActorKind.GUILD,guild.id));double playerMoney=f.buyer.state().golds;
        var chosen=CityTerminalPortal.handle(f.buyer.player,new CityTerminalNetwork.Request(1,f.dealer.id(),CityTerminalNetwork.Section.GARAGE,0,"vehicle_owner",guild.id.toString(),"",0));
        h.assertTrue(chosen.message().contains("selected native guild treasury"),"The physical terminal's authenticated selector chooses the real owner guild");
        publicMoney=f.city.state.publicBalance(0);
        CityTerminalPortal.handle(f.buyer.player,new CityTerminalNetwork.Request(2,f.dealer.id(),CityTerminalNetwork.Section.GARAGE,0,"vehicle_used_buy",id.toString(),"846",0));
        var acquired=state.vehicle(id);
        h.assertTrue(acquired.owner().equals(new Actor(ActorKind.GUILD,guild.id))&&TransportService.balance(server,acquired.owner())==treasury-846
                &&f.buyer.state().golds==playerMoney&&f.city.state.publicBalance(0)==publicMoney+846,
                "The terminal transfers the same used car into the native guild and debits only its actual treasury");
        h.assertTrue(!com.huntersandgates.phone.PhoneVehicleService.execute(f.buyer.player,usedPhone).ok()
                &&f.buyer.state().golds==playerMoney,"A used phone quote cannot purchase a registration already transferred to the guild");
        h.assertTrue(!VehicleOwnershipService.keys(f.owner.player,id,false,null,false).ok()&&!VehicleOwnershipService.mayUse(f.owner.player,acquired)
                &&VehicleOwnershipService.mayManage(f.buyer.player,acquired)&&VehicleOwnershipService.used(f.buyer.player,f.dealer.id()).isEmpty(),
                "Former ownership is revoked, native guild authority is effective, and sold stock cannot be bought twice");
        var restored=load(f.city.data.save(new CompoundTag(),f.city.level.registryAccess()),f.city.level.registryAccess());
        var extension=((SocietyServicesCarrier)(Object)restored).hg$getServices();
        h.assertTrue(extension.transport().vehicle(id).equals(acquired)&&restored.getGuildEconomyAccount(guild.id).treasury==treasury-846,
                "One actual native checkpoint preserves the exact transferred car and its existing treasury balance");
        f.city.carrier.hg$setServices(extension);state=TransportService.state(server);
        f.buyer.player.setPos(Vec3.atBottomCenterOf(f.parking.entrance()));
        h.assertTrue(RoadTrafficServer.collect(f.buyer.player,id).ok(),"The native guild owner collects the existing car after saved-data reload");
        body=(AutomobileEntity)f.city.level.getEntity(bodyId);
        h.assertTrue(body!=null&&body.getPersistentData().getUUID("fixture_original_serial").equals(serial)
                &&body.getRearAttachment() instanceof Container restoredChest&&restoredChest.isEmpty()
                &&state.vehicle(id).odometer()==777&&state.vehicle(id).condition()==83,
                "The same native entity UUID, installed chest, serial, wear and mileage survive resale, reload and real collection");
        h.assertTrue(RoadTrafficServer.store(f.buyer.player,id).ok(),"The native guild can store its exact collected vehicle");
        f.buyer.player.setPos(Vec3.atBottomCenterOf(f.dealer.entrance()));long before=TransportService.balance(server,new Actor(ActorKind.GUILD,guild.id));
        var van=VehicleOwnershipService.buyGuild(f.buyer.player,f.dealer.id(),f.parking.id(),"huntersgates:delivery_van",guild.id);
        h.assertTrue(van.ok()&&TransportService.balance(server,new Actor(ActorKind.GUILD,guild.id))==before-2400&&f.buyer.state().golds==playerMoney,
                "New guild fleet acquisition shares the same finite native treasury and vehicle registry");
        f.owner.player.setPos(Vec3.atBottomCenterOf(f.dealer.entrance()));
        h.assertTrue(!VehicleOwnershipService.buyGuild(f.owner.player,f.dealer.id(),f.parking.id(),"huntersgates:city_car",guild.id).ok(),"An unrelated player cannot buy assets with another native guild treasury");
        var city=CityLifeService.state(server);var person=city.civilians().iterator().next();h.assertTrue(city.creditCivilian(person.id(),5000),"Explicit disposable fixture funds an existing civilian wallet");
        long nativeCivilian=person.gold();var npc=VehicleOwnershipService.purchaseFor(server,new Actor(ActorKind.CIVILIAN,person.id()),f.dealer.id(),f.parking.id(),"huntersgates:city_car");
        h.assertTrue(npc.ok()&&person.gold()==nativeCivilian-1200&&f.city.data.getHunterProfile(person.id())==null,
                "A civilian buys with its independent earned-wallet type, never a fabricated Hunter biography");
        h.assertTrue(!VehicleOwnershipService.purchaseFor(server,new Actor(ActorKind.CIVILIAN,person.id()),f.dealer.id(),f.parking.id(),"huntersgates:city_car").ok()
                &&person.gold()==nativeCivilian-1200,"Repeated demand cannot acquire or charge for a second individual vehicle");
        f.owner.player.setPos(Vec3.atBottomCenterOf(f.parking.entrance()));double rentalBalance=f.owner.state().golds;
        var rentalQuote=com.huntersandgates.phone.PhoneVehicleService.offers(f.owner.player).stream()
                .filter(o->o.choice().action()==com.huntersandgates.phone.PhoneTravel.Action.RENT_VEHICLE
                        &&o.choice().model().equals("huntersgates:city_car")&&o.choice().days()==3).findFirst().orElseThrow();
        var rental=com.huntersandgates.phone.PhoneVehicleService.execute(f.owner.player,rentalQuote);
        h.assertTrue(rentalQuote.row().fare()==180&&rental.ok()
                &&f.owner.state().golds==rentalBalance-180
                &&state.vehicle(rental.tripId()).renter().equals(f.owner.player.getUUID())
                &&!com.huntersandgates.phone.PhoneVehicleService.execute(f.owner.player,rentalQuote).ok(),
                "The phone funds one exact three-day native rental and rejects a second simultaneous hire");
        var returnQuote=com.huntersandgates.phone.PhoneVehicleService.offers(f.owner.player).stream()
                .filter(o->o.choice().action()==com.huntersandgates.phone.PhoneTravel.Action.RETURN_RENTAL
                        &&rental.tripId().equals(o.choice().registration())).findFirst().orElseThrow();
        h.assertTrue(com.huntersandgates.phone.PhoneVehicleService.execute(f.owner.player,returnQuote).ok()
                &&state.vehicle(rental.tripId())==null&&f.owner.state().golds==rentalBalance-180
                &&!com.huntersandgates.phone.PhoneVehicleService.execute(f.owner.player,returnQuote).ok(),
                "A real stored rental can be returned once without refunding its paid hire time");
    }
    private static HunterSocietySavedData load(CompoundTag tag,HolderLookup.Provider registries)throws Exception{
        var load=HunterSocietySavedData.class.getDeclaredMethod("load",CompoundTag.class,HolderLookup.Provider.class);load.setAccessible(true);return (HunterSocietySavedData)load.invoke(null,tag,registries);
    }
    /** The native expiry owner, wallet and saved-booking record only. Flight
     * geometry/door admission remain the separate genuine client journey gate. */
    @GameTest(template="empty",batch="huntersgates_charter_booking_window",timeoutTicks=56_000)
    public static void paidCharterBookingSurvivesARealLaterDoorWindowThenExpiresOnce(GameTestHelper helper)throws Exception {
        var city=new NativeSocietyCityLifeGameTests.Fixture(helper,false);
        var customer=TestHunters.unawakened(helper);city.registerPlayer(customer.player);
        customer.state().golds=1_000;
        var simulator=MtrNativeAdapter.simulator(city.level).orElseThrow();
        var extra=new org.mtr.core.data.VehicleExtraData(new org.mtr.core.serializer.JsonReader(new org.mtr.libraries.com.google.gson.JsonObject()));
        var body=new org.mtr.core.data.Vehicle(extra,null,org.mtr.core.data.TransportMode.AIRPLANE,simulator);
        long nativeId=body.getId();UUID ticket=UUID.randomUUID(),registration=PrivateAirService.recordId(city.level,nativeId);
        var route=new Route("charter/"+nativeId+"/"+ticket,"f/0/0/airport/0","f/1/0/airport/0",Mode.FLIGHT,0,
                1701,500,48,1,ServiceStatus.READY,"native_charter_expiry_owner_fixture",List.of("mtr/expiry_fixture"));
        var actor=new Actor(ActorKind.PLAYER,customer.player.getUUID());long created=TransportService.clock(city.level.getServer());
        var state=new TransportState[]{TransportService.state(city.level.getServer())};state[0].register(route);
        helper.assertTrue(com.nexshey.huntersociety.market.PlayerGuildFunds.spend(customer.player,500),"The actual native wallet pays for this expiry-owner fixture");
        state[0].book(ticket,actor,Purpose.PERSONAL,List.of(route),created,"");
        state[0].registerVehicle(new Vehicle(registration,new Actor(ActorKind.PUBLIC,new UUID(0,1)),"mtr:a320",route.origin(),
                VehicleStatus.TRAVELLING,registration,null,customer.player.getUUID(),Long.MAX_VALUE,0,true,Set.of(),0,100,"mtr/123/"+nativeId));
        var fleet=Map.of(nativeId,body);boolean[] closed={false},saved={false},boundary={false};long started=System.nanoTime();
        Runnable close=()->{if(!closed[0]){closed[0]=true;customer.close();city.close();}};
        helper.testInfo.addListener(new net.minecraft.gametest.framework.GameTestListener(){
            public void testStructureLoaded(net.minecraft.gametest.framework.GameTestInfo info){}
            public void testPassed(net.minecraft.gametest.framework.GameTestInfo info,net.minecraft.gametest.framework.GameTestRunner runner){close.run();}
            public void testFailed(net.minecraft.gametest.framework.GameTestInfo info,net.minecraft.gametest.framework.GameTestRunner runner){close.run();}
            public void testAddedForRerun(net.minecraft.gametest.framework.GameTestInfo old,net.minecraft.gametest.framework.GameTestInfo next,net.minecraft.gametest.framework.GameTestRunner runner){close.run();}
        });
        helper.onEachTick(()->{
            if(closed[0])return;
            try {
                helper.assertTrue(System.nanoTime()-started<java.util.concurrent.TimeUnit.SECONDS.toNanos(90),"Bounded native expiry-owner fixture; no world/transport clock edits");
                long elapsed=TransportService.clock(city.level.getServer())-created;
                if(city.level.getGameTime()%10==0)PrivateAirService.advance(city.level,state[0],fleet);
                if(elapsed>=205&&!saved[0]){
                    var trip=state[0].trip(ticket);long gold=com.nexshey.huntersociety.market.PlayerGuildFunds.balance(customer.player);
                    helper.assertTrue(!trip.terminal()&&PrivateAirService.mayBoard(state[0],trip,nativeId,customer.player.getUUID())&&gold==500,
                            "A paid charter must survive the real205-second later-door interval; status="+trip.status()+", gold="+gold+", elapsed="+elapsed);
                    var encoded=TransportCodec.encode(state[0]);var restored=TransportCodec.decode(encoded);
                    helper.assertTrue(TransportCodec.encode(restored).equals(encoded)&&restored.trip(ticket).createdCycle()==created,"Native saved booking keeps its original creation clock, owner and paid escrow");
                    var services=SocietyServices.state(city.level.getServer());city.carrier.hg$setServices(new SocietyServicesState(services.life(),services.commerce(),services.civic(),services.policyRevision(),services.cityLife(),restored));
                    state[0]=restored;saved[0]=true;
                }
                if(elapsed==2700){helper.assertTrue(!state[0].trip(ticket).terminal(),"The exact native boarding-window boundary remains usable");boundary[0]=true;}
                if(elapsed>=2701){
                    PrivateAirService.advance(city.level,state[0],fleet);
                    helper.assertTrue(saved[0]&&boundary[0]&&state[0].trip(ticket).status()==Status.CANCELLED
                            &&com.nexshey.huntersociety.market.PlayerGuildFunds.balance(customer.player)==1000
                            &&!PrivateAirService.mayBoard(state[0],state[0].trip(ticket),nativeId,customer.player.getUUID()),"Native expiry cancels the same unboarded reservation and refunds its500 paid gold once");
                    PrivateAirService.advance(city.level,state[0],fleet);
                    helper.assertTrue(com.nexshey.huntersociety.market.PlayerGuildFunds.balance(customer.player)==1000&&state[0].refund(actor)==0&&fleet.get(nativeId)==body,"Repeated expiry creates no duplicate refund or replacement native body");
                    close.run();helper.succeed();
                }
            }catch(Throwable failure){close.run();if(failure instanceof RuntimeException runtime)throw runtime;throw new IllegalStateException(failure);}
        });
    }

    /** Wallet/cancellation controls use the same existing native booking owner;
     * this does not claim to simulate a flight or physical door crossing. */
    @GameTest(template="empty",batch="huntersgates_charter_booking_controls",timeoutTicks=100)
    public static void paidCharterCancellationAndMissingNativeBodyRefundExactlyOnce(GameTestHelper helper)throws Exception {
        var city=new NativeSocietyCityLifeGameTests.Fixture(helper,false);
        var customer=TestHunters.unawakened(helper);city.registerPlayer(customer.player);
        try {
            customer.state().golds=1_000;
            var server=city.level.getServer();var state=TransportService.state(server);
            var actor=new Actor(ActorKind.PLAYER,customer.player.getUUID());long now=TransportService.clock(server);
            var simulator=MtrNativeAdapter.simulator(city.level).orElseThrow();
            var extra=new org.mtr.core.data.VehicleExtraData(new org.mtr.core.serializer.JsonReader(new org.mtr.libraries.com.google.gson.JsonObject()));
            var body=new org.mtr.core.data.Vehicle(extra,null,org.mtr.core.data.TransportMode.AIRPLANE,simulator);
            long nativeId=body.getId();UUID registration=PrivateAirService.recordId(city.level,nativeId);
            for(int scenario=0;scenario<3;scenario++){
                UUID ticket=UUID.randomUUID();
                var route=new Route("charter/"+nativeId+"/"+ticket,"f/0/0/airport/0","f/1/0/airport/0",Mode.FLIGHT,0,
                        1701,500,48,1,ServiceStatus.READY,"native_charter_controls_fixture",List.of("mtr/controls_fixture"));
                state.register(route);
                helper.assertTrue(com.nexshey.huntersociety.market.PlayerGuildFunds.spend(customer.player,500),"The original native wallet funds each separate booking");
                state.book(ticket,actor,Purpose.PERSONAL,List.of(route),now,"");
                state.registerVehicle(new Vehicle(registration,new Actor(ActorKind.PUBLIC,new UUID(0,1)),"mtr:a320",route.origin(),
                        VehicleStatus.TRAVELLING,registration,null,customer.player.getUUID(),Long.MAX_VALUE,0,true,Set.of(),0,100,"mtr/123/"+nativeId));
                helper.assertTrue(!TransportService.cancelTrip(server,UUID.randomUUID(),ticket).ok()
                        &&com.nexshey.huntersociety.market.PlayerGuildFunds.balance(customer.player)==500,"A foreign actor cannot cancel or refund the customer's charter");
                if(scenario==0){
                    helper.assertTrue(TransportService.cancelTrip(server,customer.player.getUUID(),ticket).ok(),"The actual customer can cancel an unused charter");
                    PrivateAirService.advance(city.level,state,Map.of(nativeId,body));
                }else if(scenario==1){
                    PrivateAirService.advance(city.level,state,Map.of());
                    helper.assertTrue(state.trip(ticket).status()==Status.CANCELLED,"Loss of the original native aircraft cancels this exact booking");
                }else{
                    helper.assertTrue(state.materialize(ticket,registration,now),"The existing transport owner admits the matching boarded record");
                    PrivateAirService.advance(city.level,state,Map.of(nativeId,body));
                    helper.assertTrue(state.trip(ticket).materialized()&&!state.trip(ticket).terminal()
                            &&!TransportService.cancelTrip(server,customer.player.getUUID(),ticket).ok(),"A boarded charter cannot cancel itself for a free flight");
                    helper.assertTrue(state.arrivePhysical(ticket,registration,now),"The authoritative arrival settles the same paid flight");
                    PrivateAirService.advance(city.level,state,Map.of(nativeId,body));
                }
                long expected=scenario==2?500:1000;
                helper.assertTrue(com.nexshey.huntersociety.market.PlayerGuildFunds.balance(customer.player)==expected
                        &&state.refund(actor)==0&&state.vehicle(registration).renter()==null
                        &&PrivateAirService.reservation(state,nativeId)==null,"Cancellation/body loss refunds once; arrival stays paid and releases exclusivity");
                PrivateAirService.advance(city.level,state,Map.of(nativeId,body));
                helper.assertTrue(!TransportService.cancelTrip(server,customer.player.getUUID(),ticket).ok()
                        &&com.nexshey.huntersociety.market.PlayerGuildFunds.balance(customer.player)==expected,"Repeated cancellation/expiry cannot mint another refund");
            }
            helper.succeed();
        }finally{customer.close();city.close();}
    }

    private static final class Fixture implements AutoCloseable{
        final NativeSocietyCityLifeGameTests.Fixture city;final TestHunters owner,buyer;final InfrastructurePlan.Facility dealer,parking;
        final AABB parkingBox;final List<ChunkPos> required=new ArrayList<>(),forced=new ArrayList<>();final List<GuildData> guilds=new ArrayList<>();final List<SocietyPlayerProfile> accounts=new ArrayList<>();final long preparationStarted;boolean closed;
        Fixture(GameTestHelper helper)throws Exception{
            city=new NativeSocietyCityLifeGameTests.Fixture(helper,true,FacilityKind.DEALERSHIP,FacilityKind.PARKING);city.state.density(0);
            owner=TestHunters.unawakened(helper);buyer=TestHunters.unawakened(helper);city.registerPlayer(owner.player);city.registerPlayer(buyer.player);
            var plan=InfrastructureServer.planFor(city.level).orElseThrow();dealer=plan.facilities().stream().filter(f->f.kind()==FacilityKind.DEALERSHIP).findFirst().orElseThrow();parking=plan.facilities().stream().filter(f->f.kind()==FacilityKind.PARKING).findFirst().orElseThrow();
            BlockPos exit=parking.entrance().relative(parking.facing(),5);parkingBox=new AABB(exit).inflate(20);
            for(int x=-10;x<=10;x++)for(int z=-10;z<=10;z++){var at=exit.offset(x,0,z);city.level.setBlock(at.below(),Blocks.SMOOTH_STONE.defaultBlockState(),3);for(int y=0;y<5;y++)city.level.setBlock(at.above(y),Blocks.AIR.defaultBlockState(),3);}
            for(int x=Math.floorDiv(exit.getX()-16,16);x<=Math.floorDiv(exit.getX()+16,16);x++)for(int z=Math.floorDiv(exit.getZ()-16,16);z<=Math.floorDiv(exit.getZ()+16,16);z++){
                var chunk=new ChunkPos(x,z);required.add(chunk);if(!city.level.getForcedChunks().contains(chunk.toLong())){city.level.setChunkForced(x,z,true);forced.add(chunk);}}
            owner.player.setPos(Vec3.atBottomCenterOf(parking.entrance()));buyer.player.setPos(Vec3.atBottomCenterOf(dealer.entrance()));city.level.addNewPlayer(owner.player);city.level.addNewPlayer(buyer.player);
            preparationStarted=System.nanoTime();
        }
        boolean ready(){return required.stream().allMatch(c->city.level.areEntitiesLoaded(c.toLong())&&city.level.isPositionEntityTicking(new BlockPos(c.getMiddleBlockX(),81,c.getMiddleBlockZ())));}
        String readinessDiagnostics(int polls){
            return "polls="+polls+", "+NativeFixtureReadiness.describe(city.level,required.stream().map(ChunkPos::toLong).toList(),81,preparationStarted)
                    +", ownedForced="+forced.size()+", pending="+required.stream()
                    .filter(c->!city.level.areEntitiesLoaded(c.toLong())||!city.level.isPositionEntityTicking(new BlockPos(c.getMiddleBlockX(),81,c.getMiddleBlockZ())))
                    .limit(9).map(c->c+"/forced="+city.level.getForcedChunks().contains(c.toLong())
                            +"/loaded="+city.level.areEntitiesLoaded(c.toLong())
                            +"/ticking="+city.level.isPositionEntityTicking(new BlockPos(c.getMiddleBlockX(),81,c.getMiddleBlockZ()))
                            +"/distance="+city.level.getChunkSource().chunkMap.getDistanceManager().inEntityTickingRange(c.toLong())).toList();
        }
        GuildData guild(TestHunters player){
            var guild=GuildSavedData.get(city.level).createGuild("Native fleet "+UUID.randomUUID(),player.player.getUUID(),player.player.getGameProfile().getName());guilds.add(guild);
            var profile=new SocietyPlayerProfile(player.player.getUUID());profile.guildId=guild.id;profile.role=PlayerGuildRole.OWNER;city.data.putPlayerProfile(profile);accounts.add(profile);
            city.data.getOrCreateGuildEconomyAccount(guild.id).treasury=10_000;return guild;
        }
        public void close(){
            if(closed)return;closed=true;var state=TransportService.state(city.level.getServer());
            if(state!=null)for(var registration:state.vehicles()){var body=city.level.getEntity(registration.entityId());if(body instanceof AutomobileEntity auto){auto.hitboxes.forEach(Entity::discard);auto.discard();}}
            for(var account:accounts)city.data.allPlayerProfiles().remove(account);
            for(var guild:guilds){city.data.removeGuildEconomyAccount(guild.id);city.data.removeProfile(guild.id);GuildSavedData.get(city.level).deleteGuild(guild.id);}GuildSavedData.get(city.level).markDirty();
            owner.close();buyer.close();city.close();for(var chunk:forced)city.level.setChunkForced(chunk.x,chunk.z,false);
        }
    }
}
