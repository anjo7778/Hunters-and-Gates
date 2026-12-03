package com.huntersandgates.families.water.gametest;

import net.minecraft.gametest.framework.*;
import net.minecraft.server.level.ServerPlayer;

/** Only the missing connection-driven half of an embedded test player's real tick. */
final class EmbeddedPlayerTicks implements AutoCloseable {
    private final GameTestHelper helper;private final ServerPlayer player;private long previous=Long.MIN_VALUE;private boolean closed;
    private EmbeddedPlayerTicks(GameTestHelper helper,ServerPlayer player){this.helper=helper;this.player=player;}
    static EmbeddedPlayerTicks start(GameTestHelper helper,ServerPlayer player){
        var server=helper.getLevel().getServer();
        helper.assertTrue(server instanceof GameTestServer&&server.isSameThread()&&player.level()==helper.getLevel()
                        &&player.isAddedToLevel(),"Native tick fixture is limited to this disposable GameTestServer's added player");
        var driver=new EmbeddedPlayerTicks(helper,player);
        helper.testInfo.addListener(new GameTestListener(){
            public void testStructureLoaded(GameTestInfo test){}
            public void testPassed(GameTestInfo test,GameTestRunner runner){driver.close();}
            public void testFailed(GameTestInfo test,GameTestRunner runner){driver.close();}
            public void testAddedForRerun(GameTestInfo oldTest,GameTestInfo newTest,GameTestRunner runner){driver.close();}
        });
        helper.runAfterDelay(1,driver::tick);return driver;
    }
    private void tick(){
        if(closed||helper.testInfo.isDone()||player.isRemoved()){close();return;}
        long now=helper.getLevel().getGameTime();
        helper.assertTrue(now>previous,"A fixture may drive missing native doTick only once per real world tick");previous=now;
        boolean connectionOwned=helper.getLevel().getServer().getConnection().getConnections().stream()
                .anyMatch(connection->connection.getPacketListener()==player.connection);
        // ServerLevel already calls ServerPlayer.tick. PlayerList login alone
        // does not add the EmbeddedChannel to ServerConnectionListener, whose
        // ordinary packet listener would otherwise call doTick. Never double it.
        if(!connectionOwned)player.doTick();
        helper.runAfterDelay(1,this::tick);
    }
    @Override public void close(){closed=true;}
}
