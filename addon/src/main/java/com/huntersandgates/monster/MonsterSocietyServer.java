package com.huntersandgates.monster;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.evolution.time.LivingTimeServer;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Locale;
import java.util.List;
import java.util.Comparator;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import com.huntersandgates.power.PowerCombat;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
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

/** Native gate-backed ecology, bounded crisis reporting and explicit owner diagnostics. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class MonsterSocietyServer {
    private static final Map<MinecraftServer, MonsterSocietySavedData> ACTIVE = new WeakHashMap<>();
    private MonsterSocietyServer() {}
    private static long day(MinecraftServer server) { return LivingTimeServer.ecologyDay(server).orElse(-1); }
    /** Real native casualties can still settle at their existing source date if a calendar needs recovery. */
    static long outcomeDay(MinecraftServer server, MonsterSocietySavedData saved, UUID incident) {
        long current = day(server);
        return current >= 0 ? current : saved.state().disasters().incident(incident)
                .map(MonsterDisasters.Incident::latestExternalDay).orElse(saved.state().completedDay());
    }
    static boolean observeTerritory(MinecraftServer server, MonsterSocietySavedData saved, MonsterSocietyState.Region home) {
        long current = day(server);
        return current >= 0 && saved.state().disasters().observeTerritory(home,current);
    }
    private static long seed(MinecraftServer server) { return server.overworld().getSeed(); }
    private static MonsterSocietySavedData data(MinecraftServer server, boolean create) {
        if (!server.isSameThread()) throw new IllegalStateException("Monster society requires server thread");
        if (ACTIVE.containsKey(server)) {
            MonsterSocietySavedData cached = ACTIVE.get(server);
            if (cached != null || !create) return cached;
        }
        var storage = server.overworld().getDataStorage();
        var factory = new SavedData.Factory<MonsterSocietySavedData>(
                () -> new MonsterSocietySavedData(new MonsterSocietyState(seed(server), Math.max(0,day(server)))), MonsterSocietySavedData::load, null);
        MonsterSocietySavedData result = storage.get(factory, MonsterSocietySavedData.NAME);
        if (result == null) {
            var path = server.getWorldPath(LevelResource.ROOT).resolve("data").resolve(MonsterSocietySavedData.NAME + ".dat");
            if (!Files.notExists(path)) {
                result = MonsterSocietySavedData.unreadable();
                LogUtils.getLogger().error("Hunters & Gates left unreadable monster society data untouched.");
            } else if (create) {
                if (day(server) < 0) return null;
                result = new MonsterSocietySavedData(new MonsterSocietyState(seed(server), day(server)));
                storage.set(MonsterSocietySavedData.NAME, result);
            }
        }
        // Physical representatives are noSave; a fresh server session cannot retain their live entities.
        if (result != null && result.healthy(seed(server)) && result.state().recoverPresences() > 0) result.setDirty();
        ACTIVE.put(server, result); return result;
    }
    /** Read access is server-thread only; a corrupt or foreign-seed record is never mutated. */
    public static MonsterSocietySavedData existingData(MinecraftServer server) {
        if (server == null || !server.isSameThread() || server.overworld() == null) return null;
        var saved = data(server,false); return saved != null && saved.healthy(seed(server)) ? saved : null;
    }

    /**
     * Exact departure observation after the native final save has completed.
     * This deliberately avoids data(): recovering a noSave entity's lease here
     * would change the original final snapshot and could make an unsafe
     * departure appear eligible. No absent ecology is created or adopted.
     */
    public static CompoundTag offlineDepartureSnapshot(MinecraftServer server) throws IOException {
        if (server == null || !server.isSameThread() || server.overworld() == null)
            throw new IOException("Offline departure requires the original server thread and overworld");
        if (MonsterGuardRuntime.hasPhysicalRepresentatives(server))
            throw new IOException("Native ecology still has physical representatives awaiting their native owners");
        try { net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete(); }
        catch (RuntimeException failure) { throw new IOException("Native ecology save queue did not drain", failure); }
        var path = server.getWorldPath(LevelResource.ROOT).resolve("data").resolve(MonsterSocietySavedData.NAME + ".dat");
        var durable = MonsterSocietySavedData.readOfflineSnapshot(path, seed(server));
        var factory = new SavedData.Factory<MonsterSocietySavedData>(
                MonsterSocietySavedData::unreadable, MonsterSocietySavedData::load, null);
        var saved = server.overworld().getDataStorage().get(factory, MonsterSocietySavedData.NAME);
        if (saved == null || !saved.healthy(seed(server)) || saved.isDirty()
                || ACTIVE.containsKey(server) && ACTIVE.get(server) != saved)
            throw new IOException("Native ecology departure cache is absent, dirty or divergent");
        if (!durable.equals(saved.save(new CompoundTag(), server.registryAccess())))
            throw new IOException("Native ecology final save differs from its original live owner");
        if (saved.state().physicalGuards() != 0)
            throw new IOException("Native ecology still has outstanding physical guard leases");
        return durable;
    }
    public static List<MonsterDisasters.Incident> knownCrises(ServerPlayer viewer) {
        if (viewer == null || viewer.getServer() == null) return List.of();
        var saved = existingData(viewer.getServer()); if (saved == null) return List.of();
        return saved.state().disasters().incidents().stream().filter(MonsterDisasters.Incident::detected)
                .sorted(Comparator.comparingLong(MonsterDisasters.Incident::changedDay).reversed()
                        .thenComparing(MonsterDisasters.Incident::id)).limit(20).toList();
    }
    public record CrisisReport(UUID id, String name, MonsterDisasters.Phase phase, int threat, int x, int z,
            int witnessedAreas, int confirmedLosses, int deployedHunters, long reportedDay, String advisory) {}
    /** Bounded public map samples from the same detected incident ledger; no unobserved regions. */
    public static List<com.huntersandgates.society.network.SocietyView.WitnessRegion> witnessedMap(ServerPlayer viewer, UUID id) {
        if(viewer==null||id==null)return List.of();
        var saved=existingData(viewer.getServer());if(saved==null)return List.of();
        var ledger=saved.state().disasters();
        if(ledger.incident(id).filter(MonsterDisasters.Incident::detected).isEmpty())return List.of();
        return ledger.knownTerritories(id).stream().sorted()
                .limit(com.huntersandgates.society.network.SocietyView.MAX_WITNESSED_MARKERS)
                .map(r->new com.huntersandgates.society.network.SocietyView.WitnessRegion(r.x(),r.z())).toList();
    }
    public static List<CrisisReport> crisisReports(ServerPlayer viewer) {
        var saved = viewer == null ? null : existingData(viewer.getServer()); if (saved == null) return List.of();
        var ledger = saved.state().disasters();
        return knownCrises(viewer).stream().map(i -> {
            var phase = ledger.reportedPhase(i.id());
            String advisory = switch (phase) {
                case BREACH -> i.responders().isEmpty() ? "Response pending. Keep clear of the breach." : "Native Hunter teams have deployed. Keep clear of the breach.";
                case INFESTATION -> "A colony has been witnessed. Its living core remains a threat.";
                case EVACUATION -> "Evacuation advisory: move outside the affected area.";
                case DISASTER -> "Regional emergency. Additional qualified teams may be needed.";
                case CONTAINMENT -> "Threat has declined; monsters remain. Maintain evacuation precautions.";
                case RECLAMATION -> "Known active threats are gone; the native response must confirm clearance.";
                case RECOVERY -> "Clearance confirmed. The area remains under observation during recovery.";
                case RESOLVED -> "No tracked active threats remain after the recovery watch.";
            };
            var exceptional=WorldClassThreats.assess(saved.state(),i.id());
            if(exceptional.isPresent())
                advisory="WORLD-CLASS EMERGENCY. God-tier coalition response requested; existing lawful availability still applies. "+advisory;
            return new CrisisReport(i.id(),i.name(),phase,ledger.reportedSeverity(i.id()),i.anchor().x(),i.anchor().z(),
                    ledger.knownTerritories(i.id()).size(),i.confirmedLosses(),i.responders().size(),
                    Math.max(i.detectedDay(),i.changedDay()),advisory);
        }).toList();
    }
    public static boolean transferredEscape(MinecraftServer server, UUID incident, UUID creature) {
        var saved = existingData(server); return saved != null && saved.state().disasters().transferred(incident,creature);
    }
    /** A persisted loss or transfer owns the original UUID even if an older chunk snapshot reappears. */
    public static boolean retiredEscape(MinecraftServer server, UUID incident, UUID creature) {
        var saved = existingData(server);
        return saved != null && saved.state().disasters().incident(incident).map(outbreak -> outbreak.members().stream()
                .anyMatch(member -> member.id().equals(creature) && member.status() != MonsterDisasters.MemberStatus.TRACKED)).orElse(false);
    }
    public static void observeEscape(ServerLevel level, Mob mob, UUID incident, int rank, String name, BlockPos origin) {
        if (level.dimension() != Level.OVERWORLD || !level.getServer().isSameThread() || !mob.isAlive()
                || mob.isRemoved() || mob.level() != level || incident == null || origin == null
                || !mob.getPersistentData().hasUUID("hs_gate_break_id")
                || !incident.equals(mob.getPersistentData().getUUID("hs_gate_break_id"))) return;
        long currentDay = day(level.getServer()); if (currentDay < 0) return;
        var saved = data(level.getServer(),true); if (saved == null || !saved.healthy(seed(level.getServer()))) return;
        var ledger = saved.state().disasters();
        boolean changed = ledger.observeEscape(incident,mob.getUUID(),species(mob),rank,name,
                new MonsterDisasters.BlockAnchor(origin.getX(),origin.getY(),origin.getZ()),currentDay);
        if (!ledger.incident(incident).map(MonsterDisasters.Incident::detected).orElse(true)) {
            for (ServerPlayer player : level.players()) if (player.distanceToSqr(mob) <= 32 * 32
                    && PowerCombat.hasLoadedLineOfSight(player,mob)) { changed |= ledger.witness(incident,currentDay); break; }
        }
        if (changed) { ledger.refresh(saved.state(),currentDay); saved.setDirty(); }
    }
    public static boolean tryAdoptEscape(ServerLevel level, Mob mob, UUID incident) {
        return tryAdoptEscapeAt(level,mob,incident,day(level.getServer()));
    }
    private static boolean tryAdoptEscapeAt(ServerLevel level, Mob mob, UUID incident, long currentDay) {
        if (currentDay < 0 || level.dimension() != Level.OVERWORLD || !level.getServer().isSameThread() || !mob.isAlive() || mob.isRemoved()
                || mob.level() != level || level.getEntity(mob.getUUID()) != mob || mob.getTarget() != null
                || mob.hurtTime > 0 || mob.getHealth() < mob.getMaxHealth() || mob.isPassenger() || mob.isVehicle() || mob.isLeashed()
                || !mob.getPersistentData().hasUUID("hs_gate_break_id")
                || !incident.equals(mob.getPersistentData().getUUID("hs_gate_break_id"))
                || level.players().stream().anyMatch(p -> p.distanceToSqr(mob) <= 48 * 48)) return false;
        var saved = existingData(level.getServer()); if (saved == null) return false;
        var home = MonsterSocietyState.Region.atBlock(mob.blockPosition().getX(),mob.blockPosition().getZ());
        double health = mob.getMaxHealth();
        double damage = mob.getAttribute(Attributes.ATTACK_DAMAGE) == null ? 0 : mob.getAttributeValue(Attributes.ATTACK_DAMAGE);
        double speed = mob.getAttributeValue(Attributes.MOVEMENT_SPEED), armor = mob.getAttributeValue(Attributes.ARMOR);
        if (!Double.isFinite(health) || !Double.isFinite(damage) || !Double.isFinite(speed) || !Double.isFinite(armor)) return false;
        var profile = new MonsterDisasters.CombatProfile(Math.clamp(health,1,1_000_000),
                Math.clamp(damage,0,1_000_000),Math.clamp(speed,.01,2),Math.clamp(armor,0,1000));
        if (!saved.state().disasters().transfer(saved.state(),incident,mob.getUUID(),home,currentDay,profile)) return false;
        // Tombstone and conserved census are committed before retiring the original. A stale entity save is rejected on join.
        saved.setDirty(); mob.discard(); return true;
    }
    public static void escapeDied(ServerLevel level, UUID incident, UUID creature) {
        if (!level.getServer().isSameThread()) return;
        var saved = existingData(level.getServer()); if (saved == null) return;
        var ledger = saved.state().disasters(); long currentDay = outcomeDay(level.getServer(),saved,incident);
        boolean changed = ledger.confirmDeath(incident,creature,currentDay);
        if (changed) { ledger.refresh(saved.state(),currentDay); saved.setDirty(); }
    }
    public static void colonyThreatDied(ServerLevel level, UUID incident, UUID creature) {
        if (level.dimension() != Level.OVERWORLD || !level.getServer().isSameThread()) return;
        var saved = existingData(level.getServer()); if (saved == null) return;
        if (saved.state().disasters().combatLoss(incident,creature,outcomeDay(level.getServer(),saved,incident))) saved.setDirty();
    }
    public static void nativeResponse(MinecraftServer server, UUID incident, List<UUID> responders, boolean resolved) {
        var saved = existingData(server); if (saved == null) return;
        var ledger = saved.state().disasters(); long currentDay = outcomeDay(server,saved,incident);
        if (ledger.response(incident,responders,resolved && ledger.canResolve(saved.state(),incident),currentDay)) {
            ledger.refresh(saved.state(),currentDay); saved.setDirty();
        }
    }
    public static boolean canResolveIncident(MinecraftServer server, UUID incident) {
        if (server == null || !server.isSameThread() || server.overworld() == null) return false;
        var saved = data(server,false);
        return saved == null || saved.healthy(seed(server)) && saved.state().disasters().canResolve(saved.state(),incident);
    }
    private static MonsterSocietyState.Species species(Mob mob) {
        var key = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        String type = key.getPath().toLowerCase(Locale.ROOT);
        // Native named leaders do not describe their family in the registry path.
        if (key.getNamespace().equals("sololeveling")) {
            var named = switch (type) {
                case "beru_boss", "fire_fly" -> MonsterSocietyState.Species.INSECTOID;
                case "kamish" -> MonsterSocietyState.Species.DRAGON;
                case "kargalgan" -> MonsterSocietyState.Species.ORC;
                case "esil_radiru" -> MonsterSocietyState.Species.DEMON;
                default -> null;
            };
            if (named != null) return named;
        }
        if (type.contains("goblin")) return MonsterSocietyState.Species.GOBLIN;
        if (type.contains("orc")) return MonsterSocietyState.Species.ORC;
        if (type.contains("dragon") || type.contains("wyvern")) return MonsterSocietyState.Species.DRAGON;
        if (type.equals("ant") || type.equals("ants") || type.contains("ant_") || type.endsWith("_ant") || type.endsWith("_ants") || type.contains("insect") || type.contains("spider") || type.contains("centipede")) return MonsterSocietyState.Species.INSECTOID;
        if (type.contains("fung") || type.contains("spore") || type.contains("mushroom")) return MonsterSocietyState.Species.FUNGAL;
        if (type.contains("demon") || type.contains("devil")) return MonsterSocietyState.Species.DEMON;
        if (type.contains("undead") || type.contains("skeleton") || type.contains("zombie") || type.contains("lich")) return MonsterSocietyState.Species.UNDEAD;
        return MonsterSocietyState.Species.BEAST;
    }
    private static int projectCore(CommandSourceStack source) {
        if (!owner(source) || !(source.getEntity() instanceof ServerPlayer player)) return 0;
        String message = MonsterGuardRuntime.projectCore(player,data(source.getServer(),false));
        if (message.startsWith("Projected ")) { source.sendSuccess(() -> Component.literal(message),false); return 1; }
        source.sendFailure(Component.literal(message)); return 0;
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
        if (saved == null) { source.sendSuccess(() -> Component.literal("No monster colonies or tracked native breaches yet. Native gate escapes establish ecology through verified survivors; /hgmobs found <species> creates an owner test colony."), false); return 1; }
        if (!saved.healthy(seed(server))) { source.sendFailure(Component.literal("Monster society checkpoint is read-only or belongs to another seed.")); return 0; }
        var state = saved.state(); var summary = state.summary();
        source.sendSuccess(() -> Component.literal(difficultyDescription(state.difficulty())), false);
        source.sendSuccess(() -> Component.literal(essenceDescription(state.essenceGrowth().policy())), false);
        source.sendSuccess(() -> Component.literal("Monster ecology: " + summary.colonies() + " regions, " + summary.extinct() + " extinct, " + summary.population() + " monsters (" + state.travelingGuards() + " traveling guards, " + state.physicalGuards() + " physical guards), " + state.livingElites() + " living exceptional individuals, " + state.factionRelations() + " faction relations; day " + summary.completedDay() + (summary.pending() ? " (work pending)" : "")), false);
        source.sendSuccess(() -> Component.literal("Gate-backed crises=" + state.disasters().incidents().size()
                + " · displaced survivors=" + state.dispersedSurvivors()), false);
        for (var crisis : state.disasters().incidents().stream().limit(8).toList())
            source.sendSuccess(() -> Component.literal(crisis.name() + ": " + crisis.phase() + " · threat " + crisis.severity()
                    + " · territories=" + crisis.territories() + " · population=" + crisis.population()
                    + " · confirmed losses=" + crisis.confirmedLosses() + " · native responders=" + crisis.responders().size()),false);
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
    private static String difficultyDescription(MonsterDifficultyPolicy policy) {
        return "Monster development: " + policy.mode().label()
                + (policy.adopted() ? " · revision " + policy.revision() + " · selected after ecology day " + policy.selectedAfterDay()
                    : " · existing behavior retained until an explicit choice")
                + ". Natural governs new growth; Dynamic governs new expeditions and expansion. Existing encounters and earned abilities remain."
                + (policy.mode() == MonsterDifficultyPolicy.Mode.CATACLYSMIC_V1
                    ? " Profile v1: at most two separately paid development opportunities per day; eligible weekly elite opportunity one in six. Original costs, capacity, age and expedition cadence apply."
                    : "");
    }
    private static int difficultyStatus(CommandSourceStack source) {
        var saved = data(source.getServer(), false);
        if (saved != null && !saved.healthy(seed(source.getServer()))) {
            source.sendFailure(Component.literal("Monster society checkpoint is read-only or belongs to another seed.")); return 0;
        }
        var policy = saved == null ? MonsterDifficultyPolicy.legacy() : saved.state().difficulty();
        source.sendSuccess(() -> Component.literal(difficultyDescription(policy)), false); return 1;
    }
    private static String essenceDescription(MonsterEssenceGrowth.Policy policy) {
        return "Essence-supported growth: " + (policy.enabled() ? "enabled" : "disabled")
                + " · revision " + policy.revision()
                + (policy.adopted() ? " · selected after ecology day " + policy.selectedAfterDay() : " · no source adopted")
                + ". Profile v1: a fully recovered, unprojected Undead or Demon in a Blighted habitat can spend two surplus essence"
                + " for 15 XP in its existing progression once per native day. Natural development and monster growth must also be enabled."
                + " No mana capacity, new identity or past reward is created.";
    }
    private static int essenceStatus(CommandSourceStack source) {
        var saved = data(source.getServer(), false);
        if (saved != null && !saved.healthy(seed(source.getServer()))) {
            source.sendFailure(Component.literal("Monster society checkpoint is read-only or belongs to another seed.")); return 0;
        }
        var policy = saved == null ? MonsterEssenceGrowth.Policy.absent() : saved.state().essenceGrowth().policy();
        source.sendSuccess(() -> Component.literal(essenceDescription(policy)), false); return 1;
    }
    /** Same original integrated owner permission; a separate source option never enables general growth. */
    public static int selectEssenceGrowth(CommandSourceStack source, long expectedRevision, boolean enabled) {
        if (!owner(source) || !(source.getEntity() instanceof ServerPlayer player) || player.level().dimension() != Level.OVERWORLD) {
            source.sendFailure(Component.literal("Only the integrated world owner in the overworld can change essence growth.")); return 0;
        }
        var server = source.getServer(); long today = day(server); var existing = data(server, false);
        if (today < 0 || existing != null && !existing.healthy(seed(server))) {
            source.sendFailure(Component.literal("The original calendar and ecology must be healthy before changing essence growth.")); return 0;
        }
        if (expectedRevision != (existing == null ? 0 : existing.state().essenceGrowth().policy().revision())) {
            source.sendFailure(Component.literal("Essence growth settings changed; inspect the current revision first.")); return 0;
        }
        if (existing == null && !enabled) {
            source.sendSuccess(() -> Component.literal(essenceDescription(MonsterEssenceGrowth.Policy.absent())), false); return 1;
        }
        try {
            var saved = existing == null ? data(server, true) : existing;
            if (saved == null) throw new IllegalArgumentException("Native ecology is unavailable");
            if (saved.state().selectEssenceGrowth(expectedRevision, enabled, today)) saved.setDirty();
            source.sendSuccess(() -> Component.literal(essenceDescription(saved.state().essenceGrowth().policy())), false); return 1;
        } catch (IllegalArgumentException invalid) { source.sendFailure(Component.literal(invalid.getMessage())); return 0; }
    }
    /** Same original integrated-owner permission as colony settings; inspection never creates an ecology. */
    public static int selectDifficulty(CommandSourceStack source, long expectedRevision, MonsterDifficultyPolicy.Mode selected) {
        if (!owner(source) || !(source.getEntity() instanceof ServerPlayer player) || player.level().dimension() != Level.OVERWORLD) {
            source.sendFailure(Component.literal("Only the integrated world owner in the overworld can change monster development.")); return 0;
        }
        var server = source.getServer(); long today = day(server);
        var existing = data(server, false);
        if (today < 0 || existing != null && !existing.healthy(seed(server))) {
            source.sendFailure(Component.literal("The original calendar and ecology must be healthy before changing monster development.")); return 0;
        }
        if (selected == null || selected == MonsterDifficultyPolicy.Mode.LEGACY
                || expectedRevision != (existing == null ? 0 : existing.state().difficulty().revision())) {
            source.sendFailure(Component.literal("Monster development settings changed; inspect the current revision before choosing an explicit mode.")); return 0;
        }
        try {
            var saved = existing == null ? data(server, true) : existing;
            if (saved == null) throw new IllegalArgumentException("Native ecology is unavailable");
            if (saved.state().selectDifficulty(expectedRevision, selected, today)) saved.setDirty();
            source.sendSuccess(() -> Component.literal(difficultyDescription(saved.state().difficulty())
                    + " Individual XP still requires the separate monster-growth option; no past progress is awarded."), false);
            return 1;
        } catch (IllegalArgumentException invalid) { source.sendFailure(Component.literal(invalid.getMessage())); return 0; }
    }
    private static int found(CommandSourceStack source, MonsterSocietyState.Species species) {
        if (!owner(source) || !(source.getEntity() instanceof ServerPlayer player) || !player.level().dimension().equals(Level.OVERWORLD)) {
            source.sendFailure(Component.literal("Only the integrated world owner in the overworld can found a test colony.")); return 0;
        }
        var server = source.getServer(); var saved = data(server, true);
        if (day(server) < 0) { source.sendFailure(Component.literal("The world calendar needs recovery before a colony can be founded.")); return 0; }
        if (saved == null || !saved.healthy(seed(server))) { source.sendFailure(Component.literal("Monster society checkpoint is read-only or belongs to another seed.")); return 0; }
        try {
            var colony = saved.state().found(region(player), species, day(server)); saved.setDirty();
            source.sendSuccess(() -> Component.literal("Founded abstract " + species + " colony in " + colony.region() + ". No entities, loot or terrain changes are created."), false); return 1;
        } catch (IllegalArgumentException invalid) { source.sendFailure(Component.literal(invalid.getMessage())); return 0; }
    }
    private static int worldThreats(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var viewer=source.getPlayerOrException();
        var saved=existingData(viewer.getServer());
        var reports=saved==null?List.<WorldClassThreats.Report>of():WorldClassThreats.reports(saved.state());
        viewer.sendSystemMessage(Component.literal("[Association] World-class threats • "+reports.size()+" active witnessed incidents"));
        for(var report:reports.stream().limit(16).toList())
            viewer.sendSystemMessage(Component.literal(report.name()+" | "+report.phase().name().toLowerCase(Locale.ROOT)
                +" | origin "+report.anchor().x()+", "+report.anchor().z()+" | "+report.knownAreas()
                +" observed affected area(s) | "+report.trackedEscapes()+" tracked escapes"
                +" | God-tier coalition response requirement; no guarantee of available responders"));
        return 1;
    }
    @SubscribeEvent public static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("hunterthreats").executes(ctx->worldThreats(ctx.getSource())));
        LiteralArgumentBuilder<CommandSourceStack> found = Commands.literal("found");
        for (var species : MonsterSocietyState.Species.values()) found.then(Commands.literal(species.name().toLowerCase(Locale.ROOT)).executes(ctx -> found(ctx.getSource(), species)));
        LiteralArgumentBuilder<CommandSourceStack> difficulty = Commands.literal("difficulty").executes(ctx -> difficultyStatus(ctx.getSource()));
        for (var mode : MonsterDifficultyPolicy.Mode.values()) if (mode != MonsterDifficultyPolicy.Mode.LEGACY)
            difficulty.then(Commands.literal(mode.command())
                    .then(Commands.argument("revision", com.mojang.brigadier.arguments.LongArgumentType.longArg(0))
                            .executes(ctx -> selectDifficulty(ctx.getSource(), com.mojang.brigadier.arguments.LongArgumentType.getLong(ctx, "revision"), mode))));
        LiteralArgumentBuilder<CommandSourceStack> essence = Commands.literal("essence").executes(ctx -> essenceStatus(ctx.getSource()));
        for (boolean enabled : new boolean[]{true, false})
            essence.then(Commands.literal(enabled ? "enable" : "disable")
                    .then(Commands.argument("revision", com.mojang.brigadier.arguments.LongArgumentType.longArg(0))
                            .executes(ctx -> selectEssenceGrowth(ctx.getSource(), com.mojang.brigadier.arguments.LongArgumentType.getLong(ctx, "revision"), enabled))));
        event.getDispatcher().register(Commands.literal("hgmobs").requires(MonsterSocietyServer::owner)
                .then(Commands.literal("status").executes(ctx -> status(ctx.getSource())))
                .then(Commands.literal("project").executes(ctx -> project(ctx.getSource())))
                .then(Commands.literal("core").executes(ctx -> projectCore(ctx.getSource()))).then(found).then(difficulty).then(essence));
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        var server = event.getServer(); if (server.overworld() == null) return;
        var saved = data(server, false);
        MonsterGuardRuntime.tick(server,saved);
        if (saved != null && saved.healthy(seed(server))) {
            long today = day(server);
            if (today >= 0 && saved.state().advance(today,16,com.huntersandgates.evolution.EvolutionPolicyServer.monsterGrowthEnabled(server)) != 0) saved.setDirty();
            if (server.overworld().getGameTime() % 20 == 0) {
                if (today >= 0 && saved.state().disasters().refresh(saved.state(),today)) saved.setDirty();
                MonsterCivilDefense.tick(server,saved.state());
            }
        }
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { MonsterGuardRuntime.stopped(event.getServer()); MonsterCivilDefense.stopped(event.getServer()); ACTIVE.remove(event.getServer()); }
}
