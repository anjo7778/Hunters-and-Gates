package com.huntersandgates.test;

import com.google.gson.*;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.extensions.*;
import java.util.*;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Registry behavior runs with actual Minecraft types, not fabricated JVM stubs. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class FamilyModuleRegistryGameTests {
    private static FamilyModule module(String family){return new FamilyModule(){
        public String familyId(){return family;}
        public void register(Registrar registrar){registrar.handler("cells",new Handler(){
            public Set<String> parameters(){return Set.of("node_count","range","duration_ticks","data");}
            public Limits limits(){return new Limits(1,16,200,24);}
            public void validate(PowerCatalog.Step step){}
            public boolean execute(FamilyExecution execution){return false;}
        });}
    };}
    private static PowerCatalog.Step step(String handler,Map<String,JsonElement> extra){
        var params=new HashMap<>(extra);params.put("handler",new JsonPrimitive(handler));return new PowerCatalog.Step(PowerCatalog.Operator.EXTENSION,params);
    }
    private static void rejects(GameTestHelper h,Runnable action){
        try{action.run();}catch(IllegalArgumentException expected){return;}
        h.assertTrue(false,"Unreviewed family extension must fail closed");
    }
    @GameTest(template="empty") public static void registeredNonFireContractsRejectUnknownForeignAndDuplicateHandlers(GameTestHelper h){
        var registry=FamilyModuleRegistry.create(List.of(module("water")));
        var spec=step("water:cells",Map.of("node_count",new JsonPrimitive(9),"range",new JsonPrimitive(20),"duration_ticks",new JsonPrimitive(100)));
        h.assertTrue(registry.validate("water",spec).family().equals("water"),"Reviewed non-Fire contract is admitted");
        h.assertTrue(!registry.validate("water",spec).handler().npcUseful(null,spec),"NPC use defaults to denial");
        rejects(h,()->registry.validate("fire",spec));
        rejects(h,()->registry.validate("water",step("water:missing",Map.of())));
        rejects(h,()->FamilyModuleRegistry.create(List.of(module("water"),module("water"))));h.succeed();
    }
    @GameTest(template="empty") public static void commonBoundsRejectFractionsNonFiniteAndUnboundedNestedGraphs(GameTestHelper h){
        var registry=FamilyModuleRegistry.create(List.of(module("water")));
        for(var pair:List.of(Map.entry("node_count",17.0),Map.entry("node_count",2.5),Map.entry("duration_ticks",0.0),Map.entry("duration_ticks",1.5),
                Map.entry("range",0.0),Map.entry("range",25.0),Map.entry("range",Double.NaN)))
            rejects(h,()->registry.validate("water",step("water:cells",Map.of(pair.getKey(),new JsonPrimitive(pair.getValue())))));
        rejects(h,()->registry.validate("water",step("water:cells",Map.of("unreviewed",new JsonPrimitive("value")))));
        registry.validate("water",step("water:cells",Map.of("data",JsonParser.parseString("{\"edges\":[[0,1],[1,2]]}"))));
        rejects(h,()->registry.validate("water",step("water:cells",Map.of("data",JsonParser.parseString("[[[[[[1]]]]]]")))));h.succeed();
    }
    @GameTest(template="empty") public static void realDamageCannotBeRelabeledAsUnobservedGuardOrHealing(GameTestHelper h){
        FamilyModule bad=new FamilyModule(){public String familyId(){return "water";}public void register(Registrar r){r.handler("invalid",new Handler(){
            public Set<String> parameters(){return Set.of();}public void validate(PowerCatalog.Step s){}public boolean execute(FamilyExecution e){return false;}
            public com.huntersandgates.progression.MasteryEvidence.Kind damageKind(){return com.huntersandgates.progression.MasteryEvidence.Kind.GUARD;}
        });}};
        rejects(h,()->FamilyModuleRegistry.create(List.of(bad)));h.succeed();
    }
}
