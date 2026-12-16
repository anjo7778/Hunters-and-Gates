package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.city.ui.ImportedDeskRouting;
import com.huntersandgates.citylife.CityLifeState.Position;
import com.huntersandgates.country.CountryServer;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

/**
 * One reviewed, server-side mapping per installed world. Reserve before exposing
 * any imported terminal. Reopen only after rebuilding the trusted survey.
 * Does not build facilities, issue property, supply staff or operate a market.
 */
public final class InstalledInstitutions {
    public record Binding(String site, String office, FacilityKind kind, String physicalDigest) {
        public Binding {
            if(site==null || site.isBlank() || site.length()>128 || office==null || office.isBlank()
                    || office.length()>96 || !Set.of(FacilityKind.ASSOCIATION,FacilityKind.GUILD_HQ,
                    FacilityKind.WORKSHOP).contains(kind) || physicalDigest==null || !physicalDigest.matches("[a-f0-9]{64}"))
                throw new IllegalArgumentException("Expected approved institution binding");
        }
    }
    static Map<String,Binding> index(List<Binding> manifest) {
        if(manifest.isEmpty() || manifest.size()>256) throw new IllegalArgumentException("Expected a bounded import");
        var offices=new HashMap<String,Binding>();
        var sites=new HashSet<String>();
        for(var entry:manifest)
            if(!sites.add(entry.site()) || offices.putIfAbsent(entry.office(),entry)!=null)
                throw new IllegalArgumentException("Duplicate service identity");
        return Map.copyOf(offices);
    }

    private final ServerLevel world;
    private final Map<String,Binding> reserved;
    private final Map<String,ImportedInstitution> active=new HashMap<>();

    public InstalledInstitutions(ServerLevel world, List<Binding> manifest) {
        CountryServer.requireThread(world.getServer());
        this.world=world;
        reserved=index(manifest);
        ImportedDeskRouting.reserve(world,reserved.keySet());
    }


    /** Startup owner supplies independently reviewed pins, live policy and the repair authorization.
     * Only the existing installer may bind repairs. No desk is opened by this operation. */
    public InstalledCounters installReviewed(String infrastructure, Map<String,InstalledCounters.Pin> pins,
            Map<String,LoadedPremisesSurvey.ReviewVisits> visits,
            Map<String,java.util.function.Predicate<ImportedPremises.Site>> policies,
            java.util.function.BiPredicate<String,com.huntersandgates.destruction.DestructionLedger.Entry> repair) {
        CountryServer.requireThread(world.getServer());
        if (!active.isEmpty() || workshopInstallation!=null || installed!=null)
            throw new IllegalStateException("An installation already owns this office reservation");
        pins=Map.copyOf(pins);
        visits=Map.copyOf(visits);
        policies=Map.copyOf(policies);
        if (!pins.keySet().equals(policies.keySet()))
            throw new IllegalArgumentException("Supply a live operating policy for each reviewed district");
        var completed=new TreeMap<String,DistrictSurveyCapture>();
        for (var entry:visits.entrySet())
            completed.put(entry.getKey(),entry.getValue().inWorld(world));
        verifyReservations(infrastructure,reserved,pins,completed);
        var staged=new TreeMap<String,InstalledCounters.District>();
        for (String id:completed.keySet())
            staged.put(id,visits.get(id).stageReviewed(pins.get(id),policies.get(id)));
        installed=InstalledCounters.installWithRepairs(world,infrastructure,pins,staged,repair);
        return installed;
    }
    private InstalledCounters installed;

    static void checkOffice(Map<String,Binding> remaining,String site,String office,
                            FacilityKind kind,InstalledCounters.Pin pin) {
        var binding=office==null ? null : remaining.remove(office);
        if (binding==null || !binding.site().equals(site) || binding.kind()!=kind
                || !binding.physicalDigest().equals(pin.premisesSha256()))
            throw new IllegalArgumentException("Check the reserved office and physical review for "+site);
    }

    /** A matching site digest by itself cannot authorize a different original office. */
    static void verifyReservations(String infrastructure, Map<String,Binding> reserved,
            Map<String,InstalledCounters.Pin> pins, Map<String,DistrictSurveyCapture> completed) {
        if (pins.isEmpty() || !pins.keySet().equals(completed.keySet()))
            throw new IllegalArgumentException("Supply one current survey for each independently reviewed district");
        var remaining=new TreeMap<>(reserved);
        var districts=new ArrayList<ImportedPremises>();
        for (var entry:completed.entrySet()) {
            var key=entry.getKey();
            var survey=entry.getValue();
            var index=survey.completeIndex();
            var pin=pins.get(key);
            if (!key.equals(index.districtId()) || !index.infrastructure().equals(infrastructure))
                throw new IllegalArgumentException("Check district and infrastructure for "+key);
            if (!survey.indexSha256().equals(pin.indexSha256()) || !index.sites().keySet().equals(pin.siteDigests().keySet()))
                throw new IllegalArgumentException("Check the reviewed index and site list for "+key);
            districts.add(index);
            for (var office:survey.originalOffices()) {
                // Dealership pickup has its own authorization and cannot consume an institution reservation.
                if (office.kind()==FacilityKind.DEALERSHIP) continue;
                checkOffice(remaining,office.site(),office.office(),office.kind(),pin);
            }
        }
        if (!remaining.isEmpty())
            throw new IllegalArgumentException("Missing district for reserved office "+remaining.firstKey());
        if (!WorkshopFreight.uniqueCities(districts))
            throw new IllegalArgumentException("Resolve conflicting city names and country/city IDs before installation");
    }

