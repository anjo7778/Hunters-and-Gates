package com.huntersandgates.society.commerce;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.commerce.MasterworkDesigns.*;

class MasterworkDesignsTest {
    @Test void distinctOrdersAndDaysSurviveReloadWithoutCrossSmithOrRecipeTransfer(){
        var book=new MasterworkDesigns();
        var key=new Key(new UUID(316,1),"minecraft:iron_sword","minecraft:iron_sword");
        var other=new Key(new UUID(316,2),key.recipe(),key.item());
        var otherRecipe=new Key(key.smith(),"minecraft:diamond_sword","minecraft:diamond_sword");
        var first=new UUID(1,1);var second=new UUID(1,2);var third=new UUID(1,3);
        assertEquals(Result.PROGRESS,book.completed(key,first,1));
        assertEquals(Result.IGNORED,book.completed(key,second,1));
        assertEquals(Result.PROGRESS,book.completed(key,second,2));
        book=MasterworkDesigns.load(book.save());
        assertEquals(Result.IGNORED,book.completed(key,first,3));
        assertEquals(Result.IGNORED,book.completed(otherRecipe,first,4));
        assertFalse(book.unlocked(key));assertFalse(book.unlocked(other));
        assertEquals(Result.DISCOVERED,book.completed(key,third,3));
        assertTrue(book.unlocked(key));assertFalse(book.unlocked(other));assertFalse(book.unlocked(otherRecipe));
        assertEquals(Result.IGNORED,book.completed(key,new UUID(1,4),4));
        assertEquals(3,book.learned(key.smith()).getFirst().completions());
        assertArrayEquals(book.save(),MasterworkDesigns.load(book.save()).save());
    }

    @Test void capacityIsBoundedAndDecoderRejectsMalformedEvidence(){
        var book=new MasterworkDesigns();
        for(int i=0;i<MAX_DESIGNS;i++){
            var key=new Key(new UUID(0,i/MAX_PER_SMITH),"minecraft:"+ "r".repeat(80)+i%MAX_PER_SMITH,
                    "minecraft:"+"i".repeat(80));
            for(int j=0;j<3;j++)
                assertEquals(j==2?Result.DISCOVERED:Result.PROGRESS,book.completed(key,new UUID(i,j),j));
        }
        assertEquals(MAX_DESIGNS,book.size());
        assertTrue(book.save().length<=MAX_BYTES);
        assertArrayEquals(book.save(),MasterworkDesigns.load(book.save()).save());
        assertEquals(Result.CAPACITY,book.completed(new Key(new UUID(1,1),"minecraft:x","minecraft:y"),new UUID(-1,1),5));
        var perSmith=new MasterworkDesigns();var smith=new UUID(2,1);
        for(int i=0;i<MAX_PER_SMITH;i++)
            assertEquals(Result.PROGRESS,perSmith.completed(new Key(smith,"minecraft:r"+i,"minecraft:x"),new UUID(2,i),1));
        assertEquals(Result.CAPACITY,perSmith.completed(new Key(smith,"minecraft:z","minecraft:x"),new UUID(3,1),2));
        byte[] bytes=perSmith.save();
        for(int i=0;i<bytes.length;i++){
            byte[] cut=Arrays.copyOf(bytes,i);
            assertThrows(IllegalArgumentException.class,()->MasterworkDesigns.load(cut));
        }
        assertThrows(IllegalArgumentException.class,()->MasterworkDesigns.load(Arrays.copyOf(bytes,bytes.length+1)));
        bytes[3]=2;assertThrows(IllegalArgumentException.class,()->MasterworkDesigns.load(bytes));
        assertThrows(IllegalArgumentException.class,()->new Key(smith,"modded:x","minecraft:x"));
    }

    @Test void signatureDurabilityUsesTheExistingSupportedRange(){
        for(int base=-1;base<=6000;base++)
            assertEquals(base>=100&&base<=5000?base+base/4:0,signatureDurability(base));
        assertEquals(0,signatureDurability(Integer.MAX_VALUE));
    }
}
