package com.huntersandgates.transport.service;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.roads.NativeProviderStreetObservation;
import com.huntersandgates.transport.roads.NativeStreetStrip;
import com.huntersandgates.worldgen.provider.CityProviderBinding;
import com.huntersandgates.worldgen.provider.CityProviderServer;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;

/** Adapts admitted, loaded native street observations to the existing route
 * owner. These queries create no tickets, endpoint permissions, commissioning
 * receipts, chunk tickets or provider admission. */
public final class NativeRoadNavigation {
    private static final String POLICY = "huntersgates:native_road_navigation:v1";
    private NativeRoadNavigation() {}

    public static Optional<RoadVehicleRoute.Path> discover(ServerLevel level,Point start,Point end,int halfWidth) {
        CountryServer.requireThread(level.getServer());
        if(start==null||end==null||start.equals(end)||halfWidth<1||halfWidth>NativeStreetStrip.MAX_HALF_WIDTH)
            return Optional.empty();
        try {
            return NativeProviderStreetObservation.discoverCorridor(level,start,end,halfWidth)
                    .flatMap(NativeProviderStreetObservation.DiscoveryObservation::corridor)
                    .flatMap(observation->RoadVehicleRoute.observed(providerFingerprint(observation.provider()),
                            observation.evidence(),observation.halfWidth()));
        } catch(IllegalArgumentException|IllegalStateException unavailable) {
            return Optional.empty();
        }
    }

    /** Re-observe only the saved route, then require its exact source identity
     * and canonical references. Changed pavement must not silently reroute a
     * saved ticket or reuse its previous height observation. */
    public static Optional<RoadVehicleRoute.Path> restore(ServerLevel level,List<String> references) {
        CountryServer.requireThread(level.getServer());
        var saved=RoadVehicleRoute.nativeReference(references).orElse(null);
        if(saved==null)return Optional.empty();
        var binding=CityProviderServer.bindingFor(level).orElse(null);
        if(binding==null||!saved.providerFingerprint().equals(providerFingerprint(binding)))return Optional.empty();
        try {
            return NativeProviderStreetObservation.observeCorridor(level,saved.observationCorners(),saved.halfWidth())
                    .filter(observation->binding.equals(observation.provider()))
                    .flatMap(observation->RoadVehicleRoute.restoreObserved(providerFingerprint(observation.provider()),
                            observation.evidence(),observation.halfWidth(),references));
        } catch(IllegalArgumentException|IllegalStateException unavailable) {
            return Optional.empty();
        }
    }

    /** Current generator/settings must still match the exact saved provider.
     * This identity check alone does not establish live pavement clearance. */
    public static boolean matchesProvider(ServerLevel level,RoadVehicleRoute.Path path) {
        CountryServer.requireThread(level.getServer());
        return matchingBinding(level,path).filter(binding->
                NativeProviderStreetObservation.observeColumns(level,binding,List.of()).isPresent()).isPresent();
    }

    /** Every requested cell must still have the immutable route's exact height,
     * native road-lot identity, asphalt, support, dry surface and headroom. The
     * batch is bounded and loaded-only; entity clearance remains with the
     * native vehicle adapter. No previous successful check is cached. */
    public static boolean traversableLoaded(ServerLevel level,RoadVehicleRoute.Path path,
                                             List<NativeStreetStrip.Point> columns) {
        CountryServer.requireThread(level.getServer());
        if(path==null||!path.nativeObserved()||columns==null||columns.isEmpty()
                ||columns.size()>NativeProviderStreetObservation.MAX_LIVE_COLUMNS)return false;
        int[] expected=new int[columns.size()];
        for(int i=0;i<columns.size();i++) {
            var at=columns.get(i);if(at==null)return false;
            var height=path.surface16(at.x(),at.z());if(height.isEmpty())return false;
            expected[i]=height.getAsInt();
        }
        var binding=matchingBinding(level,path).orElse(null);
        if(binding==null)return false;
        var actual=NativeProviderStreetObservation.observeColumns(level,binding,columns).orElse(null);
        if(actual==null||actual.size()!=expected.length)return false;
        for(int i=0;i<expected.length;i++)if(actual.get(i).reason()!=NativeStreetStrip.Reason.CLEAR
                ||actual.get(i).surface16()!=expected[i])return false;
        return true;
    }

    private static Optional<CityProviderBinding> matchingBinding(ServerLevel level,RoadVehicleRoute.Path path) {
        if(path==null||!path.nativeObserved())return Optional.empty();
        return CityProviderServer.bindingFor(level).filter(binding->providerFingerprint(binding).equals(path.nativeProviderFingerprint()));
    }

    /** Versioned, unambiguous encoding of all admission fields. NBT text order
     * and implementation-specific toString formats cannot change save identity. */
    public static String providerFingerprint(CityProviderBinding binding) {
        Objects.requireNonNull(binding);
        try {
            var digest=MessageDigest.getInstance("SHA-256");
            text(digest,POLICY);
            digest.update(ByteBuffer.allocate(Integer.BYTES).putInt(1).array()); // CityProviderBinding schema
            text(digest,binding.provider());text(digest,binding.version());
            digest.update(ByteBuffer.allocate(Long.BYTES).putLong(binding.seed()).array());
            text(digest,binding.dimension());text(digest,binding.configurationHash());
            return HexFormat.of().formatHex(digest.digest());
        } catch(NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException("Java runtime has no SHA-256",unavailable);
        }
    }

    private static void text(MessageDigest digest,String value) {
        byte[] bytes=value.getBytes(StandardCharsets.UTF_8);
        digest.update(ByteBuffer.allocate(Integer.BYTES).putInt(bytes.length).array());digest.update(bytes);
    }
}