    /** A damaged or expired installation never reverts to a generated terminal. */
    public void close(ImportedInstitution expected) {
        CountryServer.requireThread(world.getServer());
        if(expected!=null && active.remove(expected.facility(),expected))
            ImportedDeskRouting.close(world,expected);
    }

    public ImportedAssociation association(InstalledCounters counters, String office) {
        var d=check(counters,office,FacilityKind.ASSOCIATION);
        var b=reserved.get(office);
        return activate(d.survey().association(b.site(),office,b.physicalDigest()));
    }
    /** The guild owner must have admitted door and passage enforcement first. */
    public ImportedGuild guild(InstalledCounters counters,String office,UUID guild,Position membersFrom) {
        var d=check(counters,office,FacilityKind.GUILD_HQ);
        var b=reserved.get(office);
        var desk=d.survey().guild(b.site(),office,b.physicalDigest(),guild,membersFrom);
        if(!desk.boundaryIntact())throw new IllegalStateException("Missing guild boundary");
        return activate(desk);
    }
    /** Requires native wallet/lot exclusion and a verified durable receipt owner. */
    public ImportedWorkshop workshop(InstalledCounters counters,String office,SavedCounterJournal account,
                                     SavedCounterJournal.Head expected) {
        var d=check(counters,office,FacilityKind.WORKSHOP);
        var b=reserved.get(office);
        if (!account.matches(expected) || !d.index().infrastructure().equals(expected.infrastructure()))
            throw new IllegalStateException("Wrong transaction journal");
        if (workshopInstallation != null && workshopInstallation != counters)
            throw new IllegalStateException("Mixed workshop installations");
        var workshop = activate(d.survey().workshop(b.site(),office,b.physicalDigest(),account));
        workshopInstallation = counters;
        return workshop;
    }
    private <T extends ImportedInstitution> T activate(T desk) {
        ImportedDeskRouting.activate(world,desk);
        active.put(desk.facility(),desk);
        return desk;
    }

    private InstalledCounters.VerifiedDistrict check(InstalledCounters counters,String office,FacilityKind kind) {
        CountryServer.requireThread(world.getServer());
        var b=reserved.get(office);
        if(b==null || b.kind()!=kind || active.containsKey(office) || counters.world()!=world
                || (installed!=null && (installed!=counters || com.huntersandgates.destruction.DestructionService.boundInstallation(world.getServer())!=installed)) ||
                !ModernWorldServer.enabled(world)) throw new IllegalStateException("No openable reservation");
        var plan=InfrastructureServer.planFor(world).orElseThrow();
        var facility=plan.facility(office).orElseThrow();
        var at=facility.terminal();
        var state=CityLifeService.state(world.getServer());
        if(state==null || !plan.fingerprint().equals(state.infrastructureFingerprint())
                || facility.kind()!=kind || !world.hasChunkAt(at) || !world.getWorldBorder().isWithinBounds(at)
                || !world.getBlockState(at).is(Blocks.LECTERN) || !InfrastructureServer.isReady(world,office)
                || plan.at(at.getX(),at.getY(),at.getZ()).filter(f->office.equals(f.id())).isEmpty())
            throw new IllegalStateException("Missing original commissioned terminal");
        var deed=state.property(office);
        if(deed==null || !kind.name().equals(deed.kind()) || !facility.address().equals(deed.address())
                || deed.country()!=facility.countryId() || deed.city()!=facility.cityId())
            throw new IllegalStateException("Office property mismatch");
        var found=counters.verifiedDistricts().stream()
                .filter(d->d.index().sites().containsKey(b.site())).toList();
        if(found.size()!=1)throw new IllegalStateException("Missing or ambiguous imported address");
        var d=found.getFirst();
        var site=d.index().sites().get(b.site());
        d.survey().proof().verify(b.physicalDigest());
        var clicked=new Position(at.getX(),at.getY(),at.getZ());
        var approach=site.route().subList(0,site.route().indexOf(site.entrance())+1);
        var front=facility.entrance();
        if(!d.index().infrastructure().equals(plan.fingerprint()) || site.kind()!=kind
                || d.index().countryId()!=facility.countryId() || d.index().cityId()!=facility.cityId()
                || !clicked.equals(d.survey().counter(site)) || !ImportedRoom.adjacent(site.destination(),clicked)
                || !approach.contains(new Position(front.getX(),front.getY(),front.getZ())))
            throw new IllegalStateException("Imported counter or original approach mismatch");
        return d;
    }

