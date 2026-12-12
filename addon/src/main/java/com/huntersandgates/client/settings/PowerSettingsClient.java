package com.huntersandgates.client.settings;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.policy.NewWorldPolicyHandoff;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.policy.network.PowerPolicyNetwork;
import java.util.ArrayList;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Native-screen integration and connection-scoped response routing. */
@EventBusSubscriber(modid = HuntersGates.ID, value = Dist.CLIENT)
public final class PowerSettingsClient {
    public static final String ENTRY_LABEL = "Hunters & Gates Settings";
    private static final Map<CreateWorldScreen, PowerPolicy> CREATION = new WeakHashMap<>();
    private static final AtomicLong REQUESTS = new AtomicLong();

    private PowerSettingsClient() {}

    @SubscribeEvent
    public static void pauseMenu(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof PauseScreen pause) || !pause.showsPauseMenu()) return;
        var buttons = event.getListenersList().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(button -> button.getX() >= pause.width / 2 - 110 && button.getX() + button.getWidth() <= pause.width / 2 + 110)
                .toList();
        if (buttons.stream().anyMatch(button -> button.getMessage().getString().equals(ENTRY_LABEL))) return;
        int y = buttons.stream().mapToInt(button -> button.getY() + button.getHeight()).max().orElse(180) + 4;
        if (y + 20 > pause.height - 4) {
            // Reflow the existing center rows only; retain their native actions and horizontal groups.
            var rows = buttons.stream().map(Button::getY).distinct().sorted().toList();
            int first = Math.max(52, (pause.height - (rows.size() + 1) * 22) / 2);
            for (Button button : buttons) button.setY(first + rows.indexOf(button.getY()) * 22);
            y = first + rows.size() * 22;
        }
        event.addListener(Button.builder(Component.literal(ENTRY_LABEL), button -> openWorld(pause))
                .bounds(pause.width / 2 - 102, y, 204, 20).build());
    }

    public static void openWorld(Screen parent) {
        PowerPolicyNetwork.setClientReceiver(null);
        Minecraft.getInstance().setScreen(new HunterClassesScreen(parent,null));
    }

    public static void openCreation(CreateWorldScreen parent) {
        Minecraft.getInstance().setScreen(new HunterClassesScreen(parent,parent));
    }

    static void openAdvancements(Screen parent,CreateWorldScreen creation){
        if(creation==null)Minecraft.getInstance().setScreen(new ClassAdvancementsScreen(parent,null,null));
        else Minecraft.getInstance().setScreen(new ClassAdvancementsScreen(parent,
                CREATION.getOrDefault(creation,PowerPolicy.defaults().withMonarchs(com.huntersandgates.monarch.MonarchRules.recommended())),
                policy->CREATION.put(creation,policy)));
    }

    public static void stageCreation(CreateWorldScreen screen, LevelStorageSource.LevelStorageAccess access) {
        PowerPolicy policy = CREATION.remove(screen);
        if(policy==null)policy=PowerPolicy.defaults().withMonarchs(com.huntersandgates.monarch.MonarchRules.recommended());
        if (policy != null) NewWorldPolicyHandoff.stage(access.getLevelPath(LevelResource.ROOT),
                Minecraft.getInstance().getGameProfile().getId(), policy);
        CountryClient.stageCreation(screen, access);
        DestructionClient.stageCreation(screen, access);
        com.huntersandgates.food.client.FoodCreationClient.stage(screen, access);
        com.huntersandgates.currency.client.CurrencyCreationClient.stage(screen, access);
        SocietyCreationClient.stage(screen, access);
    }

    public static void cancelCreation(CreateWorldScreen screen) {
        CREATION.remove(screen);
        NewWorldPolicyHandoff.cancel();
        CountryClient.cancelCreation(screen);
        DestructionClient.cancelCreation(screen);
        com.huntersandgates.food.client.FoodCreationClient.cancel(screen);
        com.huntersandgates.currency.client.CurrencyCreationClient.cancel(screen);
        SocietyCreationClient.cancel(screen);
    }

    static void read(PowerSettingsScreen screen) {
        long id = REQUESTS.incrementAndGet();
        screen.waiting(id, "Loading current world settings...");
        PacketDistributor.sendToServer(new PowerPolicyNetwork.Read(id));
    }

    static void apply(PowerSettingsScreen screen, long revision, PowerPolicy policy) {
        long id = REQUESTS.incrementAndGet();
        screen.waiting(id, "Applying world settings...");
        PacketDistributor.sendToServer(new PowerPolicyNetwork.Apply(id, revision, policy));
    }

    @SubscribeEvent
    public static void disconnected(ClientPlayerNetworkEvent.LoggingOut event) {
        PowerPolicyNetwork.setClientReceiver(null);
        com.huntersandgates.progression.SharedProgressionWorldPolicy.clearClient();
        // Do not clear the creation handoff: Minecraft.doWorldLoad disconnects
        // its old client before starting the newly confirmed integrated server.
    }
}
