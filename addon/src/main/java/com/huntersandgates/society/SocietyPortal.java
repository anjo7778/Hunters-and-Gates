package com.huntersandgates.society;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.history.NativeStoryRuntime;
import com.huntersandgates.history.NativeStoryObjectives;
import com.huntersandgates.history.StoryObjectives;
import com.huntersandgates.history.NativeGuildPolitics;
import com.huntersandgates.history.StoryDefense;
import com.huntersandgates.society.civic.CivicService;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.commerce.GuildOrganizationService;
import com.huntersandgates.society.life.LifeService;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.society.life.PlayerAcademyService;
import com.huntersandgates.society.network.SocietyNetwork.Request;
import com.huntersandgates.society.network.SocietyDirectory;
import com.huntersandgates.society.network.SocietyDirectory.Section;
import com.huntersandgates.society.network.SocietyView;
import com.huntersandgates.society.network.SocietyView.*;
import com.huntersandgates.tournament.TournamentService;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.solocraft.guild.GuildSavedData;

/** Public society actions. Client strings are choices, never authority or proof of an event. */
public final class SocietyPortal {
    private SocietyPortal() {}
    private record Outcome(boolean ok, String message) {}
    private record Offer(UUID id, String verb, UUID specialist, ResourceLocation recipe, long fee, int days,
                         long expires, String detail, ItemStack held, ItemStack material, List<ItemStack> inventory,
                         String location, QuotePreview preview) {}
    private static final Map<ServerPlayer, Offer> OFFERS = new WeakHashMap<>();
    private static final Map<ServerPlayer, Integer> STANDINGS = new WeakHashMap<>();
    private static final Map<ServerPlayer, Map<Page, SocietyDirectory.Selection>> FILTERS = new WeakHashMap<>();

    /** A physical service counter narrows the existing public transactions, never replaces them. */
    public interface Scope {
        String id();
        String title();
        boolean permits(Page page, String verb, String target);
        List<Row> project(Page page, List<Row> rows);
    }

    public static Snapshot handle(ServerPlayer viewer, Request request) {
        return handle(viewer, request, null);
    }

    public static Snapshot handle(ServerPlayer viewer, Request request, Scope scope) {
        CountryServer.requireThread(viewer.getServer());
        if (!ModList.get().isLoaded("hunter_society"))
            return unavailable(request.page(), "Hunter Society is not loaded in this world.");
        var services = SocietyServices.state(viewer.getServer());
        if (services == null) return unavailable(request.page(), "The original society records are preserved. Services are paused because their data could not be read.");
        String location = scope == null ? "" : scope.id();
        String status = "loaded", message = scope == null ? "Public Hunter records and your own services." : scope.title();
        if (scope != null && !scope.permits(request.page(), request.verb(), request.target())) {
            status = "denied"; message = "This facility does not provide that service. Choose one of its listed services.";
        } else if(request.verb().equals("incident_live")||request.verb().equals("incident_dispatch")||request.verb().equals("incident_cancel")||request.verb().equals("incident_recall")) {
            return com.huntersandgates.monster.IncidentOperationsService.handle(viewer,request,revision(viewer,services),
                    Math.max(0,SocietyServices.nativeData(viewer.getServer()).getSimulationCycle()));
        } else if ("browse".equals(request.verb()) || "filter".equals(request.verb())) {
            var section = "filter".equals(request.verb()) ? java.util.Optional.of(Section.ALL)
                    : Section.parse(request.page(),request.target());
            if(section.isPresent()) {
                FILTERS.computeIfAbsent(viewer, ignored -> new EnumMap<>(Page.class)).put(request.page(),
                        new SocietyDirectory.Selection(section.get(),safe(request.value(),128)));
            } else {
                status="invalid";message="That section does not belong to this page.";
            }
        } else if (!"read".equals(request.verb())) {
            if (!viewer.isAlive() || viewer.isRemoved()) {
                status = "denied"; message = "Respawn before using society services. Your saved items and payments are retained.";
            } else if (request.revision() != revision(viewer, services)) {
                status = "conflict"; message = "Society policies changed. The current records are now loaded; review and retry.";
            } else {
                try {
                    Outcome result = act(viewer, services, request, scope);
                    status = result.ok() ? "applied" : "denied"; message = result.message();
                } catch (IllegalArgumentException | IllegalStateException invalid) {
                    status = "invalid"; message = invalid.getMessage() == null ? "That request is not valid." : invalid.getMessage();
                }
            }
        }
        var nativeData = SocietyServices.nativeData(viewer.getServer());
        var projection = rows(viewer,nativeData,services,request.page(),location);
        var selection=FILTERS.getOrDefault(viewer,Map.of()).getOrDefault(request.page(),SocietyDirectory.Selection.all());
        List<Row> all=projection.matching(new SocietyDirectory.Selection(selection.section(),""));
        if(scope!=null)all=scope.project(request.page(),all);
        String filter=selection.query();
        if(!filter.isBlank()) {
            if(request.page()==Page.MARKET&&com.huntersandgates.society.commerce.MarketListingDetails.structured(filter))
                all=all.stream().filter(row->com.huntersandgates.society.commerce.MarketListingDetails.matches(row,filter)).toList();
            else all=all.stream().filter(row->row.actions().stream().anyMatch(a->a.verb().equals("accept_offer"))
                    ||(row.title()+" "+String.join(" ",row.lines())).toLowerCase(Locale.ROOT).contains(filter)).toList();
        }
        if(status.equals("loaded")&&(!selection.query().isEmpty()||selection.section()!=Section.ALL))
            message=selection.section().label()+(selection.query().isEmpty()?"":" · search: "+selection.query())+" · "+all.size()+" matching records.";
        // A new quote is always surfaced on the first page, even if created from page 2+.
        boolean newQuote=status.equals("applied")&&java.util.Set.of("repair","commission","enchant","brew","manager","insurance","security").contains(request.verb())
                &&all.stream().anyMatch(row->row.actions().stream().anyMatch(a->a.verb().equals("accept_offer")));
        int offset = newQuote?0:Math.min(Math.max(0, request.offset()), Math.max(0, (all.size() - 1) / SocietyView.PAGE_SIZE * SocietyView.PAGE_SIZE));
        List<Row> page = all.subList(offset, Math.min(all.size(), offset + SocietyView.PAGE_SIZE));
        if(request.page()==Page.MARKET)page=page.stream().map(record->{
            if(!(record.card() instanceof Plain))return record;
            try{
                var preview=CommerceService.previewLot(viewer,services.commerce(),UUID.fromString(record.id()));
                return preview==null?record:record.withCard(preview);
            }catch(IllegalArgumentException invalid){return record;}
        }).toList();
        if(request.page()==Page.OVERVIEW)page=page.stream().map(record->{
            if(!(record.card() instanceof Plain))return record;
            try{
                var dashboard=GuildOrganizationService.dashboard(viewer,nativeData,services.commerce(),services.civic(),UUID.fromString(record.id()));
                return dashboard==null?record:record.withCard(dashboard);
            }catch(IllegalArgumentException invalid){return record;}
        }).toList();
        if(request.page()==Page.ACADEMY)page=page.stream().map(record->{
            if(!(record.card() instanceof Plain))return record;
            try {
                int country=Integer.parseInt(record.id());
                var academy=LifeService.academyPanel(viewer,country,safe(countryName(viewer,country),128));
                return academy==null?record:record.withCard(academy);
            }catch(IllegalArgumentException invalid){return record;}
        }).toList();
        return new Snapshot(request.page(), offset, all.size(), revision(viewer, services), Math.max(0, nativeData.getSimulationCycle()),
                true, scope == null && CountryServer.canEdit(viewer), status, safe(message, 512), page);
    }

