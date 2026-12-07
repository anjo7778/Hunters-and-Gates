package com.huntersandgates.society;

/** Deterministic tactical intent. The existing native target, movement and summon owners execute it. */
public final class NativeShadowOrders {
    public enum Order { STANDARD, FOCUS, GUARD, RECALL }
    private NativeShadowOrders() {}

    public static Order choose(boolean commandLearned, NativeShadowArmy.Doctrine doctrine,
                               double ownerHealth, double ownerMaximum, double bodyHealth, double bodyMaximum,
                               boolean nativeTarget) {
        if (!commandLearned) return Order.STANDARD;
        if (!healthy(ownerHealth, ownerMaximum) || !healthy(bodyHealth, bodyMaximum)
                || ownerHealth <= ownerMaximum * .25 || bodyHealth <= bodyMaximum * .25) return Order.RECALL;
        if (ownerHealth <= ownerMaximum * .5 || !nativeTarget) return Order.GUARD;
        // Screening is a durable preference, not a permanent prohibition on the owner's lawful advance.
        return doctrine == NativeShadowArmy.Doctrine.SCREEN && ownerHealth <= ownerMaximum * .75 ? Order.GUARD : Order.FOCUS;
    }

    private static boolean healthy(double health, double maximum) {
        return Double.isFinite(health) && Double.isFinite(maximum) && maximum > 0 && health > 0;
    }
}
