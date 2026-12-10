package com.huntersandgates.citylife;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.huntersandgates.citylife.CityLifeState.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Exact, bounded schema: unknown or malformed data is quarantined by the native save envelope. */
public final class CityLifeCodec {
    private static JsonObject forestry(MunicipalForestryState f){
        f.validate();var row=new JsonObject();row.addProperty("infrastructure",f.infrastructure);row.addProperty("supplier",f.supplier);
        row.add("bed",JSON.toJsonTree(f.bed));row.addProperty("phase",f.phase.name());row.addProperty("generation",f.generation);
        if(f.worker!=null)row.addProperty("worker",f.worker.toString());
        var cells=new JsonArray();
        for(var b:f.standing.values()){
            var cell=new JsonObject();cell.add("position",JSON.toJsonTree(b.position()));cell.addProperty("block",b.block());
            var properties=new JsonObject();b.properties().entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(e->properties.addProperty(e.getKey(),e.getValue()));
            cell.add("properties",properties);cells.add(cell);
        }
        row.add("standing",cells);row.add("pending",JSON.toJsonTree(f.pending));var drops=new JsonArray();
        f.published.forEach((id,output)->{var drop=new JsonObject();drop.addProperty("entity",id.toString());drop.add("output",JSON.toJsonTree(output));drops.add(drop);});
        row.add("published",drops);return row;
    }
    private static MunicipalForestryState.Output forestryOutput(JsonObject row){
        fields(row,"position","item","count");return new MunicipalForestryState.Output(position(object(row.get("position"))),text(row,"item",128,false),integer(row,"count",1,64));
    }
    private static MunicipalForestryState forestry(JsonObject row){
        optionalFields(row,Set.of("worker"),"infrastructure","supplier","bed","phase","generation","standing","pending","published");
        var f=new MunicipalForestryState(text(row,"infrastructure",64,false),text(row,"supplier",128,false),position(object(row.get("bed"))));
        f.phase=enumeration(row,"phase",MunicipalForestryState.Phase.class);f.generation=number(row,"generation",0,MunicipalForestryState.MAX_GENERATIONS);f.worker=optionalUuid(row,"worker");
        for(var raw:array(row,"standing",MunicipalForestryState.MAX_CELLS)){var b=accessBlock(object(raw));put(f.standing,b.position(),b);}
        for(var raw:array(row,"pending",MunicipalForestryState.MAX_CELLS))f.pending.add(forestryOutput(object(raw)));
        for(var raw:array(row,"published",MunicipalForestryState.MAX_CELLS)){
            var drop=object(raw);fields(drop,"entity","output");put(f.published,uuid(drop,"entity"),forestryOutput(object(drop.get("output"))));
        }
        f.validate();return f;
    }
    public static final int MAX_BYTES = 32 * 1024 * 1024;
    private static final Gson JSON = new GsonBuilder().disableHtmlEscaping().create();
    private CityLifeCodec() {}
    private static RepairBlock accessBlock(JsonObject block){
        fields(block,"position","block","properties");var properties=object(block.get("properties"));if(properties.size()>16)throw invalid();
        Map<String,String> states=new java.util.TreeMap<>();properties.entrySet().forEach(e->states.put(e.getKey(),primitiveString(e.getValue())));
        return new RepairBlock(position(object(block.get("position"))),text(block,"block",128,false),states);
    }
    private static RepairCargo accessCargo(JsonObject cargo){
        fields(cargo,"supplier","carrier","item","cursor");
        return new RepairCargo(text(cargo,"supplier",128,false),uuid(cargo,"carrier"),text(cargo,"item",128,false),integer(cargo,"cursor",0,MunicipalRoadAccessState.MAX_PARTS-1));
    }

    public static String encode(CityLifeState s) {
        JsonObject root = new JsonObject(); root.addProperty("schema", s.municipalDistricts.isEmpty()?1:s.municipalDistricts.values().stream().anyMatch(d->d.partitioned)?5:s.municipalDistricts.values().stream().anyMatch(d->d.distribution)?4:s.municipalDistricts.values().stream().anyMatch(d->d.services)?3:2);
        root.addProperty("infrastructure", s.infrastructureFingerprint);
        root.addProperty("initialCapital", s.initialCapital); root.addProperty("externalInflow", s.externalInflow);
        root.addProperty("externalOutflow", s.externalOutflow); root.addProperty("facilityCursor", s.facilityCursor);
        root.addProperty("personCursor", s.personCursor); root.addProperty("incidentCursor", s.incidentCursor); root.addProperty("density", s.density);
        root.addProperty("businessCursor",s.businessCursor);
        root.addProperty("parcelCursor",s.parcelCursor);
        root.addProperty("hunterCursor",s.hunterCursor);
        root.add("properties", JSON.toJsonTree(s.properties.values())); root.add("civilians", JSON.toJsonTree(s.civilians.values()));
        root.add("households", JSON.toJsonTree(s.households.values())); root.add("businesses", JSON.toJsonTree(s.businesses.values()));
        root.add("incidents", JSON.toJsonTree(s.incidents.values())); root.add("reports", JSON.toJsonTree(s.reports.values()));
        root.add("trainingSessions", JSON.toJsonTree(s.trainingSessions.values()));
        var repairs=JSON.toJsonTree(s.repairs.values()).getAsJsonArray();
        // RepairBlock owns immutable properties, whose Map.copyOf iteration
        // order can change in another JVM. Persist only those bounded objects
        // in key order; keep every value and the original job/block order.
        for(var repair:repairs)for(var raw:repair.getAsJsonObject().getAsJsonArray("blocks")){
            var block=raw.getAsJsonObject();var ordered=new JsonObject();
            block.getAsJsonObject("properties").entrySet().stream().sorted(Map.Entry.comparingByKey())
                    .forEach(entry->ordered.add(entry.getKey(),entry.getValue()));
            block.add("properties",ordered);
        }
        for(var repair:repairs)if(repair.getAsJsonObject().has("roadAccess"))
            for(var raw:repair.getAsJsonObject().getAsJsonObject("roadAccess").getAsJsonArray("parts"))for(String key:List.of("before","after")){
                var block=raw.getAsJsonObject().getAsJsonObject(key);var ordered=new JsonObject();
                block.getAsJsonObject("properties").entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(e->ordered.add(e.getKey(),e.getValue()));block.add("properties",ordered);
            }
        root.add("repairs",repairs);
        if(s.development!=null)root.add("development",JSON.toJsonTree(s.development));
        if(s.housingDevelopment!=null)root.add("housingDevelopment",JSON.toJsonTree(s.housingDevelopment));
        if(s.housing!=null)root.add("housing",housing(s.housing));
        if(!s.municipalDistricts.isEmpty()){
            var districts=new JsonArray();
            for(var d:s.municipalDistricts.values()){
                var row=new JsonObject();row.addProperty("supplier",d.supplier);row.addProperty("oreMask",d.oreMask);
                if(d.services)row.addProperty("utilityPolicy",d.partitioned?MunicipalDistrict.COUNTRY_DISTRIBUTION_POLICY:d.distribution?MunicipalDistrict.DISTRIBUTION_POLICY:MunicipalDistrict.SERVICES_POLICY);
                if(d.development!=null)row.add("development",JSON.toJsonTree(d.development));
                if(d.housingDevelopment!=null)row.add("housingDevelopment",JSON.toJsonTree(d.housingDevelopment));
                if(d.housing!=null)row.add("housing",housing(d.housing));
                if(d.forestry!=null)row.add("forestry",forestry(d.forestry));districts.add(row);
            }
            root.add("districts",districts);root.addProperty("districtCursor",s.municipalDistrictCursor);
        }
        if(s.conduitNetwork!=null){
            var network=new JsonObject();network.addProperty("policy",s.conduitNetwork.policy());
            network.addProperty("fingerprint",s.conduitNetwork.fingerprint());
            if(s.conduitNetwork.countryIndexed()){
                var countries=new JsonArray();s.conduitNetwork.countryClaims().forEach((country,claim)->{
                    var row=new JsonObject();row.addProperty("country",country);row.addProperty("fingerprint",claim.fingerprint());row.addProperty("fragments",claim.fragments());countries.add(row);
                });network.add("countries",countries);
            }
            var observations=new JsonArray();
            s.conduitNetwork.observations().forEach((fragment,mask)->{
                var row=new JsonObject();row.addProperty("fragment",fragment);row.addProperty("mask",mask);observations.add(row);
            });network.add("observations",observations);var tanks=new JsonArray();
            s.conduitNetwork.tanks().forEach((facility,levels)->{var row=new JsonObject();row.addProperty("facility",facility);row.addProperty("levels",levels);tanks.add(row);});
            network.add("tanks",tanks);root.add("conduitNetwork",network);
        }
        // Optional bounded extension: old schema-1 records without the pilot remain byte-compatible.
        if(!s.powerObservations.isEmpty()){
            JsonArray observations=new JsonArray();s.powerObservations.forEach((facility,mask)->{
                JsonObject row=new JsonObject();row.addProperty("facility",facility);row.addProperty("mask",mask);observations.add(row);
            });root.add("powerObservations",observations);
        }
        if(!s.waterObservations.isEmpty()){
            JsonArray observations=new JsonArray();s.waterObservations.forEach((facility,value)->{
                JsonObject row=new JsonObject();row.addProperty("facility",facility);row.addProperty("value",value);observations.add(row);
            });root.add("waterObservations",observations);
        }
        if(!s.municipalOreSource.isEmpty()){
            JsonObject ore=new JsonObject();ore.addProperty("source",s.municipalOreSource);ore.addProperty("mask",s.municipalOreMask);
            root.add("municipalOre",ore);
        }
        root.add("parcels",JSON.toJsonTree(s.parcels.values()));
        root.add("hunterJourneys",JSON.toJsonTree(s.hunterJourneys.values()));
        JsonArray funds = new JsonArray(); s.publicFunds.forEach((country, amount) -> {
            JsonObject row = new JsonObject(); row.addProperty("country", country); row.addProperty("amount", amount); funds.add(row);
        }); root.add("publicFunds", funds);
        JsonArray recovery = new JsonArray(); s.recoveryUsedCycle.forEach((actor, cycle) -> {
            JsonObject row = new JsonObject(); row.addProperty("actor", actor.toString()); row.addProperty("cycle", cycle); recovery.add(row);
        }); root.add("recovery", recovery);
        String value = JSON.toJson(root);
        if (value.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) throw new IllegalStateException("Civilian save exceeds budget");
        return value;
    }