    private static Outcome act(ServerPlayer viewer, SocietyServicesState state, Request request, Scope scope) {
        var data = SocietyServices.nativeData(viewer.getServer());
        String verb = request.verb(), target = request.target(), value = request.value().strip();
        if (verb.startsWith("calendar_")) {
            if (request.page() != Page.SETTINGS || scope != null)
                return new Outcome(false, "Open Calendar in the Society Policies page to edit world calendar preferences.");
            var outcome = com.huntersandgates.evolution.time.CalendarPhone.act(viewer, verb, target, value);
            return new Outcome(outcome.accepted(), outcome.message());
        }
        if (verb.startsWith("tournament_")) {
            var outcome = TournamentService.action(viewer, verb, target, value);
            return new Outcome(outcome.ok(), outcome.message());
        }
        if(verb.startsWith("fixed_price_")&&request.page()!=Page.MARKET)
            return new Outcome(false,"Open the Market page before using fixed-price listings.");
        switch (verb) {
            case "fixed_price_open": return outcome(CommerceService.openFixedPrice(viewer,data,state.commerce(),amount(value),3));
            case "fixed_price_buy": return outcome(CommerceService.buyFixedPrice(viewer,data,state.commerce(),uuid(target),amount(value)));
            case "fixed_price_cancel": return outcome(CommerceService.cancelFixedPrice(viewer,data,state.commerce(),uuid(target),amount(value)));
            case "history_open": {
                if (request.page() != Page.NEWS) return new Outcome(false, "Open World History from News.");
                boolean opened = com.huntersandgates.history.HistoryArchiveNetwork.open(viewer);
                return new Outcome(opened, opened ? "Public archive opened." : "Archive is unavailable or busy.");
            }
            case "city_story_accept", "city_story_work", "city_story_abandon": {
                if(request.page()!=Page.NEWS||scope!=null)return new Outcome(false,"Open the city objective in Society News.");
                String[] key=target.split("/",-1);
                if(key.length!=2)return new Outcome(false,"Refresh the city story offer.");
                var answer=com.huntersandgates.citylife.CityStoryWork.act(viewer,
                        StoryObjectives.Type.valueOf(key[1]),uuid(key[0]),verb.substring("city_story_".length()));
                return new Outcome(answer.ok(),answer.message());
            }
            case "field_accept", "field_survey", "field_abandon": {
                if (request.page() != Page.NEWS) return new Outcome(false, "Open the field story in News.");
                String[] key = target.split("/", -1);
                if (key.length != 3) return new Outcome(false, "Refresh the field objective.");
                var type = StoryObjectives.Type.valueOf(key[2]);
                var result = NativeStoryObjectives.field(viewer, uuid(key[0]), Integer.parseInt(key[1]), type, verb.substring(6));
                return new Outcome(result.ok(),result.message());
            }
            case "context_abandon": {
                if (request.page() != Page.NEWS) return new Outcome(false,"Open your own story journal in News.");
                String[] key = target.split("/",-1);
                if (key.length != 2) return new Outcome(false,"Refresh your private journal.");
                var result = NativeStoryObjectives.abandonJournal(viewer,uuid(key[0]),StoryObjectives.Type.valueOf(key[1]));
                return new Outcome(result.ok(),result.message());
            }
            case "story_case_accept", "story_case_abandon": {
                if (request.page() != Page.ASSOCIATION) return new Outcome(false, "Open your authorized case in Association.");
                var result = verb.equals("story_case_accept") ? NativeStoryObjectives.acceptCase(viewer,uuid(target))
                        : NativeStoryObjectives.abandonCase(viewer,uuid(target));
                return new Outcome(result.ok(),result.message());
            }
            case "story_accept", "story_abandon": {
                if (request.page() != Page.NEWS) return new Outcome(false, "Read the current optional story offers in News.");
                String[] key = target.split("/", -1);
                if (key.length != 2) return new Outcome(false, "Refresh the public story offer.");
                UUID incident = uuid(key[0]);
                int episode = Integer.parseInt(key[1]);
                if (episode < 0) return new Outcome(false, "Invalid story episode.");
                var result = verb.equals("story_accept") ? NativeStoryRuntime.accept(viewer, incident, episode)
                        : NativeStoryRuntime.abandon(viewer, incident, episode);
                return new Outcome(result.ok(), result.message());
            }
            case "story_journal_abandon": {
                if (request.page() != Page.NEWS) return new Outcome(false, "Open your own defense journal in News.");
                var result = NativeStoryRuntime.abandonJournal(viewer, uuid(target));
                return new Outcome(result.ok(), result.message());
            }
            case "academy_enroll", "academy_exam", "academy_withdraw": {
                if(request.page()!=Page.ACADEMY)return new Outcome(false,"Use your personal academy course record.");
                var result=PlayerAcademyService.act(viewer,state,verb,target,value);
                return new Outcome(result.ok(),result.message());
            }
            case "talk": return new Outcome(true, LifeService.interact(viewer, uuid(target)));
            case "profession_duty": {
                var result = com.huntersandgates.immersion.ProfessionDutyService.interact(viewer, uuid(target));
                return new Outcome(result.ok(), result.message());
            }
            case "commission_magazine", "commission_card": {
                if(!target.startsWith("press-"))throw new IllegalArgumentException("Choose a current merchandise listing.");
                var edition=verb.equals("commission_magazine")
                        ?com.huntersandgates.immersion.PublicityOrder.Edition.MAGAZINE
                        :com.huntersandgates.immersion.PublicityOrder.Edition.CARD;
                return outcome(CommerceService.commissionPublicity(viewer,uuid(target.substring(6)),edition));
            }
            case "print_spotlight", "print_hunter_card", "print_hunter_poster": {
                if(!target.startsWith("spotlight-"))throw new IllegalArgumentException("Choose a current public spotlight.");
                var edition=switch(verb){
                    case "print_spotlight" -> com.huntersandgates.immersion.HunterPublicityService.Edition.MAGAZINE;
                    case "print_hunter_card" -> com.huntersandgates.immersion.HunterPublicityService.Edition.CARD;
                    default -> com.huntersandgates.immersion.HunterPublicityService.Edition.POSTER;
                };
                var result=com.huntersandgates.immersion.HunterPublicityService.print(viewer,uuid(target.substring(10)),edition);
                return new Outcome(result.ok(),result.message());
            }
            case "porter_collect": {
                var result = com.huntersandgates.immersion.ProfessionDutyService.collectCrystals(viewer, uuid(target));
                return new Outcome(result.ok(), result.message());
            }
            case "auction_open": return outcome(CommerceService.openAuction(viewer, data, state.commerce(), amount(value), 3));
            case "auction_bid": return outcome(CommerceService.bid(viewer, data, state.commerce(), uuid(target), amount(value)));
            case "auction_cancel": return outcome(CommerceService.cancelAuction(viewer, data, state.commerce(), uuid(target)));
            case "lot_claim": return outcome(CommerceService.claimLot(viewer, data, state.commerce(), uuid(target)));
            case "order_claim": return outcome(CommerceService.claimOrder(viewer, data, state.commerce(), uuid(target)));
            case "order_cancel": return outcome(CommerceService.cancelOrder(viewer, data, state.commerce(), uuid(target)));
            case "contract_cancel": return outcome(CommerceService.cancelContract(viewer, data, state.commerce(), uuid(target)));
            case "branch_open": return outcome(GuildOrganizationService.openBranch(viewer, data, state.commerce(), uuid(target), chosenCountry(viewer, value)));
            case "branch_open_region": {
                if(request.page()!=Page.OVERVIEW||!value.isEmpty())return new Outcome(false,"Use the exact regional office review.");
                String[] parts=target.split("/",-1);
                if(parts.length!=2)throw new IllegalArgumentException("Select a native guild and region.");
                return outcome(GuildOrganizationService.openBranch(viewer,data,state.commerce(),uuid(parts[0]),country(viewer,parts[1])));
            }
            case "guild_grade_member", "guild_grade_officer", "guild_grade_vice_master": {
                if(request.page()!=Page.OVERVIEW)return new Outcome(false,"Use native guild administration.");
                String[] parts=target.split("/",-1);
                if(parts.length!=2)throw new IllegalArgumentException("Select an exact native guild member.");
                var grade=com.nexshey.huntersociety.data.GuildMemberGrade.valueOf(verb.substring("guild_grade_".length()).toUpperCase(Locale.ROOT));
                return outcome(GuildOrganizationService.assignMemberGrade(viewer,data,state.civic(),uuid(parts[0]),uuid(parts[1]),value,grade));
            }
            case "guild_sponsor": return outcome(CommerceService.requestGuildSponsorship(viewer, data, state.commerce(), uuid(target)));
            case "guild_notice": {
                var result = com.huntersandgates.immersion.GuildPublicityService.print(viewer,uuid(target));
                return new Outcome(result.ok(),result.message());
            }
            case "guild_banner": {
                var result = com.huntersandgates.immersion.GuildBrandingService.decorate(viewer,uuid(target));
                return new Outcome(result.ok(),result.message());
            }
            case "standings_country": {
                STANDINGS.put(viewer, chosenCountry(viewer, value));
                return new Outcome(true, "Public national standings loaded.");
            }
            case "branch_close": {
                String[] branch = target.split("/", -1);
                if (branch.length != 2) throw new IllegalArgumentException("Unknown guild office.");
                return outcome(GuildOrganizationService.closeBranch(viewer, data, state.commerce(), uuid(branch[0]), country(viewer, branch[1])));
            }
            case "case_fund": {
                var result = CivicService.fundInvestigation(viewer, uuid(target), amount(value));
                return new Outcome(result.ok(), result.message());
            }
            case "case_refund": {
                var result = CivicService.refundInvestigation(viewer, uuid(target));
                return new Outcome(result.ok(), result.message());
            }
            case "case_bribe": {
                UUID investigation = uuid(target);
                var official = CivicService.corruptOfficials(viewer, investigation).stream().findFirst().orElse(null);
                if (official == null) return new Outcome(false, "No assigned official is nearby and willing to accept this offer.");
                var result = CivicService.offerBribe(viewer, investigation, official.id());
                return new Outcome(result.ok(), result.message());
            }
            case "proceeds_claim": return outcome(CommerceService.claimProceeds(viewer, data, state.commerce()));
            case "repair", "commission", "enchant", "brew", "manager", "insurance", "security": return offer(viewer, state, verb, target, value, scope == null ? "" : scope.id());
            case "accept_offer": return acceptOffer(viewer, state, uuid(target), scope);
            case "decline_offer": {
                var current = OFFERS.get(viewer);
                if (current != null && current.id().equals(uuid(target)) && current.location().equals(scope == null ? "" : scope.id())) OFFERS.remove(viewer);
                return new Outcome(true, "Offer dismissed. No payment was taken.");
            }
            case "sponsor": return outcome(CommerceService.requestSponsorship(viewer, data, state.commerce(), uuid(target)));
            case "intelligence": {
                UUID subject = uuid(target);
                var own = state.civic().registration(viewer.getUUID());
                int residence = own == null ? CountryServer.data(viewer.server).state().countryAt(viewer.getX(), viewer.getZ()) : own.country();
                var broker = CivicService.brokers(viewer.server, state.civic()).stream().filter(b -> b.country() == residence).findFirst().orElse(null);
                if (broker == null) return new Outcome(false, "No local intelligence broker is available.");
                var result = CivicService.buyIntelligence(viewer, broker.id(), subject);
                return new Outcome(result.ok(), result.message());
            }
            case "register": {
                CivicService.canonicalRank(net.solocraft.api.HunterProgress.rank(viewer));
                String result = CivicService.registerPlayer(viewer);
                var registration = state.civic().registration(viewer.getUUID());
                return new Outcome(registration != null && registration.status() == CivicState.LicenseStatus.ACTIVE, result);
            }
            case "license_card": {
                var result = com.huntersandgates.immersion.HunterLicenseService.issue(viewer);
                return new Outcome(result.ok(), result.message());
            }
            case "disclosure": {
                var own = state.civic().registration(viewer.getUUID());
                if (own == null) return new Outcome(false, "Register with the Association first.");
                return new Outcome(true, CivicService.action(viewer, state.civic().revision(), own.concealed() ? "reveal" : "conceal", "", ""));
            }
            default: break;
        }
        if (!CountryServer.canEdit(viewer)) return new Outcome(false, "Only this world's owner may change society policies.");
        if (revision(viewer, state) == Long.MAX_VALUE) return new Outcome(false, "Society policy revision is exhausted; existing records are retained.");
        if (verb.equals("npc_mining_toggle")) {
            if (request.page()!=Page.SETTINGS || !value.isEmpty() || !target.equals("npc-mining:"+state.policyRevision()))
                return new Outcome(false,"Review the current native NPC mining policy before changing it.");
            state.autonomousMining(!state.autonomousMining()); data.setDirty();
            com.huntersandgates.immersion.NativeNpcMiningAdmission.policyChanged(viewer.getServer());
            return new Outcome(true,state.autonomousMining()
                    ? "Future paid native NPC claims may admit an existing available mining team. Existing claims are not backfilled."
                    : "NPC mining admission paused. Admitted teams stop through original settlement; claims and extracted cargo remain.");
        }
        if (verb.equals("tactics_toggle")) {
            state.autonomousTactics(!state.autonomousTactics()); data.setDirty();
            return new Outcome(true,"Autonomous tactical preparation and combat priorities updated. Existing deployments remain native.");
        }
        if (verb.equals("summits_toggle")) {
            state.autonomousSummits(!state.autonomousSummits()); data.setDirty();
            return new Outcome(true, "Autonomous Association summits updated. Existing agreements and explicit decisions remain.");
        }
        if (verb.equals("competitions_toggle")) {
            state.civic().competitions(state.civic().revision(), !state.civic().competitions().enabled()); data.setDirty();
            return new Outcome(true, "Voluntary raid challenge policy updated.");
        }
        if (verb.equals("competition_start")) {
            String[] names = value.split("/", -1);
            if (names.length != 2) throw new IllegalArgumentException("Enter two full Hunter names separated by /.");
            var first = data.allHunterProfiles().stream().filter(p -> p.name != null && p.name.equalsIgnoreCase(names[0].strip())).toList();
            var second = data.allHunterProfiles().stream().filter(p -> p.name != null && p.name.equalsIgnoreCase(names[1].strip())).toList();
            if (first.size() != 1 || second.size() != 1) throw new IllegalArgumentException("Choose two distinct, unambiguous Hunter names.");
            var result = CivicService.startChallenge(viewer, first.getFirst().hunterId, second.getFirst().hunterId);
            return new Outcome(result.ok(), result.message());
        }
        if (verb.equals("slumber_toggle")) {
            state.advancePolicyRevision();
            var families = state.life().families();
            families.configureSlumber(!families.slumberEnabled(),viewer.getServer().overworld().getGameTime() / 24_000L);
            data.setDirty();
            return new Outcome(true,"Eternal Slumber policy saved. Existing medical histories are retained.");
        }
        if (verb.equals("slumber_treat")) {
            var result = com.huntersandgates.immersion.EternalSlumberService.treat(viewer,uuid(target));
            return new Outcome(result.ok(),result.message());
        }
        if (verb.equals("civil_age_adopt") || verb.equals("civil_age_pause") || verb.equals("civil_age_resume")) {
            var action = verb.equals("civil_age_adopt") ? com.huntersandgates.society.life.CivilAgingServer.Action.ADOPT
                    : verb.equals("civil_age_pause") ? com.huntersandgates.society.life.CivilAgingServer.Action.PAUSE
                    : com.huntersandgates.society.life.CivilAgingServer.Action.RESUME;
            var outcome = com.huntersandgates.society.life.CivilAgingServer.configure(viewer.createCommandSourceStack(), action);
            return new Outcome(outcome.ok(), outcome.message());
        }
        if (verb.equals("families_toggle") || verb.equals("family_year")) {
            int years = state.life().families().cyclesPerYear();
            if (verb.equals("family_year")) {
                try { years = Integer.parseInt(value); } catch (NumberFormatException invalid) { throw new IllegalArgumentException("Enter 8–365 native Society cycles per legacy family year."); }
                if (years < 8 || years > 365) throw new IllegalArgumentException("Enter 8–365 native Society cycles per legacy family year.");
            }
            state.advancePolicyRevision();
            state.life().families().configure(verb.equals("families_toggle") ? !state.life().families().enabled() : state.life().families().enabled(), years);
            data.setDirty(); return new Outcome(true, "Family policy saved. Existing family identities and children's age rates are retained.");
        }
        if (verb.equals("careers_toggle") || verb.equals("relations_toggle")) {
            boolean careers = state.life().autonomousCareers(), relations = state.life().relationshipsEnabled();
            state.advancePolicyRevision();
            state.life().settings(verb.equals("careers_toggle") ? !careers : careers, verb.equals("relations_toggle") ? !relations : relations);
            data.setDirty(); return new Outcome(true, "Society policy saved. Existing lives and memories are retained.");
        }
        if (verb.equals("retired_teaching_toggle")) {
            if (request.page() != Page.SETTINGS || !value.isEmpty()
                    || !target.equals("retired-instructors:" + state.policyRevision()))
                return new Outcome(false, "Review the current retired instruction policy before changing it.");
            state.advancePolicyRevision();
            boolean enabled = !state.life().retiredTeachingEnabled();
            state.life().retiredTeaching(enabled);
            data.setDirty();
            return new Outcome(true, enabled
                    ? "Available retired instructors may teach paid academy lessons. Tuition, fatigue and original experience requirements still apply."
                    : "Retired instruction paused. Completed lessons and retirement records are retained.");
        }
        if (verb.equals("retired_management_toggle")) {
            if (request.page() != Page.SETTINGS || !value.isEmpty()
                    || !target.equals("retired-managers:" + state.policyRevision()))
                return new Outcome(false, "Review the current retired management policy before changing it.");
            state.advancePolicyRevision();
            boolean enabled = !state.life().retiredManagementEnabled();
            state.life().retiredManagement(enabled);
            data.setDirty();
            return new Outcome(true, enabled
                    ? "Available retired managers may perform paid account work through original manager contracts. Payment requires completed work."
                    : "Retired management paused. Unused manager retainers are returned through the original settlement; completed work is retained.");
        }
        if (verb.equals("career")) {
            LifeState.Career career;
            try { career = LifeState.Career.valueOf(value.toUpperCase(Locale.ROOT).replace(' ', '_')); }
            catch (IllegalArgumentException invalid) { throw new IllegalArgumentException("Choose a career such as Hunter, Instructor, Blacksmith, Police Officer, Soldier, Gate Miner, Material Collector, Porter, Medical Worker or Reporter."); }
            boolean changed = LifeService.changeCareer(viewer.getServer(), uuid(target), career);
            return new Outcome(changed, changed ? "Career changed for this available Hunter." : "This Hunter cannot change careers during their current commitment.");
        }
        if(verb.equals("academy_assign")){
            if(request.page()!=Page.ACADEMY)return new Outcome(false,"Use the academy instructor directory.");
            String[] selection=target.split("/",-1);
            if(selection.length!=2)throw new IllegalArgumentException("Choose a published academy instructor.");
            int academyCountry=Integer.parseInt(selection[0]);
            boolean accepted=LifeService.assignAcademyMentor(viewer,academyCountry,uuid(selection[1]),value);
            return new Outcome(accepted,accepted?"Native NPC mentorship assigned. Lessons still require actual tuition and available work time."
                    :"Choose a unique, compatible, disclosed NPC student in this instructor's current region.");
        }
        if (verb.equals("mentor")) {
            var names = data.allHunterProfiles().stream().filter(p -> p.name != null && p.name.equalsIgnoreCase(value)).toList();
            if (names.size() != 1) return new Outcome(false, "Enter the full name of one available instructor.");
            boolean accepted = LifeService.requestMentor(viewer.getServer(), uuid(target), names.getFirst().hunterId);
            return new Outcome(accepted, accepted ? "The mentorship was accepted." : "These Hunters need compatible specialties, residence, availability and experience.");
        }
        if (verb.equals("case_resolve") || verb.equals("case_dismiss"))
            return new Outcome(true, CivicService.action(viewer, state.civic().revision(), verb.equals("case_resolve") ? "resolve" : "dismiss", target, ""));
        if (verb.equals("recognition_toggle")) {
            String[] countries = target.split("/", -1);
            if (countries.length != 2) throw new IllegalArgumentException("Unknown license recognition pair.");
            int issuer = country(viewer, countries[0]), destination = country(viewer, countries[1]);
            boolean recognized = state.civic().licenseRecognized(issuer, destination, CountryServer.data(viewer.getServer()).state());
            state.civic().recognize(state.civic().revision(), issuer, destination, !recognized); data.setDirty();
            return new Outcome(true, "International license recognition updated.");
        }
        int country = country(viewer, target);
        CivicState.Law law = state.civic().law(country);
        String action, choice;
        switch (verb) {
            case "crime_next": action = "crime_intensity"; choice = Integer.toString((state.civic().crimeIntensity() + 1) % 4); break;
            case "license_toggle": action = "license_required"; choice = Boolean.toString(!law.requireLicense()); break;
            case "neutral_toggle": action = "recognize_neutral"; choice = Boolean.toString(!law.recognizeNeutral()); break;
            case "property_toggle": action = "property_law"; choice = Boolean.toString(!law.protectProperty()); break;
            case "warrants_toggle": action = "warrants"; choice = Boolean.toString(!law.enforceWarrants()); break;
            case "public_use_next": action = "public_power"; choice = CivicState.PublicUse.values()[(law.publicUse().ordinal() + 1) % CivicState.PublicUse.values().length].name(); break;
            default: return new Outcome(false, "Unknown society action.");
        }
        return new Outcome(true, CivicService.action(viewer, state.civic().revision(), action, Integer.toString(country), choice));
    }

