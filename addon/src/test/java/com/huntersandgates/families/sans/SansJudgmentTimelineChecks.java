package com.huntersandgates.families.sans;

import java.util.OptionalDouble;
import static com.huntersandgates.families.sans.SansJudgmentTimeline.*;

public final class SansJudgmentTimelineChecks {
    private static int assertions;
    private static void check(boolean valid) { assertions++; if (!valid) throw new AssertionError("Judgment check " + assertions); }
    private static void near(double actual, double expected) { check(Math.abs(actual - expected) < 1e-8); }
    private static void rejects(Runnable task) {
        boolean rejected = false;
        try { task.run(); } catch (IllegalArgumentException expected) { rejected = true; }
        check(rejected);
    }
    public static void main(String[] args) {
        assertions = 0;
        check(strikes().size() == 6);
        int[] commands = {34, 53, 72, 92, 111, 131};
        Direction[] directions = {Direction.LEFT, Direction.RIGHT, Direction.UP, Direction.DOWN, Direction.LEFT, Direction.RIGHT};
        int last = LIFT_END;
        for (int i = 0; i < strikes().size(); i++) {
            var s = strikes().get(i);
            check(s.index() == i && s.command() == commands[i] && s.direction() == directions[i]);
            check(s.command() > last && s.launch() - s.command() == 10 && s.impact() - s.launch() == 5);
            check(phase(s.command()) == Phase.COMMAND && phase(s.launch()) == Phase.THROW && phase(s.impact()) == Phase.IMPACT);
            near(travel(s, s.command()), 0); near(travel(s, s.launch()), 0); near(travel(s, s.impact()), 1);
            double previous = 0;
            for (int t = s.command(); t <= s.impact(); t++) {
                check(activeStrike(t).orElseThrow().equals(s));
                double fraction = travel(s,t); check(fraction >= previous && fraction <= 1); previous = fraction;
            }
            last = s.impact();
        }
        check(last < BLASTER_SUMMON && phase(BLASTER_SUMMON) == Phase.BLASTER_SUMMON);
        check(phase(BLASTER_FIRE) == Phase.BLASTER_FIRE && phase(AUTONOMOUS_FIRE) == Phase.AUTONOMOUS_FIRE);
        check(finale().direction() == Direction.DOWN && finale().command() == 209 && finale().launch() == 219 && finale().impact() == 224);
        check(phase(209) == Phase.COMMAND && phase(219) == Phase.THROW && phase(224) == Phase.IMPACT);
        check(phase(239) == Phase.RECOVERY && phase(240) == Phase.COMPLETE && activeStrike(240).isEmpty());
        check(activeStrike(-1).isEmpty());
        var origin = new Point(40, 64, -25);
        for (int i = 0; i < 360; i++) {
            var plane = new Plane(origin, Math.toRadians(i));
            var r = plane.direction(Direction.RIGHT); var l = plane.direction(Direction.LEFT);
            near(r.dot(r), 1); near(r.dot(l), -1);
            var start = origin.add(new Point(7, 3, -9)); var projected = plane.project(start);
            near(plane.project(projected).subtract(projected).dot(plane.project(projected).subtract(projected)), 0);
            for (var d : Direction.values()) {
                var v = plane.direction(d);
                var close = plane.destination(projected, d, OptionalDouble.of(.1), .9);
                near(close.subtract(projected).dot(v), 0);
                var surface = plane.destination(projected, d, OptionalDouble.of(12), .9);
                near(surface.subtract(projected).dot(v), 11.1);
                var air = plane.destination(projected, d, OptionalDouble.empty(), .9);
                near(air.subtract(projected).dot(v), 7.1);
                var roundtrip = plane.project(air).subtract(air); near(roundtrip.dot(roundtrip), 0);
            }
        }
        var plane = new Plane(origin, 0);
        rejects(() -> new Point(Double.NaN,0,0));
        rejects(() -> new Plane(origin, Double.POSITIVE_INFINITY));
        for (double invalid : new double[]{-1,13,Double.NaN,Double.POSITIVE_INFINITY}) {
            rejects(() -> plane.destination(origin,Direction.RIGHT,OptionalDouble.of(invalid),1));
            rejects(() -> plane.destination(origin,Direction.RIGHT,OptionalDouble.empty(),invalid));
        }
        System.out.println("Passed " + assertions + " choreography assertions");
    }
}
