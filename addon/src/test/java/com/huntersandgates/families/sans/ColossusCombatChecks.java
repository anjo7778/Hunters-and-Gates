package com.huntersandgates.families.sans;

import java.util.*;
import static com.huntersandgates.families.sans.ColossusCombatController.*;

/** Dependency-free checks also invoked by the project's JUnit suite. */
public final class ColossusCombatChecks {
    private static final UUID A=new UUID(0,1),B=new UUID(0,2),C=new UUID(0,3),D=new UUID(0,4);
    private static int checks;
    private static final class Balance implements Mana {
        double current=1000,maximum=1000;
        int calls,total;boolean reject;
        public double current(){return current;}
        public double maximum(){return maximum;}
        public boolean spend(int amount){
            calls++;if(reject||amount<=0||amount>current)return false;
            current-=amount;total+=amount;return true;
        }
    }
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);checks++;}
    private static ColossusCombatController one(Balance mana){
        var controller=new ColossusCombatController();
        check(controller.admitPaid(A,1,0),"Paid single admission");
        controller.advance(0,Set.of(A),1,mana);return controller;
    }
    private static void through(ColossusCombatController c,Balance m,long from,long to,Set<UUID> live,int limit){
        for(long t=from;t<=to;t++)c.advance(t,live,limit,m);
    }
    private static void physical(){
        for(var attack:Attack.values())if(attack!=Attack.GASTER_BEAM){
            var m=new Balance();var c=one(m);
            var ticket=c.begin(A,attack,false,0,m).orElseThrow();
            check(c.begin(A,Attack.BITE,false,0,m).isEmpty(),"No overlapping windups");
            through(c,m,1,ticket.strikeTick,Set.of(A),1);
            int before=m.calls,paid=m.total;
            check(c.resolve(ticket,ticket.strikeTick,true,m),"Physical strike admitted: "+attack);
            check(m.calls==before&&m.total==paid,"Physical strike costs zero additional mana: "+attack);
            check(!c.resolve(ticket,ticket.strikeTick,true,m),"No double physical strike");
            check(c.begin(A,attack,true,ticket.strikeTick,m).isEmpty(),"Committed recovery remains");
        }
    }
    private static void upkeep(){
        var m=new Balance();var c=one(m);
        check(c.command(A,Command.HOLD,0),"Hold idle");
        for(long t=1;t<=3600;t++){
            m.current=m.maximum; // simulate replenishment by the external native owner
            check(c.advance(t,Set.of(A),1,m).isEmpty(),"Affordable summon has no fixed lifetime");
        }
        check(m.calls==180&&m.total==1800,"Idle upkeep exactly once per second for three minutes");
        c.advance(3600,Set.of(A),1,m);
        check(m.calls==180,"Duplicate tick cannot charge twice");
        m.current=0;
        check(c.advance(3601,Set.of(A),1,m).equals(List.of(A))&&c.size()==0,"Zero mana dismisses immediately");
    }
    private static void multiple(){
        var m=new Balance();var c=one(m);
        check(!c.admitPaid(B,1,0),"No extra body without earned limit");
        check(c.admitPaid(B,2,0)&&c.admitPaid(C,3,0)&&!c.admitPaid(D,3,0),"Earned limits and hard cap");
        check(!c.admitPaid(A,3,0),"Duplicate body rejected");
        through(c,m,1,19,Set.of(A,B,C),3);m.current=21;
        check(c.advance(20,Set.of(A,B,C),3,m).equals(List.of(C)),"Newest retires when combined upkeep is unaffordable");
        check(c.bodies().equals(List.of(A,B))&&m.total==20&&m.current==1,"Remaining bodies each paid upkeep");
        check(c.advance(21,Set.of(A,B),1,m).equals(List.of(B)),"Policy limit reduction retires newest");
    }
    private static void beams(){
        var m=new Balance();var c=one(m);m.current=100;
        var ticket=c.begin(A,Attack.GASTER_BEAM,false,0,m).orElseThrow();
        check(m.calls==0,"Telegraph does not pay twice");
        through(c,m,1,20,Set.of(A),1);
        check(c.resolve(ticket,20,true,m)&&m.total==50&&m.calls==2,"Beam pays 4% in addition to 1% upkeep");
        check(!c.resolve(ticket,20,true,m)&&m.total==50,"Beam ticket cannot be replayed");
        var low=new Balance();var failed=one(low);low.current=49;
        check(failed.begin(A,Attack.GASTER_BEAM,false,0,low).isEmpty(),"Beam preserves next upkeep reserve");
        low.current=100;var late=failed.begin(A,Attack.GASTER_BEAM,false,0,low).orElseThrow();
        through(failed,low,1,19,Set.of(A),1);low.current=30;failed.advance(20,Set.of(A),1,low);
        check(!failed.resolve(late,20,true,low)&&low.total==10,"Insufficient mana at fire denies beam without payment");
        var stagger=new Balance();var two=one(stagger);two.admitPaid(B,2,0);
        var first=two.begin(A,Attack.GASTER_BEAM,false,0,stagger).orElseThrow();
        check(two.begin(B,Attack.GASTER_BEAM,false,0,stagger).isEmpty(),"Simultaneous beams stagger");
        through(two,stagger,1,10,Set.of(A,B),2);var second=two.begin(B,Attack.GASTER_BEAM,false,10,stagger).orElseThrow();
        through(two,stagger,11,20,Set.of(A,B),2);check(two.resolve(first,20,true,stagger),"First paid beam");
        through(two,stagger,21,30,Set.of(A,B),2);check(two.resolve(second,30,true,stagger)&&stagger.total==100,"Second paid beam");
    }
    private static void commandsAndCleanup(){
        var m=new Balance();var c=one(m);
        var old=c.begin(A,Attack.CLAW,false,0,m).orElseThrow();
        check(c.command(A,Command.HOLD,0)&&c.begin(A,Attack.BITE,false,0,m).isEmpty(),"Hold cancels pending attacks");
        through(c,m,1,8,Set.of(A),1);check(!c.resolve(old,8,true,m),"Canceled ticket cannot hit");
        check(c.command(A,Command.FOLLOW,8)&&c.begin(A,Attack.CLAW,true,8,m).isEmpty(),"Commands do not reset recovery");
        check(c.dismiss(A)&&c.admitPaid(B,1,8),"Replacement admitted after external payment");
        through(c,m,9,18,Set.of(B),1);check(c.begin(B,Attack.CLAW,false,18,m).isEmpty(),"Replacement inherits slot cooldown");
        check(c.command(B,Command.RIDE,18)&&c.begin(B,Attack.BITE,false,18,m).isEmpty(),"Riding disables autonomous strikes");
        var manual=c.begin(B,Attack.BITE,true,18,m).orElseThrow();
        through(c,m,19,30,Set.of(B),1);check(!c.resolve(manual,30,false,m),"Invalid geometry cannot hit");
        check(c.advance(31,Set.of(),1,m).equals(List.of(B)),"Invalid body/lease retires");
        var missed=new Balance();var other=one(missed);
        check(other.advance(40,Set.of(A),1,missed).equals(List.of(A))&&missed.calls==0,"Missing an entire upkeep interval cannot grant free catch-up");
        var denied=new Balance();var bad=one(denied);denied.reject=true;
        through(bad,denied,1,19,Set.of(A),1);
        check(bad.advance(20,Set.of(A),1,denied).equals(List.of(A))&&denied.calls==1,"Rejected native payment fails closed");
    }
    private static void numeric(){
        check(cost(1000,1)==10&&cost(1000,4)==40&&cost(1000,0)==0,"Percent amounts");
        check(cost(1,1)==1&&cost(101,1)==2,"Conservative integer rounding");
        check(cost(Double.NaN,1)==-1&&cost(Double.POSITIVE_INFINITY,1)==-1&&cost(Double.MAX_VALUE,4)==-1,"Invalid or unrepresentable native debit denied");
        var m=new Balance();var c=one(m);m.maximum=Double.NaN;
        check(c.advance(1,Set.of(A),1,m).equals(List.of(A)),"Invalid native maximum fails closed");
    }
    public static void main(String[] args){
        checks=0;physical();upkeep();multiple();beams();commandsAndCleanup();numeric();
        System.out.println("Colossus combat controller: "+checks+" checks passed");
    }
}
