package com.huntersandgates.destruction;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.history.CivicChronicleSource;
import com.huntersandgates.history.DestructionHistoryProjection;
import com.huntersandgates.history.NativeChronicleRuntime;
import com.huntersandgates.integration.WorldClockDomains;
import com.huntersandgates.integration.WorldIntegrationEvent.DestructionObserved;
import com.huntersandgates.integration.WorldIntegrationEvents;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.transport.roads.NativeProviderStreetObservation;
import com.huntersandgates.transport.roads.NativeStreetStrip;
import com.huntersandgates.transport.roads.RoadConstructionServer;
import com.huntersandgates.transport.roads.RoadSurfacePalette;
import com.huntersandgates.transport.service.DestructionRoadProjection;
import com.huntersandgates.transport.service.DestructionRoadProjection.Surface;
import com.huntersandgates.worldgen.provider.CityProviderServer;
import com.mojang.logging.LogUtils;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;

/** Read-through journal observations; transport and history retain their existing save owners. */
public final class DestructionIntegrationEvents {
    private DestructionIntegrationEvents() {}

    static void observe(MinecraftServer server, DestructionLedger.Entry entry, boolean abandoned) {
        if (entry == null || !ModList.get().isLoaded("hunter_society")) return;
        var saved = DestructionService.data(server);
        if (!saved.healthy(server.overworld().getSeed())) return;
        long cycle = WorldClockDomains.serviceCycle(SocietyServices.nativeData(server).getSimulationCycle());
        WorldIntegrationEvents.publish(server, new DestructionObserved(entry, saved.ledger().changes(), cycle, abandoned));
    }

    public static void consume(MinecraftServer server, DestructionObserved event) {
        CountryServer.requireThread(server);
        var saved = DestructionService.data(server);
        if (!saved.healthy(server.overworld().getSeed())) return;
        var nativeData = SocietyServices.nativeData(server);
        long cycle = WorldClockDomains.serviceCycle(nativeData.getSimulationCycle());
        if (!DestructionRoadProjection.current(saved.ledger(), event, cycle)) return;
        var services = SocietyServices.state(server);
        if (services == null) return;
        var entry = event.entry();
        if (!entry.key().dimension().equals(Level.OVERWORLD.location().toString())) return;
        var level = server.overworld(); var position = BlockPos.of(entry.key().position());
        var original = DestructionBlockStates.decode(entry.original()).orElse(null);
        boolean paid = saved.ledger().paidRestoration(entry.id()).isPresent();
        var transport = services.transport(); long before = transport.changes();
        DestructionRoadProjection.apply(transport, event, surface(level, position, original), paid);
        if (transport.changes() != before) nativeData.setDirty();
        if (!event.abandoned()) history(server, event, original, position, cycle);
    }

