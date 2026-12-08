package com.huntersandgates.city.ui;

import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.city.ui.CityServiceDirectory.*;
import com.huntersandgates.city.infrastructure.FacilityKind;
import java.util.List;
import org.junit.jupiter.api.Test;

final class CityServiceDirectoryTest {
    @Test void everyFacilityKindHasOneCategory(){
        for(var kind:FacilityKind.values())assertNotEquals(Category.ALL,category(kind));
        assertEquals(Category.HEALTH,category(FacilityKind.HOSPITAL));
        assertEquals(Category.HEALTH,category(FacilityKind.CLINIC));
        assertEquals(Category.COMMERCE,category(FacilityKind.SHOP));
        assertEquals(Category.TRANSPORT,category(FacilityKind.PORT));
        assertEquals(Category.HUNTERS,category(FacilityKind.ASSOCIATION));
    }
    @Test void savedRegistrationDoesNotOverrideConstructionReadiness(){
        assertEquals(Status.PLANNED,status(false,false));
        assertEquals(Status.PLANNED,status(false,true));
        assertEquals(Status.CONSTRUCTED,status(true,false));
        assertEquals(Status.REGISTERED,status(true,true));
    }
    @Test void registeredFacilitiesFirstThenNearestWithStableTieBreak(){
        var entries=List.of(new Entry("a",FacilityKind.HOSPITAL,Status.PLANNED,1),
                new Entry("b",FacilityKind.CLINIC,Status.REGISTERED,50),
                new Entry("d",FacilityKind.HOSPITAL,Status.REGISTERED,10),
                new Entry("c",FacilityKind.CLINIC,Status.REGISTERED,10),
                new Entry("e",FacilityKind.SHOP,Status.REGISTERED,1),
                new Entry("f",FacilityKind.CLINIC,Status.CONSTRUCTED,1));
        assertEquals(List.of("c","d","b","f","a"),select(entries,Category.HEALTH).stream().map(Entry::id).toList());
        assertEquals(List.of("e"),select(entries,Category.COMMERCE).stream().map(Entry::id).toList());
        assertTrue(select(entries,Category.HOUSING).isEmpty());
        assertEquals(entries.size(),select(entries,Category.ALL).size());
    }
    @Test void purchaseButtonsNeverExceedStockOrExistingSixteenItemLimit(){
        assertEquals(List.of(),purchaseQuantities(0));
        assertEquals(List.of(1),purchaseQuantities(3));
        assertEquals(List.of(1,4),purchaseQuantities(4));
        assertEquals(List.of(1,4),purchaseQuantities(15));
        assertEquals(List.of(1,4,16),purchaseQuantities(16));
        for(int n=-2;n<40;n++){
            final int stock=n;var quantities=purchaseQuantities(stock);
            assertTrue(quantities.size()<=3);
            assertTrue(quantities.stream().allMatch(q->q>=1&&q<=16&&q<=stock));
            assertEquals(stock<=0,quantities.isEmpty());
        }
    }
}
