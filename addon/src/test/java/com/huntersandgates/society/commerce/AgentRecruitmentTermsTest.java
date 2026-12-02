package com.huntersandgates.society.commerce;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AgentRecruitmentTermsTest {
    @Test void negotiationStaysWithinNativeAnchorsAndCaps(){
        for(long sign:new long[]{1,20,100,10000,AgentRecruitmentTerms.MAX_TERM-1,AgentRecruitmentTerms.MAX_TERM})
            for(long wage:new long[]{1,20,100,10000,AgentRecruitmentTerms.MAX_TERM-1,AgentRecruitmentTerms.MAX_TERM})
                for(int ambition=-10;ambition<=110;ambition+=10)
                    for(int greed=-10;greed<=110;greed+=10)
                        for(int satisfaction=-10;satisfaction<=110;satisfaction+=10)
                            for(int reliability=-10;reliability<=110;reliability+=10){
                                var base=new AgentRecruitmentTerms(sign,wage);
                                var offer=base.propose(ambition,greed,satisfaction,reliability);
                                assertTrue(offer.signingBonus()>=sign&&offer.signingBonus()<=Math.min(AgentRecruitmentTerms.MAX_TERM,sign+sign/10));
                                assertTrue(offer.salaryOffer()>=wage&&offer.salaryOffer()<=Math.min(AgentRecruitmentTerms.MAX_TERM,wage+wage*15/100));
                                assertEquals(offer.signingBonus()+offer.salaryOffer(),offer.firstPayrollCommitment());
                                assertEquals(offer,base.propose(ambition,greed,satisfaction,reliability));
                            }
        assertEquals(new AgentRecruitmentTerms(110,115),new AgentRecruitmentTerms(100,100).propose(100,100,0,100));
        assertEquals(new AgentRecruitmentTerms(100,100),new AgentRecruitmentTerms(100,100).propose(0,0,100,0));
        assertThrows(IllegalArgumentException.class,()->new AgentRecruitmentTerms(0,100));
    }
}
