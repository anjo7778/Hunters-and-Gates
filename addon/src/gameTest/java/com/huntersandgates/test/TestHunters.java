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
    private boolean observing,tickingConnection;
    private boolean closed;
    private com.huntersandgates.test.monarch.MonarchQualificationFixture.Scope job;
    private boolean archivedResearchScenario;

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
        this(helper, level, opposing, new GameProfile(UUID.randomUUID(),
                opposing ? "HG_PvP_" + Integer.toUnsignedString(++opposingNames, 36) : "HG_Test"));
    }

    private TestHunters(GameTestHelper helper, net.minecraft.server.level.ServerLevel level,
            boolean opposing, GameProfile profile) {
        this(level,helper.absolutePos(new BlockPos(1,1,1)),opposing,profile);
        helper.assertTrue(NativeHunterAccess.isAvailable(player), "SLR must attach actual native state");
        helper.assertTrue(!player.isCreative() && !player.isSpectator(), "Fixture must pay native mana");
    }

    private TestHunters(net.minecraft.server.level.ServerLevel level,BlockPos position,boolean opposing) {
        this(level,position,opposing,new GameProfile(UUID.randomUUID(),
                opposing ? "HG_PvP_" + Integer.toUnsignedString(++opposingNames, 36) : "HG_Test"));
    }

    private TestHunters(net.minecraft.server.level.ServerLevel level,BlockPos position,boolean opposing,GameProfile profile) {
        opposingLogin=opposing;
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
        player.setPos(position.getX() + 0.5, position.getY(), position.getZ() + 0.5);
    }

    /** Normal dedicated-server geometry observer through the same genuine login/transport owner.
     * No awakening, family, mastery, mana or native progression is assigned. */
    static TestHunters observerInLevel(net.minecraft.server.level.ServerLevel level,BlockPos position){
        var fixture=new TestHunters(level,position,false);
        try{
            if(!NativeHunterAccess.isAvailable(fixture.player))throw new AssertionError("Native observer state did not attach");
            fixture.observeNativePresences();
            fixture.player.setGameMode(GameType.CREATIVE);
            fixture.player.teleportTo(level,position.getX()+.5,position.getY(),position.getZ()+.5,java.util.Set.of(),0,0);
            return fixture;
        }catch(RuntimeException|Error failure){fixture.close();throw failure;}
    }

    public static TestHunters unawakened(GameTestHelper helper) {
        return new TestHunters(helper);
    }

    /** A distinct unregistered player object with the same authenticated profile.
     * Native Player.readAdditionalSaveData deliberately restores its GameProfile
     * UUID after reading entity NBT; loading one account's save into another
     * account cannot establish same-player persistence. No native gameplay data
     * is supplied here, and this is not a login or whole-process reopen. */
    static TestHunters reopenIdentity(GameTestHelper helper, GameProfile profile) {
        return new TestHunters(helper, helper.getLevel(), false, profile);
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
        try{
            job=com.huntersandgates.test.monarch.MonarchQualificationFixture.prepare(player,technique);
            restoreJobOnResult(helper);
        }catch(RuntimeException|Error failure){
            try{close();}catch(RuntimeException|Error cleanup){failure.addSuppressed(cleanup);}
            throw failure;
        }
    }

    /** For native player jobs whose separate addon signature is an NPC-only adapter. */
    void qualifyJobIdentity(GameTestHelper helper,String identity){
        if(job!=null||closed)throw new IllegalStateException("Fixture already owns a scoped native job or is closed");
        try{
            job=com.huntersandgates.test.monarch.MonarchQualificationFixture.prepareJob(player,identity);
            restoreJobOnResult(helper);
        }catch(RuntimeException|Error failure){
            try{close();}catch(RuntimeException|Error cleanup){failure.addSuppressed(cleanup);}
            throw failure;
        }
    }

    /**
     * Explicit historical-save fixture for the original research playthroughs.
     * The native job/career/claim was already genuinely selected by this fixture.
     * Load only its earlier empty research checkpoint, before any combat; every
     * subsequent milestone still requires the original real paid useful outcomes.
     * This is neither a new-job starting-state claim nor an acquisition playthrough.
     * The owned job Scope restores the original attachment and native owner on close.
     */
    void loadEmptyArchivedJobResearch(GameTestHelper helper){
        helper.assertTrue(job!=null&&!closed&&!archivedResearchScenario
                        &&com.huntersandgates.platform.PowerRuntime.activeCount(player)==0
                        &&com.huntersandgates.power.PowerCombat.activeConstructs(player)==0,
                "Only this newly qualified disposable job fixture may load its historical empty research checkpoint once before combat");
        var definition=com.huntersandgates.classes.HunterAdvancements.definition(player).orElseThrow();
        com.huntersandgates.classes.HunterAdvancements.portfolio(player).orElseThrow();
        var previous=player.getData(com.huntersandgates.power.PowerProfiles.CLASS_ADVANCEMENTS).copy();
        helper.assertTrue(previous.getInt("schema")==1&&previous.getCompound("jobs").size()==1
                        &&previous.getCompound("jobs").contains(definition.nativeVesselId()),
                "Research fixture may replace only its own single known checkpoint, never unknown or another job's data");
        var checkpoint=com.huntersandgates.progression.PowerPortfolio.EMPTY;
        for(String family:new java.util.TreeSet<>(definition.supportedFamilies()))checkpoint=checkpoint.acquire(family);
        double level=state().Level,xp=state().Xp,gold=state().golds,mana=state().MP;boolean system=state().Player;
        String nativeClass=com.huntersandgates.integration.NativeHunterAccess.hunterClass(player).toString();
        var jobs=previous.getCompound("jobs").copy();jobs.put(definition.nativeVesselId(),com.huntersandgates.progression.PowerPortfolioNbt.write(checkpoint));
        previous.put("jobs",jobs);player.setData(com.huntersandgates.power.PowerProfiles.CLASS_ADVANCEMENTS,previous);
        archivedResearchScenario=true;
        // Native selection may have exposed this job's normal later addon skills.
        // The historical checkpoint has not earned those; remove only this
        // fixture's declared addon entries before ordinary native reconciliation.
        for(var ability:com.huntersandgates.platform.PowerCatalog.get().abilities().values())
            if(com.huntersandgates.classes.HunterAdvancements.supports(definition,ability)
                    &&!com.huntersandgates.platform.PowerEvolution.canUse(player,ability))
                com.huntersandgates.integration.NativeHunterAccess.forget(player,ability.name());
        com.huntersandgates.power.PowerProfiles.ensureAwakening(player);
        var loaded=com.huntersandgates.progression.PowerProgression.get(player).orElseThrow();
        helper.assertTrue(loaded.equals(checkpoint)&&loaded.families().values().stream().allMatch(com.huntersandgates.progression.FamilyProgress.BEGINNER::equals)
                        &&state().Level==level&&state().Xp==xp&&state().golds==gold&&state().MP==mana&&state().Player==system
                        &&com.huntersandgates.integration.NativeHunterAccess.hunterClass(player).toString().equals(nativeClass)
                        &&com.huntersandgates.classes.HunterAdvancements.definition(player).filter(definition::equals).isPresent(),
                "Historical research setup preserves the exact genuine native class, level, XP, job, System, claim and resources");
    }

    /** Actual selector/claim inside the explicit unrestricted same-job PvP batch only. */
    void qualifyUnrestrictedJob(GameTestHelper helper,String identity){
        if(job!=null||closed)throw new IllegalStateException("Fixture already owns a scoped native job or is closed");
        try{
            job=com.huntersandgates.test.monarch.MonarchQualificationFixture.prepareUnrestrictedJob(player,identity);
            restoreJobOnResult(helper);
        }catch(RuntimeException|Error failure){
            try{close();}catch(RuntimeException|Error cleanup){failure.addSuppressed(cleanup);}
            throw failure;
        }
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
    /** Login and mock payload negotiation do not register the server listener
     * whose ordinary tick owns Player.doTick(). Opt in only for live journeys. */
    void enableNativeConnectionTicking(){
        if(closed||!observing||!player.server.isSameThread()||!transport.isConnected()
                ||transport.getPacketListener()!=player.connection)
            throw new IllegalStateException("Original connected player listener required before native tick registration");
        var connections=player.server.getConnection().getConnections();
        synchronized(connections){
            if(tickingConnection){
                if(!connections.contains(transport))throw new IllegalStateException("Original owned native connection disappeared");
                return;
            }
            if(connections.contains(transport))throw new IllegalStateException("Native connection already has another registration owner");
            connections.add(transport);tickingConnection=true;
        }
    }
    boolean ownsNativeConnectionTicking(){
        return tickingConnection&&transport.isConnected()&&transport.getPacketListener()==player.connection
                &&player.server.getConnection().getConnections().contains(transport);
    }
    private void releaseNativeConnectionTicking(){
        if(!tickingConnection)return;
        var connections=player.server.getConnection().getConnections();
        synchronized(connections){connections.remove(transport);tickingConnection=false;}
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

    record NativeAbilityClock(String deadlineKey,long deadline,long gameTime,int remainingTicks){}
    /** Read the pinned server deadline without calling its native getter,
     * which removes expired full-duration metadata even for Survival players.
     * These test inputs already use canonical roots in the fixed namespace. */
    static NativeAbilityClock observeNativeAbilityClock(ServerPlayer owner,String canonicalRoot){
        if(canonicalRoot==null||canonicalRoot.length()>96||!canonicalRoot.matches("[a-z0-9_./-]+"))
            throw new IllegalArgumentException("Native clock observation requires an existing canonical root");
        String key="cd_huntersgates:"+canonicalRoot;
        long deadline=owner.getPersistentData().getLong(key),now=owner.level().getGameTime();
        return new NativeAbilityClock(key,deadline,now,(int)Math.max(0L,deadline-now));
    }

    /** Observe only packets already emitted by one original synchronous native
     * input. Do not drain, flush, acknowledge, replay or substitute that input. */
    record NativeCastFeedback(boolean nativeReturned,List<String> messages,boolean truncated,int beforePackets,int afterPackets){}
    NativeCastFeedback observeNativeCastFeedback(java.util.function.BooleanSupplier input){
        return observeNativeCastFeedback(channel,input);
    }
    static NativeCastFeedback observeNativeCastFeedback(EmbeddedChannel channel,java.util.function.BooleanSupplier input){
        var earlier=outboundSnapshot(channel);
        var identities=java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<Object,Boolean>());
        identities.addAll(earlier.packets());
        boolean returned=input.getAsBoolean();
        var later=outboundSnapshot(channel);var messages=new ArrayList<String>();boolean truncated=earlier.truncated()||later.truncated();
        for(var packet:later.packets())if(!identities.contains(packet)
                &&packet instanceof net.minecraft.network.protocol.game.ClientboundSystemChatPacket chat){
            if(messages.size()>=16){truncated=true;break;}
            String text=chat.content().getString();
            if(text.length()>512){text=text.substring(0,512);truncated=true;}
            messages.add((chat.overlay()?"overlay: ":"chat: ")+text);
        }
        return new NativeCastFeedback(returned,List.copyOf(messages),truncated,earlier.packets().size(),later.packets().size());
    }
    /** Observe already flushed messages before the regular acknowledgement drains
     * them. No forced flush, task execution, mutation or packet substitution. */
    int pendingOverlayCount(String text){
        var pending=outboundSnapshot(channel);
        if(pending.truncated())throw new AssertionError("Incomplete original packet observation");
        return (int)pending.packets().stream().filter(packet->
                packet instanceof net.minecraft.network.protocol.game.ClientboundSystemChatPacket chat
                &&chat.overlay()&&text.equals(chat.content().getString())).count();
    }
    // Read only after the ordinary server flush, before normal acknowledgement.
    List<String> pendingPreparationReplies(){
        var pending=outboundSnapshot(channel);
        if(pending.truncated())throw new AssertionError("Incomplete preparation packet observation");
        return pending.packets().stream()
                .filter(net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class::isInstance)
                .map(net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class::cast)
                .filter(chat->!chat.overlay()).map(chat->chat.content().getString())
                .filter(text->text.startsWith("Preparation: HP ")).toList();
    }
    private record OutboundSnapshot(List<Object> packets,boolean truncated){}
    private static OutboundSnapshot outboundSnapshot(EmbeddedChannel channel){
        var packets=new ArrayList<Object>();var pending=channel.outboundMessages().iterator();
        while(pending.hasNext()&&packets.size()<128)packets.add(pending.next());
        return new OutboundSnapshot(List.copyOf(packets),pending.hasNext());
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

    // A terminal test action. Never redirect a stale body's logout over a
    // subsequent same-profile login. Only the original listener can hand off.
    private ServerPlayer respawnedOwner;
    ServerPlayer respawnForLogout(){
        if(tickingConnection)throw new IllegalStateException("Expected a static logout fixture");
        return respawnOriginal();
    }
    ServerPlayer respawnDuringJourney(){
        if(!ownsNativeConnectionTicking())throw new IllegalStateException("Original ticking connection required");
        var owner=respawnOriginal();
        if(!ownsNativeConnectionTicking()||owner.connection!=player.connection)
            throw new IllegalStateException("Original ticking connection lost during respawn");
        return owner;
    }
    private ServerPlayer respawnOriginal(){
        var list=player.server.getPlayerList();
        var listener=player.connection;
        if(closed||!observing||job!=null||respawnedOwner!=null||player.isAlive()
                ||list.getPlayer(player.getUUID())!=player||listener.player!=player||transport.getPacketListener()!=listener)
            throw new IllegalStateException("Expected this registered dead player and its original transport");
        try{
            listener.handleClientCommand(new net.minecraft.network.protocol.game.ServerboundClientCommandPacket(
                    net.minecraft.network.protocol.game.ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));
        }finally{
            var current=list.getPlayer(player.getUUID());
            if(current!=null&&current!=player&&current.connection==listener&&listener.player==current
                    &&transport.getPacketListener()==listener)respawnedOwner=current;
        }
        if(respawnedOwner==null||!respawnedOwner.isAlive())
            throw new IllegalStateException("The original listener did not receive its living replacement");
        return respawnedOwner;
    }

    @Override
    public void close() {
        if(closed)return;closed=true;
        var owner=respawnedOwner==null?player:respawnedOwner;
        PvpBatchFixture.cleanupAll(this::releaseNativeConnectionTicking,this::releaseJob,
                ()->{if(observing){player.server.getPlayerList().remove(owner);observing=false;}},
                owner::discard,channel::finishAndReleaseAll);
    }
}
