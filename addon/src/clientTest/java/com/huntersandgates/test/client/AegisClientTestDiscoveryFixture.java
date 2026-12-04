package com.huntersandgates.test.client;

import com.huntersandgates.equipment.UniqueAegisLedger;
import com.huntersandgates.equipment.NativeAegisDiscovery;

import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Test-source-only receipt fixture; never packaged and never evidence of a live God discovery. */
public final class AegisClientTestDiscoveryFixture {
    public static ItemStack seed(ServerPlayer finder){
        var ledger=UniqueAegisLedger.get(finder.getServer());
        try{
            // Test-only reflection avoids a split named-module package without
            // exposing the private receipt minting API in production.
            var discover=UniqueAegisLedger.class.getDeclaredMethod("discover",UUID.class,UUID.class,String.class,String.class);
            if(!discover.trySetAccessible())throw new AssertionError("Native test receipt access unavailable");
            var record=(UniqueAegisLedger.Discovery)((java.util.Optional<?>)discover.invoke(ledger,finder.getUUID(),
                UUID.randomUUID(),"controlled_test_encounter","controlled_test_marker")).orElseThrow();
            var core=NativeAegisDiscovery.class.getDeclaredMethod("core",UniqueAegisLedger.Discovery.class);
            if(!core.trySetAccessible())throw new AssertionError("Native test core access unavailable");
            return (ItemStack)core.invoke(null,record);
        }catch(ReflectiveOperationException failure){
            throw new AssertionError("Cannot prepare the controlled discovery receipt",failure);
        }
    }
    private AegisClientTestDiscoveryFixture(){}
}