    private static CommerceService.Quote quote(ServerPlayer viewer, SocietyServicesState state, String verb, UUID specialist, ResourceLocation recipe) {
        var data = SocietyServices.nativeData(viewer.server);
        return switch (verb) {
            case "repair" -> CommerceService.quoteRepair(viewer, data, state.commerce(), specialist);
            case "commission" -> CommerceService.quoteRecipe(viewer, data, state.commerce(), specialist, recipe);
            case "enchant" -> CommerceService.quoteEnchant(viewer, data, state.commerce(), specialist);
            case "brew" -> CommerceService.quoteBrew(viewer, data, state.commerce(), specialist);
            case "manager" -> CommerceService.quoteManager(viewer.server, data, specialist, 7);
            case "security" -> CommerceService.quoteSecurity(viewer, data, specialist, 7);
            case "insurance" -> CommerceService.quoteInsurance(7);
            default -> throw new IllegalArgumentException("Unknown service.");
        };
    }
    private static Outcome offer(ServerPlayer viewer, SocietyServicesState state, String verb, String target, String value, String location) {
        UUID specialist = verb.equals("insurance") ? null : uuid(target);
        ResourceLocation recipe = verb.equals("commission") ? recipe(viewer, value) : null;
        var quoted = quote(viewer, state, verb, specialist, recipe);
        if (!quoted.available()) return new Outcome(false, quoted.message());
        boolean heldService=List.of("repair","enchant","brew").contains(verb);
        boolean recipeOutput=verb.equals("commission");
        ItemStack subjectStack=heldService?viewer.getMainHandItem():recipeOutput
                ?viewer.server.getRecipeManager().byKey(recipe).orElseThrow().value().getResultItem(viewer.registryAccess()):ItemStack.EMPTY;
        String subject=subjectStack.isEmpty()?display(verb):subjectStack.getHoverName().getString();
        var preview=new QuotePreview(quoted.fee(),quoted.days(),CommerceService.previewItem(subjectStack,viewer.registryAccess()),
                heldService?CommerceService.previewItem(viewer.getOffhandItem(),viewer.registryAccess()):null,recipeOutput);
        OFFERS.put(viewer, new Offer(UUID.randomUUID(), verb, specialist, recipe, quoted.fee(), quoted.days(),
                viewer.server.overworld().getGameTime() + 1200, subject + ": " + quoted.message(),
                viewer.getMainHandItem().copy(), viewer.getOffhandItem().copy(),
                viewer.getInventory().items.stream().map(ItemStack::copy).toList(), location, preview));
        return new Outcome(true, "Review the " + quoted.fee() + " gold offer below. Payment starts only when you accept.");
    }
    private static Outcome acceptOffer(ServerPlayer viewer, SocietyServicesState state, UUID id, Scope scope) {
        Offer offered = OFFERS.get(viewer);
        if (offered == null || !offered.id().equals(id)) return new Outcome(false, "This offer is no longer available.");
        if (!offered.location().equals(scope == null ? "" : scope.id()))
            return new Outcome(false, "Return to the service counter that issued this offer.");
        if (scope != null && !scope.permits(Page.SERVICES, offered.verb(), offered.specialist() == null ? "insurance" : offered.specialist().toString()))
            return new Outcome(false, "This specialist is no longer assigned to this counter. Request a current quote.");
        OFFERS.remove(viewer);
        if (viewer.server.overworld().getGameTime() > offered.expires()) return new Outcome(false, "The offer expired. Request a current quote.");
        if (List.of("repair", "commission", "enchant", "brew").contains(offered.verb())) {
            boolean same = ItemStack.matches(offered.held(), viewer.getMainHandItem()) && ItemStack.matches(offered.material(), viewer.getOffhandItem())
                    && offered.inventory().size() == viewer.getInventory().items.size();
            for (int i = 0; same && i < offered.inventory().size(); i++) same = ItemStack.matches(offered.inventory().get(i), viewer.getInventory().getItem(i));
            if (!same) return new Outcome(false, "Your item or inventory materials changed. Request a new quote.");
        }
        var current = quote(viewer, state, offered.verb(), offered.specialist(), offered.recipe());
        if (!current.available() || current.fee() != offered.fee() || current.days() != offered.days())
            return new Outcome(false, "The service or price changed. Request a current quote.");
        var data = SocietyServices.nativeData(viewer.server);
        return outcome(switch (offered.verb()) {
            case "repair" -> CommerceService.commissionRepair(viewer, data, state.commerce(), offered.specialist());
            case "commission" -> CommerceService.commissionRecipe(viewer, data, state.commerce(), offered.specialist(), offered.recipe());
            case "enchant" -> CommerceService.commissionEnchant(viewer, data, state.commerce(), offered.specialist());
            case "brew" -> CommerceService.commissionBrew(viewer, data, state.commerce(), offered.specialist());
            case "manager" -> CommerceService.hireManager(viewer, data, state.commerce(), offered.specialist(), 7);
            case "security" -> CommerceService.hireSecurity(viewer, data, state.commerce(), offered.specialist(), 7);
            case "insurance" -> CommerceService.buyInsurance(viewer, data, state.commerce(), 7);
            default -> throw new IllegalArgumentException("Unknown service.");
        });
    }

