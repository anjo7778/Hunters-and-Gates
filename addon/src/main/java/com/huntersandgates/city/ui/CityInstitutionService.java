package com.huntersandgates.city.ui;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.citylife.InstitutionVisit;
import com.huntersandgates.citylife.ImportedAssociation;
import com.huntersandgates.citylife.ImportedGuild;
import com.huntersandgates.citylife.ImportedGuild.Passage;
import com.huntersandgates.citylife.ImportedInstitution;
import com.huntersandgates.immersion.GuildBrandingService;
import com.huntersandgates.immersion.ProfessionDutyService;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.citylife.CityLifeState.Position;
import com.huntersandgates.citylife.CityEquipmentCounter;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.SocietyPortal;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.civic.CivicState.LicenseStatus;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.network.SocietyNetwork;
import com.huntersandgates.society.network.SocietyView;
import com.huntersandgates.society.network.SocietyView.*;
import com.huntersandgates.tournament.TournamentService;
import java.util.*;
import java.util.function.BiPredicate;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/** Physical counters for the original society's identities, escrow and paid services.
 * Assignment is derived from the frozen city plan and the saved native identity;
 * opening a counter creates neither another specialist nor another wallet. */
public final class CityInstitutionService {
    // Key by the actual connection. Never persist an open menu or retain its player in the value.
    record CounterMenu(InstitutionVisit visit, Page page, long revision, LicenseView license,
                               UUID installation, long opened, Review review) {}

    // Disclosure is a toggle. The civic policy revision does not change when the owner
    // changes visibility elsewhere, so an old form must not silently reverse that choice.
    record LicenseView(LicenseStatus status, boolean player, boolean concealed) {
        static LicenseView current(SocietyServicesState services, UUID actor) {
            var own = services.civic().registration(actor);
            return own == null ? new LicenseView(LicenseStatus.UNREGISTERED, true, false)
                    : new LicenseView(own.status(), own.player(), own.concealed());
        }

        // Read the current viewer's native field assignment only. RankerCareerManager owns
        // acceptance, membership reconciliation, expiry, clearance credit and payment.
        Optional<String> assignmentHint(boolean ranker, boolean guildMember, CompoundTag personal, long cycle) {
            if (!player || status != LicenseStatus.ACTIVE || !ranker) return Optional.empty();
            if (guildMember) return Optional.of("Check your guild career for raid assignments.");
            if (personal == null || cycle < 0) return Optional.empty();
            String prefix = "hs_ranker_field_contract_";
            if (!personal.contains(prefix + "type")) {
                if (personal.getAllKeys().stream().anyMatch(key -> key.startsWith(prefix))) return Optional.empty();
                return Optional.of("Open your Hunter Tablet and choose Accept Raid Contract.");
            }
            String type = personal.getString(prefix + "type");
            if (!("RAID".equals(type) || "EMERGENCY".equals(type))
                    || !personal.contains(prefix + "target_rank", Tag.TAG_INT)
                    || !personal.contains(prefix + "accepted_cycle", Tag.TAG_LONG)
                    || !personal.contains(prefix + "expires_cycle", Tag.TAG_LONG)
                    || !personal.contains(prefix + "reward", Tag.TAG_LONG)
                    || !personal.contains(prefix + "fame", Tag.TAG_INT)
                    || !personal.contains(prefix + "reputation", Tag.TAG_INT)) return Optional.empty();
            int target = personal.getInt(prefix + "target_rank");
            long accepted = personal.getLong(prefix + "accepted_cycle");
            long expires = personal.getLong(prefix + "expires_cycle");
            if (target < 1 || target > 6 || accepted < 0 || cycle < accepted || expires <= accepted
                    || personal.getLong(prefix + "reward") < 0 || personal.getInt(prefix + "fame") < 0
                    || personal.getInt(prefix + "reputation") < 0) return Optional.empty();
            // The provider expires a contract strictly after its last cycle, never on that cycle.
            if (cycle > expires) return Optional.of("Assignment expired. Check your Hunter Tablet for a new contract.");
            String rank = com.huntersandgates.society.raid.GateRaidRoster.Gate.assessed(target).name();
            return Optional.of(("EMERGENCY".equals(type) ? "Assist another raid at a Gate of rank " : "Clear a Gate as a regular raider at rank ")
                    + rank + " or higher. Check /huntergates readiness near the Gate.");
        }

