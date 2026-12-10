package com.huntersandgates.test;

import com.huntersandgates.transport.service.MtrNativeAdapter;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.mtr.core.data.ClientData;
import org.mtr.core.data.PathData;
import org.mtr.core.data.Position;
import org.mtr.core.data.Rail;
import org.mtr.core.data.RailMath;
import org.mtr.core.data.TransportMode;
import org.mtr.core.serializer.JsonReader;
import org.mtr.libraries.com.google.gson.JsonObject;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;

/** Actual pinned PathData/Rail constructors and the loaded production mixins. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeTransportFallbackRailGeometryGameTests {
    private static final String BATCH = "huntersgates_native_mtr_fallback_geometry";

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void missingClientRailReusesOnlyNativeImmutableMath(GameTestHelper helper) throws Exception {
        Method originalFallback = PathData.class.getDeclaredMethod("defaultRail");
        originalFallback.setAccessible(true);
        for (Position end : List.of(new Position(512, 64, 0), new Position(512, 384, 0),
                new Position(-512, 96, -512))) {
            var from = new Position(0, 64, 0);
            var path = path(from, end);
            var data = new ClientData();
            path.getPositionAndTiltAngle(data, 0);
            Rail first = path.getRail();
            Rail reference = (Rail) originalFallback.invoke(path); // Outside the scoped writePathCache branch.
            helper.assertTrue(first != reference && first.railMath != reference.railMath,
                    "The comparison uses an independent original native constructor");
            for (int i = 0; i <= 32; i++) {
                double distance = reference.railMath.getLength() * i / 32;
                path.getPositionAndTiltAngle(data, distance);
                Rail next = path.getRail();
                helper.assertTrue(next != first && next.railMath == first.railMath,
                        "Each missing lookup constructs a fresh mutable Rail but reuses its immutable native math");
                sameGeometry(helper, next.railMath, reference.railMath, distance);
                first = next;
            }
            helper.assertTrue(longField(path, "getRailCacheCooldown") == 0,
                    "Missing real rails keep the exact original zero cooldown and next-call lookup");
            helper.assertTrue(field(first, "preBlockedVehicleIds") != field(reference, "preBlockedVehicleIds")
                            && field(first, "manualBlockColors") != field(reference, "manualBlockColors"),
                    "Native mutable reservation and manual-signal collections remain private to each Rail");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void anArrivingRealRailReplacesTheFallbackOnTheVeryNextLookup(GameTestHelper helper) throws Exception {
        var from = new Position(0, 64, 0);
        var to = new Position(256, 64, 0);
        var path = path(from, to);
        var data = new ClientData();
        path.getPositionAndTiltAngle(data, 10);
        Rail fallback = path.getRail();
        var real = MtrNativeAdapter.straight(from, to, TransportMode.TRAIN, true, false);
        var row = new Object2ObjectOpenHashMap<Position, Rail>();
        row.put(to, real);
        data.positionsToRail.put(from, row);
        long before = System.currentTimeMillis();
        path.getPositionAndTiltAngle(data, 10);
        long after = System.currentTimeMillis(), cooldown = longField(path, "getRailCacheCooldown");
        helper.assertTrue(path.getRail() == real && real != fallback,
                "The original authoritative rail lookup runs even when fallback geometry was cached");
        helper.assertTrue(cooldown >= before + 1000 && cooldown <= after + 1999,
                "Only the original successful real-rail branch sets its native randomized cooldown");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void nativeSpeedUpdatesKeepFreshRailStateAndIndependentPathGeometry(GameTestHelper helper) {
        var from = new Position(0, 64, 0);
        var to = new Position(256, 64, 0);
        var path = path(from, to);
        var data = new ClientData();
        path.getPositionAndTiltAngle(data, 10);
        Rail first = path.getRail();
        var update = new JsonObject();
        update.addProperty("speedLimit", 75);
        path.updateData(new JsonReader(update));
        path.getPositionAndTiltAngle(data, 10);
        Rail next = path.getRail();
        helper.assertTrue(next != first && next.railMath == first.railMath,
                "A native speed update does not reuse the mutable Rail or rebuild identical geometry");
        helper.assertTrue(next.speedLimit1MetersPerMillisecond == org.mtr.core.tool.Utilities.kilometersPerHourToMetersPerMillisecond(75)
                        && next.speedLimit1MetersPerMillisecond != first.speedLimit1MetersPerMillisecond,
                "The original fallback constructor observes the current native speed limit");
        var different = path(from, new Position(512, 384, 0));
        different.getPositionAndTiltAngle(data, 10);
        helper.assertTrue(different.getRail().railMath != next.railMath,
                "A new native PathData has its own bounded geometry, without stale endpoint reuse");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void authoritativeServerFallbacksKeepTheirOriginalConstructionPath(GameTestHelper helper) {
        var path = path(new Position(1_290_000, 64, 0), new Position(1_290_512, 64, 0));
        var simulator = MtrNativeAdapter.simulator(helper.getLevel()).orElseThrow();
        path.getPositionAndTiltAngle(simulator, 10);
        Rail first = path.getRail();
        path.getPositionAndTiltAngle(simulator, 20);
        helper.assertTrue(first != path.getRail() && first.railMath != path.getRail().railMath,
                "Only ClientData fallback construction is scoped; server-native geometry remains untouched");
        helper.succeed();
    }

    private static PathData path(Position from, Position to) {
        Rail rail = MtrNativeAdapter.straight(from, to, TransportMode.TRAIN, false, false);
        return new PathData(rail, 0, 0, 0, from, to);
    }

    private static void sameGeometry(GameTestHelper helper, RailMath actual, RailMath original, double distance) {
        helper.assertTrue(Double.doubleToLongBits(actual.getLength()) == Double.doubleToLongBits(original.getLength())
                        && actual.minX == original.minX && actual.maxX == original.maxX
                        && actual.minY == original.minY && actual.maxY == original.maxY
                        && actual.minZ == original.minZ && actual.maxZ == original.maxZ,
                "Native extent and length match the independent original constructor exactly");
        for (boolean reversed : new boolean[]{false, true}) {
            var a = actual.getPosition(distance, reversed);
            var b = original.getPosition(distance, reversed);
            helper.assertTrue(Double.doubleToLongBits(a.x()) == Double.doubleToLongBits(b.x())
                            && Double.doubleToLongBits(a.y()) == Double.doubleToLongBits(b.y())
                            && Double.doubleToLongBits(a.z()) == Double.doubleToLongBits(b.z())
                            && Double.doubleToLongBits(actual.getTiltAngle(distance, reversed))
                                == Double.doubleToLongBits(original.getTiltAngle(distance, reversed)),
                    "Every original forward/reversed pose and tilt remains byte-equivalent");
        }
    }

    private static Object field(Object value, String name) throws Exception {
        Field field = value.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(value);
    }
    private static long longField(Object value, String name) throws Exception { return (Long) field(value, name); }
}
