package com.huntersandgates.platform;

import com.google.gson.*;
import com.huntersandgates.families.sans.SansTechniqueRules;
import com.huntersandgates.policy.PowerMastery;
import java.io.InputStreamReader;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PowerCatalogTest {
    private JsonObject catalog(){return JsonParser.parseReader(new InputStreamReader(getClass().getResourceAsStream("/data/huntersgates/powers/catalog.json"))).getAsJsonObject();}
    private JsonObject firstOperator(JsonObject data){return data.getAsJsonArray("abilities").get(0).getAsJsonObject().getAsJsonArray("operators").get(0).getAsJsonObject();}
    @Test void requestedFamiliesKeepLegacyIdsWithSelectiveAuthorityWithoutRarityCeilings(){
        var data=PowerCatalog.get();assertEquals(74,data.families().size());assertEquals(74,data.enabledFamilies().size());
        assertTrue(data.families().values().stream().allMatch(f->f.authority().endsWith("_authority")));
        assertTrue(data.abilities().size()>=223);assertEquals(16,data.families().values().stream().filter(PowerCatalog.Family::authorityEligible).count());
        assertEquals(16,data.abilities().values().stream().filter(a->a.tier().equals("authority")&&a.id().endsWith("_authority")).count());
        assertTrue(data.abilities().values().stream().filter(a->a.tier().equals("authority")&&!a.id().endsWith("_authority"))
                .allMatch(a->a.family().equals("sans")&&java.util.Set.of("sans_absolute_dominion","sans_final_judgment","sans_infinite_corridor","sans_gaster_armageddon").contains(a.id())),
                "Only the three reviewed true-Authority roots and separately God-gated Armageddon augment the sixteen preserved Authority entries");
        assertEquals(58,data.families().values().stream().filter(f->!f.authorityEligible()).filter(f->data.abilities().get(f.authority()).tier().equals("signature")).count());
        assertEquals(24,data.abilities().get("sans_blaster_wall").steps().getFirst().integer("node_count",0));
        for(var family:data.enabledFamilies())assertTrue(data.abilities().values().stream().filter(a->a.family().equals(family.id())&&a.tier().equals("awakening")).count()>=2);
        assertEquals(data.families().keySet(),FamilyVisuals.all().keySet());
    }
    @Test void sansAdditionsKeepTheirExactLevelMasteryAndPlayerScope(){
        record Gate(int level,PowerMastery mastery){}
        var gates=java.util.Map.of("sans_bone_lance",new Gate(15,PowerMastery.BEGINNER),
                "sans_soul_impact",new Gate(35,PowerMastery.INTERMEDIATE),
                "sans_soul_restoration",new Gate(38,PowerMastery.INTERMEDIATE),
                "sans_soul_grip",new Gate(41,PowerMastery.ADVANCED),
                "sans_bone_vortex",new Gate(55,PowerMastery.ADVANCED),
                "sans_soul_crush",new Gate(55,PowerMastery.ADVANCED),
                "sans_blastermination",new Gate(81,PowerMastery.MASTER),
                "sans_skeletal_cataclysm",new Gate(87,PowerMastery.MASTER));
        for(var entry:gates.entrySet()){
            var a=PowerCatalog.get().abilities().get(entry.getKey());
            assertNotNull(a,entry.getKey());assertEquals("sans",a.family());assertTrue(SansTechniqueRules.playerOnly(a.id()));
            assertEquals(entry.getValue().level(),SansTechniqueRules.minimumLevel(a.id()),a.id());
            assertEquals(entry.getValue().mastery(),a.requiredMastery(),a.id());
        }
        assertFalse(SansTechniqueRules.playerOnly("bone_barrage"));
        assertFalse(SansTechniqueRules.playerOnly("shortcut"));
    }
    @Test void staggeredSweepRejectsForeignAbilitiesAndNonoverlappingWindows(){
        var foreign=catalog();firstOperator(foreign).addProperty("mode","staggered_sweep");
        assertThrows(IllegalArgumentException.class,()->PowerCatalog.parse(foreign));
        var shortWindow=catalog();
        for(var element:shortWindow.getAsJsonArray("abilities")){
            var ability=element.getAsJsonObject();
            if(ability.get("id").getAsString().equals("sans_blastermination"))
                ability.getAsJsonArray("operators").get(0).getAsJsonObject().addProperty("duration_ticks",22);
        }
        assertThrows(IllegalArgumentException.class,()->PowerCatalog.parse(shortWindow));
    }
    private JsonObject cataclysmOperator(JsonObject data){
        for(var element:data.getAsJsonArray("abilities")){
            var ability=element.getAsJsonObject();
            if(ability.get("id").getAsString().equals("sans_skeletal_cataclysm"))
                return ability.getAsJsonArray("operators").get(0).getAsJsonObject();
        }
        throw new AssertionError("Missing Cataclysm entry");
    }
    @Test void cataclysmRejectsMissingAllocationAndForeignPattern(){
        for(String missing:new String[]{"node_count","charge_ticks","duration_ticks","bone_pattern"}){
            var data=catalog();cataclysmOperator(data).remove(missing);
            assertThrows(IllegalArgumentException.class,()->PowerCatalog.parse(data),missing);
        }
        for(String field:new String[]{"node_count","charge_ticks","duration_ticks"}){
            var data=catalog();var op=cataclysmOperator(data);op.addProperty(field,op.get(field).getAsInt()+1);
            assertThrows(IllegalArgumentException.class,()->PowerCatalog.parse(data),field);
        }
        var foreign=catalog();firstOperator(foreign).addProperty("bone_pattern","cataclysm");
        assertThrows(IllegalArgumentException.class,()->PowerCatalog.parse(foreign));
        var wrongType=catalog();cataclysmOperator(wrongType).addProperty("type","beam");
        assertThrows(IllegalArgumentException.class,()->PowerCatalog.parse(wrongType));
    }
    @Test void supportsTwoHundredFamiliesWithoutJavaEnums(){
        var data=catalog();var families=data.getAsJsonArray("families");
        while(families.size()<200){var f=families.get(0).deepCopy().getAsJsonObject();f.addProperty("id","future_"+families.size());f.addProperty("enabled",false);families.add(f);}
        assertEquals(200,PowerCatalog.parse(data).families().size());
    }
    @Test void rejectsDuplicatesAndUnsupportedOperators(){
        var data=catalog();data.getAsJsonArray("families").add(data.getAsJsonArray("families").get(0).deepCopy());assertThrows(IllegalArgumentException.class,()->PowerCatalog.parse(data));
        var unknown=catalog();firstOperator(unknown).addProperty("type","execute_command");assertThrows(IllegalArgumentException.class,()->PowerCatalog.parse(unknown));
    }
    @Test void rejectsExecutableAndOversizedParameters(){
        for(var pair:new String[][]{{"count","17"},{"lifetime","1201"},{"radius","65"},{"movement_speed","5"},{"reflection","2"},{"amplifier","0.5"},{"damage","1025"},{"speed","0"}}){
            var data=catalog();firstOperator(data).addProperty(pair[0],Double.parseDouble(pair[1]));assertThrows(IllegalArgumentException.class,()->PowerCatalog.parse(data),pair[0]);
        }
        var data=catalog();firstOperator(data).add("command",new JsonObject());assertThrows(IllegalArgumentException.class,()->PowerCatalog.parse(data));
    }
    @Test void rejectsRarityStrengthCeilings(){var data=catalog();data.getAsJsonArray("families").get(0).getAsJsonObject().addProperty("maximum_strength_determined_by_rarity",true);assertThrows(IllegalArgumentException.class,()->PowerCatalog.parse(data));}
    @Test void existingNativeLearnedAndEquippedNamesRemainStable(){
        var legacy=JsonParser.parseReader(new InputStreamReader(getClass().getResourceAsStream("/data/huntersgates/powers/legacy_0_4.json"))).getAsJsonObject().getAsJsonArray("abilities");
        assertEquals(223,legacy.size());
        for(var entry:legacy){var old=entry.getAsJsonObject();var current=PowerCatalog.get().abilities().get(old.get("id").getAsString());
            assertNotNull(current);assertEquals(old.get("native_name").getAsString(),current.name(),"Native learned skills and saved slots use names");
            assertEquals(old.get("family").getAsString(),current.family());
        }
    }
    @Test void trueAuthorityRequiresExplicitEligibility(){
        var data=catalog();data.getAsJsonArray("families").get(0).getAsJsonObject().addProperty("authority_eligible",false);
        assertThrows(IllegalArgumentException.class,()->PowerCatalog.parse(data));
    }
    @Test void immutableDefinitions(){assertThrows(UnsupportedOperationException.class,()->PowerCatalog.get().families().clear());assertThrows(UnsupportedOperationException.class,()->PowerCatalog.get().abilities().get("bone_barrage").steps().getFirst().parameters().clear());}
    @Test void familyExtensionSchemaParsesWithoutBootingMinecraftButRejectsForeignAndUnboundedData(){
        var data=catalog();var ability=data.getAsJsonArray("abilities").get(0).getAsJsonObject();
        String family=ability.get("family").getAsString();
        var ops=JsonParser.parseString("[{\"type\":\"extension\",\"handler\":\""+family+":reviewed_fixture\",\"data\":{\"edges\":[[0,1],[1,2]]}}]").getAsJsonArray();
        ability.add("operators",ops);assertDoesNotThrow(()->PowerCatalog.parse(data));
        ops.get(0).getAsJsonObject().addProperty("handler","foreign:fixture");assertThrows(IllegalArgumentException.class,()->PowerCatalog.parse(data));
        ops.get(0).getAsJsonObject().addProperty("handler",family+":reviewed_fixture");
        ops.get(0).getAsJsonObject().add("data",JsonParser.parseString("[[[[[[1]]]]]]"));assertThrows(IllegalArgumentException.class,()->PowerCatalog.parse(data));
    }
    @Test void hiddenNpcPotentialIsStableAndNeverExceedsX(){
        for(int i=0;i<10000;i++){var id=new UUID(i,~i);var p=HumanPotential.predetermined(id,731L);assertEquals(p,HumanPotential.predetermined(id,731L));assertTrue(p.ceiling().ordinal()<=HumanPotential.Rank.X.ordinal());assertFalse(p.permits(HumanPotential.Rank.GOD,false));assertTrue(p.permits(HumanPotential.Rank.GOD,true));}
    }
    @Test void npcGodCeilingsAreRejected(){assertThrows(IllegalArgumentException.class,()->new HumanPotential(HumanPotential.Rank.GOD));}
}
