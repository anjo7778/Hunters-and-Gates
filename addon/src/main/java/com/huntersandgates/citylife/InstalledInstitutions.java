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
        return activate(d.survey().workshop(b.site(),office,b.physicalDigest(),account));
    }
    private <T extends ImportedInstitution> T activate(T desk) {
        ImportedDeskRouting.activate(world,desk);
        active.put(desk.facility(),desk);
        return desk;
    }

    private InstalledCounters.VerifiedDistrict check(InstalledCounters counters,String office,FacilityKind kind) {
        CountryServer.requireThread(world.getServer());
        var b=reserved.get(office);
        if(b==null || b.kind()!=kind || active.containsKey(office) || counters.world()!=world ||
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
                || !clicked.equals(d.survey().counter(site)) || !ImportedRoom.adjacent(site.destination(),clicked)
                || !approach.contains(new Position(front.getX(),front.getY(),front.getZ())))
            throw new IllegalStateException("Imported counter or original approach mismatch");
        return d;
    }
}
