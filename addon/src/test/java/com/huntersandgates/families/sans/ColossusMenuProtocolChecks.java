package com.huntersandgates.families.sans;

import java.util.UUID;
import static com.huntersandgates.families.sans.ColossusMenuProtocol.*;

public final class ColossusMenuProtocolChecks {
    private static int checks;
    private static void check(boolean pass,String why){if(!pass)throw new AssertionError(why);checks++;}
    public static void main(String[] args){
        UUID token=new UUID(1,2),foreign=new UUID(2,1);
        var gate=new Gate(token,100);
        check(gate.admit(foreign,1,100)==Admission.WRONG_TOKEN,"Foreign token cannot consume sequence");
        check(gate.admit(token,0,100)==Admission.REPLAY,"Nonpositive sequence rejected");
        check(gate.admit(token,1025,100)==Admission.REPLAY,"Excessive jump rejected");
        check(gate.admit(token,1,100)==Admission.ACCEPT,"First request admitted");
        for(int i=0;i<1000;i++){
            int sequence=i+1;long now=100+4L*i;
            check(gate.admit(token,sequence,now)==Admission.REPLAY,"Duplicate cannot repeat a paid command");
            check(gate.admit(token,sequence+1,now+1)==Admission.RATE_LIMIT,"Rapid request refused");
            check(gate.admit(foreign,sequence+1,now+4)==Admission.WRONG_TOKEN,"Wrong token does not mutate gate");
            check(gate.admit(token,sequence+1,now+4)==Admission.ACCEPT,"Next sequence admitted once");
        }
        check(gate.admit(token,1002,4099)==Admission.EXPIRED,"Clock rollback rejected");
        check(gate.admit(token,1002,10101)==Admission.EXPIRED,"Expired menu cannot command");
        for(var action:Action.values()){
            check(Action.parse(action.name()).orElseThrow()==action,"Canonical action");
            check(!validFields(action,"x".repeat(81),""),"Field size bounded");
            check(validFields(action,"old","new")== (action==Action.SAVE),"Only save accepts settings");
            check(validFields(action,"","")== (action!=Action.SAVE),"Other actions carry no arbitrary arguments");
        }
        UUID live=new UUID(7,8),replacement=new UUID(9,10);
        for(var action:Action.values()){
            if(requiresSource(action)){
                check(validSource(action,live,live),"Owner order binds selected source");
                check(!validSource(action,live,replacement),"Old source cannot command replacement");
                check(!validSource(action,null,live),"Targetless order refused");
                check(!validSource(action,live,null),"Retired source refused");
            }else{
                check(validSource(action,null,live),"Global settings and refresh remain source independent");
                check(!validSource(action,live,live),"Unexpected source refused for global request");
            }
        }
        check(!validSource(null,live,live),"Unknown action never authorizes a source");
        check(Action.parse("hunterpowers grant").isEmpty(),"No arbitrary command");
        check(Action.parse("x".repeat(100)).isEmpty(),"Action length bounded");
        check(Action.parse(null).isEmpty(),"Null rejected");
        System.out.println("Colossus menu protocol: "+checks+" checks passed");
    }
}