    private static void storyRows(ServerPlayer viewer, SocietyDirectory.Projection result) {
        for (var offer : NativeStoryRuntime.offers(viewer)) {
            var actions = new ArrayList<Action>();
            if (offer.available()) actions.add(action("story_accept", "Accept defense", "Optional: defeat one original escaped monster from this episode."));
            if (offer.status() == StoryDefense.Status.ACCEPTED)
                actions.add(action("story_abandon", "Abandon defense", "Stop tracking this personal objective. The crisis continues."));
            result.add(row(offer.incident() + "/" + offer.episode(), "Optional story · " + offer.name(),
                    List.of(offer.country() + " · public origin " + offer.x() + ", " + offer.z(),
                            "Episode " + offer.episode() + " · " + display(offer.status()),
                            offer.liveTarget() ? "Defeat one original escaped monster from this incident." : "No current eligible escaped monster target.",
                            "Private participation only; no additional payment or progression."), actions));
        }
        for (var offer : NativeStoryObjectives.offers(viewer)) {
            var actions = new ArrayList<Action>();
            if (offer.available()) actions.add(action("field_accept", "Accept objective", "Track this optional field objective."));
            if (offer.surveyable()) actions.add(action("field_survey", "Survey", "Verify the objective at your actual current location."));
            if (offer.status() == StoryObjectives.Status.ACCEPTED)
                actions.add(action("field_abandon", "Abandon objective", "Stop tracking this personal objective."));
            String goal = offer.type() == StoryObjectives.Type.SCOUT
                    ? "Observe a real living escapee within 32 blocks and line of sight."
                    : "Return to the loaded breach origin after verified native clearance.";
            result.add(row(offer.incident() + "/" + offer.episode() + "/" + offer.type().name(),
                    (offer.type() == StoryObjectives.Type.SCOUT ? "Reconnaissance" : "Recovery survey") + " · " + offer.name(),
                    List.of(offer.country() + " · public origin " + offer.x() + ", " + offer.z(),
                            "Episode " + offer.episode() + " · " + display(offer.status()), goal,
                            "Optional private objective. No additional rewards."), actions));
        }
        for(var offer:com.huntersandgates.citylife.CityStoryWork.offers(viewer)){
            var actions=new ArrayList<Action>();
            if(offer.available())actions.add(action("city_story_accept","Accept objective","Track the real native opportunity."));
            if(offer.actionable()){
                boolean rescue=offer.type()==StoryObjectives.Type.CIVILIAN_RESCUE;
                String label=rescue?(offer.status()==StoryObjectives.Status.DISPATCHED?"Confirm arrival":"Dispatch evacuee")
                        :"Sponsor ("+offer.fee()+" gold)";
                actions.add(action("city_story_work",label,rescue?"Use the existing emergency journey and verify the living civilian."
                        :"Pay the existing provider for one actual verified contribution."));
            }
            if(offer.status()==StoryObjectives.Status.ACCEPTED||offer.status()==StoryObjectives.Status.DISPATCHED)
                actions.add(action("city_story_abandon","Abandon objective","Only stop personal tracking; native journeys continue."));
            result.add(row(offer.source()+"/"+offer.type().name(),offer.name(),
                    List.of(offer.address(),display(offer.status()),
                            offer.type()==StoryObjectives.Type.CIVILIAN_RESCUE?"No new player fee. Confirm arrival at the actual safe facility."
                                    :"Actual native work costs "+offer.fee()+" gold; no extra reward."),actions));
        }
        for (var entry : NativeStoryObjectives.journal(viewer))
            result.add(row(entry.root() + "/" + entry.type().name(), "Your story · " + display(entry.type()) + " · " + entry.name(),
                    List.of("Accepted cycle " + entry.cycle(), display(entry.status()), "Private participation record."),
                    entry.status() == StoryObjectives.Status.ACCEPTED || entry.status() == StoryObjectives.Status.FUNDED ||
                            entry.status() == StoryObjectives.Status.DISPATCHED
                            ? List.of(action("context_abandon","Abandon story","Stop tracking your own objective without changing native activity or escrow."))
                            : List.of()));
        for (var entry : NativeStoryRuntime.journal(viewer))
            result.add(row(entry.root().toString(), "Your defense journal · " + entry.name(),
                    List.of("Accepted cycle " + entry.cycle(), display(entry.status()), entry.detail(),
                            "Private to this authenticated Hunter."),
                    entry.status() == StoryDefense.Status.ACCEPTED
                            ? List.of(action("story_journal_abandon", "Abandon defense", "End your own retained tracking, including an earlier episode. Native crises and rewards are unchanged."))
                            : List.of()));
    }

    private static void monsterCrisisRows(ServerPlayer viewer, SocietyDirectory.Projection result) {
        var countries = CountryServer.data(viewer.getServer());
        for (var report : com.huntersandgates.monster.MonsterSocietyServer.crisisReports(viewer)) {
            int country = countries.healthy() ? countries.state().countryAt(report.x(),report.z()) : -1;
            result.add(row("outbreak-" + report.id(), report.name() + " · " + display(report.phase()),
                    List.of(countryName(viewer,country) + " · breach origin " + report.x() + ", " + report.z(),
                            "Assessed threat " + report.threat() + " · " + report.witnessedAreas() + " witnessed colony areas",
                            report.confirmedLosses() + " confirmed monster losses · " + report.deployedHunters() + " Hunters deployed over this response",
                            report.advisory(), "World day " + report.reportedDay()), List.of())
                    .withCard(new Crisis(CrisisPhase.valueOf(report.phase().name()),report.threat(),report.x(),report.z(),
                            report.witnessedAreas(),report.confirmedLosses(),report.deployedHunters(),report.reportedDay(),
                            com.huntersandgates.monster.MonsterSocietyServer.witnessedMap(viewer,report.id()))));
        }
    }

