package com.huntersandgates.families.sans.ranged;

import com.google.gson.JsonPrimitive;
import com.huntersandgates.platform.PowerCatalog;
import java.util.List;
import java.util.Map;

/** Private native-invocation execution shapes, never replacements in the global
 * catalogue. The original registered/learned alias remains the authorization. */
public final class RangedExecutionDefinitions {
    public static final PowerCatalog.Step GASTER=new PowerCatalog.Step(PowerCatalog.Operator.EXTENSION,Map.of(
            "handler",new JsonPrimitive("sans:ranged_gaster"),"damage",new JsonPrimitive(12),
            "range",new JsonPrimitive(128),"node_count",new JsonPrimitive(64),"duration_ticks",new JsonPrimitive(1024)));
    public static final PowerCatalog.Step BONES=new PowerCatalog.Step(PowerCatalog.Operator.EXTENSION,Map.of(
            "handler",new JsonPrimitive("sans:ranged_bones"),"damage",new JsonPrimitive(6),"range",new JsonPrimitive(128),
            "node_count",new JsonPrimitive(64),"primitive_limit",new JsonPrimitive(384),"duration_ticks",new JsonPrimitive(1024)));
    public static final PowerCatalog.Step GRAVITY=new PowerCatalog.Step(PowerCatalog.Operator.EXTENSION,Map.of(
            "handler",new JsonPrimitive("sans:ranged_gravity"),"damage",new JsonPrimitive(6),"range",new JsonPrimitive(64),
            "node_count",new JsonPrimitive(16),"duration_ticks",new JsonPrimitive(224)));
    public static final PowerCatalog.Step SHORTCUT=new PowerCatalog.Step(PowerCatalog.Operator.EXTENSION,Map.of(
            "handler",new JsonPrimitive("sans:ranged_shortcut"),"range",new JsonPrimitive(128),"duration_ticks",new JsonPrimitive(4)));
    public static final PowerCatalog.Step EVASION=new PowerCatalog.Step(PowerCatalog.Operator.EXTENSION,Map.of(
            "handler",new JsonPrimitive("sans:ranged_evasion"),"range",new JsonPrimitive(8),"duration_ticks",new JsonPrimitive(4)));
    public static final PowerCatalog.Step MANIFESTATION=new PowerCatalog.Step(PowerCatalog.Operator.EXTENSION,Map.of(
            "handler",new JsonPrimitive("sans:ranged_manifestation"),"range",new JsonPrimitive(4),"duration_ticks",new JsonPrimitive(40)));
    public static final PowerCatalog.Step AUTHORITY=new PowerCatalog.Step(PowerCatalog.Operator.EXTENSION,Map.of(
            "handler",new JsonPrimitive("sans:ranged_authority"),"range",new JsonPrimitive(64),"duration_ticks",new JsonPrimitive(200)));
    public static final PowerCatalog.Step VERDICT=new PowerCatalog.Step(PowerCatalog.Operator.EXTENSION,Map.of(
            "handler",new JsonPrimitive("sans:ranged_verdict"),"damage",new JsonPrimitive(24),
            "range",new JsonPrimitive(RangedVerdictPlanning.RANGE),"duration_ticks",new JsonPrimitive(RangedVerdictPlanning.LIFETIME_TICKS)));
    public static final PowerCatalog.Step FLIGHT=new PowerCatalog.Step(PowerCatalog.Operator.EXTENSION,Map.of(
            "handler",new JsonPrimitive("sans:ranged_flight"),"range",new JsonPrimitive(4),"duration_ticks",new JsonPrimitive(40)));
    public static final PowerCatalog.Step UTILITY_EYE=new PowerCatalog.Step(PowerCatalog.Operator.EXTENSION,Map.of(
            "handler",new JsonPrimitive("sans:ranged_utility"),"mode",new JsonPrimitive("eye"),
            "range",new JsonPrimitive(RangedUtilityRules.EYE_RANGE),"duration_ticks",new JsonPrimitive(RangedUtilityRules.EYE_TICKS)));
    public static final PowerCatalog.Step UTILITY_RELEASE=new PowerCatalog.Step(PowerCatalog.Operator.EXTENSION,Map.of(
            "handler",new JsonPrimitive("sans:ranged_utility"),"mode",new JsonPrimitive("break_free"),"range",new JsonPrimitive(4),"duration_ticks",new JsonPrimitive(2)));
    private RangedExecutionDefinitions(){}
    static PowerCatalog.Step utilityStep(RangedUtilityRules.Mode mode){return switch(mode){case EYE->UTILITY_EYE;case BREAK_FREE->UTILITY_RELEASE;};}
    static PowerCatalog.Ability utility(PowerCatalog.Ability original){
        if(original==null||!original.family().equals("sans")||PowerCatalog.get().abilities().get(original.id())!=original
                ||RangedUtilityRules.mode(original.id()).isEmpty())throw new IllegalArgumentException("Original registered new utility root required");
        return new PowerCatalog.Ability(original.id(),original.family(),original.name(),original.summary(),original.detail(),original.color(),
                original.cost(),original.cooldown(),original.tier(),List.of(utilityStep(RangedUtilityRules.mode(original.id()).orElseThrow())),original.requiredMastery());
    }
    static PowerCatalog.Ability flight(PowerCatalog.Ability original){
        if(original==null||!original.family().equals("sans")||PowerCatalog.get().abilities().get(original.id())!=original
                ||!RangedFlightRules.ROOT.equals(original.id()))throw new IllegalArgumentException("Original registered personal flight root required");
        return new PowerCatalog.Ability(original.id(),original.family(),original.name(),original.summary(),original.detail(),original.color(),
                original.cost(),original.cooldown(),original.tier(),List.of(FLIGHT),original.requiredMastery());
    }
    static PowerCatalog.Ability verdict(PowerCatalog.Ability original){
        if(original==null||!original.family().equals("sans")||PowerCatalog.get().abilities().get(original.id())!=original
                ||RangedLegacyRoutes.route(original.id()).orElseThrow().destination()!=RangedLegacyRoutes.Destination.FINAL_VERDICT)
            throw new IllegalArgumentException("Original registered Final Verdict root required");
        return new PowerCatalog.Ability(original.id(),original.family(),original.name(),original.summary(),original.detail(),original.color(),
                original.cost(),original.cooldown(),original.tier(),List.of(VERDICT),original.requiredMastery());
    }
    static PowerCatalog.Ability authority(PowerCatalog.Ability original){
        if(original==null||!original.family().equals("sans")||PowerCatalog.get().abilities().get(original.id())!=original
                ||RangedAuthorityRules.mode(original.id()).isEmpty())throw new IllegalArgumentException("Original registered Authority root required");
        return new PowerCatalog.Ability(original.id(),original.family(),original.name(),original.summary(),original.detail(),original.color(),
                original.cost(),original.cooldown(),original.tier(),List.of(AUTHORITY),original.requiredMastery());
    }
    static PowerCatalog.Ability manifestation(PowerCatalog.Ability original){
        if(original==null||!original.family().equals("sans")||PowerCatalog.get().abilities().get(original.id())!=original
                ||!original.id().equals(RangedManifestationRules.ROOT))
            throw new IllegalArgumentException("Original registered canonical Manifestation root required");
        return new PowerCatalog.Ability(original.id(),original.family(),original.name(),original.summary(),original.detail(),original.color(),
                original.cost(),original.cooldown(),original.tier(),List.of(MANIFESTATION),original.requiredMastery());
    }
    static PowerCatalog.Ability evasion(PowerCatalog.Ability original){
        if(original==null||!original.family().equals("sans")||PowerCatalog.get().abilities().get(original.id())!=original
                ||RangedLegacyRoutes.route(original.id()).orElseThrow().destination()!=RangedLegacyRoutes.Destination.AUTOMATIC_EVASION)
            throw new IllegalArgumentException("Original registered learned evasion alias required");
        return new PowerCatalog.Ability(original.id(),original.family(),original.name(),original.summary(),original.detail(),original.color(),original.cost(),original.cooldown(),original.tier(),List.of(EVASION),original.requiredMastery());
    }
    static PowerCatalog.Ability shortcut(PowerCatalog.Ability original){
        if(original==null||!original.family().equals("sans")||PowerCatalog.get().abilities().get(original.id())!=original
                ||RangedLegacyRoutes.route(original.id()).orElseThrow().destination()!=RangedLegacyRoutes.Destination.SHORTCUT)
            throw new IllegalArgumentException("Original registered personal Shortcut alias required");
        return new PowerCatalog.Ability(original.id(),original.family(),original.name(),original.summary(),original.detail(),original.color(),original.cost(),original.cooldown(),original.tier(),List.of(SHORTCUT),original.requiredMastery());
    }
    static PowerCatalog.Ability gravity(PowerCatalog.Ability original){
        if(original==null||!original.family().equals("sans")||PowerCatalog.get().abilities().get(original.id())!=original
                ||RangedLegacyRoutes.route(original.id()).orElseThrow().destination()!=RangedLegacyRoutes.Destination.SOUL_GRAVITY)
            throw new IllegalArgumentException("Original registered gravity alias required");
        return new PowerCatalog.Ability(original.id(),original.family(),original.name(),original.summary(),original.detail(),original.color(),original.cost(),original.cooldown(),original.tier(),List.of(GRAVITY),original.requiredMastery());
    }
    static PowerCatalog.Ability bones(PowerCatalog.Ability original){
        if(original==null||!original.family().equals("sans")||PowerCatalog.get().abilities().get(original.id())!=original
                ||RangedLegacyRoutes.route(original.id()).orElseThrow().destination()!=RangedLegacyRoutes.Destination.BONE_DOMINION)
            throw new IllegalArgumentException("Original registered bone alias required");
        return new PowerCatalog.Ability(original.id(),original.family(),original.name(),original.summary(),original.detail(),original.color(),
                original.cost(),original.cooldown(),original.tier(),List.of(BONES),original.requiredMastery());
    }
    static PowerCatalog.Ability gaster(PowerCatalog.Ability original){
        if(original==null||!original.family().equals("sans")||PowerCatalog.get().abilities().get(original.id())!=original
                ||RangedLegacyRoutes.route(original.id()).orElseThrow().destination()!=RangedLegacyRoutes.Destination.GASTER_DOMINION)
            throw new IllegalArgumentException("Original registered Gaster alias required");
        return new PowerCatalog.Ability(original.id(),original.family(),original.name(),original.summary(),original.detail(),original.color(),
                original.cost(),original.cooldown(),original.tier(),List.of(GASTER),original.requiredMastery());
    }
}
