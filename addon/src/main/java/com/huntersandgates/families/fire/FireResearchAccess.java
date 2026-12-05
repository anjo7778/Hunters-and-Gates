package com.huntersandgates.families.fire;

import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.progression.NpcFireResearch;
import java.util.function.BooleanSupplier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.fml.ModList;

/** Optional provider facade. Ordinary Fire executes unchanged when its research owner is absent. */
public final class FireResearchAccess {
    private FireResearchAccess() {}
    private static boolean available() {
        return ModList.get().isLoaded("hunter_society") && ModList.get().isLoaded("slrdungeons");
    }
    public static boolean permits(LivingEntity actor, String ability) {
        return !NpcFireResearch.VARIANT.equals(ability) || available()
                && com.huntersandgates.society.research.NativeFireResearchEvidence.permits(actor);
    }
    public static void nativeHelpersSpawned(ServerPlayer player) {
        if (available()) com.huntersandgates.society.research.NativeFireResearchEvidence.nativeHelpersSpawned(player);
    }
    public static void markCreated(LivingEntity actor, LivingEntity target, PowerEngine.StepLease lease) {
        if (available()) com.huntersandgates.society.research.NativeFireResearchEvidence.markCreated(actor, target, lease);
    }
    public static void fieldCreated(LivingEntity actor, PowerFieldEntity field, PowerEngine.StepLease lease) {
        if (available()) com.huntersandgates.society.research.NativeFireResearchEvidence.fieldCreated(actor, field, lease);
    }
    public static boolean hit(LivingEntity actor, PowerFieldEntity field, LivingEntity primary,
                              LivingEntity target, PowerEngine.StepLease lease, BooleanSupplier original) {
        return available() ? com.huntersandgates.society.research.NativeFireResearchEvidence.hit(actor, field, primary, target, lease, original)
                : original.getAsBoolean();
    }
    public static void consumed(LivingEntity actor, LivingEntity primary, LivingEntity secondary,
                                PowerEngine.StepLease mark, PowerEngine.StepLease field) {
        if (available()) com.huntersandgates.society.research.NativeFireResearchEvidence.consumed(actor, primary, secondary, mark, field);
    }
    public static void nativeDamage(LivingEntity target, DamageSource source, float before, float after) {
        if (available()) com.huntersandgates.society.research.NativeFireResearchEvidence.nativeDamage(target, source, before, after);
    }
    public static boolean nativeHurt(LivingEntity target, DamageSource source, BooleanSupplier original) {
        return available() ? com.huntersandgates.society.research.NativeFireResearchEvidence.nativeHurt(target, source, original)
                : original.getAsBoolean();
    }
    public static void sweep(MinecraftServer server) {
        if (available()) com.huntersandgates.society.research.NativeFireResearchEvidence.sweep(server);
    }
    public static void clear(LivingEntity actor) {
        if (available()) com.huntersandgates.society.research.NativeFireResearchEvidence.clear(actor);
    }
    public static void removed(PowerFieldEntity field) {
        if (available()) com.huntersandgates.society.research.NativeFireResearchEvidence.removed(field);
    }
    public static void stopped(MinecraftServer server) {
        if (available()) com.huntersandgates.society.research.NativeFireResearchEvidence.stopped(server);
    }
}
