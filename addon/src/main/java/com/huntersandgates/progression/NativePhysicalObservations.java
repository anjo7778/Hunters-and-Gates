package com.huntersandgates.progression;

import com.huntersandgates.society.EvolutionCombatMath;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** Provider-neutral observations of the existing exact native physical seams. */
public final class NativePhysicalObservations {
    private static final ThreadLocal<Observer> CURRENT = new ThreadLocal<>();

    /** Installed only for a synchronous original optional-provider call. */
    public interface Observer {
        default void attack(Player actor, Entity target, Runnable original) { original.run(); }
        default void attribute(Player actor, Holder<Attribute> type, double result) {}
        default void strength(Player actor, float result) {}
        default void itemInput(Player actor, Entity target, DamageSource source, float attribute) {}
        default void critical(Player actor, float result) {}
        default void sweep(Player actor, Holder<Attribute> type, double result) {}
        default boolean hit(boolean primary, Player actor, Entity target, DamageSource source,
                            float amount, BooleanSupplier original) { return original.getAsBoolean(); }
        default void incoming(LivingEntity target, DamageContainer container) {}
        default void projected(LivingDamageEvent.Pre event, LivingEntity attacker, float input, float output,
                               EvolutionCombatMath.Scale attack, EvolutionCombatMath.Scale defense) {}
        default void invalidActor(ServerPlayer actor) {}
    }

    public static <T> T within(Observer observer, Supplier<T> original) {
        Observer previous = CURRENT.get();
        CURRENT.set(observer);
        try { return original.get(); }
        finally { if (previous == null) CURRENT.remove(); else CURRENT.set(previous); }
    }

    public static void attack(Player actor, Entity target, Runnable original) {
        var observer = CURRENT.get();
        if (observer == null) original.run(); else observer.attack(actor, target, original);
    }
    public static void attribute(Player actor, Holder<Attribute> type, double result) {
        var observer = CURRENT.get(); if (observer != null) observer.attribute(actor, type, result);
    }
    public static void strength(Player actor, float result) {
        var observer = CURRENT.get(); if (observer != null) observer.strength(actor, result);
    }
    public static void itemInput(Player actor, Entity target, DamageSource source, float attribute) {
        var observer = CURRENT.get(); if (observer != null) observer.itemInput(actor, target, source, attribute);
    }
    public static void critical(Player actor, float result) {
        var observer = CURRENT.get(); if (observer != null) observer.critical(actor, result);
    }
    public static void sweep(Player actor, Holder<Attribute> type, double result) {
        var observer = CURRENT.get(); if (observer != null) observer.sweep(actor, type, result);
    }
    public static boolean hit(boolean primary, Player actor, Entity target, DamageSource source,
                              float amount, BooleanSupplier original) {
        var observer = CURRENT.get();
        return observer == null ? original.getAsBoolean() : observer.hit(primary, actor, target, source, amount, original);
    }
    public static void incoming(LivingEntity target, DamageContainer container) {
        var observer = CURRENT.get(); if (observer != null) observer.incoming(target, container);
    }
    public static void projected(LivingDamageEvent.Pre event, LivingEntity attacker, float input, float output,
                                 EvolutionCombatMath.Scale attack, EvolutionCombatMath.Scale defense) {
        var observer = CURRENT.get();
        if (observer != null) observer.projected(event, attacker, input, output, attack, defense);
    }
    public static void invalidActor(ServerPlayer actor) {
        var observer = CURRENT.get(); if (observer != null) observer.invalidActor(actor);
    }
    private NativePhysicalObservations() {}
}
