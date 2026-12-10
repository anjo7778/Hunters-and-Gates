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
    public static final int MAX_BYTES = 32 * 1024 * 1024;
    private static final Gson JSON = new GsonBuilder().disableHtmlEscaping().create();
    private CityLifeCodec() {}

    public static String encode(CityLifeState s) {
        JsonObject root = new JsonObject(); root.addProperty("schema", 1);
        root.addProperty("infrastructure", s.infrastructureFingerprint);
        root.addProperty("initialCapital", s.initialCapital); root.addProperty("externalInflow", s.externalInflow);
        root.addProperty("externalOutflow", s.externalOutflow); root.addProperty("facilityCursor", s.facilityCursor);
        root.addProperty("personCursor", s.personCursor); root.addProperty("incidentCursor", s.incidentCursor); root.addProperty("density", s.density);
        root.addProperty("businessCursor",s.businessCursor);
        if(s.developmentCursor!=0)root.addProperty("developmentCursor",s.developmentCursor);
        if(s.cityGrowthCursor!=0)root.addProperty("cityGrowthCursor",s.cityGrowthCursor);
        root.addProperty("parcelCursor",s.parcelCursor);
        root.addProperty("hunterCursor",s.hunterCursor);
        root.add("properties", JSON.toJsonTree(s.properties.values())); root.add("civilians", JSON.toJsonTree(s.civilians.values()));
        root.add("households", JSON.toJsonTree(s.households.values())); root.add("businesses", JSON.toJsonTree(s.businesses.values()));
        // Unused finite-goods support must preserve the legacy serialized
        // shape. Older strict readers reject unknown business fields; only an
        // actual receipt needs to make this one-way extension visible.
        for(JsonElement raw:root.getAsJsonArray("businesses")){
            JsonObject business=raw.getAsJsonObject();
            if(business.getAsJsonObject("finiteGoodsIntakes").size()==0)business.remove("finiteGoodsIntakes");
        }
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
        for(var repair:repairs){var row=repair.getAsJsonObject();if(row.get("repairEscrow").getAsLong()==0)row.remove("repairEscrow");}
        root.add("repairs",repairs);
        if(!s.constructionWorks.isEmpty())root.add("constructionWorks",JSON.toJsonTree(s.constructionWorks.values()));
        if(s.development!=null)root.add("development",JSON.toJsonTree(s.development));
        if(s.housingDevelopment!=null)root.add("housingDevelopment",JSON.toJsonTree(s.housingDevelopment));
        if(!s.additionalDevelopments.isEmpty())root.add("additionalDevelopments",JSON.toJsonTree(s.additionalDevelopments.values()));
        if(s.housing!=null)root.add("housing",housingJson(s.housing));
        if(!s.additionalHousing.isEmpty()){
            var reservations=new JsonArray();s.additionalHousing.values().forEach(h->reservations.add(housingJson(h)));
            root.add("additionalHousing",reservations);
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
        if(s.naturalDeposits.size()>0){
            var deposits=new JsonObject();deposits.addProperty("schema",1);var chunks=new JsonArray();
            for(var entry:s.naturalDeposits.chunks()){
                var row=new JsonObject();row.addProperty("x",entry.x());row.addProperty("z",entry.z());
                row.addProperty("census",entry.census());row.addProperty("cells",entry.cells());row.addProperty("retired",entry.retired());
                chunks.add(row);
            }
            deposits.add("chunks",chunks);root.add("naturalDeposits",deposits);
        }
        if(!s.additionalMunicipalOre.isEmpty()){
            var sources=new JsonArray();s.additionalMunicipalOre.forEach((source,mask)->{
                var ore=new JsonObject();ore.addProperty("source",source);ore.addProperty("mask",mask);sources.add(ore);
            });root.add("additionalMunicipalOre",sources);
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
        optionalFields(root,Set.of("naturalDeposits","powerObservations","waterObservations","municipalOre","additionalMunicipalOre","development","housingDevelopment","housing","additionalDevelopments","additionalHousing","developmentCursor","constructionWorks","cityGrowthCursor"), "schema", "infrastructure", "initialCapital", "externalInflow", "externalOutflow", "facilityCursor", "personCursor", "incidentCursor", "businessCursor", "parcelCursor", "hunterCursor", "density", "properties", "civilians", "households", "businesses", "publicFunds", "incidents", "reports", "trainingSessions", "recovery", "repairs", "parcels", "hunterJourneys");
        if (number(root, "schema", 1, 1) != 1) throw new IllegalArgumentException("Unsupported civilian schema");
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
        s.developmentCursor=root.has("developmentCursor")?integer(root,"developmentCursor",0,CityLifeState.MAX_DEVELOPMENTS):0;
        s.cityGrowthCursor=root.has("cityGrowthCursor")?integer(root,"cityGrowthCursor",0,CityLifeState.MAX_DEVELOPMENT_SITES-1):0;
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
            optionalFields(row,Set.of("trip","position","workCargoDeath","lastWageCycle"),"id","household","name","home","country","city","adultAge","job","workplace","location","destination","gold","lastPaidCycle","lastNeedsCycle","lastRoutineSlot","nextTravelTick","routine","health","recoveryUntil");
            Civilian c = new Civilian(uuid(row,"id"),uuid(row,"household"),text(row,"name",80,false),text(row,"home",128,false),
                    integer(row,"country",0,31),integer(row,"city",0,8),integer(row,"adultAge",18,100),enumeration(row,"job",Job.class),number(row,"gold",0,CityLifeState.MAX_MONEY));
            c.workplace = text(row,"workplace",128,true); c.location = text(row,"location",128,false); c.destination = text(row,"destination",128,true);
            c.lastPaidCycle = number(row,"lastPaidCycle",-1,Long.MAX_VALUE); c.lastNeedsCycle = number(row,"lastNeedsCycle",-1,Long.MAX_VALUE);
            c.lastWageCycle=row.has("lastWageCycle")?number(row,"lastWageCycle",0,Long.MAX_VALUE):null;
            if(c.lastWageCycle!=null&&c.lastWageCycle>c.lastPaidCycle)throw invalid();
            c.lastRoutineSlot = number(row,"lastRoutineSlot",-1,Long.MAX_VALUE); c.routine = enumeration(row,"routine",Routine.class);
            c.nextTravelTick=number(row,"nextTravelTick",0,Long.MAX_VALUE);
            c.health = integer(row,"health",0,20); c.recoveryUntil = number(row,"recoveryUntil",-1,Long.MAX_VALUE);
            c.trip = optionalUuid(row,"trip"); c.position = row.has("position") ? position(object(row.get("position"))) : null;
            c.workCargoDeath=row.has("workCargoDeath")?workCargoDeath(object(row.get("workCargoDeath"))):null;
            put(s.civilians,c.id,c);
        }
        for (JsonElement raw : array(root,"businesses",CityLifeState.MAX_BUSINESSES)) {
            JsonObject row = object(raw); optionalFields(row,Set.of("lastFoodIntake","finiteFoodSupplier","finiteGoodsIntakes"),"facility","country","job","cash","employees","stock","lastRestockCycle","totalSales","totalWages");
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
            if(row.has("finiteGoodsIntakes")){
                JsonObject receipts=object(row.get("finiteGoodsIntakes"));
                if(receipts.size()>Good.values().length)throw invalid();
                for(String key:receipts.keySet()){
                    Good good=Good.valueOf(key);
                    JsonObject receipt=object(receipts.get(key));
                    fields(receipt,"version","sequence","supplier","destination","good","commodity","quantity","payment");
                    JsonObject supplier=object(receipt.get("supplier"));fields(supplier,"version","owner","source");
                    var source=new FiniteGoodsSupplier(integer(supplier,"version",1,CityLifeState.FINITE_GOODS_VERSION),
                            enumeration(supplier,"owner",FiniteGoodsOwner.class),text(supplier,"source",128,false));
                    var intake=new FiniteGoodsIntakeReceipt(integer(receipt,"version",1,CityLifeState.FINITE_GOODS_VERSION),
                            number(receipt,"sequence",1,Long.MAX_VALUE),source,text(receipt,"destination",128,false),
                            enumeration(receipt,"good",Good.class),text(receipt,"commodity",160,false),
                            integer(receipt,"quantity",1,8),number(receipt,"payment",1,CityLifeState.MAX_MONEY));
                    if(good!=intake.good())throw invalid();
                    b.finiteGoodsIntakes.put(good,intake);
                }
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
            JsonObject row=object(raw);optionalFields(row,Set.of("repairWorker","repairCargo","work","supportIndex","paidAhead","bucketReturn","funding","roadTarget","repairEscrow","repairPayment"),"id","facility","blocks","observedCycle","cursor","restored");
            java.util.ArrayList<RepairBlock> blocks=new java.util.ArrayList<>();
            for(JsonElement value:array(row,"blocks",128)){
                JsonObject block=object(value);fields(block,"position","block","properties");JsonObject properties=object(block.get("properties"));
                if(properties.size()>16)throw invalid();Map<String,String> states=new java.util.TreeMap<>();properties.entrySet().forEach(e->states.put(e.getKey(),primitiveString(e.getValue())));
                blocks.add(new RepairBlock(position(object(block.get("position"))),text(block,"block",128,false),states));
            }
            RepairJob job=new RepairJob(uuid(row,"id"),text(row,"facility",128,false),blocks,number(row,"observedCycle",0,Long.MAX_VALUE),row.has("work")?enumeration(row,"work",RepairWork.class):RepairWork.RESTORE_BLOCK);
            job.cursor=integer(row,"cursor",0,blocks.size());job.restored=integer(row,"restored",0,job.cursor);job.repairWorker=optionalUuid(row,"repairWorker");
            job.bucketReturn=row.has("bucketReturn")&&flag(row,"bucketReturn");
            job.repairEscrow=row.has("repairEscrow")?number(row,"repairEscrow",0,CityLifeState.MAX_MONEY):0;
            if(row.has("funding")){
                var funding=object(row.get("funding"));fields(funding,"owner","propertyVersion");
                var owner=object(funding.get("owner"));fields(owner,"kind","id");
                job.funding=new RepairFunding(new Owner(enumeration(owner,"kind",OwnerKind.class),uuid(owner,"id")),number(funding,"propertyVersion",0,Long.MAX_VALUE));
            }
            if(row.has("roadTarget")){
                var road=object(row.get("roadTarget"));fields(road,"fingerprint","palette","country","city");
                job.roadTarget=new RoadRepairTarget(text(road,"fingerprint",64,false),text(road,"palette",128,false),integer(road,"country",0,31),integer(road,"city",0,8));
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
            if(row.has("repairPayment")){
                var payment=object(row.get("repairPayment"));fields(payment,"supplier","carrier","item","cursor");
                job.repairPayment=new RepairCargo(text(payment,"supplier",128,false),uuid(payment,"carrier"),
                        text(payment,"item",128,false),integer(payment,"cursor",0,blocks.size()-1));
            }
            put(s.repairs,job.id,job);
        }
        int parcelBytes=0;
        for(JsonElement raw:array(root,"parcels",512)){
            JsonObject row=object(raw);optionalFields(row,Set.of("recovery","returnFacility","guildCrystalRank","municipalDonation","municipalPublicSupply","municipalRegionalLeather"),"id","sender","recipient","origin","destination","openedCycle","trip","item","status","completedCycle");
            String item=primitiveString(row.get("item"));if(item.length()>65_536)throw invalid();parcelBytes=Math.addExact(parcelBytes,item.getBytes(StandardCharsets.UTF_8).length);
            if(parcelBytes>8*1024*1024)throw invalid();
            Parcel parcel=new Parcel(uuid(row,"id"),uuid(row,"sender"),uuid(row,"recipient"),text(row,"origin",128,false),text(row,"destination",128,false),item.isEmpty()?"{}":item,number(row,"openedCycle",0,Long.MAX_VALUE));
            parcel.item=item;parcel.trip=uuid(row,"trip");parcel.status=enumeration(row,"status",ParcelStatus.class);parcel.completedCycle=number(row,"completedCycle",-1,Long.MAX_VALUE);
            if(row.has("recovery")){
                var recovery=object(row.get("recovery"));fields(recovery,"vehicle","incident","generation");
                parcel.recovery=new ParcelRecovery(uuid(recovery,"vehicle"),uuid(recovery,"incident"),number(recovery,"generation",1,Long.MAX_VALUE));
            }
            parcel.returnFacility=row.has("returnFacility")?text(row,"returnFacility",128,false):null;
            if(row.has("guildCrystalRank")){
                parcel.guildCrystalRank=integer(row,"guildCrystalRank",1,9);
                if(!parcel.sender.equals(parcel.recipient))throw invalid();
            }
            if(row.has("municipalDonation")){
                var donation=row.get("municipalDonation");
                if(!donation.isJsonPrimitive()||!donation.getAsJsonPrimitive().isBoolean()||!donation.getAsBoolean()
                        ||parcel.guildOwned()||!parcel.sender.equals(parcel.recipient))throw invalid();
                parcel.municipalDonation=true;
            }
            if(row.has("municipalPublicSupply")){
                var supply=row.get("municipalPublicSupply");
                if(!supply.isJsonPrimitive()||!supply.getAsJsonPrimitive().isBoolean()||!supply.getAsBoolean()
                        ||parcel.guildOwned()||parcel.municipalDonation()||!parcel.sender.equals(parcel.recipient))throw invalid();
                parcel.municipalPublicSupply=true;
            }
            if(row.has("municipalRegionalLeather")){
                var leather=row.get("municipalRegionalLeather");
                if(!leather.isJsonPrimitive()||!leather.getAsJsonPrimitive().isBoolean()||!leather.getAsBoolean()
                        ||!parcel.municipalPublicSupply()||parcel.guildOwned()||parcel.municipalDonation())throw invalid();
                parcel.municipalRegionalLeather=true;
            }
            if(parcel.item.isEmpty()!=(parcel.status==ParcelStatus.CLAIMED)||parcel.completedCycle==-1!=(parcel.status==ParcelStatus.IN_TRANSIT)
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
        if(root.has("powerObservations"))for(JsonElement raw:array(root,"powerObservations",CityLifeState.MAX_UTILITY_OBSERVATIONS)){
            JsonObject row=object(raw);fields(row,"facility","mask");
            String id=text(row,"facility",128,false);int mask=integer(row,"mask",0,7);
            if(!CityLifeState.validPowerObservation(s.property(id),mask))throw invalid();
            put(s.powerObservations,id,mask);
        }
        if(root.has("waterObservations"))for(JsonElement raw:array(root,"waterObservations",CityLifeState.MAX_UTILITY_OBSERVATIONS)){
            JsonObject row=object(raw);fields(row,"facility","value");
            String id=text(row,"facility",128,false);int value=integer(row,"value",0,6);
            if(!CityLifeState.validWaterObservation(s.property(id),value))throw invalid();
            put(s.waterObservations,id,value);
        }
        if(root.has("naturalDeposits")){
            var deposits=object(root.get("naturalDeposits"));fields(deposits,"schema","chunks");
            if(number(deposits,"schema",1,1)!=1||s.infrastructureFingerprint.isEmpty())throw invalid();
            var chunks=array(deposits,"chunks",MunicipalNaturalDepositLedger.MAX_CHUNKS);
            if(chunks.size()==0)throw invalid();
            for(var raw:chunks){
                var row=object(raw);fields(row,"x","z","census","cells","retired");
                s.naturalDeposits.restore(new MunicipalNaturalDepositLedger.Chunk(
                        integer(row,"x",-MunicipalNaturalDepositLedger.MAX_CHUNK_COORDINATE,MunicipalNaturalDepositLedger.MAX_CHUNK_COORDINATE),
                        integer(row,"z",-MunicipalNaturalDepositLedger.MAX_CHUNK_COORDINATE,MunicipalNaturalDepositLedger.MAX_CHUNK_COORDINATE),
                        text(row,"census",64,false),integer(row,"cells",1,MunicipalNaturalDepositLedger.MAX_CELLS),
                        number(row,"retired",1,(1L<<MunicipalNaturalDepositLedger.MAX_CELLS)-1)));
            }
        }
        if(root.has("municipalOre")){
            var ore=object(root.get("municipalOre"));fields(ore,"source","mask");
            s.municipalOreSource=text(ore,"source",128,false);
            s.municipalOreMask=number(ore,"mask",1,MunicipalOrePolicy.MASK);
        }
        if(root.has("additionalMunicipalOre"))for(var raw:array(root,"additionalMunicipalOre",CityLifeState.MAX_DEVELOPMENT_SITES-1)){
            var ore=object(raw);fields(ore,"source","mask");
            put(s.additionalMunicipalOre,text(ore,"source",128,false),number(ore,"mask",1,MunicipalOrePolicy.MASK));
        }
        if(root.has("development"))s.development=development(object(root.get("development")),false);
        if(root.has("housingDevelopment"))s.housingDevelopment=development(object(root.get("housingDevelopment")),true);
        if(root.has("additionalDevelopments"))for(var raw:array(root,"additionalDevelopments",CityLifeState.MAX_DEVELOPMENTS)){
            var row=object(raw);var project=development(row,row.has("demandHousehold"));
            put(s.additionalDevelopments,project.facility,project);
        }
        if(root.has("housing"))s.housing=housing(object(root.get("housing")));
        if(root.has("additionalHousing"))for(var raw:array(root,"additionalHousing",CityLifeState.MAX_HOUSING_RESERVATIONS)){
            var h=housing(object(raw));put(s.additionalHousing,h.facility,h);
        }
        if(root.has("constructionWorks"))for(var raw:array(root,"constructionWorks",CityLifeState.MAX_DEVELOPMENT_SITES)){
            var row=object(raw);optionalFields(row,Set.of("worker","repairJob"),"supplier","waterOwned","target","product","openedCycle","workIndex","phase");
            var work=new ConstructionWork(text(row,"supplier",128,false));
            work.waterOwned=flag(row,"waterOwned");work.target=text(row,"target",128,true);work.product=text(row,"product",128,true);
            work.openedCycle=number(row,"openedCycle",-1,Long.MAX_VALUE);work.workIndex=integer(row,"workIndex",-1,DevelopmentPolicy.MAX_STEPS-1);
            work.worker=optionalUuid(row,"worker");work.repairJob=optionalUuid(row,"repairJob");work.phase=enumeration(row,"phase",ConstructionWork.Phase.class);
            put(s.constructionWorks,work.supplier,work);
        }
        validate(s); return s;
    }
    private static JsonObject housingJson(HousingReservation h){
        var row=JSON.toJsonTree(h).getAsJsonObject();var contributions=new JsonArray();
        h.contributions.forEach((member,amount)->{var entry=new JsonObject();entry.addProperty("member",member.toString());entry.addProperty("amount",amount);contributions.add(entry);});
        row.add("contributions",contributions);return row;
    }
    private static HousingReservation housing(JsonObject row){
            optionalFields(row,Set.of("reservationFingerprint"),"household","origin","facility","originVersion","openedCycle","price","members","contributions","purchased","occupied","deedVersion","occupancyCycle");
            var members=new ArrayList<UUID>();for(var member:array(row,"members",4))members.add(UUID.fromString(member.getAsString()));
            var contributions=new LinkedHashMap<UUID,Long>();for(var raw:array(row,"contributions",4)){
                var entry=object(raw);fields(entry,"member","amount");put(contributions,uuid(entry,"member"),number(entry,"amount",1,CityLifeState.price("HOUSE")));
            }
            var h=new HousingReservation(uuid(row,"household"),text(row,"origin",128,false),text(row,"facility",128,false),
                    number(row,"originVersion",0,Long.MAX_VALUE),number(row,"openedCycle",0,Long.MAX_VALUE),members,contributions,row.has("reservationFingerprint")?text(row,"reservationFingerprint",64,false):null);
            if(number(row,"price",h.price,h.price)!=h.price)throw invalid();
            h.purchased=flag(row,"purchased");h.occupied=flag(row,"occupied");h.deedVersion=number(row,"deedVersion",-1,Long.MAX_VALUE);h.occupancyCycle=number(row,"occupancyCycle",-1,Long.MAX_VALUE);return h;
    }
    private static DevelopmentProject development(JsonObject row,boolean housing){
        optionalFields(row,Set.of("worker","repairIndex","cargoReturn","demandHousehold","reservationFingerprint"),"facility","supplier","anchor","observedSales","openedCycle","steps","cursor","cargoCount","escrow","lastBuildTick","cargoItem","commissioned");
        var household=optionalUuid(row,"demandHousehold");if(housing!=(household!=null))throw invalid();
        var project=new DevelopmentProject(text(row,"facility",128,false),text(row,"supplier",128,false),text(row,"anchor",128,false),
                number(row,"observedSales",housing?0:DevelopmentPolicy.SALES_THRESHOLD,housing?0:CityLifeState.MAX_MONEY),
                number(row,"openedCycle",0,Long.MAX_VALUE),integer(row,"steps",1,DevelopmentPolicy.MAX_STEPS),household,row.has("reservationFingerprint")?text(row,"reservationFingerprint",64,false):null);
        project.cursor=integer(row,"cursor",0,project.steps);project.repairIndex=row.has("repairIndex")?integer(row,"repairIndex",-1,Math.max(-1,project.cursor-1)):-1;project.cargoCount=integer(row,"cargoCount",0,DevelopmentPolicy.MAX_CARGO);
        project.escrow=number(row,"escrow",0,DevelopmentPolicy.commitment(project.steps,housing));project.lastBuildTick=number(row,"lastBuildTick",-1,Long.MAX_VALUE);
        project.cargoItem=text(row,"cargoItem",128,true);project.worker=optionalUuid(row,"worker");project.commissioned=flag(row,"commissioned");project.cargoReturn=row.has("cargoReturn")&&flag(row,"cargoReturn");return project;
    }
    static void validate(CityLifeState s) {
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
        Map<FiniteGoodsSupplier,Set<Long>> latestGoodsShipments=new java.util.HashMap<>();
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
            for(var entry:b.finiteGoodsIntakes.entrySet()){
                var receipt=entry.getValue();
                if(s.infrastructureFingerprint.isEmpty()||entry.getKey()!=receipt.good()
                        ||!receipt.destination().equals(b.facility)||!receipt.good().admitted(facility.kind)
                        ||!latestGoodsShipments.computeIfAbsent(receipt.supplier(),ignored->new HashSet<>()).add(receipt.sequence())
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
            if(s.municipalOreMask!=0||!s.additionalMunicipalOre.isEmpty())throw invalid();
        }else{
            var source=s.property(s.municipalOreSource);
            if(source==null||!source.kind.equals("WORKSHOP")||s.business(source.id)==null
                    ||s.municipalOreMask==0||!MunicipalOrePolicy.validMask(s.municipalOreMask))throw invalid();
        }
        if(s.additionalMunicipalOre.size()>=CityLifeState.MAX_DEVELOPMENT_SITES)throw invalid();
        var oreSources=new LinkedHashMap<String,Long>();
        if(!s.municipalOreSource.isEmpty())oreSources.put(s.municipalOreSource,s.municipalOreMask);
        for(var entry:s.additionalMunicipalOre.entrySet())put(oreSources,entry.getKey(),entry.getValue());
        var oreSites=new HashSet<String>();
        for(var entry:oreSources.entrySet()){
            var source=s.property(entry.getKey());
            if(source==null||!source.kind.equals("WORKSHOP")||s.business(source.id)==null||entry.getValue()==0
                    ||!MunicipalOrePolicy.validMask(entry.getValue())||!oreSites.add(source.country+":"+source.city))throw invalid();
        }
        Set<UUID> repairCrew=new HashSet<>();
        for(RepairJob job:s.repairs.values()){
            var property=s.property(job.facility);
            if(property==null||job.repairEscrow<0||job.repairEscrow>CityLifeState.MAX_MONEY
                    ||job.repairEscrow>0&&job.funding==null&&job.roadTarget==null
                    ||job.funding!=null&&job.roadTarget!=null)throw invalid();
            if(job.funding!=null&&(job.work!=RepairWork.RESTORE_BLOCK||job.funding.propertyVersion()>property.version
                    ||s.development(job.facility)==null||!s.development(job.facility).commissioned
                    ||job.funding.owner().kind()==OwnerKind.PLAYER&&job.repairEscrow>0
                    ||job.funding.owner().kind()==OwnerKind.CIVILIAN&&!s.civilians.containsKey(job.funding.owner().id())
                    ||job.funding.owner().kind()==OwnerKind.PUBLIC&&!job.funding.owner().equals(Owner.publicOwner(property.country))))throw invalid();
            if(job.roadTarget!=null&&(!property.kind.equals("WORKSHOP")||s.business(property.id)==null
                    ||job.roadTarget.country()!=property.country||job.roadTarget.city()!=property.city
                    ||job.work!=RepairWork.RESTORE_BLOCK||job.bucketReturn||job.supportState()))throw invalid();
            if(job.repairPayment!=null&&(job.repairEscrow==0||job.repairCargo!=null))throw invalid();
            if(job.repairEscrow>0){
                var payment=job.repairPayment!=null?job.repairPayment:job.repairCargo;
                var supplier=payment==null?null:s.property(payment.supplier());
                if(payment==null||supplier==null||!supplier.kind.equals("WORKSHOP")||s.business(supplier.id)==null
                        ||supplier.country!=property.country||supplier.city!=property.city
                        ||!supplier.id.equals("f/"+supplier.country+"/"+supplier.city+"/workshop/0")
                        ||!s.civilians.containsKey(payment.carrier())||payment.cursor()!=job.workIndex()
                        ||!payment.item().equals(CityPropertyRepairFunding.itemFor(job,job.blocks.get(payment.cursor()).block()))
                        ||CityPropertyRepairFunding.invoice(payment.item())<=0
                        ||job.repairEscrow!=CityPropertyRepairFunding.invoice(payment.item())
                        ||job.work!=RepairWork.RESTORE_BLOCK||job.bucketReturn)throw invalid();
            }
            if(job.bucketReturn&&!s.property(job.facility).kind.equals("GOVERNMENT"))throw invalid();
            if(job.repairWorker!=null&&(job.complete()&&!job.bucketReturn||!s.civilians.containsKey(job.repairWorker)||!repairCrew.add(job.repairWorker)))throw invalid();
        }
        Set<UUID> materialCarriers=new HashSet<>();
        for(RepairJob job:s.repairs.values())if(job.repairCargo!=null){
            var cargo=job.repairCargo;var source=s.property(cargo.supplier());var destination=s.property(job.facility);
            boolean storage=job.funding==null&&job.roadTarget==null&&RepairMaterialPolicy.reserveCargoItem(cargo.item());
            if(source==null||(storage?!RepairMaterialPolicy.reserveDonorKind(source.kind)||!destination.kind.equals("WORKSHOP")
                    ||job.work!=RepairWork.RESTORE_BLOCK||job.blocks.size()!=1||cargo.cursor()!=0
                    ||!job.blocks.getFirst().block().equals("minecraft:barrel")||job.bucketReturn||job.supportState()
                    ||RepairMaterialPolicy.timberReserveItem(cargo.item())&&source.kind.equals("SUPERMARKET")
                    :!source.kind.equals("WORKSHOP")||s.business(source.id)==null)
                    ||source.country!=destination.country||source.city!=destination.city
                    ||source.id.equals(destination.id)&&job.roadTarget==null||!s.civilians.containsKey(cargo.carrier())
                    ||cargo.cursor()>job.cursor&&cargo.cursor()!=job.supportIndex||cargo.cursor()>=job.blocks.size()
                    ||job.paidAhead.contains(cargo.cursor())
                    ||!storage&&!cargo.item().equals(job.bucketReturn?"minecraft:bucket":job.work==RepairWork.WATER_REFILL?"minecraft:water_bucket":CityPropertyRepairFunding.itemFor(job,job.blocks.get(cargo.cursor()).block()))
                    ||!materialCarriers.add(cargo.carrier())
                    ||job.repairWorker!=null&&!job.repairWorker.equals(cargo.carrier())
                    ||repairCrew.contains(cargo.carrier())&&!cargo.carrier().equals(job.repairWorker))throw invalid();
        }
        if(s.cityGrowthCursor<0||s.cityGrowthCursor>=CityLifeState.MAX_DEVELOPMENT_SITES
                ||s.developmentCursor<0||s.developmentCursor>CityLifeState.MAX_DEVELOPMENTS
                ||s.developments().size()>CityLifeState.MAX_DEVELOPMENTS
                ||s.housingReservations().size()>CityLifeState.MAX_HOUSING_RESERVATIONS
                ||s.development!=null&&s.development.housing()||s.housingDevelopment!=null&&!s.housingDevelopment.housing()
                ||s.additionalDevelopments.values().stream().anyMatch(p->p.housing()?s.housingDevelopment==null:s.development==null)
                ||!s.additionalHousing.isEmpty()&&s.housing==null)throw invalid();
        Set<UUID> developmentWorkers=new HashSet<>();Set<String> developmentFacilities=new HashSet<>();
        Map<String,Integer> growthCounts=new LinkedHashMap<>();
        for(var project:s.developments()){var supplier=s.property(project.supplier);var anchor=s.property(project.anchor);
            if(!developmentFacilities.add(project.facility)||supplier==null||!supplier.kind.equals("WORKSHOP")||s.business(supplier.id)==null||anchor==null
                    ||anchor.country!=supplier.country||anchor.city!=supplier.city
                    ||!DevelopmentSiteIdentity.matches(project.facility,project.housing(),supplier.country,supplier.city)
                    ||!DevelopmentSiteIdentity.reservation(project.facility,project.reservationFingerprint)
                    ||project.reservationFingerprint!=null&&!supplier.id.equals("f/"+supplier.country+"/"+supplier.city+"/workshop/0")
                    ||project.cargoReturn&&(project.cargoCount==0||project.repairIndex<0)
                    ||project.cargoCount>project.steps-project.cursor+(project.repairIndex>=0?1:0)||project.cargoItem.isEmpty()!=(project.cargoCount==0)||project.cargoCount>0&&(DevelopmentPolicy.price(project.cargoItem)<=0||project.worker==null)
                    ||project.worker!=null&&(!s.civilians.containsKey(project.worker)||repairCrew.contains(project.worker)||materialCarriers.contains(project.worker)||!developmentWorkers.add(project.worker))
                    ||project.escrow!=(project.commissioned?0:DevelopmentPolicy.commitment(project.steps,project.housing())-project.cursor)
                    ||project.commissioned&&(project.cursor!=project.steps||project.cargoReturn||project.repairIndex>=0||project.worker!=null||project.cargoCount!=0
                    ||s.property(project.facility)==null||(!project.housing()&&s.business(project.facility)==null)
                    ||!s.property(project.facility).kind.equals(project.housing()?"HOUSE":"SHOP")
                    ||s.property(project.facility).country!=supplier.country||s.property(project.facility).city!=supplier.city))throw invalid();
            if(project.reservationFingerprint!=null&&growthCounts.merge(supplier.country+":"+supplier.city,1,Integer::sum)>DevelopmentSiteIdentity.ADDITIONAL_LOTS_PER_SITE)throw invalid();
            if(!project.commissioned&&s.property(project.facility)!=null)throw invalid();
            if(project.housing()){
                var reservation=s.housing(project.facility);
                if(reservation==null||!s.commissionedDevelopment(supplier.country,supplier.city)
                        ||!project.demandHousehold.equals(reservation.household)||!java.util.Objects.equals(project.reservationFingerprint,reservation.reservationFingerprint)||project.commissioned!=reservation.purchased)throw invalid();
            }
        }
        var housingFacilities=new HashSet<String>();var housingHouseholds=new HashSet<UUID>();var housingMembers=new HashSet<UUID>();
        for(var h:s.housingReservations()){
            var family=s.households.get(h.household);var origin=s.property(h.origin);var destination=s.property(h.facility);var project=s.development(h.facility);
            if(!housingFacilities.add(h.facility)||!housingHouseholds.add(h.household)||h.members.stream().anyMatch(id->!housingMembers.add(id))
                    ||family==null||origin==null||!origin.kind.equals("APARTMENT")||h.originVersion>origin.version
                    ||!s.commissionedDevelopment(origin.country,origin.city)||!DevelopmentSiteIdentity.matches(h.facility,true,origin.country,origin.city)
                    ||!DevelopmentSiteIdentity.reservation(h.facility,h.reservationFingerprint)
                    ||project!=null&&(!project.housing()||s.property(project.supplier).country!=origin.country||s.property(project.supplier).city!=origin.city)
                    ||!family.members().equals(h.members)||!family.home().equals(h.occupied?h.facility:h.origin)
                    ||h.occupied&&!h.purchased||h.occupied!=(h.occupancyCycle>=0)||h.occupancyCycle>=0&&h.occupancyCycle<h.openedCycle
                    ||h.purchased!=(h.deedVersion>=1)||!h.purchased&&h.deedVersion!=-1
                    ||h.purchased&&(project==null||!project.commissioned||destination==null||!destination.kind.equals("HOUSE")
                        ||destination.country!=origin.country||destination.city!=origin.city||destination.version<h.deedVersion)
                    ||!h.purchased&&destination!=null)throw invalid();
        }
        if(s.powerObservations.entrySet().stream().anyMatch(e->!CityLifeState.validPowerObservation(s.property(e.getKey()),e.getValue()))
                ||s.waterObservations.entrySet().stream().anyMatch(e->!CityLifeState.validWaterObservation(s.property(e.getKey()),e.getValue())))throw invalid();
        var utilityIds=new HashSet<>(s.powerObservations.keySet());utilityIds.addAll(s.waterObservations.keySet());
        if(utilityIds.size()>CityLifeState.MAX_UTILITY_OBSERVATIONS)throw invalid();
        var utilityKinds=new LinkedHashMap<String,Set<String>>();
        for(String id:utilityIds){
            var p=s.property(id);var kinds=utilityKinds.computeIfAbsent(p.country+":"+p.city,key->new HashSet<>());
            if(!kinds.add(s.utilityObservationKind(p))||p.kind.equals("HOUSE")&&!s.housingObservation(id)
                    ||kinds.size()>s.utilityObservationLimit(p.country,p.city))throw invalid();
        }
        if(utilityKinds.size()>CityLifeState.MAX_DEVELOPMENT_SITES)throw invalid();
        if(s.constructionWorks.size()>CityLifeState.MAX_DEVELOPMENT_SITES)throw invalid();
        for(var work:s.constructionWorks.values()){
            var supplier=s.property(work.supplier);
            if(supplier==null||!supplier.kind.equals("WORKSHOP")||s.business(supplier.id)==null
                    ||!supplier.id.equals("f/"+supplier.country+"/"+supplier.city+"/workshop/0"))throw invalid();
            if(work.phase==ConstructionWork.Phase.IDLE){
                if(!work.target.isEmpty()||!work.product.isEmpty()||work.openedCycle!=-1||work.workIndex!=-1||work.worker!=null||work.repairJob!=null)throw invalid();
            }else{
                if(work.workIndex<0||!work.waterOwned||work.worker==null||!s.civilians.containsKey(work.worker)
                        ||s.civilian(work.worker).country!=supplier.country||s.civilian(work.worker).city!=supplier.city
                        ||!Set.of("minecraft:white_concrete","minecraft:gray_concrete","minecraft:yellow_concrete").contains(work.product))throw invalid();
                if(work.repairJob==null){
                    var project=s.development(work.target);
                    if(project==null||!project.supplier.equals(work.supplier)||project.openedCycle!=work.openedCycle||work.workIndex>=project.steps)throw invalid();
                }else{
                    var job=s.repairs.get(work.repairJob);var property=job==null?null:s.property(job.facility);
                    if(job==null||property==null||!job.facility.equals(work.target)||job.observedCycle!=work.openedCycle
                            ||job.work!=RepairWork.RESTORE_BLOCK||work.workIndex>=job.blocks.size()
                            ||property.country!=supplier.country||property.city!=supplier.city
                            ||!work.product.equals(CityPropertyRepairFunding.itemFor(job,job.blocks.get(work.workIndex).block())))throw invalid();
                }
            }
        }
        for(Parcel parcel:s.parcels.values())if(!s.properties.containsKey(parcel.origin)||!s.properties.containsKey(parcel.destination)
                ||parcel.returnFacility!=null&&!s.properties.containsKey(parcel.returnFacility)
                ||parcel.guildOwned()&&(!s.properties.get(parcel.destination).kind.equals("RESOURCE_DEPOT")
                ||s.properties.get(parcel.origin).country!=s.properties.get(parcel.destination).country)
                ||parcel.municipalDonation()&&(!s.properties.get(parcel.destination).kind.equals("WORKSHOP")
                ||s.properties.get(parcel.origin).country!=s.properties.get(parcel.destination).country)
                ||parcel.municipalPublicSupply()&&(!RepairMaterialPolicy.reserveDonorKind(s.property(parcel.origin).kind)
                ||!(parcel.municipalRegionalLeather()?s.property(parcel.destination).kind.equals("GOVERNMENT"):
                        s.property(parcel.destination).kind.equals("WORKSHOP"))
                ||s.property(parcel.origin).country!=s.property(parcel.destination).country
                ||!parcel.municipalRegionalLeather()&&s.property(parcel.origin).city!=s.property(parcel.destination).city&&!s.property(parcel.origin).kind.equals("GOVERNMENT")
                ||!parcel.sender.equals(new UUID(0,s.property(parcel.origin).country+1L))))throw invalid();
        Set<UUID> hunterViews=new HashSet<>(),hunterTrips=new HashSet<>();
        for(HunterJourney journey:s.hunterJourneys.values()){
            if(journey.view!=null&&!hunterViews.add(journey.view)||journey.trip!=null&&!hunterTrips.add(journey.trip))throw invalid();
        }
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
