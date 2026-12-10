package com.huntersandgates.test;

import java.util.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;

/** Disposable GameTestServer batch policy only; excluded from the production addon. */
@GameTestHolder("huntersgates") @EventBusSubscriber(modid=HuntersGatesTestMod.MOD_ID)
public final class PvpBatchFixture {
    public static final String ENABLED_BATCH="huntersgates_opposing_players";
    // This scene deliberately changes the global Monarch mode. Keep its native PvP
    // combat serialized apart from baseline tests that acquire retired families.
    public static final String IRON_AUTHORITY_BATCH="huntersgates_iron_authority_players";
    public static final String SOVEREIGN_RESISTANCE_BATCH="huntersgates_monarch_sovereign_players";
    public static final String DISABLED_BATCH="huntersgates_pvp_disabled";
    private record Scope(boolean enabled,boolean original) {}
    private record Restoration(boolean original,boolean restored) {}
    private static final Map<MinecraftServer,Scope> SCOPES=new IdentityHashMap<>();
    private static final Map<MinecraftServer,Map<GameTestInfo,Registration>> TESTS=new IdentityHashMap<>();
    private static final Map<MinecraftServer,List<Restoration>> RESTORED=new IdentityHashMap<>();
    private PvpBatchFixture() {}

    @BeforeBatch(batch=ENABLED_BATCH) public static void enable(ServerLevel level){begin(level,true);}
    @AfterBatch(batch=ENABLED_BATCH) public static void restoreEnabled(ServerLevel level){end(level,true);}
    @BeforeBatch(batch=IRON_AUTHORITY_BATCH) public static void enableIronAuthority(ServerLevel level){begin(level,true);}
    @AfterBatch(batch=IRON_AUTHORITY_BATCH) public static void restoreIronAuthority(ServerLevel level){end(level,true);}
    @BeforeBatch(batch=SOVEREIGN_RESISTANCE_BATCH) public static void enableSovereignResistance(ServerLevel level){begin(level,true);}
    @AfterBatch(batch=SOVEREIGN_RESISTANCE_BATCH) public static void restoreSovereignResistance(ServerLevel level){end(level,true);}
    @BeforeBatch(batch=DISABLED_BATCH) public static void disable(ServerLevel level){begin(level,false);}
    @AfterBatch(batch=DISABLED_BATCH) public static void restoreDisabled(ServerLevel level){end(level,false);}

