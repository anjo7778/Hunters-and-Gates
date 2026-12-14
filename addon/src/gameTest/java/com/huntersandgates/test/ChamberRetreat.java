package com.huntersandgates.test;

import java.util.List;

/** Test player only. Rank directions in the known 32x32 trial room.
 * The native movement and collision checks still own every submitted step. */
final class ChamberRetreat {
    /** Optional S expedition only. Request one learned input for the current
     * visible body. Native payment, targeting, spacing and cooldowns still apply. */
    static String citadelInput(double distanceSquared,boolean transformed,java.util.function.Predicate<String> ready){
        if(!Double.isFinite(distanceSquared)||distanceSquared<0||distanceSquared>18*18)return null;
        if(distanceSquared<=8*8&&ready.test("monarch_iron_rebuke"))return "monarch_iron_rebuke";
        if(distanceSquared<=12*12&&!transformed&&ready.test("monarch_iron_manifestation"))return "monarch_iron_manifestation";
        if(distanceSquared<5*5&&ready.test("super_strength_1"))return "super_strength_1";
        if(ready.test("super_strength_2"))return "super_strength_2";
        return null;
    }

    /** 0b49b80ad took repeated hits at 3-5 blocks between defenses.
     * Use at most one reserve technique. Don't preempt the next main guard. */
    static String citadelCover(double distanceSquared,boolean transformed,boolean guarded,
                                int guardCooldown,java.util.function.Predicate<String> ready){
        if(!Double.isFinite(distanceSquared)||distanceSquared<0||distanceSquared>64
                ||guarded||guardCooldown<24)return null;
        if(!transformed&&ready.test("monarch_iron_manifestation"))return null;
        if(ready.test("reinforcement_2"))return "reinforcement_2";
        return ready.test("reinforcement_1")?"reinforcement_1":null;
    }

    // Original domains pulse at the next multiple of 20 in game time.
    // Only postpone the area input. Recheck everything on the next tick.
    // Never defer the first field twice or hold through an emergency.
    static boolean waitForAreaPulse(long now,int elapsed,double hp,double maxHp,double distanceSquared,int immunity){
        if(now<0||elapsed<0||elapsed>=20||!Double.isFinite(maxHp)||maxHp<=0||!(hp>maxHp*.5&&hp<=maxHp)
                ||!(distanceSquared>4&&distanceSquared<25)||immunity<0)return false;
        int delay=20-(int)(now%20);
        return delay>4||immunity>10+delay;
    }

    /** A mixed group can benefit from Ice control even when a susceptible
     * archer momentarily stands closest. Consider only the next pulse window. */
    static boolean preferMixedIce(double immuneDistanceSquared,boolean learned,int cooldown,int quote,double mana){
        return immuneDistanceSquared>=0 && immuneDistanceSquared<25 && learned
                && cooldown>=0 && cooldown<=20 && quote>0 && Double.isFinite(mana) && mana>=quote;
    }
    /** The opening Ice field in 16678135545 hit once before its ranged
     * opponent left. A healthy test player can wait at most one pulse for
     * company. This never defers the basic shot or single-target cast. */
    static boolean waitForOpeningGroup(int elapsed,double health,double maximum,boolean ranged,
                                       double distanceSquared,boolean secondThreat){
        return elapsed>=0 && elapsed<20 && ranged && !secondThreat
                && Double.isFinite(maximum) && maximum>0 && health>maximum*.75 && health<=maximum
                && distanceSquared>4 && distanceSquared<25;
    }
    /** At critical health, waiting to fund a later area cast leaves an
     * active archer uncontested. Only prefer the existing basic input.
     * Never lowers a paid reserve or claims the input can hit. */
    static boolean sprintFromContact(int food,double distanceSquared,boolean visible,boolean sprinting){
        // A short hysteresis band avoids alternating start/stop at the same edge.
        return visible&&food>6&&food<=20&&Double.isFinite(distanceSquared)&&distanceSquared>=0
                &&distanceSquared<(sprinting?25:16);
    }
    static boolean urgentBasic(double hp,double max,boolean archer,boolean attacking,double distanceSquared) {
        return Double.isFinite(hp)&&Double.isFinite(max)&&max>0&&hp>0&&hp<=max*.20
                && archer&&attacking&&distanceSquared>=0&&distanceSquared<=18*18;
    }
    /** Native Job replay 16665183889. Do not wait for an unaffordable
     * control cast while a visible melee attacker is already in reach.
     * The ordinary learned basic still has its own ray, spacing and timers. */
    static boolean cornered(double hp,double max,boolean attacking,double distanceSquared,double mana,int quote) {
        return Double.isFinite(hp)&&Double.isFinite(max)&&hp>0&&max>0&&hp<=max*.10
                && attacking&&distanceSquared>=0&&distanceSquared<=9
                && mana>=0&&mana<quote;
    }
    /** At 1432, 1444 and 1456 in 16697479840 the same knight still had
     * 6.17 HP. Keep a normal basic available instead of spending three
     * quotes on an unchanged target just before the next area input. */
    static boolean preferBasicOnRepeat(boolean sameBody,int elapsed,double priorHp,double hp,
                                       boolean domainLearned,int cooldown,int basicCooldown){
        return sameBody&&elapsed>=0&&elapsed<40&&Double.isFinite(hp)&&hp>0&&hp==priorHp
                &&domainLearned&&cooldown>0&&cooldown<=40&&basicCooldown==0;
    }

