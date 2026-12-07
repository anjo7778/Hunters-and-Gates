package com.huntersandgates.monarch;

import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Owned command preferences only. Earned members, payment and live bodies retain their existing owners. */
public record MonarchArmyOrderState(UUID owner, String monarch, Formation formation, long revision) {
    public enum Formation {
        AUTO, ASSAULT, GUARD;
        public String id() { return name().toLowerCase(Locale.ROOT); }
        public boolean defensive(boolean crouched) { return this == GUARD || this == AUTO && crouched; }
    }
    private static final Set<String> KEYS = Set.of("schema", "owner", "monarch", "formation", "revision");

    public MonarchArmyOrderState {
        if (owner == null || owner.equals(new UUID(0, 0)) || monarch == null || !Set.of("destruction", "evolution").contains(monarch)
                || formation == null || revision < 0) throw new IllegalArgumentException("Invalid owned army orders");
    }

    public static MonarchArmyOrderState initial(UUID owner, String monarch) {
        return new MonarchArmyOrderState(owner, monarch, Formation.AUTO, 0);
    }

    public MonarchArmyOrderState select(Formation next) {
        if (next == null) throw new IllegalArgumentException("An army formation is required");
        if (formation == next) return this;
        if (revision == Long.MAX_VALUE) throw new IllegalStateException("Army order revision is exhausted and preserved");
        return new MonarchArmyOrderState(owner, monarch, next, revision + 1);
    }

    public CompoundTag encode() {
        var tag = new CompoundTag();
        tag.putInt("schema", 1); tag.putUUID("owner", owner); tag.putString("monarch", monarch);
        tag.putString("formation", formation.id()); tag.putLong("revision", revision);
        return tag;
    }

    public static MonarchArmyOrderState decode(CompoundTag tag) {
        if (tag == null || !tag.getAllKeys().equals(KEYS) || !tag.contains("schema", Tag.TAG_INT)
                || tag.getInt("schema") != 1 || !tag.hasUUID("owner") || !tag.contains("monarch", Tag.TAG_STRING)
                || !tag.contains("formation", Tag.TAG_STRING) || !tag.contains("revision", Tag.TAG_LONG))
            throw new IllegalArgumentException("Unsupported saved army orders");
        var formation = switch (tag.getString("formation")) {
            case "auto" -> Formation.AUTO;
            case "assault" -> Formation.ASSAULT;
            case "guard" -> Formation.GUARD;
            default -> throw new IllegalArgumentException("Unknown saved army formation");
        };
        return new MonarchArmyOrderState(tag.getUUID("owner"), tag.getString("monarch"), formation, tag.getLong("revision"));
    }
}
