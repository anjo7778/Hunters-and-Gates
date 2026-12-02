package com.huntersandgates.families.sans;

import static com.huntersandgates.families.sans.ColossusRenewal.*;

public final class ColossusRecoveryChecks {
    private static int checks;
    private static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);checks++;}
    private static final class Mana {
        double current=1000,max=1000;int paid,calls;boolean deny;
        boolean spend(int percent){calls++;int n=debit(current,max,percent,25,1);if(n<0||deny)return false;current-=n;paid+=n;return true;}
    }
    public static void main(String[] args){
        var initial=ColossusRecovery.INITIAL;
        for(int i=1;i<=1000;i++){
            float f=i/1000f;var wounded=initial.observe(f);
            check(wounded.equals(ColossusRecovery.decode(wounded.encode()).orElseThrow()),"Exact fraction");
            check(wounded.equals(ColossusRecovery.decode("1:"+Float.toHexString(f)+":0").orElseThrow()),"Legacy wounded health migrates");
        }
        var dead=initial.observe(0);
        check(dead.defeated()&&dead.observe(.5f).equals(dead),"Stale observation cannot resurrect");
        check(ColossusRecovery.decode("1:0x0.0p0:1200").orElseThrow().equals(dead),"Old deadline gives no free health");
        check(dead.reconstructed().health()==.25f,"Paid reconstruction fraction");
        for(String bad:new String[]{"","3:0x1.0p0","2:NaN","2:1","2:-0x0.0p0","1:0x0.0p0:0","1:0x1.0p0:1"})check(ColossusRecovery.decode(bad).isEmpty(),"Invalid data denied");
        for(var priority:Priority.values())for(var beam:Beam.values())for(int reserve=0;reserve<=90;reserve++){
            var s=new Settings(false,true,reserve,priority,beam);check(Settings.decode(s.encode()).orElseThrow().equals(s),"Settings round trip");
        }
        var s=Settings.DEFAULT;var m=new Mana();var r=new ColossusRenewal();
        check(r.repair(1,0,s,m::spend)==0&&m.calls==0,"No charge at full health");
        check(r.repair(.5f,0,s,m::spend)==.05f&&m.paid==10,"1 percent pays up to 5 percent repair");
        check(r.repair(.5f,1,s,m::spend)==0&&m.calls==1,"No repeated repair");
        check(Math.abs(r.repair(.99f,40,s,m::spend)-.01f)<1e-6&&m.paid==20,"Partial repair never overfills");
        check(r.startAutomatic(41,s,m::spend)&&m.paid==200,"18 percent reconstruction debit");
        check(!r.startAutomatic(42,s,m::spend)&&m.paid==200,"No duplicate payment");
        check(r.repair(.1f,100,s,m::spend)==0&&!r.finish(120),"No heal or early respawn during reconstruction");
        check(r.finish(121)&&!r.finish(121),"Single use after four seconds");
        m.current=400;check(!r.startAutomatic(200,s,m::spend)&&!r.rebuilding(),"Reserve prevents reconstruction");
        m.current=1000;m.deny=true;check(!r.startAutomatic(201,s,m::spend)&&!r.rebuilding(),"Failed native debit cannot revive");
        m.deny=false;var off=new Settings(false,false,25,Priority.NORMAL,Beam.DISABLED);
        check(r.repair(.5f,300,off,m::spend)==0&&!r.startAutomatic(300,off,m::spend),"Owner can disable auto repair and reconstruction");
        int before=m.paid;check(r.startPaid(300)&&r.finish(380)&&m.paid==before,"Already paid native recast not double charged");
        check(!off.permitsBeam(true)&&!new Settings(true,true,0,Priority.HIGH,Beam.MANUAL).permitsBeam(false),"Beam policy");
        check(debit(50,1000,4,0,1)==40&&debit(49,1000,4,0,1)<0,"Preserve next upkeep");
        check(debit(430,1000,18,25,1)==180&&debit(429,1000,18,25,1)<0,"Preserve configured reserve");
        check(debit(Double.MAX_VALUE,Double.MAX_VALUE,18,0,1)<0&&debit(100,Double.NaN,1,0,1)<0,"Invalid native amount fails closed");
        System.out.println("Colossus mana reconstruction: "+checks+" checks passed");
    }
}
