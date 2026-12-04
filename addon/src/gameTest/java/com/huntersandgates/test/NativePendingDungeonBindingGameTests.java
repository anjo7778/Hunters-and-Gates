package com.huntersandgates.test;

import com.huntersandgates.equipment.NativeOreTrial;
import com.huntersandgates.integration.NativePendingDungeonBinding;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.dungeon.ProceduralDungeonRank;
import net.solocraft.entity.DatapackGateEntity;
import net.solocraft.init.SololevelingModEntities;
import net.solocraft.procedures.IsInDungeonBiomeProcedure;
import net.solocraft.procedures.IsInDungeonProcedure;
import net.solocraft.util.PlayerEntryGenerationGuard;

/** Native binding/biome compatibility boundary only. The fixture invokes the
 * donor's preparation and token owners, but does not enter or generate a dungeon.
 * Actual native gate admission remains the separate rendered journey's proof. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativePendingDungeonBindingGameTests {
    private NativePendingDungeonBindingGameTests() {}

    @GameTest(template="empty",batch="native_pending_dungeon_binding",timeoutTicks=80)
    public static void nativeBiomePollPreservesOnlyExactPendingEntryAndExpires(GameTestHelper helper)throws Exception {
        var fixture=new Fixture(helper);boolean[] armed={false};
        try {
            int[] stage={0},started={0},ticks={0};
            NativePendingDungeonBinding.Scope[] waiting={null};
            helper.onEachTick(()->{
                if(fixture.closed)return;
                try {
                    helper.assertTrue(++ticks[0]<70,"Native binding fixture completes on the original ticking world");
                    var level=helper.getLevel();var player=fixture.player.player;
                    int now=level.getServer().getTickCount();long worldTick=level.getGameTime();
                    if(stage[0]==0){
                        // Observe two real ticks before the native modulo-ten
                        // poll, without changing either the server or world clock.
                        if(worldTick%10!=8)return;
                        long token=fixture.prepare();
                        waiting[0]=fixture.observe(token,5);
                        helper.assertTrue(NativePendingDungeonBinding.preserves(player),
                                "A live prepared original gate/player/token has a bounded pending window");
                        started[0]=now;stage[0]=1;return;
                    }
                    if(stage[0]==1){
                        if(worldTick%10!=0)return;
                        helper.assertTrue(now-started[0]>=1&&now-started[0]<=3,
                                "The original native five-tick delay crosses a real ten-tick biome boundary");
                        fixture.poll();
                        helper.assertTrue(fixture.player.state().dungeoning,
                                "The original Overworld biome poll retains the already prepared pending binding");
                        waiting[0].close();fixture.poll();
                        helper.assertTrue(!fixture.player.state().dungeoning&&!NativePendingDungeonBinding.preserves(player),
                                "Completing the exact callback scope releases the next original biome reset");

                        long token=fixture.prepare();
                        var older=fixture.observe(token,5);var newer=fixture.observe(token,5);
                        older.close();fixture.poll();
                        helper.assertTrue(fixture.player.state().dungeoning&&NativePendingDungeonBinding.preserves(player),
                                "An older same-tick same-token scope cannot remove a distinct newer native request");
                        newer.close();fixture.poll();
                        helper.assertTrue(!fixture.player.state().dungeoning,
                                "The newest matching scope still releases its own binding");

                        token=fixture.prepare();var invalidated=fixture.observe(token,5);
                        PlayerEntryGenerationGuard.invalidate(player);fixture.poll();
                        helper.assertTrue(!fixture.player.state().dungeoning&&!NativePendingDungeonBinding.preserves(player),
                                "Native token invalidation defeats preservation before the deadline");
                        invalidated.close();

                        token=fixture.prepare();var alreadyCleared=fixture.observe(token,5);
                        fixture.player.state().dungeoning=false;fixture.poll();
                        helper.assertTrue(!fixture.player.state().dungeoning&&!NativePendingDungeonBinding.preserves(player),
                                "A cleared capability is never recreated by the pending observer");
                        alreadyCleared.close();

                        token=fixture.prepare();var changed=fixture.observe(token,5);
                        fixture.gate.getPersistentData().putString("slr_datapack_gate_instance","changed-fixture-instance");
                        fixture.poll();
                        helper.assertTrue(!fixture.player.state().dungeoning&&!NativePendingDungeonBinding.preserves(player),
                                "Changing the original gate instance invalidates its captured pending request");
                        changed.close();fixture.gate.getPersistentData().remove("slr_datapack_gate_instance");

                        token=fixture.prepare();var unsupported=fixture.observe(token,6);fixture.poll();
                        helper.assertTrue(!fixture.player.state().dungeoning&&!NativePendingDungeonBinding.preserves(player),
                                "An unreviewed native queue delay receives no compatibility preservation");
                        unsupported.close();

                        token=fixture.prepare();waiting[0]=fixture.observe(token,5);
                        started[0]=now;stage[0]=2;return;
                    }
                    if(stage[0]==2){
                        int elapsed=now-started[0];
                        if(elapsed<=6){
                            helper.assertTrue(NativePendingDungeonBinding.preserves(player),
                                    "Only the unchanged native delay plus its one-tick boundary remains eligible");
                            return;
                        }
                        helper.assertTrue(!NativePendingDungeonBinding.preserves(player),
                                "A missing callback cannot extend preservation beyond the original delay plus one native tick");
                        stage[0]=3;
                    }
                    if(stage[0]==3&&worldTick%10==0){
                        fixture.poll();
                        helper.assertTrue(!fixture.player.state().dungeoning,
                                "The next actual native biome poll clears an expired pending binding");
                        helper.assertTrue(player.level()==level&&!DatapackDungeonGateHandler.isGenerated(fixture.gate)
                                &&player.getPersistentData().getString("slr_dungeon_instance").isEmpty(),
                                "The boundary fixture never generates a dungeon, teleports or fabricates admission");
                        fixture.close();helper.succeed();
                    }
                }catch(Exception failure){fixture.close();throw new RuntimeException(failure);}
                catch(Error failure){fixture.close();throw failure;}
            });
            armed[0]=true;
        }finally{if(!armed[0])fixture.close();}
    }

    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;
        final TestHunters player;
        final DatapackGateEntity gate;
        final Method prepare;
        final List<NativePendingDungeonBinding.Scope> scopes=new ArrayList<>();
        boolean closed;
        Fixture(GameTestHelper helper)throws Exception {
            this.helper=helper;
            prepare=DatapackDungeonGateHandler.class.getDeclaredMethod("prepareEntrant",DatapackGateEntity.class,
                    net.minecraft.server.level.ServerPlayer.class);
            prepare.setAccessible(true);
            player=TestHunters.unawakened(helper);
            gate=SololevelingModEntities.DATAPACK_GATE.get().create(helper.getLevel());
            try {
                helper.assertTrue(gate!=null,"The fixture uses the real registered native datapack gate");
                var at=helper.absolutePos(new BlockPos(3,2,3));
                gate.setPos(at.getX()+.5,at.getY(),at.getZ()+.5);gate.setNoGravity(true);
                helper.assertTrue(DatapackDungeonGateHandler.bind(gate,NativeOreTrial.DUNGEON,ProceduralDungeonRank.D),
                        "The actual native handler binds its loaded D-rank fixture definition");
                helper.assertTrue(helper.getLevel().addFreshEntity(gate),"The exact gate body is registered in the native level");
                player.joinNativeServer();
                helper.assertTrue(player.player.level()==helper.getLevel(),"Native login retains the fixture's Overworld");
                player.player.connection.teleport(at.getX()+2.5,at.getY(),at.getZ()+.5,0,0);player.player.setNoGravity(true);
                helper.assertTrue(helper.getLevel().getEntity(player.player.getUUID())==player.player
                        &&helper.getLevel().getServer().getPlayerList().getPlayer(player.player.getUUID())==player.player
                        &&!player.player.hasDisconnected()&&!player.player.isCreative()&&!player.player.isSpectator(),
                        "The real native login owns the exact connected survival player in both the level and PlayerList");
                helper.assertTrue(!IsInDungeonBiomeProcedure.execute(helper.getLevel(),player.player.getX(),player.player.getY(),player.player.getZ()),
                        "The fixture uses a real outside-dungeon biome where the donor normally clears its binding");
                gate.getPersistentData().putBoolean("slr_datapack_gate_generating",true);
            }catch(Exception|Error failure){close();throw failure;}
        }
        long prepare()throws Exception {
            prepare.invoke(null,gate,player.player);
            long token=PlayerEntryGenerationGuard.begin(player.player);
            helper.assertTrue(player.state().dungeoning&&PlayerEntryGenerationGuard.isCurrent(player.player,token),
                    "Fixture preparation and generation token come from the original native owners");
            return token;
        }
        NativePendingDungeonBinding.Scope observe(long token,int delay){
            var scope=NativePendingDungeonBinding.observe(gate,NativeOreTrial.DUNGEON,ProceduralDungeonRank.D,
                    List.of(player.player),Map.of(player.player.getUUID(),token),delay);
            scopes.add(scope);return scope;
        }
        void poll(){
            helper.assertTrue(helper.getLevel().getGameTime()%10==0,"The donor's original biome poll runs on its actual ten-tick boundary");
            IsInDungeonProcedure.execute(helper.getLevel(),player.player.getX(),player.player.getY(),player.player.getZ(),player.player);
        }
        @Override public void close(){
            if(closed)return;closed=true;
            for(var scope:scopes)scope.close();
            PlayerEntryGenerationGuard.invalidate(player.player);
            if(gate!=null)gate.discard();
            player.close();
        }
    }
}
