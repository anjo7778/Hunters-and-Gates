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
    /** A replacement-source probe may require the original gallery stimulus and
     * firing frame first. The host keeps every original gameplay assertion. */
    default boolean runAfterOriginalGameplay(PowerCatalog.Ability ability){return false;}
    interface Host {
        /** A separately attributed scene may use another canonical root in this same authored family. */
        default Host related(PowerCatalog.Ability ability){throw new UnsupportedOperationException("This host does not support related family scenes");}
        void action(String name,Runnable action);
        void serverAction(String name,Consumer<ServerPlayer> action);
        void serverAwait(String name,Predicate<ServerPlayer> condition);
        void await(String name,BooleanSupplier condition);
        /** Schedule ordinary connected-client forward input; the host releases it on failure. */
        default void setForwardInput(boolean held){throw new UnsupportedOperationException("This host does not support native forward input");}
        /** Native input, resource reset and known test fixture setup remain explicit named actions. */
        void capture(String name,String abilityId,int constructKind,int minimumAge);
        /** Preserve the ordinary gallery frame before a family opens its real management UI. */
        default void awaitCapture(String name){throw new UnsupportedOperationException("This host does not support capture prerequisites");}
        /** Actual production screen, photographed after two rendered frames; metadata is observation only. */
        default void captureScreen(String name,String abilityId,BooleanSupplier ready,Supplier<java.util.Map<String,Object>> details){throw new UnsupportedOperationException("This host does not support family screens");}
        /** Arm before native input to capture a short actual production-rendered phase. */
        default void armFrameCapture(String name,String abilityId,BooleanSupplier ready,Supplier<java.util.Map<String,Object>> details){throw new UnsupportedOperationException("This host does not support short-phase captures");}
        /** Same actual framebuffer capture, with a temporary four-block caster view.
         * This changes only the test camera, never actor aim or production rendering. */
        default void armCasterFrameCapture(String name,String abilityId,BooleanSupplier ready,Supplier<java.util.Map<String,Object>> details){throw new UnsupportedOperationException("This host does not support close caster captures");}
        /** Same four-block test camera, with a bounded yaw offset for an otherwise occluded native body. */
        default void armCasterFrameCapture(String name,String abilityId,BooleanSupplier ready,Supplier<java.util.Map<String,Object>> details,float yawOffset){throw new UnsupportedOperationException("This host does not support a bounded caster camera angle");}
        /** Frame callbacks must observe real production-rendered geometry; no proxy drawing. */
        void observeFrames(Consumer<RenderLevelStageEvent> observer);
        void check(boolean condition,String message);
    }
}
