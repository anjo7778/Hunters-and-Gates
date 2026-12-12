package com.huntersandgates.monarch.input;

import java.util.UUID;

/** Validated intent data; conveys no gameplay or funding authority. */
public record MonarchInputCommand(UUID session,long sequence,int position,int kind,long gesture) {
    public MonarchInputCommand {
        if(session==null||session.getMostSignificantBits()==0&&session.getLeastSignificantBits()==0
                ||sequence<1||gesture<1||position<1||position>12
                ||kind<0||kind>=MonarchInputArbiter.Kind.values().length)
            throw new IllegalArgumentException("Invalid bounded Monarch input");
    }
    public MonarchInputArbiter.Action action(){return MonarchInputArbiter.Action.values()[position-1];}
    public MonarchInputArbiter.Kind intent(){return MonarchInputArbiter.Kind.values()[kind];}
}
