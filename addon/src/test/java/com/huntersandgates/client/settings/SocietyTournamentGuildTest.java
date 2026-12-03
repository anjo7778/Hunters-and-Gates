package com.huntersandgates.client.settings;

import com.huntersandgates.society.network.SocietyView.*;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class SocietyTournamentGuildTest {
    @Test void allEntrantCountsRetainActualRoundTopology(){
        for(int n=2;n<=32;n++){
            var names=new ArrayList<String>();for(int i=0;i<n;i++)names.add("Hunter "+i);
            var initial=new Bracket(BracketStatus.ENROLLMENT,"E",32,names,List.of(),"");
            assertEquals(0,initial.rounds());
            int slots=Integer.highestOneBit(n-1),byes=slots*2-n;
            var bouts=new ArrayList<BracketBout>();
            for(int i=0;i<slots;i++){
                int index=i<byes?i:byes+(i-byes)*2;
                bouts.add(new BracketBout(0,i,names.get(index),i<byes?"":names.get(index+1),
                        i<byes?1:0,i<byes?BoutResult.BYE:BoutResult.PENDING,false));
            }
            var started=new Bracket(BracketStatus.RUNNING,"E",32,names,bouts,"");
            assertEquals(slots,started.slots(0));assertNull(started.bout(1,0));
            bouts.clear();names.clear();
            assertEquals(n,started.entrants().size());assertEquals(slots,started.bouts().size());
        }
    }
    @Test void namesDoNotDetermineWinnersAndMissingRoundsAreNotFabricated(){
        var a=new BracketBout(0,0,"Anonymous Hunter","Anonymous Hunter",2,BoutResult.KNOCKOUT,true);
        var b=new BracketBout(0,1,"C","D",0,BoutResult.TIMEOUT,true);
        var names=List.of("Anonymous Hunter","Anonymous Hunter","C","D");
        var partial=new Bracket(BracketStatus.RUNNING,"E",4,names,List.of(a,b),"");
        assertNull(partial.bout(1,0));assertEquals(2,partial.bout(0,0).winner());
        var finalBout=new BracketBout(1,0,"Anonymous Hunter","",1,BoutResult.BYE,false);
        var finished=new Bracket(BracketStatus.FINISHED,"E",4,names,List.of(a,b,finalBout),"Anonymous Hunter");
        assertEquals(finalBout.winnerName(),finished.champion());
        assertThrows(IllegalArgumentException.class,()->new Bracket(BracketStatus.FINISHED,"E",4,names,List.of(a,b),"Anonymous Hunter"));
        assertThrows(IllegalArgumentException.class,()->new Bracket(BracketStatus.RUNNING,"E",4,names,List.of(a,a),""));
        assertThrows(IllegalArgumentException.class,()->new Bracket(BracketStatus.RUNNING,"E",4,names,List.of(a,b,
                new BracketBout(1,0,"C","",1,BoutResult.BYE,false)),""));
        assertThrows(IllegalArgumentException.class,()->new BracketBout(0,0,"A","B",1,BoutResult.PENDING,false));
    }
    @Test void compactAndPairedLayoutsFitWithoutBreakingFeederPairs(){
        for(int w=120;w<=1000;w+=29)for(int h=160;h<=720;h+=19)for(int slots:new int[]{0,1,2,4,8,16,32}){
            int pages=new TournamentBracketLayout(w,h,slots,slots>=2,0).pages;
            for(int pg=0;pg<pages;pg++){
                var layout=new TournamentBracketLayout(w,h,slots,slots>=2,pg);
                assertTrue(layout.first>=0&&layout.end<=slots);
                assertTrue(layout.leftX+layout.cardWidth<=w-10);
                for(int i=layout.first;i<layout.end;i++)assertTrue(layout.leftY(i)+TournamentBracketLayout.CARD_HEIGHT<=h-32);
                if(layout.paired){
                    assertEquals(0,layout.first%2);assertEquals(0,layout.end%2);
                    assertTrue(layout.leftX+layout.cardWidth<layout.rightX&&layout.rightX+layout.cardWidth<=w-10);
                    for(int i=layout.first;i<layout.end;i+=2)assertTrue(layout.rightY(i)+TournamentBracketLayout.CARD_HEIGHT<=h-32);
                }
            }
        }
    }
    @Test void publicGuildViewCannotContainOwnerOnlyFields(){
        var member=new GuildMember("Member","B","");
        var office=new GuildOffice(1,"Region",true,"Recorded",false);
        assertEquals(-1,new GuildPanel("Leader","Stable",false,-1,List.of(member),List.of(office)).treasury());
        assertThrows(IllegalArgumentException.class,()->new GuildPanel("Leader","Stable",false,500,List.of(member),List.of(office)));
        assertThrows(IllegalArgumentException.class,()->new GuildPanel("Leader","Stable",false,-1,
                List.of(new GuildMember("Member","B","OFFICER")),List.of(office)));
        assertThrows(IllegalArgumentException.class,()->new GuildPanel("Leader","Stable",false,-1,List.of(member),
                List.of(new GuildOffice(1,"Region",true,"Recorded",true))));
        assertThrows(IllegalArgumentException.class,()->new GuildPanel("Leader","Stable",true,500,List.of(member),List.of(office,office)));
        assertEquals(SocietyActionForm.Kind.CONFIRM,SocietyActionForm.of("branch_close").kind());
    }
}
