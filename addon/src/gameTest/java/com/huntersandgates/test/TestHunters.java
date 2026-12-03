package com.huntersandgates.test;

import com.huntersandgates.integration.NativeHunterAccess;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import net.solocraft.api.hunter.HunterClassRegistry;
import net.solocraft.network.SololevelingModVariables;

/**
 * A real survival ServerPlayer with an in-memory transport. SLR deliberately
 * excludes NeoForge FakePlayer from its capability, and vanilla's convenience
 * mock hardcodes creative mode (which makes native casts free).
 */
public final class TestHunters implements AutoCloseable {
    public final ServerPlayer player;
    private final Connection connection;
    private final CommonListenerCookie cookie;
    private final EmbeddedChannel channel;
    private boolean joinedNativeServer;
    private boolean closed;

    private TestHunters(GameTestHelper helper) {
        var level = helper.getLevel();
        var profile = new GameProfile(UUID.randomUUID(), "HG_Test");
        var initial = CommonListenerCookie.createInitial(profile, false);
        cookie = new CommonListenerCookie(profile, 0, initial.clientInformation(), false,
                ConnectionType.NEOFORGE);
        player = new ServerPlayer(level.getServer(), level, profile, cookie.clientInformation());
        connection = new Connection(PacketFlow.SERVERBOUND);
        channel = new EmbeddedChannel(connection);
        // NeoForge's official GameTest transport negotiates every registered pinned
        // payload, including Epic Fight entity tracking when a fixture joins a level.
        NetworkRegistry.configureMockConnection(connection);
        player.connection = new ServerGamePacketListenerImpl(level.getServer(), connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.getAbilities().instabuild = false;
        player.getAbilities().invulnerable = false;
        var position = helper.absolutePos(new BlockPos(1, 1, 1));
        player.setPos(position.getX() + 0.5, position.getY(), position.getZ() + 0.5);
        helper.assertTrue(NativeHunterAccess.isAvailable(player), "SLR must attach actual native state");
        helper.assertTrue(!player.isCreative() && !player.isSpectator(), "Fixture must pay native mana");
    }

    public static TestHunters unawakened(GameTestHelper helper) {
        return new TestHunters(helper);
    }

    /** Opt in only when a fixture needs the real online session owner as well
     * as a native player body. The original negotiated transport is retained. */
    public void joinNativeServer() {
        var server = player.getServer();
        if (closed || server == null || !server.isSameThread())
            throw new IllegalStateException("A live fixture must join on its native server thread");
        var players = server.getPlayerList();
        if (joinedNativeServer) {
            if (players.getPlayer(player.getUUID()) == player && !player.hasDisconnected()) return;
            throw new IllegalStateException("The fixture's original native login is no longer current");
        }
        if (players.getPlayer(player.getUUID()) != null)
            throw new IllegalStateException("The fixture identity already has an online session");
        // Also cover cleanup if a native login callback fails after registration.
        joinedNativeServer = true;
        players.placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.getAbilities().instabuild = false;
        player.getAbilities().invulnerable = false;
        if (players.getPlayer(player.getUUID()) != player || player.hasDisconnected())
            throw new IllegalStateException("Native login did not retain the fixture's original player");
    }

    static TestHunters awakened(GameTestHelper helper) {
        var fixture = unawakened(helper);
        helper.assertTrue(HunterClassRegistry.assign(fixture.player, HunterClassRegistry.FIGHTER),
                "Native class assignment must succeed in fixture setup");
        helper.assertTrue(NativeHunterAccess.isAwakened(fixture.player), "Fixture must be awakened");
        return fixture;
    }

    public SololevelingModVariables.PlayerVariables state() {
        return player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null)
                .orElseThrow(() -> new AssertionError("Native capability unexpectedly disappeared"));
    }

    @Override
    public void close() {
        if (closed) return;
        closed = true;
        try {
            var server = player.getServer();
            if (joinedNativeServer && server != null && server.getPlayerList().getPlayer(player.getUUID()) == player)
                server.getPlayerList().remove(player);
        } finally {
            try { player.discard(); }
            finally { channel.finishAndReleaseAll(); }
        }
    }
}