    private static SocietyDirectory.Projection rows(ServerPlayer viewer, HunterSocietySavedData data, SocietyServicesState state, Page page, String location) {
        var result = new SocietyDirectory.Projection(page);
        boolean edit = CountryServer.canEdit(viewer);
        switch (page) {
            case TOURNAMENTS -> result = TournamentService.directory(viewer);
            case OVERVIEW -> {
                result.section(Section.SUMMARY);
                result.addAll(com.huntersandgates.evolution.time.CalendarPhone.overview(viewer));
                result.add(row("society", "Hunter society", List.of(
                        data.allHunterProfiles().size() + " native Hunter identities · " + GuildSavedData.get(viewer.serverLevel()).allGuilds().size() + " guilds",
                        "Society day " + Math.max(0, data.getSimulationCycle()) + " · independent and guild careers",
                        "Hunters make decisions through the native society while the world is running."), List.of()));
                result.add(row("life", "Careers and relationships", List.of(
                        state.life().people().size() + " biographies · " + state.life().academies().size() + " academy organizations",
                        "Training, shared missions and nearby conversations create lasting memories.",
                        "Specialists accept commissions; instructors teach compatible students."), List.of()));
                result.add(row("civil", "Association and public records", List.of(
                        state.civic().registrations().size() + " registrations · " + state.civic().investigations().size() + " recorded cases",
                        "Public ranks and disclosed achievements determine what society knows.",
                        "Optional crime intensity: " + state.civic().crimeIntensity()), List.of()));
                result.add(row("work", "Offscreen society", List.of(
                        "Life backlog: " + state.life().backlog() + " · Association backlog: " + state.civic().pendingCount(),
                        "Saved work resumes in bounded batches; closed worlds remain paused.",
                        "Countries and city sites are available in the Countries screen."), List.of()));
                if (state.civic().untrackedPopulation() > 0) result.add(row("registry-capacity", "Association registry capacity", List.of(
                        state.civic().untrackedPopulation() + " additional native identities await registry capacity.",
                        "Existing licenses, history and active services continue to be processed."), List.of()));
                for(var debrief:com.huntersandgates.society.raid.NativeRaidDebriefs.views(viewer,data,state))
                    result.add(row("debrief-"+debrief.hunter(),"Raid debrief · "+safe(debrief.name(),120),List.of(
                            display(debrief.outcome())+" · native threat "+debrief.threat()+" · day "+debrief.cycle(),
                            "Recorded condition: "+display(debrief.condition()),
                            debrief.resting()?"Rest preferred through day "+(debrief.restUntil()-1)
                                    :"No additional tactical rest restriction",
                            "Current guild roster only; observed native result, not a second settlement."),List.of()));
                for (var organization : GuildOrganizationService.views(viewer, data, state.commerce())) {
                    result.section(Section.GUILDS);
                    var nativeGuild = GuildSavedData.get(viewer.server.overworld()).getGuild(organization.guildId());
                    boolean owns = nativeGuild != null && viewer.getUUID().equals(nativeGuild.ownerUUID);
                    var guildActions = new ArrayList<Action>();
                    if (owns) guildActions.add(action("branch_open", "Open regional office", "Enter a country name. Costs 500 guild gold plus 25 gold per active day."));
                    if (organization.maySponsor()) guildActions.add(action("guild_sponsor", "Business sponsorship", "Ask this economic guild to fund a future recorded native gate clear."));
                    var crest = com.huntersandgates.immersion.GuildCrest.of(organization.guildId());
                    if (com.huntersandgates.immersion.GuildBrandingService.isMember(viewer,organization.guildId()))
                        guildActions.add(action("guild_banner","Decorate banner","Main hand: one blank banner. Off hand: two matching dyes. "+crest.materials()+"."));
                    if (guildActions.size()<4 && com.huntersandgates.immersion.GuildPublicityService.localNotice(
                            viewer,data,state,organization.guildId())!=null)
                        guildActions.add(action("guild_notice","Print guild notice","One empty map and ink sac. Meet a local reporter. Dated directory notice, not a recruitment contract."));
                    result.add(row(organization.guildId().toString(), "Guild · " + organization.name(),
                            List.of("Leader: " + safe(organization.leader(), 160), organization.politics(),organization.financialStatus(),
                                    organization.branches().size() + " regional recruitment offices",crest.description()), guildActions));
                    result.section(Section.OFFICES);
                    for (var branch : organization.branches()) result.add(row(organization.guildId() + "/" + branch.country(),
                            organization.name() + " · " + branch.name(), List.of(display(branch.status()), branch.lastRecruitment(),
                                    "Funded offices make lawful native recruitment offers."), branch.mayClose()
                                    ? List.of(action("branch_close", "Close office", "Withdraw unaccepted regional offers and stop future upkeep.")) : List.of()));
                }
            }
            case HUNTERS -> {
                for (var profile : data.allHunterProfiles().stream().filter(p -> p != null && p.hunterId != null)
                        .sorted(Comparator.comparing(p -> safe(p.name, 192))).toList()) {
                    var registration = state.civic().registration(profile.hunterId);
                    if (registration != null && registration.concealed()) continue;
                    var publicLife = state.life().publicView(profile.hunterId);
                    var actions = new ArrayList<Action>(); actions.add(action("talk", "Talk", "Meet this Hunter nearby and outside combat."));
                    switch (com.huntersandgates.immersion.ProfessionDutyService.publicDuty(state, profile.hunterId)) {
                        case GATE_INSPECTION -> actions.add(action("profession_duty", "Ask Gate assessment", "Meet this inspector near a visible local Gate."));
                        case PUBLIC_NEWS -> actions.add(action("profession_duty", "Ask local news", "Meet this reporter to hear an existing verified local headline."));
                        case SECURITY_ADVISORY -> actions.add(action("profession_duty", "Ask safety advisory", "Meet this available officer, soldier or Association responder for current local public emergency information."));
                        case RANK_REVIEW -> actions.add(action("profession_duty", "Review rank assessment", "Meet an assigned evaluator to review your own existing native assessment. This does not register or change your rank."));
                        case MEDICAL_CARE -> actions.add(action("profession_duty", "Request first aid", "Meet the available medic while wounded and outside combat. Limited to one basic treatment per medic per society day."));
                        case GATE_RESOURCES -> actions.add(action("profession_duty", "Gate resource status", "Meet an available worker from your own guild at its native mining claim."));
                        case PORTER -> {
                            actions.add(action("profession_duty", "Gate resource status", "Meet your own guild's available porter near its mining claim."));
                            actions.add(action("porter_collect", "Collect gate crystals", "Request the existing native collection action; current guild operating authority is required."));
                        }
                        default -> {}
                    }
                    if (edit && publicLife != null && publicLife.active() && !profile.canonical) {
                        actions.add(action("career", "Set career", "Enter a career name, e.g. Police Officer, Soldier, Gate Miner, Material Collector, Porter, Medical Worker, Reporter or Instructor."));
                        if (actions.size() < 4)
                            actions.add(action("mentor", "Choose mentor", "Enter the full name of a compatible instructor."));
                    }
                    if (actions.size() < 4 && registration != null)
                        actions.add(action("intelligence", "Report · 25 gold", "A local broker compiles disclosed records. Same-day repeats are free."));
                    String rank = NativeSocietyPresentationBridge.publicStatus(viewer.getServer(), profile.hunterId)
                            .map(status -> status.registeredRank().name()).orElse(safe(profile.rank, 16));
                    String career = publicLife == null ? "Career registration pending" : display(publicLife.career()) + " · " + display(publicLife.specialty());
                    var biographyRecord = state.life().person(profile.hunterId);
                    if (registration != null && biographyRecord != null && biographyRecord.credential() != null)
                        career += " · " + biographyRecord.credential().tier().label;
                    var guild = profile.slrGuildId == null ? null : GuildSavedData.get(viewer.getServer().overworld()).getGuild(profile.slrGuildId);
                    String affiliation = guild == null
                            ? publicLife != null && publicLife.career().immersionProfession() ? "No guild affiliation" : "Independent Hunter"
                            : "Guild: " + safe(guild.name, 160);
                    var details = new ArrayList<>(List.of(career, affiliation,
                            publicLife == null ? "" : "Current routine: " + display(publicLife.routine())));
                    if (edit && publicLife != null) {
                        details.add("Owner view · " + state.life().ageDescription(profile.hunterId, data.getSimulationCycle()));
                        if (state.life().physiologyPolicy() != null)
                            details.add("Owner view · " + state.life().physiologyDescription(profile.hunterId));
                        var household = com.huntersandgates.society.life.LifeFamilyService.householdViews(state.life(), profile.hunterId, data.getSimulationCycle());
                        if (!household.isEmpty()) details.add("Owner view · household: " + String.join(", ", household.stream()
                                .map(child -> child.name() + " (" + state.life().ageDescription(child.id(), data.getSimulationCycle()) + ", " + display(child.stage()) + ")").toList()));
                        var biography = state.life().person(profile.hunterId);
                        if (biography != null && biography.partner() != null) {
                            var partner = data.getHunterProfile(biography.partner());
                            details.add("Owner view · partner: " + (partner == null ? "Recorded in family history" : safe(partner.name, 160)));
                        }
                    }
                    var national = state.civic().nationalAward(profile.hunterId);
                    String distinction = national != null && registration != null && !registration.concealed()
                            ? " • NATIONAL" : "";
                    result.section(guild==null?Section.INDEPENDENT:Section.MEMBERS);
                    var disclosed=state.civic().publicProfile(profile.hunterId).orElse(null);
                    var dossier=disclosed==null?new Dossier(rank,false,"","","",0,0,0)
                            :new Dossier(rank,true,safe(countryName(viewer,disclosed.country()),128),
                                    disclosed.license().name(),safe(disclosed.title(),80),
                                    disclosed.raids(),disclosed.rescues(),disclosed.discoveries(),visiblePresence(viewer,profile));
                    dossier=dossier.withEvolution(NativeEvolutionPresentation.ownerView(viewer,profile));
                    result.add(row(profile.hunterId.toString(), "[" + rank + distinction + "] " + safe(profile.name, 160), details, actions).withCard(dossier));
                }
            }
            case ACADEMY -> {
                result.section(Section.INSTITUTIONS);
                for (var academy : LifeService.academyViews(viewer.getServer())) result.add(row(Integer.toString(academy.country()), academy.name(),
                        List.of(countryName(viewer, academy.country()), "Instructors: " + (academy.instructors().isEmpty() ? "No available instructors" : String.join(", ", academy.instructors())),
                                academy.students() + " students · " + academy.completedLessons() + " completed lessons",
                                academy.graduates() + " disclosed qualifications · " + academy.advancedGraduates() + " advanced graduates"), List.of()));
                var course=PlayerAcademyService.view(viewer,state);
                var courseActions=new ArrayList<Action>();
                if(course.canEnroll())courseActions.add(action("academy_enroll","Enroll course","Begin this practical course. Only new disclosed verified native gate clears count; no tuition or XP grant."));
                if(course.canExam())courseActions.add(action("academy_exam","Take examination","Review the completed practical requirement with an available local instructor. Certificate only; no rank or power is granted."));
                if(course.canWithdraw())courseActions.add(action("academy_withdraw","Withdraw course","End this enrollment without deleting earned certificates. A new course starts from the current clear count."));
                var card=course.card();
                result.section(Section.PLAYER_TRAINING).add(row(course.target(),"Your academy qualifications",
                        List.of(card.nextCourse(),card.country()<0?"No current academy region":countryName(viewer,card.country()),
                                "Certificates "+card.certificates().size()+"/3 · "+(card.enrolled()?card.progress()+"/"+card.required()+" new verified clears":"Not currently enrolled"),
                                course.notice(),"Practical certificates are personal academic records, not native ranks, abilities or XP."),
                        courseActions).withCard(card));
                result.section(Section.TRAINING_INFO).add(row("academy", "Academy training guide", List.of(
                        "Experienced Hunters can choose instruction, or the world owner can assign that career.",
                        "Students need a compatible specialty and residence, and funds for tuition.",
                        "Lessons consume time, native fatigue and real payment.",
                        "World owners may select NPC mentors. Registered players can enroll in practical field courses from Your courses; certificates require newly recorded native gate clears."), List.of()));
                result.add(row("academy-programs", "Earned academy qualifications", List.of(
                        "Foundations: 8 paid lessons.",
                        "Field qualification: 20 paid lessons, 5 raids and 2 victories.",
                        "Advanced specialization: 40 paid lessons, 12 raids and 6 victories.",
                        "Assessments follow actual paid training; graduation grants no extra rank, XP or gold."), List.of()));
            }
            case MARKET, SERVICES -> commerceRows(viewer, data, state, page, result);
            case ASSOCIATION -> {
                var civic = CivicService.snapshot(viewer, state.civic());
                var license = civic.ownLicense();
                boolean registered = license != null && license.status() != CivicState.LicenseStatus.UNREGISTERED;
                result.section(Section.LICENSE);
                var licenseActions = new ArrayList<Action>();
                if (!registered) licenseActions.add(action("register", "Register", "Register your native Hunter identity."));
                else {
                    licenseActions.add(action("disclosure", license.concealed() ? "Disclose record" : "Conceal record", "Change disclosure of your public achievements."));
                    if (license.status() == CivicState.LicenseStatus.ACTIVE)
                        licenseActions.add(action("license_card", "Collect license", "Receive your physical license in an empty inventory slot. Right-click to read the current registration."));
                }
                result.add(row("license", "Your Hunter license", List.of(!registered ? "Not registered" :
                        "Registered " + license.rank() + " · " + countryName(viewer, license.country()),
                        license == null ? "Complete your native awakening before registering." : "Status: " + display(license.status()),
                        "Guild membership is optional."), licenseActions));
                result.section(Section.EMERGENCIES);
                monsterCrisisRows(viewer,result);
                result.section(Section.DEPARTMENTS);
                for (var office : civic.departments()) result.add(row("office-" + office.country() + "-" + office.department(),
                        countryName(viewer, office.country()) + " · " + display(office.department()),
                        List.of("Staff: " + (office.staff().isEmpty() ? "Awaiting qualified personnel" : String.join(", ", office.staff())),
                                "Completed case work: " + office.completedCases()), List.of()));
                result.section(Section.CASES);
                for (var warrant : civic.warrants()) result.add(row(warrant.id().toString(), "Warrant · " + warrant.name(),
                        List.of(display(warrant.offense()) + " · " + countryName(viewer, warrant.country()), "Valid through society day " + warrant.until()),
                        edit ? List.of(action("case_resolve", "Resolve case", "Record that this case has been resolved."),
                                action("case_dismiss", "Dismiss case", "Exonerate the subject and close the case.")) : List.of()));
                result.section(Section.COUNCILS);
                for (var award : state.civic().nationalAwards()) {
                    var person = state.civic().registration(award.hunter());
                    if (person == null || person.concealed()) continue;
                    result.add(row("national-"+award.hunter(),"National-level recognition · "+safe(person.name(),120),
                            List.of(countryName(viewer,award.country())+" · awarded on day "+award.cycle(),
                                    award.clears()+" recorded clears · "+award.rescues()+" verified rescues",
                                    "Civic distinction, separate from the registered Hunter rank."),List.of()));
                }
                for (var council : civic.councils()) result.add(row("council-" + council.country(), countryName(viewer, council.country()) + " elite council",
                        List.of(String.join(", ", council.members()), "Elected on society day " + council.electedCycle()), List.of()));
                for (var decision : CivicService.councilDecisions(state.civic())) result.add(row("decision-" + decision.country(),
                        countryName(viewer, decision.country()) + " council decision", List.of(decision.decision(),
                                decision.voters() + " participating members · day " + decision.cycle()), List.of()));
                result.section(Section.CASES);
                for (var investigation : CivicService.reviewableCases(viewer, state.civic())) {
                    var actions = new ArrayList<Action>();
                    if (investigation.canFund()) actions.add(action("case_fund", "Fund investigation", "Enter gold for independent case work. Payment never depends on conviction."));
                    var story = NativeStoryObjectives.caseStatus(viewer,investigation.id());
                    if (investigation.canFund() && story == StoryObjectives.Status.NOT_STARTED)
                        actions.add(action("story_case_accept", "Track investigation", "Optional story: sponsor real independent case work using the native funding action."));
                    if (story == StoryObjectives.Status.ACCEPTED || story == StoryObjectives.Status.FUNDED)
                        actions.add(action("story_case_abandon", "Abandon story", "Stop tracking the story, not the existing native escrow."));
                    if (investigation.canBribe()) actions.add(action("case_bribe", "Offer bribe · 200", "Pay 200 gold to a nearby receptive official. Witnesses can expose corruption."));
                    result.add(row(investigation.id().toString(), "Case · " + investigation.subject(),
                            List.of(display(investigation.offense()) + " · " + display(investigation.status()),
                                    countryName(viewer, investigation.country()), "Visible to the subject, actual witnesses and world owner.",
                                    story == StoryObjectives.Status.INCONSISTENT ? "Story archive unavailable" : "Your investigation story: " + display(story)), actions));
                }
                for (var bounty : CivicService.bounties(viewer, state.civic())) result.add(row(bounty.id().toString(), "Investigation contract",
                        List.of(bounty.amount() + " gold · " + display(bounty.status()), "Assigned recipient: " + bounty.recipient()),
                        bounty.canRefund() ? List.of(action("case_refund", "Refund unused funds", "Return your unspent investigation funding.")) : List.of()));
                for (var sanction : CivicService.guildSanctions(viewer.server, state.civic())) result.add(row("sanction-" + sanction.guild(),
                        "Guild sanction · " + sanction.name(), List.of(sanction.reason(), sanction.cases() + " supported cases across "
                                + sanction.members() + " members", countryName(viewer, sanction.country())), List.of()));
                // Only the owner can see this experimental diagnostic. Do not publish debug colonies as real gate crises.
                result.section(Section.EMERGENCIES);
                if (edit) for (var sighting : com.huntersandgates.monster.MonsterSocietyServer.knownSightings(viewer)) {
                    var countries = CountryServer.data(viewer.getServer());
                    int country = countries.healthy() ? countries.state().countryAt(sighting.x(),sighting.z()) : -1;
                    String outcome = switch (sighting.outcome()) {
                        case ACTIVE -> "Projected guard active"; case RETURNED -> "Projection released"; case DEFEATED -> "Observed guard defeated";
                    };
                    result.add(row("monster-" + sighting.guardId(), "Experimental monster sighting · " + display(sighting.species()),
                            List.of(countryName(viewer,country) + " · " + sighting.x() + ", " + sighting.z(),
                                    "Ecology day " + sighting.lastDay() + " · " + outcome,
                                    sighting.sightings() + " observed projections · " + sighting.defeats() + " defeats",
                                    "Owner test report; not a confirmed gate break or territory clearance."), List.of()));
                }
            }
            case NEWS -> {
                result.section(Section.REPORTS);
                result.add(row("world-history", "World History", List.of(
                        "Browse public regional history, earlier eras, Hunter achievements and crisis records.",
                        "Public chronology is read-only; private story records stay in your own journal."),
                        List.of(action("history_open", "Open archive", "Read the public chronological archive."))));
                storyRows(viewer, result);
                int relationIndex = 0;
                for (var relation : NativeGuildPolitics.publicRelations(viewer.getServer()))
                    result.add(row("guild-politics-" + relationIndex++, relation.first() + " / " + relation.second(),
                            List.of("Guild relations: " + display(relation.relation()), "Recorded cycle " + relation.cycle(),
                                    relation.operational() ? "Existing guild relationship" : "Historical relationship; no longer actionable",
                                    "Based on actual cooperation and economic/recruitment contests. No automatic armed conflict."), List.of()));
                result.section(Section.OUTBREAKS);
                monsterCrisisRows(viewer,result);
                result.section(Section.REPORTS);
                for(var report:com.huntersandgates.society.commerce.NpcArtifactScout.publicReports(viewer.server)){
                    long age=viewer.server.overworld().getGameTime()-report.observedAt();
                    result.add(row("gate-survey-"+report.gate(),"Public Gate survey · "+report.rank(),
                        List.of("Overworld X "+report.x()+" · Y "+report.y()+" · Z "+report.z(),
                            "Native binding: "+report.dungeon(),"Observed "+age+" ticks ago · revalidated at refresh.",
                            "Information only. Recheck the Gate and normal entry requirements."),List.of()));
                }
                for(var feature:com.huntersandgates.immersion.HunterPublicityService.localFeatures(viewer,data,state.civic()))
                    result.add(row("spotlight-"+feature.subject(),"Hunter Spotlight · "+feature.name(),
                            List.of("Public rank: "+feature.rank(),"Recent verified named local reports · last on day "+feature.latest(),
                                    feature.counts().summary(),"Historical collectibles; visit a local reporter with printing materials."),
                            List.of(action("print_spotlight","Print magazine","Main hand: one blank book. Off hand: ink sac. Requires a nearby available local reporter."),
                                    action("print_hunter_card","Print collector card","Main hand: one plain paper. Off hand: ink sac. Requires a nearby available local reporter."),
                                    action("print_hunter_poster","Print wall poster","Main hand: one empty map. Off hand: ink sac. Hang the resulting locked map in an item frame."))));
                result.section(Section.RANKINGS);
                var civic = CivicService.snapshot(viewer, state.civic());
                var regions = CountryServer.data(viewer.server);
                if (regions.healthy()) {
                    var citizen = regions.state().citizen(viewer.getUUID());
                    int national = STANDINGS.getOrDefault(viewer, citizen == null ? 0 : citizen.residence());
                    result.add(row("standings", "Public achievement standings", List.of("International and " + countryName(viewer, national),
                            "Only actual recorded activities and disclosed identities appear.", "Enter a country's full name to change its national standings."),
                            List.of(action("standings_country", "Choose country", "Enter the full country name shown in Countries."))));
                    for (int scope : new int[]{-1, national}) {
                        var board = CivicService.leaderboardView(viewer.server, state.civic(), scope, 3);
                        String scopeName = scope < 0 ? "International" : countryName(viewer, scope);
                        result.add(row("rising-status-" + scope, scopeName + " · Rising Hunters",
                                List.of(board.rising().notice(), board.rising().windowDescription(),
                                        "Each disclosed archived raid, rescue or discovery counts once."), List.of()));
                        for (var entry : board.entries()) result.add(row("board-" + scope + "-" + entry.category() + "-" + entry.id(),
                                scopeName + " · " + display(entry.category()),
                                List.of(entry.name() + " · " + entry.score(), entry.title(), entry.source()), List.of()));
                    }
                }
                result.section(Section.CHALLENGES);
                for (var challenge : CivicService.competitions(state.civic())) result.add(row(challenge.id().toString(),
                        "Raid challenge · " + challenge.first() + " / " + challenge.second(),
                        List.of(display(challenge.status()) + " · ends on society day " + challenge.endsCycle(),
                                "Recorded clears: " + challenge.firstClears() + " / " + challenge.secondClears(),
                                challenge.winner().isBlank() ? "No recorded winner" : "Winner: " + challenge.winner()), List.of()));
                result.section(Section.REPORTS);
                for (var news : civic.news().reversed().stream().sorted(Comparator.comparingLong(CivicService.PublicNews::cycle).reversed()).toList())
                    result.add(row(news.id().toString(),display(news.topic())+" · "+news.name(),
                        List.of(news.detail(),countryName(viewer,news.country())+" · day "+news.cycle()
                                +(news.verified()?" · verified report":" · unverified report")),List.of())
                            .withCard(new NewsArticle(ArticleKind.REPORT,news.topic().name(),safe(countryName(viewer,news.country()),128),
                                    news.cycle(),news.anonymous(),news.verified(),safe(news.detail(),256))));
                result.section(Section.MEMORIALS);
                for (var memorial : civic.memorials().stream().sorted(Comparator.comparingLong(CivicState.Memorial::cycle).reversed()).toList()){
                    String body=memorial.raids()+" recorded raids · "+memorial.rescues()+" recorded rescues";
                    result.add(row("memorial-"+memorial.subject(),"In memory of "+memorial.name(),
                            List.of(countryName(viewer,memorial.country())+" · day "+memorial.cycle(),body),List.of())
                            .withCard(new NewsArticle(ArticleKind.MEMORIAL,"MEMORIAL",safe(countryName(viewer,memorial.country()),128),
                                    memorial.cycle(),false,false,body)));
                }
                if (result.isEmpty()) result.section(Section.REPORTS).add(row("news", "No public reports yet", List.of("News appears after recorded society events and disclosed achievements."), List.of()));
            }
            case SETTINGS -> settingsRows(viewer, state, edit, result);
        }
        Offer offered = OFFERS.get(viewer);
        if (offered != null && viewer.server.overworld().getGameTime() > offered.expires()) { OFFERS.remove(viewer); offered = null; }
        if (offered != null && offered.location().equals(location)) result.pinQuote(row(offered.id().toString(), "Service offer · " + offered.fee() + " gold",
                List.of(offered.detail(), offered.days() + " society days · materials, if required, are additional",
                        "This quote expires after one minute of active world time."),
                List.of(action("accept_offer", "Accept service", "Pay the quoted amount and begin this service."),
                        action("decline_offer", "Dismiss offer", "Close this quote without payment."))).withCard(offered.preview()));
        return result;
    }

