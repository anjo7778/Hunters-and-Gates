package com.huntersandgates.citylife;

import com.google.gson.Gson;
import com.huntersandgates.citylife.CounterReceipts.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.citylife.CounterReceipts.*;
import static com.huntersandgates.citylife.ImportedPremisesTest.*;
import static org.junit.jupiter.api.Assertions.*;

class CounterReceiptsTest {
    private final Offer offer = new Offer(ACTOR,WORLD,ID,DOOR,2,3,Product.BREAD,4,16,0,0,0);
    private Entry stored;
    private Effects evidence = Effects.UNKNOWN;
    private boolean failFinal;
    private final Journal journal = new Journal() {
        public Entry find(UUID id) { return stored; }
        public boolean replace(Entry old, Entry next) {
            if (!java.util.Objects.equals(old,stored) || failFinal && next.status() == Status.COMPLETED)
                return false;
            stored = next;
            return true;
        }
        public Effects evidence(Entry claim) { return evidence; }
    };

    @Test void oldOffersWithoutNightsRemainReadableAndStayDurationIsBound() {
        var gson = new Gson();
        var legacy = gson.toJsonTree(offer).getAsJsonObject();
        legacy.remove("nights");
        assertEquals(offer,gson.fromJson(legacy,Offer.class));
        assertThrows(IllegalArgumentException.class,
                () -> new Offer(ACTOR,WORLD,ID,DOOR,2,3,Product.HOTEL_STAY,30,0,0,0,0));
        assertThrows(IllegalArgumentException.class,
                () -> new Offer(ACTOR,WORLD,ID,DOOR,2,3,Product.BREAD,4,16,0,0,0,null,1));
        assertThrows(IllegalArgumentException.class,
                () -> new Offer(ACTOR,WORLD,ID,DOOR,2,Long.MAX_VALUE,Product.HOTEL_STAY,30,0,0,0,0,null,1));
    }

    @Test void equipmentIsScopedBeforeClaimAndAfterDiskReplay() {
        var gear = new Equipment(new UUID(1,3),new UUID(1,4),new UUID(1,5),new UUID(1,6),
                0,"minecraft:iron_helmet",1,13,165);
        var terms = new Offer(ACTOR,WORLD,ID,DOOR,2,3,Product.EQUIPMENT,45,0,0,0,0,gear);
        var request = new UUID(1,7);
        assertTrue(issue(journal,terms,request).isPresent());
        assertTrue(issue(journal,terms,request).isEmpty());
        assertEquals(Result.REJECTED,run(journal,request,ACTOR,WORLD,false,(q,e) -> fail()));
        assertEquals(Status.OFFERED,stored.status());
        failFinal = true;
        assertEquals(Result.PENDING,run(journal,request,ACTOR,WORLD,false,terms::equals,
                (q,e) -> Result.COMPLETED));
        var gson = new Gson();
        stored = gson.fromJson(gson.toJson(stored),Entry.class);
        assertEquals(gear,stored.offer().equipment());
        failFinal = false;
        evidence = Effects.ALL;
        assertEquals(Result.REJECTED,run(journal,request,ACTOR,WORLD,true,(q,e) -> fail()));
        assertEquals(Status.CLAIMED,stored.status());
        assertEquals(Result.COMPLETED,run(journal,request,ACTOR,WORLD,true,terms::equals,(q,e) -> fail()));
        assertEquals(Result.REPLAY,run(journal,request,ACTOR,WORLD,false,terms::equals,(q,e) -> fail()));
        assertEquals(Result.REJECTED,run(journal,request,ACTOR,WORLD,false,(q,e) -> fail()));
        assertThrows(IllegalArgumentException.class,
                () -> new Offer(ACTOR,WORLD,ID,DOOR,2,3,Product.BREAD,45,1,0,0,0,gear));
        assertThrows(IllegalArgumentException.class,
                () -> new Offer(ACTOR,WORLD,ID,DOOR,2,3,Product.EQUIPMENT,45,0,0,0,0));
    }

    @Test void foreignOrUnissuedRequestsCannotConsumeTheRealOffer() {
        var id = issue(journal,offer).orElseThrow().request();
        assertEquals(Result.REJECTED,run(journal,id,new UUID(8,1),WORLD,false,(q,e) -> fail()));
        assertEquals(Result.REJECTED,run(journal,id,ACTOR,"b".repeat(64),false,(q,e) -> fail()));
        assertEquals(Result.REJECTED,run(journal,new UUID(7,3),ACTOR,WORLD,false,(q,e) -> fail()));
        assertEquals(Result.REJECTED,run(journal,id,ACTOR,WORLD,true,(q,e) -> fail()));
        assertEquals(Result.DECLINED,run(journal,id,ACTOR,WORLD,false,(q,e) -> Result.DECLINED));
        assertEquals(Result.DECLINED,run(journal,id,ACTOR,WORLD,false,(q,e) -> fail()));
    }

    @Test void nestedRetryAndLostFinalWriteNeverRepeatSettlement() {
        var id = issue(journal,offer).orElseThrow().request();
        failFinal = true;
        assertEquals(Result.PENDING,run(journal,id,ACTOR,WORLD,false,(q,e) -> {
            assertEquals(Status.CLAIMED,stored.status());
            assertEquals(Result.PENDING,run(journal,id,ACTOR,WORLD,false,(a,b) -> fail()));
            return Result.COMPLETED;
        }));
        var json = new Gson();
        stored = json.fromJson(json.toJson(stored),Entry.class);
        assertEquals(Result.PENDING,run(journal,id,ACTOR,WORLD,true,(q,e) -> fail()));
        failFinal = false;
        evidence = Effects.ALL;
        assertEquals(Result.COMPLETED,run(journal,id,ACTOR,WORLD,true,(q,e) -> fail()));
        assertEquals(Result.REPLAY,run(journal,id,ACTOR,WORLD,false,(q,e) -> fail()));
        assertEquals(offer,stored.offer());
    }

    @Test void paidClaimCannotBeDeclinedOrRedebitedByAnOrdinaryRetry() {
        var id = issue(journal,offer).orElseThrow().request();
        assertThrows(IllegalStateException.class,() -> run(journal,id,ACTOR,WORLD,false,(q,e) -> {
            throw new IllegalStateException("interrupted");
        }));
        evidence = Effects.DEBITED;
        assertEquals(Result.PENDING,run(journal,id,ACTOR,WORLD,false,(q,e) -> fail()));
        assertEquals(Result.PENDING,run(journal,id,ACTOR,WORLD,true,(q,e) -> Result.DECLINED));
        assertEquals(Status.CLAIMED,stored.status());
        assertEquals(Result.COMPLETED,run(journal,id,ACTOR,WORLD,true,(q,e) -> {
            assertEquals(Effects.DEBITED,e);
            return Result.COMPLETED;
        }));
    }
}
