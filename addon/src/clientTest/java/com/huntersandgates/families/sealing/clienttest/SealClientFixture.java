package com.huntersandgates.families.sealing.clienttest;

import com.huntersandgates.families.sealing.*;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.FamilyConstructs;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.*;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import net.solocraft.api.*;
import net.solocraft.api.hunter.HunterClassRegistry;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.network.SololevelingModVariables;

/** Disposable real native players, isolated to the actual-client test mod.
 * Uses vanilla login and SLR casts; never creates a controller directly. */
final class SealClientFixture implements AutoCloseable {
    private static final List<SealClientFixture> LIVE = new ArrayList<>();
    static {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, ServerTickEvent.Post.class, event -> {
            for (var scene : List.copyOf(LIVE)) {
                if (scene.hero.isRemoved() || !scene.hero.isAlive() || scene.hero.serverLevel().getGameTime() > scene.deadline) scene.close();
                else { scene.tickBodies();if (!scene.arrays.isEmpty()) scene.observeCounter(); }
            }
        });
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class,event -> {
            for(var scene:List.copyOf(LIVE))if(scene.hero.server==event.getServer())scene.close();
        });
    }
    private record Peer(ServerPlayer player, EmbeddedChannel channel) {}
    final ServerPlayer hero;
    final List<SealArrayController> arrays = new ArrayList<>();
    final List<Peer> peers = new ArrayList<>();
    final long deadline;
    private final long readyAt;
    double mainManaBefore;
    double preparationManaSpent;
    int mainCost;
    volatile boolean counterObserved;
    private boolean closed,prepared;
    private long lastBodyTick=-1;
    private Throwable tickFailure;

    SealClientFixture(ServerPlayer hero) {
        this.hero = hero;readyAt=hero.serverLevel().getGameTime()+65; deadline = hero.serverLevel().getGameTime() + 600;
        if (LIVE.size() >= 4) throw new IllegalStateException("Too many Sealing client scenes");
        LIVE.add(this);
        try {
            var offsets = List.of(new Vec3(0,0,5), new Vec3(-8,0,5), new Vec3(8,0,5), new Vec3(0,0,13));
            // Background opponents keep actual independent arrays in the frame.
            for (var offset : offsets) {
                var peer = create(hero.position().add(offset)); peers.add(peer);
            }
        } catch (RuntimeException | Error error) { close(); throw error; }
    }
    private void tickBodies() {
        long tick=hero.server.getTickCount();if(lastBodyTick==tick||tickFailure!=null)return;lastBodyTick=tick;
        for(var peer:peers)if(!hero.server.getConnection().getConnections().contains(peer.player().connection.getConnection()))
            try{peer.player().connection.tick();}catch(RuntimeException|Error error){tickFailure=error;return;}
    }
    void healthy() { if(tickFailure!=null)throw new IllegalStateException("Native Sealing peer connection/body tick failed",tickFailure); }
    boolean ready() { healthy();return !closed&&hero.serverLevel().getGameTime()>=readyAt; }
    void prepare() {
        if(!ready()||prepared)throw new IllegalStateException("Sealing native sources must prepare once after actual startup");
        prepared=true;
        try {
            for(var peer:peers) {
                // Initial scenario reserves follow actual native startup. No
                // resource/deadline reset occurs during a cast or observation.
                var vars=peer.player().getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow();
                vars.Intelligence=100;vars.MP=HunterMana.maximum(peer.player());
                double before=HunterMana.current(peer.player());
                paid(peer.player(), "sealing_interlocking_seal_array");
                preparationManaSpent+=before-HunterMana.current(peer.player());
                var found = hero.serverLevel().getEntitiesOfClass(SealArrayController.class,
                        peer.player().getBoundingBox().inflate(12), a -> a.ownedBy(peer.player()));
                require(found.size() == 1 && found.getFirst().nodes().size() == 6, "Independent paid source has six real nodes");
                arrays.add(found.getFirst());
            }
            require(NativeHunterAccess.isValidTarget(hero, source()), "Client duel respects native opposing-player validation; pvp="
                    + hero.server.isPvpAllowed() + " canHarm=" + hero.canHarmPlayer(source()));
        } catch (RuntimeException | Error error) { close(); throw error; }
    }
    private Peer create(Vec3 position) {
        var profile = new GameProfile(UUID.randomUUID(), "HG_Seal_" + peers.size());
        var initial = CommonListenerCookie.createInitial(profile, false);
        var cookie = new CommonListenerCookie(profile, 0, initial.clientInformation(), false, ConnectionType.NEOFORGE);
        var player = new ServerPlayer(hero.server, hero.serverLevel(), profile, cookie.clientInformation());
        var transport = new Connection(PacketFlow.SERVERBOUND); var channel = new EmbeddedChannel(transport);
        NetworkRegistry.configureMockConnection(transport);
        player.connection = new ServerGamePacketListenerImpl(hero.server, transport, player, cookie);
        try {
            hero.server.getPlayerList().placeNewPlayer(transport, player, cookie);
            player.setGameMode(GameType.SURVIVAL); player.getAbilities().instabuild = false; player.getAbilities().invulnerable = false;
            player.setNoGravity(true); player.setPos(position); player.setYRot(180); player.setXRot(0);
            require(HunterClassRegistry.assign(player, HunterClassRegistry.FIGHTER), "Real native source class attaches");
            PowerProfiles.assignForTest(player, PowerFamily.fromId("sealing").orElseThrow());
            var portfolio = PowerProgression.get(player).orElseThrow(); var prior = portfolio.families().get("sealing");
            var next = portfolio.progress("sealing", prior.preserveLegacy(PowerMastery.TRANSCENDENT, prior.legacyAbilities()));
            require(next.equals(portfolio) || PowerProgression.updatePlayer(player, portfolio.revision(), next), "Independent source mastery fixture commits");
            PowerProfiles.ensureAwakening(player);
            return new Peer(player, channel);
        } catch (RuntimeException | Error error) {
            hero.server.getPlayerList().remove(player); player.discard(); channel.finishAndReleaseAll(); throw error;
        }
    }
    static void require(boolean value, String message) { if (!value) throw new AssertionError(message); }
    static void paid(ServerPlayer player, String id) {
        var definition = PowerAbilities.byId(id); double before = HunterMana.current(player);
        int cost = HunterMana.cost(player, definition.cost());
        require(NativeHunterAccess.hasLearned(player, definition.name()) && !AbilityCooldowns.isOnCooldown(player, "huntersgates", id), "Native preparation is learned and ready: " + id);
        HunterAbilityRegistry.cast(player, definition.name());
        require(before - HunterMana.current(player) == cost && cost > 0 && AbilityCooldowns.isOnCooldown(player, "huntersgates", id), "Native preparation pays exactly once: " + id);
    }
    ServerPlayer source() { return peers.getFirst().player(); }
    void observeCounter() {
        if (arrays.getFirst().isRemoved() && PowerOperations.suppressed(source())
                && hero.serverLevel().getEntitiesOfClass(SealReadingController.class, hero.getBoundingBox().inflate(12), r -> r.ownedBy(hero)).isEmpty()) counterObserved = true;
    }
    boolean sourcesClosed() {
        return closed&&arrays.stream().allMatch(SealArrayController::isRemoved)
                &&peers.stream().allMatch(peer->FamilyConstructs.count(peer.player())==0
                    &&hero.server.getPlayerList().getPlayer(peer.player().getUUID())==null);
    }
    @Override public void close() {
        if (closed) return; closed = true; LIVE.remove(this);
        Throwable failure=null;
        for (var peer : peers)for(Runnable cleanup:List.<Runnable>of(()->PowerCombat.clear(peer.player()),
                ()->hero.server.getPlayerList().remove(peer.player()),peer.player()::discard,()->peer.channel().finishAndReleaseAll()))
            try{cleanup.run();}catch(RuntimeException|Error error){if(failure==null)failure=error;else failure.addSuppressed(error);}
        if(failure instanceof RuntimeException error)throw error;
        if(failure instanceof Error error)throw error;
    }
}