    /** Original saved construction or exact bound native metadata scopes this
     * conservative restriction. Missing loaded physical evidence never releases it. */
    private static Surface surface(ServerLevel level, BlockPos position, BlockState original) {
        if (original == null) return Surface.UNKNOWN;
        var plan = RoadConstructionServer.planFor(level).orElse(null);
        if (plan != null) {
            var column = plan.surface(position.getX(), position.getZ()).orElse(null);
            if (column == null || column.shoulder() || column.floorY() != position.getY()
                    || !RoadSurfacePalette.legacy().surface(column, position.getX(), position.getZ()).equals(original))
                return Surface.NOT_ROAD;
            var checkpoint = RoadConstructionServer.checkpointFor(level).orElse(null);
            if (checkpoint == null || !checkpoint.completed(position.getX() >> 4, position.getZ() >> 4)) return Surface.UNKNOWN;
            if (!DestructionService.loaded(level, position)) return Surface.UNKNOWN;
            return level.getBlockState(position).equals(original)
                    && RoadConstructionServer.traversableLoaded(level, position.getX(), position.getZ()) ? Surface.CLEAR : Surface.AFFECTED;
        }
        var binding = CityProviderServer.bindingFor(level).orElse(null);
        var provider = CityProviderServer.publishedProvider(level).orElse(null);
        if (binding == null || provider == null || !provider.supports(level)
                || !binding.provider().equals(provider.id().toString()) || !binding.version().equals(provider.version())
                || binding.seed() != level.getSeed() || !binding.dimension().equals(level.dimension().location().toString())
                || !binding.configurationHash().equals(provider.configurationHash(level)))
            return possiblePavement(original) ? Surface.UNKNOWN : Surface.NOT_ROAD;
        if (!provider.streetSurfaceMaterials(level).test(original)) return Surface.NOT_ROAD;
        var lot = provider.peekLot(level, new ChunkPos(position)).orElse(null);
        if (lot == null) return Surface.UNKNOWN;
        if (!lot.road() || Math.abs((long)position.getY() - lot.streetLevel()) > 4) return Surface.NOT_ROAD;
        var chunk = level.getChunkSource().getChunkNow(position.getX() >> 4, position.getZ() >> 4);
        if (chunk == null) return Surface.UNKNOWN;
        var boxes = original.getCollisionShape(chunk, position).toAabbs();
        if (boxes.size() != 1) return Surface.UNKNOWN;
        var box = boxes.getFirst(); int layers = (int)Math.round(box.maxY * 16);
        if (box.minX != 0 || box.minY != 0 || box.minZ != 0 || box.maxX != 1 || box.maxZ != 1
                || layers < 1 || layers > 16 || Math.abs(box.maxY - layers / 16.0) > 1e-7) return Surface.UNKNOWN;
        if (!chunk.getBlockState(position).equals(original)) return Surface.AFFECTED;
        var columns = NativeProviderStreetObservation.observeColumns(level, binding,
                List.of(new NativeStreetStrip.Point(position.getX(), position.getZ()))).orElse(null);
        return columns != null && columns.getFirst().reason() == NativeStreetStrip.Reason.CLEAR
                && columns.getFirst().surface16() == position.getY() * 16 + layers ? Surface.CLEAR : Surface.UNKNOWN;
    }

    private static boolean possiblePavement(BlockState state) {
        return state.is(Blocks.GRAY_CONCRETE) || state.is(Blocks.YELLOW_CONCRETE)
                || state.is(Blocks.POLISHED_BLACKSTONE_SLAB) || state.is(Blocks.QUARTZ_BLOCK)
                || BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString().equals("roads:asphalt");
    }

    private static void history(MinecraftServer server, DestructionObserved event, BlockState original,
                                BlockPos position, long cycle) {
        try {
            var level = server.overworld();
            if (original == null || !DestructionService.loaded(level, position)) return;
            var entry = event.entry();
            boolean needed = entry.status() == DestructionLedger.Status.DAMAGED
                    && level.getBlockState(position).isAir()
                    && DestructionBlockStates.encode(level.getBlockState(position)).equals(entry.damaged());
            boolean restored = entry.status() == DestructionLedger.Status.RESTORED
                    && level.getBlockState(position).equals(original);
            if (!needed && !restored) return;
            var nativeData = SocietyServices.nativeData(server);
            var history = NativeChronicleRuntime.configured(server).orElse(null);
            var geography = CountryServer.data(server);
            if (history == null || !nativeData.isWorldAgeInitialized() || !geography.healthy()
                    || history.seed() != geography.state().seed() || cycle < history.startCycle()
                    || cycle > nativeData.getSimulationCycle()) return;
            int country = geography.state().countryAt(position.getX(), position.getZ());
            if (country < 0) return;
            var region = CivicChronicleSource.countryRegion(history.seed(), country);
            if (!history.containsRegion(region)) return;
            var update = DestructionHistoryProjection.observe(history, DestructionService.data(server).ledger(), event,
                    region, cycle, needed ? DestructionHistoryProjection.Physical.DAMAGED_AIR : DestructionHistoryProjection.Physical.ORIGINAL);
            if (update.changed()) nativeData.setDirty();
            // The retained first gap already makes the archive incomplete.
            // Replaying the same journal must not inflate it on every tick.
            if (update.blocked() != null && history.captureGap().count() == 0) {
                history.noteCaptureFailure(update.blocked(), cycle); nativeData.setDirty();
            }
        } catch (RuntimeException failure) {
            LogUtils.getLogger().warn("Destruction history observation failed; original journal and native work retained", failure);
        }
    }
}
