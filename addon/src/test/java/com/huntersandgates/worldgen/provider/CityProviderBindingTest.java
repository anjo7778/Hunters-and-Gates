package com.huntersandgates.worldgen.provider;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

final class CityProviderBindingTest {
    private final CityProviderBinding original=new CityProviderBinding("huntersgates:cityworld","7.3.1/adapter-1",0,"minecraft:overworld","a".repeat(64));
    @Test void exactBindingSurvivesNativeNbtAndAllowsSeedZero(){
        var restored=CityProviderBinding.load(original.save());assertEquals(original,restored);assertDoesNotThrow(()->original.requireSame(restored));
    }
    @Test void differentProviderTerrainSettingsSeedOrDimensionCannotSilentlyReplaceSavedWorld(){
        for(var other:new CityProviderBinding[]{
                new CityProviderBinding("huntersgates:other","7.3.1/adapter-1",0,"minecraft:overworld","a".repeat(64)),
                new CityProviderBinding("huntersgates:cityworld","7.3.2/adapter-1",0,"minecraft:overworld","a".repeat(64)),
                new CityProviderBinding("huntersgates:cityworld","7.3.1/adapter-1",1,"minecraft:overworld","a".repeat(64)),
                new CityProviderBinding("huntersgates:cityworld","7.3.1/adapter-1",0,"minecraft:the_nether","a".repeat(64)),
                new CityProviderBinding("huntersgates:cityworld","7.3.1/adapter-1",0,"minecraft:overworld","b".repeat(64))})
            assertThrows(IllegalStateException.class,()->original.requireSame(other));
    }
    @Test void wrongFieldTypesAndUnknownKeysCannotBecomeAnAdmittedProvider(){
        var wrong=original.save();wrong.putLong("schema",1);
        assertThrows(IllegalArgumentException.class,()->CityProviderBinding.load(wrong));
        var extra=original.save();extra.putString("future","preserve");
        assertThrows(IllegalArgumentException.class,()->CityProviderBinding.load(extra));
        var quarantined=CityProviderSavedData.load(extra,null);
        assertNull(quarantined.binding);
        assertEquals(extra,quarantined.save(new net.minecraft.nbt.CompoundTag(),null));
    }
    @Test void missingSeedAndUnknownSchemaCannotBecomeDefaultSeedOrNewWorld(){
        var missing=original.save();missing.remove("seed");assertThrows(IllegalArgumentException.class,()->CityProviderBinding.load(missing));
        var unknown=original.save();unknown.putInt("schema",2);assertThrows(IllegalArgumentException.class,()->CityProviderBinding.load(unknown));
    }
}