    private static void commerceRows(ServerPlayer viewer, HunterSocietySavedData data, SocietyServicesState state, Page page, SocietyDirectory.Projection result) {
        var commerce = CommerceService.snapshot(viewer, data, state.commerce());
        if (page == Page.MARKET) {
            result.section(Section.PAYMENTS);
            result.add(row("proceeds", "Your market payments", List.of(commerce.pendingProceeds() + " gold ready to collect",
                    "Auction bids and fixed-price items use the same original warehouse escrow.",
                    "Filter with grade:S, rarity:RARE or type:WEAPON. Clear the filter to show all listings.",
                    "New marked Hunter Press books/cards can be auctioned as individual collectibles; actual NPC collectors may bid."), commerce.pendingProceeds() > 0
                    ? List.of(action("proceeds_claim", "Collect gold", "Collect your settled sales and outbid refunds.")) : List.of()));
            result.section(Section.AUCTIONS);
            var held=viewer.getMainHandItem();
            if(viewer.isAlive()&&!viewer.isRemoved()&&!viewer.isSpectator()&&CommerceService.listingEligible(held,true))
                result.add(row("fixed-listing","List held item at fixed price",
                    List.of(held.getHoverName().getString()+" ×"+held.getCount(),
                        "Enter the total stack price in the gold field. The original item remains in escrow for three society days."),
                    List.of(action("fixed_price_open","List at fixed price","Enter the whole stack price. No sale or gold is created until a buyer pays."))));
            for(var feature:com.huntersandgates.immersion.HunterPublicityService.localFeatures(viewer,data,state.civic()))
                result.add(row("press-"+feature.subject(),"Press commission · "+feature.name(),
                        List.of("Current public rank: "+feature.rank(),feature.counts().summary(),
                                com.huntersandgates.immersion.PublicityOrder.LABOR_GOLD+" gold labor + actual materials. Collect completed orders in Services.",
                                "Subject must still qualify when printed; canceled orders return materials and labor."),
                        List.of(action("commission_magazine","Order magazine","One plain book + ink sac. Meet a reporter; 10 gold prepaid."),
                                action("commission_card","Order collector card","One plain paper + ink sac. Meet a reporter; 10 gold prepaid."))));
            var regional = com.huntersandgates.society.commerce.RegionalAuctionMarket.capture(
                    viewer.getServer(), state.commerce(), data.getSimulationCycle());
            int marketCountry = regional.residence(com.huntersandgates.society.commerce.CommerceState.Owner.player(viewer.getUUID()));
            if (marketCountry >= 0) for (var entry : regional.entries(marketCountry, 12)) {
                var itemId = net.minecraft.resources.ResourceLocation.tryParse(entry.itemId());
                var item = itemId == null ? null : net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(itemId).orElse(null);
                String label = item == null ? entry.itemId() : item.getDescription().getString();
                result.add(row("regional-" + entry.itemId(), "Regional market · " + safe(label, 120), List.of(
                        entry.units() + " listed units · " + entry.pressure().listedLots() + " active lots",
                        entry.pressure().fundedLots() + " lots with funded bids · NPC price signal " + entry.pressure().percent() + "%",
                        "Observed local listings. Located NPC purchases use lawful regional freight."), List.of()));
            }
            if (marketCountry >= 0) {
                long awaiting = state.commerce().lots().stream().filter(l -> l.status ==
                        com.huntersandgates.society.commerce.CommerceState.LotStatus.IN_TRANSIT
                        && l.stockCountry == marketCountry).count();
                if (awaiting > 0) result.add(row("regional-freight","Regional freight",List.of(
                        awaiting + " owned auction lots awaiting or undergoing regional transport.",
                        "Cargo remains in the existing warehouse until lawful travel is completed.",
                        "No goods or wallet balances are generated by delivery."),List.of()));
            }
            for (var auction : commerce.auctions()) {
                var actions = new ArrayList<Action>();
                if(auction.status().equals("FIXED_PRICE")){
                    String quoted=Long.toString(auction.reserve());
                    if(auction.mayBid())actions.add(action("fixed_price_buy","Buy at fixed price",
                        "Enter the displayed total "+quoted+" gold to confirm purchase of the original whole lot."));
                    if(auction.ownSeller())actions.add(action("fixed_price_cancel","Cancel listing",
                        "Enter the displayed total "+quoted+" gold to confirm cancellation. Claim your original item from the warehouse."));
                    result.add(row(auction.id().toString(),auction.title(),
                        com.huntersandgates.society.commerce.MarketListingDetails.append(List.of("Fixed price · "+quoted+" gold total",
                            "Closes on society day "+auction.endsCycle()+(auction.ownSeller()?" · your listing":"")
                                +" · Enter exact price; collect from warehouse."),auction.details()),actions));
                    continue;
                }
                if (auction.mayBid()) actions.add(action("auction_bid", "Place bid", "Enter a gold amount. The bid is funded from your native wallet."));
                if (auction.ownSeller() && auction.currentBid() == 0) actions.add(action("auction_cancel", "Cancel auction", "Unbid lots can be withdrawn and claimed."));
                result.add(row(auction.id().toString(), auction.title(), com.huntersandgates.society.commerce.MarketListingDetails.append(List.of("Reserve " + auction.reserve() + " gold · funded bid " + auction.currentBid(),
                        "Closes on society day " + auction.endsCycle() + (auction.ownSeller() ? " · your auction" : "")),auction.details()), actions));
            }
            result.section(Section.WAREHOUSE);
            for (var lot : commerce.lots()) if (lot.mayClaim()) result.add(row(lot.id().toString(), "Warehouse · " + lot.title(),
                    List.of("Your item is ready to collect with its saved components."), List.of(action("lot_claim", "Collect item", "Keep one inventory slot empty."))));
        } else {
            result.section(Section.INSURANCE);
            result.add(row("insurance", "Hunter insurance", List.of("350 gold for seven society days of coverage.",
                    "One actual death claim, limited by collected reserves; premium is nonrefundable."),
                    List.of(action("insurance", "Review coverage", "Review the premium before accepting coverage."))));
            result.section(Section.ORDERS);
            for (var order : commerce.orders()) result.add(row(order.id().toString(), order.title(),
                    List.of(display(order.status()) + " · " + order.completedWork() + "/" + order.requiredWork() + " working days"),
                    order.mayClaim() ? List.of(action("order_claim", "Collect order", "Collect the finished work or returned materials."))
                    : order.status().equals("WORKING") ? List.of(action("order_cancel", "Cancel commission", "Stop uncompleted work and return its remaining escrow.")) : List.of())
                    .withCard(new WorkProgress(order.completedWork(),order.requiredWork())));
            result.section(Section.CONTRACTS);
            for (var contract : commerce.contractRows()) result.add(row(contract.id().toString(), "Your " + display(contract.title()) + " contract",
                    List.of(display(contract.status()) + " · through society day " + contract.endsCycle(),
                            contract.unusedRetainer() + " gold in unused retainer"), contract.mayCancel()
                            ? List.of(action("contract_cancel", "Cancel contract", "End this contract and return its refundable unused retainer.")) : List.of())
                    .withCard(new ServiceContract(ServiceKind.valueOf(contract.title()),ServiceStatus.valueOf(contract.status()),
                            contract.endsCycle(),contract.unusedRetainer())));
            result.section(Section.PROVIDERS);
            for (var specialist : commerce.specialists()) {
                var publicRegistration = state.civic().registration(specialist.id());
                if (publicRegistration != null && publicRegistration.concealed()) continue;
                var actions = new ArrayList<Action>();
                if (specialist.profession().equalsIgnoreCase("ENCHANTER")) actions.add(action("enchant", "Enchant quote", "Hold compatible equipment and an enchanted book. Review actual material and gold costs."));
                if (specialist.profession().equalsIgnoreCase("ALCHEMIST")) actions.add(action("brew", "Brewing quote", "Hold a native brewing input, reagent in your off hand, and blaze powder in inventory."));
                if (specialist.canRepair()) actions.add(action("repair", "Repair quote", "Hold a damaged item and its repair material in your off hand."));
                if (specialist.canCraft()) actions.add(action("commission", "Commission quote", "Enter the output item's name. Bring its actual ingredients; refining also needs coal."));
                if (specialist.canManage()) actions.add(action("manager", "Manager quote", "Review the cost of seven society days of management."));
                if (specialist.canSponsor()) actions.add(action("sponsor", "Request sponsor", "Ask for a funded sponsorship tied to a future recorded gate clear."));
                if (specialist.canGuard()) actions.add(action("security", "Escort quote", "Meet this independent Hunter nearby and review seven society days of local escort duty."));
                var biography = state.life().person(specialist.id());
                var provider = data.getHunterProfile(specialist.id());
                var work = new ArrayList<>(List.of(specialist.profession(),
                        "Services use native gold, real materials and available working time."));
                if (biography != null && provider != null && biography.career().specialist()) {
                    int days = biography.workDays();
                    String distinction = days >= 60 && provider.professionalReputation >= 85 ? "Master specialist"
                            : days >= 20 && provider.professionalReputation >= 60 ? "Established specialist"
                            : "Practicing specialist";
                    work.add(distinction + " · " + days + " recorded professional work days");
                }
                String profession=safe(specialist.profession(),128);
                var record=row(specialist.id().toString(),specialist.name(),work,actions);
                result.add(profession.isBlank()?record:record.withCard(new Provider(profession)));
            }
            if (result.isEmpty()) result.add(row("services", "Specialist services", List.of("Available specialists appear here as their careers develop."), List.of()));
        }
    }

