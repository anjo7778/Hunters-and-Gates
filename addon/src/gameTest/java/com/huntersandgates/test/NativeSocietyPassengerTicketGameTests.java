package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.ui.CityTerminalNetwork;
import com.huntersandgates.city.ui.CityTerminalPortal;
import com.huntersandgates.transport.service.TransportCodec;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.TransportState.*;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native terminal projection only. Disposable facilities, ticket records and
 * completed-leg state are explicit inputs. These checks do not establish paid
 * purchases, physical passenger movement, generated routes or world rejoin. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyPassengerTicketGameTests {
    private static final String BATCH="society_passenger_tickets";

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void passengerTicketProjectionUsesCurrentTransferWithoutChangingNativeWalletOrProgress(GameTestHelper helper)throws Exception {
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true);var traveler=TestHunters.unawakened(helper)) {
            traveler.state().golds=500;
            var state=TransportService.state(fixture.level.getServer());var actor=new Actor(ActorKind.PLAYER,traveler.player.getUUID());
            long now=TransportService.clock(fixture.level.getServer());
            var first=route("fixture/passenger/first",fixture.home,fixture.hotel,5);
            var second=route("fixture/passenger/second",fixture.hotel,fixture.shop,7);
            state.register(first);state.register(second);
            var ticket=state.book(UUID.randomUUID(),actor,Purpose.PERSONAL,List.of(first,second),now,"");
            UUID vehicle=vehicle(state,fixture.home.id());
            // Seed a saved transfer through its owner; no physical ride is claimed.
            helper.assertTrue(state.materialize(ticket.id(),vehicle,now)&&state.arrivePhysical(ticket.id(),vehicle,now),
                    "Explicit completed-leg input produces a saved transfer for terminal projection");
            var saved=TransportCodec.encode(state);long gold=PlayerGuildFunds.balance(traveler.player);
            traveler.player.setPos(Vec3.atCenterOf(fixture.home.terminal()));var remotePosition=traveler.player.position();
            var remote=read(traveler.player,fixture.home,0);var row=remote.rows().getFirst();
            helper.assertTrue(row.title().contains("Transfer")&&row.title().contains("leg 2/2")
                            &&row.lines().getFirst().equals("Next: "+fixture.shop.address()+" (destination)"),
                    "The terminal presents the saved current leg and its next destination");
            String coordinates=fixture.hotel.entrance().getX()+", "+fixture.hotel.entrance().getY()+", "+fixture.hotel.entrance().getZ();
            helper.assertTrue(row.lines().get(1).equals("Board: "+fixture.hotel.address()+" · "+coordinates)
                            &&row.actions().stream().anyMatch(a->a.verb().equals("navigate")&&a.target().equals(fixture.hotel.id()))
                            &&row.actions().stream().noneMatch(a->a.verb().equals("board")),
                    "A transfer directs the traveler to its current departure, not the original home");
            helper.assertTrue(saved.equals(TransportCodec.encode(state))&&gold==PlayerGuildFunds.balance(traveler.player)
                            &&remotePosition.equals(traveler.player.position()),
                    "Reading the transfer leaves ticket state, native gold and the player's position unchanged");
            traveler.player.setPos(Vec3.atCenterOf(fixture.hotel.terminal()));var localPosition=traveler.player.position();
            var local=read(traveler.player,fixture.hotel,0).rows().getFirst();
            helper.assertTrue(local.actions().stream().anyMatch(a->a.verb().equals("board"))==ModList.get().isLoaded("automobility")
                            &&local.actions().stream().anyMatch(a->a.verb().equals("cancel_ticket")&&a.target().equals(ticket.id().toString()))
                            &&local.actions().stream().noneMatch(a->a.verb().equals("navigate")),
                    "At the current departure, boarding visibility follows the installed road provider and cancellation keeps the original ticket");
            helper.assertTrue(saved.equals(TransportCodec.encode(state))&&gold==PlayerGuildFunds.balance(traveler.player)
                            &&localPosition.equals(traveler.player.position())&&state.revenue(0)==5&&state.trip(ticket.id()).refundable()==7,
                    "Refreshing the local ticket neither completes the second leg nor changes its escrow or native wallet");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void passengerTicketProjectionHistoryExposesOnlyThisPlayersPersonalOutcomes(GameTestHelper helper)throws Exception {
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true);var traveler=TestHunters.unawakened(helper)) {
            traveler.state().golds=500;traveler.player.setPos(Vec3.atCenterOf(fixture.home.terminal()));
            var state=TransportService.state(fixture.level.getServer());var actor=new Actor(ActorKind.PLAYER,traveler.player.getUUID());
            long now=TransportService.clock(fixture.level.getServer());
            var arrived=route("fixture/passenger/arrival",fixture.home,fixture.hotel,5);state.register(arrived);
            var ticket=state.book(UUID.randomUUID(),actor,Purpose.PERSONAL,List.of(arrived),now,"");
            UUID vehicle=vehicle(state,fixture.home.id());
            helper.assertTrue(state.materialize(ticket.id(),vehicle,now)&&state.arrivePhysical(ticket.id(),vehicle,now),
                    "Explicit terminal outcome is a projection input, not evidence of a physical journey");
            cancel(helper,state,actor,Purpose.PERSONAL,route("fixture/passenger/cancel",fixture.home,fixture.shop,7),now);
            cancel(helper,state,actor,Purpose.FREIGHT,route("fixture/passenger/freight",fixture.home,fixture.workshop,13),now);
            cancel(helper,state,new Actor(ActorKind.PLAYER,UUID.randomUUID()),Purpose.PERSONAL,
                    route("fixture/passenger/foreign",fixture.home,fixture.hospital,17),now);
            cancel(helper,state,new Actor(ActorKind.HUNTER,actor.id()),Purpose.PERSONAL,
                    route("fixture/passenger/other-kind",fixture.home,fixture.school,19),now);
            var saved=TransportCodec.encode(state);long gold=PlayerGuildFunds.balance(traveler.player);var position=traveler.player.position();
            // Three transport-choice rows precede the personal outcome rows.
            var history=read(traveler.player,fixture.home,3);
            helper.assertTrue(history.total()==5&&history.rows().size()==2
                            &&history.rows().stream().map(CityTerminalNetwork.Row::title).collect(Collectors.toSet())
                            .equals(Set.of("Recorded arrival","Recorded cancellation"))
                            &&history.rows().stream().map(r->r.lines().getFirst()).collect(Collectors.toSet())
                            .equals(Set.of("Destination: "+fixture.hotel.address(),"Destination: "+fixture.shop.address()))
                            &&history.rows().stream().allMatch(r->r.actions().isEmpty()),
                    "Only this exact player's personal arrival and cancellation appear; freight and other actors remain private");
            helper.assertTrue(saved.equals(TransportCodec.encode(state))&&gold==PlayerGuildFunds.balance(traveler.player)
                            &&position.equals(traveler.player.position()),
                    "Reading historical outcomes cannot pay refunds, replay a journey or move the traveler");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void passengerTicketProjectionClampsStalePageBeforeEvaluatingItsDestination(GameTestHelper helper)throws Exception {
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true,FacilityKind.BUS_STOP,FacilityKind.BUS_TERMINAL);
                var traveler=TestHunters.unawakened(helper)) {
            traveler.state().golds=500;traveler.player.setPos(Vec3.atCenterOf(fixture.home.terminal()));
            long gold=PlayerGuildFunds.balance(traveler.player);var position=traveler.player.position();
            var page=read(traveler.player,fixture.home,16384);
            helper.assertTrue(page.total()==5&&page.offset()==4&&page.rows().size()==1,
                    "Stale requested offset clamps to the real final destination after the three transport-choice rows");
            var row=page.rows().getFirst();
            helper.assertTrue(row.title().startsWith("Bus terminal")&&!row.lines().isEmpty()&&row.lines().stream().noneMatch(String::isBlank),
                    "The returned destination has an evaluated quote or unavailable reason instead of an off-page placeholder");
            helper.assertTrue(gold==PlayerGuildFunds.balance(traveler.player)&&position.equals(traveler.player.position())
                            &&TransportService.state(fixture.level.getServer()).trips().isEmpty(),
                    "Requesting a clamped page does not purchase a ticket or move the traveler");
        }
        helper.succeed();
    }

    private static CityTerminalNetwork.Snapshot read(ServerPlayer player,InfrastructurePlan.Facility terminal,int offset) {
        return CityTerminalPortal.handle(player,new CityTerminalNetwork.Request(0,terminal.id(),CityTerminalNetwork.Section.TRAVEL,offset,"read","","",0));
    }
    private static Route route(String id,InfrastructurePlan.Facility from,InfrastructurePlan.Facility to,long fare) {
        return new Route(id,from.id(),to.id(),Mode.BUS,from.countryId(),100,fare,10,1,ServiceStatus.READY,"explicit_terminal_projection_fixture",List.of());
    }
    private static UUID vehicle(TransportState state,String origin) {
        UUID id=UUID.randomUUID();
        state.registerVehicle(new Vehicle(id,new Actor(ActorKind.PUBLIC,new UUID(0,1)),"huntersgates:city_bus",origin,
                VehicleStatus.STORED,UUID.randomUUID(),null,null,-1,0,true,Set.of(),0,100,""));
        return id;
    }
    private static void cancel(GameTestHelper helper,TransportState state,Actor actor,Purpose purpose,Route route,long now) {
        state.register(route);var ticket=state.book(UUID.randomUUID(),actor,purpose,List.of(route),now,purpose==Purpose.FREIGHT?"fixture-parcel":"");
        helper.assertTrue(state.cancel(actor,ticket.id(),now),"Explicit cancelled ticket input is prepared for the terminal history projection");
    }
}
