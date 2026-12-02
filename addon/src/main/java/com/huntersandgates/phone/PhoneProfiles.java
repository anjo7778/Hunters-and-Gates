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
    public static final Supplier<AttachmentType<String>> CHATS=ATTACHMENTS.register("phone_chats",
            ()->AttachmentType.builder(()->"").serialize(Codec.STRING).copyOnDeath().build());
    public static final Supplier<AttachmentType<String>> CRISES=ATTACHMENTS.register("phone_crisis_checkpoint",
            ()->AttachmentType.builder(()->"").serialize(Codec.STRING).copyOnDeath().build());
    public static final Supplier<AttachmentType<Boolean>> WATCH_HUD=ATTACHMENTS.register("watch_hud",
            ()->AttachmentType.builder(()->false).serialize(Codec.BOOL).copyOnDeath().build());
    public static final Supplier<AttachmentType<Integer>> PREFERENCES=ATTACHMENTS.register("phone_preferences",
            ()->AttachmentType.builder(()->PhonePreferences.DEFAULT_MASK).serialize(Codec.INT).copyOnDeath().build());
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
    static int apply(ServerPlayer player, PhoneInbox.State before, PhoneInbox.Update update) {
        if (!before.equals(update.state())) save(player, update.state());
        return update.alerts();
    }

    /** Poll only carried owned phones on actual active player ticks; opt-in controls popups, not delivery. */
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if(!(event.getEntity() instanceof ServerPlayer player))return;
        if(player.tickCount%20==0)PhoneWatch.tick(player);
        if(!player.isAlive()||player.isSpectator()||player.tickCount%200!=0||!ModList.get().isLoaded("hunter_society"))return;
        var state=read(player);
        var preferences=PhonePreferencesService.read(player).orElse(new PhonePreferences.Settings(false,0));
        var inventory=player.getInventory();
        for(int i=0;i<inventory.getContainerSize();i++){
            if(!SmartphoneItem.ownedBy(inventory.getItem(i),player))continue;
            int service=state.isPresent()?PhoneSociety.poll(player,state.get()):0;
            int messages=PhoneChatService.poll(player);
            int crises=PhoneCrisisAlerts.poll(player,preferences.notification(PhonePreferences.GATES));
            if(!preferences.notification(PhonePreferences.SERVICES))service=0;
            if(!preferences.notification(PhonePreferences.MESSAGES))messages=0;
            if(service+messages+crises>0)
                player.displayClientMessage(Component.literal("Phone · "+service+" service / "+messages+" message / "+crises+" public crisis update(s)"),true);
            return;
        }
    }
}
