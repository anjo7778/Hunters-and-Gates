package com.huntersandgates.families.sans;

public final class ColossusRecoveryChecks {
    private static int checks;
    private static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);checks++;}
    public static void main(String[] args){
        var initial=ColossusRecovery.INITIAL;
        check(initial.available(0)==1,"New player receives healthy body");
        for(int i=1;i<=1000;i++){
            float fraction=i/1000f;
            var wounded=initial.observe(fraction,100);
            var loaded=ColossusRecovery.decode(wounded.encode()).orElseThrow();
            check(wounded.equals(loaded),"Exact stored fraction");
            check(loaded.available(100000)==fraction,"Dismissal and time do not heal");
            check(loaded.observe(loaded.available(100000),100000).equals(loaded),"Repeated summon preserves health");
        }
        var defeated=initial.observe(0,100);
        check(defeated.available(1299)==0,"Cannot resummon immediately after defeat");
        check(defeated.available(1300)==.25f,"Partial recovery after world time deadline");
        check(defeated.observe(0,500).equals(defeated),"Duplicate defeat does not restart timer");
        check(defeated.observe(.5f,1000).equals(defeated),"Stale body cannot erase defeat lock");
        check(ColossusRecovery.decode(defeated.encode()).orElseThrow().available(1299)==0,"Reload preserves defeat lock");
        var recovered=defeated.observe(defeated.available(1300),1300);
        check(recovered.health()==.25f&&recovered.recoveryAt()==0,"Recovery consumed by admitted body");
        check(recovered.observe(0,1500).recoveryAt()==2700,"New defeat starts new deadline");
        for(String invalid:new String[]{"","2:0x1.0p0:0","1:NaN:0","1:0x1.0p0:1","1:0x0.0p0:0","1:-0x1.0p0:0","1:0x1.0p0:-1","1:1:0","1:0x1.0p1:0"})
            check(ColossusRecovery.decode(invalid).isEmpty(),"Unknown or malformed state denied");
        System.out.println("Colossus recovery: "+checks+" checks passed");
    }
}
