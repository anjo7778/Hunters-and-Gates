package com.huntersandgates.families.sans;

import java.util.Arrays;
import static com.huntersandgates.families.sans.OsteoforgeEscrowRules.*;

public final class OsteoforgeEscrowRulesChecks {
    private static int checks;
    private static void check(boolean yes){if(!yes)throw new AssertionError("Check "+checks);checks++;}
    private static Slot[] inventory(Slot state){var slots=new Slot[MAIN_SLOTS];Arrays.fill(slots,state);return slots;}
    public static void main(String[] args){
        for(int home=0;home<9;home++){
            var full=inventory(Slot.OTHER);
            check(recover(Phase.HELD,home,-1,false,full).action()==Action.WAIT);
            check(recover(Phase.HELD,home,-1,true,full).action()==Action.FINISH);
            full[home]=Slot.ORIGINAL;
            check(recover(Phase.PREPARED,home,-1,false,full).action()==Action.FINISH);
            // A separate identical real item must never be mistaken for the
            // original in HELD state: the displaced stack remains owed.
            check(recover(Phase.HELD,home,-1,false,full).action()==Action.WAIT);
            full[home]=Slot.MANIFESTED;
            check(recover(Phase.HELD,home,-1,false,full).equals(new Decision(Action.PLACE,home)));
            for(int free=0;free<MAIN_SLOTS;free++){
                var slots=inventory(Slot.OTHER);slots[free]=Slot.EMPTY;
                check(recover(Phase.HELD,home,-1,false,slots).equals(new Decision(Action.PLACE,free)));
                slots[free]=Slot.MANIFESTED;
                check(recover(Phase.HELD,home,-1,false,slots).equals(new Decision(Action.PLACE,free)));
                slots[free]=Slot.ORIGINAL;
                check(recover(Phase.RETURNING,home,free,false,slots).action()==Action.FINISH);
                slots[free]=Slot.EMPTY;
                check(recover(Phase.RETURNING,home,free,false,slots).equals(new Decision(Action.PLACE,free)));
                for(int replacement=0;replacement<MAIN_SLOTS;replacement++){
                    var conflict=inventory(Slot.OTHER);conflict[replacement]=Slot.EMPTY;
                    check(recover(Phase.RETURNING,home,free,false,conflict).equals(new Decision(Action.PLACE,replacement)));
                }
            }
        }
        for(int invalid:new int[]{-1,9,36}){
            try{recover(Phase.HELD,invalid,-1,false,inventory(Slot.EMPTY));throw new AssertionError();}
            catch(IllegalArgumentException expected){check(true);}
        }
        System.out.println("Osteoforge escrow recovery: "+checks+" checks passed");
    }
}
