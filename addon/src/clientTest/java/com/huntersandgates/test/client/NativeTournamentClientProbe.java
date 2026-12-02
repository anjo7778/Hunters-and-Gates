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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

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

    private NativeTournamentClientProbe() {}
    public static UUID arenaId() { return arena; }
    public static UUID eventId() { return event; }
    public static BlockPos pad() { return pad; }
    public static Vec3 observation() { return observation; }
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
        var assessment = TournamentService.action(player, "tournament_assess", "", "");
        require(assessment.ok(), "Tournament assessment fixture failed: " + assessment.message());
        // Keep the automatic proposal scheduler from racing this deliberately manual
        // organizer walkthrough between its real client packets.
        TournamentService.data(player.server).state().recordOffer(
                Math.max(0, HunterSocietySavedData.get(player.server.overworld()).getSimulationCycle()));
        evidence.put("fixture", "Dedicated flat pad inside the existing licensed residence; citizenship preserved and equipment temporarily replaced with the native Hunter Tablet. Arena/event construction, entry and withdrawal use real client packets.");
        evidence.put("license_country", registration.country());
        evidence.put("venue_country", countries.countryAt(pad.getX(), pad.getZ()));
        evidence.put("pad", java.util.List.of(pad.getX(), pad.getY(), pad.getZ()));
        evidence.put("wallet_before", wallet);
        require(!player.isCreative() && !player.isSpectator() && player.isAlive(), "Tournament fixture must remain a living survival Hunter");
        String issue = TournamentSuppression.equipmentIssue(player, Rank.E);
        require(issue.isEmpty(), "Tournament fixture preflight rejected: " + issue + "; effects=" + player.getActiveEffects());
        evidence.put("entry_preflight", true);
    }

    public static void arenaBuilt(ServerPlayer player) {
        Row row = TournamentService.rows(player).stream().filter(r -> r.title().contains("Client Circuit")
                        && r.actions().stream().anyMatch(a -> a.verb().equals("tournament_create")))
                .findFirst().orElseThrow(() -> new IllegalStateException("The arena construction packet produced no usable organizer record"));
        arena = UUID.fromString(row.id());
        evidence.put("arena_uuid", arena.toString()); evidence.put("arena_packet", true);
    }

    public static void viewArena(ServerPlayer player) {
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
        observation = Vec3.atBottomCenterOf(observationPlatform.above());
        require(TournamentArena.safeSpot(level, observation)
                        && !TournamentArena.bounds(actual).contains(observation),
                "The camera needs supported ground outside the protected venue");
        Vec3 aim = Vec3.atBottomCenterOf(pad).subtract(observation.add(0, player.getEyeHeight(), 0));
        float viewYaw = (float) Math.toDegrees(Math.atan2(-aim.x, aim.z));
        float viewPitch = (float) -Math.toDegrees(Math.atan2(aim.y, Math.sqrt(aim.x * aim.x + aim.z * aim.z)));
        player.connection.teleport(observation.x, observation.y, observation.z, viewYaw, viewPitch);
        player.setDeltaMovement(Vec3.ZERO); player.fallDistance = 0;
        evidence.put("physical_venue_ready", true);
    }

    public static void returnFromArenaView(ServerPlayer player) {
        player.connection.teleport(pad.getX() + .5, pad.getY(), pad.getZ() + .5, 0, 0);
        player.setDeltaMovement(Vec3.ZERO); player.fallDistance = 0;
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++)
            player.serverLevel().setBlockAndUpdate(observationPlatform.offset(x, 0, z), Blocks.AIR.defaultBlockState());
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
        evidence.put("enter_packet", true);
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

    private static Row eventRow(ServerPlayer player) {
        return TournamentService.rows(player).stream().filter(r -> r.id().equals(event.toString()))
                .findFirst().orElseThrow(() -> new IllegalStateException("Actual tournament record is unavailable"));
    }
    private static void require(boolean valid, String message) { if (!valid) throw new IllegalStateException(message); }
}
