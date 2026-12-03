package com.huntersandgates.client.settings;

import com.huntersandgates.society.network.ItemMetadata;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class ItemMetadataTest {
    @Test void nativeRarityAndModifiersRemainSeparateFromHunterPower(){
        var enchantments=new ArrayList<>(List.of("Sharpness II"));
        var modifier=new ItemMetadata.Modifier("minecraft:generic.attack_damage","MAINHAND",ItemMetadata.Operation.ADD_VALUE,3.25);
        var metadata=new ItemMetadata(ItemMetadata.Rarity.RARE,enchantments,List.of("Mending"),List.of(modifier),true);
        enchantments.clear();
        assertEquals(List.of("Sharpness II"),metadata.enchantments());
        assertTrue(metadata.details().stream().anyMatch(s->s.contains("not Hunter equipment rank")));
        assertTrue(metadata.details().stream().anyMatch(s->s.contains("Stored enchantment: Mending")));
        assertTrue(metadata.details().stream().anyMatch(s->s.contains("add value 3.25")));
        assertFalse(ItemMetadata.UNAVAILABLE.available());
        assertThrows(UnsupportedOperationException.class,()->metadata.modifiers().clear());
    }
    @Test void rejectOversizedOrHiddenMetadata(){
        assertThrows(IllegalArgumentException.class,()->new ItemMetadata(ItemMetadata.Rarity.UNAVAILABLE,List.of("Mending"),List.of(),List.of(),false));
        assertThrows(IllegalArgumentException.class,()->new ItemMetadata(ItemMetadata.Rarity.COMMON,Collections.nCopies(9,"A"),List.of(),List.of(),false));
        for(String bad:List.of(""," ","a\n","a\u00a7b","a".repeat(129)))
            assertThrows(IllegalArgumentException.class,()->new ItemMetadata(ItemMetadata.Rarity.COMMON,List.of(bad),List.of(),List.of(),false));
        for(double bad:new double[]{Double.NaN,Double.POSITIVE_INFINITY,Double.NEGATIVE_INFINITY})
            assertThrows(IllegalArgumentException.class,()->new ItemMetadata.Modifier("minecraft:generic.attack_damage","MAINHAND",ItemMetadata.Operation.ADD_VALUE,bad));
    }
}
