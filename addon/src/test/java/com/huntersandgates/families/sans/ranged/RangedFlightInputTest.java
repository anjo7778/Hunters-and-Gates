package com.huntersandgates.families.sans.ranged;
import static org.junit.jupiter.api.Assertions.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Pure stream controls only; no packet/native/physical or funding proof. */
final class RangedFlightInputTest {
    final UUID session=UUID.fromString("00000000-0000-0000-0000-000000000001"),source=UUID.fromString("00000000-0000-0000-0000-000000000002");
    RangedFlightInput.Command command(long sequence){return new RangedFlightInput.Command(session,source,sequence,.5f,-1,true,false);}
    @Test void genuineEpochIntentRemainsDataAndExpiresOnNativeClock(){
        var channel=new RangedFlightInput.Channel(session,source);assertEquals(RangedFlightInput.NEUTRAL,channel.current(10));
        assertTrue(channel.accept(command(1),10));assertEquals(.5f,channel.current(10).strafe());assertTrue(channel.current(14).jumping());
        assertEquals(RangedFlightInput.NEUTRAL,channel.current(15));assertEquals(RangedFlightInput.NEUTRAL,channel.current(9));
    }
    @Test void sourceAndOriginalSessionCannotTransfer(){
        var channel=new RangedFlightInput.Channel(session,source);
        assertFalse(channel.accept(new RangedFlightInput.Command(source,session,1,0,0,false,false),10));
        assertEquals(RangedFlightInput.NEUTRAL,channel.current(10));
    }
    @Test void replaySameTickFloodAndBackwardClockCannotReplaceOriginalSample(){
        var channel=new RangedFlightInput.Channel(session,source);assertTrue(channel.accept(command(10),100));var first=channel.current(100);
        assertFalse(channel.accept(command(10),101));assertFalse(channel.accept(command(9),102));assertFalse(channel.accept(command(11),100));
        assertFalse(channel.accept(command(12),99));assertEquals(first,channel.current(101));
        assertTrue(channel.accept(command(11),101));assertEquals(11,channel.current(101).sequence());
    }
    @Test void retiredStreamCannotReviveOrReusePriorInput(){
        var channel=new RangedFlightInput.Channel(session,source);assertTrue(channel.accept(command(1),10));channel.close();
        assertEquals(RangedFlightInput.NEUTRAL,channel.current(10));assertFalse(channel.accept(command(2),11));
    }
    @Test void nonfiniteUnboundedOrInvalidEpochCommandsAreRejected(){
        assertThrows(IllegalArgumentException.class,()->new RangedFlightInput.Command(session,source,0,0,0,false,false));
        assertThrows(IllegalArgumentException.class,()->new RangedFlightInput.Command(session,source,1,Float.NaN,0,false,false));
        assertThrows(IllegalArgumentException.class,()->new RangedFlightInput.Command(session,source,1,0,Float.POSITIVE_INFINITY,false,false));
        assertThrows(IllegalArgumentException.class,()->new RangedFlightInput.Command(session,source,1,1.01f,0,false,false));
        assertThrows(IllegalArgumentException.class,()->new RangedFlightInput.Command(new UUID(0,0),source,1,0,0,false,false));
        var channel=new RangedFlightInput.Channel(session,source);assertFalse(channel.accept(command(1),-1));
    }
    @Test void neutralReleaseReplacesARealHeldDirectionAndLargeNativeTickDoesNotOverflowTtl(){
        var channel=new RangedFlightInput.Channel(session,source);assertTrue(channel.accept(command(1),Integer.MAX_VALUE-4));
        assertTrue(channel.accept(new RangedFlightInput.Command(session,source,2,0,0,false,false),Integer.MAX_VALUE-3));
        var sample=channel.current(Integer.MAX_VALUE);assertEquals(0,sample.strafe());assertEquals(0,sample.forward());assertFalse(sample.jumping());
        assertEquals(RangedFlightInput.NEUTRAL,channel.current(Integer.MIN_VALUE));
    }
}