        boolean permits(String verb, LicenseView shown) {
            return switch (verb) {
                case "register" -> player && status == LicenseStatus.UNREGISTERED && equals(shown);
                case "disclosure" -> player && status != LicenseStatus.UNREGISTERED && equals(shown);
                case "license_card" -> player && status == LicenseStatus.ACTIVE && equals(shown);
                default -> true;
            };
        }
    }
    private static final Map<ServerPlayer, CounterMenu> VISITS = new WeakHashMap<>();
    private CityInstitutionService() {}

    public static List<Page> pages(FacilityKind kind) {
        return switch (kind) {
            case ACADEMY, UNIVERSITY, TRAINING_CENTER -> List.of(Page.ACADEMY, Page.HUNTERS);
            case GUILD_HQ -> List.of(Page.OVERVIEW, Page.HUNTERS, Page.SERVICES, Page.NEWS);
            case ASSOCIATION, GOVERNMENT, POLICE, CONTAINMENT, MILITARY_BASE -> List.of(Page.ASSOCIATION, Page.HUNTERS, Page.NEWS);
            case RESOURCE_DEPOT -> List.of(Page.HUNTERS,Page.SERVICES,Page.MARKET);
            case WORKSHOP, LABORATORY -> List.of(Page.SERVICES, Page.HUNTERS);
            case AUCTION_HOUSE, BANK -> List.of(Page.MARKET);
            case SHOP -> List.of(Page.MARKET,Page.SERVICES,Page.NEWS);
            case INSURANCE -> List.of(Page.SERVICES);
            case NEWSROOM -> List.of(Page.NEWS,Page.MARKET,Page.SERVICES,Page.HUNTERS);
            case ARENA -> List.of(Page.NEWS);
            case HOSPITAL,CLINIC,FREIGHT_TERMINAL -> List.of(Page.HUNTERS,Page.SERVICES);
            default -> List.of();
        };
    }

    private static boolean registration(String verb, String target) {
        return "register".equals(verb) && "license".equals(target);
    }

    static void forgetVisit(ServerPlayer player) { VISITS.remove(player); }

    /** Every packet, including acceptance of an earlier quote, rechecks this boundary. */
    public static Snapshot handle(ServerPlayer player, String id, SocietyNetwork.Request request) {
        if (ImportedDeskRouting.reserved(player,id))
            return ImportedDeskRouting.dispatch(player,id,request);
        return handle(player,id,request,null,null);
    }

    /** The installed-counter owner supplies the approved office and original server click.
     * Route both the initial Association view and its registration through this entry point. */
    public static Snapshot handleAssociation(ServerPlayer player, ImportedAssociation desk, Position clicked,
                                             SocietyNetwork.Request request) {
        return installed(player,desk,clicked,request,Page.ASSOCIATION);
    }

    /** Server-only. Start a fresh private evaluation. Acceptance here says nothing
     * about the result, public rank, or eligibility for a permit. */
    @FunctionalInterface
    public interface Reevaluation {
        boolean start(ServerPlayer hunter, String office, UUID evaluator, UUID request);
    }

    // Registration records are immutable. Replacement invalidates consent even
    // if disclosure or license status changed back before the reply arrived.
    record Review(UUID token, UUID body, long cycle, CivicState.Registration hunter, CivicState.Registration staff) {
        static boolean fresh(long opened, long now) {
            return opened >= 0 && now >= opened && now - opened < 1200;
        }

        boolean continues(Review previous) {
            return previous != null && token.equals(previous.token) && body.equals(previous.body)
                    && hunter == previous.hunter && staff == previous.staff && cycle == previous.cycle;
        }
    }

