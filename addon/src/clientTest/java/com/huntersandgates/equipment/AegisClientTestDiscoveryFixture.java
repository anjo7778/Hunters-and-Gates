package com.huntersandgates.equipment;

import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Test-source-only receipt fixture; never packaged and never evidence of a live God discovery. */
public final class AegisClientTestDiscoveryFixture {
    public static ItemStack seed(ServerPlayer finder){
        var ledger=UniqueAegisLedger.get(finder.getServer());
        var record=ledger.discover(finder.getUUID(),UUID.randomUUID(),"controlled_test_encounter","controlled_test_marker").orElseThrow();
        return NativeAegisDiscovery.core(record);
    }
    private AegisClientTestDiscoveryFixture(){}
}
