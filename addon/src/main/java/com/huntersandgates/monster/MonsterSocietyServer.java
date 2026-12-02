package com.huntersandgates.monster;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.country.CountryServer;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.logging.LogUtils;
import java.nio.file.Files;
import java.util.Locale;
import java.util.List;
import java.util.Comparator;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Experimental owner-only ecology and physical guard sandbox. No automatic gate or worldgen hooks yet. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class MonsterSocietyServer {
    private static final Map<MinecraftServer, MonsterSocietySavedData> ACTIVE = new WeakHashMap<>();
    private MonsterSocietyServer() {}
    private static long day(MinecraftServer server) { return server.overworld().getGameTime() / 24_000L; }
    private static long seed(MinecraftServer server) { return server.overworld().getSeed(); }
    private static MonsterSocietySavedData data(MinecraftServer server, boolean create) {
        if (!server.isSameThread()) throw new IllegalStateException("Monster society requires server thread");
        if (ACTIVE.containsKey(server)) {
            MonsterSocietySavedData cached = ACTIVE.get(server);
            if (cached != null || !create) return cached;
        }
        var storage = server.overworld().getDataStorage();
        var factory = new SavedData.Factory<MonsterSocietySavedData>(
                () -> new MonsterSocietySavedData(new MonsterSocietyState(seed(server), day(server))), MonsterSocietySavedData::load, null);
        MonsterSocietySavedData result = storage.get(factory, MonsterSocietySavedData.NAME);
        if (result == null) {
            var path = server.getWorldPath(LevelResource.ROOT).resolve("data").resolve(MonsterSocietySavedData.NAME + ".dat");
            if (!Files.notExists(path)) {
                result = MonsterSocietySavedData.unreadable();
                LogUtils.getLogger().error("Hunters & Gates left unreadable monster society data untouched.");
            } else if (create) {
                result = new MonsterSocietySavedData(new MonsterSocietyState(seed(server), day(server)));
                storage.set(MonsterSocietySavedData.NAME, result);
            }
        }
        // Physical representatives are noSave; a fresh server session cannot retain their live entities.
        if (result != null && result.healthy(seed(server)) && result.state().recoverPresences() > 0) result.setDirty();
        ACTIVE.put(server, result); return result;
    }
    public static List<MonsterPresences.Sighting> knownSightings(ServerPlayer viewer) {
        if (viewer == null || !CountryServer.canEdit(viewer) || !viewer.getServer().isSameThread()) return List.of();
        var saved = data(viewer.getServer(),false);
        if (saved == null || !saved.healthy(seed(viewer.getServer()))) return List.of();
        return saved.state().knownSightings().stream().sorted(Comparator.comparingLong(MonsterPresences.Sighting::serial).reversed()).limit(20).toList();
    }
    private static int project(CommandSourceStack source) {
        if (!owner(source) || !(source.getEntity() instanceof ServerPlayer player)) return 0;
        String message = MonsterGuardRuntime.project(player,data(source.getServer(),false));
        if (message.startsWith("Projected ")) { source.sendSuccess(() -> Component.literal(message),false); return 1; }
        source.sendFailure(Component.literal(message)); return 0;
    }
    private static boolean owner(CommandSourceStack source) {
        return source.getEntity() instanceof ServerPlayer player && CountryServer.canEdit(player);
    }
    private static MonsterSocietyState.Region region(ServerPlayer player) {
        return MonsterSocietyState.Region.atBlock(player.blockPosition().getX(), player.blockPosition().getZ());
    }
    private static int status(CommandSourceStack source) {
        var server = source.getServer(); var saved = data(server, false);
        if (saved == null) { source.sendSuccess(() -> Component.literal("Monster society prototype is dormant. Use /hgmobs found <species> in the overworld to create an abstract test colony."), false); return 1; }
        if (!saved.healthy(seed(server))) { source.sendFailure(Component.literal("Monster society checkpoint is read-only or belongs to another seed.")); return 0; }
        var state = saved.state(); var summary = state.summary();
        source.sendSuccess(() -> Component.literal("Abstract ecology: " + summary.colonies() + " regions, " + summary.extinct() + " extinct, " + summary.population() + " monsters (" + state.travelingGuards() + " traveling guards, " + state.physicalGuards() + " physical test guards), " + state.livingElites() + " living exceptional individuals, " + state.factionRelations() + " faction relations; day " + summary.completedDay() + (summary.pending() ? " (work pending)" : "")), false);
        if (source.getEntity() instanceof ServerPlayer player && player.level().dimension().equals(Level.OVERWORLD)) {
            state.colony(region(player)).ifPresent(c -> {
                var memory = state.strategy(c.region()).orElseThrow();
                var roles = state.castes(c.region());
                state.presence(c.region()).ifPresent(lease -> source.sendSuccess(() -> Component.literal("Physical test guard " + lease.id() + " " + lease.role()), false));
                source.sendSuccess(() -> Component.literal("Guard assignments: scouts=" + roles.scouts() + " defenders=" + roles.defenders() + " strikers=" + roles.strikers() + " exceptional=" + roles.exceptional()), false);
                state.expedition(c.region()).ifPresent(mission -> source.sendSuccess(() -> Component.literal("Expedition " + mission.kind() + " " + mission.status() + " target=" + mission.target() + " departed day=" + mission.departed() + " transition/outcome day=" + mission.due() + " observation=" + mission.observation() + (mission.observedDay() < 0 ? "" : " observed day=" + mission.observedDay()) + " id=" + mission.id()), false));
                state.expedition(c.region()).filter(m -> m.kind() == MonsterExpeditions.Kind.RAID).ifPresent(m -> source.sendSuccess(() -> Component.literal("Raid intel day=" + m.intelDay() + " survivors=" + m.survivors() + " result=" + m.raidOutcome() + " attacker losses=" + m.attackerLosses() + " defender losses=" + m.defenderLosses() + " stock disrupted=" + m.stockDisrupted()), false));
                state.lastRaid(c.region()).ifPresent(m -> source.sendSuccess(() -> Component.literal("Last completed raid " + m.id() + " against " + m.target() + ": " + m.raidOutcome() + " return=" + m.status() + " attacker losses=" + m.attackerLosses() + " defender losses=" + m.defenderLosses() + " stock disrupted=" + m.stockDisrupted() + " completed day=" + m.due()), false));
                var relations = state.relationsFor(memory.faction());
                for (var relation : relations.stream().limit(6).toList()) {
                    var partner = relation.first().equals(memory.faction()) ? relation.second() : relation.first();
                    source.sendSuccess(() -> Component.literal("Faction relation " + partner + ": " + relation.stance() + " trust=" + relation.trust() + " meetings=" + relation.meetings() + " supplies shared=" + relation.suppliesShared() + " last meeting day=" + relation.lastDay()), false);
                }
                if (relations.size() > 6) source.sendSuccess(() -> Component.literal("Additional relations: " + (relations.size() - 6)), false);
                var history = state.eliteHistory(c.region());
                if (!history.isEmpty()) source.sendSuccess(() -> Component.literal("Exceptional generations=" + history.size() + "/" + MonsterSocietyState.MAX_ELITE_GENERATIONS), false);
                for (var elite : history)
                    source.sendSuccess(() -> Component.literal("Exceptional " + elite.trait() + " identity=" + elite.id() + " emerged day=" + elite.emerged() + (elite.alive() ? " (alive)" : " fallen day=" + elite.fallen())), false);
                source.sendSuccess(() -> Component.literal(c.species() + " " + c.region() + ": leader=" + c.leaders() + " workers=" + c.workers() + " guards=" + c.guards() + " young=" + c.young() + " " + MonsterSocietyState.resource(c.species()) + "=" + c.stock() + " habitat stock=" + c.habitat() + " development stage=" + c.stage()), false);
                source.sendSuccess(() -> Component.literal("Abstract habitat=" + state.habitat(c.region()) + " suitability=" + state.suitability(c.region(), c.species()) + "% faction=" + memory.faction() + " alert=" + memory.alert() + " border contacts=" + memory.contacts() + " guard losses=" + memory.losses() + (memory.lastRival() == null ? "" : " last rival=" + memory.lastRival() + " day=" + memory.lastContactDay())), false);
            });
        }
        return 1;
    }
    private static int found(CommandSourceStack source, MonsterSocietyState.Species species) {
        if (!owner(source) || !(source.getEntity() instanceof ServerPlayer player) || !player.level().dimension().equals(Level.OVERWORLD)) {
            source.sendFailure(Component.literal("Only the integrated world owner in the overworld can found a test colony.")); return 0;
        }
        var server = source.getServer(); var saved = data(server, true);
        if (!saved.healthy(seed(server))) { source.sendFailure(Component.literal("Monster society checkpoint is read-only or belongs to another seed.")); return 0; }
        try {
            var colony = saved.state().found(region(player), species, day(server)); saved.setDirty();
            source.sendSuccess(() -> Component.literal("Founded abstract " + species + " colony in " + colony.region() + ". No entities, loot or terrain changes are created."), false); return 1;
        } catch (IllegalArgumentException invalid) { source.sendFailure(Component.literal(invalid.getMessage())); return 0; }
    }
    @SubscribeEvent public static void commands(RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> found = Commands.literal("found");
        for (var species : MonsterSocietyState.Species.values()) found.then(Commands.literal(species.name().toLowerCase(Locale.ROOT)).executes(ctx -> found(ctx.getSource(), species)));
        event.getDispatcher().register(Commands.literal("hgmobs").requires(MonsterSocietyServer::owner)
                .then(Commands.literal("status").executes(ctx -> status(ctx.getSource())))
                .then(Commands.literal("project").executes(ctx -> project(ctx.getSource()))).then(found));
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        var server = event.getServer(); if (server.overworld() == null) return;
        var saved = data(server, false);
        MonsterGuardRuntime.tick(server,saved);
        if (saved != null && saved.healthy(seed(server)) && saved.state().advance(day(server), 16) != 0) saved.setDirty();
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { MonsterGuardRuntime.stopped(event.getServer()); ACTIVE.remove(event.getServer()); }
}
