package com.huntersandgates.families.sans;

import com.huntersandgates.entity.PowerFormationEntity;
import com.huntersandgates.integration.EpicFightGuardBridge;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.platform.extensions.LeasedFamilyController;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;

/** One server-owned paid stance channel. It contains source identities, never mana or cooldown balances. */
public final class SansCombatStates {
    public enum Mode { OVERDRIVE, BATTLE_TRANCE, AUTHORITY }
    private record Active(LeasedFamilyController source, Mode mode, boolean exitRequested) {}
    private static final Map<ServerPlayer, Active> ACTIVE = new WeakHashMap<>();
    private SansCombatStates() {}

    private static Active active(ServerPlayer owner) {
        var value = ACTIVE.get(owner);
        if (value != null && (!value.source().fundedActive() || !value.source().leaseValid())) {
            ACTIVE.remove(owner); return null;
        }
        return value;
    }

    public static boolean battleTrance(ServerPlayer owner) {
        var value = active(owner); return value != null && value.mode() == Mode.BATTLE_TRANCE;
    }
    public static boolean overdrive(ServerPlayer owner) {
        var value = active(owner); return value != null && value.mode() == Mode.OVERDRIVE;
    }
    public static boolean hasPaidActive(ServerPlayer owner) { return active(owner) != null; }
    public static boolean safeExit(ServerPlayer owner) {
        return SansPassiveRules.awakened(owner) && !PowerOperations.externalMotionBlocked(owner)
                && !com.huntersandgates.integration.ParCoolTraversalBridge.isActionLocked(owner)
                && !EpicFightGuardBridge.isActionLocked(owner);
    }
    static boolean activate(ServerPlayer owner, LeasedFamilyController source, Mode mode) {
        if (!source.ownedBy(owner) || !source.fundedActive() || !source.leaseValid() || !safeExit(owner)) return false;
        var old = active(owner);
        if (old != null && old.source() != source) old.source().discard();
        // Replacing the finite legacy stance does not touch its native clock or any ongoing weapon action.
        owner.serverLevel().getEntitiesOfClass(PowerFormationEntity.class, owner.getBoundingBox().inflate(96),
                formation -> formation.ownedBy(owner) && formation.isAutonomous()).forEach(PowerFormationEntity::discard);
        ACTIVE.put(owner, new Active(source, mode, false)); return true;
    }
    static boolean exitRequested(ServerPlayer owner, LeasedFamilyController source) {
        var value = ACTIVE.get(owner); return value != null && value.source() == source && value.exitRequested();
    }
    static void remove(ServerPlayer owner, LeasedFamilyController source) {
        var value = ACTIVE.get(owner); if (value != null && value.source() == source) ACTIVE.remove(owner);
    }
    public static boolean requestExit(ServerPlayer owner) {
        var value = active(owner); if (value == null) return false;
        if (safeExit(owner)) value.source().discard();
        else ACTIVE.put(owner, new Active(value.source(), value.mode(), true));
        return true;
    }
}
