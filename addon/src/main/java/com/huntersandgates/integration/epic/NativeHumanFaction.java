package com.huntersandgates.integration.epic;

import net.minecraft.resources.ResourceLocation;
import yesman.epicfight.world.capabilities.entitypatch.Faction;
import yesman.epicfight.world.capabilities.entitypatch.Factions;

/** Distinct EF identity prevents cosmetic admission from making unrelated mobs allies. */
public enum NativeHumanFaction implements Faction {
    HUNTERSGATES_NATIVE_HUMAN;

    private final int id;

    NativeHumanFaction() { id = Faction.ENUM_MANAGER.assign(this); }

    @Override public int universalOrdinal() { return id; }
    @Override public ResourceLocation healthBarTexture() { return Factions.NEUTRAL.healthBarTexture(); }
    @Override public int healthBarIndex() { return Factions.NEUTRAL.healthBarIndex(); }
    @Override public int damageColor() { return Factions.NEUTRAL.damageColor(); }
}
