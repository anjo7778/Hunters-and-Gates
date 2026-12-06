package com.huntersandgates.food;

import java.util.Locale;

/** Saved per world. Development code stays inert until the world explicitly enables it. */
public record FoodSettings(boolean enabled, Hunger hunger) {
    public enum Hunger {
        DISABLED("Disabled", 0, "Eating is optional; food bonuses still work."),
        RELAXED("Relaxed", .25f, "Slow hunger, with time for hunting and exploration."),
        NORMAL("Normal", 1, "Standard Minecraft hunger and exhaustion."),
        REALISTIC("Realistic", 1.5f, "Regular meals and higher activity consumption.");
        private final String label, description;
        private final float exhaustion;
        Hunger(String label, float exhaustion, String description) {
            this.label=label; this.exhaustion=exhaustion; this.description=description;
        }
        public String label() { return label; }
        public String description() { return description; }
        public float exhaustionMultiplier() { return exhaustion; }
        public static Hunger parse(String value) { return valueOf(value.toUpperCase(Locale.ROOT)); }
    }
    public FoodSettings { if (hunger == null) throw new IllegalArgumentException("Missing hunger setting"); }
    public static FoodSettings defaults() { return new FoodSettings(false, Hunger.RELAXED); }
    public float exhaustion(float amount, boolean ration) {
        if (!Float.isFinite(amount) || amount < 0) return 0;
        return enabled ? amount * hunger.exhaustionMultiplier() * (ration ? .5f : 1f) : amount;
    }
}
