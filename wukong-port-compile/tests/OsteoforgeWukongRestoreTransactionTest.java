package com.huntersandgates.families.sans;

import java.util.Optional;
import static com.huntersandgates.families.sans.OsteoforgeWukongRestoreTransaction.Result;

public final class OsteoforgeWukongRestoreTransactionTest {
    private record State(int stance,int focus,int timer){}
    private static final State BEFORE=new State(0,2,77),TARGET=new State(3,4,123);
    private static int checks;
    private static void check(boolean value){if(!value)throw new AssertionError("check "+(checks+1));checks++;}
    private static final class Fake implements OsteoforgeWukongRestoreTransaction.Port<State>{
        State live=BEFORE;boolean authorized=true,allow=true,empty=false;int applies;
        int targetFault,rollbackFault;
        public boolean bound(){return authorized;}
        public Optional<State> capture(){return empty?Optional.empty():Optional.of(live);}
        public boolean admissible(State before,State target){return allow;}
        public boolean apply(State target){
            applies++;int fault=applies==1?targetFault:rollbackFault;
            live=target;
            switch(fault){
                case 1: return false;
                case 2: throw new IllegalStateException("after mutation");
                case 3: live=new State(target.stance(),0,0);return true;
                case 4: authorized=false;return true;
                case 5: throw new NoClassDefFoundError("native dependency");
                default: return true;
            }
        }
    }
    public static void main(String[] args){
        check(OsteoforgeWukongRestoreTransaction.run(null,TARGET)==Result.DENIED);
        for(int fault=0;fault<=5;fault++)for(int rollback=0;rollback<=5;rollback++){
            Fake f=new Fake();f.targetFault=fault;f.rollbackFault=rollback;
            Result actual=OsteoforgeWukongRestoreTransaction.run(f,TARGET);
            Result expected=fault==0?Result.RESTORED:fault==4||rollback!=0?Result.RETIRE_REQUIRED:Result.ROLLED_BACK;
            check(actual==expected);
            if(actual==Result.RESTORED)check(f.live.equals(TARGET)&&f.applies==1);
            if(actual==Result.ROLLED_BACK)check(f.live.equals(BEFORE)&&f.applies==2);
            if(fault==4)check(f.applies==1);
        }
        Fake f=new Fake();f.authorized=false;check(OsteoforgeWukongRestoreTransaction.run(f,TARGET)==Result.DENIED&&f.applies==0);
        f=new Fake();f.allow=false;check(OsteoforgeWukongRestoreTransaction.run(f,TARGET)==Result.DENIED&&f.applies==0);
        f=new Fake();f.empty=true;check(OsteoforgeWukongRestoreTransaction.run(f,TARGET)==Result.DENIED&&f.applies==0);
        f=new Fake();check(OsteoforgeWukongRestoreTransaction.run(f,BEFORE)==Result.RESTORED&&f.applies==0);
        System.out.println("Wukong restoration transaction checks: "+checks);
    }
}