    /** Pilot input pacing only. On e4b3ef062 every one of the last
     * 69 gaps was shorter than the native 40-tick mana refresh delay.
     * Withhold basics for one bounded recovery opportunity. Re-arm after
     * two quotes or give a stalled actor a chance to attack again. */
    static final class BasicRespite {
        private long until=-1, retryAt=-1;
        boolean hold(long now,boolean learned,double mana,double capacity,int quote,double targetHp) {
            if(!learned||now<0||!Double.isFinite(mana)||!Double.isFinite(capacity)||mana<0
                    ||quote<=0||capacity<quote||!Double.isFinite(targetHp)||targetHp<=5){
                until=-1;
                return false;
            }
            if(mana>=Math.min(capacity,2L*quote)){
                until=retryAt=-1;
                return false;
            }
            if(now<until)return true;
            if(mana>=quote||now<retryAt)return false;
            until=now+100;
            retryAt=until+24;
            return true;
        }
    }
    record Point(double x, double z) {
        Point along(Point direction, double distance) {
            return new Point(x + direction.x * distance, z + direction.z * distance);
        }
        double clearance() {
            return Math.min(Math.min(x, 32 - x), Math.min(z, 32 - z)) - 1.3;
        }
        // Forward distance to the first chamber boundary, capped at a
        // short planning horizon. This ranks headings, never moves a body.
        double runway(Point heading) {
            return Math.min(9, Math.min(boundary(x, heading.x), boundary(z, heading.z)));
        }
        private static double boundary(double position, double direction) {
            if (Math.abs(direction) < 1e-9) return Double.POSITIVE_INFINITY;
            return (direction > 0 ? 30.7 - position : position - 1.3) / Math.abs(direction);
        }
        double cornerDistance() {
            return Math.hypot(Math.min(x,32-x),Math.min(z,32-z));
        }
        double nearestSquared(List<Point> bodies) {
            double nearest = Double.POSITIVE_INFINITY;
            for (Point body : bodies) {
                double dx = x - body.x, dz = z - body.z;
                nearest = Math.min(nearest, dx * dx + dz * dz);
            }
            return nearest;
        }
    }

    // Preserve a chosen side across repeated blocked approaches instead of
    // alternating in place at a corner. Only accepts the real movement
    // predicate. True means a packet was submitted, never proof of movement.
    static final class Approach {
        private Object target;
        private int side=1, lastAge=-1;
        private Point previous;
        private boolean submitted;

        boolean step(int age,Object body,Point origin,Point goal,boolean blind,
                     java.util.function.Predicate<Point> submit) {
            double x=goal.x-origin.x, z=goal.z-origin.z, length=Math.hypot(x,z);
            if(body==null||!Double.isFinite(length)||length<.2)return false;
            if(lastAge==age)return false;
            if(target!=body||age!=lastAge+1){side=1;previous=null;submitted=false;}
            boolean stuck=submitted&&previous!=null&&Math.hypot(origin.x-previous.x,origin.z-previous.z)<.01;
            previous=origin;lastAge=age;target=body;submitted=false;
            var heading=new Point(x/length,z/length);
            if(!blind&&!stuck&&submit.test(heading))return submitted=true;
            // Six bounded alternatives. A failed physical check issues no packet.
            for(int sign:new int[]{side,-side}){
                for(int i=1;i<=3;i++){
                    double angle=sign*i*Math.PI/4;
                    var next=new Point(heading.x*Math.cos(angle)-heading.z*Math.sin(angle),
                            heading.x*Math.sin(angle)+heading.z*Math.cos(angle));
                    if(submit.test(next)){side=sign;return submitted=true;}
                }
            }
            return false;
        }
    }