    /** After a successful installed Association read, present an explicit choice.
     * The server resolves the desk, original click and evaluator. Return only the token. */
    public static Optional<UUID> offerReevaluation(ServerPlayer player, ImportedAssociation desk,
                                                   Position clicked, UUID evaluator) {
        CountryServer.requireThread(player.server);
        var menu = VISITS.remove(player);
        if (menu == null || menu.review() != null) return Optional.empty();
        var review = reviewAt(player,desk,clicked,menu,evaluator,UUID.randomUUID());
        if (review == null) return Optional.empty();
        VISITS.put(player,new CounterMenu(menu.visit(),menu.page(),menu.revision(),menu.license(),
                menu.installation(),menu.opened(),review));
        return Optional.of(review.token());
    }

    /** Consume before handing off, including on cancellation, denial or interruption.
     * Only an explicit affirmative reply for this prompt may start an evaluation. */
    public static boolean answerReevaluation(ServerPlayer player, ImportedAssociation desk, Position clicked,
                                              UUID token, boolean consent, Reevaluation authority) {
        CountryServer.requireThread(player.server);
        var menu = VISITS.remove(player);
        if (!consent || authority == null || menu == null || menu.review() == null) return false;
        var shown = menu.review();
        if (!shown.token().equals(token)
                || !shown.continues(reviewAt(player,desk,clicked,menu,shown.staff().id(),token))) return false;
        return authority.start(player,desk.facility(),shown.staff().id(),token);
    }

    static CounterMenu reviewMenu(ServerPlayer player) { return VISITS.get(player); }

    static boolean stillHere(ServerPlayer player, ImportedAssociation desk, Position clicked,
                             CounterMenu original, boolean awaitingReply) {
        if (VISITS.get(player)!=(awaitingReply ? original : null)) return false;
        var shown=original.review();
        return shown.continues(reviewAt(player,desk,clicked,original,shown.staff().id(),shown.token()));
    }

    private static Review reviewAt(ServerPlayer player, ImportedAssociation desk, Position clicked,
                                   CounterMenu menu, UUID evaluator, UUID token) {
        if (desk == null || evaluator == null || menu.page() != Page.ASSOCIATION
                || !desk.installation().equals(menu.installation())) return null;
        var level = player.serverLevel();
        long now = level.getGameTime();
        if (!Review.fresh(menu.opened(),now)
                || !ModList.get().isLoaded("hunter_society") || !ModernWorldServer.enabled(level)
                || !CountryServer.data(player.server).healthy()) return null;
        var plan = InfrastructureServer.planFor(level).orElse(null);
        var office = plan == null ? null : plan.facility(desk.facility()).orElse(null);
        if (office == null || !CityTerminalAccess.atServiceLectern(player,office)
                || !desk.matches(player,clicked,plan,office)) return null;
        var services = SocietyServices.state(player.server);
        if (services == null) return null;
        var current = visit(player,plan,office,services,true);
        if (current == null || !current.continues(menu.visit())
                || !LicenseView.current(services,player.getUUID()).equals(menu.license())
                || menu.revision() != Math.addExact(Math.addExact(services.policyRevision(),services.civic().revision()),
                        TournamentService.revision(player.server))) return null;

        var hunter = services.civic().registration(player.getUUID());
        var staff = services.civic().registration(evaluator);
        if (hunter == null || !player.getUUID().equals(hunter.id()) || !hunter.player() || hunter.status() != LicenseStatus.ACTIVE
                || !NativeHunterAccess.isAwakened(player) || NativeHunterAccess.isInDungeon(player)
                || staff == null || !evaluator.equals(staff.id()) || staff.country() != office.countryId()
                || ProfessionDutyService.publicDuty(services,evaluator) != ProfessionDutyService.Duty.RANK_REVIEW
                || workplace(plan,evaluator,staff.country(),"ASSOCIATION")
                        .filter(f -> f.id().equals(office.id())).isEmpty()) return null;
        var profile = SocietyServices.nativeData(player.server).getHunterProfile(evaluator);
        if (profile == null || !evaluator.equals(profile.hunterId) || profile.presenceEntityId == null) return null;
        var body = level.getEntity(profile.presenceEntityId);
        // Only the read-only RANK_REVIEW branch is allowed here. Reuse its live
        // presence, combat and sight checks. Never pass the old reading as evidence.
        if (body == null || body.isPassenger() || !level.hasChunkAt(body.blockPosition())
                || body.distanceToSqr(Vec3.atCenterOf(office.terminal())) > 4*4
                || !ProfessionDutyService.interact(player,evaluator).ok()) return null;
        return new Review(token,profile.presenceEntityId,CityLifeService.cycle(player.server),hunter,staff);
    }

