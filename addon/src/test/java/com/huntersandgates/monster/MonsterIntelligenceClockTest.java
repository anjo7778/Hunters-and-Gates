package com.huntersandgates.monster;

import com.huntersandgates.evolution.time.*;
import com.huntersandgates.integration.WorldClockDomains;
import com.huntersandgates.monster.intelligence.group.ColonyIntelligence;
import com.huntersandgates.monster.intelligence.model.IntelligenceSettings;
import java.io.*;
import java.nio.ByteBuffer;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class MonsterIntelligenceClockTest {
    private static final MonsterSocietyState.Region HOME=new MonsterSocietyState.Region(0,0);
    private static final UUID ENEMY=new UUID(90,1), EVENT=new UUID(91,1);
    private static final IntelligenceSettings SETTINGS=IntelligenceSettings.defaults();
    private static void clock(MonsterSocietyState state,WorldClockDomains.LivingSample sample) {
        state.configureIntelligenceClock(sample.ecology().map(day->new ColonyIntelligence.Clock(sample.routines().elapsed().ticks(),day.day())));
    }
    private static byte[] encode(ColonyIntelligence ledger)throws IOException {
        var bytes=new ByteArrayOutputStream();ledger.write(new DataOutputStream(bytes));return bytes.toByteArray();
    }
    private static ColonyIntelligence decode(byte[] bytes,UUID colony,long day)throws IOException {
        var result=new ColonyIntelligence();var in=new DataInputStream(new ByteArrayInputStream(bytes));
        result.read(in,Map.of(colony,day));assertEquals(0,in.available());return result;
    }

    @Test void scaledAndPausedCalendarKeepsNativeObservationDeliveryAndRetention() {
        var state=new MonsterSocietyState(31,63);state.found(HOME,MonsterSocietyState.Species.GOBLIN,63);
        var lease=state.reservePresence(HOME).orElseThrow();var witness=state.presenceVitals(HOME).orElseThrow().individualId();
        long anchor=63*24_000L;
        var initial=LivingTimeState.create(31,anchor,0,new UUID(1,1));
        var active=initial.configure(0,LivingTimeSettings.defaults().withEnabled(true),anchor,0,new UUID(1,2));
        var position=active.position().advance(30_000,active.settings());
        var later=new LivingTimeState(31,active.epoch(),active.settingsRevision(),active.settings(),position,
                anchor+30_000,position.nativeDayTime(),LivingTimeState.PauseReason.NONE,active.ecology(),active.nativeBaseline());
        long now=later.lastGameTime();
        var sample=WorldClockDomains.livingTime(new WorldClockDomains.Elapsed(now),new WorldClockDomains.Solar(later.lastDayTime()),Optional.of(later));
        assertEquals(63,sample.ecology().orElseThrow().day());assertNotEquals(63,now/24_000);
        state.configureIntelligence(SETTINGS.withRetention(IntelligenceSettings.Retention.ENCOUNTER));clock(state,sample);
        for(int n=0;n<2;n++)assertTrue(state.reportPresenceKnowledge(HOME,lease.id(),witness,
                new ColonyIntelligence.Report(new UUID(91,n),witness,ENEMY,"attack:beam",now-10+n,90,true),now));
        assertTrue(state.preparingDefense(HOME,63));
        var knowledge=state.groupKnowledge(HOME,now).getFirst();
        assertEquals(now-9,knowledge.observedTick());assertEquals(now,knowledge.deliveredTick());assertEquals(63,knowledge.deliveredDay());
        byte[] original=state.encode();state=MonsterSocietyState.decode(original);assertArrayEquals(original,state.encode());
        state.configureIntelligence(SETTINGS.withRetention(IntelligenceSettings.Retention.ENCOUNTER));
        var paused=later.pause(LivingTimeState.PauseReason.EXTERNAL_TIME_CHANGE);
        long expired=now+1_201;
        var frozen=WorldClockDomains.livingTime(new WorldClockDomains.Elapsed(expired),new WorldClockDomains.Solar(later.lastDayTime()),Optional.of(paused));
        assertTrue(frozen.calendar().isEmpty());assertEquals(63,frozen.ecology().orElseThrow().day());clock(state,frozen);
        assertFalse(state.preparingDefense(HOME,63));assertTrue(state.groupKnowledge(HOME,expired).isEmpty());
        assertTrue(state.reportPresenceKnowledge(HOME,lease.id(),witness,
                new ColonyIntelligence.Report(new UUID(91,3),witness,ENEMY,"attack:beam",expired,90,true),expired));
        assertEquals(1,state.groupKnowledge(HOME,expired).getFirst().exposures());
        var current=state.encode();
        clock(state,WorldClockDomains.unavailableLivingTime(new WorldClockDomains.Elapsed(expired),new WorldClockDomains.Solar(later.lastDayTime())));
        assertFalse(state.reportPresenceKnowledge(HOME,lease.id(),witness,
                new ColonyIntelligence.Report(new UUID(91,4),witness,ENEMY,"attack:beam",expired,90,true),expired));
        assertFalse(state.preparingDefense(HOME,63));assertArrayEquals(current,state.encode(),"Unavailable authority cannot mutate or erase retained knowledge");
    }

    @Test void frozenEcologyDayDoesNotLetMessengerCarryLaterReports()throws IOException {
        var ledger=new ColonyIntelligence();UUID source=new UUID(20,1),destination=new UUID(20,2),witness=new UUID(21,1);
        assertTrue(ledger.record(source,new ColonyIntelligence.Report(new UUID(22,1),witness,ENEMY,"known:before",900,90,true),
                witness,ColonyIntelligence.Origin.LIVE_WITNESS,new ColonyIntelligence.Clock(950,63),SETTINGS));
        // Same frozen ecology date, but both an old observation delivered late and a new
        // observation arrive after the real departure tick. Neither belongs to the traveler.
        assertTrue(ledger.record(source,new ColonyIntelligence.Report(new UUID(22,2),witness,ENEMY,"delivered:after",900,90,true),
                witness,ColonyIntelligence.Origin.SHARED_CONTACT,new ColonyIntelligence.Clock(1_100,63),SETTINGS));
        assertTrue(ledger.record(source,new ColonyIntelligence.Report(new UUID(22,3),witness,ENEMY,"observed:after",1_100,90,true),
                witness,ColonyIntelligence.Origin.LIVE_WITNESS,new ColonyIntelligence.Clock(1_100,63),SETTINGS));
        ledger=decode(encode(ledger),source,63);
        assertEquals(1,ledger.share(source,destination,new ColonyIntelligence.Clock(1_200,63),63,1_000,SETTINGS));
        assertEquals("known:before",ledger.knowledge(destination,1_200,SETTINGS).getFirst().cue());
        assertEquals(0,ledger.share(source,destination,new ColonyIntelligence.Clock(1_201,63),63,1_000,SETTINGS));
    }

    @Test void elapsedCheckpointRejectsFutureReceiptsFactsAndBackwardsDelivery()throws IOException {
        var ledger=new ColonyIntelligence();UUID colony=new UUID(30,1),witness=new UUID(31,1);long now=9_000_000;
        var report=new ColonyIntelligence.Report(EVENT,witness,ENEMY,"attack:beam",now-10,90,true);
        assertFalse(ledger.record(colony,report,witness,ColonyIntelligence.Origin.LIVE_WITNESS,new ColonyIntelligence.Clock(now-11,2),SETTINGS));
        assertTrue(ledger.record(colony,report,witness,ColonyIntelligence.Origin.LIVE_WITNESS,new ColonyIntelligence.Clock(now,2),SETTINGS));
        byte[] bytes=encode(ledger);var restored=decode(bytes,colony,2);
        assertArrayEquals(bytes,encode(restored));assertTrue(restored.knowledge(colony,now-1,SETTINGS).isEmpty());
        assertFalse(restored.record(colony,report,witness,ColonyIntelligence.Origin.LIVE_WITNESS,new ColonyIntelligence.Clock(now,2),SETTINGS));
        assertFalse(restored.record(colony,new ColonyIntelligence.Report(new UUID(91,2),witness,ENEMY,"other",now-20,90,true),
                witness,ColonyIntelligence.Origin.LIVE_WITNESS,new ColonyIntelligence.Clock(now-1,2),SETTINGS));
        assertArrayEquals(bytes,encode(restored));
        int[] offsets={20,28,53,bytes.length-29,bytes.length-21,bytes.length-13};
        long[] invalid={now+1,now-1,now+1,now+1,3,now-11};
        for(int i=0;i<offsets.length;i++) {
            byte[] broken=bytes.clone();ByteBuffer.wrap(broken).putLong(offsets[i],invalid[i]);
            assertThrows(IllegalArgumentException.class,()->decode(broken,colony,2),"Corruption at byte "+offsets[i]);
        }
    }

    @Test void nativeDepartureSurvivesMissionTransitionsAndRestart()throws IOException {
        MonsterSocietyState state;
        try(var in=getClass().getResourceAsStream("/com/huntersandgates/monster/legacy-intelligence/schema11-both.bin")) {
            assertNotNull(in);state=MonsterSocietyState.decode(in.readAllBytes());
        }
        var old=state.expedition(HOME).orElseThrow();assertEquals(1_752_000,old.departureElapsedTick());
        MonsterExpeditions.Mission fresh=null;
        for(long day=74;day<=140&&fresh==null;day++) {
            long elapsed=9_000_000+day*1_000;
            state.configureIntelligenceClock(Optional.of(new ColonyIntelligence.Clock(elapsed,day)));
            while(state.completedDay()<day)state.advance(day,32);
            var current=state.expedition(HOME).orElseThrow();
            if(!current.id().equals(old.id())&&current.departed()==day) {
                fresh=current;assertEquals(elapsed,current.departureElapsedTick());
            }
        }
        assertNotNull(fresh,"An actual new paid mission must be observed");
        long departure=fresh.departureElapsedTick();UUID mission=fresh.id();
        state=MonsterSocietyState.decode(state.encode());
        for(int n=0;n<4;n++) {
            long day=state.completedDay()+1;
            state.configureIntelligenceClock(Optional.of(new ColonyIntelligence.Clock(departure+(n+1)*1_000,day)));
            while(state.completedDay()<day)state.advance(day,32);
            var current=state.expedition(HOME).orElseThrow();assertEquals(mission,current.id());assertEquals(departure,current.departureElapsedTick());
            state=MonsterSocietyState.decode(state.encode());
        }
    }
}
