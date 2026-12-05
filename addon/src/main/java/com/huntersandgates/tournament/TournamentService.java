package com.huntersandgates.tournament;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.evolution.time.CalendarLocalTime;
import com.huntersandgates.evolution.time.CalendarPosition;
import com.huntersandgates.evolution.time.CalendarPreferencesServer;
import com.huntersandgates.evolution.time.LivingTimeServer;
import com.huntersandgates.evolution.time.LivingTimeSettings;
import com.huntersandgates.platform.HumanPotential.Rank;
import com.huntersandgates.platform.EntityDepartureCleanup;
import com.huntersandgates.mixin.TournamentProjectileOwnerAccess;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.society.network.SocietyView;
import com.huntersandgates.society.network.SocietyDirectory;
import com.huntersandgates.society.network.SocietyDirectory.Section;
import com.huntersandgates.tournament.TournamentState.*;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/** Authoritative physical bouts. UI requests never supply winners, scores, ranks, resources or eligibility. */
public final class TournamentService {
    public record Result(boolean ok, String message) {}
    private static final String RETURN = "huntersgates:tournament_return";
    private static final Map<MinecraftServer, TournamentSavedData> DATA = new WeakHashMap<>();
    private static final Map<MinecraftServer, Map<UUID, Bout>> BOUTS = new WeakHashMap<>();
    private static final Map<MinecraftServer, Map<UUID, Long>> NEXT = new WeakHashMap<>();
    private static final Map<MinecraftServer, Map<UUID, CalendarObservation>> ANNUAL_CLOCKS = new WeakHashMap<>();
    private record CalendarObservation(UUID epoch, long revision, LivingTimeSettings settings, CalendarPosition position, long gameTime) {}
    private static final Map<LivingEntity, Recovery> RECOVERY = new WeakHashMap<>();
    private static final Map<LivingEntity, Arena> SPECTATORS = new WeakHashMap<>();
    private record DepartingProjectile(Projectile projectile, LivingEntity actor, Entity nativeOwner) {}
    private static final Map<Projectile, DepartingProjectile> DEPARTING_PROJECTILES = new java.util.IdentityHashMap<>();
    private record Recovery(Arena arena, long until, float ceiling) {}
    private static final class Bout {
        final UUID event, match, firstId, secondId;
        final LivingEntity first, second;
        final Arena arena;
        final long started;
        final float firstHealth, secondHealth;
        double firstDamage, secondDamage;
        boolean contested;
        Bout(Event event, Match match, LivingEntity first, LivingEntity second, long now) {
            this.event = event.id(); this.match = match.id(); this.firstId = match.first(); this.secondId = match.second();
            this.first = first; this.second = second; this.arena = event.arena(); this.started = now;
            firstHealth = first.getHealth(); secondHealth = second.getHealth();
        }
        boolean contains(Entity entity) { return entity == first || entity == second; }
        LivingEntity other(Entity entity) { return entity == first ? second : entity == second ? first : null; }
        UUID identity(Entity entity) { return entity == first ? firstId : entity == second ? secondId : null; }
    }
    private TournamentService() {}
    private static boolean society() { return ModList.get().isLoaded("hunter_society"); }
    public static TournamentSavedData data(MinecraftServer server) {
        CountryServer.requireThread(server);
        var existing = DATA.get(server); if (existing != null) return existing;
        var storage = server.overworld().getDataStorage();
        var factory = new SavedData.Factory<TournamentSavedData>(() -> new TournamentSavedData(new TournamentState()), TournamentSavedData::load, null);
        var saved = storage.get(factory, TournamentSavedData.NAME);
        if (saved == null) {
            if (Files.exists(server.getWorldPath(LevelResource.ROOT).resolve("data").resolve(TournamentSavedData.NAME + ".dat")))
                saved = TournamentSavedData.unreadableFile();
            else { saved = new TournamentSavedData(new TournamentState()); storage.set(TournamentSavedData.NAME, saved); }
        }
        DATA.put(server, saved);
        if (saved.healthy()) {
            // A server restart cannot recreate a half-completed fight or award a guessed result.
            for (Event event : saved.state().events()) if (event.status() == Status.RUNNING)
                if (saved.state().cancel(event.id(), Math.max(server.overworld().getGameTime(), event.startedTick()))) saved.setDirty();
        }
        return saved;
    }
    public static long revision(MinecraftServer server) { var saved = data(server); return saved.healthy() ? saved.state().revision() : 0; }
    private static long now(MinecraftServer server) { return Math.max(0, server.overworld().getGameTime()); }
    private static long cycle(MinecraftServer server) { return society() ? TournamentSocietyBridge.cycle(server) : now(server) / 24000; }
    private static Result ok(String message) { return new Result(true, message); }
    private static Result no(String message) { return new Result(false, message); }
    private static UUID uuid(String text) {
        try { return UUID.fromString(text); } catch (IllegalArgumentException invalid) { throw new IllegalArgumentException("Choose the full event or Hunter identifier shown in Tournaments."); }
    }
    private static void owner(ServerPlayer player) {
        if (!CountryServer.canEdit(player)) throw new IllegalArgumentException("Only this world's owner may build venues or change event policies.");
    }
    public static Result action(ServerPlayer player, String verb, String target, String value) {
        CountryServer.requireThread(player.server);
        if (!society()) return no("Hunter Society is required for official tournament registration.");
        var saved = data(player.server); if (!saved.healthy()) return no("Tournament records are unreadable and preserved. Competitions are paused.");
        if (!player.isAlive() || player.isRemoved() || EntityDepartureCleanup.pending(player)) return no("Return to active play before using tournament services.");
        var state = saved.state(); long before = state.revision();
        try {
            Result result = switch (verb) {
                case "tournament_status" -> ok(status(player, state));
                case "tournament_assess" -> {
                    if (TournamentSuppression.limited(player)) yield no("Leave the active bout before an unsuppressed rank assessment.");
                    String assessment = TournamentSocietyBridge.assess(player);
                    yield TournamentSocietyBridge.activeLicense(player) ? ok(assessment) : no(assessment);
                }
                case "tournament_conceal" -> {
                    boolean conceal = value.isBlank() ? !TournamentSocietyBridge.concealed(player) : bool(value);
                    yield ok(TournamentSocietyBridge.conceal(player, conceal));
                }
                case "tournament_enter" -> enrollPlayer(player, state, uuid(target));
                case "tournament_withdraw" -> state.withdraw(uuid(target), player.getUUID())
                        ? ok("Entry withdrawn before the draw. No result or reward was created.") : no("Only an unstarted entry can be withdrawn. Use Surrender in an active bout.");
                case "tournament_surrender" -> surrender(player, Outcome.SURRENDER);
                case "tournament_limiter_release" -> surrender(player, Outcome.DISQUALIFICATION);
                case "tournament_spectate" -> spectate(player, state.event(uuid(target)));
                case "tournament_leave" -> leave(player);
                case "tournament_claim" -> claim(player, state, uuid(target));
                case "tournament_fund" -> fund(player, state, uuid(target), Long.parseLong(value.strip()));
                case "tournament_arena_list" -> ok(state.arenas().isEmpty() ? "No venues yet. Use Build arena on a flat 27 × 27 field."
                        : String.join("\n", state.arenas().stream().map(a -> a.name() + " — " + a.id() + " at " + a.arena().x() + ", " + a.arena().y() + ", " + a.arena().z()).toList()));
                case "tournament_arena_create" -> { owner(player); yield createArena(player, state, value); }
                case "tournament_create" -> { owner(player); yield create(player, state, target, value); }
                case "tournament_annual" -> { owner(player); yield configureAnnual(player, state, target, value); }
                case "tournament_annual_disable" -> {
                    owner(player); ArenaSite site = venue(player, state, target);
                    if (site == null) yield no("Choose an existing registered venue.");
                    state.disableAnnual(site.id());
                    var observations = ANNUAL_CLOCKS.get(player.server);
                    if (observations != null) observations.remove(site.id());
                    yield ok("Annual date disabled for " + site.name() + ". Original events and occurrence receipts are retained.");
                }
                case "tournament_start" -> { owner(player); yield start(player.server, uuid(target)); }
                case "tournament_enroll" -> { owner(player); yield enrollNpc(player.server, state, uuid(target), uuid(value)); }
                case "tournament_enroll_selected" -> {
                    owner(player);
                    yield enrollSelectedNpc(player, state, target, value);
                }
                case "tournament_frequency" -> {
                    owner(player); state.configure(state.enabled(), Integer.parseInt(value.strip()));
                    yield ok("NPC event proposals now occur every " + state.eventIntervalDays() + " society days at available loaded venues.");
                }
                case "tournament_enabled" -> {
                    owner(player); boolean enabled = value.isBlank() ? !state.enabled() : bool(value);
                    state.configure(enabled, state.eventIntervalDays());
                    if (!enabled) for (Event event : state.events()) if (event.active()) cancel(player.server, event.id());
                    yield ok(enabled ? "Tournament scheduling enabled." : "Competitions paused; active bouts ended safely and unused prize escrow is refundable.");
                }
                default -> no("Unknown tournament action.");
            };
            return result;
        } catch (IllegalArgumentException | IllegalStateException invalid) {
            return no(invalid.getMessage() == null ? "That tournament request is invalid." : invalid.getMessage());
        } finally { if (state.revision() != before) saved.setDirty(); }
    }
    private static boolean bool(String value) {
        if (!value.equalsIgnoreCase("true") && !value.equalsIgnoreCase("false")) throw new IllegalArgumentException("Choose true or false.");
        return Boolean.parseBoolean(value);
    }
    private static String status(ServerPlayer player, TournamentState state) {
        Event entered = state.activeEvent(player.getUUID());
        return "Tournaments: " + (state.enabled() ? "enabled" : "paused") + "; season " + (cycle(player.server) / TournamentState.SEASON_DAYS + 1)
                + "; " + state.arenas().size() + " venues. " + (entered == null ? "You are not entered." : "Your event: " + entered.name() + " [" + entered.id() + "].")
                + "\n" + String.join("\n", state.events().stream().filter(Event::active).limit(8)
                .map(e -> e.name() + " [" + e.id() + "] " + e.status() + ", ceiling " + e.rules().cap()).toList());
    }
    private static Result createArena(ServerPlayer player, TournamentState state, String name) {
        if (!player.level().dimension().equals(net.minecraft.world.level.Level.OVERWORLD)) return no("Association venues belong in the Overworld.");
        Arena arena = TournamentArena.proposed(player); String problem = TournamentArena.survey(player.serverLevel(), arena, player);
        if (!problem.isEmpty()) return no(problem);
        var countries = CountryServer.data(player.server);
        if (!countries.healthy() || countries.state().countryAt(arena.x(), arena.z()) < 0)
            return no("Choose a site within a registered country's boundaries.");
        ArenaSite site = new ArenaSite(UUID.randomUUID(), name.isBlank() ? "Association Arena " + (state.arenas().size() + 1) : name.strip(), arena);
        if (!state.canRegisterArena(site) || state.revision() == Long.MAX_VALUE) return no("This venue overlaps another venue, or the venue registry is full.");
        TournamentArena.build(player.serverLevel(), arena);
        if (!state.registerArena(site)) throw new IllegalStateException("The surveyed venue could not be registered.");
        if (state.offerDue(cycle(player.server)) && state.revision() != Long.MAX_VALUE) state.recordOffer(cycle(player.server));
        return ok("Built " + site.name() + " with a marked ring, spectator galleries and medical area. Venue: " + site.id());
    }
    private static ArenaSite venue(ServerPlayer player, TournamentState state, String target) {
        if (target.isBlank() || target.equals("tournament_setup")) return state.arenas().stream().filter(a -> a.arena().dimension().equals(player.level().dimension().location().toString()))
                .min(Comparator.comparingDouble(a -> player.distanceToSqr(a.arena().x() + .5, a.arena().y(), a.arena().z() + .5))).orElse(null);
        return state.arenas().stream().filter(a -> a.id().toString().equals(target) || a.name().equalsIgnoreCase(target)).findFirst().orElse(null);
    }
    private static Result create(ServerPlayer player, TournamentState state, String target, String value) {
        ArenaSite site = venue(player, state, target); if (site == null) return no("Build or choose an arena first.");
        Rules rules = selectedRules(player, site, value);
        String name = (rules.format() == Format.GUILD ? "Guild Championship" : title(rules.kind().name()) + " Cup") + " · " + rules.cap();
        Event event = state.create(UUID.randomUUID(), name, rules, site.arena(), cycle(player.server), player.server.overworld().getRandom().nextLong(), 0);
        return event == null ? no("This arena already has an event or the event ledger is full.")
                : ok("Registration opened for " + name + ". Event: " + event.id() + ". Independent Hunters may enter individual events; prizes require sponsor funding.");
    }
    private static Rules selectedRules(ServerPlayer player, ArenaSite site, String value) {
        String[] words = value.strip().split("\\s+");
        if (words.length != 3) throw new IllegalArgumentException("Enter event type, division and ceiling, for example: national open B.");
        Format format = words[0].equalsIgnoreCase("guild") ? Format.GUILD : Format.INDIVIDUAL;
        Kind kind = format == Format.GUILD ? Kind.NATIONAL : Kind.valueOf(words[0].toUpperCase(Locale.ROOT));
        Division division = switch (words[1].toLowerCase(Locale.ROOT)) {
            case "open" -> Division.OPEN_SUPPRESSED; case "newcomer" -> Division.NEWCOMER;
            default -> throw new IllegalArgumentException("Choose newcomer or open.");
        };
        Rank cap = Rank.valueOf(words[2].toUpperCase(Locale.ROOT));
        var countries = CountryServer.data(player.server); if (!countries.healthy()) throw new IllegalArgumentException("Country records are unavailable.");
        int country = countries.state().countryAt(site.arena().x(), site.arena().z());
        if (country < 0) throw new IllegalArgumentException("The venue must remain within a registered country's boundaries.");
        return new Rules(kind, division, format, cap, country, 8, 2400, 400);
    }
    private static Result configureAnnual(ServerPlayer player, TournamentState state, String target, String value) {
        ArenaSite site = venue(player, state, target); if (site == null) return no("Build or choose an existing venue first.");
        if (state.revision() == Long.MAX_VALUE) return no("The original tournament record revision is exhausted.");
        String[] input = value.strip().split("\\s+", 2);
        if (input.length != 2 || !input[0].matches("[0-9]{1,2}-[0-9]{1,2}"))
            return no("Enter month-day, event type, division and ceiling, for example: 06-15 national open B.");
        String[] date = input[0].split("-");
        Rules rules = selectedRules(player, site, input[1]);
        var clock = LivingTimeServer.status(player.server); var preferences = CalendarPreferencesServer.status(player.server);
        if (!clock.healthy() || !clock.enabled() || clock.paused() || clock.position() == null
                || !player.server.overworld().getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DAYLIGHT))
            return no("Enable a healthy running Living Time calendar before configuring an annual date.");
        if (!preferences.healthy()) return no(preferences.notice());
        int offset = preferences.preferences().offset(rules.country());
        var local = CalendarLocalTime.at(clock.position(), offset);
        if (!local.hasDate()) return no("This country's local calendar has not reached its first date.");
        state.configureAnnual(site.id(), Integer.parseInt(date[0]), Integer.parseInt(date[1]), rules, clock.epoch(), offset, local.civilDay());
        // The authorized configuration itself is an actual live observation. Its future date may
        // arrive before the next 200-tick scheduler sample. Other venues keep their own baselines.
        ANNUAL_CLOCKS.computeIfAbsent(player.server, ignored -> new HashMap<>()).put(site.id(),
                new CalendarObservation(clock.epoch(), clock.settingsRevision(), clock.settings(), clock.position(), now(player.server)));
        return ok("Annual date saved for " + site.name() + ". Earlier and current occurrences are excluded. On its future local date, "
                + "registration waits for the real venue, nearby observers and two eligible native Hunters. Prizes require original sponsor funding.");
    }
    private static Result enrollPlayer(ServerPlayer player, TournamentState state, UUID id) {
        Event event = state.event(id); if (event == null) return no("That event does not exist.");
        if (!near(player, event.arena(), 64)) return no("Visit the arena before registering for its physical bouts.");
        var entrant = TournamentSocietyBridge.player(player);
        String issue = entryIssue(player.server, event, entrant, player); if (!issue.isEmpty()) return no(issue);
        return state.enroll(id, entrant) ? ok("Entry accepted. The draw uses your verified rank and history. The limiter will apply at each bout; releasing it disqualifies you.")
                : no("Entry denied by event rules: check newcomer history, country, guild format, capacity or an existing commitment.");
    }
    private static String entryIssue(MinecraftServer server, Event event, Entrant entrant, LivingEntity actor) {
        if (event.rules().kind() == Kind.ACADEMY && !TournamentSocietyBridge.academy(server, entrant.id(), entrant.player()))
            return "Academy NPC entrants must be enrolled in real mentorship or lessons.";
        if (event.rules().official() && !TournamentSocietyBridge.recognized(server, event, entrant))
            return "This Association does not recognize the entrant's current license.";
        if (actor == null || !actor.isAlive() || EntityDepartureCleanup.pending(actor) || !near(actor, event.arena(), 64)) return "The Hunter must be physically present near the venue.";
        return TournamentSuppression.equipmentIssue(actor, event.rules().cap());
    }
    private static Result enrollNpc(MinecraftServer server, TournamentState state, UUID id, UUID hunter) {
        Event event = state.event(id); if (event == null) return no("That event does not exist.");
        var profile = com.nexshey.huntersociety.data.HunterSocietySavedData.get(server.overworld()).getHunterProfile(hunter);
        var entrant = TournamentSocietyBridge.npc(server, profile); var actor = TournamentSocietyBridge.loaded(server, entrant);
        String issue = entryIssue(server, event, entrant, actor); if (!issue.isEmpty()) return no(issue);
        return state.enroll(id, entrant) ? ok(entrant.name() + " accepted a local tournament entry.") : no("This Hunter does not meet the event's eligibility or already has a commitment.");
    }
    /** The UI submits only the exact server-projected pair; a name or client rank is never an identity. */
    private static Result enrollSelectedNpc(ServerPlayer player, TournamentState state, String target, String value) {
        if (!value.isEmpty()) return no("Choose a listed Hunter and confirm without entering a value.");
        String[] pair = target.split("/", -1);
        if (pair.length != 2) return no("Choose an exact Hunter entry from Tournament Management.");
        UUID eventId = uuid(pair[0]), hunterId = uuid(pair[1]);
        if (!target.equals(eventId + "/" + hunterId)) return no("Choose an exact Hunter entry from Tournament Management.");
        Event event = state.event(eventId);
        var profile = com.nexshey.huntersociety.data.HunterSocietySavedData.get(player.server.overworld()).getHunterProfile(hunterId);
        if (eligibleNpc(player, state, event, profile) == null)
            return no("This disclosed local Hunter is no longer eligible for that event. Refresh Tournament Management.");
        // This remains the existing authoritative admission path used by organizer commands.
        return enrollNpc(player.server, state, eventId, hunterId);
    }
    /** Pure native eligibility observation shared by candidate display and fresh confirmation. */
    private static Entrant eligibleNpc(ServerPlayer viewer, TournamentState state, Event event,
                                      com.nexshey.huntersociety.data.SocietyHunterProfile profile) {
        if (event == null || profile == null || !TournamentSocietyBridge.publicVisible(viewer.server, profile.hunterId)) return null;
        try {
            Entrant entrant = TournamentSocietyBridge.npc(viewer.server, profile);
            LivingEntity actor = TournamentSocietyBridge.loaded(viewer.server, entrant);
            if (actor == null || actor.isRemoved() || actor.isInvisibleTo(viewer)
                    || !state.canEnroll(event.id(), entrant) || !entryIssue(viewer.server, event, entrant, actor).isEmpty()) return null;
            return entrant;
        } catch (IllegalArgumentException | IllegalStateException unavailable) {
            return null;
        }
    }
    private static void npcEntryRows(ServerPlayer viewer, TournamentState state, Event event,
                                     SocietyDirectory.Projection rows) {
        if (!CountryServer.canEdit(viewer)) return;
        String title = "NPC entry · " + event.name();
        String closed = !state.enabled() ? "NPC enrollment is paused while tournament scheduling is disabled."
                : event.status() != Status.ENROLLMENT ? "NPC enrollment is closed; this event has already left registration."
                : event.entrants().size() >= event.rules().capacity() ? "NPC enrollment is full for this event."
                : state.revision() == Long.MAX_VALUE ? "Tournament records are preserved; further enrollment is unavailable." : "";
        if (!closed.isEmpty()) {
            rows.add(row("enroll_" + event.id(), title, List.of(closed)));
            return;
        }
        var candidates = new ArrayList<Entrant>();
        var seen = new HashSet<UUID>();
        ServerLevel level = TournamentArena.level(viewer.server, event.arena());
        if (level != null) for (var profile : TournamentSocietyBridge.candidates(level, event.arena())) {
            if (!seen.add(profile.hunterId)) continue;
            Entrant entrant = eligibleNpc(viewer, state, event, profile);
            if (entrant != null) candidates.add(entrant);
        }
        rows.add(row("enroll_" + event.id(), title, List.of(
                candidates.isEmpty() ? "No eligible disclosed Hunters in this loaded-area sample. Refresh when Hunters arrive at the venue."
                        : candidates.size() + " eligible local Hunters in this loaded-area sample. Select one to review entry.",
                "Only willing, licensed Hunters free of conflicting assignments are offered. Refresh to check current availability.")));
        for (Entrant entrant : candidates) rows.add(row(event.id() + "/" + entrant.id(), "NPC entry · " + entrant.name(),
                List.of("Event: " + event.name(),
                        "Registered rank: " + entrant.registeredRank() + " · Event ceiling: " + event.rules().cap(),
                        "Opening or cancelling the review does not enroll or reserve this Hunter."),
                button("enroll_selected", "Review NPC entry", "Confirm this exact Hunter's entry. Native willingness, availability, license and equipment are rechecked.")));
    }
    public static Result start(MinecraftServer server, UUID id) {
        var saved = data(server); if (!saved.healthy()) return no("Tournament records are unavailable.");
        var state = saved.state(); Event event = state.event(id);
        if (event == null || event.status() != Status.ENROLLMENT) return no("Only an event with open registration can begin.");
        ServerLevel level = TournamentArena.level(server, event.arena());
        if (!TournamentArena.ready(level, event.arena())) return no("The full ring must be loaded, clear and intact before a bout can start.");
        for (Entrant entrant : event.entrants()) {
            LivingEntity actor = TournamentSocietyBridge.loaded(server, entrant);
            if (actor == null || !actor.isAlive() || !near(actor, event.arena(), 64)) return no("All entrants must be present at the venue before the draw.");
            String issue = TournamentSuppression.equipmentIssue(actor, event.rules().cap()); if (!issue.isEmpty()) return no(entrant.name() + ": " + issue);
        }
        if (!state.start(id, now(server))) return no("At least two eligible entrants are needed, and tournament scheduling must be enabled.");
        saved.setDirty(); NEXT.computeIfAbsent(server, ignored -> new HashMap<>()).put(id, now(server) + 60);
        return ok("The bracket is drawn. The first bout begins in three seconds; the medical area opens between bouts.");
    }
    private static Result fund(ServerPlayer player, TournamentState state, UUID id, long amount) {
        if (state.revision() == Long.MAX_VALUE) return no("The tournament record revision is exhausted; native funds were not moved.");
        if (!state.canFund(id, player.getUUID(), amount)) return no("Only one sponsor may fund an open official event, up to " + TournamentState.MAX_PRIZE + " gold. Training has no prize pool.");
        if (TournamentSocietyBridge.balance(player) < amount || !TournamentSocietyBridge.spend(player, amount)) return no("Your native wallet cannot fund that prize.");
        if (!state.fund(id, player.getUUID(), amount)) {
            if (!TournamentSocietyBridge.credit(player, amount)) throw new IllegalStateException("Native escrow refund failed.");
            return no("The event changed before funding was applied.");
        }
        return ok(amount + " existing native gold placed in tournament prize escrow. Cancelled or unplayed events are refundable.");
    }
    private static Result claim(ServerPlayer player, TournamentState state, UUID id) {
        if (state.revision() == Long.MAX_VALUE) return no("The tournament record revision is exhausted; escrow is preserved.");
        long prize = state.prizeEntitlement(id, player.getUUID()), refund = state.refundEntitlement(id, player.getUUID());
        long amount = Math.max(prize, refund); if (amount == 0) return no("There is no unclaimed funded prize or refund for you in this event.");
        if (!TournamentSocietyBridge.credit(player, amount)) return no("Your native wallet cannot receive this payment yet; escrow is retained.");
        long claimed = prize > 0 ? state.claimPrize(id, player.getUUID()) : state.claimRefund(id, player.getUUID());
        if (claimed != amount) throw new IllegalStateException("Tournament entitlement changed during a native payment.");
        return ok("Received " + amount + " gold from the event's existing escrow. This entitlement is now settled.");
    }
    private static boolean near(Entity actor, Arena arena, double range) {
        return actor != null && actor.level().dimension().location().toString().equals(arena.dimension())
                && actor.distanceToSqr(arena.x() + .5, arena.y(), arena.z() + .5) <= range * range;
    }
    public static boolean reserved(UUID identity) {
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null || !server.isSameThread() || identity == null) return false;
        var saved = DATA.get(server);
        if (saved != null && saved.healthy() && saved.state().activeEvent(identity) != null) return true;
        // A finished bracket releases enrollment, but a patient or invited spectator
        // still has a short physical commitment at the venue.
        if (!society()) return false;
        for (LivingEntity actor : RECOVERY.keySet())
            if (actor.getServer() == server && identity.equals(TournamentSocietyBridge.identity(actor))) return true;
        for (LivingEntity actor : SPECTATORS.keySet())
            if (actor.getServer() == server && identity.equals(TournamentSocietyBridge.identity(actor))) return true;
        return false;
    }
    public static boolean sponsorshipEligible(MinecraftServer server, UUID id) {
        if (server == null || !server.isSameThread() || id == null) return false;
        var saved = data(server); if (!saved.healthy()) return false;
        var standing = saved.state().standing(id); return standing != null && standing.sponsorshipEligible()
                && society() && TournamentSocietyBridge.publicVisible(server, id);
    }
    private static Map<UUID, Bout> bouts(MinecraftServer server) { return BOUTS.computeIfAbsent(server, ignored -> new HashMap<>()); }
    private static Bout bout(Entity entity) {
        if (entity == null || entity.level().isClientSide || entity.getServer() == null) return null;
        for (Bout bout : BOUTS.getOrDefault(entity.getServer(), Map.of()).values()) if (bout.contains(entity)) return bout;
        return null;
    }
    public static boolean participating(Entity actor) { return bout(actor) != null; }
    public static boolean opponents(Entity first, Entity second) {
        if (first == null || second == null || !first.isAlive() || !second.isAlive() || first.level() != second.level()) return false;
        LivingEntity firstOwner = damageOwner(first), secondOwner = damageOwner(second);
        if (EntityDepartureCleanup.pending(firstOwner) || EntityDepartureCleanup.pending(secondOwner)) return false;
        Bout bout = bout(firstOwner);
        return bout != null && bout.other(firstOwner) == secondOwner
                && TournamentArena.ring(bout.arena, firstOwner) && TournamentArena.ring(bout.arena, secondOwner)
                && TournamentArena.bounds(bout.arena).contains(first.position()) && TournamentArena.bounds(bout.arena).contains(second.position());
    }
    public static LivingEntity damageOwner(Entity source) {
        Entity current = source;
        for (int i = 0; i < 4 && current != null; i++) {
            if (current instanceof Projectile projectile) {
                Entity nativeOwner = projectile.getOwner();
                LivingEntity departing = pendingProjectileOwner(projectile);
                if (departing != null) { current = departing; continue; }
                if (nativeOwner != null) { current = nativeOwner; continue; }
            }
            String raw = current.getPersistentData().getString("huntersgates_summoner");
            if (!raw.isBlank() && current.level() instanceof ServerLevel level) {
                try { Entity owner = level.getEntity(UUID.fromString(raw)); if (owner != null && owner != current) { current = owner; continue; } }
                catch (IllegalArgumentException ignored) {}
            }
            return current instanceof LivingEntity living ? living : null;
        }
        return null;
    }
    private static LivingEntity pendingProjectileOwner(Projectile projectile) {
        if (projectile.level().isClientSide) return null;
        var captured = DEPARTING_PROJECTILES.get(projectile);
        if (captured == null || !EntityDepartureCleanup.pending(captured.actor(), EntityDepartureCleanup.Owner.TOURNAMENT)) return null;
        Entity currentOwner = projectile.getOwner();
        return (currentOwner == null || currentOwner == captured.nativeOwner())
                && ((TournamentProjectileOwnerAccess) projectile).huntersgates$ownedBy(captured.nativeOwner()) ? captured.actor() : null;
    }
    /** A still-live intermediary summon can mask its unloaded participant in
     * DamageSource.getEntity(). Only an already-observed pending projectile
     * takes precedence; every other source keeps the ordinary native lookup. */
    public static LivingEntity damageOwnerFrom(net.minecraft.world.damagesource.DamageSource source, boolean directFallback) {
        Entity direct = source.getDirectEntity();
        if (direct instanceof Projectile projectile) {
            LivingEntity departing = pendingProjectileOwner(projectile);
            if (departing != null) return departing;
        }
        LivingEntity owner = damageOwner(source.getEntity());
        return owner != null || !directFallback ? owner : damageOwner(direct);
    }
    public static boolean protectedEntity(Entity actor) {
        if (actor == null || actor.level().isClientSide || actor.getServer() == null) return false;
        LivingEntity owner = damageOwner(actor);
        if (EntityDepartureCleanup.pending(actor, EntityDepartureCleanup.Owner.TOURNAMENT)
                || EntityDepartureCleanup.pending(owner, EntityDepartureCleanup.Owner.TOURNAMENT)) return true;
        if (participating(owner) || actor instanceof LivingEntity living && (SPECTATORS.containsKey(living) || RECOVERY.containsKey(living))) return true;
        var saved = DATA.get(actor.getServer());
        return actor instanceof LivingEntity && saved != null && saved.healthy() && saved.state().events().stream().filter(Event::active)
                .anyMatch(event -> event.arena().dimension().equals(actor.level().dimension().location().toString())
                        && TournamentArena.bounds(event.arena()).contains(actor.position()));
    }
    public static boolean protectedBlock(ServerLevel level, BlockPos position) {
        var saved = DATA.get(level.getServer()); if (saved == null || !saved.healthy()) return false;
        return saved.state().events().stream().filter(Event::active)
                .anyMatch(event -> event.arena().dimension().equals(level.dimension().location().toString())
                        && TournamentArena.bounds(event.arena()).contains(Vec3.atCenterOf(position)));
    }
    public static boolean protectedArea(ServerLevel level, net.minecraft.world.phys.AABB area) {
        if (level == null || area == null) return false;
        var saved = DATA.get(level.getServer()); if (saved == null || !saved.healthy()) return false;
        return saved.state().events().stream().filter(Event::active)
                .anyMatch(event -> event.arena().dimension().equals(level.dimension().location().toString())
                        && TournamentArena.bounds(event.arena()).intersects(area));
    }
    public static void score(LivingEntity damaged, Entity source, float amount) {
        LivingEntity owner = damageOwner(source); Bout bout = bout(damaged);
        if (bout == null || !opponents(owner, damaged) || !Float.isFinite(amount) || amount <= 0) return;
        bout.contested = true; if (owner == bout.first) bout.firstDamage += amount; else bout.secondDamage += amount;
    }
    public static void knockout(LivingEntity loser) {
        if (EntityDepartureCleanup.pending(loser)) return;
        Bout bout = bout(loser); if (bout == null) return;
        bout.contested = true; finish(loser.getServer(), bout, bout.identity(bout.other(loser)), Outcome.KNOCKOUT);
    }
    public static void disqualify(LivingEntity loser) {
        Bout bout = bout(loser); if (bout != null) finish(loser.getServer(), bout, bout.identity(bout.other(loser)), Outcome.DISQUALIFICATION);
    }
    private static Result surrender(ServerPlayer player, Outcome outcome) {
        Bout bout = bout(player); if (bout == null) return no("You are not in an active bout.");
        finish(player.server, bout, bout.identity(bout.other(player)), outcome);
        return ok(outcome == Outcome.DISQUALIFICATION ? "Limiter released: disqualified from this event. The limiter was removed without restoring health or mana."
                : "You surrendered. The result is recorded and combat effects have been cleared.");
    }
    private static void saveReturn(LivingEntity actor) {
        if (actor.getPersistentData().contains(RETURN)) return;
        CompoundTag tag = new CompoundTag(); tag.putString("dimension", actor.level().dimension().location().toString());
        tag.putDouble("x", actor.getX()); tag.putDouble("y", actor.getY()); tag.putDouble("z", actor.getZ());
        actor.getPersistentData().put(RETURN, tag);
    }
    private static void move(LivingEntity actor, Vec3 destination) {
        actor.stopRiding(); actor.setDeltaMovement(Vec3.ZERO); actor.fallDistance = 0;
        if (actor instanceof ServerPlayer player) player.connection.teleport(destination.x, destination.y, destination.z, player.getYRot(), player.getXRot());
        else actor.teleportTo(destination.x, destination.y, destination.z);
        if (actor instanceof Mob mob) { mob.getNavigation().stop(); mob.setTarget(null); }
    }
    public static void restoreReturn(LivingEntity actor) {
        if (!actor.getPersistentData().contains(RETURN)) return;
        CompoundTag tag = actor.getPersistentData().getCompound(RETURN);
        if (actor.level() instanceof ServerLevel level && level.dimension().location().toString().equals(tag.getString("dimension"))) {
            Vec3 pos = new Vec3(tag.getDouble("x"), tag.getDouble("y"), tag.getDouble("z"));
            if (Double.isFinite(pos.lengthSqr()) && actor.distanceToSqr(pos) < 128 * 128
                    && com.huntersandgates.platform.PowerTargets.standable(actor, pos)) move(actor, pos);
        }
        actor.getPersistentData().remove(RETURN);
    }
    private static Result spectate(ServerPlayer player, Event event) {
        if (event == null || !event.active()) return no("Choose an active tournament to spectate.");
        if (participating(player) || RECOVERY.containsKey(player)) return no("Finish the current bout and medical recovery before spectating.");
        if (!near(player, event.arena(), 64)) return no("Travel to the venue before joining its spectator gallery.");
        if (!TournamentArena.loaded(player.serverLevel(), event.arena())
                || !TournamentArena.safeSpot(player.serverLevel(), TournamentArena.spectator(event.arena(), 0))) return no("The spectator gallery is not loaded or its safe standing area is damaged.");
        saveReturn(player); SPECTATORS.put(player, event.arena()); move(player, TournamentArena.spectator(event.arena(), 0));
        return ok("You are seated in the protected spectator gallery. Choose Leave gallery when finished.");
    }
    private static Result leave(ServerPlayer player) {
        if (participating(player)) return surrender(player, Outcome.SURRENDER);
        SPECTATORS.remove(player); RECOVERY.remove(player); TournamentSuppression.end(player); restoreReturn(player);
        return ok("Left the venue's protected seating or recovery area. Health and mana were not restored.");
    }
    private static void begin(MinecraftServer server, Event event, Match match, long tick) {
        LivingEntity first = TournamentSocietyBridge.loaded(server, event.entrant(match.first()));
        LivingEntity second = TournamentSocietyBridge.loaded(server, event.entrant(match.second()));
        if (first == null || second == null || !admissibleNow(first) || !admissibleNow(second)
                || !near(first, event.arena(), 64) || !near(second, event.arena(), 64)) {
            // No verified fight happened; neither absence generates standings or a title.
            boolean a = first != null && admissibleNow(first) && near(first, event.arena(), 64), b = second != null && admissibleNow(second) && near(second, event.arena(), 64);
            data(server).state().resolve(event.id(), match.id(), a == b ? null : a ? match.first() : match.second(), Outcome.DISQUALIFICATION, tick, false);
            data(server).setDirty(); return;
        }
        if (!TournamentArena.ready(TournamentArena.level(server, event.arena()), event.arena())) { cancel(server, event.id()); return; }
        String aIssue = TournamentSuppression.equipmentIssue(first, event.rules().cap());
        String bIssue = TournamentSuppression.equipmentIssue(second, event.rules().cap());
        if (!aIssue.isEmpty() || !bIssue.isEmpty()) {
            data(server).state().resolve(event.id(), match.id(), aIssue.isEmpty() == bIssue.isEmpty() ? null : aIssue.isEmpty() ? match.first() : match.second(), Outcome.DISQUALIFICATION, tick, false);
            data(server).setDirty(); return;
        }
        RECOVERY.remove(first); RECOVERY.remove(second); SPECTATORS.remove(first); SPECTATORS.remove(second);
        saveReturn(first); saveReturn(second); PowerCombat.clear(first); PowerCombat.clear(second);
        clearProjectiles(first, second, event.arena());
        if (!TournamentSuppression.begin(first, event.rules().cap(), match.id()) || !TournamentSuppression.begin(second, event.rules().cap(), match.id())) {
            TournamentSuppression.end(first); TournamentSuppression.end(second); cancel(server, event.id()); return;
        }
        move(first, TournamentArena.start(event.arena(), true)); move(second, TournamentArena.start(event.arena(), false));
        Bout bout = new Bout(event, match, first, second, tick); bouts(server).put(event.id(), bout);
        if (society()) NativeSparringEvidence.admitted(server, event, match, first, second, tick);
        notify(first, "Bout started against " + publicName(server, event, match.second()) + ". Ceiling " + event.rules().cap() + "; knockout, surrender or ring-out.");
        notify(second, "Bout started against " + publicName(server, event, match.first()) + ". Ceiling " + event.rules().cap() + "; knockout, surrender or ring-out.");
        setOpponent(first, second); setOpponent(second, first); inviteAudience(server, event);
    }
    private static boolean admissibleNow(LivingEntity actor) {
        if (!actor.isAlive() || actor.isRemoved() || EntityDepartureCleanup.pending(actor)) return false;
        if (actor instanceof ServerPlayer player && (player.isCreative() || player.isSpectator())) return false;
        return !society() || TournamentSocietyBridge.activeLicense(actor);
    }
    private static void inviteAudience(MinecraftServer server, Event event) {
        ServerLevel level = TournamentArena.level(server, event.arena()); if (level == null) return;
        int seats = 0;
        for (var profile : TournamentSocietyBridge.candidates(level, event.arena())) {
            if (seats >= 6) break;
            try {
                var person = TournamentSocietyBridge.npc(server, profile);
                LivingEntity actor = TournamentSocietyBridge.loaded(server, person);
                if (actor == null || EntityDepartureCleanup.pending(actor) || participating(actor) || RECOVERY.containsKey(actor) || SPECTATORS.containsKey(actor)) continue;
                saveReturn(actor); SPECTATORS.put(actor, event.arena()); Vec3 seat = TournamentArena.spectator(event.arena(), seats++);
                if (actor instanceof Mob mob) mob.getNavigation().moveTo(seat.x, seat.y, seat.z, .8);
            } catch (IllegalArgumentException ignored) { /* Busy staff and unwilling Hunters keep their native activity. */ }
        }
    }
    private static void setOpponent(LivingEntity actor, LivingEntity opponent) {
        if (actor instanceof Mob mob) {
            mob.setTarget(opponent); mob.getLookControl().setLookAt(opponent, 30, 30);
            if (actor.distanceToSqr(opponent) > 4) mob.getNavigation().moveTo(opponent, 1);
        }
    }
    private static void clearProjectiles(LivingEntity first, LivingEntity second, Arena arena) {
        if (!(first.level() instanceof ServerLevel level)) return;
        for (Entity entity : level.getEntities((Entity) null, TournamentArena.bounds(arena).inflate(32), entity -> entity instanceof Projectile)) {
            LivingEntity owner = damageOwner(entity); if (owner == first || owner == second) entity.discard();
        }
    }
    private static void finish(MinecraftServer server, Bout bout, UUID winner, Outcome outcome) {
        if (bouts(server).remove(bout.event) != bout) return;
        var saved = data(server); if (!saved.healthy()) {
            if (society()) NativeSparringEvidence.retired(server, bout.event);
            cleanup(bout.first); cleanup(bout.second); return;
        }
        var state = saved.state(); Event event = state.event(bout.event);
        boolean counted = bout.contested && outcome != Outcome.DISQUALIFICATION;
        if (state.resolve(bout.event, bout.match, winner, outcome, now(server), counted)) {
            saved.setDirty(); Event resolved = state.event(bout.event);
            Match match = resolved.matches().stream().filter(m -> m.id().equals(bout.match)).findFirst().orElseThrow();
            if (society()) NativeSparringEvidence.resolved(server, resolved, match, bout.first, bout.second, bout.started);
            TournamentSocietyBridge.outcome(server, resolved, match);
            if (resolved.status() == Status.FINISHED && resolved.champion() != null) {
                Entrant champion = resolved.entrant(resolved.champion());
                long prize = state.prizeEntitlement(resolved.id(), champion.id());
                if (state.revision() != Long.MAX_VALUE && !champion.player() && prize > 0 && TournamentSocietyBridge.creditNpc(server, champion.id(), prize)) state.claimPrize(resolved.id(), champion.id());
            }
        }
        if (society()) NativeSparringEvidence.retired(server, bout.event);
        clearProjectiles(bout.first, bout.second, bout.arena);
        recover(bout.first, bout.arena, bout.firstHealth, event.rules().recoveryTicks(), -1);
        recover(bout.second, bout.arena, bout.secondHealth, event.rules().recoveryTicks(), 1);
        NEXT.computeIfAbsent(server, ignored -> new HashMap<>()).put(bout.event, now(server) + event.rules().recoveryTicks());
        String message = "Bout ended: " + title(outcome.name()) + ".";
        notify(bout.first, message); notify(bout.second, message);
    }
    private static void cleanup(LivingEntity actor) {
        PowerCombat.clear(actor); TournamentSuppression.end(actor); actor.clearFire(); actor.setTicksFrozen(0);
        actor.setLastHurtByMob(null); if (actor instanceof Mob mob) { mob.setTarget(null); mob.getNavigation().stop(); }
    }
    private static void recover(LivingEntity actor, Arena arena, float ceiling, long duration, int side) {
        cleanup(actor);
        if (!actor.isAlive() || actor.isRemoved() || !near(actor, arena, 128)) { restoreReturn(actor); return; }
        Vec3 medical = TournamentArena.medical(arena).add(side, 0, 0);
        if (!(actor.level() instanceof ServerLevel level) || !TournamentArena.safeSpot(level, medical)) { restoreReturn(actor); return; }
        move(actor, medical);
        RECOVERY.put(actor, new Recovery(arena, now(actor.getServer()) + Math.max(200, duration), Math.min(ceiling, actor.getMaxHealth())));
    }
    public static void cancel(MinecraftServer server, UUID id) {
        if (society()) NativeSparringEvidence.retired(server, id);
        Bout active = bouts(server).remove(id);
        if (active != null) { clearProjectiles(active.first, active.second, active.arena); cleanup(active.first); cleanup(active.second); restoreReturn(active.first); restoreReturn(active.second); }
        var saved = data(server); if (saved.healthy() && saved.state().cancel(id, now(server))) saved.setDirty();
        Map<UUID, Long> next = NEXT.get(server); if (next != null) next.remove(id);
    }
    private static boolean departureOwned(LivingEntity actor) {
        return participating(actor) || RECOVERY.containsKey(actor) || SPECTATORS.containsKey(actor)
                || TournamentSuppression.limited(actor) || actor.getPersistentData().contains(RETURN);
    }
    /** Only native non-player untracking needs deferred entity/position changes. */
    public static void untracked(LivingEntity actor) {
        if (!departureOwned(actor) || EntityDepartureCleanup.pending(actor, EntityDepartureCleanup.Owner.TOURNAMENT)) return;
        var captured = new ArrayList<DepartingProjectile>();
        Bout active = bout(actor);
        if (active != null && actor.level() instanceof ServerLevel level) {
            // Native processUnloads may remove the body before ServerTick.Post,
            // making Projectile.getOwner() forget it. Observe only this bout's
            // existing cleanup area; no entities or ownership are changed here.
            for (Entity entity : level.getEntities((Entity) null, TournamentArena.bounds(active.arena).inflate(32), e -> e instanceof Projectile)) {
                var projectile = (Projectile) entity;
                Entity nativeOwner = projectile.getOwner();
                if (nativeOwner != null && damageOwner(projectile) == actor) {
                    var retained = new DepartingProjectile(projectile, actor, nativeOwner);
                    captured.add(retained); DEPARTING_PROJECTILES.put(projectile, retained);
                }
            }
        }
        EntityDepartureCleanup.defer(actor, EntityDepartureCleanup.Owner.TOURNAMENT, () -> {
            try { departed(actor); }
            finally {
                for (var retained : captured) {
                    // A real reassignment belongs to its new native owner and
                    // must not be discarded using our earlier observation.
                    Entity currentOwner = retained.projectile().getOwner();
                    if ((currentOwner == null || currentOwner == retained.nativeOwner())
                            && ((TournamentProjectileOwnerAccess) retained.projectile()).huntersgates$ownedBy(retained.nativeOwner())) retained.projectile().discard();
                    DEPARTING_PROJECTILES.remove(retained.projectile(), retained);
                }
            }
        });
    }
    public static void departed(LivingEntity actor) {
        if (!departureOwned(actor)) return;
        Bout active = bout(actor);
        if (active != null) finish(actor.getServer(), active, active.identity(active.other(actor)), Outcome.DISQUALIFICATION);
        RECOVERY.remove(actor); SPECTATORS.remove(actor); cleanup(actor); restoreReturn(actor);
    }
    public static void joined(LivingEntity actor) {
        if (EntityDepartureCleanup.pending(actor)) return;
        if (!participating(actor)) { TournamentSuppression.cleanupStale(actor); restoreReturn(actor); }
    }
    public static void tick(MinecraftServer server) {
        if (!society()) return;
        NativeSparringEvidence.observe(server);
        var saved = data(server); if (!saved.healthy()) return; long tick = now(server); var state = saved.state();
        for (Bout bout : new ArrayList<>(bouts(server).values())) {
            if (EntityDepartureCleanup.pending(bout.first) || EntityDepartureCleanup.pending(bout.second)) continue;
            Event event = state.event(bout.event);
            if (event == null || event.status() != Status.RUNNING || !state.enabled()) { cancel(server, bout.event); continue; }
            if (!bout.first.isAlive() || !bout.second.isAlive() || bout.first.isRemoved() || bout.second.isRemoved()
                    || !TournamentArena.loaded(TournamentArena.level(server, bout.arena), bout.arena)) { cancel(server, bout.event); continue; }
            if (!TournamentSuppression.limited(bout.first) || !TournamentSuppression.limited(bout.second)) {
                boolean a = TournamentSuppression.limited(bout.first), b = TournamentSuppression.limited(bout.second);
                finish(server, bout, a == b ? null : a ? bout.firstId : bout.secondId, Outcome.DISQUALIFICATION); continue;
            }
            TournamentSuppression.maintain(bout.first); TournamentSuppression.maintain(bout.second);
            boolean firstLegal = admissibleNow(bout.first) && TournamentSuppression.equipmentIssue(bout.first, event.rules().cap()).isEmpty();
            boolean secondLegal = admissibleNow(bout.second) && TournamentSuppression.equipmentIssue(bout.second, event.rules().cap()).isEmpty();
            if (!firstLegal || !secondLegal) {
                finish(server, bout, firstLegal == secondLegal ? null : firstLegal ? bout.firstId : bout.secondId, Outcome.DISQUALIFICATION); continue;
            }
            boolean a = TournamentArena.ring(bout.arena, bout.first), b = TournamentArena.ring(bout.arena, bout.second);
            if (!a || !b) { finish(server, bout, a == b ? null : a ? bout.firstId : bout.secondId, a == b ? Outcome.DISQUALIFICATION : Outcome.RING_OUT); continue; }
            if (tick - bout.started >= event.rules().boutTicks()) {
                UUID winner = !bout.contested || Math.abs(bout.firstDamage - bout.secondDamage) < .001 ? null
                        : bout.firstDamage > bout.secondDamage ? bout.firstId : bout.secondId;
                finish(server, bout, winner, bout.contested ? Outcome.TIMEOUT : Outcome.DISQUALIFICATION); continue;
            }
            if (tick % 5 == 0) { setOpponent(bout.first, bout.second); setOpponent(bout.second, bout.first); }
            if (tick % 20 == 0 && bout.first.level() instanceof ServerLevel level) {
                for (LivingEntity bystander : level.getEntitiesOfClass(LivingEntity.class, TournamentArena.bounds(bout.arena),
                        entity -> entity != bout.first && entity != bout.second && damageOwner(entity) == entity && TournamentArena.ring(bout.arena, entity))) {
                    move(bystander, TournamentArena.spectator(bout.arena, Math.floorMod(bystander.getId(), 6)));
                    notify(bystander, "The active ring is reserved for its current competitors. Watch from the gallery.");
                }
            }
        }
        for (var entry : new ArrayList<>(RECOVERY.entrySet())) {
            LivingEntity actor = entry.getKey(); Recovery recovery = entry.getValue(); if (actor.getServer() != server) continue;
            if (EntityDepartureCleanup.pending(actor)) continue;
            if (!actor.isAlive() || actor.isRemoved() || tick >= recovery.until() || actor.position().distanceToSqr(TournamentArena.medical(recovery.arena())) > 25) {
                RECOVERY.remove(actor); restoreReturn(actor); continue;
            }
            if (tick % 40 == 0 && actor.getHealth() < recovery.ceiling()) actor.heal(Math.min(2, recovery.ceiling() - actor.getHealth()));
        }
        for (var entry : new ArrayList<>(SPECTATORS.entrySet())) {
            LivingEntity actor = entry.getKey(); if (actor.getServer() != server) continue;
            if (EntityDepartureCleanup.pending(actor)) continue;
            if (!actor.isAlive() || actor.isRemoved() || !near(actor, entry.getValue(), 32)
                    || state.events().stream().noneMatch(e -> e.active() && e.arena().equals(entry.getValue()))) {
                SPECTATORS.remove(actor); restoreReturn(actor);
            }
        }
        if (tick % 20 != 0) return;
        long before = state.revision();
        for (Event event : state.events()) {
            if (event.status() == Status.RUNNING && !bouts(server).containsKey(event.id())
                    && tick >= NEXT.getOrDefault(server, Map.of()).getOrDefault(event.id(), tick)) {
                Match match = state.activeMatch(event.id()); if (match != null) begin(server, event, match, tick);
            } else if (event.status() == Status.ENROLLMENT && cycle(server) - event.createdCycle() >= 1) {
                if (event.entrants().size() >= 2) {
                    Result started = start(server, event.id()); if (!started.ok() && cycle(server) - event.createdCycle() >= 3) cancel(server, event.id());
                } else if (cycle(server) - event.createdCycle() >= 3) cancel(server, event.id());
            }
        }
        if (tick % 200 == 0) { scheduleAnnual(server, state); schedule(server, state); }
        if (state.revision() != before) saved.setDirty();
    }
    private static void schedule(MinecraftServer server, TournamentState state) {
        long cycle = cycle(server); if (!state.offerDue(cycle)) return;
        for (ArenaSite site : state.arenas()) {
            var annual = state.annualSchedule(site.id());
            if (annual != null && annual.enabled() && annual.eligibleYear() > 0) continue;
            ServerLevel level = TournamentArena.level(server, site.arena());
            if (!TournamentArena.ready(level, site.arena()) || state.events().stream().anyMatch(e -> e.active() && e.arena().equals(site.arena()))
                    || level.players().stream().noneMatch(p -> near(p, site.arena(), 96))) continue;
            var countries = CountryServer.data(server); if (!countries.healthy()) return;
            int country = countries.state().countryAt(site.arena().x(), site.arena().z());
            if (country < 0) continue;
            Kind kind = Kind.values()[(int) ((cycle / state.eventIntervalDays()) % Kind.values().length)];
            Rules rules = new Rules(kind, Division.OPEN_SUPPRESSED, Format.INDIVIDUAL, Rank.B, country, 8, 2400, 400);
            Event event = state.create(UUID.randomUUID(), title(kind.name()) + " Association Cup", rules, site.arena(), cycle, level.getRandom().nextLong(), 0);
            if (event == null) continue;
            for (var profile : TournamentSocietyBridge.candidates(level, site.arena())) {
                try { enrollNpc(server, state, event.id(), profile.hunterId); } catch (IllegalArgumentException ignored) {}
                if (state.event(event.id()).entrants().size() >= rules.capacity() - 1) break;
            }
            state.recordOffer(cycle); break;
        }
    }

    /** Prospective live calendar admission. Original tournament owners still execute every real effect. */
    private static void scheduleAnnual(MinecraftServer server, TournamentState state) {
        if (state.annualSchedules().stream().noneMatch(AnnualTournamentSchedule::enabled) || !state.enabled()) {
            ANNUAL_CLOCKS.remove(server); return;
        }
        var clock = LivingTimeServer.status(server); var preferences = CalendarPreferencesServer.status(server);
        if (!clock.healthy() || !clock.enabled() || clock.paused() || clock.position() == null || !preferences.healthy()
                || !server.overworld().getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DAYLIGHT)) {
            ANNUAL_CLOCKS.remove(server); return;
        }
        var current = new CalendarObservation(clock.epoch(), clock.settingsRevision(), clock.settings(), clock.position(), now(server));
        var observations = ANNUAL_CLOCKS.computeIfAbsent(server, ignored -> new HashMap<>());
        for (var configured : state.annualSchedules()) {
            if (!configured.enabled()) continue;
            var previous = observations.put(configured.venue(), current);
            AnnualTournamentSchedule.Notice baseline = previous == null ? AnnualTournamentSchedule.Notice.RELOADED : null;
            if (previous != null) try {
                if (!previous.epoch().equals(current.epoch()) || previous.revision() != current.revision()
                        || !previous.settings().equals(current.settings()) || current.gameTime() < previous.gameTime()
                        || !previous.position().advance(current.gameTime() - previous.gameTime(), previous.settings()).equals(current.position()))
                    baseline = AnnualTournamentSchedule.Notice.CLOCK_CHANGED;
            } catch (IllegalArgumentException | ArithmeticException discontinuity) { baseline = AnnualTournamentSchedule.Notice.CLOCK_CHANGED; }
            int offset = preferences.preferences().offset(configured.rules().country());
            var local = CalendarLocalTime.at(clock.position(), offset);
            state.observeAnnual(configured.venue(), clock.epoch(), local.civilDay(), offset, baseline);
            var annual = state.annualSchedule(configured.venue());
            if (annual.eligibleYear() == 0 || !annual.epoch().equals(clock.epoch())) continue;
            ArenaSite site = state.arenaSite(annual.venue());
            ServerLevel level = site == null ? null : TournamentArena.level(server, site.arena());
            if (site == null || !TournamentArena.ready(level, site.arena())
                    || state.events().stream().anyMatch(e -> e.active() && e.arena().equals(site.arena()))) {
                state.blockAnnual(annual.venue(), AnnualTournamentSchedule.Notice.VENUE_UNAVAILABLE); continue;
            }
            if (level.players().stream().noneMatch(player -> near(player, site.arena(), 96))) {
                state.blockAnnual(annual.venue(), AnnualTournamentSchedule.Notice.NO_OBSERVER); continue;
            }
            var countries = CountryServer.data(server);
            if (!countries.healthy() || countries.state().countryAt(site.arena().x(), site.arena().z()) != annual.rules().country()) {
                state.blockAnnual(annual.venue(), AnnualTournamentSchedule.Notice.COUNTRY_UNAVAILABLE); continue;
            }
            long cycle = cycle(server); var admitted = new ArrayList<Entrant>(); var identities = new ArrayList<UUID>();
            for (var profile : TournamentSocietyBridge.candidates(level, site.arena())) {
                try {
                    var preview = new Event(annual.occurrenceId(), "Annual registration preview", annual.rules(), site.arena(),
                            cycle, cycle / TournamentState.SEASON_DAYS, 0, Status.ENROLLMENT, admitted, List.of(), null, 0, null, false, false, -1, -1);
                    var entrant = TournamentSocietyBridge.npc(server, profile); var actor = TournamentSocietyBridge.loaded(server, entrant);
                    if (state.canEnrollPreview(preview, entrant) && entryIssue(server, preview, entrant, actor).isEmpty()) {
                        admitted.add(entrant); identities.add(profile.hunterId);
                    }
                } catch (IllegalArgumentException unavailable) { /* Native eligibility owns the refusal. */ }
                if (identities.size() >= Math.max(2, annual.rules().capacity() - 1)) break;
            }
            if (identities.size() < 2) {
                state.blockAnnual(annual.venue(), AnnualTournamentSchedule.Notice.NO_ELIGIBLE_ENTRANTS); continue;
            }
            if (state.revision() > Long.MAX_VALUE - 1 - identities.size()) {
                state.blockAnnual(annual.venue(), AnnualTournamentSchedule.Notice.NATIVE_ADMISSION); continue;
            }
            Event event = state.createAnnual(annual.venue(), cycle, level.getRandom().nextLong());
            if (event == null) { state.blockAnnual(annual.venue(), AnnualTournamentSchedule.Notice.NATIVE_ADMISSION); continue; }
            for (UUID identity : identities) try { enrollNpc(server, state, event.id(), identity); }
                catch (IllegalArgumentException unavailable) { /* Recheck the original live identity after admission. */ }
        }
    }
    public static void stopped(MinecraftServer server) {
        if (society()) NativeSparringEvidence.stopped(server);
        for (Bout bout : new ArrayList<>(BOUTS.getOrDefault(server, Map.of()).values())) cancel(server, bout.event);
        for (LivingEntity actor : new ArrayList<>(RECOVERY.keySet())) if (actor.getServer() == server) { cleanup(actor); restoreReturn(actor); RECOVERY.remove(actor); }
        for (LivingEntity actor : new ArrayList<>(SPECTATORS.keySet())) if (actor.getServer() == server) { restoreReturn(actor); SPECTATORS.remove(actor); }
        DATA.remove(server); BOUTS.remove(server); NEXT.remove(server); ANNUAL_CLOCKS.remove(server);
        DEPARTING_PROJECTILES.values().removeIf(captured -> captured.actor().getServer() == server);
    }
    private static void notify(LivingEntity actor, String text) { if (actor instanceof ServerPlayer player) player.displayClientMessage(Component.literal(text), false); }
    private static String title(String name) { String text = name.toLowerCase(Locale.ROOT).replace('_', ' '); return Character.toUpperCase(text.charAt(0)) + text.substring(1); }
    private static SocietyView.Action button(String verb, String label, String hint) { return new SocietyView.Action("tournament_" + verb, label, hint); }
    private static SocietyView.Row row(String id, String name, List<String> lines, SocietyView.Action... actions) {
        return new SocietyView.Row(id, name, lines, List.of(actions));
    }
    public static List<SocietyView.Row> rows(ServerPlayer player) { return directory(player).rows(); }
    public static SocietyDirectory.Projection directory(ServerPlayer player) {
        var saved = data(player.server);
        var rows = new SocietyDirectory.Projection(SocietyView.Page.TOURNAMENTS);
        rows.section(Section.ORGANIZER);
        if (!saved.healthy()) {
            rows.add(row("tournament_unavailable", "Tournament records preserved", List.of("Unreadable records have paused competitions. Existing data was not replaced.")));
            return rows;
        }
        var state = saved.state();
        rows.add(row("tournament_overview", "Tournament Association · Season " + (cycle(player.server) / TournamentState.SEASON_DAYS + 1),
                List.of("Individual and guild championships · training, academy, national and international events",
                        "Newcomer events require real newcomer history. Open divisions enforce a temporary rank ceiling.",
                        "Knockout, surrender and ring-out. Spectators and medical recovery stay outside the ring.",
                        "Concealment only changes public disclosure. Releasing a limiter disqualifies the entrant.",
                        "Official results earn standings and titles. Training grants no XP, money, rare items or competitive points."),
                button("assess", "Assess rank", "Register or reassess your current native Hunter rank."),
                button("conceal", "Toggle disclosure", "Hide or reveal public achievements without changing power or eligibility."),
                button("surrender", "Surrender", "Concede your current bout safely."), button("leave", "Leave gallery", "Leave protected seating or medical recovery.")));
        if (CountryServer.canEdit(player)) rows.add(row("tournament_setup", "Venue and event management",
                List.of("Build on a clear, flat 27 × 27 field. Existing buildings and unloaded land are preserved.",
                        "Event format: national open B, academy newcomer E, international open A, guild open B or training open E.",
                        "NPC proposals: " + (state.enabled() ? "enabled" : "paused") + " every " + state.eventIntervalDays() + " society days."),
                button("arena_create", "Build arena", "Optional venue name; builds a surveyed field around your current position."),
                button("create", "Create event", "Enter type, division, ceiling. Uses your nearest venue."),
                button("enabled", "Toggle scheduling", "Pause or enable competitions; pausing ends active bouts safely."),
                button("frequency", "Event frequency", "Enter 1–365 society days between NPC event proposals.")));
        Bout ownBout = bout(player);
        rows.section(Section.BOUTS);
        if (ownBout != null) rows.add(row("tournament_current_bout", "Your active bout",
                List.of("Effective ceiling " + state.event(ownBout.event).rules().cap(),
                        "Time remaining: " + Math.max(0, (state.event(ownBout.event).rules().boutTicks() - now(player.server) + ownBout.started) / 20) + " seconds",
                        "Releasing the limiter is an immediate disqualification and never restores health or mana."),
                button("surrender", "Surrender", "Concede the bout safely."),
                button("limiter_release", "Release limiter", "Disqualify yourself and remove this bout's temporary limiter.")));
        rows.section(Section.VENUES);
        for (ArenaSite site : state.arenas()) {
            var lines = new ArrayList<String>();
            lines.add("Venue at " + site.arena().x() + ", " + site.arena().y() + ", " + site.arena().z());
            lines.add("Marked combat ring, spectator galleries and medical area.");
            lines.addAll(annualLines(player.server, state.annualSchedule(site.id())));
            rows.add(row(site.id().toString(), site.name(), lines, CountryServer.canEdit(player)
                    ? new SocietyView.Action[]{button("create", "Create event", "Example: national open B"),
                        button("annual", "Annual date", "Enter month-day, type, division and ceiling. Example: 06-15 national open B. Earlier/current occurrences are excluded."),
                        button("annual_disable", "Disable annual date", "Stop future annual registrations and retain original events and receipts.")}
                    : new SocietyView.Action[]{}));
        }
        for (Event event : state.events().stream().sorted(Comparator.comparingLong(Event::createdCycle).reversed()).toList()) {
            var actions = new ArrayList<SocietyView.Action>();
            if (event.status() == Status.ENROLLMENT) {
                if (event.entrant(player.getUUID()) == null) actions.add(button("enter", "Enter", "Register for this event with your verified identity and equipment."));
                else actions.add(button("withdraw", "Withdraw", "Withdraw before the bracket starts."));
                if (CountryServer.canEdit(player)) actions.add(button("start", "Start bracket", "Start when all entrants are present and the ring is clear."));
                if (event.rules().official()) actions.add(button("fund", "Fund prize", "Enter an amount of existing native gold to escrow."));
            }
            if (event.active()) actions.add(button("spectate", "Spectate", "Visit the venue, then join its protected gallery."));
            else if (state.prizeEntitlement(event.id(), player.getUUID()) > 0 || state.refundEntitlement(event.id(), player.getUUID()) > 0)
                actions.add(button("claim", "Claim payment", "Collect your funded prize or unused sponsor refund once."));
            rows.section(Section.EVENTS);
            rows.add(new SocietyView.Row(event.id().toString(), event.name(), List.of(title(event.status().name()) + " · " + title(event.rules().division().name()) + " · ceiling " + event.rules().cap(),
                    "Entrants " + event.entrants().size() + "/" + event.rules().capacity() + " · " + title(event.rules().format().name()) + " · country " + event.rules().country(),
                    "Prize escrow: " + event.prizePool() + " gold · season " + (event.season() + 1),
                    "Venue " + event.arena().x() + ", " + event.arena().y() + ", " + event.arena().z(),
                    event.champion() == null ? "No champion declared." : "Champion: " + publicName(player.server, event, event.champion())), actions).withCard(bracketView(player.server,event)));
            rows.section(Section.ORGANIZER);
            if (event.active()) npcEntryRows(player, state, event, rows);
            rows.section(Section.BOUTS);
            for (Match match : event.matches()) rows.add(row(match.id().toString(), "Round " + (match.round() + 1) + " · Bout " + (match.slot() + 1),
                    List.of(publicName(player.server, event, match.first()) + " vs " + publicName(player.server, event, match.second()),
                            match.resolved() ? title(match.outcome().name()) + " · " + (match.winner() == null ? "No winner" : publicName(player.server, event, match.winner())) : "Awaiting a physical bout",
                            match.contested() ? "Verified contested match" : "No competitive credit without a played bout")));
        }
        rows.section(Section.STANDINGS);
        for (Standing standing : state.standings().stream().filter(s -> society() && TournamentSocietyBridge.publicVisible(player.server, s.id())).limit(40).toList()) rows.add(row("standing_" + standing.id(), standing.name(),
                List.of("Country " + standing.country() + " · " + standing.wins() + " wins · " + standing.titles() + " titles · " + standing.points() + " points",
                        "Season " + (standing.season() + 1) + ": " + standing.seasonWins() + " wins, " + standing.seasonPoints() + " points",
                        standing.sponsorshipEligible() ? "Eligible for a funded competitive sponsorship" : "Sponsorship requires three verified wins and a title")));
        for (GuildStanding standing : state.guildStandings().stream().limit(20).toList()) rows.add(row("guild_" + standing.guild(), "Guild championship standings",
                List.of(standing.guild().toString(), standing.wins() + " wins · " + standing.titles() + " titles · " + standing.points() + " points")));
        return rows;
    }
    /** Actual native event results, with the same public-name disclosure as the existing bout rows. */
    static SocietyView.Bracket bracketView(MinecraftServer server,Event event){
        var names=event.entrants().stream().map(entry->bracketName(server,event,entry.id())).toList();
        var bouts=event.matches().stream().map(match->new SocietyView.BracketBout(match.round(),match.slot(),
                bracketName(server,event,match.first()),bracketName(server,event,match.second()),
                match.winner()==null?0:match.winner().equals(match.first())?1:2,
                match.resolved()?SocietyView.BoutResult.valueOf(match.outcome().name()):SocietyView.BoutResult.PENDING,match.contested())).toList();
        return new SocietyView.Bracket(SocietyView.BracketStatus.valueOf(event.status().name()),event.rules().cap().name(),
                event.rules().capacity(),names,bouts,bracketName(server,event,event.champion()));
    }
    private static String bracketName(MinecraftServer server,Event event,UUID id){
        if(id==null)return "";
        String value=publicName(server,event,id).replaceAll("[\\p{Cntrl}§]"," ").strip();
        return value.isEmpty()?"Unnamed Hunter":value.substring(0,Math.min(64,value.length()));
    }
    private static String name(Event event, UUID id) { return id == null ? "Bye" : event.entrant(id).name(); }
    private static String publicName(MinecraftServer server, Event event, UUID id) {
        return id == null ? "Bye" : society() ? TournamentSocietyBridge.publicName(server, id, name(event, id)) : "Anonymous Hunter";
    }
    public static List<SocietyView.Row> policyRows(ServerPlayer player) {
        var saved = data(player.server); if (!saved.healthy()) return List.of();
        var state = saved.state(); var rows = new ArrayList<SocietyView.Row>(); rows.add(row("tournament_policy", "Tournament scheduling",
                List.of("Competitions " + (state.enabled() ? "enabled" : "paused") + " · proposal interval " + state.eventIntervalDays() + " society days",
                        "Events use registered loaded venues and existing willing Hunters. Unwatched remote fights are never simulated for rewards."),
                CountryServer.canEdit(player) ? new SocietyView.Action[]{button("enabled", "Toggle scheduling", "Enable or safely pause competitions."),
                        button("frequency", "Event frequency", "Enter 1–365 society days.")} : new SocietyView.Action[]{}));
        for (ArenaSite site : state.arenas()) rows.add(row(site.id().toString(), site.name() + " · annual tournament",
                annualLines(player.server, state.annualSchedule(site.id())), CountryServer.canEdit(player)
                        ? new SocietyView.Action[]{button("annual", "Annual date", "Example: 06-15 national open B. Uses this venue's original country and local calendar."),
                            button("annual_disable", "Disable annual date", "Keep original occurrences and stop future annual registrations.")}
                        : new SocietyView.Action[]{}));
        return List.copyOf(rows);
    }

    private static List<String> annualLines(MinecraftServer server, AnnualTournamentSchedule annual) {
        if (annual == null) return List.of("No annual date configured. The owner may select a future local calendar date for this venue.");
        var lines = new ArrayList<String>();
        lines.add((annual.enabled() ? "Annual " : "Disabled annual ") + annual.dateText() + " · country " + annual.rules().country()
                + " local date · " + title(annual.rules().kind().name()) + " · ceiling " + annual.rules().cap());
        lines.add("Registration requires the loaded venue, nearby observers and two eligible native Hunters. Existing sponsorship funds prizes.");
        lines.add(switch (annual.notice()) {
            case CONFIGURED -> "Configured prospectively; earlier and current occurrences were excluded.";
            case RELOADED -> "Reloaded prospectively; unavailable time and the current date were excluded.";
            case CLOCK_CHANGED -> "Clock continuity changed; earlier/current occurrences were excluded. A changed epoch requires owner reconfiguration.";
            case OFFSET_CHANGED -> "Country offset changed; earlier and current occurrences were excluded.";
            case PENDING -> "Today's annual registration remains eligible while native admission checks run.";
            case VENUE_UNAVAILABLE -> "Today's date is still eligible; waiting for this loaded, intact, available venue.";
            case NO_OBSERVER -> "Today's date is still eligible; waiting for a nearby player at the real venue.";
            case NO_ELIGIBLE_ENTRANTS -> "Today's date is still eligible; waiting for two willing, licensed, uninjured native Hunters with legal equipment.";
            case COUNTRY_UNAVAILABLE -> "Today's date is still eligible; the venue's original country must be available and unchanged.";
            case NATIVE_ADMISSION -> "Today's date is still eligible; the original event ledger or capacity currently prevents registration.";
            case OPENED -> "The annual occurrence opened an original tournament registration. Results require its real physical bouts.";
            case MISSED_DATE -> "The last eligible date ended before native admission succeeded; that occurrence is excluded.";
            case DISABLED -> "Annual registration is disabled. Saved occurrences and existing events are retained.";
        });
        if (annual.eligibleYear() > 0) lines.add("Eligible occurrence: Year " + annual.eligibleYear() + ". It expires when this local date ends.");
        if (annual.receipt() != null) lines.add("Last annual registration: Year " + annual.receipt().year() + " · event " + annual.receipt().event());
        if (annual.enabled()) {
            var clock = LivingTimeServer.status(server);
            if (!clock.healthy() || !clock.enabled() || clock.paused()) lines.add("Annual admission is paused with the current calendar.");
            else if (!annual.epoch().equals(clock.epoch())) lines.add("The calendar epoch changed. The owner must configure this date again before future admission.");
        }
        return List.copyOf(lines);
    }
}
