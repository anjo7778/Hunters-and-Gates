package com.huntersandgates.society.civic;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Private proof of one specific escape casualty. Never converted into a Gate clear. */
public record SMonsterDefeat(UUID hunter, UUID incident, UUID creature, int episode) {
    public SMonsterDefeat {
        if (!valid(hunter) || !valid(incident) || !valid(creature) || episode<0
                || hunter.equals(creature) || hunter.equals(incident) || incident.equals(creature))
            throw new IllegalArgumentException("Invalid S monster proof");
    }

    private static boolean valid(UUID id) {
        return id!=null && (id.getLeastSignificantBits()!=0 || id.getMostSignificantBits()!=0);
    }

    /** Require the pinned native explicit rank. Biome, dimension and Gate rank fallbacks cannot qualify. */
    public static boolean explicitS(CompoundTag tag) {
        if (tag==null) return false;
        if (tag.contains("slr_entity_rank"))
            return tag.contains("slr_entity_rank",Tag.TAG_INT) && tag.getInt("slr_entity_rank")==6
                    || tag.contains("slr_entity_rank",Tag.TAG_STRING)
                        && "S".equalsIgnoreCase(tag.getString("slr_entity_rank").trim());
        return tag.contains("slr_procedural_rank",Tag.TAG_STRING)
                && "S".equalsIgnoreCase(tag.getString("slr_procedural_rank").trim());
    }
}
