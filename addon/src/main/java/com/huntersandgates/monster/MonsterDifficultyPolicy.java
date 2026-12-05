package com.huntersandgates.monster;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Objects;

/** Prospective components of the original ecology, never a player-relative stat multiplier. */
public record MonsterDifficultyPolicy(long revision, Mode mode, long selectedAfterDay) {
    public enum Mode {
        LEGACY(true, true, "Legacy native ecology"),
        STATIC(false, false, "Static"),
        NATURAL(true, false, "Natural"),
        DYNAMIC(false, true, "Dynamic"),
        NATURAL_DYNAMIC(true, true, "Natural + Dynamic"),
        // This identifier is the immutable calibrated profile, including in frozen offline requests.
        // Future numeric changes require a distinct profile identifier and an explicit new selection.
        CATACLYSMIC_V1(true, true, "Cataclysmic v1");

        private final boolean natural, dynamic;
        private final String label;
        Mode(boolean natural, boolean dynamic, String label) {
            this.natural = natural; this.dynamic = dynamic; this.label = label;
        }
        public boolean natural() { return natural; }
        public boolean dynamic() { return dynamic; }
        public String label() { return label; }
        public String command() { return this == CATACLYSMIC_V1 ? "cataclysmic" : name().toLowerCase(java.util.Locale.ROOT); }
        public int developmentOpportunities() { return !natural ? 0 : this == CATACLYSMIC_V1 ? 2 : 1; }
        public int eliteOpportunityDivisor() { return this == CATACLYSMIC_V1 ? 6 : 12; }
    }

    private static final MonsterDifficultyPolicy LEGACY = new MonsterDifficultyPolicy(0, Mode.LEGACY, -1);
    public MonsterDifficultyPolicy {
        Objects.requireNonNull(mode);
        if (mode == Mode.LEGACY ? revision != 0 || selectedAfterDay != -1 : revision < 1 || selectedAfterDay < 0)
            throw new IllegalArgumentException("Invalid monster difficulty policy");
    }
    public static MonsterDifficultyPolicy legacy() { return LEGACY; }
    public boolean adopted() { return mode != Mode.LEGACY; }
    public boolean natural() { return mode.natural(); }
    public boolean dynamic() { return mode.dynamic(); }
    public int developmentOpportunities() { return mode.developmentOpportunities(); }
    public int eliteOpportunityDivisor() { return mode.eliteOpportunityDivisor(); }
    public boolean individualGrowth(boolean selectedGrowth) { return natural() && selectedGrowth; }

    MonsterDifficultyPolicy select(Mode selected, long completedDay) {
        Objects.requireNonNull(selected);
        if (selected == Mode.LEGACY || completedDay < selectedAfterDay || completedDay < 0)
            throw new IllegalArgumentException("Choose an explicit prospective monster difficulty mode");
        if (mode == selected) return this;
        if (revision == Long.MAX_VALUE) throw new IllegalArgumentException("Monster difficulty revision capacity reached");
        return new MonsterDifficultyPolicy(revision + 1, selected, completedDay);
    }

    void write(DataOutputStream out) throws IOException {
        if (!adopted()) throw new IllegalStateException("Legacy ecology has no added policy bytes");
        out.writeLong(revision); out.writeUTF(mode.name()); out.writeLong(selectedAfterDay);
    }
    static MonsterDifficultyPolicy read(DataInputStream in, long completedDay) throws IOException {
        var value = new MonsterDifficultyPolicy(in.readLong(), Mode.valueOf(in.readUTF()), in.readLong());
        if (!value.adopted() || value.selectedAfterDay > completedDay)
            throw new IllegalArgumentException("Monster difficulty policy is outside its committed ecology boundary");
        return value;
    }
}