    private static MinecraftServer checked(ServerLevel level){
        var server=level.getServer();
        if(!(server instanceof GameTestServer)||!server.isSameThread()||server.isPublished()
                ||!ModList.get().isLoaded(HuntersGatesTestMod.MOD_ID))
            throw new IllegalStateException("PvP fixture requires the unpublished GameTestServer and test-only mod profile on its server thread");
        return server;
    }
    private static void begin(ServerLevel level,boolean enabled){
        var server=checked(level);
        if(SCOPES.containsKey(server))throw new IllegalStateException("Overlapping PvP batches are unsupported; policy was not changed");
        var tests=TESTS.get(server);
        if(tests!=null){
            for(var registration:List.copyOf(tests.values()))if(registration.test.isDone())registration.close();
            if(!tests.isEmpty())throw new IllegalStateException("A different live tracked test overlaps the PvP batch; policy was not changed");
        }
        for(var receipt:RESTORED.getOrDefault(server,List.of()))if(receipt.original()!=receipt.restored())
            throw new IllegalStateException("A preceding PvP fixture did not restore its exact original policy");
        var scope=new Scope(enabled,server.isPvpAllowed());SCOPES.put(server,scope);
        server.setPvpAllowed(enabled);
        if(server.isPvpAllowed()!=enabled){SCOPES.remove(server);server.setPvpAllowed(scope.original());throw new IllegalStateException("Native test PvP setter did not accept the requested scope");}
    }
    private static void end(ServerLevel level,boolean expected){
        var server=checked(level);var scope=SCOPES.get(server);
        if(scope==null)return; // Runner.stop may repeat the already-finished batch hook.
        if(scope.enabled()!=expected)throw new IllegalStateException("A different PvP scope owns this server; refusing a foreign restore");
        try{
            closeTracked(server);
        }finally{
            server.setPvpAllowed(scope.original());SCOPES.remove(server);
            var receipts=RESTORED.computeIfAbsent(server,key->new ArrayList<>());
            if(receipts.size()==16)receipts.removeFirst();
            receipts.add(new Restoration(scope.original(),server.isPvpAllowed()));
            if(server.isPvpAllowed()!=scope.original())throw new IllegalStateException("Native PvP policy did not restore exactly");
        }
    }
    private static void closeTracked(MinecraftServer server){
        var tests=TESTS.get(server);if(tests!=null)cleanupAll(List.copyOf(tests.values()).stream().map(r->(Runnable)r::close).toArray(Runnable[]::new));
    }
    static void cleanupAll(Runnable... tasks){
        Throwable failure=null;
        for(var task:tasks)try{task.run();}catch(RuntimeException|Error error){if(failure==null)failure=error;else failure.addSuppressed(error);}
        if(failure instanceof RuntimeException error)throw error;
        if(failure instanceof Error error)throw error;
    }
    public static boolean originalPolicy(ServerLevel level){
        var scope=SCOPES.get(checked(level));if(scope==null)throw new IllegalStateException("No PvP batch scope is active");return scope.original();
    }
    public static Registration observe(GameTestHelper helper,boolean opposingPlayers,Runnable cleanup){
        var server=checked(helper.getLevel());var scope=SCOPES.get(server);
        String batch=helper.testInfo.getTestFunction().batchName();
        boolean enabled=ENABLED_BATCH.equals(batch)||IRON_AUTHORITY_BATCH.equals(batch)||SOVEREIGN_RESISTANCE_BATCH.equals(batch),disabled=DISABLED_BATCH.equals(batch);
        if(opposingPlayers!=enabled||((enabled||disabled)&&(scope==null||scope.enabled()!=enabled))
                ||(!(enabled||disabled)&&scope!=null))throw new IllegalStateException("Test does not own a compatible serialized PvP batch");
        if(scope!=null&&server.isPvpAllowed()!=scope.enabled())throw new IllegalStateException("Native PvP policy changed inside an owned batch");
        var registration=new Registration(server,helper.testInfo,Objects.requireNonNull(cleanup));
        if(TESTS.computeIfAbsent(server,key->new IdentityHashMap<>()).putIfAbsent(helper.testInfo,registration)!=null)
            throw new IllegalStateException("Test cleanup was already registered");
        helper.testInfo.addListener(new GameTestListener(){
            @Override public void testStructureLoaded(GameTestInfo test) {}
            @Override public void testPassed(GameTestInfo test,GameTestRunner runner){registration.close();}
            @Override public void testFailed(GameTestInfo test,GameTestRunner runner){registration.close();}
            @Override public void testAddedForRerun(GameTestInfo oldTest,GameTestInfo newTest,GameTestRunner runner){registration.close();}
        });
        return registration;
    }
    public static final class Registration implements AutoCloseable {
        private final MinecraftServer server;private final GameTestInfo test;private final Runnable cleanup;private boolean closed;
        private Registration(MinecraftServer server,GameTestInfo test,Runnable cleanup){this.server=server;this.test=test;this.cleanup=cleanup;}
        @Override public void close(){
            if(closed)return;closed=true;
            var tests=TESTS.get(server);if(tests!=null){tests.remove(test);if(tests.isEmpty())TESTS.remove(server);}
            cleanup.run();
        }
    }
    @SubscribeEvent public static void stopping(ServerStoppingEvent event){
        var server=event.getServer();if(!(server instanceof GameTestServer))return;
        var scope=SCOPES.get(server);
        try{if(scope!=null)end(server.overworld(),scope.enabled());else closeTracked(server);}
        finally{RESTORED.remove(server);TESTS.remove(server);}
    }
}
