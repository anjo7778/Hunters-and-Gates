package com.huntersandgates.platform;

import com.google.gson.*;
import java.io.InputStreamReader;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PowerCatalogTest {
    private JsonObject catalog(){return JsonParser.parseReader(new InputStreamReader(getClass().getResourceAsStream("/data/huntersgates/powers/catalog.json"))).getAsJsonObject();}
    private JsonObject firstOperator(JsonObject data){return data.getAsJsonArray("abilities").get(0).getAsJsonObject().getAsJsonArray("operators").get(0).getAsJsonObject();}
    @Test void requestedFamiliesHaveAuthorityRoutesWithoutRarityCeilings(){
        var data=PowerCatalog.get();assertEquals(74,data.families().size());assertEquals(74,data.enabledFamilies().size());
        assertTrue(data.families().values().stream().allMatch(f->f.authority().endsWith("_authority")));
        assertTrue(data.abilities().size()>=223);assertEquals(74,data.abilities().values().stream().filter(a->a.tier().equals("authority")).count());
        assertEquals(24,data.abilities().get("sans_blaster_wall").steps().getFirst().integer("node_count",0));
        for(var family:data.enabledFamilies())assertTrue(data.abilities().values().stream().filter(a->a.family().equals(family.id())&&a.tier().equals("awakening")).count()>=2);
        assertEquals(data.families().keySet(),FamilyVisuals.all().keySet());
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
    @Test void immutableDefinitions(){assertThrows(UnsupportedOperationException.class,()->PowerCatalog.get().families().clear());assertThrows(UnsupportedOperationException.class,()->PowerCatalog.get().abilities().get("bone_barrage").steps().getFirst().parameters().clear());}
    @Test void hiddenNpcPotentialIsStableAndNeverExceedsX(){
        for(int i=0;i<10000;i++){var id=new UUID(i,~i);var p=HumanPotential.predetermined(id,731L);assertEquals(p,HumanPotential.predetermined(id,731L));assertTrue(p.ceiling().ordinal()<=HumanPotential.Rank.X.ordinal());assertFalse(p.permits(HumanPotential.Rank.GOD,false));assertTrue(p.permits(HumanPotential.Rank.GOD,true));}
    }
    @Test void npcGodCeilingsAreRejected(){assertThrows(IllegalArgumentException.class,()->new HumanPotential(HumanPotential.Rank.GOD));}
}