    /** Public guild directory and the existing member banner action only. */
    public static Snapshot handleGuild(ServerPlayer player, ImportedGuild desk, Position clicked,
                                       SocietyNetwork.Request request) {
        return installed(player,desk,clicked,request,Page.OVERVIEW);
    }

    private static Snapshot installed(ServerPlayer player, ImportedInstitution desk, Position clicked,
                                      SocietyNetwork.Request request, Page page) {
        CountryServer.requireThread(player.server);
        if (desk == null || request.page() != page) {
            VISITS.remove(player);
            return denied(request, "Visit the approved desk for this page.");
        }
        return handle(player,desk.facility(),request,desk,clicked);
    }

    /** Additional movement veto for one server-resolved route. Never grants a
     * block edit, storage access, door operation or teleport. A closed facility
     * must still permit an independently safe, outward step toward the sidewalk. */
    public static Passage guildPassage(ServerPlayer player, ImportedGuild desk, Position to,
                                       BiPredicate<Position,Position> safeStep) {
        return guildBoundary(player,desk,to,safeStep,false);
    }

    /** Veto for a handle request only. Normalize a matching pair to its lower
     * half server-side. Operating a door never proves the player moved through it. */
    public static boolean guildDoor(ServerPlayer player, ImportedGuild desk, Position lower,
                                    BiPredicate<Position,Position> operable) {
        return guildBoundary(player,desk,lower,operable,true) != Passage.DENY;
    }

    private static Passage guildBoundary(ServerPlayer player, ImportedGuild desk, Position to,
                                         BiPredicate<Position,Position> safeStep, boolean handle) {
        CountryServer.requireThread(player.server);
        VISITS.remove(player);
        if (desk == null || safeStep == null) return Passage.DENY;
        var step = desk.classify(player,to,handle
                ? (from,target) -> desk.handle(target) && safeStep.test(from,target) : safeStep);
        if (step == Passage.EXIT_ONLY || step == Passage.DENY) return step;

        var level = player.serverLevel();
        if (!ModList.get().isLoaded("hunter_society") || !ModernWorldServer.enabled(level)
                || !CountryServer.data(player.server).healthy()) return Passage.DENY;
        var plan = InfrastructureServer.planFor(level).orElse(null);
        var office = plan == null ? null : plan.facility(desk.facility()).orElse(null);
        var services = SocietyServices.state(player.server);
        if (office == null || services == null || !InfrastructureServer.isReady(level,office.id())
                || !desk.approach(player,plan,office) || !desk.boundaryIntact()
                || !level.hasChunkAt(office.terminal())
                || !level.getBlockState(office.terminal()).is(net.minecraft.world.level.block.Blocks.LECTERN)
                || visit(player,plan,office,services,true) == null || !assigned(player,plan,office,desk.guild()))
            return Passage.DENY;
        return step == Passage.MEMBERS && !GuildBrandingService.isMember(player,desk.guild()) ? Passage.DENY : step;
    }

    /** Query only. The public lobby uses the original guild assignment and visit
     * rules. This does not record a click, open a portal or authorize a handle. */
    public static boolean publicGuildReception(ServerPlayer player, ImportedGuild desk,
                                               InfrastructurePlan plan, InfrastructurePlan.Facility office) {
        CountryServer.requireThread(player.server);
        if (!ImportedDeskRouting.current(player.serverLevel(),desk)
                || !CountryServer.data(player.server).healthy() || !desk.boundaryIntact()
                || !desk.facility().equals(office.id()) || office.kind()!=FacilityKind.GUILD_HQ) return false;
        var services = SocietyServices.state(player.server);
        if (services == null || visit(player,plan,office,services,true) == null) return false;
        var property = services.cityLife().property(office.id());
        return property.owner().equals(com.huntersandgates.citylife.CityLifeState.Owner.publicOwner(office.countryId()))
                && property.renter()==null && assigned(player,plan,office,desk.guild())
                && ImportedDeskRouting.current(player.serverLevel(),desk);
    }

