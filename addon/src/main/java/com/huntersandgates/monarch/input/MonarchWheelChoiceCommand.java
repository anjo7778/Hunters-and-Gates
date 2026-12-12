package com.huntersandgates.monarch.input;

import java.util.UUID;

/** A single settings edit on release of an already admitted wheel. Field and
 * value are interpreted by the current server profile; neither is an ability,
 * target, stage, payment or permission to execute gameplay. */
public record MonarchWheelChoiceCommand(UUID session,long sequence,int position,long gesture,
        long expectedRevision,int field,long value) {
    public MonarchWheelChoiceCommand {
        if(session==null||session.equals(new UUID(0,0))||sequence<1||gesture<1
                ||!wheel(position)||expectedRevision<0||field<0||field>63
                ||value<0||value>9_007_199_254_740_991L)
            throw new IllegalArgumentException("Invalid bounded Monarch wheel selection");
    }
    private static boolean wheel(int position){
        return position==2||position==3||position==7||position==8||position==10||position==11;
    }
    public MonarchInputArbiter.Action action(){return MonarchInputArbiter.Action.values()[position-1];}
}
