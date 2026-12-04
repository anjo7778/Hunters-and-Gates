package com.huntersandgates.monster;

import com.huntersandgates.test.ExceptionalObjectiveFixture;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.monster.EliteObjectives.*;

final class EliteObjectivesTest {
    private static final MonsterSocietyState.Region HOME=new MonsterSocietyState.Region(0,0);
    private static UUID victim(int n){return new UUID(75,n);}
    private static Observation seen(int n,double distance){return new Observation(victim(n),new Point(8,70,8),distance);}
    private static MonsterSocietyState mature(){return ExceptionalObjectiveFixture.mature(107,HOME);}
    private static void advance(MonsterSocietyState state,long day){while(state.completedDay()<day)assertTrue(state.advance(day,32)>0);}

    @Test void schemaNineMigrationRetainsEveryExistingOwnerWithoutInventingGoals(){
        var state=mature();var before=state.encode();
        assertEquals(0,ByteBuffer.wrap(before,before.length-4,4).getInt());
        assertEquals(0,ByteBuffer.wrap(before,before.length-8,4).getInt());
        byte[] nine=Arrays.copyOf(before,before.length-8);ByteBuffer.wrap(nine).putInt(9);
        var migrated=MonsterSocietyState.decode(nine);
        assertEquals(0,migrated.objectives().individuals());
        assertEquals(state.colony(HOME),migrated.colony(HOME));
        assertEquals(state.eliteHistory(HOME),migrated.eliteHistory(HOME));
        assertEquals(state.settlement(HOME),migrated.settlement(HOME));
        assertEquals(state.campaign(HOME),migrated.campaign(HOME));
        assertArrayEquals(before,migrated.encode());
        byte[] future=nine.clone();ByteBuffer.wrap(future).putInt(12);
        assertThrows(IllegalArgumentException.class,()->MonsterSocietyState.decode(future));
    }

    @Test void personalTargetSurvivesLeaseAndCheckpointWithoutChangingCampaignOrPopulation(){
        var state=mature();var id=state.elite(HOME).orElseThrow().id();
        var campaign=state.campaign(HOME);var initial=state.summary().population();
        var lease=state.reservePresence(HOME).orElseThrow();var paid=state.colony(HOME).orElseThrow();
        assertTrue(state.objectives().observe(state,lease,id,seen(1,225),100));
        var first=state.objectives().current(id).orElseThrow();
        assertEquals(Goal.PURSUE_INTRUDER,first.goal());
        assertEquals(campaign,state.campaign(HOME));
        assertEquals(paid,state.colony(HOME).orElseThrow());
        assertTrue(state.objectives().observe(state,lease,id,null,101));
        assertEquals(Status.SUSPENDED,state.objectives().current(id).orElseThrow().status());
        assertEquals(225,state.objectives().current(id).orElseThrow().closestDistanceSquared());
        assertTrue(state.objectives().observe(state,lease,id,seen(1,81),120));
        assertEquals(81,state.objectives().current(id).orElseThrow().closestDistanceSquared());
        assertTrue(state.settlePresence(HOME,lease.id(),true));
        state=MonsterSocietyState.decode(state.encode());
        assertEquals(Status.SUSPENDED,state.objectives().current(id).orElseThrow().status());
        var next=state.reservePresence(HOME).orElseThrow();
        assertNotEquals(lease.id(),next.id());
        assertFalse(state.objectives().confirmedKill(state,lease,id,victim(1),121));
        assertFalse(state.objectives().observe(state,next,UUID.randomUUID(),seen(2,9),121));
        assertTrue(state.objectives().observe(state,next,id,seen(1,16),122));
        assertEquals(first.sequence(),state.objectives().current(id).orElseThrow().sequence());
        assertEquals(initial,state.summary().population());
        assertEquals(campaign,state.campaign(HOME));
        assertArrayEquals(state.encode(),MonsterSocietyState.decode(state.encode()).encode());
    }

    @Test void elapsedTimeMissingTargetsAndForeignCallbacksCannotManufactureVictory(){
        var state=mature();var id=state.elite(HOME).orElseThrow().id();var lease=state.reservePresence(HOME).orElseThrow();
        assertTrue(state.objectives().observe(state,lease,id,seen(1,225),10));
        var original=state.objectives().current(id).orElseThrow();
        assertFalse(state.objectives().confirmedKill(state,lease,id,victim(2),11));
        assertFalse(state.objectives().acceptedHit(state,lease,id,victim(2),11));
        assertTrue(state.objectives().observe(state,lease,id,null,1_210));
        var expired=state.objectives().current(id).orElseThrow();
        assertEquals(Status.ABANDONED,expired.status());
        assertEquals(0,expired.acceptedHits());assertEquals(original.closestDistanceSquared(),expired.closestDistanceSquared());
        assertFalse(state.objectives().confirmedKill(state,lease,id,victim(1),1_211));
        assertTrue(state.objectives().history(id).isEmpty());
        assertEquals(0,MonsterSocietyState.decode(state.encode()).objectives().current(id).orElseThrow().acceptedHits());
    }

