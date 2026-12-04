package com.huntersandgates.test.equipment;

import com.huntersandgates.equipment.UniqueAegisLedger;
import com.huntersandgates.equipment.NativeAegisDiscovery;

import java.util.Collections;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Test-source-only receipt fixture; never packaged and never evidence of a live God discovery. */
public final class AegisGameTestDiscoveryFixture {
    private static final Set<UniqueAegisLedger> CONTROLLED=Collections.newSetFromMap(new WeakHashMap<>());
    public static ItemStack seed(ServerPlayer finder){
        return seed(finder.getServer(),finder.getUUID());
    }
    private static void requireComponentWorld(MinecraftServer server){
        if(server==null||!server.isSameThread())throw new AssertionError("Controlled receipt requires the synchronous server thread");
        if(Boolean.getBoolean("huntersgates.godAcquisition")||Boolean.getBoolean("huntersgates.npcAegisAcquisition"))
            throw new AssertionError("Synthetic receipts are forbidden in genuine acquisition runs");
    }
    private static ItemStack seed(MinecraftServer server,UUID finder){
        requireComponentWorld(server);
        var ledger=UniqueAegisLedger.get(server);
        try{
            // Test-only reflection avoids a split named-module package without
            // exposing the private receipt minting API in production.
            var discover=UniqueAegisLedger.class.getDeclaredMethod("discover",UUID.class,UUID.class,String.class,String.class);
            if(!discover.trySetAccessible())throw new AssertionError("Native test receipt access unavailable");
            var record=(UniqueAegisLedger.Discovery)((java.util.Optional<?>)discover.invoke(ledger,finder,
                UUID.randomUUID(),"controlled_test_encounter","controlled_test_marker")).orElseThrow();
            var core=NativeAegisDiscovery.class.getDeclaredMethod("core",UniqueAegisLedger.Discovery.class);
            if(!core.trySetAccessible())throw new AssertionError("Native test core access unavailable");
            var stack=(ItemStack)core.invoke(null,record);
            CONTROLLED.add(ledger);return stack;
        }catch(ReflectiveOperationException failure){
            throw new AssertionError("Cannot prepare the controlled discovery receipt",failure);
        }
    }
    /**
     * Synchronous component-only failure injection. The previous ledger must
     * itself have been seeded by this fixture; a genuine discovery is never
     * replaced. No tick, disk save or native acquisition runs inside this scope.
     */
    public static void withIsolatedNpcReceipt(ServerPlayer context,UUID finder,Consumer<ItemStack> action){
        var server=context.getServer();requireComponentWorld(server);
        var previous=UniqueAegisLedger.get(server);
        if(!CONTROLLED.contains(previous)||previous.discovery().isEmpty())
            throw new AssertionError("Only an existing controlled component receipt may be scoped");
        var storage=server.overworld().getDataStorage();var isolated=new UniqueAegisLedger();
        try{
            storage.set(UniqueAegisLedger.NAME,isolated);
            action.accept(seed(server,finder));
        }finally{
            storage.set(UniqueAegisLedger.NAME,previous);
            CONTROLLED.remove(isolated);
        }
    }
    /** Controlled isolated receipt for service-level ward tests, never evidence of natural God loot. */
    public static void withIsolatedWardReceipt(MinecraftServer server,UUID finder,Consumer<ItemStack> action){
        requireComponentWorld(server);
        var previous=UniqueAegisLedger.get(server);
        var storage=server.overworld().getDataStorage();
        var isolated=new UniqueAegisLedger();
        try{
            storage.set(UniqueAegisLedger.NAME,isolated);
            action.accept(seed(server,finder));
        }finally{
            storage.set(UniqueAegisLedger.NAME,previous);
            CONTROLLED.remove(isolated);
        }
    }
    private AegisGameTestDiscoveryFixture(){}
}
