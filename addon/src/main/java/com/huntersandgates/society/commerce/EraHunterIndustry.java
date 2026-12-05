package com.huntersandgates.society.commerce;

import com.huntersandgates.equipment.EquipmentMarketValue;
import com.huntersandgates.equipment.EquipmentPriceRules;
import com.huntersandgates.history.NativeChronicleRuntime;
import com.huntersandgates.society.civic.EraInstitutionAvailability;
import com.huntersandgates.society.generation.EraFoundingPolicy;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;

/** Existing regional Hunter commerce only; ordinary supplies and private native crafting stay available. */
public final class EraHunterIndustry {
    private EraHunterIndustry() {}

    /** Exact reviewed equipment grades, never another mod's item-name suffixes. */
    public static boolean requiresAdvanced(EquipmentPriceRules.Profile profile) {
        if (profile == null || profile.grade().ordinal() < EquipmentPriceRules.Grade.B.ordinal()) return false;
        return profile.finishedEquipment() || profile.kind() == EquipmentPriceRules.Kind.COMPONENT
                || profile.kind() == EquipmentPriceRules.Kind.RUNESTONE || profile.kind() == EquipmentPriceRules.Kind.INGOT;
    }

    /** Null permits the operation; caller must still enforce every existing wallet/item/native rule. */
    static String restriction(MinecraftServer server, CommerceState.Owner actor, ItemStack stack) {
        if (!requiresAdvanced(EquipmentMarketValue.profile(stack).orElse(null))) return null;
        var availability = EraInstitutionAvailability.forActor(server, actor.id());
        return availability.advancedServices() ? null : availability.advancedNotice();
    }

    /** Called only after funded original ownership transfer or paid recipe completion commits. */
    static void committed(MinecraftServer server, HunterSocietySavedData data, UUID source,
            CommerceState.Owner producer, ItemStack original) {
        if (source == null || producer == null || original == null || original.isEmpty()
                || producer.kind() != CommerceState.Kind.PLAYER && producer.kind() != CommerceState.Kind.HUNTER
                || EraFoundingPolicy.configured(server).isEmpty()
                || EquipmentMarketValue.profile(original).isEmpty()) return;
        int country = RegionalFreightService.residence(server, producer);
        if (country < 0) return;
        NativeChronicleRuntime.observeHunterIndustry(server, data, source, producer.id(), country, data.getSimulationCycle());
    }
}
