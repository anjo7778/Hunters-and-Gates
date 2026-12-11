package com.huntersandgates.client.settings;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.city.infrastructure.AwakeningSettlementPolicy;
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
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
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
    private static final java.util.Set<CreateWorldScreen> INITIALIZED = java.util.Collections.newSetFromMap(new WeakHashMap<>());
    private static final AtomicLong REQUESTS = new AtomicLong();

    private CountryClient() {}

    public static void openWorld(Screen parent) {
        bindReplies();
        Minecraft.getInstance().setScreen(CountryScreen.forWorld(parent));
    }

    /** Defaults only an untouched new-world seed; explicit choices are reviewed before creation. */
    public static void prepareCreationDefaults(CreateWorldScreen world) {
        if(!com.huntersandgates.release.Alpha1Profile.reducedRuntime()||!INITIALIZED.add(world))return;
        if(world.getUiState().getSeed().isBlank())world.getUiState().setSeed(Long.toString(AwakeningSettlementPolicy.NEW_WORLD_SEED));
    }

    /** Runs before a world directory or one-shot handoff exists. No saved world is modified. */
    public static boolean readyToCreate(CreateWorldScreen world) {
        if(!com.huntersandgates.release.Alpha1Profile.reducedRuntime())return true;
        var state=world.getUiState();var preset=state.getWorldType().preset();
        if(state.getSettings().options().seed()==AwakeningSettlementPolicy.NEW_WORLD_SEED&&preset!=null&&preset.is(WorldPresets.NORMAL)
                &&state.getSettings().options().generateStructures())return true;
        boolean monarchs=com.huntersandgates.release.Alpha1Profile.monarchsDevelopment();
        Minecraft.getInstance().setScreen(new ConfirmScreen(useSetup->{
            if(useSetup){
                state.setSeed(Long.toString(AwakeningSettlementPolicy.NEW_WORLD_SEED));
                state.setWorldType(state.getNormalPresetList().stream().filter(t->t.preset()!=null&&t.preset().is(WorldPresets.NORMAL)).findFirst().orElseThrow());
                state.setGenerateStructures(true);
            }
            Minecraft.getInstance().setScreen(world);
        },Component.literal(monarchs?"Alpha 2 development world setup":"Alpha 1 world setup"),Component.literal(
                (monarchs?"The Age of Monarchs development profile":"Awakening")
                        +" uses seed 9, the Normal Overworld and generated structures for its two settlements. Apply this setup, then review your world settings before creating the world."),
                Component.literal(monarchs?"Use Alpha 2 setup":"Use Alpha 1 setup"),Component.literal("Back")));
        return false;
    }

    public static void openCreation(Screen parent, CreateWorldScreen world) {
        boolean awakening=com.huntersandgates.release.Alpha1Profile.reducedRuntime();
        var config = CREATION.computeIfAbsent(world, ignored -> awakening?AwakeningSettlementPolicy.newWorldConfig():CountryConfig.defaults());
        boolean cities = CREATION_CITIES.computeIfAbsent(world, ignored -> awakening);
        boolean available = LostCitiesIntegration.available();
        Minecraft.getInstance().setScreen(CountryScreen.forCreation(parent, config, value -> CREATION.put(world, value),
                available && cities, available ? value -> CREATION_CITIES.put(world, value) : null));
    }

    public static void stageCreation(CreateWorldScreen world, LevelStorageSource.LevelStorageAccess access) {
        CountryConfig config = CREATION.remove(world);
        boolean awakening=com.huntersandgates.release.Alpha1Profile.reducedRuntime();
        boolean requestedCities = Boolean.TRUE.equals(CREATION_CITIES.remove(world))||awakening;
        if(awakening)config=AwakeningSettlementPolicy.newWorldConfig();
        boolean cities = requestedCities && LostCitiesIntegration.available() && LostCitiesIntegration.selectForNewWorld();
        if(awakening&&!cities)throw new IllegalStateException("Awakening requires the pinned Lost Cities provider before creating its settlements.");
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
                cities && com.huntersandgates.city.infrastructure.ModernWorldServer.available());
    }

    public static void cancelCreation(CreateWorldScreen world) {
        INITIALIZED.remove(world);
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
