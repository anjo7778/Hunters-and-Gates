package com.huntersandgates.city.ui;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.SocietyPortal;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.life.PlayerAcademyService;
import com.huntersandgates.society.network.SocietyNetwork;
import com.huntersandgates.society.network.SocietyView;
import com.huntersandgates.society.network.SocietyView.*;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;

/** Physical counters for the original society's identities, escrow and paid services.
 * Assignment is derived from the frozen city plan and the saved native identity;
 * opening a counter creates neither another specialist nor another wallet. */
public final class CityInstitutionService {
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

    /** Every packet, including acceptance of an earlier quote, rechecks this boundary. */
    public static Snapshot handle(ServerPlayer player, String id, SocietyNetwork.Request request) {
        CountryServer.requireThread(player.server);
        if (!ModList.get().isLoaded("hunter_society") || !ModernWorldServer.enabled(player.serverLevel()))
            return denied(request, "Hunter institutions are unavailable in this world.");
        var plan = InfrastructureServer.planFor(player.serverLevel()).orElse(null);
        var facility = plan == null ? null : plan.facility(id).orElse(null);
        if (!player.isAlive() || player.isRemoved() || facility == null
                || !CityTerminalAccess.permitted(player,id))
            return denied(request, "Use the completed institution's physical service counter nearby.");
        var services = SocietyServices.state(player.server);
        if (services == null) return denied(request, "The original society records are unavailable and have been preserved.");
        if (!CountryServer.data(player.server).healthy()) return denied(request, "The original country registry is unavailable and has been preserved.");
        return SocietyPortal.handle(player, request, new Counter(player, plan, facility, services));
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

        Counter(ServerPlayer player, InfrastructurePlan plan, InfrastructurePlan.Facility facility, SocietyServicesState state) {
            this.player = player; this.plan = plan; this.facility = facility; this.state = state; this.pages = pages(facility.kind());
            var countries = CountryServer.data(player.server).state();
            for (var profile : SocietyServices.nativeData(player.server).allHunterProfiles()) {
                if (profile == null || profile.hunterId == null) continue;
                var registration = state.civic().registration(profile.hunterId);
                if (registration != null && registration.concealed()) continue;
                var person = state.life().person(profile.hunterId);
                var citizen = countries.citizen(profile.hunterId);
                int country = citizen != null ? citizen.residence() : person == null ? -1 : person.country();
                String profession = person != null ? person.career().name()
                        : profile.staffRole == null ? "HUNTER" : profile.staffRole.toUpperCase(Locale.ROOT);
                if (workplace(plan, profile.hunterId, country, profession).map(f -> f.id().equals(facility.id())).orElse(false))
                    staff.add(profile.hunterId);
            }
            if (facility.kind() == FacilityKind.GUILD_HQ) {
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
            if (!pages.contains(page)) return false;
            if (verb.equals("read") || verb.equals("filter") || verb.equals("browse")) return true;
            return switch (page) {
                case ACADEMY -> Set.of("academy_enroll", "academy_exam", "academy_withdraw").contains(verb)
                        && personalAcademy(target);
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

        private boolean personalAcademy(String target){
            var course=PlayerAcademyService.view(player,state);
            // The original academy owner still checks the license, available
            // instructor, current native clears and optimistic record version.
            return course.card().country()==facility.countryId()&&course.target().equals(target);
        }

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
            String[] parts = target.split("/", -1);
            return parts.length > 0 && guilds.contains(uuid(parts[0]));
        }

        @Override public List<Row> project(Page page, List<Row> rows) {
            if (!pages.contains(page)) return List.of();
            var course=page==Page.ACADEMY?PlayerAcademyService.view(player,state):null;
            List<Row> result = new ArrayList<>();
            result.add(new Row("institution", facility.kind().label(), List.of(facility.address(),
                    "Country " + facility.countryId() + " · city " + facility.cityId(),
                    staff.size() + " disclosed native identities assigned here; services use their existing records."), List.of()));
            for (Row row : rows) {
                boolean offer = row.actions().stream().anyMatch(a -> a.verb().equals("accept_offer"));
                boolean include = offer ? page == Page.SERVICES : switch (page) {
                    case HUNTERS -> staff.contains(uuid(row.id()));
                    case ACADEMY -> row.id().equals(Integer.toString(facility.countryId())) || row.id().equals("academy")
                            || row.id().equals("academy-programs")
                            || row.card() instanceof PlayerAcademy&&course.target().equals(row.id());
                    case OVERVIEW -> guildTarget(row.id());
                    case SERVICES -> row.id().equals("insurance") ? facility.kind() == FacilityKind.INSURANCE
                            : staff.contains(uuid(row.id())) || service("order_claim", row.id()) || service("contract_cancel", row.id());
                    case ASSOCIATION, MARKET, NEWS -> true;
                    default -> false;
                };
                if (!include) continue;
                result.add(new Row(row.id(), row.title(), row.lines(), row.actions().stream()
                        .filter(a -> permits(page, a.verb(), row.id())).toList(), row.card()));
            }
            return List.copyOf(result);
        }
    }

    private static UUID uuid(String value) {
        try { return UUID.fromString(value); } catch (IllegalArgumentException invalid) { return null; }
    }
}
