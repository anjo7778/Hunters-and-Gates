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
    public static final String DISABLED_BATCH="huntersgates_pvp_disabled";
    public static final String SHARED_JOB_BATCH="huntersgates_unrestricted_job_opponents";
    private record Scope(boolean enabled,boolean original,com.huntersandgates.policy.PowerPolicy jobRules,String batch,int originalNativeLimit) {}
    private record Restoration(boolean original,boolean restored) {}
    private static final Map<MinecraftServer,Scope> SCOPES=new IdentityHashMap<>();
    private static final Map<MinecraftServer,Map<GameTestInfo,Registration>> TESTS=new IdentityHashMap<>();
    private static final Map<MinecraftServer,List<Restoration>> RESTORED=new IdentityHashMap<>();
    private PvpBatchFixture() {}

    @BeforeBatch(batch=ENABLED_BATCH) public static void enable(ServerLevel level){begin(level,true);}
    @AfterBatch(batch=ENABLED_BATCH) public static void restoreEnabled(ServerLevel level){end(level,true);}
    @BeforeBatch(batch=DISABLED_BATCH) public static void disable(ServerLevel level){begin(level,false);}
    @AfterBatch(batch=DISABLED_BATCH) public static void restoreDisabled(ServerLevel level){end(level,false);}
    @BeforeBatch(batch=SHARED_JOB_BATCH) public static void enableSharedJobs(ServerLevel level){begin(level,true,true);}
    @AfterBatch(batch=SHARED_JOB_BATCH) public static void restoreSharedJobs(ServerLevel level){end(level,true,SHARED_JOB_BATCH);}

    private static MinecraftServer checked(ServerLevel level){
        var server=level.getServer();
        if(!(server instanceof GameTestServer)||!server.isSameThread()||server.isPublished()
                ||!ModList.get().isLoaded(HuntersGatesTestMod.MOD_ID))
            throw new IllegalStateException("PvP fixture requires the unpublished GameTestServer and test-only mod profile on its server thread");
        return server;
    }
    /** Normal Alpha 1 can borrow cleanup tracking only for its two original NPC Ranger cases.
     * All PvP policy and shared-job setters still require checked(GameTestServer) above. */
    private static MinecraftServer observationServer(GameTestHelper helper,boolean opposingPlayers){
        var server=helper.getLevel().getServer();
        if(server instanceof GameTestServer)return checked(helper.getLevel());
        if(opposingPlayers||!server.isSameThread()||!ModList.get().isLoaded(HuntersGatesTestMod.MOD_ID)
                ||!Boolean.getBoolean("huntersgates.alpha1Native"))
            throw new IllegalStateException("Normal-server cleanup requires the exact active Alpha 1 NPC component owner");
        try{
            var owner=Class.forName("com.huntersandgates.test.Alpha1NativeRunner");
            if(!Boolean.TRUE.equals(owner.getMethod("ownsRangerObservation",GameTestHelper.class).invoke(null,helper)))
                throw new IllegalStateException("This native test is not owned by the checked Alpha 1 component runner");
        }catch(ReflectiveOperationException unavailable){
            throw new IllegalStateException("Original Alpha 1 native runner is unavailable; cleanup authority was not broadened",unavailable);
        }
        return server;
    }
    private static void begin(ServerLevel level,boolean enabled){begin(level,enabled,false);}
    private static void begin(ServerLevel level,boolean enabled,boolean sharedJobs){
        var server=checked(level);
        if(SCOPES.containsKey(server))throw new IllegalStateException("Overlapping PvP batches are unsupported; policy was not changed");
        var tests=TESTS.get(server);
        if(tests!=null){
            for(var registration:List.copyOf(tests.values()))if(registration.test.isDone())registration.close();
            if(!tests.isEmpty())throw new IllegalStateException("A different live tracked test overlaps the PvP batch; policy was not changed");
        }
        for(var receipt:RESTORED.getOrDefault(server,List.of()))if(receipt.original()!=receipt.restored())
            throw new IllegalStateException("A preceding PvP fixture did not restore its exact original policy");
        var originalRules=sharedJobs?com.huntersandgates.policy.PowerPolicyServer.policy(server):null;
        var scope=new Scope(enabled,server.isPvpAllowed(),originalRules,sharedJobs?SHARED_JOB_BATCH:enabled?ENABLED_BATCH:DISABLED_BATCH,
                sharedJobs?server.overworld().getGameRules().getInt(net.solocraft.init.SololevelingModGameRules.SOLO_LEVELING_MONARCH_LIMIT):0);
        SCOPES.put(server,scope);
        try{
            if(sharedJobs){
                var rules=originalRules.monarchs();
                var unrestricted=originalRules.withMonarchs(new com.huntersandgates.monarch.MonarchRules(
                        com.huntersandgates.monarch.MonarchRules.Mode.UNRESTRICTED,rules.exceptionalAwakenings(),rules.candidateChancePerMillion()));
                com.huntersandgates.policy.PowerPolicyServer.update(server,com.huntersandgates.policy.PowerPolicyServer.revision(server),unrestricted);
                if(!com.huntersandgates.policy.PowerPolicyServer.policy(server).equals(unrestricted))throw new IllegalStateException("Explicit unrestricted physics world rules were refused");
                // Exactly the two original pairs: a finite native server capacity,
                // not direct ledger writes or an unlimited claim bypass.
                server.overworld().getGameRules().getRule(net.solocraft.init.SololevelingModGameRules.SOLO_LEVELING_MONARCH_LIMIT).set(4,server);
                if(server.overworld().getGameRules().getInt(net.solocraft.init.SololevelingModGameRules.SOLO_LEVELING_MONARCH_LIMIT)!=4)
                    throw new IllegalStateException("Explicit four-player native physics capacity was refused");
            }
            server.setPvpAllowed(enabled);
            if(server.isPvpAllowed()!=enabled)throw new IllegalStateException("Native test PvP setter did not accept the requested scope");
        }catch(RuntimeException|Error failure){
            try{cleanupAll(()->server.setPvpAllowed(scope.original()),()->restoreJobRules(server,scope),()->SCOPES.remove(server));}
            catch(RuntimeException|Error cleanup){failure.addSuppressed(cleanup);}
            throw failure;
        }
    }
    private static void restoreJobRules(MinecraftServer server,Scope scope){
        if(scope.jobRules()==null)return;
        cleanupAll(()->{
            com.huntersandgates.policy.PowerPolicyServer.update(server,com.huntersandgates.policy.PowerPolicyServer.revision(server),scope.jobRules());
            if(!com.huntersandgates.policy.PowerPolicyServer.policy(server).equals(scope.jobRules()))throw new IllegalStateException("Original native class advancement world rules were not restored");
        },()->{
            server.overworld().getGameRules().getRule(net.solocraft.init.SololevelingModGameRules.SOLO_LEVELING_MONARCH_LIMIT).set(scope.originalNativeLimit(),server);
            if(server.overworld().getGameRules().getInt(net.solocraft.init.SololevelingModGameRules.SOLO_LEVELING_MONARCH_LIMIT)!=scope.originalNativeLimit())
                throw new IllegalStateException("Original native Monarch server capacity was not restored");
        });
    }
    private static void end(ServerLevel level,boolean expected){end(level,expected,expected?ENABLED_BATCH:DISABLED_BATCH);}
    private static void end(ServerLevel level,boolean expected,String batch){
        var server=checked(level);var scope=SCOPES.get(server);
        if(scope==null)return;
        if(scope.enabled()!=expected||!scope.batch().equals(batch))throw new IllegalStateException("A different PvP scope owns this server; refusing a foreign restore");
        cleanupAll(()->closeTracked(server),()->{
            server.setPvpAllowed(scope.original());
            if(server.isPvpAllowed()!=scope.original())throw new IllegalStateException("Native PvP policy did not restore exactly");
        },()->restoreJobRules(server,scope),()->{
            SCOPES.remove(server);
            var receipts=RESTORED.computeIfAbsent(server,key->new ArrayList<>());
            if(receipts.size()==16)receipts.removeFirst();
            receipts.add(new Restoration(scope.original(),server.isPvpAllowed()));
        });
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
        var server=observationServer(helper,opposingPlayers);var scope=SCOPES.get(server);
        String batch=helper.testInfo.getTestFunction().batchName();
        boolean enabled=ENABLED_BATCH.equals(batch)||SHARED_JOB_BATCH.equals(batch),disabled=DISABLED_BATCH.equals(batch);
        if(opposingPlayers!=enabled||((enabled||disabled)&&(scope==null||scope.enabled()!=enabled||!scope.batch().equals(batch)))
                ||(!(enabled||disabled)&&scope!=null))throw new IllegalStateException("Test does not own a compatible serialized PvP batch");
        if(scope!=null&&server.isPvpAllowed()!=scope.enabled())throw new IllegalStateException("Native PvP policy changed inside an owned batch");
        if(SHARED_JOB_BATCH.equals(batch)&&com.huntersandgates.monarch.MonarchWorldSettings.mode(server)!=com.huntersandgates.monarch.MonarchRules.Mode.UNRESTRICTED)
            throw new IllegalStateException("Shared-job physics lost its explicit unrestricted native world scope");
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
        var server=event.getServer();
        if(!(server instanceof GameTestServer)){closeTracked(server);TESTS.remove(server);return;}
        var scope=SCOPES.get(server);
        try{if(scope!=null)end(server.overworld(),scope.enabled(),scope.batch());else closeTracked(server);}
        finally{RESTORED.remove(server);TESTS.remove(server);}
    }
}