    private static void settingsRows(ServerPlayer viewer, SocietyServicesState state, boolean edit, SocietyDirectory.Projection result) {
        com.huntersandgates.evolution.time.CalendarPhone.settings(viewer, result);
        result.section(Section.SIMULATION);
        result.addAll(TournamentService.policyRows(viewer));
        result.add(row("life", "Hunter lives", List.of("Autonomous new career choices: " + on(state.life().autonomousCareers()),
                "Relationships and memories: " + on(state.life().relationshipsEnabled())), edit ? List.of(
                action("careers_toggle", "Toggle careers", "Existing career decisions are retained."),
                action("relations_toggle", "Toggle relationships", "Existing memories are retained.")) : List.of()));
        result.add(row("retired-instructors:" + state.policyRevision(), "Retired instruction · optional", List.of(
                "Paid lessons with available retired instructors: " + on(state.life().retiredTeachingEnabled()),
                "Existing instructors retain their retirement and may teach compatible local pupils.",
                "Original tuition, experience, fatigue and available work time are required."), edit ? List.of(
                action("retired_teaching_toggle", state.life().retiredTeachingEnabled() ? "Pause retired instruction" : "Enable retired instruction",
                        "Allow future paid academy lessons with available retired instructors. Completed work is retained.")) : List.of()));
        result.add(row("retired-managers:" + state.policyRevision(), "Retired management · optional", List.of(
                "Paid account work with available retired managers: " + on(state.life().retiredManagementEnabled()),
                "Retired Association workers, researchers and civilian managers may collect proceeds and report completed commissions.",
                "Existing contracts require a funded retainer and actual completed work; unused funds are refundable."), edit ? List.of(
                action("retired_management_toggle", state.life().retiredManagementEnabled() ? "Pause retired management" : "Enable retired management",
                        "Allow future account work by available retired managers. Their original retirement and completed work are retained.")) : List.of()));
        result.add(row("families", "Family continuity", List.of("Household adoption and care: " + on(state.life().families().enabled()),
                state.life().families().cyclesPerYear() + " native Society cycles per legacy family year",
                "Care, adoption waiting and household spacing retain their native-cycle policies.",
                "Adult children can enter existing native replacement vacancies; no extra Hunter population."), edit ? List.of(
                action("families_toggle", "Toggle families", "Existing family records are preserved."),
                action("family_year", "Set legacy family year", "Enter 8–365 native cycles. Existing original birth records remain fixed; adopted civil chronology is separate.")) : List.of()));
        var chronology = com.huntersandgates.society.life.CivilAgingServer.status(viewer.getServer());
        result.add(row("civil-aging", "Civil aging · optional", chronology.lines(), edit && chronology.healthy()
                && com.huntersandgates.evolution.time.LivingTimeServer.canEdit(viewer) ? List.of(
                !chronology.adopted() ? action("civil_age_adopt", "Adopt civil aging", "Preserve current ages and partial years, then count 365 admitted civil days per year. Historical birthdays remain unknown.")
                        : chronology.enabled() ? action("civil_age_pause", "Pause civil aging", "Retain earned ages and exclude disabled intervals without catch-up.")
                        : action("civil_age_resume", "Resume civil aging", "Resume future admitted calendar progress without banking disabled time.")) : List.of()));
        var families = state.life().families();
        result.add(row("slumber", "Eternal Slumber · optional",
                List.of("New cases: " + on(families.slumberEnabled()),
                        "Rare fictional illness in eligible unawakened adult family civilians.",
                        "Prototype regional exposure; specialized treatment requires a Slumber Elixir and a local medic."),
                edit ? List.of(action("slumber_toggle","Toggle new cases","Existing illness and recovered histories are retained.")) : List.of()));
        if (edit) for (var patient : families.dependents()) {
            if (!patient.slumberActive() && patient.slumberCureCycle() < 0) continue;
            result.add(row(patient.id().toString(),patient.name() + " · " + patient.medicalStatus(),
                    List.of("Owner-only family medical record", "Country: " + countryName(viewer,patient.country()),
                            "Onset society day " + patient.slumberOnsetCycle()),
                    patient.slumberActive() ? List.of(action("slumber_treat","Provide specialized cure",
                            "Hold a Slumber Elixir and meet an available medic in the patient's country.")) : List.of()));
        }
        result.add(row("competitions", "Voluntary raid challenges", List.of("Optional challenges: " + on(state.civic().competitions().enabled()),
                "Competitive Hunters can compare actual future raids over seven society days.",
                "No participation means cancellation; no XP or currency is generated."), edit ? List.of(
                action("competitions_toggle", "Toggle challenges", "Enable or pause voluntary raid competitions."),
                action("competition_start", "Propose challenge", "Enter two full Hunter names separated by /; both must meet native eligibility.")) : List.of()));
        result.add(row("raid-tactics","Autonomous raid tactics",List.of(
                "Contextual preparation and power priorities: "+on(state.autonomousTactics()),
                "Existing squads assess readiness, may defer unsafe raids and choose safer threats.",
                "Native admission, combat resources, active deployment and settlement rules are unchanged."),
                edit?List.of(action("tactics_toggle","Toggle tactics","Enable or pause the new autonomous tactical choices.")):List.of()));
        result.add(row("npc-mining:"+state.policyRevision(),"Native NPC mining · optional",List.of(
                "Fresh paid NPC claims may start original mining: "+on(state.autonomousMining()),
                "Existing teams, treasury payments, extraction cadence and finite reserves remain required.",
                "Pausing stops admitted teams; claim custody and actual extracted stock are retained.",
                com.huntersandgates.immersion.NativeNpcMiningAdmission.status(viewer.getServer())),edit?List.of(
                action("npc_mining_toggle",state.autonomousMining()?"Pause NPC mining":"Enable NPC mining",
                        "Apply to future paid original claims only. Existing claims and disabled time cannot create a new admission.")):List.of()));
        result.add(row("summits", "Association recognition summits", List.of(
                "Autonomous agreements: " + on(state.autonomousSummits()),
                "Available councils may approve reciprocal recognition after verified mutual aid.",
                "Explicit recognition decisions, closed borders and native raid requirements are preserved."),
                edit ? List.of(action("summits_toggle", "Toggle summits", "Enable or pause future autonomous agreements.")) : List.of()));
        var saved = CountryServer.data(viewer.getServer());
        if (!saved.healthy()) return;
        result.section(Section.NATIONAL_LAWS);
        for (var country : saved.state().countries()) {
            var law = state.civic().law(country.id());
            result.add(row(Integer.toString(country.id()), country.name() + " · licensing and power use",
                    List.of("License for gate access: " + on(law.requireLicense()) + " · neutral license recognition: " + on(law.recognizeNeutral()),
                            "Public powers: " + display(law.publicUse()), "Optional crime intensity: " + state.civic().crimeIntensity()),
                    edit ? List.of(action("license_toggle", "Gate licenses", "Toggle national licensing requirements."),
                            action("neutral_toggle", "Neutral licenses", "Toggle recognition of neutral countries' licenses."),
                            action("public_use_next", "Public power use", "Cycle allowed, licensed and emergency-only public use."),
                            action("crime_next", "Crime intensity", "Cycle disabled, low, medium and high crime simulation.")) : List.of()));
            result.add(row(Integer.toString(country.id()), country.name() + " · law enforcement",
                    List.of("Property protection: " + on(law.protectProperty()), "Warrant enforcement: " + on(law.enforceWarrants())),
                    edit ? List.of(action("property_toggle", "Property law", "Toggle laws for verified property damage."),
                            action("warrants_toggle", "Warrants", "Toggle enforcement of supported Association warrants.")) : List.of()));
        }
        result.section(Section.RECOGNITION);
        for (var issuer : saved.state().countries()) for (var destination : saved.state().countries()) if (issuer.id() != destination.id()) {
            boolean recognized = state.civic().licenseRecognized(issuer.id(), destination.id(), saved.state());
            result.add(row(issuer.id() + "/" + destination.id(), "International licenses",
                    List.of(issuer.name() + " → " + destination.name(), "Recognition: " + on(recognized)),
                    edit ? List.of(action("recognition_toggle", "Change recognition", "Set recognition for this direction of travel.")) : List.of()));
        }
    }

