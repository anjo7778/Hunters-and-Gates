package com.huntersandgates.integration;

import com.huntersandgates.power.PowerCombat;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;
import yesman.epicfight.api.animation.types.EntityState;
import yesman.epicfight.api.event.EpicFightEventHooks;
import yesman.epicfight.api.event.EventContext;
import yesman.epicfight.api.event.types.entity.TakeDamageEvent;
import yesman.epicfight.api.utils.AttackResult;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

/** Optional adapter for the pinned Epic Fight 21.17.3.1 API. */
public final class EpicFightGuardBridge {
    private EpicFightGuardBridge() {
    }

    /** Call during common setup. Native Epic Fight types stay in the lazily loaded nested class. */
    public static void register() {
        if (ModList.get().isLoaded("epicfight")) {
            Loaded.install();
        }
    }

    /** Reads native action state without canceling, replacing, or accelerating any animation. */
    public static boolean isActionLocked(ServerPlayer player) {
        return ModList.get().isLoaded("epicfight") && Loaded.isActionLocked(player);
    }

    private static final class Loaded {
        private static boolean installed;

        private static synchronized void install() {
            if (installed) {
                return;
            }
            // GuardSkill resolves at priority 1. Context-aware listeners also observe canceled
            // events; ordinary subscriptions are skipped after a successful guard cancels one.
            // A single global observer covers replacement player patches on login and respawn.
            EpicFightEventHooks.Entity.TAKE_DAMAGE_INCOME.registerContextAwareEvent(
                    Loaded::observeGuard, "huntersgates:kinetic_guard", Integer.MIN_VALUE);
            installed = true;
        }

        private static void observeGuard(TakeDamageEvent.Income event, EventContext context) {
            if (!event.isCanceled() || event.getResult() != AttackResult.ResultType.BLOCKED
                    || !(event.getEntityPatch() instanceof ServerPlayerPatch patch)) {
                return;
            }
            float blockedDamage = event.getDamage();
            if (Float.isFinite(blockedDamage) && blockedDamage > 0.0F) {
                // PowerCombat owns awakening/family checks and deduplicates native and vanilla
                // guard notifications. The adapter never changes the native guard result.
                PowerCombat.recordGuard(patch.getOriginal(), blockedDamage);
                com.huntersandgates.families.sans.JudgmentHall.guard(patch.getOriginal(),event.getDamageSource().getEntity(),blockedDamage);
            }
        }

        private static boolean isActionLocked(ServerPlayer player) {
            ServerPlayerPatch patch = EpicFightCapabilities.getServerPlayerPatch(player);
            if (patch == null || patch.isVanillaMode()) {
                return false;
            }
            EntityState state = patch.getEntityState();
            return patch.isStunned() || patch.isHoldingAny() || state.attacking()
                    || state.inaction() || state.hurt() || state.knockDown()
                    || !state.canUseSkill();
        }
    }
}
