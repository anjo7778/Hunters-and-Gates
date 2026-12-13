package com.huntersandgates.test.client;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.platform.HumanPotential.Rank;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.network.SocietyView.Row;
import com.huntersandgates.tournament.TournamentArena;
import com.huntersandgates.tournament.TournamentService;
import com.huntersandgates.tournament.TournamentState;
import com.huntersandgates.tournament.TournamentSuppression;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.solocraft.api.HunterMana;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.util.TemporaryStatBonusManager;

/** Disposable flat-world pad; arena construction and entry still use authenticated client buttons. */
public final class NativeTournamentClientProbe {
    private static final EquipmentSlot[] SLOTS = { EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND,
            EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD };
    private static final Map<EquipmentSlot, ItemStack> equipment = new EnumMap<>(EquipmentSlot.class);
    private static final Map<String, Object> evidence = new LinkedHashMap<>();
    private static Vec3 previous;
    private static float yaw, pitch;
    private static long wallet;
    private static UUID arena, event;
    private static BlockPos pad, observationPlatform;
    private static Vec3 observation;
    private static ServerPlayer arenaObserver;
    private static final java.util.function.Consumer<net.neoforged.neoforge.event.entity.living.LivingFallEvent> ARENA_FALL = NativeTournamentClientProbe::observeArenaFall;
    private static UUID clientLease;
    private static double uncappedMana, uncappedIntelligence;
    private static Tag previousManaRefresh;
    private static final double SPENT_MANA = 275;
    private static final ResourceLocation LEASE_MOVEMENT = ResourceLocation.fromNamespaceAndPath("huntersgates_test", "client_lease_movement");

    private NativeTournamentClientProbe() {}
    public static UUID arenaId() { return arena; }
    public static UUID eventId() { return event; }
    public static BlockPos pad() { return pad; }
    public static Vec3 observation() { return observation; }
    public static BlockPos observationPlatform() { return observationPlatform; }
    public static UUID clientLease() { return clientLease; }
    public static double uncappedMana() { return uncappedMana; }
    public static double uncappedIntelligence() { return uncappedIntelligence; }
    public static double spentMana() { return SPENT_MANA; }
    public static Map<String, Object> evidence() { return Map.copyOf(evidence); }

    public static void prepare(ServerPlayer player) {
        previous = player.position(); yaw = player.getYRot(); pitch = player.getXRot();
        wallet = PlayerGuildFunds.balance(player);
        PowerCombat.clear(player);
        for (var slot : SLOTS) {
            equipment.put(slot, player.getItemBySlot(slot).copy());
            player.setItemSlot(slot, ItemStack.EMPTY);
        }
        player.setItemSlot(EquipmentSlot.MAINHAND,
                new ItemStack(com.nexshey.huntersociety.registry.HunterSocietyItems.HUNTER_TABLET.get()));
        var registration = SocietyServices.state(player.server).civic().registration(player.getUUID());
        require(registration != null, "The real Association widget must register the player before the tournament fixture");
        var countries = CountryServer.data(player.server).state();
        var bounds = countries.country(registration.country()).bounds();
        // The earlier migration walkthrough changes residence while preserving
        // nationality. Use that existing license's country instead of moving or
        // rewriting citizenship to accommodate a hardcoded venue.
        pad = new BlockPos(bounds.minX() + 160, 81, bounds.minZ() + 160);
        require(bounds.containsFootprint(pad.getX(), pad.getZ(), 32), "The observation pad must fit the licensed country");
        var level = player.serverLevel();
        level.getEntitiesOfClass(LivingEntity.class, new AABB(Vec3.atLowerCornerOf(pad.offset(-22, -2, -22)),
                        Vec3.atLowerCornerOf(pad.offset(23, 8, 23))), e -> e != player)
                .forEach(net.minecraft.world.entity.Entity::discard);
        for (int x = pad.getX() - 20; x <= pad.getX() + 20; x++) for (int z = pad.getZ() - 20; z <= pad.getZ() + 20; z++) {
            // Setting blocks is limited to this explicitly disposable fixture.
            level.getChunkAt(new BlockPos(x, pad.getY() - 1, z));
            level.setBlockAndUpdate(new BlockPos(x, pad.getY() - 1, z), Blocks.SMOOTH_STONE.defaultBlockState());
            for (int y = pad.getY(); y <= pad.getY() + 7; y++) level.setBlockAndUpdate(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
        }
        player.connection.teleport(pad.getX() + .5, pad.getY(), pad.getZ() + .5, 0, 0);
        player.setDeltaMovement(Vec3.ZERO); player.fallDistance = 0;
        // The ability gallery assigns a class directly and intentionally has no
        // native evaluated rank. Give this disposable entrant a coherent S-rank
        // fixture before its real Association assessment and open-E entry.
        var nativeState = player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null).orElseThrow();
        nativeState.HunterRank = 6; nativeState.prevRank = 6; nativeState.rankingnum = 6;
        nativeState.ranking = net.solocraft.util.HunterEvaluationRules.rankName(6);
        nativeState.syncPlayerVariables(player);
        var assessment = TournamentService.action(player, "tournament_assess", "", "");
        require(assessment.ok(), "Tournament assessment fixture failed: " + assessment.message());
        recordRanks(player, "prepared_ranks");
        // Keep the automatic proposal scheduler from racing this deliberately manual
        // organizer walkthrough between its real client packets.
        TournamentService.data(player.server).state().recordOffer(
                Math.max(0, HunterSocietySavedData.get(player.server.overworld()).getSimulationCycle()));
        evidence.put("fixture", "Dedicated flat pad inside the existing licensed residence; citizenship preserved, explicit native S-rank test entrant assessed through the real Association service, and equipment temporarily replaced with the native Hunter Tablet. Arena/event construction, entry and withdrawal use real client packets.");
        evidence.put("license_country", registration.country());
        evidence.put("venue_country", countries.countryAt(pad.getX(), pad.getZ()));
        evidence.put("pad", java.util.List.of(pad.getX(), pad.getY(), pad.getZ()));
        evidence.put("wallet_before", wallet);
        require(!player.isCreative() && !player.isSpectator() && player.isAlive(), "Tournament fixture must remain a living survival Hunter");
        evidence.put("carried_native_effects", player.getActiveEffects().stream().map(Object::toString).toList());
    }

