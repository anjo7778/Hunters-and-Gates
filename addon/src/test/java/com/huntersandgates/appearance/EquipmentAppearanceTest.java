package com.huntersandgates.appearance;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EquipmentAppearanceTest {
    @Test void independentMetadataDoesNotInferPower(){
        var fire=EquipmentAppearance.of("weapon","legendary","steel","fire");
        var shadow=EquipmentAppearance.of("weapon","legendary","obsidian","shadow");
        assertEquals(fire.rarity(),shadow.rarity());
        assertNotEquals(fire.materialTintArgb(),shadow.materialTintArgb());
        assertNotEquals(fire.element().argb(),shadow.element().argb());
        var common=EquipmentAppearance.of("weapon","common","steel","fire");
        assertEquals(fire.element().argb(),common.element().argb());
        assertEquals(fire.optionalLayers(VisualQuality.CINEMATIC),common.optionalLayers(VisualQuality.CINEMATIC));
    }
    @Test void unknownAndUnenchantedItemsFailClosed(){
        var unknown=EquipmentAppearance.of(null,"god","missing","unregistered");
        assertEquals(EquipmentAppearance.Rarity.UNKNOWN,unknown.rarity());
        assertEquals(0xFFFFFFFF,unknown.materialTintArgb());
        assertFalse(unknown.hasElementalEffect());
        assertEquals(0,unknown.optionalLayers(VisualQuality.CINEMATIC));
        assertFalse(EquipmentAppearance.of("weapon","unique","gold","none").hasElementalEffect());
        assertFalse(EquipmentAppearance.of("missing","unique","gold","fire").hasElementalEffect());
    }
    @Test void qualityAndAnimationAreBoundedAndTextIsReadable(){
        var sample=EquipmentAppearance.of("accessory","unique","gold","light");
        int i=0;for(var q:VisualQuality.values())assertEquals(i++,sample.optionalLayers(q));
        for(int t=-200;t<=200;t++){
            assertTrue(sample.pulse(t)>=.719&&sample.pulse(t)<=.961);
            assertEquals(sample.pulse(t),sample.pulse(t+100),1e-10);
        }
        assertEquals("Rarity: Unique",sample.lines().getFirst().text());
        assertEquals("Element: Light",sample.lines().getLast().text());
    }
}
