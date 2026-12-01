package com.huntersandgates.test.client.extensions;

import com.huntersandgates.platform.PowerCatalog;
import java.util.function.*;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Family-owned actual-client evidence, compiled only into the disposable test mod. */
public interface FamilyClientProbe {
    String familyId();
    boolean supports(PowerCatalog.Ability ability);
    /** Scheduled after ordinary fixture setup, before native hotbar input. */
    default void beforeCast(Host host,PowerCatalog.Ability ability) {}
    /** Scheduled after native cost/cooldown is observed, while the real effect is live. */
    void plan(Host host,PowerCatalog.Ability ability);
    interface Host {
        void action(String name,Runnable action);
        void serverAction(String name,Consumer<ServerPlayer> action);
        void serverAwait(String name,Predicate<ServerPlayer> condition);
        void await(String name,BooleanSupplier condition);
        /** Native input, resource reset and known test fixture setup remain explicit named actions. */
        void capture(String name,String abilityId,int constructKind,int minimumAge);
        /** Frame callbacks must observe real production-rendered geometry; no proxy drawing. */
        void observeFrames(Consumer<RenderLevelStageEvent> observer);
        void check(boolean condition,String message);
    }
}
