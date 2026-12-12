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
    public static final PowerCatalog.Step FLIGHT=new PowerCatalog.Step(PowerCatalog.Operator.EXTENSION,Map.of(
            "handler",new JsonPrimitive("sans:ranged_flight"),"range",new JsonPrimitive(1),"duration_ticks",new JsonPrimitive(1024)));
    public static final PowerCatalog.Step EYE=new PowerCatalog.Step(PowerCatalog.Operator.EXTENSION,Map.of(
            "handler",new JsonPrimitive("sans:ranged_eye"),"range",new JsonPrimitive(1),"duration_ticks",new JsonPrimitive(1024)));
    public static final PowerCatalog.Step MANIFESTATION=new PowerCatalog.Step(PowerCatalog.Operator.EXTENSION,Map.of(
            "handler",new JsonPrimitive("sans:ranged_manifest"),"range",new JsonPrimitive(1),"duration_ticks",new JsonPrimitive(1024)));
    public static final PowerCatalog.Step VERDICT=new PowerCatalog.Step(PowerCatalog.Operator.EXTENSION,Map.of(
            "handler",new JsonPrimitive("sans:ranged_verdict"),"damage",new JsonPrimitive(1),"range",new JsonPrimitive(64),"duration_ticks",new JsonPrimitive(32)));
    public static final PowerCatalog.Step GATE=new PowerCatalog.Step(PowerCatalog.Operator.EXTENSION,Map.of(
            "handler",new JsonPrimitive("sans:ranged_gate"),"damage",new JsonPrimitive(1),"range",new JsonPrimitive(64),"duration_ticks",new JsonPrimitive(64)));
    private RangedExecutionDefinitions(){}
    static PowerCatalog.Ability verdict(PowerCatalog.Ability original){
        if(original==null||!original.family().equals("sans")||PowerCatalog.get().abilities().get(original.id())!=original
                ||RangedLegacyRoutes.route(original.id()).orElseThrow().destination()!=RangedLegacyRoutes.Destination.FINAL_VERDICT)
            throw new IllegalArgumentException("Original registered learned Verdict alias required");
        return new PowerCatalog.Ability(original.id(),original.family(),original.name(),original.summary(),original.detail(),original.color(),original.cost(),original.cooldown(),original.tier(),List.of(VERDICT),original.requiredMastery());
    }
    static PowerCatalog.Ability gate(PowerCatalog.Ability original){
        if(original==null||!original.family().equals("sans")||PowerCatalog.get().abilities().get(original.id())!=original
                ||RangedLegacyRoutes.route(original.id()).orElseThrow().destination()!=RangedLegacyRoutes.Destination.GATE_OF_JUDGMENT)
            throw new IllegalArgumentException("Original registered learned Gate alias required");
        return new PowerCatalog.Ability(original.id(),original.family(),original.name(),original.summary(),original.detail(),original.color(),original.cost(),original.cooldown(),original.tier(),List.of(GATE),original.requiredMastery());
    }
    static PowerCatalog.Ability manifest(PowerCatalog.Ability original){
        if(original==null||!original.family().equals("sans")||PowerCatalog.get().abilities().get(original.id())!=original
                ||!java.util.Set.of(RangedLegacyRoutes.Destination.MANIFESTATION,RangedLegacyRoutes.Destination.JUDGMENT_HALL)
                        .contains(RangedLegacyRoutes.route(original.id()).orElseThrow().destination()))
            throw new IllegalArgumentException("Original registered learned Manifestation or Judgment Hall alias required");
        return new PowerCatalog.Ability(original.id(),original.family(),original.name(),original.summary(),original.detail(),original.color(),original.cost(),original.cooldown(),original.tier(),List.of(MANIFESTATION),original.requiredMastery());
    }
    static PowerCatalog.Ability eye(PowerCatalog.Ability original){
        if(original==null||!original.family().equals("sans")||PowerCatalog.get().abilities().get(original.id())!=original
                ||!original.id().equals(RangedLegacyRoutes.Destination.KARMA.canonicalRoot))
            throw new IllegalArgumentException("Original registered learned Karma alias required for explicitly requested awakened Eye");
        return new PowerCatalog.Ability(original.id(),original.family(),original.name(),original.summary(),original.detail(),original.color(),original.cost(),original.cooldown(),original.tier(),List.of(EYE),original.requiredMastery());
    }
    static PowerCatalog.Ability flight(PowerCatalog.Ability original){
        if(original==null||!original.family().equals("sans")||PowerCatalog.get().abilities().get(original.id())!=original
                ||RangedLegacyRoutes.route(original.id()).orElseThrow().destination()!=RangedLegacyRoutes.Destination.LEVITATION)
            throw new IllegalArgumentException("Original registered learned personal levitation alias required");
        return new PowerCatalog.Ability(original.id(),original.family(),original.name(),original.summary(),original.detail(),original.color(),original.cost(),original.cooldown(),original.tier(),List.of(FLIGHT),original.requiredMastery());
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
