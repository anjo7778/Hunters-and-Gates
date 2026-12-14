package com.huntersandgates.client.settings;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel.Relation;
import com.huntersandgates.country.CountryServer.Edit;
import com.huntersandgates.country.NewWorldCountryHandoff;
import com.huntersandgates.country.network.CountryNetwork;
import com.huntersandgates.worldgen.NewWorldCityHandoff;
import com.huntersandgates.worldgen.lostcities.LostCitiesIntegration;
import com.mojang.logging.LogUtils;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.slf4j.Logger;

/** Connection-scoped country responses and exact-world creation drafts. */
@EventBusSubscriber(modid = HuntersGates.ID, value = Dist.CLIENT)
public final class CountryClient {
    public static final String ENTRY_LABEL = "Countries";
    private static final Logger LOG = LogUtils.getLogger();
    private static final Map<CreateWorldScreen, CountryConfig> CREATION = new WeakHashMap<>();
    private static final Map<CreateWorldScreen, Boolean> CREATION_CITIES = new WeakHashMap<>();
    private static final AtomicLong REQUESTS = new AtomicLong();

    private CountryClient() {}

    public static void openWorld(Screen parent) {
        bindReplies();
        Minecraft.getInstance().setScreen(CountryScreen.forWorld(parent));
    }

    public static void openCreation(Screen parent, CreateWorldScreen world) {
        var nativeSelection=com.huntersandgates.worldgen.provider.CityGenerationProviders.forCreation(world.getUiState().getSettings().selectedDimensions().overworld());
        // Looking at Countries is not an Apply. A later generator selection
        // must still get its own defaults until the player commits a draft.
        boolean fullNative=nativeSelection.map(com.huntersandgates.worldgen.provider.CityGenerationProvider.CreationSelection::infrastructure).orElse(false);
        var config=CountryConfig.forCreation(CREATION.get(world),fullNative);
        if(nativeSelection.isPresent()){
            Minecraft.getInstance().setScreen(CountryScreen.forSelectedGenerator(parent,config,value->CREATION.put(world,value),nativeSelection.orElseThrow().description()));
            return;
        }
        boolean cities = CREATION_CITIES.computeIfAbsent(world, ignored -> false);
        boolean available = LostCitiesIntegration.available();
        Minecraft.getInstance().setScreen(CountryScreen.forCreation(parent, config, value -> CREATION.put(world, value),
                available && cities, available ? value -> CREATION_CITIES.put(world, value) : null));
    }

    public static void stageCreation(CreateWorldScreen world, LevelStorageSource.LevelStorageAccess access) {
        CountryConfig config = CREATION.remove(world);
        boolean requestedCities = Boolean.TRUE.equals(CREATION_CITIES.remove(world));
        var nativeSelection=com.huntersandgates.worldgen.provider.CityGenerationProviders.forCreation(world.getUiState().getSettings().selectedDimensions().overworld());
        boolean fullNative=nativeSelection.map(com.huntersandgates.worldgen.provider.CityGenerationProvider.CreationSelection::infrastructure).orElse(false);
        if(config!=null||fullNative)config=CountryConfig.forCreation(config,fullNative);
        boolean cities = nativeSelection.isPresent()||requestedCities && LostCitiesIntegration.available() && LostCitiesIntegration.selectForNewWorld();
        if (!cities) {
            LostCitiesIntegration.clearNewWorldSelection();
            if (requestedCities) LOG.warn("Physical cities were requested, but the city generator could not be selected. "
                    + "The new world will keep country records without generated cities.");
        }
        var path = access.getLevelPath(LevelResource.ROOT);
        var owner = Minecraft.getInstance().getGameProfile().getId();
        if (config != null) NewWorldCountryHandoff.stage(path, owner, config);
        NewWorldCityHandoff.stage(path, owner, cities);
        com.huntersandgates.city.infrastructure.NewWorldInfrastructureHandoff.stage(path, owner,
                nativeSelection.map(com.huntersandgates.worldgen.provider.CityGenerationProvider.CreationSelection::infrastructure)
                        .orElse(cities && com.huntersandgates.city.infrastructure.ModernWorldServer.available()));
    }

    public static void cancelCreation(CreateWorldScreen world) {
        CREATION.remove(world);
        CREATION_CITIES.remove(world);
        NewWorldCountryHandoff.cancel();
        NewWorldCityHandoff.cancel();
        com.huntersandgates.city.infrastructure.NewWorldInfrastructureHandoff.cancel();
        LostCitiesIntegration.clearNewWorldSelection();
    }

    private static void bindReplies() {
        CountryNetwork.setClientReceiver(reply -> {
            var current = Minecraft.getInstance().screen;
            if (current instanceof CountryScreen screen) screen.receive(reply);
            else if (current instanceof HunterTabletScreen tablet) tablet.receiveCountries(reply);
        });
    }
    static void readTablet(HunterTabletScreen screen) {
        bindReplies();
        long request = REQUESTS.incrementAndGet();
        screen.waitingCountries(request);
        PacketDistributor.sendToServer(new CountryNetwork.Read(request));
    }

    static void read(CountryScreen screen) {
        long request = REQUESTS.incrementAndGet();
        screen.waiting(request, "Loading countries...", "read", -1);
        PacketDistributor.sendToServer(new CountryNetwork.Read(request));
    }

    static void apply(CountryScreen screen, long revision, Edit edit) {
        long request = REQUESTS.incrementAndGet();
        screen.waiting(request, "Applying country changes...", "edit", edit.countryId());
        PacketDistributor.sendToServer(new CountryNetwork.Apply(request, revision, edit));
    }

    static void diplomacy(CountryScreen screen, long revision, int first, int second, Relation relation) {
        long request = REQUESTS.incrementAndGet();
        screen.waiting(request, "Updating international relations...", "relation", first);
        PacketDistributor.sendToServer(new CountryNetwork.Diplomacy(request, revision, first, second, relation));
    }

    static void migrate(CountryScreen screen, long revision, int country, int city) {
        long request = REQUESTS.incrementAndGet();
        screen.waiting(request, "Checking residence and border rules...", "migration", country);
        PacketDistributor.sendToServer(new CountryNetwork.Migrate(request, revision, country, city));
    }

    @SubscribeEvent
    public static void disconnected(ClientPlayerNetworkEvent.LoggingOut event) {
        CountryNetwork.setClientReceiver(null);
        // The creation handoff survives the old connection closing before the new server starts.
    }
}