    public static boolean priorCombatEffectsExpired(ServerPlayer player) {
        // The preceding real NPC squad may have applied a short native Strength
        // buff. Let that effect finish normally; tournament admission must retain
        // its real prohibition against carrying a precast combat effect inside.
        String issue = TournamentSuppression.equipmentIssue(player, Rank.E);
        if (issue.equals("Wait for active potions and power effects to end before entering a tournament.")) return false;
        require(issue.isEmpty(), "Tournament fixture preflight rejected: " + issue + "; effects=" + player.getActiveEffects());
        evidence.put("entry_preflight", true);
        evidence.put("prior_native_effects_expired", true);
        return true;
    }

    public static void arenaBuilt(ServerPlayer player) {
        Row row = TournamentService.rows(player).stream().filter(r -> r.title().contains("Client Circuit")
                        && r.actions().stream().anyMatch(a -> a.verb().equals("tournament_create")))
                .findFirst().orElseThrow(() -> new IllegalStateException("The arena construction packet produced no usable organizer record"));
        arena = UUID.fromString(row.id());
        evidence.put("arena_uuid", arena.toString()); evidence.put("arena_packet", true);
    }

    public static void prepareArenaView(ServerPlayer player) {
        var actual = TournamentService.data(player.server).state().arenaSite(arena).arena();
        require(TournamentArena.ready(player.serverLevel(), actual), "The packet-built physical venue must pass its real survey");
        observationPlatform = pad.offset(20, 17, 24);
        var level = player.serverLevel();
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            BlockPos position = observationPlatform.offset(x, 0, z);
            level.getChunkAt(position);
            require(level.getBlockState(position).isAir(), "The test observation platform must not replace an existing block");
            level.setBlockAndUpdate(position, Blocks.SMOOTH_STONE.defaultBlockState());
        }
        // Stand at the supported near corner so the platform itself does not
        // obscure the venue in the downward-looking first-person frame.
        observation = new Vec3(observationPlatform.getX() - .65, observationPlatform.getY() + 1,
                observationPlatform.getZ() - .65);
        require(TournamentArena.safeSpot(level, observation)
                        && !TournamentArena.bounds(actual).contains(observation),
                "The camera needs supported ground outside the protected venue");
    }

    public static void viewArena(ServerPlayer player) {
        require(observation != null && TournamentArena.safeSpot(player.serverLevel(), observation),
                "The original observation platform remains supported immediately before transfer");
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++)
            require(player.serverLevel().getBlockState(observationPlatform.offset(x, 0, z)).is(Blocks.SMOOTH_STONE),
                    "Every original observation support block remains present immediately before transfer");
        closeArenaObservation();
        arenaObserver = player;
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                net.neoforged.bus.api.EventPriority.LOWEST, false,
                net.neoforged.neoforge.event.entity.living.LivingFallEvent.class, ARENA_FALL);
        Vec3 aim = Vec3.atBottomCenterOf(pad).subtract(observation.add(0, player.getEyeHeight(), 0));
        float viewYaw = (float) Math.toDegrees(Math.atan2(-aim.x, aim.z));
        float viewPitch = (float) -Math.toDegrees(Math.atan2(aim.y, Math.sqrt(aim.x * aim.x + aim.z * aim.z)));
        player.connection.teleport(observation.x, observation.y, observation.z, viewYaw, viewPitch);
        player.setDeltaMovement(Vec3.ZERO); player.fallDistance = 0;
        evidence.put("physical_venue_ready", true);
    }

    public static void returnFromArenaView(ServerPlayer player) {
        closeArenaObservation();
        player.connection.teleport(pad.getX() + .5, pad.getY(), pad.getZ() + .5, 0, 0);
        player.setDeltaMovement(Vec3.ZERO); player.fallDistance = 0;
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++)
            player.serverLevel().setBlockAndUpdate(observationPlatform.offset(x, 0, z), Blocks.AIR.defaultBlockState());
    }

    /** Failure-only facts from the actual fall owner; never cancels or changes damage. */
    private static void observeArenaFall(net.neoforged.neoforge.event.entity.living.LivingFallEvent event) {
        var player = arenaObserver;
        if (player == null || event.getEntity() != player || event.getDistance() < 3) return;
        var facts = new LinkedHashMap<String, Object>();
        facts.put("native_distance", event.getDistance()); facts.put("native_damage_multiplier", event.getDamageMultiplier());
        facts.put("position", java.util.List.of(player.getX(), player.getY(), player.getZ()));
        facts.put("velocity", player.getDeltaMovement().toString()); facts.put("fall_distance", player.fallDistance);
        facts.put("health_before_fall", player.getHealth()); facts.put("on_ground", player.onGround());
        facts.put("no_gravity", player.isNoGravity()); facts.put("no_physics", player.noPhysics);
        facts.put("observation", observation.toString()); facts.put("game_tick", player.level().getGameTime());
        var blocks = new LinkedHashMap<String, String>();
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            var position = observationPlatform.offset(x, 0, z);
            blocks.put(x + "," + z, player.serverLevel().hasChunkAt(position)
                    ? player.level().getBlockState(position).toString() : "unloaded");
        }
        facts.put("actual_platform_blocks", blocks);
        evidence.put("last_observation_platform_fall", Map.copyOf(facts));
        com.mojang.logging.LogUtils.getLogger().info("HG_TOURNAMENT_OBSERVATION_FALL {}", new com.google.gson.Gson().toJson(facts));
    }

    public static void closeArenaObservation() {
        if (arenaObserver != null) net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(ARENA_FALL);
        arenaObserver = null;
    }

    public static void created(ServerPlayer player) {
        var state = TournamentService.data(player.server).state();
        var site = state.arenaSite(arena);
        event = state.events().stream().filter(e -> e.status() == TournamentState.Status.ENROLLMENT
                        && e.rules().kind() == TournamentState.Kind.TRAINING && e.arena().equals(site.arena()))
                .map(TournamentState.Event::id).findFirst()
                .orElseThrow(() -> new IllegalStateException("The event creation packet produced no training event at this venue"));
        require(eventRow(player).actions().stream().anyMatch(a -> a.verb().equals("tournament_enter")),
                "The created training event did not publish its entry action");
        require(!event.equals(arena), "Arena and event must have distinct actual identities");
        var created = state.event(event);
        var registered = SocietyServices.state(player.server).civic().registration(player.getUUID());
        require(registered != null && registered.country() == created.rules().country(),
                "The actual training event must be in the participant's existing licensed residence");
        String issue = TournamentSuppression.equipmentIssue(player, created.rules().cap());
        require(issue.isEmpty(), "The actual event preflight rejected the fixture: " + issue);
        evidence.put("event_uuid", event.toString()); evidence.put("create_packet", true);
    }

    public static void entered(ServerPlayer player) {
        require(eventRow(player).actions().stream().anyMatch(a -> a.verb().equals("tournament_withdraw")),
                "The authenticated entry packet did not enroll this player");
        require(PlayerGuildFunds.balance(player) == wallet, "Training entry created or consumed prize money");
        recordRanks(player, "entered_ranks");
        evidence.put("enter_packet", true);
    }

    private static void recordRanks(ServerPlayer player, String stage) {
        var nativeState = player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null).orElseThrow();
        var registered = SocietyServices.state(player.server).civic().registration(player.getUUID());
        require(!nativeState.Player && nativeState.Level == 1,
                "Tournament entry requires the original level-one non-System fixture at " + stage
                        + ", got level " + nativeState.Level + ", System=" + nativeState.Player);
        String actual = com.huntersandgates.integration.NativeHunterAccess.rank(player);
        require(registered != null && actual.equals("S") && registered.rank().equals("S")
                        && nativeState.HunterRank == 6 && nativeState.prevRank == 6 && nativeState.rankingnum == 6,
                "The higher-ranked fixture must retain matching native and assessed S ranks at " + stage
                        + ": native=" + actual + ", civic=" + (registered == null ? "absent" : registered.rank()));
        evidence.put(stage, Map.of("actual_rank", actual, "registered_rank", registered.rank(),
                "hunter_rank", nativeState.HunterRank, "previous_rank", nativeState.prevRank,
                "rank_number", nativeState.rankingnum, "level", nativeState.Level, "system_player", nativeState.Player));
    }

    public static void withdrawn(ServerPlayer player) {
        require(eventRow(player).actions().stream().noneMatch(a -> a.verb().equals("tournament_withdraw")),
                "The authenticated withdrawal packet retained this player's enrollment");
        require(PlayerGuildFunds.balance(player) == wallet, "Training entry and withdrawal changed the native wallet");
        evidence.put("withdraw_packet", true); evidence.put("wallet_after", PlayerGuildFunds.balance(player));
        for (var slot : SLOTS) player.setItemSlot(slot, equipment.get(slot).copy());
        equipment.clear();
        player.connection.teleport(previous.x, previous.y, previous.z, yaw, pitch);
        player.setDeltaMovement(Vec3.ZERO); player.fallDistance = 0;
    }

    /** A separate packet probe; bout outcomes are exercised by the native server suite.
     * Equip the final neutral loadout before waiting for weapon passives to expire:
     * otherwise the previous equipment can continually refresh those effects. */
    public static void prepareClientLease(ServerPlayer player){
        require(equipment.isEmpty() && !TournamentSuppression.limited(player), "The UI walkthrough must finish before the isolated lease probe");
        // A prior weapon can affect the uncapped maximum. Keep this reading for
        // diagnosis, but compare clear against the very same neutral loadout.
        evidence.put("before_neutral", Map.of("maximum_mana",HunterMana.maximum(player),
                "effective_intelligence",TemporaryStatBonusManager.effectiveIntelligence(player)));
        for (var slot : SLOTS) {
            equipment.put(slot, player.getItemBySlot(slot).copy());
            player.setItemSlot(slot, ItemStack.EMPTY);
        }
        player.setItemSlot(EquipmentSlot.MAINHAND,
                new ItemStack(com.nexshey.huntersociety.registry.HunterSocietyItems.HUNTER_TABLET.get()));
        evidence.put("lease_initial_effects",player.getActiveEffects().stream().map(effect->
                String.valueOf(net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.getKey(effect.getEffect().value()))
                +":"+effect.getDuration()).toList());
    }
    public static boolean leaseEffectsSettled(ServerPlayer player){
        String issue=TournamentSuppression.equipmentIssue(player,Rank.E);
        evidence.put("lease_wait_issue",issue);
        return issue.isEmpty();
    }
    public static void measureNeutral(ServerPlayer player) {
        require(!equipment.isEmpty() && !TournamentSuppression.limited(player)
                && TournamentSuppression.equipmentIssue(player, Rank.E).isEmpty(), "Neutral baseline requires settled gear");
        uncappedMana = HunterMana.maximum(player);
        uncappedIntelligence = TemporaryStatBonusManager.effectiveIntelligence(player);
        require(uncappedMana > 1000 && uncappedIntelligence > 5, "The client lease fixture needs its existing above-cap native stats");
        evidence.put("uncapped_mana", uncappedMana);
        evidence.put("uncapped_intelligence", uncappedIntelligence);
    }

    public static void beginClientLease(ServerPlayer player) {
        require(Math.abs(HunterMana.maximum(player)-uncappedMana)<.001
                        && Math.abs(TemporaryStatBonusManager.effectiveIntelligence(player)-uncappedIntelligence)<.001,
                "The neutral server baseline changed before the original lease");
        require(!equipment.isEmpty() && !TournamentSuppression.limited(player), "Neutral loadout must be prepared before issuing the isolated lease");
        require(TournamentSuppression.equipmentIssue(player,Rank.E).isEmpty(),"Native admission requirements are not settled");
        var movement = player.getAttribute(Attributes.MOVEMENT_SPEED);
        require(movement.getModifier(LEASE_MOVEMENT) == null, "The isolated movement fixture must not replace another modifier");
        movement.addTransientModifier(new AttributeModifier(LEASE_MOVEMENT, .5, AttributeModifier.Operation.ADD_VALUE));
        var stored = player.getPersistentData().get("cd_mana_refresh");
        previousManaRefresh = stored == null ? null : stored.copy();
        player.getPersistentData().putLong("cd_mana_refresh", player.level().getGameTime() + 1200);
        var nativeState = player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null).orElseThrow();
        nativeState.MP = SPENT_MANA; nativeState.syncPlayerVariables(player);
        clientLease = UUID.randomUUID();
        require(TournamentSuppression.begin(player, Rank.E, clientLease), "The actual server must admit the isolated E lease");
        require(HunterMana.current(player) == SPENT_MANA, "Applying the client synchronization probe cannot restore spent mana");
        evidence.put("client_lease_fixture", "Actual server begin/end with real network packets; native regeneration deadline temporarily paused; no direct client state assignment.");
        evidence.put("client_match_uuid", clientLease.toString());
        evidence.put("spent_mana", SPENT_MANA);
    }

    public static void clientLeaseApplied(double maximum, double intelligence, double hudMaximum, double mana, double speed) {
        require(maximum <= 1000 && intelligence <= 5 && hudMaximum <= 1000 && mana == SPENT_MANA && speed <= .12001,
                "Real client native APIs, HUD capacity and synchronized speed must retain the E division after a native refresh interval");
        evidence.put("client_cap_packet", true);
        evidence.put("limited_client", Map.of("maximum_mana", maximum, "effective_intelligence", intelligence,
                "hud_mana", hudMaximum, "mana", mana, "speed", speed));
    }

    public static void endClientLease(ServerPlayer player) {
        require(clientLease.equals(TournamentSuppression.matchId(player)), "The same server-owned client probe lease must end");
        TournamentSuppression.end(player);
        evidence.put("clear_server", Map.of("maximum_mana",HunterMana.maximum(player),
                "effective_intelligence",TemporaryStatBonusManager.effectiveIntelligence(player),
                "mana",HunterMana.current(player),"speed",player.getAttributeValue(Attributes.MOVEMENT_SPEED)));
        require(HunterMana.current(player) == SPENT_MANA, "Ending the server lease must not refill native mana");
    }

    public static void clientLeaseCleared(double maximum, double intelligence, double hudMaximum, double mana, double speed) {
        require(Math.abs(maximum - uncappedMana) < .001 && Math.abs(intelligence - uncappedIntelligence) < .001
                        && Math.abs(hudMaximum - uncappedMana) < .001 && mana == SPENT_MANA && speed > .12,
                "Clearing the real client lease must restore native maxima and stats without refilling spent mana");
        evidence.put("client_clear_packet", true);
        evidence.put("restored_client", Map.of("maximum_mana", maximum, "effective_intelligence", intelligence,
                "hud_mana", hudMaximum, "mana", mana, "speed", speed));
    }

    public static void finishClientLeaseProbe(ServerPlayer player) {
        require(!TournamentSuppression.limited(player) && HunterMana.current(player) == SPENT_MANA,
                "Client probe cleanup must leave the real server lease cleared and spent mana unchanged");
        player.getAttribute(Attributes.MOVEMENT_SPEED).removeModifier(LEASE_MOVEMENT);
        for (var slot : SLOTS) player.setItemSlot(slot, equipment.get(slot).copy());
        equipment.clear();
        if (previousManaRefresh == null) player.getPersistentData().remove("cd_mana_refresh");
        else player.getPersistentData().put("cd_mana_refresh", previousManaRefresh);
        previousManaRefresh = null;
    }

    /** The later reconnect cast owns its own funding, after the no-refill proof is complete. */
    public static void reconnectCombatReady(ServerPlayer player) {
        require(Boolean.TRUE.equals(evidence.get("client_cap_packet"))
                        && Boolean.TRUE.equals(evidence.get("client_clear_packet"))
                        && !TournamentSuppression.limited(player) && equipment.isEmpty()
                        && player.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(LEASE_MOVEMENT) == null
                        && HunterMana.current(player) == SPENT_MANA,
                "Independent reconnect combat cannot refill before the real limiter proof and its cleanup finish");
        evidence.put("reconnect_refill_after_proof", true);
    }

    private static Row eventRow(ServerPlayer player) {
        return TournamentService.rows(player).stream().filter(r -> r.id().equals(event.toString()))
                .findFirst().orElseThrow(() -> new IllegalStateException("Actual tournament record is unavailable"));
    }
    private static void require(boolean valid, String message) { if (!valid) throw new IllegalStateException(message); }
}
