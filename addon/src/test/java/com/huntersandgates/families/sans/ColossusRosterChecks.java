package com.huntersandgates.families.sans;

import java.util.*;

public final class ColossusRosterChecks {
    private static int count;
    private static void check(boolean good,String message){if(!good)throw new AssertionError(message);count++;}
    private static UUID target(int n){return new UUID(1,n);}
    public static void main(String[] args){
        for(int i=0;i<=1000;i++){
            var old=new ColossusRecovery(i/1000f);var migrated=ColossusRoster.decode(old.encode()).orElseThrow();
            check(migrated.earned()==1&&migrated.slots().getFirst().equals(old),"Legacy health migration");
            var roster=migrated.certify(2).change(1,new ColossusRecovery(.4f)).certify(3).change(2,new ColossusRecovery(0));
            check(ColossusRoster.decode(roster.encode()).orElseThrow().equals(roster),"Independent slots roundtrip");
            check(roster.limit(false)==1&&roster.limit(true)==3,"Transcendence required");
            check(roster.slots().getFirst().equals(old)&&roster.slots().get(1).health()==.4f&&roster.slots().get(2).defeated(),"Independent state");
        }
        for(String bad:List.of("4:3:0:0:0","3:4:0x1.0p0:0x1.0p0:0x1.0p0","3:1:NaN:0x1.0p0:0x1.0p0","3:1:0x1.0p0:0x1.0p0","3:1:-0x0.0p0:0x1.0p0:0x1.0p0"))
            check(ColossusRoster.decode(bad).isEmpty(),"Bad data refused");
        var one=new ColossusMastery(1);
        for(int i=0;i<300;i++)check(!one.upkeep(Set.of(0),Set.of(0),20L*i),"No idle progress");
        check(!one.strike(0,target(1),6000,0),"Zero damage denied");
        for(int i=0;i<60;i++){
            long tick=6000+20L*i;
            check(one.strike(0,target(i%3),tick,1),"Confirmed strike");
            check(!one.strike(0,target(99),tick,1),"No duplicate hit");
            check(one.upkeep(Set.of(0),Set.of(0),tick),"Paid combat second");
            check(!one.upkeep(Set.of(0),Set.of(0),tick),"No duplicate payment witness");
            check(one.complete()==(i==59),"Single threshold");
        }
        var two=new ColossusMastery(2);
        for(int i=0;i<120;i++){
            long tick=20L*i;
            two.strike(0,target(i%5),tick,1);
            check(!two.upkeep(Set.of(0),Set.of(0),tick),"Single body cannot certify two");
        }
        check(!two.complete(),"No third unlock from single dragon");
        var both=new ColossusMastery(2);
        for(int i=0;i<120;i++){
            long tick=20L*i;
            both.strike(0,target(i%5),tick,1);both.strike(1,target((i+1)%5),tick,1);
            check(both.upkeep(Set.of(0),Set.of(0,1),tick),"First exact debit");
            check(!both.complete(),"Cannot count one dragon twice");
            check(both.upkeep(Set.of(1),Set.of(0,1),tick+4),"Second exact debit");
            check(both.complete()==(i==119),"Dual threshold");
        }
        System.out.println("Colossus roster and mastery: "+count+" checks passed");
    }
}
