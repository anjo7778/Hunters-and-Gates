package com.huntersandgates.platform.extensions;

import com.huntersandgates.platform.PowerCatalog;
import java.util.*;
import java.util.function.Function;
import java.util.regex.Pattern;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Deterministic immutable family routing. Duplicate or unknown keys fail before any world operation. */
public final class FamilyModuleRegistry {
    private static final Pattern ID=Pattern.compile("[a-z][a-z0-9_]{0,79}");
    private static final Set<String> CONTROLS=Set.of("root","stasis","suppress","pull","lift","tether","confuse","interrupt","mark","blue_soul","soul_slam","gravity_reverse","soul_lock","karma");
    private static final Set<com.huntersandgates.progression.MasteryEvidence.Kind> DAMAGE_KINDS=Set.of(
            com.huntersandgates.progression.MasteryEvidence.Kind.HIT,com.huntersandgates.progression.MasteryEvidence.Kind.BEAM,
            com.huntersandgates.progression.MasteryEvidence.Kind.CHAIN,com.huntersandgates.progression.MasteryEvidence.Kind.DOMAIN,
            com.huntersandgates.progression.MasteryEvidence.Kind.SUMMON_ASSIST,com.huntersandgates.progression.MasteryEvidence.Kind.CONTROL,
            com.huntersandgates.progression.MasteryEvidence.Kind.TRANSFORMATION);
    public record Entry(String family,String key,FamilyModule.Handler handler,Set<StatusRule> statusRules,
                        Map<String,FamilyModule.SpendRule> nativeSpends,Map<String,Double> damageBudgets){
        public Entry{
            statusRules=StatusRule.reviewed(statusRules,handler.limits().durationTicks());
            if(nativeSpends==null||nativeSpends.size()>8)throw new IllegalArgumentException("Excessive native spend channels");
            nativeSpends.forEach((id,rule)->{requireId(id);Objects.requireNonNull(rule);});
            nativeSpends=Map.copyOf(nativeSpends);
            if(damageBudgets==null||damageBudgets.size()>8)throw new IllegalArgumentException("Excessive native exposure channels");
            for(var budget:damageBudgets.entrySet()) {
                requireId(budget.getKey());double multiple=budget.getValue();
                if(!family.equals("sans")||!handler.fundedControllerAdmission()||handler.limits().controllers()!=1
                        ||!Double.isFinite(multiple)||multiple<=0||multiple>4
                        ||!budget.getKey().equals("entry")&&!nativeSpends.containsKey(budget.getKey()))
                    throw new IllegalArgumentException("Invalid reviewed paid exposure budget");
            }
            damageBudgets=Map.copyOf(damageBudgets);
            if((!nativeSpends.isEmpty()||handler.sustainedController())&&(!handler.fundedControllerAdmission()||handler.limits().controllers()!=1))
                throw new IllegalArgumentException("Native source spending and sustained lifetime require single funded admission");
            if(handler.exitCooldownTicks()<0||handler.exitCooldownTicks()>2400||!Double.isFinite(handler.maxRefundFraction())
                    ||handler.maxRefundFraction()<0||handler.maxRefundFraction()>.5
                    ||(handler.exitCooldownTicks()>0||handler.maxRefundFraction()>0)&&!handler.fundedControllerAdmission())
                throw new IllegalArgumentException("Invalid funded source exit/refund contract");
        }
    }
    @FunctionalInterface public interface ControllerRegistration {
        DeferredHolder<EntityType<?>,?> register(String family,String local,EntityType.EntityFactory<?> factory,float width,float height);
    }
    private final Map<String,Entry> handlers;
    private final Map<String,FamilyModule> modules;
    private FamilyModuleRegistry(Map<String,Entry> handlers,Map<String,FamilyModule> modules){this.handlers=Collections.unmodifiableMap(new TreeMap<>(handlers));this.modules=Collections.unmodifiableMap(new TreeMap<>(modules));}
    public static FamilyModuleRegistry create(Collection<? extends FamilyModule> modules,ControllerRegistration entities){
        var handlers=new TreeMap<String,Entry>();var families=new HashSet<String>();var providers=new TreeMap<String,FamilyModule>();
        for(var module:modules.stream().sorted(Comparator.comparing(FamilyModule::familyId)).toList()){
            String family=module.familyId();requireId(family);
            if(!families.add(family))throw new IllegalArgumentException("Duplicate family module: "+family);
            providers.put(family,module);
            module.register(new FamilyModule.Registrar(){
                @Override public void handler(String localId,FamilyModule.Handler handler){
                    requireId(localId);Objects.requireNonNull(handler);Objects.requireNonNull(handler.limits());
                    if(handler.limits().range()>48&&(!family.equals("sans")||!handler.extendedRange()))
                        throw new IllegalArgumentException("Extended loaded range requires the reviewed Sans activity envelope");
                    if(!DAMAGE_KINDS.contains(handler.damageKind())||handler.parameters()==null||handler.parameters().size()>32||handler.parameters().contains("handler")
                            ||handler.controls()==null||!CONTROLS.containsAll(handler.controls()))throw new IllegalArgumentException("Invalid reviewed extension parameter/control contract");
                    String key=family+":"+localId;
                    if(handlers.putIfAbsent(key,new Entry(family,key,handler,handler.statusRules(),handler.nativeSpends(),handler.damageBudgets()))!=null)throw new IllegalArgumentException("Duplicate family handler: "+key);
                }
                @SuppressWarnings("unchecked") @Override public <T extends LeasedFamilyController> DeferredHolder<EntityType<?>,EntityType<T>> controller(
                        String local,EntityType.EntityFactory<T> factory,float width,float height){
                    requireId(local);if(!Float.isFinite(width)||!Float.isFinite(height)||width<=0||height<=0||width>4||height>4)throw new IllegalArgumentException("Controller body exceeds registration bounds");
                    return (DeferredHolder<EntityType<?>,EntityType<T>>)(Object)entities.register(family,local,factory,width,height);
                }
            });
        }
        return new FamilyModuleRegistry(handlers,providers);
    }
    public static FamilyModuleRegistry create(Collection<? extends FamilyModule> modules){return create(modules,(f,l,c,w,h)->{throw new IllegalStateException("Entity registration requires the common mod bootstrap");});}
    public Map<String,Entry> entries(){return handlers;}
    public Optional<FamilyModule> module(String family){return Optional.ofNullable(modules.get(family));}
    public Collection<FamilyModule> modules(){return modules.values();}
    public Optional<Entry> find(String family,PowerCatalog.Step step){
        var entry=handlers.get(step.text("handler",""));return entry!=null&&entry.family().equals(family)?Optional.of(entry):Optional.empty();
    }
    public boolean nativeMovement(String family,PowerCatalog.Step step){
        return step!=null&&step.type()==PowerCatalog.Operator.EXTENSION
                &&find(family,step).map(entry->entry.handler().nativeMovement()).orElse(false);
    }
    public Entry validate(String family,PowerCatalog.Step step){
        var entry=find(family,step).orElseThrow(()->new IllegalArgumentException("Unregistered or foreign family extension: "+step.text("handler","")));
        var handler=entry.handler();var limits=handler.limits();var keys=new HashSet<>(step.parameters().keySet());keys.remove("handler");
        var budget=new int[]{0};step.parameters().values().forEach(value->boundedData(value,0,budget));
        if(!handler.parameters().containsAll(keys))throw new IllegalArgumentException("Unreviewed family extension parameter");
        boundedNumber(step,"node_count",1,limits.nodes(),true);
        boundedNumber(step,"duration_ticks",1,limits.durationTicks(),true);
        boundedNumber(step,"charge_ticks",1,limits.durationTicks(),true);
        boundedNumber(step,"range",1,limits.range(),false);boundedNumber(step,"radius",0,limits.range(),false);
        handler.validate(step);
        double percent=handler.nativeManaPercent(step);
        if(!Double.isFinite(percent)||percent<0||percent>100||percent>0&&(!handler.fundedControllerAdmission()||limits.controllers()!=1))
            throw new IllegalArgumentException("Native percentage quote requires reviewed single funded admission");
        return entry;
    }
    private static void boundedNumber(PowerCatalog.Step step,String key,double minimum,double maximum,boolean integer){
        if(!step.parameters().containsKey(key))return;var value=step.parameters().get(key);
        if(!value.isJsonPrimitive()||!value.getAsJsonPrimitive().isNumber())throw new IllegalArgumentException("Extension bound must be numeric: "+key);
        double number=value.getAsDouble();if(!Double.isFinite(number)||number<minimum||number>maximum||integer&&number!=Math.rint(number))
            throw new IllegalArgumentException("Family extension exceeds declared reviewed bound: "+key);
    }
    private static void boundedData(com.google.gson.JsonElement value,int depth,int[] budget){
        if(value==null||value.isJsonNull()||depth>4||++budget[0]>512)throw new IllegalArgumentException("Extension data exceeds structural bounds");
        if(value.isJsonArray()){
            if(value.getAsJsonArray().size()>64)throw new IllegalArgumentException("Extension array exceeds node budget");
            value.getAsJsonArray().forEach(v->boundedData(v,depth+1,budget));
        }else if(value.isJsonObject()){
            if(value.getAsJsonObject().size()>32)throw new IllegalArgumentException("Extension object exceeds field budget");
            value.getAsJsonObject().entrySet().forEach(e->{if(!ID.matcher(e.getKey()).matches())throw new IllegalArgumentException("Invalid extension data key");boundedData(e.getValue(),depth+1,budget);});
        }else{
            var primitive=value.getAsJsonPrimitive();
            if(primitive.isString()&&primitive.getAsString().length()>256||primitive.isNumber()&&(!Double.isFinite(primitive.getAsDouble())||Math.abs(primitive.getAsDouble())>72000))
                throw new IllegalArgumentException("Extension scalar exceeds safe data bounds");
        }
    }
    private static void requireId(String id){if(id==null||!ID.matcher(id).matches())throw new IllegalArgumentException("Invalid family-scoped extension ID");}
}