    private static boolean assigned(ServerPlayer player, InfrastructurePlan plan,
                                    InfrastructurePlan.Facility office, UUID guild) {
        if (net.solocraft.guild.GuildSavedData.get(player.server.overworld()).getGuild(guild) == null) return false;
        Integer country = CountryServer.data(player.server).state().guildCountry(guild);
        return country != null && country == office.countryId()
                && workplace(plan,guild,country,"HUNTER").map(f -> office.id().equals(f.id())).orElse(false);
    }

    private static InstitutionVisit visit(ServerPlayer player, InfrastructurePlan plan,
                                          InfrastructurePlan.Facility facility, SocietyServicesState services,
                                          boolean imported) {
        var state = services.cityLife();
        var current = InstitutionVisit.current(state,plan.fingerprint(),facility.id(),facility.kind(),
                facility.countryId(),facility.cityId(),player.getUUID(),CityLifeService.cycle(player.server));
        if (current == null || !imported) return current;
        var property = state.property(facility.id());
        return property.locked() || !facility.address().equals(property.address()) ? null : current;
    }

    private static Snapshot handle(ServerPlayer player, String id, SocietyNetwork.Request request,
                                   ImportedInstitution desk, Position clicked) {
        CountryServer.requireThread(player.server);
        // A failed access check or a visit to another institution invalidates the previous view.
        var previous = VISITS.remove(player);
        if (!ModList.get().isLoaded("hunter_society") || !ModernWorldServer.enabled(player.serverLevel()))
            return denied(request, "Hunter institutions are unavailable in this world.");
        var plan = InfrastructureServer.planFor(player.serverLevel()).orElse(null);
        var facility = plan == null ? null : plan.facility(id).orElse(null);
        if (!player.isAlive() || player.isRemoved() || facility == null
                || !CityTerminalAccess.permitted(player,id))
            return denied(request, "Use the completed institution's physical service counter nearby.");
        if (desk != null && !desk.matches(player,clicked,plan,facility))
            return denied(request, "Return to the approved service desk.");
        var services = SocietyServices.state(player.server);
        if (services == null) return denied(request, "The original society records are unavailable and have been preserved.");
        if (!CountryServer.data(player.server).healthy()) return denied(request, "The original country registry is unavailable and has been preserved.");
        if (facility.kind() == FacilityKind.WORKSHOP && !CityEquipmentCounter.atWorkshop(player, plan, facility, services.cityLife()))
            return denied(request, "Visit the lectern at an open workshop.");
        if (!InstitutionVisit.required(facility.kind()))
            return SocietyPortal.handle(player, request, new Counter(player, plan, facility, services, null));

        if (!pages(facility.kind()).contains(request.page()) || !CityTerminalAccess.atServiceLectern(player, facility))
            return denied(request, "Use a listed service at this institution's lectern.");
        var visit = visit(player,plan,facility,services,desk != null);
        if (visit == null)
            return denied(request, "This institution is currently unavailable.");
        boolean browsing = switch (request.verb()) {
            case "read", "browse", "filter" -> true;
            default -> false;
        };
        UUID installation = desk == null ? null : desk.installation();
        if (desk instanceof ImportedGuild hq) {
            if (!hq.boundaryIntact() || !assigned(player,plan,facility,hq.guild())
                    || (hq.privateDesk() || !browsing) && !GuildBrandingService.isMember(player,hq.guild()))
                return denied(request, "This guild service is unavailable to you.");
            if (!browsing && (!"guild_banner".equals(request.verb()) || !hq.guild().toString().equals(request.target())))
                return denied(request, "Choose this guild's banner at its headquarters.");
        }
        if (desk instanceof ImportedAssociation && !browsing && !registration(request.verb(),request.target()))
            return denied(request, "Choose registration on your Association license page.");
        // Require the revision actually shown here. The portal still checks it against current policy.
        if (!browsing && (previous == null || previous.review() != null
                || request.page() != previous.page() || request.revision() != previous.revision()
                || !Objects.equals(installation,previous.installation()) || !visit.continues(previous.visit())))
            return denied(request, "Refresh this page at the counter before submitting an action.");
        boolean licensePage = request.page() == Page.ASSOCIATION;
        if (!browsing && licensePage && !LicenseView.current(services, player.getUUID()).permits(request.verb(), previous.license()))
            return denied(request, "Refresh your Association record and choose an available license action.");
        var result = SocietyPortal.handle(player, request, new Counter(player, plan, facility, services, desk));
        // An imported attempt consumes the form even on refusal. A public or
        // filtered view cannot become a member form after a roster change.
        boolean shown = !(desk instanceof ImportedGuild hq) || result.rows().stream()
                .anyMatch(row -> row.id().equals(hq.guild().toString())
                        && row.actions().stream().anyMatch(a -> a.verb().equals("guild_banner")));
        if ((desk == null || browsing && shown) && result.healthy()
                && (browsing ? result.status().equals("loaded") : !result.status().equals("conflict"))) {
            var license = licensePage ? LicenseView.current(services, player.getUUID()) : null;
            VISITS.put(player, new CounterMenu(visit, request.page(), result.revision(), license, installation,
                    player.serverLevel().getGameTime(), null));
        }
        return result;
    }