    @Test void actualOutcomeIsIdempotentAndPerIndividualHistoryIsBounded(){
        var state=mature();var id=state.elite(HOME).orElseThrow().id();var lease=state.reservePresence(HOME).orElseThrow();
        var paid=state.colony(HOME).orElseThrow();long now=100;
        for(int n=1;n<=7;n++){
            assertTrue(state.objectives().observe(state,lease,id,seen(n,100),now++));
            assertTrue(state.objectives().acceptedHit(state,lease,id,victim(n),now));
            assertFalse(state.objectives().acceptedHit(state,lease,id,victim(n),now++));
            assertTrue(state.objectives().confirmedKill(state,lease,id,victim(n),now));
            assertFalse(state.objectives().confirmedKill(state,lease,id,victim(n),now++));
            assertFalse(state.objectives().observe(state,lease,id,seen(n,1),now++));
            state=MonsterSocietyState.decode(state.encode());
        }
        assertEquals(1,state.objectives().individuals());assertEquals(MAX_HISTORY,state.objectives().history(id).size());
        assertEquals(7,state.objectives().current(id).orElseThrow().sequence());
        assertTrue(state.objectives().history(id).stream().allMatch(p->p.status()==Status.COMPLETED&&p.acceptedHits()==1));
        assertEquals(paid,state.colony(HOME).orElseThrow(),"An objective result owns no stock, rank, reward or replacement population");
    }

    @Test void recoveryUsesActualWoundsAndExistingPaidHealingAcrossPhysicalRelease(){
        var state=mature();var id=state.elite(HOME).orElseThrow().id();var lease=state.reservePresence(HOME).orElseThrow();
        assertTrue(state.objectives().observe(state,lease,id,seen(1,100),100));
        assertTrue(state.updatePresenceHealth(HOME,lease.id(),.3F));
        var stock=state.colony(HOME).orElseThrow().stock();
        assertTrue(state.objectives().observe(state,lease,id,seen(1,49),101));
        assertEquals(Goal.RECOVER,state.objectives().current(id).orElseThrow().goal());
        assertEquals(Status.ABANDONED,state.objectives().history(id).getLast().status());
        assertEquals(stock,state.colony(HOME).orElseThrow().stock());assertEquals(.3F,state.presenceHealth(HOME));
        var healthy=MonsterSocietyState.decode(state.encode());
        assertTrue(healthy.updatePresenceHealth(HOME,lease.id(),1));
        assertTrue(state.settlePresence(HOME,lease.id(),true));assertTrue(healthy.settlePresence(HOME,lease.id(),true));
        advance(state,69);advance(healthy,69);
        assertEquals(6,healthy.colony(HOME).orElseThrow().stock()-state.colony(HOME).orElseThrow().stock(),
                "Six real recovery days each consumed one original surplus supply");
        assertEquals(Status.SUSPENDED,state.objectives().current(id).orElseThrow().status(),"Time alone did not complete the goal");
        state=MonsterSocietyState.decode(state.encode());var next=state.reservePresence(HOME).orElseThrow();
        assertTrue(state.presenceHealth(HOME)>=.85F);
        assertTrue(state.objectives().observe(state,next,id,null,200));
        assertEquals(Status.COMPLETED,state.objectives().current(id).orElseThrow().status());
        assertEquals(0,state.objectives().current(id).orElseThrow().acceptedHits());
    }

    @Test void nativeDeathAndCoreCollapseKeepTheirOriginalConservationAndRetirePlans(){
        var state=mature();var id=state.elite(HOME).orElseThrow().id();int population=state.summary().population();
        var lease=state.reservePresence(HOME).orElseThrow();assertTrue(state.objectives().observe(state,lease,id,seen(1,25),10));
        var before=state.encode();
        assertTrue(state.settlePresence(HOME,lease.id(),false));assertFalse(state.settlePresence(HOME,lease.id(),false));
        assertEquals(Status.FALLEN,state.objectives().current(id).orElseThrow().status());
        assertEquals(population-1,state.summary().population());assertFalse(state.elite(HOME).orElseThrow().alive());
        state=MonsterSocietyState.decode(state.encode());assertEquals(0,state.recoverPresences());
        var collapsed=MonsterSocietyState.decode(before);var core=collapsed.settlement(HOME).orElseThrow();
        assertTrue(collapsed.damageSettlement(HOME,core.id(),core.maxIntegrity(),collapsed.completedDay()));
        assertEquals(Status.ABANDONED,collapsed.objectives().current(id).orElseThrow().status());
        assertTrue(collapsed.settlePresence(HOME,lease.id(),true));
        assertEquals(population-1,collapsed.summary().population()+collapsed.dispersedSurvivors());
        assertTrue(collapsed.campaigns().diaspora().stream().anyMatch(d->id.equals(d.exceptionalSurvivor())));
        assertTrue(MonsterSocietyState.decode(collapsed.encode()).elite(HOME).orElseThrow().alive());
    }

    @Test void malformedDuplicateForeignAndTruncatedPlanRecordsFailClosed(){
        var state=mature();var id=state.elite(HOME).orElseThrow().id();var lease=state.reservePresence(HOME).orElseThrow();
        int offset=state.encode().length-4;
        assertTrue(state.objectives().observe(state,lease,id,seen(1,25),10));
        assertTrue(state.objectives().acceptedHit(state,lease,id,victim(1),11));
        byte[] valid=state.encode();
        byte[] hit=valid.clone();ByteBuffer.wrap(hit).putInt(hit.length-12,MAX_HITS+1);
        assertThrows(IllegalArgumentException.class,()->MonsterSocietyState.decode(hit));
        byte[] record=Arrays.copyOfRange(valid,offset+4,valid.length);
        byte[] duplicate=Arrays.copyOf(valid,valid.length+record.length);
        ByteBuffer.wrap(duplicate).putInt(offset,2);System.arraycopy(record,0,duplicate,valid.length,record.length);
        assertThrows(IllegalArgumentException.class,()->MonsterSocietyState.decode(duplicate));
        byte[] foreign=valid.clone();foreign[offset+5]^=1;
        assertThrows(IllegalArgumentException.class,()->MonsterSocietyState.decode(foreign));
        assertThrows(IllegalArgumentException.class,()->MonsterSocietyState.decode(Arrays.copyOf(valid,valid.length-1)));
        assertArrayEquals(valid,MonsterSocietyState.decode(valid).encode());
    }
}
