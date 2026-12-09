package com.huntersandgates.citylife;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.huntersandgates.citylife.CityLifeState.Civilian;
import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Pure saved custody for the existing Society owner. Registry identifiers,
 * bounded cargo and worker reservations can be decoded without Minecraft;
 * physical admission and every native write belong to plant operations. */
public final class MunicipalPlantCustody {
    public static final int MAX_JOBS=32*9, BATCH=8, BANKS=3;
    public enum Work { INPUT, FUEL, OUTPUT, FILTER }
    public enum Phase { PICKUP, CARRY, RETURN, HOLD }
    static final List<String> INPUTS=List.of("minecraft:oak_log","minecraft:cobblestone",
            "minecraft:sand","minecraft:raw_iron","minecraft:raw_copper");
    static final Set<String> OUTPUTS=Set.of("minecraft:charcoal","minecraft:stone",
            "minecraft:glass","minecraft:iron_ingot","minecraft:copper_ingot");
    static final List<String> FUELS=List.of("minecraft:coal","minecraft:charcoal");
    private MunicipalPlantCustody(){}

    /** One finite plain stack, carried by the same civilian identity as its
     * native trip. HOLD contains no reusable cargo: a callback changed an owner
     * during a native write and its disposition requires inspection. */
    public static final class Job {
        final String facility,supplier,item;
        final UUID worker;
        final Work work;
        final int bank;
        Phase phase;
        int count;
        transient boolean writing;
        transient long lastActionTick=Long.MIN_VALUE;
        Job(String facility,String supplier,UUID worker,Work work,int bank,String item,Phase phase,int count){
            this.facility=key(facility);this.supplier=key(supplier);this.worker=Objects.requireNonNull(worker);
            this.work=Objects.requireNonNull(work);this.bank=bank;this.item=Objects.requireNonNull(item);
            this.phase=Objects.requireNonNull(phase);this.count=count;
            if(!supported(work,item)||work==Work.FILTER&&bank!=-1||work!=Work.FILTER&&(bank<0||bank>=BANKS)
                    ||count<0||count>(work==Work.FUEL?1:BATCH)
                    ||((phase==Phase.CARRY||phase==Phase.RETURN)!=(count>0)))throw invalid();
            if(work==Work.OUTPUT&&!facility.equals(supplier))throw invalid();
        }
        public String facility(){return facility;}public String supplier(){return supplier;}
        public UUID worker(){return worker;}public Work work(){return work;}public int bank(){return bank;}
        public String item(){return item;}public Phase phase(){return phase;}public int count(){return count;}
    }
    private static IllegalArgumentException invalid(){return new IllegalArgumentException("Invalid municipal plant custody");}
    private static String key(String value){if(value==null||value.isBlank()||value.length()>128)throw invalid();return value;}
    private static boolean supported(Work work,String item){return switch(work){
        case INPUT->INPUTS.contains(item);case FUEL->FUELS.contains(item);case OUTPUT->OUTPUTS.contains(item);
        case FILTER->"minecraft:charcoal".equals(item);};}

    public static JsonArray write(CityLifeState state){
        var rows=new JsonArray();
        for(var job:state.plantOperations.values()){
            var row=new JsonObject();row.addProperty("facility",job.facility);row.addProperty("supplier",job.supplier);
            row.addProperty("worker",job.worker.toString());row.addProperty("work",job.work.name());row.addProperty("bank",job.bank);
            row.addProperty("item",job.item);row.addProperty("phase",job.phase.name());row.addProperty("count",job.count);rows.add(row);
        }
        return rows;
    }
    static void read(CityLifeState state,JsonArray rows){
        if(rows==null||rows.size()>MAX_JOBS)throw invalid();
        var workers=new HashSet<UUID>();
        for(var raw:rows){
            if(!raw.isJsonObject())throw invalid();var row=raw.getAsJsonObject();
            if(!row.keySet().equals(Set.of("facility","supplier","worker","work","bank","item","phase","count")))throw invalid();
            Job job;
            try{job=new Job(text(row,"facility"),text(row,"supplier"),UUID.fromString(text(row,"worker")),
                    Work.valueOf(text(row,"work")),number(row,"bank"),text(row,"item"),Phase.valueOf(text(row,"phase")),number(row,"count"));}
            catch(RuntimeException malformed){throw invalid();}
            if(job.phase!=Phase.HOLD&&!workers.add(job.worker)||state.plantOperations.putIfAbsent(job.facility,job)!=null)throw invalid();
        }
    }
    private static String text(JsonObject row,String field){
        var value=row.get(field);if(value==null||!value.isJsonPrimitive()||!value.getAsJsonPrimitive().isString())throw invalid();
        return key(value.getAsString());
    }
    private static int number(JsonObject row,String field){
        var value=row.get(field);if(value==null||!value.isJsonPrimitive()||!value.getAsJsonPrimitive().isNumber())throw invalid();
        return new BigDecimal(value.getAsString()).intValueExact();
    }
    /** Structural save validation deliberately does not grant physical readiness
     * or require a living/on-duty worker. Interrupted cargo remains retained. */
    static void validate(CityLifeState state){
        if(state.plantOperations.size()>MAX_JOBS)throw invalid();
        var workers=new HashSet<UUID>();var sites=new HashSet<String>();
        for(var entry:state.plantOperations.entrySet()){
            var job=entry.getValue();var plant=state.property(job.facility);var source=state.property(job.supplier);
            var worker=state.civilian(job.worker);
            if(!entry.getKey().equals(job.facility)||job.phase!=Phase.HOLD&&!workers.add(job.worker)||plant==null||!plant.kind.equals("GOVERNMENT")
                    ||source==null||plant.country!=source.country||plant.city!=source.city
                    ||!sites.add(plant.country+":"+plant.city)||worker==null||worker.country!=plant.country||worker.city!=plant.city
                    ||!job.facility.equals(job.supplier)&&!source.kind.equals("WORKSHOP")
                    ||job.phase!=Phase.HOLD&&(state.repairs.values().stream().anyMatch(r->job.worker.equals(r.repairWorker)
                        ||r.repairCargo!=null&&job.worker.equals(r.repairCargo.carrier()))
                    ||state.development!=null&&!state.development.commissioned&&worker.id.equals(state.development.worker)))throw invalid();
        }
    }
    public static boolean assigned(CityLifeState state,Civilian worker){return worker!=null&&state.plantOperations.values().stream()
            .anyMatch(job->(job.phase!=Phase.HOLD||job.writing)&&job.worker.equals(worker.id));}
    static boolean holdsProperty(CityLifeState state,String facility){return state.plantOperations.values().stream()
            .anyMatch(job->(job.phase!=Phase.HOLD||job.writing)&&(job.facility.equals(facility)||job.supplier.equals(facility)
                ||state.civilian(job.worker)!=null&&facility.equals(state.civilian(job.worker).workplace)));}
}