    /** Link only an already tracked native presence; never materialize or infer an appearance. */
    private static UUID visiblePresence(ServerPlayer viewer,SocietyHunterProfile profile){
        if(profile.presenceEntityId==null)return null;
        var entity=viewer.serverLevel().getEntity(profile.presenceEntityId);
        if(!(entity instanceof net.solocraft.entity.HunterEntity hunter)||!hunter.isAlive()||hunter.isRemoved()
                ||hunter.isInvisibleTo(viewer)||!profile.hunterId.toString().equals(hunter.getPersistentData()
                        .getString(com.nexshey.huntersociety.presence.HunterPresenceManager.TAG_PROFILE_ID))
                ||!viewer.serverLevel().getChunkSource().chunkMap.getPlayersWatching(hunter).contains(viewer))return null;
        return hunter.getUUID();
    }

    private static ResourceLocation recipe(ServerPlayer player, String query) {
        if (query.isBlank()) throw new IllegalArgumentException("Enter the item you want made, such as Iron Sword or Mithril Ingot.");
        var refining=com.huntersandgates.equipment.NativeRefiningCommission.find(player,query);
        if(refining.isPresent())return refining.orElseThrow();
        var matches = player.server.getRecipeManager().getAllRecipesFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING).stream()
                .filter(holder -> holder.value().getResultItem(player.registryAccess()).getHoverName().getString().equalsIgnoreCase(query)
                        || holder.id().toString().equals(query)).toList();
        if (matches.isEmpty()) throw new IllegalArgumentException("No supported crafting or metal-refining recipe matches that item name.");
        return matches.stream().sorted(Comparator.comparing(holder -> holder.id().toString())).findFirst().orElseThrow().id();
    }
    private static int chosenCountry(ServerPlayer viewer, String selection) {
        var saved = CountryServer.data(viewer.server);
        if (!saved.healthy()) throw new IllegalStateException("Country records are unavailable.");
        var matches = saved.state().countries().stream().filter(c -> c.name().equalsIgnoreCase(selection)).toList();
        if (matches.size() == 1) return matches.getFirst().id();
        throw new IllegalArgumentException("Enter the full name of one country shown in Countries.");
    }
    private static int country(ServerPlayer viewer, String text) {
        int id;
        try { id = Integer.parseInt(text); } catch (NumberFormatException invalid) { throw new IllegalArgumentException("Choose a valid country."); }
        var data = CountryServer.data(viewer.getServer());
        if (!data.healthy() || id < 0 || id >= data.state().config().countryCount()) throw new IllegalArgumentException("Country records are unavailable.");
        return id;
    }
    private static String countryName(ServerPlayer viewer, int id) {
        var saved = CountryServer.data(viewer.getServer());
        return saved.healthy() && id >= 0 && id < saved.state().config().countryCount() ? saved.state().country(id).name() : "Unregistered region";
    }
    private static long revision(ServerPlayer viewer, SocietyServicesState state) {
        return Math.addExact(Math.addExact(state.policyRevision(), state.civic().revision()),
                TournamentService.revision(viewer.getServer()));
    }
    private static UUID uuid(String text) { try { return UUID.fromString(text); } catch (IllegalArgumentException invalid) { throw new IllegalArgumentException("That record is no longer available."); } }
    private static long amount(String text) {
        try { long amount = Long.parseLong(text.replace(",", "")); if (amount > 0) return amount; }
        catch (NumberFormatException ignored) {}
        throw new IllegalArgumentException("Enter a positive whole amount of gold first.");
    }
    private static Outcome outcome(CommerceService.Result result) { return new Outcome(result.ok(), result.message()); }
    private static Action action(String verb, String label, String hint) { return new Action(safe(verb, 40), safe(label, 40), safe(hint, 256)); }
    private static Row row(String id, String title, List<String> lines, List<Action> actions) {
        return new Row(safe(id, 80), safe(title, 192), lines.stream().limit(5).map(line -> safe(line, 256)).toList(), actions.stream().limit(4).toList());
    }
    private static Snapshot unavailable(Page page, String text) { return new Snapshot(page, 0, 0, 0, 0, false, false, "unavailable", text, List.of()); }
    private static String safe(String text, int max) {
        if (text == null) return "";
        String clean = text.replaceAll("[\\p{Cntrl}§]", " ").strip();
        return clean.substring(0, Math.min(clean.length(), max));
    }
    private static String display(Enum<?> value) { return value == null ? "" : display(value.name()); }
    private static String display(String value) { return safe(value, 160).toLowerCase(Locale.ROOT).replace('_', ' '); }
    private static String on(boolean enabled) { return enabled ? "On" : "Off"; }
}
