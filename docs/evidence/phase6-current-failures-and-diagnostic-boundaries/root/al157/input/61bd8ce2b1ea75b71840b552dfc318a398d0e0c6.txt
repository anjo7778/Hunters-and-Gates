package com.huntersandgates.test;

import com.huntersandgates.integration.NativeHunterAccess;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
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
    private final EmbeddedChannel channel;
    private final Connection transport;
    private final CommonListenerCookie loginCookie;
    private final boolean opposingLogin;
    private boolean observing;
    private boolean closed;
    private int nativeKeepAliveReplies;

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
        var cookie = new CommonListenerCookie(profile, 0, initial.clientInformation(), false,
                ConnectionType.NEOFORGE);
        loginCookie=cookie;
        player = new ServerPlayer(level.getServer(), level, profile, cookie.clientInformation());
        var connection = new Connection(PacketFlow.SERVERBOUND);
        transport=connection;
        channel = new EmbeddedChannel(new ChannelOutboundHandlerAdapter(){
            @Override public void write(ChannelHandlerContext context,Object message,ChannelPromise promise){
                if(message instanceof ClientboundKeepAlivePacket challenge
                        &&connection.getPacketListener() instanceof ServerGamePacketListenerImpl listener){
                    var originalPlayer=TestHunters.this.player;
                    // Preserve the actual outbound packet for existing observers.
                    // One successful write produces one exact-ID client response.
                    context.write(message,promise).addListener(sent->{
                        if(!sent.isSuccess())return;
                        Runnable reply=()->{
                            if(closed||!connection.isConnected()||connection.getPacketListener()!=listener
                                    ||listener.getConnection()!=connection||listener.player!=originalPlayer
                                    ||originalPlayer.connection!=listener)return;
                            new ServerboundKeepAlivePacket(challenge.getId()).handle(listener);
                            if(nativeKeepAliveReplies<Integer.MAX_VALUE)nativeKeepAliveReplies++;
                        };
                        if(originalPlayer.server.isSameThread())reply.run();
                        else originalPlayer.server.execute(reply);
                    });
                }else context.write(message,promise);
            }
        },connection);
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

    @Override
    public void close() {
        if(!closed&&nativeKeepAliveReplies>0)
            LogUtils.getLogger().info("HG_TEST_NATIVE_KEEPALIVE_REPLIES handled={} source=actual_successful_outbound_packets",nativeKeepAliveReplies);
        closed=true;
        if(observing){player.server.getPlayerList().remove(player);observing=false;}
        player.discard();
        channel.finishAndReleaseAll();
    }
}
