package com.huntersandgates.society.gate;

import java.util.*;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.civic.SoloSClearance.*;
import com.huntersandgates.society.civic.GateRightsState.GateKey;
import static com.huntersandgates.society.gate.GateClearance.*;

/** One synchronous Association application. Closing the request destroys the grant, even on a failed entry.
 * Reusable status belongs solely to the civic proof record and never exempts a fresh rights check. */
final class SoloApplication {
    private final Plan approved;
    private boolean spent;
    private SoloApplication(Plan plan) {
        this.approved=plan;
    }
    static SoloApplication issue(Plan plan, Decision decision) {
        if(plan.route()!=GateClearance.Route.SOLO || plan.members().size()!=1 ||
                !plan.members().getFirst().hunter().id().equals(plan.leader()))return null;
        if(plan.assessed()==com.huntersandgates.society.raid.GateRaidRoster.Gate.S &&
                (decision==null || decision.action()==Action.DENY || !plan.leader().equals(decision.hunter()) ||
                 !decision.gate().equals(new GateKey(plan.gate(),plan.dimension()))))return null;
        return new SoloApplication(plan);
    }
    Consent consume(Plan current) {
        if(spent || !approved.equals(current) || current.route()!=GateClearance.Route.SOLO || current.members().size()!=1)
            return null;
        spent=true;
        return new Consent(Approval.SOLO,current);
    }
    static Decision decide(CivicState civic,Plan plan,List<? extends Evidence> facts) {
        return decide(civic,plan,facts,null);
    }
    static Decision decide(CivicState civic,Plan plan,List<? extends Evidence> facts,
                           com.huntersandgates.monster.MonsterDisasters disasters) {
        return civic.reviewSoloS(plan.leader(),new GateKey(plan.gate(),plan.dimension()),
                plan.assessed().ordinal()+1,facts,disasters);
    }
    static String describe(Decision d) {
        String reason=switch(d.reason()){
            case INACTIVE_LICENSE -> "Active license required.";
            case NOT_S_GATE -> "This is not an assessed S Gate.";
            case INSUFFICIENT_EVIDENCE -> "Provide a verified achievement, voluntary reevaluation or credible witness.";
            case DEMONSTRATED -> "Eligible for one attempt at this Gate.";
            case PRIOR_SOLO_CLEARS -> (d.action()==Action.PERMANENT?"Permanent":"Provisional")
                    +" solo clearance from "+d.credited()+" verified S clears.";
        };
        for(var item:d.considered()) reason+=" "+item.route().name().toLowerCase(Locale.ROOT).replace('_',' ')
                +" — "+item.finding().name().toLowerCase(Locale.ROOT).replace('_',' ')+".";
        return reason;
    }
}