    /** A wall can stop the player short of four blocks even with both
     * hostiles centered and stationary. Observe consecutive real ticks,
     * never extrapolate a hit or use the sample as a targeting permission. */
    static final class BreathOpening {
        private Object first, second;
        private Point priorNear, priorFar;
        private int at, steady;

        boolean ready(int age, Object a, Object b, Point near, Point far) {
            double nearSq = near.x * near.x + near.z * near.z;
            double farSq = far.x * far.x + far.z * far.z;
            boolean continuous = age == at + 1 && a == first && b == second
                    && stationary(near, priorNear) && stationary(far, priorFar);
            first = a;
            second = b;
            at = age;
            priorNear = near;
            priorFar = far;
            steady = continuous ? Math.min(24, steady + 1) : 0;
            if (!Double.isFinite(nearSq + farSq) || a == null || b == null || a == b) return false;
            if (nearSq >= 16 && farSq >= 16) return true;
            double dot=near.x * far.x + near.z * far.z;
            if(steady >= 4 && nearSq >= 4 && farSq >= 4 && dot >= .9 * Math.sqrt(nearSq * farSq))return true;
            // 16686026116: the same two opponents pinned the actor against
            // the corner from ticks 680 to 740. Try aiming in place after
            // one charge window of steady close contact. The caller still
            // checks both actual 3D cone rays, loaded sight and paid outcomes.
            return steady >= 24 && nearSq >= 1 && farSq >= 1 && nearSq < 4 && farSq < 4
                    && dot >= .75 * Math.sqrt(nearSq * farSq);
        }
        private static boolean stationary(Point now, Point before) {
            return before != null && Math.hypot(now.x - before.x, now.z - before.z) <= .02;
        }
    }

    static final double STEP = .24;
    private static final double LOOKAHEAD = 4;
    private static final Point[] HEADINGS = new Point[16];
    static {
        for (int i = 0; i < HEADINGS.length; i++) {
            double angle = i * Math.PI * 2 / HEADINGS.length;
            HEADINGS[i] = new Point(Math.cos(angle), Math.sin(angle));
        }
    }

    /** Open space after a swing, then let the original native reach
     * and sight decisions determine whether another approach is needed. */
    static boolean breakContact(int ticksSinceAttack, double distanceSquared) {
        if (ticksSinceAttack < 0 || !Double.isFinite(distanceSquared) || distanceSquared < 0) return false;
        double radius = ticksSinceAttack < 15 ? 4.5 : 2.8;
        return distanceSquared < radius * radius;
    }

    static boolean spaceDuringSwing(int ticksSinceAttack,double distanceSquared) {
        return ticksSinceAttack<20 && breakContact(ticksSinceAttack,distanceSquared);
    }

    static Point steer(Point origin, List<Point> originals) {
        if (originals.isEmpty() || originals.size() > 8 || origin.clearance() < 0) return null;
        // The open center normally uses a straight retreat. A group already
        // in melee range can flank that heading even far from every wall.
        if (origin.clearance() > LOOKAHEAD * 2) {
            int close = 0;
            for (Point body : originals) {
                if (Math.hypot(body.x - origin.x, body.z - origin.z) < 2.8) close++;
            }
            if (close < 3) return null;
        }
        double current = origin.nearestSquared(originals);
        double best = Double.NEGATIVE_INFINITY;
        Point chosen = null;
        for (Point direction : HEADINGS) {
            Point step = origin.along(direction, STEP);
            double closest = step.nearestSquared(originals);
            if (step.clearance() < 0 || !(closest > current + 1e-7)) continue;
            // A straight retreat can be legal this tick and still lead into a
            // corner. Prefer room to turn while that option is still open.
            Point projected = origin.along(direction, LOOKAHEAD);
            double score = Math.sqrt(projected.nearestSquared(originals))
                    + Math.min(LOOKAHEAD, projected.clearance()) * 1.4
                    + origin.runway(direction) * 1.6
                    // Two long lanes can be equally safe now, yet only
                    // one of them leaves space to turn past a second wall.
                    + Math.min(12,projected.cornerDistance());
            if (score > best) {
                best = score;
                chosen = direction;
            }
        }
        return chosen;
    }
}
