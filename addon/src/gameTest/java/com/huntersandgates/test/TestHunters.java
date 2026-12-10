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
import net.minecraft.network.UnconfiguredPipelineHandler;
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
    private boolean closed;
    private com.huntersandgates.test.monarch.MonarchQualificationFixture.Scope job;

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
        // A real PlayerList login installs the inbound game protocol through
        // this native handler. Execute that transition while keeping outbound
        // packets unencoded for the fixture's strict packet observations.
        channel = new EmbeddedChannel(new UnconfiguredPipelineHandler.Inbound(), connection);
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

    /** Explicit synthetic quest setup; original guarded native selection and the real world claim still commit. */
    void qualifyJob(GameTestHelper helper,String technique){
        if(job!=null||closed)throw new IllegalStateException("Fixture already owns a scoped native job or is closed");
        job=com.huntersandgates.test.monarch.MonarchQualificationFixture.prepare(player,technique);
        restoreJobOnResult(helper);
    }

    /** For native player jobs whose separate addon signature is an NPC-only adapter. */
    void qualifyJobIdentity(GameTestHelper helper,String identity){
        if(job!=null||closed)throw new IllegalStateException("Fixture already owns a scoped native job or is closed");
        job=com.huntersandgates.test.monarch.MonarchQualificationFixture.prepareJob(player,identity);
        restoreJobOnResult(helper);
    }

    private void restoreJobOnResult(GameTestHelper helper){
        helper.testInfo.addListener(new net.minecraft.gametest.framework.GameTestListener(){
            @Override public void testStructureLoaded(net.minecraft.gametest.framework.GameTestInfo test){}
            @Override public void testPassed(net.minecraft.gametest.framework.GameTestInfo test,net.minecraft.gametest.framework.GameTestRunner runner){close();}
            @Override public void testFailed(net.minecraft.gametest.framework.GameTestInfo test,net.minecraft.gametest.framework.GameTestRunner runner){close();}
            @Override public void testAddedForRerun(net.minecraft.gametest.framework.GameTestInfo oldTest,net.minecraft.gametest.framework.GameTestInfo newTest,net.minecraft.gametest.framework.GameTestRunner runner){close();}
        });
    }

    /** Close only this disposable fixture's scoped native job before another unique owner is tested. */
    void releaseJob(){
        var owned=job;job=null;
        if(owned!=null)owned.close();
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

    /** Reply only to keep-alive challenges actually sent by the native listener.
     * Long-running registered connections need the client's normal protocol
     * response. Other outbound packets remain available to their observers. */
    void acknowledgeNativeKeepAlives(){
        channel.runPendingTasks();
        channel.checkException();
        var pending=channel.outboundMessages().iterator();
        while(pending.hasNext()){
            if(pending.next() instanceof net.minecraft.network.protocol.common.ClientboundKeepAlivePacket challenge){
                pending.remove();
                player.connection.handleKeepAlive(new net.minecraft.network.protocol.common.ServerboundKeepAlivePacket(challenge.getId()));
            }
        }
    }

    @Override
    public void close() {
        if(closed)return;closed=true;
        PvpBatchFixture.cleanupAll(this::releaseJob,
                ()->{if(observing){player.server.getPlayerList().remove(player);observing=false;}},
                player::discard,channel::finishAndReleaseAll);
    }
}
