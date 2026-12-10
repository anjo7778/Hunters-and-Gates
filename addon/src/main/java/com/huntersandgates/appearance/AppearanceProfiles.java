package com.huntersandgates.appearance;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.integration.NativeHunterAccess;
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

/** Persist personal job cosmetics separately from native class, job ownership and progression. */
public final class AppearanceProfiles {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, HuntersGates.ID);
    public static final Supplier<AttachmentType<String>> SANS = ATTACHMENTS.register(
            "sans_appearance", () -> AttachmentType.builder(() -> "")
                    .serialize(Codec.STRING).copyOnDeath().build());

    public static final Supplier<AttachmentType<String>> SANS_EYE = ATTACHMENTS.register(
            "sans_eye_settings", () -> AttachmentType.builder(() -> "")
                    .serialize(Codec.STRING).copyOnDeath().build());

    private AppearanceProfiles() {}

    public static SansEyeSettings eyeSettings(Player player) {
        if(!player.hasData(SANS_EYE))return SansEyeSettings.DEFAULT;
        return SansEyeSettings.decode(player.getData(SANS_EYE)).orElse(SansEyeSettings.DEFAULT);
    }

    public static SansEyeSettings changeEye(ServerPlayer player, UnaryOperator<SansEyeSettings> edit) {
        if(!canCustomize(player))throw new IllegalStateException("A living Soul Warden with an earned native job is required.");
        if(player.hasData(SANS_EYE)&&SansEyeSettings.decode(player.getData(SANS_EYE)).isEmpty())
            throw new IllegalStateException("Saved eye version is not recognized; original data preserved.");
        SansEyeSettings next=Objects.requireNonNull(edit.apply(eyeSettings(player)));
        player.setData(SANS_EYE,next.encode());
        return next;
    }

    public static boolean canCustomize(ServerPlayer player) {
        return player.isAlive() && !player.isRemoved() && !player.isSpectator()
                && NativeHunterAccess.isAwakened(player)
                &&com.huntersandgates.classes.HunterAdvancements.definition(player)
                    .filter(job->job.id().equals("judgment")).isPresent();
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
     * An editor save replaces all ten colors atomically. A stale draft cannot
     * overwrite a more recent command/editor change, or unknown saved versions.
     */
    public static SansAppearance saveDraft(ServerPlayer player, String baseline, String encoded) {
        SansAppearance expected = SansAppearance.decode(baseline)
                .orElseThrow(() -> new IllegalArgumentException("Invalid editor baseline."));
        SansAppearance next = SansAppearance.decode(encoded)
                .orElseThrow(() -> new IllegalArgumentException("Invalid appearance colors or intensity."));
        return change(player, current -> {
            if (!current.equals(expected)) {
                throw new IllegalStateException("Appearance changed on the server. Review the latest colors.");
            }
            return next;
        });
    }

    /**
     * Mutations run on the server thread for the requesting player only.
     * Reject foreign families and unknown stored versions before any write.
     */
    public static SansAppearance change(ServerPlayer player, UnaryOperator<SansAppearance> edit) {
        if (!canCustomize(player)) {
            throw new IllegalStateException("Earn the native Soul Warden class advancement first. Use /hunterclasses status.");
        }
        if (hasUnreadableData(player)) {
            throw new IllegalStateException("Saved appearance version is not recognized; original data preserved.");
        }
        SansAppearance next = Objects.requireNonNull(edit.apply(saved(player)));
        player.setData(SANS, next.encode());
        return next;
    }
}