    private static Snapshot denied(SocietyNetwork.Request request, String message) {
        return new Snapshot(request.page(), 0, 0, 0, 0, false, false, "denied", message, List.of());
    }

    /** Stable workplace selection includes unfinished facilities, so chunk order cannot move staff. */
    public static Optional<InfrastructurePlan.Facility> workplace(InfrastructurePlan plan, UUID identity,
                                                                 int country, String profession) {
        Set<FacilityKind> kinds = workplaces(profession);
        var choices = plan.facilities().stream().filter(f -> f.countryId() == country && kinds.contains(f.kind()))
                .sorted(Comparator.comparing(InfrastructurePlan.Facility::id)).toList();
        // Prefer a dedicated accepted annex. An older frozen plan, or a
        // recorded no-site omission, keeps the already existing workplace.
        var dedicated=choices.stream().filter(f->f.kind().immersionAnnex()).toList();
        if(!dedicated.isEmpty())choices=dedicated;
        return choices.isEmpty() ? Optional.empty() : Optional.of(choices.get(Math.floorMod(identity.hashCode(), choices.size())));
    }

    private static Set<FacilityKind> workplaces(String profession) {
        return switch (profession) {
            case "INSTRUCTOR" -> Set.of(FacilityKind.ACADEMY, FacilityKind.UNIVERSITY, FacilityKind.TRAINING_CENTER);
            case "BLACKSMITH", "ENGINEER" -> Set.of(FacilityKind.WORKSHOP);
            case "ENCHANTER", "ALCHEMIST", "RESEARCHER" -> Set.of(FacilityKind.LABORATORY);
            case "ASSOCIATION", "NATIVE_STAFF" -> Set.of(FacilityKind.ASSOCIATION);
            case "REPORTER" -> Set.of(FacilityKind.NEWSROOM,FacilityKind.SHOP);
            case "POLICE_OFFICER" -> Set.of(FacilityKind.POLICE);
            case "SOLDIER" -> Set.of(FacilityKind.MILITARY_BASE,FacilityKind.CONTAINMENT);
            case "GATE_MINER","MATERIAL_COLLECTOR" -> Set.of(FacilityKind.RESOURCE_DEPOT,FacilityKind.CONTAINMENT,FacilityKind.WORKSHOP);
            case "PORTER" -> Set.of(FacilityKind.RESOURCE_DEPOT,FacilityKind.FREIGHT_TERMINAL,FacilityKind.CONTAINMENT);
            case "MEDICAL_WORKER" -> Set.of(FacilityKind.HOSPITAL,FacilityKind.CLINIC);
            case "HUNTER", "CIVILIAN" -> Set.of(FacilityKind.GUILD_HQ);
            default -> Set.of();
        };
    }

    private static final class Counter implements SocietyPortal.Scope {
        private final ServerPlayer player;
        private final InfrastructurePlan plan;
        private final InfrastructurePlan.Facility facility;
        private final SocietyServicesState state;
        private final List<Page> pages;
        private final Set<UUID> staff = new HashSet<>();
        private final Set<UUID> guilds = new HashSet<>();

