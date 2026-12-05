package com.huntersandgates.test;

import com.huntersandgates.transport.vehicle.RoadVehicleBackends;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exercises the provider seam with real native vehicle and passenger entities. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeTransportSeatGameTests {
    private NativeTransportSeatGameTests() {}

    @GameTest(template="empty",batch="huntersgates_native_road_seats",timeoutTicks=40)
    public static void nativeSeatSnapshotSurvivesDismountWithoutReleasingAnotherVehicle(GameTestHelper helper) {
        var level=helper.getLevel();
        var position=Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(2,2,2)));
        var seats=RoadVehicleBackends.forModel("huntersgates:city_bus");
        helper.assertTrue(seats!=null,"The original automobile provider is available through the shared road seam");
        var bus=seats.create(level,UUID.randomUUID(),"huntersgates:city_bus",position,0,false);
        var other=seats.create(level,UUID.randomUUID(),"huntersgates:city_bus",position.add(10,0,0),0,false);
        var first=EntityType.VILLAGER.create(level);
        var second=EntityType.VILLAGER.create(level);
        helper.assertTrue(first!=null&&second!=null,"Native passengers can be created");
        try {
            first.setPos(position);second.setPos(position);
            helper.assertTrue(seats.publish(bus)&&seats.publish(other)&&level.addFreshEntity(first)&&level.addFreshEntity(second),
                    "The actual vehicles and passenger bodies publish once");
            helper.assertTrue(seats.board(bus,first)&&seats.board(bus,second),"Both real actors enter the native bus seats");
            var snapshot=seats.occupants(bus);
            helper.assertTrue(snapshot.size()==2&&snapshot.contains(first)&&snapshot.contains(second)
                            &&seats.hasOccupant(bus,first)&&seats.hasOccupant(bus,second),
                    "The provider returns each actual actor exactly once");
            seats.dismount(other,first);
            helper.assertTrue(first.getVehicle()==bus&&seats.hasOccupant(bus,first),
                    "Releasing an unrelated vehicle does not detach this bus's passenger");
            for(var actor:snapshot)seats.dismount(bus,actor);
            helper.assertTrue(snapshot.size()==2&&seats.occupants(bus).isEmpty()&&!first.isPassenger()&&!second.isPassenger(),
                    "Iterating the original snapshot releases every native rider without skipping the second actor");
            helper.assertTrue(seats.board(other,first)&&!seats.hasOccupant(bus,first)&&seats.hasOccupant(other,first),
                    "Seat ownership follows the original actor into another real native body");
            seats.dismount(bus,first);
            helper.assertTrue(first.getVehicle()==other,"A stale body cannot release the actor from the new body");
            seats.dismount(other,first);
            helper.assertTrue(seats.capture(bus).getList("Passengers",10).isEmpty(),
                    "The saved native body cannot duplicate independent actor ownership");
            helper.succeed();
        } finally {
            if(first!=null)first.discard();
            if(second!=null)second.discard();
            seats.discard(bus);seats.discard(other);
        }
    }
}
