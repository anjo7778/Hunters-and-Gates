package com.huntersandgates.test;

import com.huntersandgates.integration.NativeHunterAccess;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.network.registration.ChannelAttributes;
import net.neoforged.neoforge.network.registration.NetworkChannel;
import net.neoforged.neoforge.network.registration.NetworkPayloadSetup;
import net.solocraft.api.hunter.HunterClassRegistry;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.network.compat.LegacyNetworkChannel;

/**
 * A real survival ServerPlayer with an in-memory transport. SLR deliberately
 * excludes NeoForge FakePlayer from its capability, and vanilla's convenience
 * mock hardcodes creative mode (which makes native casts free).
 */
final class TestHunters implements AutoCloseable {
    final ServerPlayer player;
    private final EmbeddedChannel channel;

    private TestHunters(GameTestHelper helper) {
        var level = helper.getLevel();
        var profile = new GameProfile(UUID.randomUUID(), "HG_Test");
        var initial = CommonListenerCookie.createInitial(profile, false);
        var cookie = new CommonListenerCookie(profile, 0, initial.clientInformation(), false,
                ConnectionType.NEOFORGE);
        player = new ServerPlayer(level.getServer(), level, profile, cookie.clientInformation());
        var connection = new Connection(PacketFlow.SERVERBOUND);
        channel = new EmbeddedChannel(connection);
        // Declare the exact pinned SLR payload on the in-memory test transport.
        // Gameplay still uses native state/casting/sync; this fixture has no visual client.
        var nativePayload = LegacyNetworkChannel.LegacyPayload.TYPE.id();
        ChannelAttributes.setConnectionType(connection, ConnectionType.NEOFORGE);
        ChannelAttributes.setPayloadSetup(connection, new NetworkPayloadSetup(Map.of(
                ConnectionProtocol.PLAY, Map.of(nativePayload, new NetworkChannel(nativePayload, "1.3.3")))));
        player.connection = new ServerGamePacketListenerImpl(level.getServer(), connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.getAbilities().instabuild = false;
        player.getAbilities().invulnerable = false;
        var position = helper.absolutePos(new BlockPos(1, 1, 1));
        player.setPos(position.getX() + 0.5, position.getY(), position.getZ() + 0.5);
        helper.assertTrue(NativeHunterAccess.isAvailable(player), "SLR must attach actual native state");
        helper.assertTrue(!player.isCreative() && !player.isSpectator(), "Fixture must pay native mana");
    }

    static TestHunters unawakened(GameTestHelper helper) {
        return new TestHunters(helper);
    }

    static TestHunters awakened(GameTestHelper helper) {
        var fixture = unawakened(helper);
        helper.assertTrue(HunterClassRegistry.assign(fixture.player, HunterClassRegistry.FIGHTER),
                "Native class assignment must succeed in fixture setup");
        helper.assertTrue(NativeHunterAccess.isAwakened(fixture.player), "Fixture must be awakened");
        return fixture;
    }

    SololevelingModVariables.PlayerVariables state() {
        return player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null)
                .orElseThrow(() -> new AssertionError("Native capability unexpectedly disappeared"));
    }

    @Override
    public void close() {
        player.discard();
        channel.finishAndReleaseAll();
    }
}
