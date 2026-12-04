package com.huntersandgates.transport.service;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.transport.service.mixin.MtrMainAccessor;
import com.huntersandgates.transport.service.mixin.MtrSimulatorsAccessor;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import org.mtr.MTR;
import org.mtr.config.Config;
import org.mtr.core.data.*;
import org.mtr.core.serializer.JsonReader;
import org.mtr.core.simulation.Simulator;
import org.mtr.core.tool.Angle;
import org.mtr.libraries.com.google.gson.JsonObject;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArrayList;

/** Exact MTR 4.1.0-beta.2 API boundary. Uses its existing simulator, never creates another scheduler. */
public final class MtrNativeAdapter {
    private MtrNativeAdapter() {}
    public static void configure(net.minecraft.server.MinecraftServer server) {
        Config.init(server.getServerDirectory());
        JsonObject values = new JsonObject(); values.addProperty("webserverPort", -1);
        values.addProperty("useThreadedSimulation", false); values.addProperty("useThreadedFileLoading", false);
        Config.getServer().updateData(new JsonReader(values));
        Config.save();
        if (Config.getServer().getUseThreadedSimulation() || Config.getServer().getWebserverPort() > 0)
            throw new IllegalStateException("Transport requires the Minecraft-owned native clock and no network listener");
    }
    public static Optional<Simulator> simulator(ServerLevel level) {
        CountryServer.requireThread(level.getServer());
        if (Config.getServer().getUseThreadedSimulation()) throw new IllegalStateException("A threaded simulator cannot be observed from the Minecraft thread");
        var main = MtrMainAccessor.huntersgates$main(); if (main == null) return Optional.empty();
        return ((MtrSimulatorsAccessor) main).huntersgates$simulators().stream()
                .filter(s -> s.dimension.equals(MTR.getWorldId(level))).findFirst();
    }
    public static long stableId(String key) { return UUID.nameUUIDFromBytes(("huntersgates:mtr:" + key).getBytes(StandardCharsets.UTF_8)).getMostSignificantBits(); }
    public static JsonReader identity(String key, TransportMode mode) {
        JsonObject value = new JsonObject(); value.addProperty("id", stableId(key)); value.addProperty("transportMode", mode.toString());
        return new JsonReader(value);
    }
    public static Angle heading(Position a, Position b) { return Angle.fromAngle((float) Math.toDegrees(Math.atan2(b.getZ() - a.getZ(), b.getX() - a.getX()))); }
    public static Rail rail(Position a, Angle angleA, Position b, Angle angleB, TransportMode mode, boolean platform, boolean siding, boolean runway) {
        var styles = mode == TransportMode.TRAIN ? ObjectArrayList.of(siding ? "default_3d_siding" : "default_3d") : new ObjectArrayList<String>();
        Rail rail = Rail.newRail(a, angleA, b, angleB, Rail.Shape.QUADRATIC, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, styles,
                platform ? 40 : siding ? 30 : mode == TransportMode.AIRPLANE ? 180 : mode == TransportMode.BOAT ? 30 : 100,
                platform ? 40 : siding ? 30 : mode == TransportMode.AIRPLANE ? 180 : mode == TransportMode.BOAT ? 30 : 100,
                platform, siding, !platform && !siding, runway, true, mode);
        if (!rail.isValid()) throw new IllegalArgumentException("Native MTR rejects rail " + a + " to " + b + " (" + angleA + "," + angleB + ")");
        return rail;
    }
    public static Rail straight(Position a, Position b, TransportMode mode, boolean platform, boolean siding) {
        Angle angle = heading(a, b); return rail(a, angle, b, angle.getOpposite(), mode, platform, siding, false);
    }
    public static VehicleCar car(TransportMode mode) {
        return switch (mode) {
            case TRAIN -> new VehicleCar("light_rail_3r_rht", 23, 2, 36, -7.5, 7.5, 0, 0);
            case BOAT -> new VehicleCar("oak_boat_medium_two_level", 5, 2, 12, -1, 1, 0, 0);
            case AIRPLANE -> new VehicleCar("a320", 30, 2, 48, -14.25, -2, 0, 0);
            default -> throw new IllegalArgumentException("No reviewed vehicle for mode");
        };
    }
}
