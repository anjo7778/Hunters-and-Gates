package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.ui.CityTerminalNetwork;
import com.huntersandgates.city.ui.CityTerminalPortal;
import com.huntersandgates.citylife.CityLifeCodec;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Terminal rental transactions over disposable facilities. An explicit saved
 * expiry input exercises the deadline boundary without advancing either clock;
 * native save/load below is serialization coverage, not a process rejoin. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyRentalTerminalGameTests {
    private static final String BATCH="society_rental_terminal";

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void rentalTerminalRetainedExpiredLeaseRentsAgainThroughOriginalOwner(GameTestHelper helper)throws Exception {
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true);
                var previous=TestHunters.unawakened(helper);var next=TestHunters.unawakened(helper)) {
            fixture.registerPlayer(previous.player);fixture.registerPlayer(next.player);
            previous.state().golds=1_000;next.state().golds=1_000;
            previous.player.setPos(Vec3.atCenterOf(fixture.hotel.entrance()));
            next.player.setPos(Vec3.atCenterOf(fixture.hotel.entrance()));
            var server=fixture.level.getServer();long cycle=CityLifeService.cycle(server),tick=fixture.level.getGameTime();
            String id=fixture.hotel.id();var initial=fixture.state.property(id);long fee=initial.nightlyRent();
            helper.assertTrue(fee==30&&CityLifeService.rent(previous.player,id,1,initial.version()).ok()
                            &&PlayerGuildFunds.balance(previous.player)==1_000-fee,
                    "The original owner charges the existing hotel fee for the previous tenant's real rental");

            // Saved-state fixture input: this retained lease has reached its deadline at
            // the unchanged current society cycle. This does not simulate a day elapsing.
            var deadline=CityLifeState.Property.class.getDeclaredField("rentalUntil");deadline.setAccessible(true);
            deadline.setLong(initial,cycle);
            long version=initial.version();
            var loaded=(SocietyServicesCarrier)(Object)NativeSocietyCityLifeGameTests.load(
                    fixture.data.save(new CompoundTag(),fixture.level.registryAccess()),fixture.level.registryAccess());
            var restored=loaded.hg$getServices().cityLife();var property=restored.property(id);
            helper.assertTrue(previous.player.getUUID().equals(property.renter())&&property.rentalUntil()==cycle
                            &&property.version()==version&&property.nightlyRent()==fee,
                    "The native checkpoint preserves the expired renter, exact deadline, revision and original rent");
            fixture.carrier.hg$setServices(loaded.hg$getServices());

            String beforeRead=CityLifeCodec.encode(restored);long publicBefore=restored.publicBalance(property.country());
            long previousGold=PlayerGuildFunds.balance(previous.player),nextGold=PlayerGuildFunds.balance(next.player);
            var page=read(next.player,fixture.hotel);
            var action=page.rows().stream().flatMap(row->row.actions().stream())
                    .filter(candidate->candidate.verb().equals("rent_property")).findFirst().orElse(null);
            helper.assertTrue(action!=null&&action.value().equals("1")&&action.label().contains(Long.toString(fee)),
                    "A retained renter at the expiry boundary does not hide the terminal's ordinary one-day offer");
            helper.assertTrue(beforeRead.equals(CityLifeCodec.encode(restored))
                            &&PlayerGuildFunds.balance(previous.player)==previousGold&&PlayerGuildFunds.balance(next.player)==nextGold,
                    "Showing an expired lease neither clears its saved identity nor moves either tenant's gold");
            var rented=act(next.player,page,action);
            helper.assertTrue(rented.message().contains("Rental access lasts until society day ")
                            &&next.player.getUUID().equals(property.renter())&&property.rentalUntil()==cycle+1
                            &&property.version()==version+1&&PlayerGuildFunds.balance(next.player)==nextGold-fee
                            &&PlayerGuildFunds.balance(previous.player)==previousGold
                            &&restored.publicBalance(property.country())==publicBefore+fee,
                    "The displayed action replaces the expired tenant and pays exactly one original fee into the existing public account");
            helper.assertTrue(CityLifeService.carriesCurrentKeycard(next.player,property)
                            &&!CityLifeService.explicitKeycardAccess(previous.player,property),
                    "The new lease supplies its original keycard authority without retaining the expired tenant's named access");
            var saved=CityLifeCodec.decode(CityLifeCodec.encode(restored)).property(id);
            helper.assertTrue(saved.renter().equals(next.player.getUUID())&&saved.rentalUntil()==cycle+1
                            &&saved.version()==version+1&&saved.nightlyRent()==fee,
                    "The replacement renter, deadline, revision and fee survive the original city codec");
            String afterRental=CityLifeCodec.encode(restored);
            act(next.player,page,action);
            helper.assertTrue(afterRental.equals(CityLifeCodec.encode(restored))&&PlayerGuildFunds.balance(next.player)==nextGold-fee,
                    "Replaying the old terminal revision cannot pay twice or extend the new lease");
            helper.assertTrue(CityLifeService.cycle(server)==cycle&&fixture.level.getGameTime()==tick,
                    "The regression never advances the society or native game clock");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void rentalTerminalActiveLeaseHidesRentAndRejectsForgedRequest(GameTestHelper helper)throws Exception {
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true);
                var tenant=TestHunters.unawakened(helper);var stranger=TestHunters.unawakened(helper)) {
            fixture.registerPlayer(tenant.player);fixture.registerPlayer(stranger.player);
            tenant.state().golds=1_000;stranger.state().golds=1_000;
            tenant.player.setPos(Vec3.atCenterOf(fixture.hotel.entrance()));
            stranger.player.setPos(Vec3.atCenterOf(fixture.hotel.entrance()));
            var server=fixture.level.getServer();long cycle=CityLifeService.cycle(server),tick=fixture.level.getGameTime();
            String id=fixture.hotel.id();var property=fixture.state.property(id);long fee=property.nightlyRent();
            helper.assertTrue(CityLifeService.rent(tenant.player,id,2,property.version()).ok()
                            &&property.rentalUntil()==cycle+2&&PlayerGuildFunds.balance(tenant.player)==1_000-2*fee,
                    "An actual paid two-day lease establishes the occupied hotel through the unchanged rental owner");
            var tenantPage=read(tenant.player,fixture.hotel);var strangerPage=read(stranger.player,fixture.hotel);
            helper.assertTrue(noRent(tenantPage)&&noRent(strangerPage),
                    "An active lease offers neither a second rental to its tenant nor a competing rental to another player");
            String before=CityLifeCodec.encode(fixture.state);long strangerGold=PlayerGuildFunds.balance(stranger.player);
            long tenantGold=PlayerGuildFunds.balance(tenant.player),publicBefore=fixture.state.publicBalance(property.country());
            var forged=new CityTerminalNetwork.Action("Forged rent","rent_property","","1");
            var rejected=act(stranger.player,strangerPage,forged);
            helper.assertTrue(rejected.message().contains("Choose an available furnished rental")
                            &&before.equals(CityLifeCodec.encode(fixture.state))
                            &&PlayerGuildFunds.balance(stranger.player)==strangerGold
                            &&PlayerGuildFunds.balance(tenant.player)==tenantGold
                            &&fixture.state.publicBalance(property.country())==publicBefore,
                    "A forged terminal action with the current revision still cannot replace or charge against an active lease");
            helper.assertTrue(!CityLifeService.rent(stranger.player,id,1,property.version()).ok()
                            &&before.equals(CityLifeCodec.encode(fixture.state))&&PlayerGuildFunds.balance(stranger.player)==strangerGold,
                    "The original service independently rejects the same occupied rental without economic mutation");
            var retained=CityLifeCodec.decode(before).property(id);
            helper.assertTrue(tenant.player.getUUID().equals(retained.renter())&&retained.rentalUntil()==cycle+2
                            &&retained.version()==property.version(),
                    "The active tenant and exact deadline remain durable rather than being cleared to create a listing");
            helper.assertTrue(CityLifeService.cycle(server)==cycle&&fixture.level.getGameTime()==tick,
                    "Occupied-lease rejection does not accelerate either clock");
        }
        helper.succeed();
    }

    private static CityTerminalNetwork.Snapshot read(ServerPlayer player,InfrastructurePlan.Facility facility) {
        return CityTerminalPortal.handle(player,new CityTerminalNetwork.Request(0,facility.id(),CityTerminalNetwork.Section.PROPERTY,0,"read","","",0));
    }

    private static CityTerminalNetwork.Snapshot act(ServerPlayer player,CityTerminalNetwork.Snapshot page,CityTerminalNetwork.Action action) {
        return CityTerminalPortal.handle(player,new CityTerminalNetwork.Request(0,page.facility(),page.section(),page.offset(),
                action.verb(),action.target(),action.value(),page.revision()));
    }

    private static boolean noRent(CityTerminalNetwork.Snapshot page) {
        return page.rows().stream().flatMap(row->row.actions().stream()).noneMatch(action->action.verb().equals("rent_property"));
    }
}
