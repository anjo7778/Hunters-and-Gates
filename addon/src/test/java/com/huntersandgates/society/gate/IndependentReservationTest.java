package com.huntersandgates.society.gate;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class IndependentReservationTest {
    private final UUID group=new UUID(1,1),gate=new UUID(2,1),next=new UUID(1,2);
    private final UUID a=new UUID(3,1),b=new UUID(3,2),c=new UUID(3,3);
    private final String digest="ab".repeat(32);
    private final IndependentReservation pin=new IndependentReservation(group,digest,gate,List.of(b,c,a));
    @Test void canonicalOrderAndOldReadOnlyPin() {
        assertEquals(List.of(a,b,c),pin.party());
        assertEquals(pin,IndependentReservation.read(pin.encode()).orElseThrow());
        assertTrue(pin.matches(group+"/"+digest));
        assertTrue(IndependentReservation.read(pin.legacy()).isEmpty());
        assertFalse(pin.matches(next+"/"+digest));
        assertFalse(pin.matches(new IndependentReservation(group,digest,gate,List.of(a,b,next)).encode()));
    }
    @Test void cannotInferWhoOwnedCorruptOrAmbiguousPins() {
        for (String text:List.of("",pin.encode()+"/",pin.encode().replace(c.toString(),a.toString()),
                pin.encode().replace(digest,"x".repeat(64)),pin.encode().substring(1),pin.encode().toUpperCase(Locale.ROOT),
                pin.encode().replace(c.toString(),next.toString())))
            assertTrue(IndependentReservation.read(text).isEmpty(),text);
        assertThrows(IllegalArgumentException.class,()->new IndependentReservation(group,digest,gate,List.of(a,a,c)));
    }
    @Test void replacementRequiresThisSiteANewGroupAndExplicitCancellation() {
        assertFalse(pin.replaceable(gate,next,p->false));
        assertFalse(pin.replaceable(gate,group,p->fail("replay")));
        assertFalse(pin.replaceable(next,next,p->fail("foreign gate")));
        assertTrue(pin.replaceable(gate,next,p->p.equals(pin)));
    }
}