    private InstalledCounters workshopInstallation;

    /** Read both current desks before the existing owner quotes the freight leg.
     * An unloaded counter is unavailable. This never loads a chunk or opens a menu. */
    public Optional<WorkshopFreight> workshopRoute(String sourceOffice, String destinationOffice) {
        CountryServer.requireThread(world.getServer());
        if (sourceOffice == null || destinationOffice == null || sourceOffice.equals(destinationOffice)
                || workshopInstallation == null || !workshopInstallation.uniqueCityMappings()
                || world != world.getServer().overworld() || !ModernWorldServer.enabled(world))
            return Optional.empty();
        var plan = InfrastructureServer.planFor(world).orElse(null);
        var city = CityLifeService.state(world.getServer());
        if (plan == null || city == null || !plan.fingerprint().equals(city.infrastructureFingerprint()))
            return Optional.empty();
        var source = active.get(sourceOffice);
        var destination = active.get(destinationOffice);
        var from = workshopAddress(sourceOffice,source,plan,city);
        var to = workshopAddress(destinationOffice,destination,plan,city);
        if (from.isEmpty() || to.isEmpty() || active.get(sourceOffice) != source
                || active.get(destinationOffice) != destination
                || !ImportedDeskRouting.current(world,source) || !ImportedDeskRouting.current(world,destination)
                || CityLifeService.state(world.getServer()) != city || InfrastructureServer.planFor(world).orElse(null) != plan)
            return Optional.empty();
        if (!from.equals(addressOnly(sourceOffice,plan,city)) || !to.equals(addressOnly(destinationOffice,plan,city)))
            return Optional.empty();
        return WorkshopFreight.pair(from,to);
    }

    /** Revalidate a saved, ordered lot route after reopen and immediately before delivery.
     * The caller must independently recheck buyer assignment, receipt and transit rights. */
    public boolean currentWorkshopRoute(WorkshopFreight saved) {
        return saved != null && workshopRoute(saved.source().office(),saved.destination().office())
                .filter(saved::equals).isPresent();
    }

    private Optional<WorkshopFreight.Endpoint> addressOnly(String id,
            com.huntersandgates.city.infrastructure.InfrastructurePlan plan, CityLifeState city) {
        var binding = reserved.get(id);
        var office = plan.facility(id).orElseThrow();
        return workshopInstallation.verifiedDistricts().stream()
                .map(InstalledCounters.VerifiedDistrict::index)
                .filter(d -> d.sites().containsKey(binding.site())).findFirst()
                .flatMap(d -> WorkshopFreight.address(d,binding,city,office.address(),office.countryId(),office.cityId()));
    }

    private Optional<WorkshopFreight.Endpoint> workshopAddress(String id, ImportedInstitution desk,
            com.huntersandgates.city.infrastructure.InfrastructurePlan plan, CityLifeState city) {
        if (!(desk instanceof ImportedWorkshop) || !ImportedDeskRouting.current(world,desk)) return Optional.empty();
        var binding = reserved.get(id);
        var office = plan.facility(id).orElse(null);
        if (binding == null || office == null || office.kind() != FacilityKind.WORKSHOP
                || !id.equals(office.id()) || !InfrastructureServer.isReady(world,id)) return Optional.empty();
        var at = office.terminal();
        if (!world.hasChunkAt(at) || !world.getWorldBorder().isWithinBounds(at)
                || !world.getBlockState(at).is(Blocks.LECTERN)
                || plan.at(at.getX(),at.getY(),at.getZ()).filter(f -> id.equals(f.id())).isEmpty())
            return Optional.empty();
        var matches = workshopInstallation.verifiedDistricts().stream()
                .filter(d -> d.index().sites().containsKey(binding.site())).toList();
        if (matches.size() != 1) return Optional.empty();
        var district = matches.getFirst();
        var index = district.index();
        var site = index.sites().get(binding.site());
        if (!desk.survey.accepts(index) || !site.equals(desk.site)
                || !binding.physicalDigest().equals(district.survey().proof().digest())
                || !new Position(at.getX(),at.getY(),at.getZ()).equals(district.survey().counter(site))
                || !index.institutionApproach(site,desk.survey,office.kind(),office.countryId(),office.cityId())
                || !CityEquipmentCounter.staffedApproach(world,plan,office,city))
            return Optional.empty();
        return WorkshopFreight.address(index,binding,city,office.address(),office.countryId(),office.cityId());
    }

}
