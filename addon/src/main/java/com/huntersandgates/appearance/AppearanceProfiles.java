package com.huntersandgates.appearance;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import com.mojang.serialization.Codec;
import java.util.Objects;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Persist cosmetic settings separately from SLR and the awakening family. */
public final class AppearanceProfiles {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, HuntersGates.ID);
    public static final Supplier<AttachmentType<String>> SANS = ATTACHMENTS.register(
            "sans_appearance", () -> AttachmentType.builder(() -> "")
                    .serialize(Codec.STRING).copyOnDeath().build());

    private AppearanceProfiles() {}

    public static boolean canCustomize(ServerPlayer player) {
        return player.isAlive() && !player.isRemoved() && !player.isSpectator()
                && NativeHunterAccess.isAwakened(player)
                && PowerProfiles.family(player).orElse(null) == PowerFamily.SANS;
    }

    public static boolean hasUnreadableData(Player player) {
        return player.hasData(SANS) && SansAppearance.decode(player.getData(SANS)).isEmpty();
    }

    /** Read-only: no implicit attachment creation, mutation, or family assignment. */
    public static SansAppearance saved(Player player) {
        if (!player.hasData(SANS)) return SansAppearance.CLASSIC;
        return SansAppearance.decode(player.getData(SANS)).orElse(SansAppearance.CLASSIC);
    }

    /** Call from the server at construct creation, not every render frame. NPCs default to Classic. */
    public static SansAppearance snapshotForCast(Entity owner) {
        return owner instanceof ServerPlayer player && canCustomize(player)
                ? saved(player) : SansAppearance.CLASSIC;
    }

    /**
     * Mutations run on the server thread for the requesting player only.
     * Reject foreign families and unknown stored versions before any write.
     */
    public static SansAppearance change(ServerPlayer player, UnaryOperator<SansAppearance> edit) {
        if (!canCustomize(player)) {
            throw new IllegalStateException("A living, awakened Sans-family hunter is required. Use /hunterpowers status.");
        }
        if (hasUnreadableData(player)) {
            throw new IllegalStateException("Saved appearance version is not recognized; original data preserved.");
        }
        SansAppearance next = Objects.requireNonNull(edit.apply(saved(player)));
        player.setData(SANS, next.encode());
        return next;
    }
}
