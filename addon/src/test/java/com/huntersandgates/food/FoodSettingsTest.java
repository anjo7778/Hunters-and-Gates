package com.huntersandgates.food;

import org.junit.jupiter.api.Test;
import java.nio.file.Path;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class FoodSettingsTest {
    @Test void defaultIsDormantAndRelaxedWhenEnabled() {
        var defaults=FoodSettings.defaults();
        assertFalse(defaults.enabled()); assertEquals(FoodSettings.Hunger.RELAXED,defaults.hunger());
        assertEquals(4, defaults.exhaustion(4,false));
        assertEquals(1, new FoodSettings(true,defaults.hunger()).exhaustion(4,false));
    }
    @Test void modesAndRationScaleOnlyNewActivity() {
        assertEquals(0, new FoodSettings(true,FoodSettings.Hunger.DISABLED).exhaustion(4,false));
        assertEquals(4, new FoodSettings(true,FoodSettings.Hunger.NORMAL).exhaustion(4,false));
        assertEquals(6, new FoodSettings(true,FoodSettings.Hunger.REALISTIC).exhaustion(4,false));
        assertEquals(3, new FoodSettings(true,FoodSettings.Hunger.REALISTIC).exhaustion(4,true));
        assertEquals(0, FoodSettings.defaults().exhaustion(Float.NaN,false));
    }
    @Test void confirmedCreationCannotLeakToAnotherWorldOrOwner() {
        UUID owner=UUID.randomUUID(); var settings=new FoodSettings(true,FoodSettings.Hunger.DISABLED);
        NewWorldFoodHandoff.stage(Path.of("food-a"),owner,settings);
        assertTrue(NewWorldFoodHandoff.consume(Path.of("food-b"),owner).isEmpty());
        assertTrue(NewWorldFoodHandoff.consume(Path.of("food-a"),owner).isEmpty());
        NewWorldFoodHandoff.stage(Path.of("food-a"),owner,settings);
        assertEquals(settings,NewWorldFoodHandoff.consume(Path.of("food-a"),owner).orElseThrow());
        assertTrue(NewWorldFoodHandoff.consume(Path.of("food-a"),owner).isEmpty());
    }
}
