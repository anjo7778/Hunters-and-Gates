package com.huntersandgates.transport.service;

import com.huntersandgates.worldgen.provider.CityProviderBinding;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class NativeRoadNavigationTest {
    @Test void providerIdentityUsesTheVersionedCanonicalEncoding() {
        var binding=new CityProviderBinding("cityworld:cityworld","0.1.0",-1_234_567_890_123_456_789L,
                "minecraft:overworld","ab".repeat(32));
        // Independently generated with SHA-256 over length-prefixed UTF-8
        // fields, big-endian schema int and signed big-endian seed long.
        assertEquals("5f161e80d473cb8f67c3028ee420852f87a2cc94e5d16f7d6d2f051390afed29",NativeRoadNavigation.providerFingerprint(binding));
        assertEquals(NativeRoadNavigation.providerFingerprint(binding),NativeRoadNavigation.providerFingerprint(
                new CityProviderBinding(binding.provider(),binding.version(),binding.seed(),binding.dimension(),binding.configurationHash())));
    }

    @Test void everyAdmissionFieldParticipatesInRouteIdentity() {
        var original=new CityProviderBinding("cityworld:cityworld","0.1.0",12,"minecraft:overworld","a".repeat(64));
        String fingerprint=NativeRoadNavigation.providerFingerprint(original);
        var different=List.of(
                new CityProviderBinding("cityworld:other","0.1.0",12,"minecraft:overworld","a".repeat(64)),
                new CityProviderBinding("cityworld:cityworld","0.1.1",12,"minecraft:overworld","a".repeat(64)),
                new CityProviderBinding("cityworld:cityworld","0.1.0",13,"minecraft:overworld","a".repeat(64)),
                new CityProviderBinding("cityworld:cityworld","0.1.0",12,"minecraft:the_nether","a".repeat(64)),
                new CityProviderBinding("cityworld:cityworld","0.1.0",12,"minecraft:overworld","b".repeat(64)));
        for(var binding:different)assertNotEquals(fingerprint,NativeRoadNavigation.providerFingerprint(binding));
        assertEquals(different.size(),different.stream().map(NativeRoadNavigation::providerFingerprint).distinct().count());
    }
}
