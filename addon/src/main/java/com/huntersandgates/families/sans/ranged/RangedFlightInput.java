package com.huntersandgates.families.sans.ranged;

import java.util.Objects;
import java.util.UUID;

/** Bounded steering intent only. Neither a cast nor motion/payment authority.
 * The existing original paid controller alone may own a channel. */
public final class RangedFlightInput {
    private static final UUID NIL=new UUID(0,0);
    private RangedFlightInput(){}
    public record Command(UUID session,UUID source,long sequence,float strafe,float forward,boolean jumping,boolean descending){
        public Command {
            Objects.requireNonNull(session);Objects.requireNonNull(source);
            if(session.equals(NIL)||source.equals(NIL)||sequence<1||!Float.isFinite(strafe)||!Float.isFinite(forward)
                    ||Math.abs(strafe)>1||Math.abs(forward)>1)throw new IllegalArgumentException("Bounded original source steering command required");
        }
    }
    public record Sample(long sequence,int receivedTick,float strafe,float forward,boolean jumping,boolean descending){}
    public static final Sample NEUTRAL=new Sample(0,-1,0,0,false,false);
    static final class Channel {
        private final UUID session,source;private Sample sample=NEUTRAL;private boolean closed;
        Channel(UUID session,UUID source){new Command(session,source,1,0,0,false,false);this.session=session;this.source=source;}
        boolean accept(Command command,int nativeTick){
            if(closed||command==null||nativeTick<0||!session.equals(command.session())||!source.equals(command.source())
                    ||command.sequence()<=sample.sequence()||nativeTick<=sample.receivedTick())return false;
            sample=new Sample(command.sequence(),nativeTick,command.strafe(),command.forward(),command.jumping(),command.descending());return true;
        }
        Sample current(int nativeTick){
            return !closed&&nativeTick>=sample.receivedTick()&&nativeTick>=0&&sample.receivedTick()>=0
                    &&(long)nativeTick-sample.receivedTick()<=4?sample:NEUTRAL;
        }
        void close(){closed=true;sample=NEUTRAL;}
    }
}
