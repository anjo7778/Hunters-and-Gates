package com.huntersandgates.society.commerce;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WorkshopAutonomyTest {
    @Test void stockSelectionRequiresExactInputCountsAndReusablePattern(){
        String shaping="huntersgates:forgeworks/shaping/argentite_sword_blade";
        String assembly="huntersgates:forgeworks/argentite_sword";
        var missing=WorkshopRecipeSelection.affordableStages(Map.of("huntersgates:argentite_ingot",1,
            "slrforge:sword_blade_pattern",1),"SHAPING");
        assertTrue(missing.stream().noneMatch(s->s.recipe().equals(shaping)));
        var noPattern=WorkshopRecipeSelection.affordableStages(Map.of("huntersgates:argentite_ingot",2),"SHAPING");
        assertTrue(noPattern.stream().noneMatch(s->s.recipe().equals(shaping)));
        var stock=Map.of("huntersgates:argentite_ingot",2,"slrforge:sword_blade_pattern",1,
            "huntersgates:argentite_sword_blade",1,"slrforge:handle_d",1);
        var shapingFirst=WorkshopRecipeSelection.affordableStages(stock,"SHAPING");
        var assemblyFirst=WorkshopRecipeSelection.affordableStages(stock,"ASSEMBLY");
        assertEquals(shaping,shapingFirst.getFirst().recipe());
        assertEquals(assembly,assemblyFirst.getFirst().recipe());
        assertTrue(shapingFirst.stream().anyMatch(s->s.recipe().equals(assembly)));
        assertTrue(WorkshopRecipeSelection.affordableStages(Map.of(),"ASSEMBLY").isEmpty());
    }
    @Test void furnishingIntentAndCompletedIdentitySurviveReloadWithoutReplacement(){
        var state=new CommerceState();
        var site=new WorkshopCityFurnishing.Installation("f/0/0/workshop/0","a".repeat(64),
            new BlockPos(20,65,26),new BlockPos(21,65,26),false);
        state.workshopFurnishings.put(site.facility(),site);
        var recovered=CommerceState.fromTag(state.toTag());
        assertEquals(site,recovered.workshopFurnishings.get(site.facility()));
        recovered.workshopFurnishings.put(site.facility(),site.completed());
        assertEquals(site.completed(),CommerceState.fromTag(recovered.toTag()).workshopFurnishings.get(site.facility()));
        var corrupted=recovered.toTag();var rows=corrupted.getList("workshop_furnishings",Tag.TAG_COMPOUND);
        rows.add(rows.getCompound(0).copy());
        assertThrows(IllegalArgumentException.class,()->CommerceState.fromTag(corrupted));
    }
}
