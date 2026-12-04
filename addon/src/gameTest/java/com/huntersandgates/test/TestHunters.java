package com.huntersandgates.test;

import com.huntersandgates.integration.NativeHunterAccess;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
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
    private static int opposingNames;
    public final ServerPlayer player;
    private final EmbeddedChannel channel;
    private final Connection transport;
    private final CommonListenerCookie loginCookie;
    private final boolean opposingLogin;
    private boolean observing;
    private long observedLoginNanos;
    private int observedLoginPlayerTick;
    private int nativeKeepAliveChallenges;
    private int nativeKeepAliveResponses;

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
        this(helper, level, opposing, null);
    }

    private TestHunters(GameTestHelper helper, net.minecraft.server.level.ServerLevel level, boolean opposing,
                        GameProfile returningIdentity) {
        opposingLogin=opposing;
        var profile = returningIdentity != null ? returningIdentity : new GameProfile(UUID.randomUUID(),
                opposing?"HG_PvP_"+Integer.toUnsignedString(++opposingNames,36):"HG_Test");
        var initial = CommonListenerCookie.createInitial(profile, false);
        var cookie = new CommonListenerCookie(profile, 0, initial.clientInformation(), false,
                ConnectionType.NEOFORGE);
        loginCookie=cookie;
        player = new ServerPlayer(level.getServer(), level, profile, cookie.clientInformation());
        var connection = new Connection(PacketFlow.SERVERBOUND);
        transport=connection;
        // Execute the real protocol-configuration control messages emitted by
        // PlayerList.placeNewPlayer. Retain original native packets before
        // encoding in the channel's one outbound queue, shared by direct
        // EmbeddedChannel readers and drainOutboundPackets().
        channel = new EmbeddedChannel(new net.minecraft.network.UnconfiguredPipelineHandler.Inbound(),
                new net.minecraft.network.UnconfiguredPipelineHandler.Outbound(),
                new io.netty.channel.ChannelOutboundHandlerAdapter() {
                    @Override public void write(io.netty.channel.ChannelHandlerContext context, Object message,
                                                io.netty.channel.ChannelPromise promise) throws Exception {
                        if (message instanceof Packet<?> packet) {
                            ((EmbeddedChannel) context.channel()).outboundMessages().add(packet);
                            promise.setSuccess();
                        } else context.write(message, promise);
                    }
                }, connection);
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

    /** A fresh transport for the same authenticated native profile; saved NBT cannot change account identity. */
    static TestHunters reconnecting(GameTestHelper helper, GameProfile identity) {
        return new TestHunters(helper, helper.getLevel(), false, java.util.Objects.requireNonNull(identity));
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
        player.server.getPlayerList().placeNewPlayer(transport,player,loginCookie);
        // The native server listener owns player.doTick and its PlayerTick events.
        // A real login without registering this transport leaves native timers frozen.
        player.server.getConnection().getConnections().add(transport);
        // The native GameTest level defaults to Creative. These real opponents
        // explicitly enter Survival after login so native casts must pay.
        if(opposingLogin)player.setGameMode(GameType.SURVIVAL);
        observedLoginNanos=System.nanoTime();
        observedLoginPlayerTick=player.tickCount;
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

    /** Complete only teleports and keepalive challenges actually sent by the original server listener.
     * This models the client's required acknowledgement, including removal of
     * vanilla dimension-transfer damage protection; it does not set that flag.
     * Packet observation alone remains passive; only this explicit client step
     * answers a real challenge, without changing native timeout state or clocks. */
    void acknowledgeNativeTeleports(){
        for(var packet:drainOutboundPackets()){
            if(packet instanceof net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket move)
                player.connection.handleAcceptTeleportPacket(new net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket(move.getId()));
            else if(packet instanceof net.minecraft.network.protocol.common.ClientboundKeepAlivePacket challenge){
                nativeKeepAliveChallenges++;
                var response=new net.minecraft.network.protocol.common.ServerboundKeepAlivePacket(challenge.getId());
                player.connection.handleKeepAlive(response);
                nativeKeepAliveResponses++;
                // At most four original challenge/response pairs per fixture;
                // aggregate counts remain available without an unbounded log.
                if(nativeKeepAliveResponses<=4)com.mojang.logging.LogUtils.getLogger().info(
                        "HG_NATIVE_TEST_KEEPALIVE_RESPONSE player={} challenge={} response={} count={} nativeTick={}",
                        player.getUUID(),challenge.getId(),response.getId(),nativeKeepAliveResponses,player.tickCount);
            }
        }
    }

    record NativeProtocolObservation(long loginMillis, int challengesObserved, int responsesSubmitted,
                                     int nativePlayerTickDelta, boolean connected,
                                     boolean originalPlayerRegistered, boolean originalListenerPlayer) {}
    NativeProtocolObservation nativeProtocolObservation(){
        return new NativeProtocolObservation(observedLoginNanos==0?-1:(System.nanoTime()-observedLoginNanos)/1_000_000L,
                nativeKeepAliveChallenges,nativeKeepAliveResponses,player.tickCount-observedLoginPlayerTick,
                transport.isConnected(),player.server.getPlayerList().getPlayer(player.getUUID())==player,
                transport.getPacketListener()==player.connection&&player.connection.getPlayer()==player);
    }

    @Override
    public void close() {
        if(observing){
            player.server.getConnection().getConnections().remove(transport);
            player.server.getPlayerList().remove(player);observing=false;
        }
        player.discard();
        channel.finishAndReleaseAll();
    }
}
