package com.huntersandgates.progression;

/** Activation decision only. Persisted adoption is read by the world owner;
 * a development preview cannot activate an installed/production world. */
public final class ProgressionActivationPolicy {
    private ProgressionActivationPolicy() {}
    public static boolean enabled(boolean adopted,boolean production,boolean developmentPreview) {
        return adopted || !production && developmentPreview;
    }
}
