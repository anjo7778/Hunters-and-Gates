package com.huntersandgates.power;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerPolicyServer;
import com.mojang.serialization.Codec;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Selected-family projection and portfolio saved inside the native player attachment lifecycle. */
public final class PowerProfiles {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, HuntersGates.ID);
    public static final Supplier<AttachmentType<String>> FAMILY = ATTACHMENTS.register(
            "awakening_family", () -> AttachmentType.builder(() -> "")
                    .serialize(Codec.STRING).copyOnDeath().build());
    public static final Supplier<AttachmentType<net.minecraft.nbt.CompoundTag>> PROGRESSION=ATTACHMENTS.register(
            "family_progression",()->AttachmentType.builder(()->new net.minecraft.nbt.CompoundTag())
                .serialize(new com.huntersandgates.classes.ClassArchiveSerializer()).copyOnDeath().build());
    public static final Supplier<AttachmentType<net.minecraft.nbt.CompoundTag>> MONARCH_ROUTES=ATTACHMENTS.register(
            "monarch_routes",()->AttachmentType.builder(()->new net.minecraft.nbt.CompoundTag())
                .serialize(new com.huntersandgates.classes.ClassArchiveSerializer()).copyOnDeath().build());
    public static final Supplier<AttachmentType<net.minecraft.nbt.CompoundTag>> CLASS_SKILL_ARCHIVE=ATTACHMENTS.register(
            "retired_class_skills",()->AttachmentType.builder(()->new net.minecraft.nbt.CompoundTag())
                .serialize(new com.huntersandgates.classes.ClassArchiveSerializer()).copyOnDeath().build());
    public static final Supplier<AttachmentType<net.minecraft.nbt.CompoundTag>> CLASS_ADVANCEMENTS=ATTACHMENTS.register(
            "class_advancements",()->AttachmentType.builder(()->new net.minecraft.nbt.CompoundTag())
                .serialize(new com.huntersandgates.classes.ClassArchiveSerializer()).copyOnDeath().build());

    public static final Supplier<AttachmentType<net.minecraft.nbt.CompoundTag>> JUDGMENT=ATTACHMENTS.register(
            "judgment_initial",()->AttachmentType.builder(()->new net.minecraft.nbt.CompoundTag())
                .serialize(net.minecraft.nbt.CompoundTag.CODEC).copyOnDeath().build());

    private PowerProfiles() {}

    public static Optional<PowerFamily> family(Player player) {
        return com.huntersandgates.classes.HunterClassAccess.primaryFamily(player)
                .flatMap(PowerFamily::fromId);
    }

    public static boolean ensureAwakening(ServerPlayer player) {
        return com.huntersandgates.classes.HunterClassAccess.ensurePlayer(player);
    }

    /** The owner command validates its caller; every replacement still obeys world acquisition policy. */
    public static void assignForTest(ServerPlayer player, PowerFamily family) {
        throw new IllegalStateException("Independent power families are retired. Complete the native hunter class assessment instead.");
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 20 == 0) {
            ensureAwakening(player);
        }
    }
}
