package com.huntersandgates.test;

import com.huntersandgates.integration.NativeHunterAccess;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundKeepAlivePacket;
import net.minecraft.network.protocol.common.ServerboundKeepAlivePacket;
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
    private static int opposingNames;
    public final ServerPlayer player;
    private final Connection connection;
    private final CommonListenerCookie cookie;
    private final EmbeddedChannel channel;
    private final boolean opposingLogin;
    private final List<Map<String,Object>> nativeKeepAliveExchanges = new ArrayList<>();
    private int nativeKeepAliveChallenges;
    private int nativeKeepAliveResponses;
    private boolean observing;
    private boolean joinedNativeServer;
    private boolean closed;

    private TestHunters(GameTestHelper helper) {
        this(helper, helper.getLevel(), false);
    }

    private TestHunters(GameTestHelper helper, net.minecraft.server.level.ServerLevel level) {
        this(helper, level, false);
    }

    private TestHunters(GameTestHelper helper,boolean opposing) {
        this(helper, helper.getLevel(), opposing);
    }

    private TestHunters(GameTestHelper helper, net.minecraft.server.level.ServerLevel level, boolean opposing) {
        opposingLogin=opposing;
        var profile = new GameProfile(UUID.randomUUID(), opposing?"HG_PvP_"+Integer.toUnsignedString(++opposingNames,36):"HG_Test");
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
            if (players.getPlayer(player.getUUID()) != player || player.hasDisconnected())
                throw new IllegalStateException("The fixture's original native login is no longer current");
        } else {
            if (players.getPlayer(player.getUUID()) != null)
                throw new IllegalStateException("The fixture identity already has an online session");
            // Also cover cleanup if a native login callback fails after registration.
            joinedNativeServer = true;
            players.placeNewPlayer(connection, player, cookie);
        }
        player.setGameMode(GameType.SURVIVAL);
        player.getAbilities().instabuild = false;
        player.getAbilities().invulnerable = false;
        if (players.getPlayer(player.getUUID()) != player || player.hasDisconnected())
            throw new IllegalStateException("Native login did not retain the fixture's original player");
    }

    static TestHunters awakened(GameTestHelper helper) {
        return awaken(helper, unawakened(helper));
    }

    /** Controlled secondary-level component setup; not entry or reconnect evidence. */
    static TestHunters awakenedInLevel(GameTestHelper helper, net.minecraft.server.level.ServerLevel level) {
        return awaken(helper, new TestHunters(helper, level));
    }

    /** Unique display name for simultaneous genuine login fixtures; UUID remains the native identity. */
    static TestHunters opposing(GameTestHelper helper) {return awaken(helper,new TestHunters(helper,true));}
    private static TestHunters awaken(GameTestHelper helper, TestHunters fixture) {
        helper.assertTrue(HunterClassRegistry.assign(fixture.player, HunterClassRegistry.FIGHTER),
                "Native class assignment must succeed in fixture setup");
        helper.assertTrue(NativeHunterAccess.isAwakened(fixture.player), "Fixture must be awakened");
        return fixture;
    }

    public SololevelingModVariables.PlayerVariables state() {
        return player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null)
                .orElseThrow(() -> new AssertionError("Native capability unexpectedly disappeared"));
    }

    /** Public vanilla login lifecycle supplies the observer required by native presence management. */
    void observeNativePresences(){
        if(observing)return;
        var server=player.getServer();
        if(closed||server==null||!server.isSameThread())
            throw new IllegalStateException("A live fixture must observe on its native server thread");
        var players=server.getPlayerList();
        if(!joinedNativeServer){
            if(players.getPlayer(player.getUUID())!=null)
                throw new IllegalStateException("The fixture identity already has an online session");
            // The public join and presence-observer paths own one native login.
            // Mark it before callbacks so close also cleans a partial login.
            joinedNativeServer=true;
            players.placeNewPlayer(connection,player,cookie);
        }
        if(players.getPlayer(player.getUUID())!=player||player.hasDisconnected())
            throw new IllegalStateException("Native login did not retain the fixture's original player");
        // The native GameTest level defaults to Creative. These real opponents
        // explicitly enter Survival after login so native casts must pay.
        if(opposingLogin)player.setGameMode(GameType.SURVIVAL);
        observing=true;
    }
    /** Observe packets actually sent by the native listener through its mock transport. */
    List<Packet<?>> drainOutboundPackets(){
        channel.runPendingTasks();
        channel.checkException();
        var sent=new ArrayList<Packet<?>>();
        Object next;
        while((next=channel.readOutbound())!=null){
            if(!(next instanceof Packet<?> packet))throw new AssertionError("Unexpected mock transport output: "+next.getClass());
            sent.add(packet);
        }
        return List.copyOf(sent);
    }

    /** Complete only teleports actually sent by the original server listener.
     * This models the client's required acknowledgement, including removal of
     * vanilla dimension-transfer damage protection; it does not set that flag. */
    void acknowledgeNativeTeleports(){
        for(var packet:drainOutboundPackets())if(packet instanceof net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket move)
            player.connection.handleAcceptTeleportPacket(new net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket(move.getId()));
    }

    /** Opt-in client responses for fixtures that tick the original native connection.
     * Only challenges actually sent through this transport supply response IDs;
     * the original packet listener retains all timeout and challenge validation. */
    void respondToNativeKeepAlives() {
        var server = player.getServer();
        if (closed || server == null || !server.isSameThread() || !connection.isConnected()
                || player.connection.getConnection() != connection || connection.getPacketListener() != player.connection)
            throw new IllegalStateException("Keep-alive responses require the original live native game connection");
        channel.runPendingTasks();
        channel.checkException();
        var challenges = new ArrayList<ClientboundKeepAlivePacket>();
        var outbound = channel.outboundMessages().iterator();
        while (outbound.hasNext()) {
            if (outbound.next() instanceof ClientboundKeepAlivePacket challenge) {
                challenges.add(challenge);
                outbound.remove();
            }
        }
        // Retain every unrelated packet and protocol-configuration object in
        // its original queue position; packet observers still own their output.
        nativeKeepAliveChallenges += challenges.size();
        for (var challenge : challenges) {
            long observedAt = Util.getMillis();
            var response = new ServerboundKeepAlivePacket(challenge.getId());
            if (!player.connection.shouldHandleMessage(response))
                throw new IllegalStateException("The original native listener refused a client keep-alive response");
            boolean unhandled = channel.writeInbound(response);
            channel.runPendingTasks();
            channel.checkException();
            nativeKeepAliveResponses++;
            boolean connected = connection.isConnected();
            boolean sameListener = connection.getPacketListener() == player.connection
                    && player.connection.getConnection() == connection;
            long respondedAt = Util.getMillis();
            long worldTick = player.serverLevel().getGameTime();
            if (nativeKeepAliveExchanges.size() < 64) nativeKeepAliveExchanges.add(Map.of(
                    "challenge_id", challenge.getId(), "response_id", response.getId(),
                    "observed_millis", observedAt, "responded_millis", respondedAt,
                    "world_tick", worldTick, "connected_after", connected,
                    "same_listener_after", sameListener, "unhandled_inbound", unhandled));
            LogUtils.getLogger().info("HG_NATIVE_KEEP_ALIVE_RESPONSE challenge={} response={} observedMillis={} respondedMillis={} worldTick={} connected={} sameListener={} unhandled={}",
                    challenge.getId(), response.getId(), observedAt, respondedAt, worldTick, connected, sameListener, unhandled);
            if (unhandled || !connected || !sameListener)
                throw new IllegalStateException("The original native connection did not consume its actual keep-alive response");
        }
    }

    /** Bounded immutable observations; zero challenges means this protocol path was not exercised. */
    Map<String,Object> nativeKeepAliveObservations() {
        return Map.of("observed_challenges", nativeKeepAliveChallenges,
                "responses_sent", nativeKeepAliveResponses,
                "exercised", nativeKeepAliveChallenges > 0,
                "history_truncated", nativeKeepAliveChallenges > nativeKeepAliveExchanges.size(),
                "exchanges", List.copyOf(nativeKeepAliveExchanges));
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
            observing=false;
            joinedNativeServer=false;
            try { player.discard(); }
            finally { channel.finishAndReleaseAll(); }
        }
    }
}
