package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.city.ui.CityTerminalNetwork;
import com.huntersandgates.city.ui.CityTerminalNetwork.Action;
import com.huntersandgates.city.ui.CityTerminalNetwork.Reply;
import com.huntersandgates.city.ui.CityTerminalNetwork.Request;
import com.huntersandgates.city.ui.CityTerminalNetwork.Section;
import com.huntersandgates.city.ui.CityTerminalNetwork.Snapshot;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.transport.service.TransportCodec;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.TransportState.*;
import com.huntersandgates.transport.service.VehicleOwnershipService;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Original paid rental and return owners through the terminal handler and both
 * codecs. A disposable native checkpoint supplies saved society day one; an
 * explicit retained deadline, cargo and recorded-trip input exercise admission.
 * No clock is advanced, no vehicle is driven, and no packet delivery or process
 * rejoin is claimed. The prior native saved-data object is restored on teardown. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyVehicleRentalTerminalGameTests {
    private static final String BATCH="society_vehicle_rental_terminal";

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void vehicleRentalTerminalExpiredStoredHireReturnsAndCanRentAgain(GameTestHelper helper)throws Exception {
        try(var day=new SavedDay(helper);var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true,FacilityKind.GARAGE);
            var activation=new Activation(fixture.level);var actor=TestHunters.unawakened(helper)) {
            var garage=facility(fixture,FacilityKind.GARAGE);prepare(fixture,actor,garage);
            var gateway=new Gateway(helper,actor.player);var state=TransportService.state(actor.player.server);
            if(!ModList.get().isLoaded("automobility")) {
                absentEngine(helper,gateway,garage,state);
            } else {
                long gold=PlayerGuildFunds.balance(actor.player),revenue=state.revenue(garage.countryId());
                var paid=rent(helper,gateway,garage,state);long fee=Math.max(20,paid.purchasePrice()/20);
                helper.assertTrue(paid.rentalUntil()==2&&PlayerGuildFunds.balance(actor.player)==gold-fee
                                &&state.revenue(garage.countryId())==revenue+fee,
                        "The displayed one-day rental settles its original fee and deadline in the saved day-one fixture");

                // Retained-expiry input only: the real purchased registration keeps
                // its identity and native data, with a valid deadline before saved day one.
                var expired=with(paid,0,paid.status(),paid.trip(),paid.nativeData());state.registerVehicle(expired);
                helper.assertTrue(!VehicleOwnershipService.mayManage(actor.player,expired),
                        "The original vehicle owner denies expired management before the terminal is read");
                var before=TransportCodec.encode(state);
                helper.assertTrue(expired.equals(TransportCodec.decode(before).vehicle(expired.id())),
                        "The retained renter, expired deadline and original registration survive the native transport codec");
                var page=gateway.read(garage.id(),16384);
                helper.assertTrue(page.offset()==0&&page.total()==1&&page.rows().size()==1,
                        "A retained late page clamps to the sole expired-rental continuation without unusable new-rental offers");
                var returnedAction=action(page,"vehicle_return",expired.id().toString());
                helper.assertTrue(page.rows().getFirst().actions().size()==1
                                &&page.rows().getFirst().lines().stream().anyMatch(line->line.contains(garage.address()))
                                &&page.rows().getFirst().lines().stream().anyMatch(line->line.contains("Expired"))
                                &&before.equals(TransportCodec.encode(state))&&PlayerGuildFunds.balance(actor.player)==gold-fee,
                        "The expired record exposes only its original return action and storage address; reads restore no driving, keys, repair or funds");
                for(var rejected:List.of(new Action("Collect","vehicle_collect",expired.id().toString(),""),
                        new Action("Store","vehicle_store",expired.id().toString(),""),
                        new Action("Unlock","vehicle_lock",expired.id().toString(),"false"),
                        new Action("Repair","vehicle_repair",expired.id().toString(),"")))gateway.act(page,rejected);
                helper.assertTrue(before.equals(TransportCodec.encode(state))&&PlayerGuildFunds.balance(actor.player)==gold-fee,
                        "Forging expired collect, store, lock or repair requests cannot restore management or mutate the retained record");
                var returned=gateway.act(page,returnedAction);
                helper.assertTrue(returned.message().contains("Rental returned")&&state.vehicle(expired.id())==null
                                &&state.vehicles().isEmpty()&&PlayerGuildFunds.balance(actor.player)==gold-fee
                                &&state.revenue(garage.countryId())==revenue+fee,
                        "The displayed action deletes the original rental once without a refund or another charge");
                var nextOffer=action(returned,"vehicle_rent",paid.model());
                gateway.act(returned,nextOffer);
                var next=state.vehicles().stream().filter(v->actor.player.getUUID().equals(v.renter())).findFirst().orElseThrow();
                helper.assertTrue(!next.id().equals(expired.id())&&next.rentalUntil()==2&&state.vehicles().size()==1
                                &&PlayerGuildFunds.balance(actor.player)==gold-2*fee&&state.revenue(garage.countryId())==revenue+2*fee,
                        "Actual return reopens the displayed rental catalogue and the original owner charges exactly one new hire");
            }
            day.unchanged();
            com.mojang.logging.LogUtils.getLogger().info(
                    "Vehicle rental terminal continuation: automobility loaded={}, explicit saved_native_cycle={}, original_native_cycle={}, unchanged world game/day time={}/{}",
                    ModList.get().isLoaded("automobility"),CityLifeService.cycle(actor.player.server),day.originalCycle,day.gameTime,day.dayTime);
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void vehicleRentalTerminalReturnRejectsWrongFacilityRemoteForeignAndRecordedTrip(GameTestHelper helper)throws Exception {
        try(var day=new SavedDay(helper);var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true,FacilityKind.GARAGE,FacilityKind.PARKING);
            var activation=new Activation(fixture.level);var actor=TestHunters.unawakened(helper);var stranger=TestHunters.unawakened(helper)) {
            var garage=facility(fixture,FacilityKind.GARAGE);var other=facility(fixture,FacilityKind.PARKING);
            prepare(fixture,actor,garage);prepare(fixture,stranger,garage);
            var gateway=new Gateway(helper,actor.player);var foreign=new Gateway(helper,stranger.player);
            var state=TransportService.state(actor.player.server);var vehicle=rent(helper,gateway,garage,state);
            long gold=PlayerGuildFunds.balance(actor.player),foreignGold=PlayerGuildFunds.balance(stranger.player);
            var before=TransportCodec.encode(state);
            var forged=new Action("Return rental","vehicle_return",vehicle.id().toString(),"");

            var foreignPage=foreign.read(garage.id(),0);
            helper.assertTrue(foreignPage.total()==(ModList.get().isLoaded("automobility")?TransportService.OFFERS.size():1)
                            &&foreignPage.rows().stream().flatMap(row->row.actions().stream()).noneMatch(a->a.target().equals(vehicle.id().toString())),
                    "A different player receives its own rental catalogue without the retained renter's fleet record");
            foreign.act(foreignPage,forged);
            actor.player.setPos(Vec3.atCenterOf(other.entrance()));
            var wrong=gateway.read(other.id(),0);noReturn(helper,wrong,vehicle.id());gateway.act(wrong,forged);
            actor.player.setPos(Vec3.atCenterOf(garage.entrance()).add(64,0,0));
            var remote=gateway.read(garage.id(),0);
            helper.assertTrue(remote.rows().isEmpty()&&remote.total()==0&&!remote.message().isBlank(),
                    "The ordinary network range gate returns an explicit denial rather than a remote rental control");
            gateway.act(remote,forged);
            helper.assertTrue(before.equals(TransportCodec.encode(state))&&PlayerGuildFunds.balance(actor.player)==gold
                            &&PlayerGuildFunds.balance(stranger.player)==foreignGold,
                    "Foreign, wrong-terminal and out-of-range attempts cannot delete the original registration or move gold");

            actor.player.setPos(Vec3.atCenterOf(garage.entrance()));
            var local=gateway.read(garage.id(),16384);action(local,"vehicle_return",vehicle.id().toString());
            // Explicit recorded-trip input verifies the return gate, not physical
            // boarding or driving. The original state methods produce a valid,
            // codec-checkable registration/trip relationship without native bodies.
            long now=TransportService.clock(actor.player.server);
            var route=new Route("fixture/rental-terminal-trip",garage.id(),other.id(),Mode.CAR,0,128,0,60,1,
                    ServiceStatus.READY,"explicit rental-terminal record input",List.of());
            state.register(route);
            var trip=state.book(UUID.randomUUID(),new Actor(ActorKind.PLAYER,actor.player.getUUID()),Purpose.PERSONAL,List.of(route),now,"");
            helper.assertTrue(state.materialize(trip.id(),vehicle.id(),now),"The recorded-trip control has a valid original state relationship");
            var inTrip=TransportCodec.encode(state);
            var travelling=gateway.read(garage.id(),0);noReturn(helper,travelling,vehicle.id());gateway.act(travelling,forged);
            helper.assertTrue(inTrip.equals(TransportCodec.encode(state))&&state.vehicle(vehicle.id()).trip().equals(trip.id())
                            &&PlayerGuildFunds.balance(actor.player)==gold,
                    "An active rental trip hides return and its original owner rejects a stale return without deleting its record");
            day.unchanged();
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void vehicleRentalTerminalExpiredCargoAndUnreadableNativeRecordsRemainPreserved(GameTestHelper helper)throws Exception {
        try(var day=new SavedDay(helper);var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true,FacilityKind.GARAGE);
            var activation=new Activation(fixture.level);var actor=TestHunters.unawakened(helper)) {
            var garage=facility(fixture,FacilityKind.GARAGE);prepare(fixture,actor,garage);
            var gateway=new Gateway(helper,actor.player);var state=TransportService.state(actor.player.server);
            var paid=rent(helper,gateway,garage,state);long gold=PlayerGuildFunds.balance(actor.player);
            // Explicit stored cargo input uses the actual item serializer. It is
            // not evidence of native automobile collection or physical cargo loading.
            var saved=new CompoundTag();var items=new ListTag();
            items.add(new ItemStack(Items.EMERALD,3).save(fixture.level.registryAccess()));saved.put("Items",items);
            saved.putString("preserved_component","rental terminal control");
            var cargo=with(paid,0,VehicleStatus.STORED,null,saved.toString());state.registerVehicle(cargo);
            var before=TransportCodec.encode(state);
            var page=gateway.read(garage.id(),16384);var returned=gateway.act(page,action(page,"vehicle_return",paid.id().toString()));
            helper.assertTrue(returned.message().contains("cargo")&&cargo.equals(state.vehicle(paid.id()))
                            &&before.equals(TransportCodec.encode(state))&&PlayerGuildFunds.balance(actor.player)==gold
                            &&actor.player.getInventory().countItem(Items.EMERALD)==0,
                    "The original cargo check refuses return without deleting, distributing or changing the retained native contents");

            var unreadable=with(cargo,0,VehicleStatus.STORED,null,"{unreadable");state.registerVehicle(unreadable);
            var quarantined=TransportCodec.encode(state);
            var invalidPage=gateway.read(garage.id(),16384);
            var invalid=gateway.act(invalidPage,action(invalidPage,"vehicle_return",paid.id().toString()));
            helper.assertTrue(invalid.message().contains("quarantined")&&unreadable.equals(state.vehicle(paid.id()))
                            &&quarantined.equals(TransportCodec.encode(state))&&PlayerGuildFunds.balance(actor.player)==gold,
                    "Unreadable native storage still reaches the original preservation guard instead of being cleared by terminal projection");
            day.unchanged();
        }
        helper.succeed();
    }

    private static InfrastructurePlan.Facility facility(NativeSocietyCityLifeGameTests.Fixture fixture,FacilityKind kind) {
        return InfrastructureServer.planFor(fixture.level).orElseThrow().facilities().stream().filter(f->f.kind()==kind).findFirst().orElseThrow();
    }
    private static void prepare(NativeSocietyCityLifeGameTests.Fixture fixture,TestHunters actor,InfrastructurePlan.Facility garage)throws Exception {
        fixture.registerPlayer(actor.player);actor.state().golds=1_000;actor.player.setPos(Vec3.atCenterOf(garage.entrance()));
    }
    private static Vehicle rent(GameTestHelper helper,Gateway gateway,InfrastructurePlan.Facility garage,TransportState state) {
        var page=gateway.read(garage.id(),0);
        if(!ModList.get().isLoaded("automobility")) {
            noNewRental(helper,page);
            // An existing saved rental can be returned even when its native
            // engine is absent. This input is not a purchase or driving receipt.
            return retainedRental(gateway.actor,garage,state,2);
        }
        var offer=page.rows().stream().flatMap(row->row.actions().stream())
                .filter(a->a.verb().equals("vehicle_rent")).findFirst().orElseThrow();
        var result=gateway.act(page,offer);
        helper.assertTrue(result.message().contains("Rental registered"),"A displayed terminal action purchases the original native rental");
        return state.vehicles().stream().filter(v->gateway.actor.getUUID().equals(v.renter())).findFirst().orElseThrow();
    }
    private static void absentEngine(GameTestHelper helper,Gateway gateway,InfrastructurePlan.Facility garage,TransportState state) {
        long gold=PlayerGuildFunds.balance(gateway.actor),revenue=state.revenue(garage.countryId());
        noNewRental(helper,gateway.read(garage.id(),0));
        var retained=retainedRental(gateway.actor,garage,state,0);
        var before=TransportCodec.encode(state);var page=gateway.read(garage.id(),16384);
        helper.assertTrue(page.offset()==0&&page.total()==1&&page.rows().getFirst().actions().size()==1
                        &&before.equals(TransportCodec.encode(state)),
                "Without the engine, a retained expired rental still exposes only its read-only return continuation");
        var returned=gateway.act(page,action(page,"vehicle_return",retained.id().toString()));
        helper.assertTrue(returned.message().contains("Rental returned")&&state.vehicle(retained.id())==null
                        &&PlayerGuildFunds.balance(gateway.actor)==gold&&state.revenue(garage.countryId())==revenue,
                "The original saved-record owner returns an empty retained rental without requiring or loading its absent vehicle engine");
        noNewRental(helper,returned);
        gateway.act(returned,new Action("Forged rent","vehicle_rent",retained.model(),"1"));
        helper.assertTrue(state.vehicles().isEmpty()&&PlayerGuildFunds.balance(gateway.actor)==gold
                        &&state.revenue(garage.countryId())==revenue,
                "An absent engine offers no new rentals and a forged purchase cannot debit the native account");
    }
    private static Vehicle retainedRental(ServerPlayer actor,InfrastructurePlan.Facility garage,TransportState state,long until) {
        var offer=TransportService.OFFERS.getFirst();
        var retained=new Vehicle(UUID.randomUUID(),new Actor(ActorKind.PUBLIC,new UUID(0,garage.countryId()+1)),offer.model(),garage.id(),
                VehicleStatus.STORED,UUID.randomUUID(),null,actor.getUUID(),until,offer.price(),true,Set.of(),0,100,"");
        state.registerVehicle(retained);return retained;
    }
    private static void noNewRental(GameTestHelper helper,Snapshot page) {
        helper.assertTrue(page.rows().stream().flatMap(row->row.actions().stream()).noneMatch(a->a.verb().equals("vehicle_rent")),
                "Without the optional road engine, terminal reads expose no actionable new rental offer");
    }
    private static Vehicle with(Vehicle v,long until,VehicleStatus status,UUID trip,String nativeData) {
        return new Vehicle(v.id(),v.owner(),v.model(),v.garage(),status,v.entityId(),trip,v.renter(),until,
                v.purchasePrice(),v.locked(),v.keys(),v.odometer(),v.condition(),nativeData);
    }
    private static Action action(Snapshot page,String verb,String target) {
        return page.rows().stream().flatMap(row->row.actions().stream()).filter(a->a.verb().equals(verb)&&a.target().equals(target)).findFirst().orElseThrow();
    }
    private static void noReturn(GameTestHelper helper,Snapshot page,UUID vehicle) {
        helper.assertTrue(page.rows().stream().flatMap(row->row.actions().stream())
                        .noneMatch(a->a.verb().equals("vehicle_return")&&a.target().equals(vehicle.toString())),
                "This location or active-trip state does not advertise the original registration's return action");
    }
    private static final class Gateway {
        private final GameTestHelper helper;private final ServerPlayer actor;private long next=1;
        Gateway(GameTestHelper helper,ServerPlayer actor){this.helper=helper;this.actor=actor;}
        Snapshot read(String facility,int offset){return send(facility,offset,"read","","",0);}
        Snapshot act(Snapshot page,Action action){return send(page.facility(),page.offset(),action.verb(),action.target(),action.value(),page.revision());}
        private Snapshot send(String facility,int offset,String verb,String target,String value,long revision) {
            var request=new Request(next++,facility,Section.GARAGE,offset,verb,target,value,revision);
            var wire=new RegistryFriendlyByteBuf(Unpooled.buffer(),actor.serverLevel().registryAccess());
            try {
                Request.CODEC.encode(wire,request);var decoded=Request.CODEC.decode(wire);
                helper.assertTrue(request.equals(decoded)&&wire.readableBytes()==0,"The actual request codec preserves the rental action and facility");
                var reply=CityTerminalNetwork.handle(actor,decoded);
                helper.assertTrue(reply!=null,"Every bounded non-replayed rental request receives its actual handler response");
                wire.clear();Reply.CODEC.encode(wire,reply);var received=Reply.CODEC.decode(wire);
                helper.assertTrue(reply.equals(received)&&received.request()==request.request()&&wire.readableBytes()==0,
                        "The actual reply codec preserves the exact request identity and bounded terminal page");
                return received.snapshot();
            } finally {wire.release();}
        }
    }
    private static final class SavedDay implements AutoCloseable {
        private final GameTestHelper helper;private final ServerLevel level;
        private final HunterSocietySavedData original;private final long originalCycle,gameTime,dayTime;
        SavedDay(GameTestHelper helper)throws Exception {
            this.helper=helper;level=helper.getLevel().getServer().overworld();original=HunterSocietySavedData.get(level);
            originalCycle=original.getSimulationCycle();gameTime=level.getGameTime();dayTime=level.getDayTime();
            var saved=original.save(new CompoundTag(),level.registryAccess());saved.putLong("simulationCycle",1);
            var seeded=NativeSocietyCityLifeGameTests.load(saved,level.registryAccess());
            helper.assertTrue(seeded!=original&&seeded.getSimulationCycle()==1,
                    "An explicit isolated saved-day checkpoint supplies a valid positive day without advancing a clock");
            level.getDataStorage().set("hunter_society",seeded);
        }
        void unchanged(){helper.assertTrue(CityLifeService.cycle(level.getServer())==1&&level.getGameTime()==gameTime&&level.getDayTime()==dayTime,
                "Saved-day input remains fixed while native game and day clocks are unchanged");}
        @Override public void close(){
            level.getDataStorage().set("hunter_society",original);
            helper.assertTrue(HunterSocietySavedData.get(level)==original&&original.getSimulationCycle()==originalCycle
                            &&level.getGameTime()==gameTime&&level.getDayTime()==dayTime,
                    "Teardown restores the original native saved-data identity and cycle without changing world clocks");
        }
    }
    @SuppressWarnings("unchecked")
    private static final class Activation implements AutoCloseable {
        private final ServerLevel level;private final Map<ServerLevel,Boolean> active;private final Boolean previous;
        Activation(ServerLevel level)throws Exception {
            this.level=level;var field=ModernWorldServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
            active=(Map<ServerLevel,Boolean>)field.get(null);previous=active.put(level,true);
        }
        @Override public void close(){active.remove(level);if(previous!=null)active.put(level,previous);}
    }
}
