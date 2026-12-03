package com.huntersandgates.families.sans;

import java.util.UUID;
import java.util.List;
import static com.huntersandgates.families.sans.ColossusMenuProtocol.*;

public final class ColossusMenuProtocolChecks {
    private static int checks;
    private static void check(boolean pass,String why){if(!pass)throw new AssertionError(why);checks++;}
    private static void rejected(Runnable action,String why){
        try{action.run();}catch(IllegalArgumentException expected){checks++;return;}
        throw new AssertionError(why);
    }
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
        check(Action.parse("hunterpowers grant").isEmpty(),"No arbitrary command");
        check(Action.parse("x".repeat(100)).isEmpty(),"Action length bounded");
        check(Action.parse(null).isEmpty(),"Null rejected");
        check(Action.SELECT_1.selection()==0&&Action.SELECT_2.selection()==1&&Action.SELECT_3.selection()==2,"Only bounded roster selectors");
        check(Action.DISMISS.selection()==-1&&Action.SAVE.selection()==-1,"Other actions cannot select a slot");
        check(Action.parse("SELECT_4").isEmpty(),"No client-created fourth slot");
        var slots=List.of(new SlotView(0,10000,"follow",true,true),new SlotView(1,7500,"hold",true,true),
                new SlotView(2,5000,"Dormant",false,false));
        var roster=new RosterView(3,2,slots);
        check(roster.activeCount()==2&&roster.selected()==2&&roster.slots().get(2).healthBps()==5000,
                "Dormant earned selection preserves distinct health and live count");
        check(RosterView.unavailable().capacity()==0&&RosterView.unavailable().selected()==-1,"Unavailable save exposes no selection");
        rejected(()->new RosterView(4,0,slots),"Cannot advertise unsupported capacity");
        rejected(()->new RosterView(2,2,slots),"Cannot select a locked slot");
        rejected(()->new RosterView(1,0,slots),"Cannot advertise live sources beyond earned capacity");
        rejected(()->new RosterView(3,0,List.of(slots.get(0),slots.get(2),slots.get(1))),"Wire slot ordering cannot be confused");
        rejected(()->new SlotView(3,0,"Dormant",false,false),"Slot index bound");
        rejected(()->new SlotView(0,10001,"follow",true,true),"Health display bound");
        rejected(()->new SlotView(0,0,"Dormant",false,true),"Dormant slot cannot advertise orders");
        rejected(()->new SlotView(0,0,"x".repeat(PHASE_LIMIT+1),false,false),"Phase text bound");
        check(sameSelection(1,token,1,token),"Exact viewed source remains command target");
        check(!sameSelection(1,token,0,token),"External slot change refuses a stale order");
        check(!sameSelection(1,token,1,foreign),"A replacement in the same slot refuses a stale order");
        check(!sameSelection(1,token,1,null),"A dismissed source cannot redirect to a sibling");
        check(!sameSelection(1,null,1,token),"Dormant snapshot cannot command newly admitted source");
        check(!sameSelection(-1,token,-1,token),"No selection cannot command");
        for(var action:Action.values()){
            if(requiresSource(action)){
                check(validRequestSource(action,1,token,1,token),"Order echoes exact displayed source");
                check(!validRequestSource(action,1,foreign,1,token),"Replacement cannot consume stale displayed order");
                check(!validRequestSource(action,0,token,1,token),"Wrong displayed slot refused");
                check(!validRequestSource(action,1,null,1,token),"Missing displayed source refused");
                check(!validRequestSource(action,1,token,1,null),"Dormant or retired source refused");
            }else{
                check(validRequestSource(action,-1,null,1,token),"Global and selection requests do not target a summon");
                check(!validRequestSource(action,1,token,1,token),"Unexpected target refused on noncombat request");
            }
        }
        check(!validRequestSource(null,-1,null,1,token),"Unknown action never authorizes a request");
        System.out.println("Colossus menu protocol: "+checks+" checks passed");
    }
}
