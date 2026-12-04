package com.huntersandgates.bestiary;

import java.util.Map;

/** Three source-backed pilot timing profiles. Values are provisional, not measured hit frames. */
public final class MonsterPilotProfiles {
    public record Pilot(String id, String threatClass, String idleClip, String moveClip,
                        String attackClip, String hitClip, String deathClip,
                        int sourceAttackTicks, MonsterAttackCycle.Profile attack, boolean flying) {
        public Pilot {
            if (attack.duration() != sourceAttackTicks) {
                throw new IllegalArgumentException("Attack state duration must match source clip");
            }
        }
    }

    public static final Map<String, Pilot> ALL = Map.of(
        "green_slime", new Pilot("green_slime", "E", "Idle", "Walk", "Bite_Front",
            "HitRecieve", "Death", 8, new MonsterAttackCycle.Profile(3, 4, 12), false),
        "orc_warrior", new Pilot("orc_warrior", "C", "Idle", "Walk", "Weapon",
            "HitReact", "Death", 18, new MonsterAttackCycle.Profile(8, 9, 16), false),
        "young_dragon", new Pilot("young_dragon", "A", "Flying_Idle", "Fast_Flying", "Headbutt",
            "HitReact", "Death", 24, new MonsterAttackCycle.Profile(12, 11, 24), true)
    );

    private MonsterPilotProfiles() {}
}
