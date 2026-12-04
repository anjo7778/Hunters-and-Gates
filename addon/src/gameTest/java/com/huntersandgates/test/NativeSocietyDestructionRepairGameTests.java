package com.huntersandgates.test;

import com.huntersandgates.destruction.DestructionCityBridge;
import com.huntersandgates.destruction.DestructionLedger;
import com.huntersandgates.destruction.DestructionPolicy;
import com.huntersandgates.destruction.DestructionProfile;
import com.huntersandgates.destruction.DestructionSavedData;
import com.huntersandgates.destruction.DestructionService;
import com.huntersandgates.monster.MonsterSocietyServer;
import com.huntersandgates.monster.NativeMonsterGateBridge;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Paid repairs through actual world writes, native wallets, player login and gate reconciliation. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyDestructionRepairGameTests {
    private static final String BATCH="huntersgates_destruction_repairs";
    private NativeSocietyDestructionRepairGameTests() {}

    @GameTest(template="empty",timeoutTicks=60,batch=BATCH)
    public static void nativeWalletPaysForActualRestorationExactlyOnce(GameTestHelper h){
        try(var f=new Fixture(h,20,true)){
            f.clearGate();f.sponsor();
            long before=PlayerGuildFunds.balance(f.hunter.player);
            h.assertTrue(before==20&&f.level.getBlockState(f.wall).isAir(),"Sponsorship alone does not charge or restore");
            f.repairs();
            h.assertTrue(f.level.getBlockState(f.wall).is(Blocks.STONE)&&f.entry().status()==DestructionLedger.Status.RESTORED,
                    "The real journaled block is restored after native clearance");
            h.assertTrue(PlayerGuildFunds.balance(f.hunter.player)==before-1,"One actual block restoration spends one native gold");
            h.assertTrue(f.job().credited()==1&&f.job().spent()==1&&f.job().available()==0,"The receipt matches exactly one committed paid repair");
            f.repairs();f.repairs();
            h.assertTrue(PlayerGuildFunds.balance(f.hunter.player)==before-1&&f.job().spent()==1,"Reprocessing cannot bill the completed repair twice");
        }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=60,batch=BATCH)
    public static void emptyWalletLeavesDamagePendingUntilRealFundsBecomeAvailable(GameTestHelper h){
        try(var f=new Fixture(h,0,true)){
            f.clearGate();f.sponsor();f.repairs();
            h.assertTrue(f.level.getBlockState(f.wall).isAir()&&f.entry().status()==DestructionLedger.Status.DAMAGED,
                    "An empty native wallet cannot receive a free restoration");
            h.assertTrue(PlayerGuildFunds.balance(f.hunter.player)==0&&f.job().credited()==0&&f.job().spent()==0,
                    "An unsuccessful payment creates no credit or spending receipt");
            PlayerGuildFunds.add(f.hunter.player,3);
            h.assertTrue(PlayerGuildFunds.balance(f.hunter.player)==3,"The native wallet accepted actual funding");
            f.repairs();
            h.assertTrue(f.level.getBlockState(f.wall).is(Blocks.STONE)&&PlayerGuildFunds.balance(f.hunter.player)==2
                    &&f.job().spent()==1,"The existing pending job resumes once its real wallet can pay");
        }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=60,batch=BATCH)
    public static void failingNativePlacementListenerCannotLeaveAFreeRestoration(GameTestHelper h){
        try(var f=new Fixture(h,20,true)){
            f.clearGate();f.sponsor();
            Consumer<BlockEvent.EntityPlaceEvent> failure=event->{
                if(event.getLevel()==f.level&&event.getPos().equals(f.wall))
                    throw new IllegalStateException("Intentional native reconstruction placement failure");
            };
            NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class,failure);
            try{f.repairs();}finally{NeoForge.EVENT_BUS.unregister(failure);}
            boolean committed=f.level.getBlockState(f.wall).is(Blocks.STONE)
                    &&f.entry().status()==DestructionLedger.Status.RESTORED
                    &&PlayerGuildFunds.balance(f.hunter.player)==19&&f.job().spent()==1;
            boolean compensated=f.level.getBlockState(f.wall).isAir()
                    &&f.entry().status()==DestructionLedger.Status.DAMAGED
                    &&PlayerGuildFunds.balance(f.hunter.player)==20&&f.job().spent()==0;
            h.assertTrue(committed||compensated,"A native placement exception settles the observed world state: paid restoration or refunded pending damage");
        }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=60,batch=BATCH)
    public static void editedThenRemovedPositionCannotBeRestoredOrCharged(GameTestHelper h){
        try(var f=new Fixture(h,20,true)){
            f.clearGate();f.sponsor();
            f.level.setBlock(f.wall,Blocks.OAK_PLANKS.defaultBlockState(),3);
            f.level.setBlock(f.wall,Blocks.AIR.defaultBlockState(),3);
            h.assertTrue(f.entry().status()==DestructionLedger.Status.CONFLICT,"Real chunk writes retain the intervening replacement");
            f.repairs();f.repairs();
            h.assertTrue(f.level.getBlockState(f.wall).isAir()&&PlayerGuildFunds.balance(f.hunter.player)==20,
                    "An edited cell remains untouched even after it becomes air again");
            h.assertTrue(f.job().credited()==0&&f.job().spent()==0,"No wallet debit is recorded for a conflicted cell");
        }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=60,batch=BATCH)
    public static void clearedPopulationStillWaitsForNativeIncidentResolution(GameTestHelper h){
        try(var f=new Fixture(h,20,true)){
            f.defeatSource();f.sponsor();
            h.assertTrue(MonsterSocietyServer.canResolveIncident(f.server,f.incident)
                    &&DestructionCityBridge.clearance(f.server,f.incident).name().equals("ACTIVE"),
                    "No surviving escaped population does not fabricate native incident resolution");
            f.repairs();
            h.assertTrue(f.level.getBlockState(f.wall).isAir()&&PlayerGuildFunds.balance(f.hunter.player)==20,
                    "An unresolved known gate stays pending without a charge");
            f.clearGate();f.repairs();
            h.assertTrue(f.level.getBlockState(f.wall).is(Blocks.STONE)&&PlayerGuildFunds.balance(f.hunter.player)==19,
                    "The same paid job resumes after the actual native response marks the gate resolved");
        }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=60,batch=BATCH)
    public static void unknownNativeGateProvenanceRemainsPendingAfterSourceDisappears(GameTestHelper h){
        try(var f=new Fixture(h,20,false)){
            f.actor.discard();f.sponsor();
            h.assertTrue(f.saved.isGateIncident(f.incident)&&DestructionCityBridge.clearance(f.server,f.incident).name().equals("UNKNOWN"),
                    "The attack keeps its native gate origin even without a corresponding live native incident");
            f.repairs();
            h.assertTrue(f.level.getBlockState(f.wall).isAir()&&f.entry().status()==DestructionLedger.Status.DAMAGED
                    &&PlayerGuildFunds.balance(f.hunter.player)==20,"Unknown gate provenance cannot be treated as a cleared local accident");
            var roundTrip=DestructionSavedData.load(f.saved.save(new CompoundTag(),f.level.registryAccess()),f.level.registryAccess());
            h.assertTrue(roundTrip.isGateIncident(f.incident),"Native gate provenance survives restart with the damage journal");
        }
        h.succeed();
    }

    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;
        final ServerLevel level;
        final MinecraftServer server;
        final DestructionOrdinaryWorldScope ordinaryWorld;
        TestHunters hunter;
        DestructionSavedData saved;
        DestructionPolicy previous;
        final BlockPos wall;
        final UUID incident=UUID.randomUUID();
        final boolean observedGate;
        Zombie actor;
        boolean defeated,closed;
        long entryId;
        Fixture(GameTestHelper helper,long funds,boolean observedGate){
            this.helper=helper;this.observedGate=observedGate;
            level=helper.getLevel();server=level.getServer();wall=helper.absolutePos(new BlockPos(5,3,5));
            ordinaryWorld=DestructionOrdinaryWorldScope.enter(helper,wall);
            try{
                saved=DestructionService.data(server);previous=saved.ledger().policy();hunter=TestHunters.opposing(helper);
                hunter.observeNativePresences();
                BlockPos standing=helper.absolutePos(new BlockPos(1,2,2));
                hunter.player.setPos(standing.getX()+.5,standing.getY(),standing.getZ()+.5);hunter.player.setNoGravity(true);
                hunter.state().golds=funds;
                helper.assertTrue(server.getPlayerList().getPlayer(hunter.player.getUUID())==hunter.player
                        &&PlayerGuildFunds.balance(hunter.player)==funds,"Repair sponsor is a real logged-in player with a native wallet");
                actor=helper.spawnWithNoFreeWill(EntityType.ZOMBIE,new BlockPos(1,2,1));actor.setNoGravity(true);
                var tag=actor.getPersistentData();
                tag.putUUID(NativeMonsterGateBridge.INCIDENT,incident);tag.putInt("hs_gate_break_rank",5);
                tag.putString("hs_gate_break_name","Destruction repair fixture");
                tag.putInt("hs_gate_break_origin_x",standing.getX());tag.putInt("hs_gate_break_origin_y",standing.getY());tag.putInt("hs_gate_break_origin_z",standing.getZ());
                if(observedGate)NativeMonsterGateBridge.observed(actor,incident,5,"Destruction repair fixture",standing);
                saved.ledger().policy(DestructionPolicy.defaults().withMode(DestructionPolicy.Mode.REALISTIC).withPlayerProperty(true)
                        .withAutomaticPublicRepairs(false).withBudgets(256,4096).withRepairDelay(0));saved.setDirty();
                level.setBlock(wall.below(),Blocks.AIR.defaultBlockState(),3);
                level.setBlock(wall,Blocks.STONE.defaultBlockState(),3);
                DestructionService.impact(actor,UUID.randomUUID(),Vec3.atCenterOf(wall),DestructionProfile.COLOSSUS,.25,1024);
                DestructionService.process(server);
                var entry=saved.ledger().activeEntry(DestructionService.key(level,wall)).orElse(null);
                helper.assertTrue(entry!=null&&entry.incident().equals(incident)&&level.getBlockState(wall).isAir(),
                        "An actual tagged native attack writes and attributes this fixture's unique damage");
                entryId=entry.id();
            }catch(RuntimeException|Error failure){
                try{close();}catch(RuntimeException|Error cleanup){failure.addSuppressed(cleanup);}
                throw failure;
            }
        }
        DestructionLedger.Entry entry(){return saved.ledger().entry(entryId).orElseThrow();}
        DestructionLedger.RepairJob job(){
            return saved.ledger().jobs().stream().filter(job->job.incident().equals(incident)&&job.funder().equals(hunter.player.getUUID()))
                    .findFirst().orElseThrow(()->new AssertionError("Missing real sponsor job"));
        }
        void sponsor(){
            var result=DestructionService.sponsor(hunter.player,incident);
            helper.assertTrue(saved.ledger().jobs().stream().anyMatch(job->job.incident().equals(incident)&&job.funder().equals(hunter.player.getUUID())),
                    "Native sponsorship accepted the journaled incident: "+result);
        }
        void defeatSource(){
            if(defeated)return;
            actor.kill();NativeMonsterGateBridge.tick(server);actor.discard();defeated=true;
            if(observedGate)helper.assertTrue(MonsterSocietyServer.canResolveIncident(server,incident),
                    "The actual lethal native lifecycle reconciles the last tracked escapee");
        }
        void clearGate(){
            defeatSource();
            MonsterSocietyServer.nativeResponse(server,incident,List.of(hunter.player.getUUID()),true);
            helper.assertTrue(DestructionCityBridge.clearance(server,incident).name().equals("CLEARED"),"Native population and response both confirm clearance");
        }
        void repairs(){
            // Visit the finite journal without changing world time; every pass shares the server's per-tick hard budget.
            int passes=(saved.ledger().entries().size()+31)/32+1;
            for(int i=0;i<passes;i++)DestructionService.processRepairs(server);
        }
        @Override public void close(){
            if(closed)return;closed=true;
            try{
                if(actor!=null){
                    if(observedGate){
                        if(!defeated){actor.kill();NativeMonsterGateBridge.tick(server);}
                        MonsterSocietyServer.nativeResponse(server,incident,List.of(),true);
                    }
                    actor.discard();
                }
            }finally{
                try{
                    try{if(saved!=null&&previous!=null){saved.ledger().policy(previous);saved.setDirty();}}
                    finally{if(hunter!=null)hunter.close();}
                }finally{ordinaryWorld.close();}
            }
        }
    }
}
