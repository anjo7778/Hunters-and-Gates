package com.huntersandgates.citylife;

import com.google.gson.Gson;
import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.citylife.CityLifeState.Position;
import com.huntersandgates.citylife.ImportedPremises.Site;
import com.huntersandgates.citylife.PremisesProof.Column;
import com.huntersandgates.citylife.PremisesProof.Counter;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Read-only source for the four-service preflight. No operation here reserves a desk or issues an approval. */
public final class DistrictSurveyCapture {

    /** Sidewalk and upper-floor designations come from the route owner, never from inferred block names. */
    public record Mark(boolean sidewalk, boolean reviewedUpperFloor) {}
    public record Target(Position desk, ImportedRoom room, String office) {}
    public record Request(String district, String indexJson, String indexSha256,
                          Map<Position,Mark> marks, Map<String,Target> targets) {
        public Request {
            if (district==null || indexJson==null || indexSha256==null || marks==null || targets==null
                    || targets.size()>256 || marks.size()>256*128)
                throw new IllegalArgumentException("Supply one bounded district index, route marks and site targets");
            marks=Map.copyOf(marks);
            targets=Map.copyOf(targets);
        }
    }
    public record Office(String site,String office,FacilityKind kind,int country,int city,
                         Position entrance,Position terminal) {}
    private record Row(String id,String json,List<Column> columns,ImportedRoom room,Counter desk) {}

    /** The rows file is an input to DistrictPreflight. The review file must come from a different source. */
    public record Observations(String district,String infrastructure,String savedInfrastructure,
                               String indexSha256,String rowsJson,List<Office> offices) {
        public Observations { offices=List.copyOf(offices); }
    }
    interface Source {
        boolean current();
        Office office(String site,String original);
        Column column(String site,Position cell,Mark mark);
        Counter counter(String site,Position cell);
    }
    private final Source source;
    private final Request request;
    private final String active,saved;
    private final ImportedPremises index;
    private final List<Office> offices;
    private final Map<String,Row> rows=new TreeMap<>();
    private final Map<Position,Column> columns=new HashMap<>();
    private final Map<Site,Counter> counters=new HashMap<>();
    private final Map<Site,ImportedRoom> rooms=new HashMap<>();
    private boolean invalid;

    static Observations capture(Request request,String active,String saved,Source source) {
        var capture=new DistrictSurveyCapture(request,active,saved,source);
        for (String id:new TreeSet<>(capture.index.sites().keySet())) capture.read(id,false);
        return capture.finish();
    }

    DistrictSurveyCapture(Request request,String active,String saved,Source source) {
        this.source=source;
        this.request=request;
        this.active=active;
        this.saved=saved;
        if (!source.current()) throw new IllegalStateException("Start a new survey on the active Overworld generation");
        try {
            index=ImportedPremises.reopen(request.indexJson(),request.indexSha256());
        } catch (RuntimeException invalid) {
            throw new IllegalArgumentException("Recheck the canonical index and its independent SHA-256 for "+request.district(),invalid);
        }
        if (!request.district().equals(index.districtId()))
            throw new IllegalArgumentException("Expected district "+request.district()+" but received "+index.districtId());
        if (!index.infrastructure().equals(active) || !index.infrastructure().equals(saved))
            throw new IllegalArgumentException(index.districtId()+" requires one matching infrastructure fingerprint. Check the index, active plan and saved city");

        var required=EnumSet.of(FacilityKind.ASSOCIATION,FacilityKind.RESTAURANT,FacilityKind.HOTEL,FacilityKind.HOSPITAL);
        var sites=new TreeMap<>(index.sites());
        for (var site:sites.values()) required.remove(site.kind());
        if (!required.isEmpty()) throw new IllegalArgumentException("Complete "+index.districtId()+" with "+required);
        for (String id:request.targets().keySet())
            if (!sites.containsKey(id)) throw new IllegalArgumentException("Remove the foreign survey target "+id);
        var cells=new HashSet<Position>();
        var offices=new ArrayList<Office>();
        var used=new HashSet<String>();
        for (var entry:sites.entrySet()) {
            var id=entry.getKey();
            var site=entry.getValue();
            var target=request.targets().get(id);
            if (target==null) throw new IllegalArgumentException("Supply the survey target for "+id);
            if (site.kind().residential()) {
                if (target.room()==null || target.desk()!=null || !target.room().fits(site))
                    throw new IllegalArgumentException("Check the room and doorway for "+id);
            } else if (target.room()!=null || target.desk()==null || !ImportedRoom.adjacent(site.destination(),target.desk()))
                throw new IllegalArgumentException("Supply a counter next to "+id+" at "+site.destination());
            for (var pos:site.route()) {
                var mark=request.marks().get(pos);
                if (mark==null || pos.equals(site.route().getFirst()) && !mark.sidewalk())
                    throw new IllegalArgumentException("Check the public start and route mark for "+id+" at "+pos);
                cells.add(pos);
            }
            switch (site.kind()) {
                case ASSOCIATION, GUILD_HQ, WORKSHOP, DEALERSHIP -> {
                    var key=target.office();
                    if (key==null || key.isBlank() || !used.add(key))
                        throw new IllegalArgumentException("Supply a distinct original office for "+id);
                    var f=source.office(id,key);
                    if (f==null || !id.equals(f.site()) || !key.equals(f.office()) || site.kind()!=f.kind()
                            || index.countryId()!=f.country() || index.cityId()!=f.city()
                            || !site.entranceRoute().contains(f.entrance()) || !target.desk().equals(f.terminal()))
                        throw new IllegalArgumentException("Check the original office "+key+" against the geography, public entrance and terminal of "+id);
                    offices.add(f);
                }
                default -> {
                    if (target.office()!=null) throw new IllegalArgumentException("Remove the unrelated office from "+id);
                }
            }
        }
        if (!cells.equals(request.marks().keySet()))
            throw new IllegalArgumentException("Remove route marks outside "+index.districtId());

        this.offices=List.copyOf(offices);
    }

