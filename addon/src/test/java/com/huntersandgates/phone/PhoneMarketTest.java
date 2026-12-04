package com.huntersandgates.phone;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class PhoneMarketTest {
    private static PhoneMarket.Row bid(long funded, long next, long debit) {
        return new PhoneMarket.Row("Sword","minecraft:iron_sword",1,2,250,"AUCTION",100,funded,next,debit,9,false,false,
                PhoneMarket.Action.BID_MINIMUM);
    }
    @Test void displayedQuoteCannotAuthorizeDifferentBidOrAction() {
        var original = bid(100,105,105);
        assertTrue(PhoneMarket.sameOffer(original, original, PhoneMarket.Action.BID_MINIMUM));
        assertFalse(PhoneMarket.sameOffer(original,bid(105,110,110),PhoneMarket.Action.BID_MINIMUM));
        assertFalse(PhoneMarket.sameOffer(original, original, PhoneMarket.Action.CLAIM));
        assertFalse(PhoneMarket.sameOffer(original, null, PhoneMarket.Action.BID_MINIMUM));
    }
    @Test void expiryAndPreviewBounds() {
        assertTrue(PhoneMarket.withinLease(100,1300));
        assertFalse(PhoneMarket.withinLease(100,1301));
        assertFalse(PhoneMarket.withinLease(100,99));
        assertThrows(IllegalArgumentException.class, () -> new PhoneMarket.View(true,49,
                java.util.Collections.nCopies(49,bid(100,105,105)),UUID.randomUUID(),""));
        assertThrows(IllegalArgumentException.class, () -> new PhoneMarket.View(false,1,List.of(bid(100,105,105)),null,""));
    }
    @Test void expiredMarketKeepsReadOnlySearchAndOriginalIndicesWithoutAuthorization(){
        var first=bid(100,105,105);
        var own=new PhoneMarket.Row("My original","minecraft:diamond_sword",1,0,1561,
                "AUCTION",125,0,0,0,7,true,false,PhoneMarket.Action.CANCEL);
        var live=new PhoneMarket.View(true,2,List.of(first,own),UUID.randomUUID(),"");
        var expired=live.expired("Reopen the phone after the banking transaction.");
        assertNull(expired.token());assertNotNull(live.token());
        assertEquals(live.rows(),expired.rows());assertEquals(live.total(),expired.total());
        assertEquals(List.of(1),PhoneMarket.matchingRows(expired,PhoneMarket.Category.AUCTIONS,"My original"));
        assertFalse(PhoneMarket.unavailable("Unavailable").expired("Reopen").available());
    }
    @Test void customBidAndListingArgumentsAreBounded(){
        var original=bid(100,105,105);
        assertTrue(PhoneMarket.sameOffer(original,original,PhoneMarket.Action.BID_CUSTOM));
        assertFalse(PhoneMarket.sameOffer(original,original,PhoneMarket.Action.OPEN_AUCTION));
        assertFalse(PhoneMarket.validBid(original,104));
        assertEquals(110,PhoneMarket.bidDebit(original,110));
        assertTrue(PhoneMarket.validRequest(PhoneMarket.Action.OPEN_AUCTION,1,7));
        assertFalse(PhoneMarket.validRequest(PhoneMarket.Action.OPEN_AUCTION,1,8));
        assertFalse(PhoneMarket.validRequest(PhoneMarket.Action.BID_CUSTOM,Long.MAX_VALUE,0));
        assertFalse(PhoneMarket.validRequest(PhoneMarket.Action.CANCEL,10,0));
    }
    @Test void fixedPriceShopCannotBecomeAuctionOrAcceptUnquotedQuantity(){
        var shop=new PhoneMarket.Shop("Central grocery",4,6);
        var row=new PhoneMarket.Row("Bread","minecraft:bread",9,0,0,"LOCAL SHOP",0,0,0,0,0,false,false,PhoneMarket.Action.BUY_SHOP,shop);
        assertEquals(24,shop.cost(6));assertThrows(IllegalArgumentException.class,()->shop.cost(7));
        assertTrue(PhoneMarket.sameOffer(row,row,PhoneMarket.Action.BUY_SHOP));
        assertFalse(PhoneMarket.sameOffer(row,row,PhoneMarket.Action.BID_CUSTOM));
        assertTrue(PhoneMarket.validRequest(PhoneMarket.Action.BUY_SHOP,16,0));
        assertFalse(PhoneMarket.validRequest(PhoneMarket.Action.BUY_SHOP,17,0));
        assertFalse(PhoneMarket.validRequest(PhoneMarket.Action.BUY_SHOP,1,1));
        assertThrows(IllegalArgumentException.class,()->new PhoneMarket.Row("Bread","minecraft:bread",4,0,0,
                "LOCAL SHOP",0,0,0,0,0,false,false,PhoneMarket.Action.BUY_SHOP,shop));
        assertThrows(IllegalArgumentException.class,()->new PhoneMarket.Row("Bread","minecraft:bread",9,0,0,
                "AUCTION",0,0,0,0,0,false,false,PhoneMarket.Action.BID_MINIMUM,shop));
    }
    @Test void fixedPriceLotCannotAcceptAnAuctionBidOrClientPriceOverride(){
        var buy=new PhoneMarket.Row("Sword","minecraft:iron_sword",1,5,250,"FIXED_PRICE",125,0,0,0,7,false,false,PhoneMarket.Action.BUY_FIXED_PRICE);
        assertTrue(PhoneMarket.sameOffer(buy,buy,PhoneMarket.Action.BUY_FIXED_PRICE));
        assertFalse(PhoneMarket.sameOffer(buy,buy,PhoneMarket.Action.BID_MINIMUM));
        assertFalse(PhoneMarket.sameOffer(buy,buy,PhoneMarket.Action.BID_CUSTOM));
        assertFalse(PhoneMarket.validRequest(PhoneMarket.Action.BUY_FIXED_PRICE,100,0));
        assertTrue(PhoneMarket.validRequest(PhoneMarket.Action.BUY_FIXED_PRICE,0,0));
        assertTrue(PhoneMarket.validRequest(PhoneMarket.Action.OPEN_FIXED_PRICE,125,7));
        assertFalse(PhoneMarket.validRequest(PhoneMarket.Action.OPEN_FIXED_PRICE,125,8));
        assertThrows(IllegalArgumentException.class,()->new PhoneMarket.Row("Sword","minecraft:iron_sword",1,5,250,"FIXED_PRICE",125,0,0,0,7,true,false,PhoneMarket.Action.BUY_FIXED_PRICE));
    }
    @Test void marketSearchKeepsOriginalLeaseIndicesAndDoesNotInventRarity(){
        var auction=bid(100,105,105);
        var fixed=new PhoneMarket.Row("Named Blade","minecraft:diamond_sword",1,0,1561,
                "FIXED_PRICE",125,0,0,0,7,false,false,PhoneMarket.Action.BUY_FIXED_PRICE);
        var own=new PhoneMarket.Row("My Blade","minecraft:diamond_sword",1,0,1561,
                "STORED",0,0,0,0,0,true,false,PhoneMarket.Action.CLAIM);
        var shop=new PhoneMarket.Row("Bread","minecraft:bread",9,0,0,"LOCAL SHOP",0,0,0,0,0,false,false,
                PhoneMarket.Action.BUY_SHOP,new PhoneMarket.Shop("Central Grocery",4,6));
        var expired=new PhoneMarket.Row("Expired","minecraft:iron_sword",1,0,250,
                "FIXED_PRICE EXPIRED",125,0,0,0,7,false,false,PhoneMarket.Action.NONE);
        var view=new PhoneMarket.View(true,20,List.of(auction,shop,fixed,own,expired),UUID.randomUUID(),"");
        assertEquals(List.of(0,1,2,3,4),PhoneMarket.matchingRows(view,PhoneMarket.Category.ALL,""));
        assertEquals(List.of(2,4),PhoneMarket.matchingRows(view,PhoneMarket.Category.FIXED_PRICE,""));
        assertEquals(List.of(2),PhoneMarket.matchingRows(view,PhoneMarket.Category.FIXED_PRICE," DIAMOND "));
        assertEquals(List.of(2,3),PhoneMarket.matchingRows(view,PhoneMarket.Category.ALL,"blade"));
        assertEquals(List.of(1),PhoneMarket.matchingRows(view,PhoneMarket.Category.SHOPS,"GROCERY"));
        assertEquals(List.of(3),PhoneMarket.matchingRows(view,PhoneMarket.Category.OWNED,""));
        assertEquals(List.of(0),PhoneMarket.matchingRows(view,PhoneMarket.Category.AUCTIONS,"sword"));
        assertTrue(PhoneMarket.matchingRows(view,PhoneMarket.Category.SHOPS,"diamond").isEmpty());
        assertTrue(PhoneMarket.matchingRows(PhoneMarket.unavailable(""),PhoneMarket.Category.ALL,"").isEmpty());
        assertThrows(IllegalArgumentException.class,()->PhoneMarket.matchingRows(view,PhoneMarket.Category.ALL,"x".repeat(65)));
        assertEquals(PhoneMarket.Action.BUY_FIXED_PRICE,view.rows().get(PhoneMarket.matchingRows(view,PhoneMarket.Category.FIXED_PRICE,"diamond").getFirst()).action());
        assertEquals(PhoneMarket.Category.ALL,PhoneMarket.Category.OWNED.next());
    }
    @Test void structuredSearchUsesActualProjectedDetailsAndOriginalLeasePositions(){
        var a=new PhoneMarket.Row("GOD sword","huntersgates:aetherium_blade",1,1,100,"FIXED_PRICE",100,0,0,0,5,false,false,
            PhoneMarket.Action.BUY_FIXED_PRICE,null,List.of("Grade: S · Rarity: RARE · Type: WEAPON","Durability: 99/100","Reinforcement: +1"));
        var b=new PhoneMarket.Row("S sword","huntersgates:abyssium_reaver",1,0,100,"FIXED_PRICE",200,0,0,0,5,false,false,
            PhoneMarket.Action.BUY_FIXED_PRICE,null,List.of("Grade: SS · Rarity: RARE · Type: WEAPON"));
        var view=new PhoneMarket.View(true,3,List.of(bid(100,105,105),a,b),UUID.randomUUID(),"");
        assertEquals(List.of(1),PhoneMarket.matchingRows(view,PhoneMarket.Category.ALL,"GRADE:s"));
        assertEquals(List.of(2),PhoneMarket.matchingRows(view,PhoneMarket.Category.FIXED_PRICE,"grade:SS"));
        assertEquals(List.of(1,2),PhoneMarket.matchingRows(view,PhoneMarket.Category.ALL,"rarity:rare"));
        assertEquals(List.of(1,2),PhoneMarket.matchingRows(view,PhoneMarket.Category.ALL,"type:weapon"));
        assertEquals(List.of(1),PhoneMarket.matchingRows(view,PhoneMarket.Category.ALL,"reinforcement: +1"));
        assertTrue(PhoneMarket.matchingRows(view,PhoneMarket.Category.ALL,"grade:god").isEmpty());
        assertThrows(IllegalArgumentException.class,()->new PhoneMarket.Row("Sword","minecraft:iron_sword",1,0,250,"FIXED_PRICE",100,0,0,0,3,false,false,
            PhoneMarket.Action.BUY_FIXED_PRICE,null,List.of("a","b","c","d")));
        assertThrows(IllegalArgumentException.class,()->new PhoneMarket.Row("Sword","minecraft:iron_sword",1,0,250,"FIXED_PRICE",100,0,0,0,3,false,false,
            PhoneMarket.Action.BUY_FIXED_PRICE,null,List.of("a".repeat(257))));
    }
    @Test void serverProjectedRarityAndEnchantmentsFilterOriginalRows(){
        var preview=new PhoneMarket.Preview(PhoneMarket.NativeRarity.RARE,
                List.of(new PhoneMarket.EnchantmentLine("minecraft:sharpness",3,false)),false);
        var rare=new PhoneMarket.Row("Original blade","minecraft:diamond_sword",1,7,1561,"FIXED_PRICE",150,0,0,0,7,
                false,false,PhoneMarket.Action.BUY_FIXED_PRICE,null,preview);
        var view=new PhoneMarket.View(true,2,List.of(bid(100,105,105),rare),UUID.randomUUID(),"");
        assertEquals(List.of(1),PhoneMarket.matchingRows(view,PhoneMarket.Category.ALL,PhoneMarket.RarityFilter.RARE,"sharpness"));
        assertEquals(List.of(0),PhoneMarket.matchingRows(view,PhoneMarket.Category.ALL,PhoneMarket.RarityFilter.UNKNOWN,""));
        assertTrue(PhoneMarket.matchingRows(view,PhoneMarket.Category.AUCTIONS,PhoneMarket.RarityFilter.RARE,"").isEmpty());
        assertEquals(preview,view.expired("Reopen").rows().get(1).preview());
        assertThrows(IllegalArgumentException.class,()->new PhoneMarket.EnchantmentLine("bad id",3,false));
        assertThrows(IllegalArgumentException.class,()->new PhoneMarket.EnchantmentLine("minecraft:sharpness",256,false));
        assertThrows(IllegalArgumentException.class,()->new PhoneMarket.Preview(PhoneMarket.NativeRarity.UNKNOWN,preview.enchantments(),false));
        assertEquals(PhoneMarket.RarityFilter.ANY,PhoneMarket.RarityFilter.UNKNOWN.next());
    }
    @Test void nativeRarityAndHunterClassificationRemainIndependent(){
        var p=new PhoneMarket.Preview(PhoneMarket.NativeRarity.UNCOMMON,
                List.of(new PhoneMarket.EnchantmentLine("minecraft:sharpness",3,false)),false);
        var row=new PhoneMarket.Row("Reviewed blade","huntersgates:aetherium_blade",1,0,100,"FIXED_PRICE",100,0,0,0,5,false,false,
                PhoneMarket.Action.BUY_FIXED_PRICE,null,List.of("Grade: S · Rarity: RARE · Type: WEAPON"),p);
        var view=new PhoneMarket.View(true,1,List.of(row),UUID.randomUUID(),"");
        assertEquals(List.of(0),PhoneMarket.matchingRows(view,PhoneMarket.Category.ALL,PhoneMarket.RarityFilter.UNCOMMON,"rarity:rare"));
        assertTrue(PhoneMarket.matchingRows(view,PhoneMarket.Category.ALL,PhoneMarket.RarityFilter.RARE,"rarity:rare").isEmpty());
        assertEquals(List.of(0),PhoneMarket.matchingRows(view,PhoneMarket.Category.ALL,PhoneMarket.RarityFilter.UNCOMMON,"sharpness"));
        assertEquals(row,view.expired("Reopen").rows().getFirst());
        assertNull(view.expired("Reopen").token());
    }
    @Test void rejectOwnedBidAndForeignClaim() {
        assertThrows(IllegalArgumentException.class, () -> new PhoneMarket.Row("Sword","minecraft:iron_sword",1,0,250,
                "AUCTION",100,0,100,100,9,true,false,PhoneMarket.Action.BID_MINIMUM));
        assertThrows(IllegalArgumentException.class, () -> new PhoneMarket.Row("Sword","minecraft:iron_sword",1,0,250,
                "STORED",100,0,0,0,9,false,false,PhoneMarket.Action.CLAIM));
    }
}
