package com.huntersandgates.immersion;

import com.huntersandgates.HuntersGates;
import com.mojang.logging.LogUtils;
import java.lang.reflect.Method;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.LogicalSide;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Optional pre-impact hook against the official TaCZ 1.2.0 NeoForge API.
 * No TaCZ classes occur in linked signatures or the mandatory dependency list.
 */
@EventBusSubscriber(modid = HuntersGates.ID, bus = EventBusSubscriber.Bus.MOD)
public final class OptionalTaczImmunity {
    private static volatile boolean registered;
    private OptionalTaczImmunity() {}

    /** Native optional integration diagnostic, not a claim of successful gameplay verification. */
    public static boolean registered() { return registered; }

    @SubscribeEvent
    public static void setup(FMLCommonSetupEvent event) {
        if (ModList.get().isLoaded("tacz")) event.enqueueWork(OptionalTaczImmunity::register);
    }

    private static void register() {
        if (registered) return;
        try {
            Class<? extends Event> type = Class.forName(
                    "com.tacz.guns.api.event.common.EntityHurtByGunEvent$Pre").asSubclass(Event.class);
            Method target = type.getMethod("getHurtEntity");
            Method side = type.getMethod("getLogicalSide");
            Method attacker = type.getMethod("getAttacker");
            if (!ICancellableEvent.class.isAssignableFrom(type)
                    || !Entity.class.isAssignableFrom(target.getReturnType())
                    || side.getReturnType() != LogicalSide.class) {
                throw new IllegalStateException("Unexpected TaCZ pre-hit API");
            }
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, type, hit -> {
                try {
                    if (side.invoke(hit) == LogicalSide.SERVER
                            && target.invoke(hit) instanceof Entity entity && !entity.level().isClientSide
                            && (MagicalBeastImmunity.isMagicalBeast(entity)
                                ||!NativeTaczDuty.permitsImpact((Entity)attacker.invoke(hit),entity))) {
                        ((ICancellableEvent) hit).setCanceled(true);
                    }
                } catch (ReflectiveOperationException exception) {
                    throw new IllegalStateException("TaCZ pre-hit target read failed", exception);
                }
            });
            registered = true;
            LogUtils.getLogger().info("Hunters & Gates: registered optional TaCZ pre-hit immunity");
        } catch (ReflectiveOperationException | LinkageError | RuntimeException exception) {
            LogUtils.getLogger().warn("Hunters & Gates: TaCZ pre-hit API unavailable; firearm compatibility is unverified. Damage-source protection remains active.", exception);
        }
    }
}
