package com.huntersandgates.integration;

import java.util.Set;

/** An active action owns the full body unless it is ordinary locomotion or
 * input readiness. Unknown future active actions conservatively own the body.
 * Inactive actions are never passed here. */
public final class TraversalCastPolicy {
    private static final Set<String> COMPATIBLE=Set.of("FastRun","FastSwim","BreakfallReady","QuickTurn");
    private TraversalCastPolicy(){}
    public static boolean ownsFullBody(String activeAction){
        return activeAction==null||!COMPATIBLE.contains(activeAction);
    }
}