    private void checkCurrent() {
        if (invalid || !source.current()) {
            invalid=true;
            throw new IllegalStateException("Generation changed or evidence conflicted. Restart the district survey");
        }
    }

    // New visits re-read shared cells. No part of a failed visit joins a completed row.
    void visit(String id) { read(id,true); }

    private void read(String id,boolean revisit) {
        checkCurrent();
        var site=index.sites().get(id);
        if (site==null || rows.containsKey(id)) throw new IllegalArgumentException("Unexpected or repeated survey site "+id);
        var target=request.targets().get(id);
        var path=new LinkedHashMap<Position,Column>();
        for (var p:site.route()) {
            var mark=request.marks().get(p);
            var prior=columns.get(p);
            var observed=prior!=null && !revisit ? prior : source.column(id,p,mark);
            if (observed==null || observed.sidewalk()!=mark.sidewalk() || observed.reviewedUpperFloor()!=mark.reviewedUpperFloor())
                throw new IllegalStateException("Reobserve "+id+" at "+p);
            if (prior!=null && !prior.equals(observed)) {
                invalid=true;
                throw new IllegalStateException("Shared route changed for "+id+" at "+p+". Restart the district survey");
            }
            path.put(p,observed);
        }
        Counter counter=null;
        if (target.room()==null) {
            counter=source.counter(id,target.desk());
            if (counter==null || !target.desk().equals(counter.position()))
                throw new IllegalStateException("Reobserve the counter for "+id+" at "+target.desk());
            if (target.office()!=null && !counter.desk().matches("minecraft:lectern\\[[^\\[\\]]*\\]"))
                throw new IllegalStateException("Missing original lectern for "+id+" at "+target.desk());
        }
        checkCurrent();
        if (target.room()!=null) rooms.put(site,target.room());
        else counters.put(site,counter);
        columns.putAll(path);
        rows.put(id,new Row(id,index.singleSite(id).encode(),List.copyOf(path.values()),target.room(),counter));
    }

    String indexSha256() { return request.indexSha256(); }
    List<Office> originalOffices() { return offices; }

    ImportedPremises completeIndex() {
        checkCurrent();
        var missing=new TreeSet<>(index.sites().keySet());
        missing.removeAll(rows.keySet());
        if (!missing.isEmpty()) throw new IllegalStateException("Still need a complete visit for "+missing.first());
        return index;
    }

    Observations finish() {
        completeIndex();
        new PremisesProof(index,columns,rooms,counters);
        String json=new Gson().toJson(List.copyOf(rows.values()));
        if (json.getBytes(StandardCharsets.UTF_8).length>16*1024*1024)
            throw new IllegalArgumentException("Survey exceeds the district preflight file limit");
        return new Observations(index.districtId(),active,saved,request.indexSha256(),json,offices);
    }
}