        private final ImportedInstitution desk;

        Counter(ServerPlayer player, InfrastructurePlan plan, InfrastructurePlan.Facility facility,
                SocietyServicesState state, ImportedInstitution desk) {
            this.desk = desk;
            this.player = player; this.plan = plan; this.facility = facility; this.state = state; this.pages = pages(facility.kind());
            var countries = CountryServer.data(player.server).state();
            for (var profile : SocietyServices.nativeData(player.server).allHunterProfiles()) {
                if (profile == null || profile.hunterId == null) continue;
                var registration = state.civic().registration(profile.hunterId);
                if (registration != null && registration.concealed()) continue;
                var person = state.life().person(profile.hunterId);
                if ((facility.kind() == FacilityKind.ASSOCIATION || facility.kind() == FacilityKind.GUILD_HQ)
                        && (profile.status != com.nexshey.huntersociety.data.HunterLifeStatus.ACTIVE
                        || person != null && (!person.active() || person.dead()))) continue;
                var citizen = countries.citizen(profile.hunterId);
                int country = citizen != null ? citizen.residence() : person == null ? -1 : person.country();
                String profession = person != null ? person.career().name()
                        : profile.staffRole == null ? "HUNTER" : profile.staffRole.toUpperCase(Locale.ROOT);
                if (workplace(plan, profile.hunterId, country, profession).map(f -> f.id().equals(facility.id())).orElse(false))
                    staff.add(profile.hunterId);
            }
            if (desk instanceof ImportedGuild hq) {
                // The exact office assignment was verified before entering the portal.
                guilds.add(hq.guild());
            } else if (facility.kind() == FacilityKind.GUILD_HQ) {
                for (var guild : net.solocraft.guild.GuildSavedData.get(player.server.overworld()).allGuilds()) {
                    Integer country = countries.guildCountry(guild.id);
                    if (country != null && country == facility.countryId()
                            && workplace(plan, guild.id, country, "HUNTER").map(f -> f.id().equals(facility.id())).orElse(false))
                        guilds.add(guild.id);
                }
            }
        }

        @Override public String id() { return facility.id(); }
        @Override public String title() { return facility.kind().label() + " · " + facility.address(); }

        @Override public boolean permits(Page page, String verb, String target) {
            if (!pages.contains(page) || desk instanceof ImportedAssociation && page != Page.ASSOCIATION
                    || desk instanceof ImportedGuild && page != Page.OVERVIEW) return false;
            if (verb.equals("read") || verb.equals("filter") || verb.equals("browse")) return true;
            if (desk instanceof ImportedAssociation) return registration(verb,target);
            if (desk instanceof ImportedGuild hq)
                return "guild_banner".equals(verb) && hq.guild().toString().equals(target)
                        && GuildBrandingService.isMember(player,hq.guild());
            return switch (page) {
                case MARKET -> Set.of("auction_open", "auction_bid", "auction_cancel", "fixed_price_open", "fixed_price_buy", "fixed_price_cancel", "lot_claim", "proceeds_claim").contains(verb)
                        ||pressCounter()&&Set.of("commission_magazine","commission_card").contains(verb);
                case NEWS -> verb.equals("standings_country")||pressCounter()
                        &&Set.of("print_spotlight","print_hunter_card","print_hunter_poster").contains(verb);
                case ASSOCIATION -> Set.of("register", "disclosure", "license_card", "case_fund", "case_refund", "case_bribe").contains(verb);
                case HUNTERS -> Set.of("talk", "intelligence","profession_duty","porter_collect").contains(verb) && staff.contains(uuid(target));
                case OVERVIEW -> Set.of("branch_open", "guild_sponsor", "branch_close","guild_banner","guild_notice").contains(verb) && guildTarget(target);
                case SERVICES -> service(verb, target);
                default -> false;
            };
        }

        private boolean pressCounter(){return facility.kind()==FacilityKind.SHOP||facility.kind()==FacilityKind.NEWSROOM;}

