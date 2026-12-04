package com.huntersandgates.monster;

import com.huntersandgates.society.EvolutionCombatMath;
import com.huntersandgates.society.EvolutionProgress;
import com.huntersandgates.test.ExceptionalObjectiveFixture;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class MonsterEvolutionTest {
    private static final MonsterSocietyState.Region HOME = new MonsterSocietyState.Region(0,0);
    private static MonsterSocietyState state() { return ExceptionalObjectiveFixture.mature(107, HOME); }
    private static UUID target(long n) { return new UUID(912,n); }
    private static void outcome(MonsterSocietyState state, MonsterPresences.Lease lease, UUID id, long n) {
        long tick = n * 3 + 1;
        assertTrue(state.objectives().observe(state, lease, id,
                new EliteObjectives.Observation(target(n), new EliteObjectives.Point(8,70,8), 25), tick));
        assertTrue(state.objectives().acceptedHit(state, lease, id, target(n), tick + 1));
        assertTrue(state.objectives().confirmedKill(state, lease, id, target(n), tick + 2));
    }
    @Test void inactiveWorldsKeepOriginalBytesAndAdoptionDoesNotPayOldVictories() {
        var state = state(); var lease = state.reservePresence(HOME).orElseThrow();
        UUID id = state.presenceVitals(HOME).orElseThrow().individualId();
        outcome(state,lease,id,1); byte[] before = state.encode();
        assertEquals(10,ByteBuffer.wrap(before).getInt());
        assertFalse(state.evolution().observe(state,lease,id,false)); assertArrayEquals(before,state.encode());
        assertTrue(state.evolution().observe(state,lease,id,true));
        assertEquals(BigInteger.ONE,state.evolution().individual(id).orElseThrow().progress().level());
        assertEquals(BigInteger.ZERO,state.evolution().individual(id).orElseThrow().progress().xp());
        assertFalse(state.evolution().consume(state,lease,id,true,125));
        assertEquals(11,ByteBuffer.wrap(state.encode()).getInt());
        assertArrayEquals(state.encode(),MonsterSocietyState.decode(state.encode()).encode());
    }
    @Test void nativeObjectiveReceiptsGrowPastOneHundredWithoutPlayerInputOrReplay() {
        var state = state(); var lease = state.reservePresence(HOME).orElseThrow();
        UUID id = state.presenceVitals(HOME).orElseThrow().individualId();
        state.evolution().observe(state,lease,id,true); var colony = state.colony(HOME);
        for (int n=1;n<=7_000;n++) {
            outcome(state,lease,id,n); assertTrue(state.evolution().consume(state,lease,id,true,125));
        }
        var grown = state.evolution().individual(id).orElseThrow();
        assertTrue(grown.progress().level().compareTo(BigInteger.valueOf(100))>0);
        assertEquals(7_000,grown.victories()); assertEquals(colony,state.colony(HOME));
        assertFalse(state.evolution().consume(state,lease,id,true,125));
        state = MonsterSocietyState.decode(state.encode());
        assertEquals(grown,state.evolution().individual(id).orElseThrow());
        assertFalse(state.evolution().consume(state,lease,id,true,125));
        assertTrue(state.settlePresence(HOME,lease.id(),true)); var next = state.reservePresence(HOME).orElseThrow();
        assertNotEquals(lease.id(),next.id());
        assertEquals(id,state.presenceVitals(HOME).orElseThrow().individualId());
        assertEquals(grown,state.evolution().individual(id).orElseThrow());
        assertFalse(state.evolution().observe(state,lease,id,true));
    }
    @Test void disabledAwardsAreConsumedWithoutBankingAndForeignCallbacksCannotEarn() {
        var state = state(); var lease = state.reservePresence(HOME).orElseThrow();
        UUID id = state.presenceVitals(HOME).orElseThrow().individualId();
        state.evolution().observe(state,lease,id,true); outcome(state,lease,id,1);
        assertFalse(state.evolution().consume(state,lease,UUID.randomUUID(),true,125));
        assertTrue(state.evolution().consume(state,lease,id,false,125));
        assertFalse(state.evolution().consume(state,lease,id,true,125));
        assertEquals(BigInteger.ZERO,state.evolution().individual(id).orElseThrow().progress().xp());
        outcome(state,lease,id,2); assertTrue(state.evolution().consume(state,lease,id,true,125));
        var earned = state.evolution().individual(id).orElseThrow().progress();
        state.evolution().observe(state,lease,id,false);
        assertEquals(earned,state.evolution().individual(id).orElseThrow().progress());
    }
    @Test void practicePaysActualSurplusAndCannotOverlapActiveBodiesOrRepeatADay() {
        var state = state(); var lease = state.reservePresence(HOME).orElseThrow();
        UUID id = state.presenceVitals(HOME).orElseThrow().individualId();
        state.evolution().observe(state,lease,id,true);
        while(state.completedDay()<64)state.advance(64,32,true);
        assertEquals(0,state.evolution().individual(id).orElseThrow().practices());
        state.settlePresence(HOME,lease.id(),true);
        var control = MonsterSocietyState.decode(state.encode());
        while(state.completedDay()<65)state.advance(65,32,true);
        while(control.completedDay()<65)control.advance(65,32,false);
        assertEquals(1,state.evolution().individual(id).orElseThrow().practices());
        assertEquals(1,control.colony(HOME).orElseThrow().stock()-state.colony(HOME).orElseThrow().stock());
        assertEquals(BigInteger.valueOf(30),state.evolution().individual(id).orElseThrow().progress().xp());
        byte[] paid=state.encode(); assertEquals(0,state.advance(65,32,true)); assertArrayEquals(paid,state.encode());
        assertArrayEquals(paid,MonsterSocietyState.decode(paid).encode());
    }
    @Test void woundsAndLackOfSurplusPreventPractice() {
        var state = state(); var lease = state.reservePresence(HOME).orElseThrow();
        UUID id = state.presenceVitals(HOME).orElseThrow().individualId();
        state.evolution().observe(state,lease,id,true);
        state.updatePresenceHealth(HOME,lease.id(),.2F); state.settlePresence(HOME,lease.id(),true);
        while(state.completedDay()<64)state.advance(64,32,true);
        assertEquals(0,state.evolution().individual(id).orElseThrow().practices());
        assertEquals(BigInteger.ZERO,state.evolution().individual(id).orElseThrow().progress().xp());
    }
    @Test void growthNormalizesRealCombatAndDoesNotOverflowAtExtremeLevels() {
        var grown=new EvolutionProgress(BigInteger.valueOf(400),BigInteger.ZERO,0);
        double scale=MonsterEvolution.strengthLog2(grown);
        var powerful=new EvolutionCombatMath.Scale(scale,scale);
        assertEquals(20,Math.pow(2,scale),1e-9);
        assertEquals(100,EvolutionCombatMath.damage(5,powerful,EvolutionCombatMath.Scale.IDENTITY),1e-4);
        assertEquals(.25,EvolutionCombatMath.damage(5,EvolutionCombatMath.Scale.IDENTITY,powerful),1e-5);
        var enormous=new EvolutionProgress(BigInteger.TEN.pow(3000),BigInteger.ZERO,0);
        double huge=MonsterEvolution.strengthLog2(enormous); assertTrue(Double.isFinite(huge));
        assertEquals(5,EvolutionCombatMath.damage(5,new EvolutionCombatMath.Scale(huge,huge),new EvolutionCombatMath.Scale(huge,huge)));
    }
    @Test void corruptTruncatedAndForeignProgressionRecordsFailClosed() {
        var state=state();var lease=state.reservePresence(HOME).orElseThrow();var id=state.presenceVitals(HOME).orElseThrow().individualId();
        int offset=state.encode().length;
        state.evolution().observe(state,lease,id,true);byte[] valid=state.encode();
        byte[] foreign=valid.clone();foreign[offset+4]^=1;
        assertThrows(IllegalArgumentException.class,()->MonsterSocietyState.decode(foreign));
        assertThrows(IllegalArgumentException.class,()->MonsterSocietyState.decode(Arrays.copyOf(valid,valid.length-1)));
        byte[] count=valid.clone();ByteBuffer.wrap(count).putInt(offset,Integer.MAX_VALUE);
        assertThrows(IllegalArgumentException.class,()->MonsterSocietyState.decode(count));
    }
}
