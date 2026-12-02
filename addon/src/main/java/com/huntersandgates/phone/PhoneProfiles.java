package com.huntersandgates.phone;

import com.huntersandgates.HuntersGates;
import com.mojang.serialization.Codec;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Persistent owner account, independent of any individual physical device. */
public final class PhoneProfiles {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, HuntersGates.ID);
    public static final Supplier<AttachmentType<String>> HISTORY = ATTACHMENTS.register("phone_history",
            () -> AttachmentType.builder(() -> "").serialize(Codec.STRING).copyOnDeath().build());
    public static final Supplier<AttachmentType<String>> SAVINGS = ATTACHMENTS.register("bank_savings",
            () -> AttachmentType.builder(() -> "").serialize(Codec.STRING).copyOnDeath().build());
    private PhoneProfiles() {}
    static Optional<PhoneInbox.State> read(ServerPlayer player) {
        return PhoneProfileCodec.read(player.hasData(HISTORY) ? player.getData(HISTORY) : "");
    }
    static void save(ServerPlayer player, PhoneInbox.State state) {
        player.setData(HISTORY, PhoneProfileCodec.write(state));
    }
    static void toggle(ServerPlayer player) {
        read(player).ifPresentOrElse(state -> {
            save(player, state.withAlerts(!state.alerts()));
            player.displayClientMessage(Component.literal("Phone alerts " + (state.alerts() ? "off" : "on")), true);
        }, () -> player.displayClientMessage(Component.literal("Saved phone history is unreadable; left unchanged."), true));
    }
    static void apply(ServerPlayer player, PhoneInbox.State before, PhoneInbox.Update update) {
        if (!before.equals(update.state())) save(player, update.state());
        if (update.alerts() > 0) player.displayClientMessage(Component.literal(
                "Smartphone: " + update.alerts() + " update(s). Open your inbox."), true);
    }

    /** Opt-in only; no whole-world enumeration, no forced loading, no offline progression. */
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator()
                || player.tickCount % 200 != 0 || !player.hasData(HISTORY)
                || !ModList.get().isLoaded("hunter_society")) return;
        var state = read(player);
        if (state.isEmpty() || !state.get().alerts()) return;
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (SmartphoneItem.ownedBy(inventory.getItem(i), player)) {
                PhoneSociety.poll(player, state.get());
                return;
            }
        }
    }
}