        private boolean service(String verb, String target) {
            if (verb.equals("accept_offer") || verb.equals("decline_offer")) return true;
            if (verb.equals("insurance")) return facility.kind() == FacilityKind.INSURANCE;
            if (verb.equals("order_claim") || verb.equals("order_cancel")) {
                var order = state.commerce().order(uuid(target));
                return order != null && (order.publicity!=null
                        ?pressCounter()&&order.publicity.country()==facility.countryId()
                        :workplaces(order.profession).contains(facility.kind()));
            }
            if (verb.equals("contract_cancel")) {
                return state.commerce().contracts().stream().anyMatch(c -> c.id.equals(uuid(target)) && contractHere(c));
            }
            if (!staff.contains(uuid(target))) return false;
            return switch (facility.kind()) {
                case WORKSHOP -> Set.of("repair", "commission").contains(verb);
                case LABORATORY -> Set.of("commission", "enchant", "brew", "manager").contains(verb);
                case GUILD_HQ -> Set.of("manager", "security", "sponsor").contains(verb);
                default -> false;
            };
        }

        private boolean contractHere(CommerceState.Contract contract) {
            return switch (contract.kind) {
                case INSURANCE -> facility.kind() == FacilityKind.INSURANCE;
                case MANAGER -> facility.kind() == FacilityKind.GUILD_HQ || facility.kind() == FacilityKind.LABORATORY;
                case SPONSORSHIP, SECURITY -> facility.kind() == FacilityKind.GUILD_HQ;
            };
        }

        private boolean guildTarget(String target) {
            if (desk instanceof ImportedGuild hq) return hq.guild().toString().equals(target);
            String[] parts = target.split("/", -1);
            return parts.length > 0 && guilds.contains(uuid(parts[0]));
        }

        private List<String> directions(Page page, Row row) {
            if (!(desk instanceof ImportedAssociation) || page != Page.ASSOCIATION || !"license".equals(row.id())
                    || SocietyServices.state(player.server) != state) return row.lines();
            var data = SocietyServices.nativeData(player.server);
            var profile = data == null ? null : data.getPlayerProfile(player.getUUID());
            if (profile == null || !player.getUUID().equals(profile.playerId)) return row.lines();
            var hint = LicenseView.current(state,player.getUUID()).assignmentHint(
                    profile.careerPath == com.nexshey.huntersociety.data.PlayerCareerPath.RANKER,
                    com.nexshey.huntersociety.guild.PlayerGuildMembership.currentGuild(player,
                            net.solocraft.guild.GuildSavedData.get(player.server.overworld())) != null,
                    player.getPersistentData(),data.getSimulationCycle());
            if (hint.isEmpty()) return row.lines();
            var lines = new ArrayList<>(row.lines());
            lines.add(hint.get());
            return lines;
        }

        @Override public List<Row> project(Page page, List<Row> rows) {
            if (!pages.contains(page)) return List.of();
            List<Row> result = new ArrayList<>();
            result.add(new Row("institution", facility.kind().label(), List.of(facility.address(),
                    "Country " + facility.countryId() + " · city " + facility.cityId(),
                    staff.size() + " disclosed native identities assigned here; services use their existing records."), List.of()));
            for (Row row : rows) {
                boolean offer = row.actions().stream().anyMatch(a -> a.verb().equals("accept_offer"));
                boolean include = offer ? page == Page.SERVICES : switch (page) {
                    case HUNTERS -> staff.contains(uuid(row.id()));
                    case ACADEMY -> row.id().equals(Integer.toString(facility.countryId())) || row.id().equals("academy");
                    case OVERVIEW -> guildTarget(row.id());
                    case SERVICES -> row.id().equals("insurance") ? facility.kind() == FacilityKind.INSURANCE
                            : staff.contains(uuid(row.id())) || service("order_claim", row.id()) || service("contract_cancel", row.id());
                    case ASSOCIATION, MARKET, NEWS -> true;
                    default -> false;
                };
                if (!include) continue;
                result.add(new Row(row.id(), row.title(), directions(page,row), row.actions().stream()
                        .filter(a -> permits(page, a.verb(), row.id())).toList(), row.card()));
            }
            return List.copyOf(result);
        }
    }

    private static UUID uuid(String value) {
        try { return UUID.fromString(value); } catch (IllegalArgumentException invalid) { return null; }
    }
}
