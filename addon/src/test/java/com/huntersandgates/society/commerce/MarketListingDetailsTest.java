package com.huntersandgates.society.commerce;
import com.huntersandgates.equipment.EquipmentPriceRules.*;
import com.huntersandgates.society.network.SocietyView.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class MarketListingDetailsTest {
    private static Row listing(Profile profile) {
        return new Row("original","Grade: GOD · Rarity: DIVINE",List.of("Fixed price · 100 gold total",MarketListingDetails.classification(profile)),List.of());
    }
    @Test void allGradesRaritiesAndKindsMatchExactly() {
        for(Grade grade:Grade.values())for(Rarity rarity:Rarity.values())for(Kind kind:Kind.values()){
            var row=listing(new Profile(grade,rarity,kind));
            for(Grade query:Grade.values())assertEquals(grade==query,MarketListingDetails.matches(row,"grade:"+query));
            for(Rarity query:Rarity.values())assertEquals(rarity==query,MarketListingDetails.matches(row,"rarity:"+query));
            for(Kind query:Kind.values())assertEquals(kind==query,MarketListingDetails.matches(row,"type:"+query));
        }
    }
    @Test void ungradedAndMissingDoNotInventMetadata(){
        assertTrue(MarketListingDetails.matches(listing(null),"GRADE: ungraded"));
        assertFalse(MarketListingDetails.matches(listing(null),"grade:god"));
        assertFalse(MarketListingDetails.matches(listing(null),"grade:"));
        assertFalse(MarketListingDetails.matches(new Row("original","Grade: S",List.of("Reserve 5 gold","Original equipment details unavailable"),List.of()),"grade:s"));
    }
    @Test void controlsRemainAvailableAndOtherRowsCannotSpoof(){
        for(var id:List.of("proceeds","fixed-listing"))assertTrue(MarketListingDetails.matches(new Row(id,"Record",List.of(),List.of()),"grade:x"));
        for(var verb:List.of("lot_claim","accept_offer"))assertTrue(MarketListingDetails.matches(new Row("record","Record",List.of(),List.of(new Action(verb,"Accept",""))),"rarity:rare"));
        assertFalse(MarketListingDetails.matches(new Row("other","Reserve 4 gold",List.of("Grade: S · Rarity: RARE · Type: WEAPON"),List.of()),"grade:s"));
        assertFalse(MarketListingDetails.structured("ordinary sword"));
    }
    @Test void nativeWireBoundsAndActualDurability(){
        assertEquals("Durability: 29/100",MarketListingDetails.durability(100,71));
        for(int damage:new int[]{-1,100,101})assertEquals("Durability: unavailable",MarketListingDetails.durability(100,damage));
        assertEquals("Durability: unavailable",MarketListingDetails.durability(0,0));
        assertEquals(List.of("a","b","c","d","e"),MarketListingDetails.append(List.of("a","b","c"),List.of("d","e")));
        assertThrows(IllegalArgumentException.class,()->MarketListingDetails.append(List.of("a","b","c"),List.of("d","e","f")));
    }
}
