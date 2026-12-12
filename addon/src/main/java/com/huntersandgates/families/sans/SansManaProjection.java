package com.huntersandgates.families.sans;

/** Read-only mapping of the existing server-owned stage health modifier.
 * This is a client mana projection, never a qualification or progression owner. */
final class SansManaProjection {
    private SansManaProjection() {}

    static double bonus(double stageHealthAmount) {
        if(stageHealthAmount==.10)return .10;
        if(stageHealthAmount==.20)return .20;
        if(stageHealthAmount==.30)return .25;
        return 0;
    }
}
