package com.huntersandgates.power;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.integration.NativeHunterAccess;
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

/** One saved awakening family. Native rank, class and System state are untouched. */
public final class PowerProfiles {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, HuntersGates.ID);
    public static final Supplier<AttachmentType<String>> FAMILY = ATTACHMENTS.register(
            "awakening_family", () -> AttachmentType.builder(() -> "")
                    .serialize(Codec.STRING).copyOnDeath().build());

    private PowerProfiles() {}

    public static Optional<PowerFamily> family(Player player) {
        if (!player.hasData(FAMILY)) return Optional.empty();
        String saved = player.getData(FAMILY);
        // Unknown versions/ids are preserved, never silently rerolled.
        return saved.startsWith("1:") ? PowerFamily.fromId(saved.substring(2)) : Optional.empty();
    }

    public static boolean ensureAwakening(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator() || !NativeHunterAccess.isAwakened(player)) {
            return false;
        }
        boolean newlyAssigned = !player.hasData(FAMILY);
        if (newlyAssigned) {
            PowerFamily family = AwakeningRules.assign(player.getUUID(), player.server.overworld().getSeed());
            player.setData(FAMILY, "1:" + family.id());
            player.displayClientMessage(Component.literal("Awakened power: " + family.displayName()
                    + ". New abilities use your native hunter skill slots."
                    + " Use /hunterpowers status for your abilities and /hunterpowers help for controls."), false);
        }
        family(player).ifPresent(family -> PowerAbilities.forFamily(family).forEach(ability -> {
            if(!com.huntersandgates.platform.PowerEvolution.canUse(player,com.huntersandgates.platform.PowerCatalog.get().abilities().get(ability.id())))return;
            if (NativeHunterAccess.learn(player, ability.name())) {
                NativeHunterAccess.equipFirstFree(player, ability.name());
            }
        }));
        return newlyAssigned;
    }

    /** Operator-only testing command calls this; ordinary evaluation cannot reroll. */
    public static void assignForTest(ServerPlayer player, PowerFamily family) {
        if (!NativeHunterAccess.isAwakened(player)) {
            throw new IllegalStateException("Complete the native hunter awakening first.");
        }
        PowerCombat.clear(player);
        for (var ability : PowerAbilities.all()) NativeHunterAccess.forget(player, ability.name());
        player.setData(FAMILY, "1:" + family.id());
        ensureAwakening(player);
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 20 == 0) {
            ensureAwakening(player);
        }
    }
}
