package com.huntersandgates.citylife;

import java.util.*;
import java.nio.file.*;
import java.io.*;
import com.huntersandgates.citylife.CounterReceipts.*;
import com.huntersandgates.citylife.SavedCounterJournal.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

final class SavedCounterJournalTest {
    @TempDir Path dir;
    final String infra="b".repeat(64);
    final UUID world=UUID.randomUUID(),actor=UUID.randomUUID(),lot=UUID.randomUUID();
    final Map<Entry,Effects> effects=new HashMap<>();
    Head saved;
    boolean publishing=true;
    final Owner owner=new Owner(){
        public boolean publish(Head before,Head after){
            if(!publishing||!Objects.equals(before,saved))return false;
            saved=after;return true;
        }
        public Effects durable(Entry claim){return effects.get(claim);}
    };
    Path path(){return dir.resolve("test.hg");}
    SavedCounterJournal fresh()throws IOException{return SavedCounterJournal.install(path(),world,infra,owner);}
    SavedCounterJournal reopen()throws IOException{return SavedCounterJournal.reopen(path(),saved,owner);}
    Offer offer(UUID buyer,UUID item){
        return new Offer(buyer,infra,"facility",new CityLifeState.Position(7,67,-9),1,2,Product.EQUIPMENT,44,0,0,0,0,
                new Equipment(item,UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),1,"minecraft:iron_boots",2,3,100));
    }
    Entry claim(Entry e){return new Entry(e.request(),e.offer(),Status.CLAIMED,e.attempt()+1,Effects.NONE);}
    @Test void upgradeDoesNotRewriteLegacyFoodOrCare()throws IOException{
        var cell=new CityLifeState.Position(0,70,0);
        var food=new Offer(actor,infra,"food",cell,1,2,Product.BREAD,10,2,1,0,0);
        var care=new Offer(actor,infra,"care",cell,1,2,Product.TREATMENT,10,0,0,1.25f,40.5f);
        var list=new ArrayList<Entry>();
        try(var j=fresh()){
            for(var a:List.of(food,care,offer(actor,lot)))list.add(CounterReceipts.issue(j,a).orElseThrow());
        }
        try(var j=reopen()){for(var e:list)assertEquals(e,j.find(e.request()));}
    }
    @Test void incompletePurchaseKeepsPlayerAndLotFencedOnDisk()throws IOException{
        Entry a,b,c;
        try(var j=fresh()){
            a=CounterReceipts.issue(j,offer(actor,lot)).orElseThrow();
            b=CounterReceipts.issue(j,offer(actor,UUID.randomUUID())).orElseThrow();
            c=CounterReceipts.issue(j,offer(UUID.randomUUID(),lot)).orElseThrow();
            assertTrue(j.replace(a,claim(a)));
            assertFalse(j.replace(a,claim(a)));
        }
        try(var j=reopen()){
            assertEquals(List.of(claim(a)),j.interrupted());
            assertEquals(a.request(),j.pendingActor(actor).orElseThrow());
            assertEquals(a.request(),j.pendingLot(lot).orElseThrow());
            assertFalse(j.replace(b,claim(b)));
            assertFalse(j.replace(c,claim(c)));
            var done=new Entry(a.request(),a.offer(),Status.COMPLETED,1,Effects.ALL);
            assertFalse(j.replace(claim(a),done));
            effects.put(claim(a),Effects.DEBITED);
            assertFalse(j.replace(claim(a),done));
            assertFalse(j.replace(claim(a),new Entry(a.request(),a.offer(),Status.DECLINED,1,Effects.NONE)));
            effects.put(claim(a),Effects.ALL);
            assertTrue(j.replace(claim(a),done));
            assertFalse(j.replace(done,claim(done)));
        }
        try(var j=reopen()){
            assertEquals(Status.COMPLETED,j.find(a.request()).status());
            assertTrue(j.interrupted().isEmpty());
            assertTrue(j.pendingLot(lot).isEmpty());
            assertTrue(j.replace(c,claim(c)));
        }
    }
    @Test void ownerProofCanFinishInterruptedWorkWithoutRunningPaymentAgain()throws IOException{
        Entry a;
        try(var j=fresh()){
            a=CounterReceipts.issue(j,offer(actor,lot)).orElseThrow();
            assertEquals(Result.PENDING,CounterReceipts.run(j,a.request(),actor,infra,false,o->true,(o,e)->Result.COMPLETED));
        }
        try(var j=reopen()){
            assertEquals(Result.PENDING,CounterReceipts.run(j,a.request(),actor,infra,true,o->true,(o,e)->fail()));
            effects.put(claim(a),Effects.ALL);
            effects.put(new Entry(a.request(),a.offer(),Status.CLAIMED,2,Effects.ALL),Effects.ALL);
            assertEquals(Result.COMPLETED,CounterReceipts.run(j,a.request(),actor,infra,true,o->true,(o,e)->fail()));
        }
        try(var j=reopen()){
            assertEquals(Result.REPLAY,CounterReceipts.run(j,a.request(),actor,infra,false,o->true,(o,e)->fail()));
            assertEquals(Result.REJECTED,CounterReceipts.run(j,a.request(),UUID.randomUUID(),infra,false,o->true,(o,e)->fail()));
        }
    }
    @Test void mutatingTermsAndStaleAttemptsFail()throws IOException{
        try(var j=fresh()){
            var a=CounterReceipts.issue(j,offer(actor,lot)).orElseThrow();
            var changed=new Entry(a.request(),offer(actor,lot),Status.OFFERED,0,Effects.NONE);
            assertFalse(j.replace(changed,claim(a)));
            assertFalse(j.replace(a,claim(changed)));
            assertFalse(j.replace(a,claim(claim(a))));
            assertFalse(j.replace(a,new Entry(a.request(),a.offer(),Status.CLAIMED,1,Effects.ALL)));
            assertEquals(a,j.find(a.request()));
        }
    }
    @Test void modifiedOrTruncatedFileNeverReplacesAnExistingWorld()throws IOException{
        Head first;
        try(var j=fresh()){
            first=saved;
            CounterReceipts.issue(j,offer(actor,lot)).orElseThrow();
            assertThrows(java.nio.channels.OverlappingFileLockException.class,this::reopen);
        }
        assertThrows(FileAlreadyExistsException.class,this::fresh);
        assertThrows(IOException.class,()->SavedCounterJournal.reopen(path(),first,owner));
        assertThrows(IOException.class,()->SavedCounterJournal.reopen(path(),new Head(UUID.randomUUID(),infra,saved.sequence(),saved.digest()),owner));
        var bytes=Files.readAllBytes(path());
        for(int length:new int[]{0,51,52,54,bytes.length-1}){
            var bad=dir.resolve("broken"+length);
            Files.write(bad,Arrays.copyOf(bytes,length),StandardOpenOption.CREATE_NEW);
            assertThrows(IOException.class,()->SavedCounterJournal.reopen(bad,saved,owner));
            assertEquals(length,Files.size(bad));
        }
        bytes[85]^=1;
        var bad=dir.resolve("tampered");
        Files.write(bad,bytes,StandardOpenOption.CREATE_NEW);
        assertThrows(IOException.class,()->SavedCounterJournal.reopen(bad,saved,owner));
        assertArrayEquals(bytes,Files.readAllBytes(bad));
    }
    @Test void uncommittedTailCannotBeMistakenForAValidCheckpoint()throws IOException{
        try(var j=fresh()){
            publishing=false;
            assertThrows(UncheckedIOException.class,()->CounterReceipts.issue(j,offer(actor,lot)));
            assertThrows(IllegalStateException.class,j::interrupted);
        }
        assertThrows(IOException.class,this::reopen);
    }
    @Test void hotelTermsAndInterruptedClaimSurviveRealJournalReopen()throws IOException{
        var cell=new CityLifeState.Position(3,67,7);
        var one=new Offer(actor,infra,"inn",cell,2,19,Product.HOTEL_STAY,30,0,0,0,0,null,1);
        var three=new Offer(actor,infra,"inn",cell,2,19,Product.HOTEL_STAY,30,0,0,0,0,null,3);
        Entry a,b;
        try(var j=fresh()){
            a=CounterReceipts.issue(j,one).orElseThrow();
            b=CounterReceipts.issue(j,three).orElseThrow();
            assertTrue(j.replace(b,claim(b)));
        }
        var bytes=Files.readAllBytes(path());
        try(var j=reopen()){
            assertEquals(a,j.find(a.request()));
            assertEquals(claim(b),j.find(b.request()));
            assertEquals(b.request(),j.pendingActor(actor).orElseThrow());
            assertFalse(j.replace(a,claim(a)));
            assertEquals(Result.PENDING,CounterReceipts.run(j,b.request(),actor,infra,true,
                    (o,e)->fail("Unknown payment must not repeat rent")));
        }
        assertArrayEquals(bytes,Files.readAllBytes(path()));
        try(var j=reopen()){
            effects.put(claim(b),Effects.ALL);
            effects.put(new Entry(b.request(),three,Status.CLAIMED,2,Effects.ALL),Effects.ALL);
            assertEquals(Result.COMPLETED,CounterReceipts.run(j,b.request(),actor,infra,true,
                    (o,e)->fail("Confirmed stay must not repeat rent")));
        }
        try(var j=reopen()){
            assertEquals(3,j.find(b.request()).offer().nights());
            assertTrue(j.pendingActor(actor).isEmpty());
            assertEquals(Result.REPLAY,CounterReceipts.run(j,b.request(),actor,infra,false,
                    (o,e)->fail("Duplicate key")));
        }
    }
    @Test void dealershipKeepsExactTermsAndRejectsCounterAndIdentitySubstitutions()throws IOException {
        var cell=new CityLifeState.Position(3,65,7);
        var order=new VehicleOrder(UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),"garage",8,"city_car");
        var car=new Offer(actor,infra,"dealer",cell,1,2,Product.VEHICLE,1200,0,0,0,0,null,0,order);
        var wrong=new VehicleOrder(order.registration(),order.installation(),order.clerk(),"other",8,"city_car");
        Entry a;
        try(var j=fresh()){
            a=CounterReceipts.issue(j,car).orElseThrow();
            assertNotEquals(order.registration(),a.request());
            assertEquals(Result.REJECTED,CounterReceipts.run(j,a.request(),actor,infra,false,
                    (o,e)->fail("A hotel or food counter cannot complete a car")));
            assertEquals(Result.REJECTED,CounterReceipts.run(j,a.request(),UUID.randomUUID(),infra,false,
                    car::equals,(o,e)->fail("Wrong buyer")));
            assertEquals(Result.REJECTED,CounterReceipts.run(j,a.request(),actor,infra,false,
                    o->wrong.equals(o.vehicle()),(o,e)->fail("Wrong garage")));
            assertEquals(a,j.find(a.request()));
            assertEquals(Result.PENDING,CounterReceipts.run(j,a.request(),actor,infra,false,car::equals,
                    (o,e)->Result.COMPLETED));
        }
        try(var j=reopen()){
            var pending=j.find(a.request());
            assertEquals(Status.CLAIMED,pending.status());
            assertEquals(car,pending.offer());
            assertEquals(Result.PENDING,CounterReceipts.run(j,a.request(),actor,infra,false,car::equals,
                    (o,e)->fail("Do not buy twice")));
            assertEquals(Result.PENDING,CounterReceipts.run(j,a.request(),actor,infra,true,car::equals,
                    (o,e)->fail("Unknown evidence cannot pay again")));
            effects.put(pending,Effects.ALL);
            effects.put(new Entry(a.request(),car,Status.CLAIMED,2,Effects.ALL),Effects.ALL);
            assertEquals(Result.COMPLETED,CounterReceipts.run(j,a.request(),actor,infra,true,car::equals,
                    (o,e)->fail("Already registered")));
        }
        try(var j=reopen()){
            assertEquals(order,j.find(a.request()).offer().vehicle());
            assertEquals(Result.REPLAY,CounterReceipts.run(j,a.request(),actor,infra,false,car::equals,
                    (o,e)->fail("Repeated charge")));
        }
    }
}