    public static CityLifeState decode(String json) {
        if (json == null || json.isBlank() || json.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES)
            throw new IllegalArgumentException("Invalid civilian save size");
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        optionalFields(root,Set.of("powerObservations","waterObservations","municipalOre","development","housingDevelopment","housing","districts","districtCursor","conduitNetwork"), "schema", "infrastructure", "initialCapital", "externalInflow", "externalOutflow", "facilityCursor", "personCursor", "incidentCursor", "businessCursor", "parcelCursor", "hunterCursor", "density", "properties", "civilians", "households", "businesses", "publicFunds", "incidents", "reports", "trainingSessions", "recovery", "repairs", "parcels", "hunterJourneys");
        long schema=number(root,"schema",1,5);
        if((schema>=4)!=root.has("conduitNetwork"))throw invalid();
        if((schema>=2)!=root.has("districts")||(schema>=2)!=root.has("districtCursor"))throw invalid();
        CityLifeState s = new CityLifeState();
        s.infrastructureFingerprint = text(root, "infrastructure", 64, true);
        if (!s.infrastructureFingerprint.isEmpty() && !s.infrastructureFingerprint.matches("[a-f0-9]{64}")) throw invalid();
        s.initialCapital = number(root, "initialCapital", 0, 32_000_000);
        s.externalInflow = number(root, "externalInflow", 0, CityLifeState.MAX_MONEY);
        s.externalOutflow = number(root, "externalOutflow", 0, CityLifeState.MAX_MONEY);
        s.facilityCursor = integer(root, "facilityCursor", 0, CityLifeState.MAX_PROPERTIES);
        s.personCursor = integer(root, "personCursor", 0, CityLifeState.MAX_CIVILIANS);
        s.incidentCursor = integer(root, "incidentCursor", 0, CityLifeState.MAX_INCIDENTS);
        s.businessCursor=integer(root,"businessCursor",0,CityLifeState.MAX_BUSINESSES);
        s.parcelCursor=integer(root,"parcelCursor",0,512);
        s.hunterCursor=integer(root,"hunterCursor",0,512);
        s.density = integer(root, "density", 0, 64);
        for (JsonElement raw : array(root, "publicFunds", 32)) {
            JsonObject row = object(raw); fields(row, "country", "amount");
            put(s.publicFunds, integer(row, "country", 0, 31), number(row, "amount", 0, CityLifeState.MAX_MONEY));
        }
        for (JsonElement raw : array(root, "properties", CityLifeState.MAX_PROPERTIES)) {
            JsonObject row = object(raw);
            // Gson omits a null renter; all nonoptional properties must remain exact.
            optionalFields(row, Set.of("renter"), "id", "kind", "address", "country", "city", "price", "nightlyRent", "owner", "listed", "locked", "rentalUntil", "guests", "grade", "equipment", "version");
            Property p = new Property(text(row,"id",128,false), text(row,"kind",128,false), text(row,"address",160,false),
                    integer(row,"country",0,31), integer(row,"city",0,8), number(row,"price",0,CityLifeState.MAX_MONEY), number(row,"nightlyRent",0,CityLifeState.MAX_MONEY));
            JsonObject owner = object(row.get("owner")); fields(owner, "kind", "id");
            p.owner = new Owner(enumeration(owner,"kind",OwnerKind.class), uuid(owner,"id"));
            p.listed = flag(row,"listed"); p.locked = flag(row,"locked"); p.renter = optionalUuid(row,"renter");
            p.rentalUntil = number(row,"rentalUntil",-1,Long.MAX_VALUE); p.guests.clear();
            for (JsonElement id : array(row,"guests",32)) if (!p.guests.add(uuid(id))) throw invalid();
            p.grade = enumeration(row,"grade",Grade.class); p.equipment.clear();
            for (JsonElement item : array(row,"equipment",Equipment.values().length)) if (!p.equipment.add(Equipment.valueOf(primitiveString(item)))) throw invalid();
            p.version = number(row,"version",0,Long.MAX_VALUE);
            if (p.renter == null != (p.rentalUntil == -1) || p.listed && !CityLifeState.PURCHASABLE.contains(p.kind)
                    || p.price != CityLifeState.price(p.kind) || p.nightlyRent != CityLifeState.rent(p.kind)
                    || p.owner.kind() == OwnerKind.PUBLIC && !p.owner.equals(Owner.publicOwner(p.country))) throw invalid();
            put(s.properties, p.id, p);
        }
        for (JsonElement raw : array(root,"households",CityLifeState.MAX_HOUSEHOLDS)) {
            JsonObject row = object(raw); fields(row,"id","home","members");
            List<UUID> members = new java.util.ArrayList<>(); for (JsonElement id : array(row,"members",4)) members.add(uuid(id));
            Household h = new Household(uuid(row,"id"),text(row,"home",128,false),members); put(s.households,h.id(),h);
        }
        for (JsonElement raw : array(root,"civilians",CityLifeState.MAX_CIVILIANS)) {
            JsonObject row = object(raw);
            optionalFields(row,Set.of("trip","position","workCargoDeath"),"id","household","name","home","country","city","adultAge","job","workplace","location","destination","gold","lastPaidCycle","lastNeedsCycle","lastRoutineSlot","nextTravelTick","routine","health","recoveryUntil");
            Civilian c = new Civilian(uuid(row,"id"),uuid(row,"household"),text(row,"name",80,false),text(row,"home",128,false),
                    integer(row,"country",0,31),integer(row,"city",0,8),integer(row,"adultAge",18,100),enumeration(row,"job",Job.class),number(row,"gold",0,CityLifeState.MAX_MONEY));
            c.workplace = text(row,"workplace",128,true); c.location = text(row,"location",128,false); c.destination = text(row,"destination",128,true);
            c.lastPaidCycle = number(row,"lastPaidCycle",-1,Long.MAX_VALUE); c.lastNeedsCycle = number(row,"lastNeedsCycle",-1,Long.MAX_VALUE);
            c.lastRoutineSlot = number(row,"lastRoutineSlot",-1,Long.MAX_VALUE); c.routine = enumeration(row,"routine",Routine.class);
            c.nextTravelTick=number(row,"nextTravelTick",0,Long.MAX_VALUE);
            c.health = integer(row,"health",0,20); c.recoveryUntil = number(row,"recoveryUntil",-1,Long.MAX_VALUE);
            c.trip = optionalUuid(row,"trip"); c.position = row.has("position") ? position(object(row.get("position"))) : null;
            c.workCargoDeath=row.has("workCargoDeath")?workCargoDeath(object(row.get("workCargoDeath"))):null;
            put(s.civilians,c.id,c);
        }
        for (JsonElement raw : array(root,"businesses",CityLifeState.MAX_BUSINESSES)) {
            JsonObject row = object(raw); optionalFields(row,Set.of("lastFoodIntake","finiteFoodSupplier"),"facility","country","job","cash","employees","stock","lastRestockCycle","totalSales","totalWages");
            Business b = new Business(text(row,"facility",128,false),integer(row,"country",0,31),enumeration(row,"job",Job.class),number(row,"cash",0,CityLifeState.MAX_MONEY));
            for (JsonElement id : array(row,"employees",8)) if (!b.employees.add(uuid(id))) throw invalid();
            JsonObject stock=object(row.get("stock"));if(stock.size()>Good.values().length)throw invalid();
            for(String key:stock.keySet())b.stock.put(Good.valueOf(key),integer(stock,key,0,64));
            b.lastRestockCycle=number(row,"lastRestockCycle",-1,Long.MAX_VALUE);
            if(row.has("finiteFoodSupplier"))b.finiteFoodSupplier=text(row,"finiteFoodSupplier",128,false);
            if(row.has("lastFoodIntake")){
                var receipt=object(row.get("lastFoodIntake"));fields(receipt,"shipmentSequence","source","destination","good","quantity","payment");
                b.lastFoodIntake=new FoodIntakeReceipt(number(receipt,"shipmentSequence",1,Long.MAX_VALUE),
                        text(receipt,"source",128,false),text(receipt,"destination",128,false),enumeration(receipt,"good",Good.class),
                        integer(receipt,"quantity",1,8),number(receipt,"payment",1,CityLifeState.MAX_MONEY));
            }
            b.totalSales = number(row,"totalSales",0,Long.MAX_VALUE); b.totalWages = number(row,"totalWages",0,Long.MAX_VALUE); put(s.businesses,b.facility,b);
        }
        for (JsonElement raw : array(root,"incidents",CityLifeState.MAX_INCIDENTS)) {
            JsonObject row = object(raw); fields(row,"id","kind","country","city","source","position","openedCycle","status","changedCycle","shelter","hospital","responder","affected","workers","nativeResolved");
            Incident i = new Incident(uuid(row,"id"),enumeration(row,"kind",IncidentKind.class),integer(row,"country",0,31),integer(row,"city",0,8),text(row,"source",128,false),position(object(row.get("position"))),number(row,"openedCycle",0,Long.MAX_VALUE));
            i.status = enumeration(row,"status",IncidentStatus.class); i.changedCycle = number(row,"changedCycle",i.openedCycle,Long.MAX_VALUE);
            i.shelter = text(row,"shelter",128,true); i.hospital = text(row,"hospital",128,true); i.responder = text(row,"responder",128,true);
            for (JsonElement id : array(row,"affected",CityLifeState.MAX_CIVILIANS)) if (!i.affected.add(uuid(id))) throw invalid();
            for(JsonElement id:array(row,"workers",8))if(!i.workers.add(uuid(id)))throw invalid();
            i.nativeResolved = flag(row,"nativeResolved"); put(s.incidents,i.id,i);
        }
        for (JsonElement raw : array(root,"reports",CityLifeState.MAX_REPORTS)) {
            JsonObject row = object(raw); fields(row,"id","actor","facility","scenario","grade","startedTick","endedTick","hits","damage","successes","completed","reason");
            TrainingReport report = new TrainingReport(uuid(row,"id"),uuid(row,"actor"),text(row,"facility",128,false),enumeration(row,"scenario",Equipment.class),enumeration(row,"grade",Grade.class),number(row,"startedTick",0,Long.MAX_VALUE),number(row,"endedTick",0,Long.MAX_VALUE),integer(row,"hits",0,10_000),decimal(row,"damage"),integer(row,"successes",0,10_000),flag(row,"completed"),text(row,"reason",160,false));
            put(s.reports,report.id(),report);
        }
        for (JsonElement raw : array(root,"recovery",4_096)) {
            JsonObject row = object(raw); fields(row,"actor","cycle"); put(s.recoveryUsedCycle,uuid(row,"actor"),number(row,"cycle",0,Long.MAX_VALUE));
        }
        for (JsonElement raw : array(root,"trainingSessions",16)) {
            JsonObject row=object(raw); fields(row,"id","actor","facility","scenario","grade","startedTick");
            TrainingReservation reservation=new TrainingReservation(uuid(row,"id"),uuid(row,"actor"),text(row,"facility",128,false),enumeration(row,"scenario",Equipment.class),enumeration(row,"grade",Grade.class),number(row,"startedTick",0,Long.MAX_VALUE));
            put(s.trainingSessions,reservation.actor(),reservation);
        }
        for(JsonElement raw:array(root,"repairs",256)){
            JsonObject row=object(raw);optionalFields(row,Set.of("repairWorker","repairCargo","work","supportIndex","paidAhead","bucketReturn","conduitSite","roadHeldCargo","roadAccess","roadDeferred"),"id","facility","blocks","observedCycle","cursor","restored");
            java.util.ArrayList<RepairBlock> blocks=new java.util.ArrayList<>();
            for(JsonElement value:array(row,"blocks",128)){
                JsonObject block=object(value);fields(block,"position","block","properties");JsonObject properties=object(block.get("properties"));
                if(properties.size()>16)throw invalid();Map<String,String> states=new java.util.TreeMap<>();properties.entrySet().forEach(e->states.put(e.getKey(),primitiveString(e.getValue())));
                blocks.add(new RepairBlock(position(object(block.get("position"))),text(block,"block",128,false),states));
            }
            ConduitRepairSite conduitSite=null;
            if(row.has("conduitSite")){
                if(schema!=5)throw invalid();var site=object(row.get("conduitSite"));
                fields(site,"infrastructure","roads","geometry","country","fragment","source","position","channel");
                conduitSite=new ConduitRepairSite(text(site,"infrastructure",64,false),text(site,"roads",64,false),text(site,"geometry",64,false),
                        integer(site,"country",0,31),integer(site,"fragment",0,MunicipalConduitState.COUNTRY_ID_SLOTS-1),text(site,"source",128,false),
                        position(object(site.get("position"))),text(site,"channel",16,false));
            }
            RepairJob job=new RepairJob(uuid(row,"id"),text(row,"facility",128,false),blocks,number(row,"observedCycle",0,Long.MAX_VALUE),row.has("work")?enumeration(row,"work",RepairWork.class):RepairWork.RESTORE_BLOCK,conduitSite);
            if(row.has("roadDeferred")){
                if(schema!=5||conduitSite==null)throw invalid();var deferred=object(row.get("roadDeferred"));
                optionalFields(deferred,Set.of("predecessor"));job.roadDeferred=new RoadDeferred(deferred.has("predecessor")?uuid(deferred,"predecessor"):null);
            }
            if(row.has("roadAccess")){
                if(conduitSite==null)throw invalid();var access=object(row.get("roadAccess"));
                optionalFields(access,Set.of("carrier","tool","settledMaterial","uncertain","pendingBackfill","coverCargo","coverUnsettled","recovery"),"plan","direction","parts","excavation","harvested","backfill","placed","supplyIndex","pendingPart","pendingCount");
                var parts=new ArrayList<MunicipalRoadAccessState.Part>();
                for(var value:array(access,"parts",MunicipalRoadAccessState.MAX_PARTS)){
                    var part=object(value);fields(part,"before","after","item","count");
                    parts.add(new MunicipalRoadAccessState.Part(accessBlock(object(part.get("before"))),accessBlock(object(part.get("after"))),text(part,"item",128,true),integer(part,"count",0,64)));
                }
                var saved=new MunicipalRoadAccessState(text(access,"plan",64,false),text(access,"direction",5,false),parts);
                saved.excavation=integer(access,"excavation",0,parts.size());saved.harvested=number(access,"harvested",0,(1L<<parts.size())-1);
                saved.backfill=integer(access,"backfill",0,parts.size());saved.placed=flag(access,"placed");saved.supplyIndex=integer(access,"supplyIndex",-1,parts.size()-1);
                saved.pendingPart=integer(access,"pendingPart",-1,parts.size()-1);saved.pendingCount=integer(access,"pendingCount",0,64);saved.carrier=optionalUuid(access,"carrier");
                if(access.has("tool")){
                    var tool=object(access.get("tool"));fields(tool,"infrastructure","supplier","propertyVersion","id","dropChanceBits");
                    saved.tool=new MunicipalRoadTool.Lease(text(tool,"infrastructure",64,false),text(tool,"supplier",128,false),number(tool,"propertyVersion",0,Long.MAX_VALUE),uuid(tool,"id"),integer(tool,"dropChanceBits",Integer.MIN_VALUE,Integer.MAX_VALUE));
                }
                if(access.has("settledMaterial"))saved.settledMaterial=accessCargo(object(access.get("settledMaterial")));
                if(access.has("coverCargo"))saved.coverCargo=accessCargo(object(access.get("coverCargo")));
                if(access.has("coverUnsettled"))saved.coverUnsettled=accessCargo(object(access.get("coverUnsettled")));
                if(access.has("recovery")){if(schema!=5)throw invalid();saved.recovery=roadRecovery(object(access.get("recovery")));}
                saved.uncertain=access.has("uncertain")&&flag(access,"uncertain");saved.pendingBackfill=access.has("pendingBackfill")&&flag(access,"pendingBackfill");saved.validate();job.roadAccess=saved;
            }
            job.cursor=integer(row,"cursor",0,blocks.size());job.restored=integer(row,"restored",0,job.cursor);job.repairWorker=optionalUuid(row,"repairWorker");
            job.bucketReturn=row.has("bucketReturn")&&flag(row,"bucketReturn");
            if(row.has("roadHeldCargo")){
                if(job.conduitSite==null)throw invalid();var cargo=object(row.get("roadHeldCargo"));fields(cargo,"supplier","carrier","item","cursor");
                job.roadHeldCargo=new RepairCargo(text(cargo,"supplier",128,false),uuid(cargo,"carrier"),text(cargo,"item",128,false),integer(cargo,"cursor",0,0));
            }
            if(job.bucketReturn&&(job.work!=RepairWork.WATER_REFILL||!job.complete()))throw invalid();
            job.supportIndex=row.has("supportIndex")?integer(row,"supportIndex",-1,blocks.size()-1):-1;
            if(row.has("paidAhead"))for(var value:array(row,"paidAhead",128)){
                var index=new JsonObject();index.add("index",value);
                if(!job.paidAhead.add(integer(index,"index",job.cursor,blocks.size()-1)))throw invalid();
            }
            if(job.supportState()&&(job.work!=RepairWork.RESTORE_BLOCK||job.complete())
                    ||job.supportIndex>=0&&(!job.supports(job.cursor,job.supportIndex)||job.paidAhead.contains(job.supportIndex))
                    ||job.paidAhead.stream().anyMatch(index->!job.supportReceipt(index))
                    ||job.restored+job.paidAhead.size()>blocks.size())throw invalid();
            if(row.has("repairCargo")){
                var cargo=object(row.get("repairCargo"));fields(cargo,"supplier","carrier","item","cursor");
                job.repairCargo=new RepairCargo(text(cargo,"supplier",128,false),uuid(cargo,"carrier"),
                        text(cargo,"item",128,false),integer(cargo,"cursor",0,blocks.size()-1));
            }
            put(s.repairs,job.id,job);
        }
        int parcelBytes=0;Set<UUID> activeCommerceCargo=new HashSet<>();Set<String> activeMunicipalCargo=new HashSet<>();
        for(JsonElement raw:array(root,"parcels",512)){
            JsonObject row=object(raw);optionalFields(row,Set.of("recovery","returnFacility","guildCrystalRank","commerceLot","municipal"),"id","sender","recipient","origin","destination","openedCycle","trip","item","status","completedCycle");
            String item=primitiveString(row.get("item"));if(item.length()>65_536)throw invalid();parcelBytes=Math.addExact(parcelBytes,item.getBytes(StandardCharsets.UTF_8).length);
            if(parcelBytes>8*1024*1024)throw invalid();
            Parcel parcel=new Parcel(uuid(row,"id"),uuid(row,"sender"),uuid(row,"recipient"),text(row,"origin",128,false),text(row,"destination",128,false),item.isEmpty()?"{}":item,number(row,"openedCycle",0,Long.MAX_VALUE));
            parcel.item=item;parcel.trip=uuid(row,"trip");parcel.status=enumeration(row,"status",ParcelStatus.class);parcel.completedCycle=number(row,"completedCycle",-1,Long.MAX_VALUE);
            if(row.has("municipal")){
                var purchase=object(row.get("municipal"));fields(purchase,"country","price","escrow","stop","lastAttemptTick");
                var order=new MunicipalPurchase(integer(purchase,"country",0,31),number(purchase,"price",1,CityLifeState.MAX_MONEY),text(purchase,"stop",128,false));
                order.escrow=number(purchase,"escrow",0,order.price);order.lastAttemptTick=number(purchase,"lastAttemptTick",-1,Long.MAX_VALUE);parcel.municipal=order;
                if(schema<2||row.has("commerceLot")||row.has("guildCrystalRank")||!parcel.sender.equals(order.actor())||!parcel.recipient.equals(order.actor())
                        ||order.escrow!=(parcel.status==ParcelStatus.CLAIMED?0:order.price)
                        ||parcel.status!=ParcelStatus.CLAIMED&&!activeMunicipalCargo.add(parcel.destination))throw invalid();
            }
            if(row.has("commerceLot")){
                parcel.commerceLot=uuid(row,"commerceLot");
                if(!item.isEmpty()||row.has("guildCrystalRank")||!parcel.sender.equals(parcel.recipient)
                        ||parcel.status!=ParcelStatus.CLAIMED&&!activeCommerceCargo.add(parcel.commerceLot))throw invalid();
            }
            if(row.has("recovery")){
                var recovery=object(row.get("recovery"));fields(recovery,"vehicle","incident","generation");
                parcel.recovery=new ParcelRecovery(uuid(recovery,"vehicle"),uuid(recovery,"incident"),number(recovery,"generation",1,Long.MAX_VALUE));
            }
            parcel.returnFacility=row.has("returnFacility")?text(row,"returnFacility",128,false):null;
            if(row.has("guildCrystalRank")){
                parcel.guildCrystalRank=integer(row,"guildCrystalRank",1,9);
                if(!parcel.sender.equals(parcel.recipient))throw invalid();
            }
            if(!parcel.commerceOwned()&&parcel.item.isEmpty()!=(parcel.status==ParcelStatus.CLAIMED)||parcel.completedCycle==-1!=(parcel.status==ParcelStatus.IN_TRANSIT)
                    ||parcel.completedCycle>=0&&parcel.completedCycle<parcel.openedCycle
                    ||parcel.returnFacility!=null&&(parcel.recovery==null||parcel.status!=ParcelStatus.RETURNED&&parcel.status!=ParcelStatus.CLAIMED)
                    ||parcel.recovery!=null&&(parcel.status==ParcelStatus.READY
                    ||(parcel.status==ParcelStatus.RETURNED||parcel.status==ParcelStatus.CLAIMED)&&parcel.returnFacility==null))throw invalid();
            put(s.parcels,parcel.id,parcel);
        }
        for(JsonElement raw:array(root,"hunterJourneys",512)){
            JsonObject row=object(raw);
            optionalFields(row,Set.of("view","trip","previousGroup"),"hunter","operation","kind","origin","destination","target","createdCycle","stage","nextAttemptTick","walkDueCycle","changedCycle","previousNoAi");
            HunterJourney journey=new HunterJourney(uuid(row,"hunter"),uuid(row,"operation"),enumeration(row,"kind",JourneyKind.class),
                    text(row,"origin",128,false),text(row,"destination",128,false),position(object(row.get("target"))),number(row,"createdCycle",0,Long.MAX_VALUE));
            journey.view=optionalUuid(row,"view");journey.trip=optionalUuid(row,"trip");journey.previousGroup=optionalUuid(row,"previousGroup");
            journey.stage=enumeration(row,"stage",JourneyStage.class);journey.nextAttemptTick=number(row,"nextAttemptTick",0,Long.MAX_VALUE);
            journey.walkDueCycle=number(row,"walkDueCycle",0,Long.MAX_VALUE);journey.changedCycle=number(row,"changedCycle",journey.createdCycle,Long.MAX_VALUE);
            journey.previousNoAi=flag(row,"previousNoAi");
            if(journey.stage==JourneyStage.TRAVELLING&&journey.trip==null)throw invalid();
            put(s.hunterJourneys,journey.hunter,journey);
        }
        if(schema>=2){
            for(var raw:array(root,"districts",MunicipalDistrict.MAX_DISTRICTS)){
                var row=object(raw);
                if(schema>=3){
                    optionalFields(row,Set.of("development","housingDevelopment","housing","forestry"),"supplier","oreMask","utilityPolicy");
                    if(!(schema==5?MunicipalDistrict.COUNTRY_DISTRIBUTION_POLICY:schema==4?MunicipalDistrict.DISTRIBUTION_POLICY:MunicipalDistrict.SERVICES_POLICY).equals(text(row,"utilityPolicy",64,false)))throw invalid();
                }else optionalFields(row,Set.of("development","housingDevelopment","housing","forestry"),"supplier","oreMask");
                var d=new MunicipalDistrict(text(row,"supplier",128,false),schema>=3,schema>=4,schema==5);d.oreMask=number(row,"oreMask",0,MunicipalOrePolicy.MASK);
                if(row.has("development"))d.development=development(object(row.get("development")),false);
                if(row.has("housingDevelopment"))d.housingDevelopment=development(object(row.get("housingDevelopment")),true);
                if(row.has("housing"))d.housing=housing(object(row.get("housing")));
                if(row.has("forestry"))d.forestry=forestry(object(row.get("forestry")));put(s.municipalDistricts,d.supplier,d);
            }
            if(s.municipalDistricts.isEmpty())throw invalid();
            s.municipalDistrictCursor=integer(root,"districtCursor",0,s.municipalDistricts.size()-1);
        }
        if(schema>=4){
            var network=object(root.get("conduitNetwork"));
            if(schema==5)fields(network,"policy","fingerprint","countries","observations","tanks");else fields(network,"policy","fingerprint","observations","tanks");
            String policy=schema==5?MunicipalConduitState.COUNTRY_POLICY:MunicipalConduitState.POLICY;
            if(!policy.equals(text(network,"policy",64,false)))throw invalid();
            int slots=schema==5?MunicipalConduitState.COUNTRY_ID_SLOTS:MunicipalConduitState.MAX_FRAGMENTS;
            var observations=new LinkedHashMap<Integer,Integer>();
            for(var raw:array(network,"observations",slots)){
                var row=object(raw);fields(row,"fragment","mask");
                put(observations,integer(row,"fragment",0,slots-1),integer(row,"mask",0,3));
            }
            s.conduitNetwork=new MunicipalConduitState(policy,text(network,"fingerprint",64,true),observations);
            if(schema==5)for(var raw:array(network,"countries",32)){
                var row=object(raw);fields(row,"country","fingerprint","fragments");
                s.conduitNetwork.restoreCountry(integer(row,"country",0,31),text(row,"fingerprint",64,false),integer(row,"fragments",1,MunicipalConduitState.MAX_FRAGMENTS));
            }
            var seenTanks=new HashSet<String>();
            for(var raw:array(network,"tanks",MunicipalDistrict.MAX_DISTRICTS)){
                var row=object(raw);fields(row,"facility","levels");String id=text(row,"facility",128,false);
                if(!seenTanks.add(id))throw invalid();
                s.conduitNetwork.recordTanks(id,number(row,"levels",0,MunicipalConduitState.MAX_TANK_LEVELS));
            }
        }
        int observationLimit=s.municipalDistricts.isEmpty()?5:s.utilityObservationLimit();
        if(root.has("powerObservations"))for(JsonElement raw:array(root,"powerObservations",observationLimit)){
            JsonObject row=object(raw);fields(row,"facility","mask");
            String id=text(row,"facility",128,false);int mask=integer(row,"mask",0,schema>=3?Integer.MAX_VALUE:7);
            if(!s.validPowerObservationFor(s.property(id),mask))throw invalid();
            put(s.powerObservations,id,mask);
        }
        if(root.has("waterObservations"))for(JsonElement raw:array(root,"waterObservations",observationLimit)){
            JsonObject row=object(raw);fields(row,"facility","value");
            String id=text(row,"facility",128,false);int value=integer(row,"value",0,schema>=3?72:6);
            if(!s.validWaterObservationFor(s.property(id),value))throw invalid();
            put(s.waterObservations,id,value);
        }
        if(root.has("municipalOre")){
            var ore=object(root.get("municipalOre"));fields(ore,"source","mask");
            s.municipalOreSource=text(ore,"source",128,false);
            s.municipalOreMask=number(ore,"mask",1,MunicipalOrePolicy.MASK);
        }
        if(root.has("development"))s.development=development(object(root.get("development")),false);
        if(root.has("housingDevelopment"))s.housingDevelopment=development(object(root.get("housingDevelopment")),true);
        if(root.has("housing"))s.housing=housing(object(root.get("housing")));
        validate(s); return s;
    }
    private static JsonObject housing(HousingReservation h){
        var result=JSON.toJsonTree(h).getAsJsonObject();var contributions=new JsonArray();
        h.contributions.forEach((member,amount)->{var row=new JsonObject();row.addProperty("member",member.toString());row.addProperty("amount",amount);contributions.add(row);});
        result.add("contributions",contributions);return result;
    }
    private static HousingReservation housing(JsonObject row){
            fields(row,"household","origin","facility","originVersion","openedCycle","price","members","contributions","purchased","occupied","deedVersion","occupancyCycle");
            var members=new ArrayList<UUID>();for(var member:array(row,"members",4))members.add(UUID.fromString(member.getAsString()));
            var contributions=new LinkedHashMap<UUID,Long>();for(var raw:array(row,"contributions",4)){
                var entry=object(raw);fields(entry,"member","amount");put(contributions,uuid(entry,"member"),number(entry,"amount",1,CityLifeState.price("HOUSE")));
            }
            var h=new HousingReservation(uuid(row,"household"),text(row,"origin",128,false),text(row,"facility",128,false),
                    number(row,"originVersion",0,Long.MAX_VALUE),number(row,"openedCycle",0,Long.MAX_VALUE),members,contributions);
            if(number(row,"price",h.price,h.price)!=h.price)throw invalid();
            h.purchased=flag(row,"purchased");h.occupied=flag(row,"occupied");h.deedVersion=number(row,"deedVersion",-1,Long.MAX_VALUE);h.occupancyCycle=number(row,"occupancyCycle",-1,Long.MAX_VALUE);return h;
    }
    private static DevelopmentProject development(JsonObject row,boolean housing){
        optionalFields(row,Set.of("worker","repairIndex","cargoReturn","demandHousehold"),"facility","supplier","anchor","observedSales","openedCycle","steps","cursor","cargoCount","escrow","lastBuildTick","cargoItem","commissioned");
        var household=optionalUuid(row,"demandHousehold");if(housing!=(household!=null))throw invalid();
        var project=new DevelopmentProject(text(row,"facility",128,false),text(row,"supplier",128,false),text(row,"anchor",128,false),
                number(row,"observedSales",housing?0:DevelopmentPolicy.SALES_THRESHOLD,housing?0:CityLifeState.MAX_MONEY),
                number(row,"openedCycle",0,Long.MAX_VALUE),integer(row,"steps",1,DevelopmentPolicy.MAX_STEPS),household);
        project.cursor=integer(row,"cursor",0,project.steps);project.repairIndex=row.has("repairIndex")?integer(row,"repairIndex",-1,Math.max(-1,project.cursor-1)):-1;project.cargoCount=integer(row,"cargoCount",0,DevelopmentPolicy.MAX_CARGO);
        project.escrow=number(row,"escrow",0,DevelopmentPolicy.commitment(project.steps,housing));project.lastBuildTick=number(row,"lastBuildTick",-1,Long.MAX_VALUE);
        project.cargoItem=text(row,"cargoItem",128,true);project.worker=optionalUuid(row,"worker");project.commissioned=flag(row,"commissioned");project.cargoReturn=row.has("cargoReturn")&&flag(row,"cargoReturn");return project;
    }
    private static void validateHousing(CityLifeState s,DevelopmentProject development,DevelopmentProject housingDevelopment,HousingReservation housing){
        if(housingDevelopment!=null&&s.property(housingDevelopment.supplier)==null)throw invalid();
        if(development!=null&&development.housing()||housingDevelopment!=null&&(!housingDevelopment.housing()
                ||development==null||!development.commissioned||housing==null
                ||!housingDevelopment.demandHousehold.equals(housing.household)||!housingDevelopment.facility.equals(housing.facility)
                ||housingDevelopment.commissioned!=housing.purchased))throw invalid();
        if(housing!=null){
            var h=housing;var family=s.households.get(h.household);var origin=s.property(h.origin);var destination=s.property(h.facility);
            if(family==null||origin==null||!origin.kind.equals("APARTMENT")||h.originVersion>origin.version
                    ||development==null||!development.commissioned||!h.facility.equals("f/"+origin.country+"/"+origin.city+"/house/0")
                    ||housingDevelopment!=null&&(s.property(housingDevelopment.supplier).country!=origin.country||s.property(housingDevelopment.supplier).city!=origin.city)
                    ||!family.members().equals(h.members)||!family.home().equals(h.occupied?h.facility:h.origin)
                    ||h.occupied&&!h.purchased||h.occupied!=(h.occupancyCycle>=0)||h.occupancyCycle>=0&&h.occupancyCycle<h.openedCycle
                    ||h.purchased!=(h.deedVersion>=1)||!h.purchased&&h.deedVersion!=-1
                    ||h.purchased&&(housingDevelopment==null||!housingDevelopment.commissioned||destination==null||!destination.kind.equals("HOUSE")
                        ||destination.country!=origin.country||destination.city!=origin.city||destination.version<h.deedVersion)
                    ||!h.purchased&&destination!=null)throw invalid();
        }
    }
    static void validate(CityLifeState s) {
        boolean distribution=s.municipalDistricts.values().stream().anyMatch(d->d.distribution);
        if(distribution!=(s.conduitNetwork!=null))throw invalid();
        boolean partitioned=s.municipalDistricts.values().stream().anyMatch(d->d.partitioned);
        if(s.municipalDistricts.values().stream().map(d->d.partitioned).distinct().count()>1
                ||s.conduitNetwork!=null&&s.conduitNetwork.countryIndexed()!=partitioned)throw invalid();
        if(partitioned){
            var countries=s.municipalDistricts.values().stream().map(d->d.country).collect(java.util.stream.Collectors.toSet());
            var claims=s.conduitNetwork.countryClaims();
            if(!countries.containsAll(claims.keySet())||!claims.isEmpty()&&s.conduitNetwork.fingerprint().isEmpty()
                    ||s.conduitNetwork.observations().keySet().stream().anyMatch(i->{var claim=claims.get(i/MunicipalConduitState.MAX_FRAGMENTS);return claim==null||i%MunicipalConduitState.MAX_FRAGMENTS>=claim.fragments();}))throw invalid();
        }
        if(s.conduitNetwork!=null)for(var id:s.conduitNetwork.tanks().keySet()){
            var source=s.property(id);long levels=s.conduitNetwork.tankLevels(id);int contents=0;
            for(int module=0;module<24;module++)contents+=(int)((levels>>>(2*module))&3);
            if(contents!=s.municipalWaterObservation(id))throw invalid();
            if(source==null||!source.kind.equals("GOVERNMENT")||!id.equals("f/"+source.country+"/"+source.city+"/government/0")
                    ||s.municipalDistricts.values().stream().noneMatch(d->d.country==source.country&&d.city==source.city))throw invalid();
        }
        if(s.municipalDistricts.values().stream().map(d->d.distribution).distinct().count()>1)throw invalid();
        if(!s.municipalDistricts.isEmpty()){
            if(s.municipalDistricts.values().stream().map(d->d.services).distinct().count()!=1)throw invalid();
            if(s.municipalDistricts.size()>MunicipalDistrict.MAX_DISTRICTS||s.municipalDistrictCursor<0||s.municipalDistrictCursor>=s.municipalDistricts.size()
                    ||s.development!=null||s.housingDevelopment!=null||s.housing!=null||!s.municipalOreSource.isEmpty()||s.municipalOreMask!=0
                    ||s.infrastructureFingerprint.isEmpty())throw invalid();
            for(var entry:s.municipalDistricts.entrySet()){
                var d=entry.getValue();var source=s.property(d.supplier);
                if(!entry.getKey().equals(d.supplier)||!MunicipalOrePolicy.validMask(d.oreMask)
                        ||source!=null&&(!source.kind.equals("WORKSHOP")||source.country!=d.country||source.city!=d.city)
                        ||d.oreMask!=0&&(source==null||s.business(d.supplier)==null)
                        ||d.development!=null&&(!d.development.facility.equals(d.prefix()+"shop/0")||!d.development.supplier.equals(d.supplier))
                        ||d.housingDevelopment!=null&&(!d.housingDevelopment.facility.equals(d.prefix()+"house/0")||!d.housingDevelopment.supplier.equals(d.supplier))
                        ||d.housing!=null&&!d.housing.facility.equals(d.prefix()+"house/0"))throw invalid();
                if(d.forestry!=null){
                    d.forestry.validate();
                    if(!d.partitioned||!d.supplier.equals(d.forestry.supplier)||!s.infrastructureFingerprint.equals(d.forestry.infrastructure)
                            ||(source==null||s.business(d.supplier)==null)
                                &&!(d.forestry.phase==MunicipalForestryState.Phase.GROWING&&d.forestry.generation==0
                                    &&d.forestry.standing.isEmpty()&&d.forestry.pending.isEmpty()&&d.forestry.published.isEmpty()))throw invalid();
                }
                validateHousing(s,d.development,d.housingDevelopment,d.housing);
            }
        }else if(s.municipalDistrictCursor!=0)throw invalid();
        if (s.initialCapital != s.publicFunds.size() * 1_000_000L || s.totalGold() != s.initialCapital + s.externalInflow - s.externalOutflow
                || s.properties.isEmpty() != s.publicFunds.isEmpty() || s.infrastructureFingerprint.isEmpty() && !s.properties.isEmpty()) throw invalid();
        for (Property p : s.properties.values()) {
            if (!s.publicFunds.containsKey(p.country) || p.owner.kind() == OwnerKind.CIVILIAN && !s.civilians.containsKey(p.owner.id())) throw invalid();
        }
        for (Civilian c : s.civilians.values()) {
            Household h = s.households.get(c.household); Property home = s.properties.get(c.home);
            if (h == null || home == null || !h.home().equals(c.home) || !h.members().contains(c.id) || home.country != c.country || home.city != c.city
                    || !s.properties.containsKey(c.location) || !c.destination.isEmpty() && !s.properties.containsKey(c.destination)
                    || !c.workplace.isEmpty() && (!s.businesses.containsKey(c.workplace) || !s.businesses.get(c.workplace).employees.contains(c.id))
                    || c.routine == Routine.DECEASED != (c.health == 0)
                    || c.workCargoDeath!=null&&(c.health!=0||c.trip!=null||!s.matchesWorkCargo(c,c.workCargoDeath))) throw invalid();
        }
        for (Household h : s.households.values()) for (UUID id : h.members()) {
            Civilian c = s.civilians.get(id); if (c == null || !c.household.equals(h.id()) || !c.home.equals(h.home())) throw invalid();
        }
        long latestIntakePayments=0;
        Set<Long> latestFoodShipments=new HashSet<>();
        for (Business b : s.businesses.values()) {
            Property facility = s.properties.get(b.facility);
            if (facility == null || !CityLifeState.BUSINESS.contains(facility.kind) || b.country != facility.country) throw invalid();
            if(b.stock.keySet().stream().anyMatch(good->!good.admitted(facility.kind)))throw invalid();
            if(b.finiteFoodSupplier!=null&&(s.infrastructureFingerprint.isEmpty()
                    ||b.finiteFoodSupplier.equals(b.facility)||!Set.of("SHOP","SUPERMARKET","RESTAURANT").contains(facility.kind)
                    ||b.lastFoodIntake!=null&&!b.finiteFoodSupplier.equals(b.lastFoodIntake.source())))throw invalid();
            if(b.lastFoodIntake!=null){
                var receipt=b.lastFoodIntake;
                if(!receipt.destination().equals(b.facility)||!receipt.good().admitted(facility.kind)
                        ||!latestFoodShipments.add(receipt.shipmentSequence())
                        ||latestIntakePayments>s.externalOutflow-receipt.payment())throw invalid();
                latestIntakePayments+=receipt.payment();
            }
            if(Set.of("WORKSHOP","SHOP","SUPERMARKET","RESTAURANT").contains(facility.kind)&&facility.owner.kind()==OwnerKind.CIVILIAN){
                var owner=s.civilians.get(facility.owner.id());
                if(owner==null||owner.country!=facility.country||owner.city!=facility.city||facility.locked||facility.listed||facility.renter!=null)throw invalid();
            }
            for (UUID id : b.employees) { Civilian c = s.civilians.get(id); if (c == null || !c.workplace.equals(b.facility) || c.job != b.job) throw invalid(); }
        }
        for (Incident incident : s.incidents.values()) {
            for (UUID id : incident.affected) if (!s.civilians.containsKey(id)) throw invalid();
            for(UUID id:incident.workers)if(!s.civilians.containsKey(id)||incident.affected.contains(id))throw invalid();
            for (String id : List.of(incident.shelter,incident.hospital,incident.responder)) if (!id.isEmpty() && !s.properties.containsKey(id)) throw invalid();
        }
        for (TrainingReport report : s.reports.values()) if (!s.properties.containsKey(report.facility())) throw invalid();
        for (TrainingReservation reservation:s.trainingSessions.values()) if(!s.properties.containsKey(reservation.facility())||s.reports.containsKey(reservation.id())) throw invalid();
        if(s.municipalOreSource.isEmpty()){
            if(s.municipalOreMask!=0)throw invalid();
        }else{
            var source=s.property(s.municipalOreSource);
            if(source==null||!source.kind.equals("WORKSHOP")||s.business(source.id)==null
                    ||s.municipalOreMask==0||!MunicipalOrePolicy.validMask(s.municipalOreMask))throw invalid();
        }
        Set<UUID> repairCrew=new HashSet<>();
        Set<Position> roadRepairCells=new HashSet<>();
        Set<Position> deferredRoadCells=new HashSet<>();
        for(RepairJob job:s.repairs.values()){
            if(!s.properties.containsKey(job.facility))throw invalid();
            if(job.roadDeferred!=null){
                if(job.conduitSite==null||job.complete()||job.cursor!=0||job.restored!=0||job.roadAccess!=null
                        ||job.repairWorker!=null||job.repairCargo!=null||job.roadHeldCargo!=null||job.bucketReturn||job.supportState())throw invalid();
                var predecessor=job.roadDeferred.predecessor();
                if(predecessor!=null){
                    var prior=s.repairs.get(predecessor);
                    if(prior==null||prior==job||prior.conduitSite==null||prior.roadDeferred!=null
                            ||!prior.conduitSite.roads().equals(job.conduitSite.roads())
                            ||prior.conduitSite.position().equals(job.conduitSite.position())&&!prior.complete()
                                &&(prior.roadAccess==null||!prior.roadAccess.placed))throw invalid();
                }
            }
            if(job.roadAccess!=null){
                var access=job.roadAccess;access.validate();var site=s.property(job.facility);
                if(job.conduitSite==null||access.parts.stream().anyMatch(p->p.before().position().equals(job.conduitSite.position()))
                        ||access.carrier!=null&&!s.civilians.containsKey(access.carrier)
                        ||job.complete()&&(!access.backfilled()||access.tool!=null||access.uncertain||access.coverCargo!=null||access.coverUnsettled!=null))throw invalid();
                for(var cargo:java.util.Arrays.asList(access.coverCargo,access.coverUnsettled))if(cargo!=null){
                    var source=s.property(cargo.supplier());
                    if(source==null||!source.kind.equals("WORKSHOP")||s.business(source.id)==null
                            ||source.country!=site.country||source.city!=site.city||!s.civilians.containsKey(cargo.carrier()))throw invalid();
                }
                if(access.recovery!=null)access.recovery.validate(s,job);
                if(access.tool!=null){
                    var source=s.property(access.tool.supplier());
                    if(!access.tool.infrastructure().equals(s.infrastructureFingerprint)||source==null||!source.kind.equals("WORKSHOP")
                            ||s.business(source.id)==null||source.country!=site.country||source.city!=site.city)throw invalid();
                }
                if(access.settledMaterial!=null){
                    var receipt=access.settledMaterial;var source=s.property(receipt.supplier());
                    if(source==null||!source.kind.equals("WORKSHOP")||s.business(source.id)==null||source.country!=site.country||source.city!=site.city
                            ||!s.civilians.containsKey(receipt.carrier())||receipt.cursor()!=0||!receipt.item().equals(RepairMaterialPolicy.itemFor(job.blocks.getFirst().block())))throw invalid();
                }
            }
            if(job.roadHeldCargo!=null){
                var cargo=job.roadHeldCargo;var source=s.property(cargo.supplier());var destination=s.property(job.facility);
                if(job.conduitSite==null||job.complete()||job.repairCargo!=null||source==null||!source.kind.equals("WORKSHOP")
                        ||s.business(source.id)==null||source.country!=destination.country||source.city!=destination.city
                        ||source.id.equals(destination.id)||!s.civilians.containsKey(cargo.carrier())||cargo.cursor()!=0
                        ||!cargo.item().equals(RepairMaterialPolicy.itemFor(job.blocks.getFirst().block())))throw invalid();
            }
            if(job.conduitSite!=null){
                var site=job.conduitSite;var property=s.property(job.facility);
                var claim=s.conduitNetwork==null?null:s.conduitNetwork.countryClaims().get(site.country());
                if(s.conduitNetwork==null||!s.conduitNetwork.countryIndexed()||claim==null
                        ||!site.infrastructure().equals(s.infrastructureFingerprint)||!site.geometry().equals(claim.fingerprint())
                        ||site.fragment()%MunicipalConduitState.MAX_FRAGMENTS>=claim.fragments()
                        ||property.country!=site.country()||!property.kind.equals("GOVERNMENT")
                        ||!job.complete()&&!(job.roadDeferred==null?roadRepairCells:deferredRoadCells).add(site.position()))throw invalid();
            }
            if(job.bucketReturn&&!s.property(job.facility).kind.equals("GOVERNMENT"))throw invalid();
            if(job.repairWorker!=null&&(job.complete()&&!job.bucketReturn||!s.civilians.containsKey(job.repairWorker)||!repairCrew.add(job.repairWorker)))throw invalid();
        }
        Set<UUID> materialCarriers=new HashSet<>();
        for(RepairJob job:s.repairs.values())if(job.repairCargo!=null){
            var cargo=job.repairCargo;var source=s.property(cargo.supplier());var destination=s.property(job.facility);
            if(source==null||!source.kind.equals("WORKSHOP")||s.business(source.id)==null
                    ||source.country!=destination.country||source.city!=destination.city
                    ||source.id.equals(destination.id)||!s.civilians.containsKey(cargo.carrier())
                    ||cargo.cursor()>job.cursor&&cargo.cursor()!=job.supportIndex||cargo.cursor()>=job.blocks.size()
                    ||job.paidAhead.contains(cargo.cursor())
                    ||!cargo.item().equals(job.bucketReturn?"minecraft:bucket":job.work==RepairWork.WATER_REFILL?"minecraft:water_bucket":RepairMaterialPolicy.itemFor(job.blocks.get(cargo.cursor()).block()))
                    ||!materialCarriers.add(cargo.carrier())
                    ||job.repairWorker!=null&&!job.repairWorker.equals(cargo.carrier())
                    ||repairCrew.contains(cargo.carrier())&&!cargo.carrier().equals(job.repairWorker))throw invalid();
        }
        Set<UUID> developmentWorkers=new HashSet<>();Set<String> developmentFacilities=new HashSet<>();
        for(var project:s.developments()){var supplier=s.property(project.supplier);var anchor=s.property(project.anchor);
            if(!developmentFacilities.add(project.facility)||supplier==null||!supplier.kind.equals("WORKSHOP")||s.business(supplier.id)==null||anchor==null
                    ||anchor.country!=supplier.country||anchor.city!=supplier.city
                    ||project.cargoReturn&&(project.cargoCount==0||project.repairIndex<0)
                    ||project.cargoCount>project.steps-project.cursor+(project.repairIndex>=0?1:0)||project.cargoItem.isEmpty()!=(project.cargoCount==0)||project.cargoCount>0&&(DevelopmentPolicy.price(project.cargoItem)<=0||project.worker==null)
                    ||project.worker!=null&&(!s.civilians.containsKey(project.worker)||repairCrew.contains(project.worker)||materialCarriers.contains(project.worker)||!developmentWorkers.add(project.worker))
                    ||project.escrow!=(project.commissioned?0:DevelopmentPolicy.commitment(project.steps,project.housing())-project.cursor)
                    ||project.commissioned&&(project.cursor!=project.steps||project.cargoReturn||project.repairIndex>=0||project.worker!=null||project.cargoCount!=0
                    ||s.property(project.facility)==null||(!project.housing()&&s.business(project.facility)==null)))throw invalid();
            if(!project.commissioned&&s.property(project.facility)!=null)throw invalid();
        }
        validateHousing(s,s.development,s.housingDevelopment,s.housing);
        Set<UUID> housingFamilies=new HashSet<>(),housingMembers=new HashSet<>();
        for(var h:s.housingReservations())if(!housingFamilies.add(h.household)||h.members.stream().anyMatch(id->!housingMembers.add(id)))throw invalid();
        int utilityLimit=s.utilityObservationLimit();
        if(s.powerObservations.size()>utilityLimit||s.powerObservations.entrySet().stream().anyMatch(e->!s.validPowerObservationFor(s.property(e.getKey()),e.getValue())))throw invalid();
        if(s.waterObservations.size()>utilityLimit||s.waterObservations.entrySet().stream().anyMatch(e->!s.validWaterObservationFor(s.property(e.getKey()),e.getValue())))throw invalid();
        var utilityIds=new HashSet<>(s.powerObservations.keySet());utilityIds.addAll(s.waterObservations.keySet());
        if(utilityIds.stream().anyMatch(id->s.property(id).kind.equals("HOUSE")&&!s.housingObservation(id))
                ||utilityIds.size()>utilityLimit)throw invalid();
        var utilityGroups=new LinkedHashMap<String,Set<String>>();
        for(String id:utilityIds){
            var p=s.property(id);var district=s.district(id);String group=p.country+":"+p.city;
            if(!s.municipalDistricts.isEmpty()&&(district==null||!id.equals(district.prefix()+p.kind.toLowerCase(java.util.Locale.ROOT)+"/0")))throw invalid();
            if(!utilityGroups.computeIfAbsent(group,ignored->new HashSet<>()).add(p.kind))throw invalid();
        }
        if(s.municipalDistricts.isEmpty()&&utilityGroups.size()>1)throw invalid();
        for(Parcel parcel:s.parcels.values())if(!s.properties.containsKey(parcel.origin)||!s.properties.containsKey(parcel.destination)
                ||parcel.returnFacility!=null&&!s.properties.containsKey(parcel.returnFacility)
                ||parcel.commerceOwned()&&(!s.properties.get(parcel.destination).kind.equals("AUCTION_HOUSE")
                    ||s.properties.get(parcel.origin).country==s.properties.get(parcel.destination).country)
                ||parcel.guildOwned()&&(!s.properties.get(parcel.destination).kind.equals("RESOURCE_DEPOT")
                ||s.properties.get(parcel.origin).country!=s.properties.get(parcel.destination).country))throw invalid();
        for(Parcel parcel:s.parcels.values())if(parcel.municipalOwned()){
            var target=s.property(parcel.destination);var source=s.property(parcel.origin);var stop=s.property(parcel.municipal.stop);
            if(s.municipalDistricts.isEmpty()||!source.kind.equals("WORKSHOP")||!target.kind.equals("WORKSHOP")
                    ||source.country==target.country||target.country!=parcel.municipal.country||s.district(target.id)==null||s.district(source.id)==null
                    ||!s.district(target.id).supplier.equals(target.id)||!s.district(source.id).supplier.equals(source.id)
                    ||s.business(source.id)==null||s.business(target.id)==null||stop==null
                    ||!stop.id.equals(source.id)&&!stop.kind.equals("GARAGE"))throw invalid();
        }
        Set<UUID> hunterViews=new HashSet<>(),hunterTrips=new HashSet<>();
        for(HunterJourney journey:s.hunterJourneys.values()){
            if(journey.view!=null&&!hunterViews.add(journey.view)||journey.trip!=null&&!hunterTrips.add(journey.trip))throw invalid();
        }
    }
    private static MunicipalRoadRecoveryState.Stack roadRecoveryStack(JsonObject row){
        optionalFields(row,Set.of("origin"),"kind","item","count","damage");
        MunicipalRoadRecoveryState.Origin origin=null;
        if(row.has("origin")){
            var p=object(row.get("origin"));fields(p,"x","y","z");
            origin=new MunicipalRoadRecoveryState.Origin(decimal(p,"x"),decimal(p,"y"),decimal(p,"z"));
        }
        return new MunicipalRoadRecoveryState.Stack(enumeration(row,"kind",MunicipalRoadRecoveryState.Kind.class),text(row,"item",128,false),integer(row,"count",1,64),integer(row,"damage",0,249),origin);
    }
    private static MunicipalRoadRecoveryState roadRecovery(JsonObject row){
        optionalFields(row,Set.of("successor","unpaidConduit","unpaidCover"),"deceased","dimension","x","y","z","pending","drops");
        var pending=new ArrayList<MunicipalRoadRecoveryState.Stack>();
        for(var value:array(row,"pending",MunicipalRoadRecoveryState.MAX_STACKS))pending.add(roadRecoveryStack(object(value)));
        var drops=new ArrayList<MunicipalRoadRecoveryState.Drop>();
        for(var value:array(row,"drops",MunicipalRoadRecoveryState.MAX_STACKS)){var drop=object(value);fields(drop,"entity","stack");drops.add(new MunicipalRoadRecoveryState.Drop(uuid(drop,"entity"),roadRecoveryStack(object(drop.get("stack")))));}
        var result=new MunicipalRoadRecoveryState(uuid(row,"deceased"),text(row,"dimension",128,false),decimal(row,"x"),decimal(row,"y"),decimal(row,"z"),pending,drops,optionalUuid(row,"successor"));
        if(row.has("unpaidConduit"))result.unpaidConduit=accessCargo(object(row.get("unpaidConduit")));
        if(row.has("unpaidCover"))result.unpaidCover=accessCargo(object(row.get("unpaidCover")));
        return result;
    }
    private static ConfirmedWorkCargoDeath workCargoDeath(JsonObject row){
        fields(row,"kind","owner","supplier","item","count","cursor","dimension","x","y","z");
        return new ConfirmedWorkCargoDeath(enumeration(row,"kind",WorkCargoKind.class),text(row,"owner",128,false),text(row,"supplier",128,false),
                text(row,"item",128,false),integer(row,"count",1,DevelopmentPolicy.MAX_CARGO),integer(row,"cursor",0,DevelopmentPolicy.MAX_STEPS),
                text(row,"dimension",128,false),decimal(row,"x"),decimal(row,"y"),decimal(row,"z"));
    }
    private static Position position(JsonObject row) { fields(row,"x","y","z"); return new Position(integer(row,"x",-2_000_000,2_000_000),integer(row,"y",-64,4095),integer(row,"z",-2_000_000,2_000_000)); }
    private static void fields(JsonObject row,String... names) { if (!row.keySet().equals(Set.of(names))) throw invalid(); }
    private static void optionalFields(JsonObject row,Set<String> optional,String... names) { Set<String> actual = new HashSet<>(row.keySet()); actual.removeAll(optional); if (!actual.equals(Set.of(names))) throw invalid(); }
    private static JsonObject object(JsonElement value) { if (value == null || !value.isJsonObject()) throw invalid(); return value.getAsJsonObject(); }
    private static JsonArray array(JsonObject row,String name,int limit) { JsonElement value = row.get(name); if (value == null || !value.isJsonArray() || value.getAsJsonArray().size() > limit) throw invalid(); return value.getAsJsonArray(); }
    private static String primitiveString(JsonElement raw) { if (raw == null || !raw.isJsonPrimitive() || !raw.getAsJsonPrimitive().isString()) throw invalid(); return raw.getAsString(); }
    private static String text(JsonObject row,String name,int limit,boolean empty) { String value = primitiveString(row.get(name)); if (empty && value.isEmpty()) return value; return CityLifeState.text(value,limit); }
    private static long number(JsonObject row,String name,long min,long max) {
        JsonElement value = row.get(name); if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) throw invalid();
        try { long result = new BigDecimal(value.getAsString()).longValueExact(); if (result < min || result > max) throw invalid(); return result; }
        catch (ArithmeticException | NumberFormatException ex) { throw invalid(); }
    }
    private static int integer(JsonObject row,String name,int min,int max) { return Math.toIntExact(number(row,name,min,max)); }
    private static boolean flag(JsonObject row,String name) { JsonElement value = row.get(name); if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean()) throw invalid(); return value.getAsBoolean(); }
    private static double decimal(JsonObject row,String name) { JsonElement value = row.get(name); if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) throw invalid(); double n = value.getAsDouble(); if (!Double.isFinite(n)) throw invalid(); return n; }
    private static UUID uuid(JsonElement value) { String text = primitiveString(value); UUID id = UUID.fromString(text); if (!id.toString().equals(text)) throw invalid(); return id; }
    private static UUID uuid(JsonObject row,String name) { return uuid(row.get(name)); }
    private static UUID optionalUuid(JsonObject row,String name) { return row.has(name) ? uuid(row,name) : null; }
    private static <E extends Enum<E>> E enumeration(JsonObject row,String name,Class<E> type) { return Enum.valueOf(type,primitiveString(row.get(name))); }
    private static <K,V> void put(Map<K,V> values,K key,V value) { if (values.putIfAbsent(key,value) != null) throw invalid(); }
    private static IllegalArgumentException invalid() { return new IllegalArgumentException("Invalid or inconsistent civilian save"); }
}
