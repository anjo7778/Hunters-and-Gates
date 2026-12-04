package com.huntersandgates.test;

import com.huntersandgates.evolution.time.LivingTimeServer;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.gametest.framework.GameTestHelper;

/** The non-dedicated GameTestServer must use its actual integrated-world owner.
 * Never weaken the production authority check or pretend its console is dedicated. */
final class EvolutionOwnerCommands {
    private EvolutionOwnerCommands() {}

    static void execute(GameTestHelper helper,String command) throws CommandSyntaxException {
        var server=helper.getLevel().getServer();
        helper.assertTrue(!server.isDedicatedServer(),"This controlled fixture runs on the native non-dedicated GameTestServer");
        var previous=server.getSingleplayerProfile();
        try(var fixture=TestHunters.unawakened(helper)){
            server.setSingleplayerProfile(fixture.player.getGameProfile());
            try {
                var source=fixture.player.createCommandSourceStack();
                helper.assertTrue(LivingTimeServer.canEdit(source),"The actual command source owns this integrated test world");
                helper.assertTrue(server.getCommands().getDispatcher().execute(command,source)==1,"Owner command succeeds: "+command);
            } finally {
                server.setSingleplayerProfile(previous);
            }
        }
    }

    static void assertConsoleDenied(GameTestHelper helper,String command) throws CommandSyntaxException {
        var server=helper.getLevel().getServer();
        var source=server.createCommandSourceStack().withPermission(4);
        helper.assertTrue(!LivingTimeServer.canEdit(source),"Integrated-world console is not its owner");
        boolean denied=false;
        try { denied=server.getCommands().getDispatcher().execute(command,source)==0; }
        catch(CommandSyntaxException expected) { denied=true; }
        helper.assertTrue(denied,"Integrated console cannot execute owner-only command: "+command);
    }
}
