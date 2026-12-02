package com.huntersandgates.client.settings;

import com.huntersandgates.society.network.SocietyView.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class AcademyArchiveTest {
    @Test void academyAssignmentTargetsAreOwnerOnlyAndBounded(){
        String id="00000000-0000-0000-0000-000000000001";
        var publicInstructor=new AcademyInstructor("Instructor","FRONTLINE","");
        var ownerInstructor=new AcademyInstructor("Instructor","FRONTLINE",id);
        var list=new ArrayList<>(List.of(publicInstructor));
        var publicView=new AcademyPanel(0,"Region",2,7,false,list);list.clear();
        assertEquals(List.of(publicInstructor),publicView.instructors());
        assertThrows(IllegalArgumentException.class,()->publicView.target(publicInstructor));
        assertThrows(IllegalArgumentException.class,()->new AcademyPanel(0,"Region",2,7,false,List.of(ownerInstructor)));
        var owner=new AcademyPanel(0,"Region",2,7,true,List.of(ownerInstructor));
        assertEquals("0/"+id,owner.target(ownerInstructor));
        assertThrows(IllegalArgumentException.class,()->owner.target(publicInstructor));
        assertThrows(IllegalArgumentException.class,()->new AcademyPanel(0,"Region",2,7,true,List.of(ownerInstructor,ownerInstructor)));
        assertThrows(IllegalArgumentException.class,()->new AcademyPanel(64,"Region",2,7,true,List.of()));
        assertThrows(IllegalArgumentException.class,()->new AcademyPanel(0,"Region",16385,7,false,List.of()));
        assertThrows(IllegalArgumentException.class,()->new AcademyPanel(0,"Region",0,-1,false,List.of()));
        assertThrows(IllegalArgumentException.class,()->new AcademyPanel(0,"Region",0,1,false,Collections.nCopies(33,publicInstructor)));
        assertThrows(IllegalArgumentException.class,()->new AcademyInstructor("Instructor","FRONTLINE","wrong"));
    }
    @Test void articlesPreservePublicationRatherThanInventingVerification(){
        var report=new NewsArticle(ArticleKind.REPORT,"RESCUE","Region",7,true,false,"An actual published report.");
        assertTrue(report.anonymous());assertFalse(report.verified());assertEquals("An actual published report.",report.body());
        assertThrows(IllegalArgumentException.class,()->new NewsArticle(ArticleKind.REPORT,"RESCUE","Region",-1,false,true,"Report"));
        assertThrows(IllegalArgumentException.class,()->new NewsArticle(ArticleKind.MEMORIAL,"MEMORIAL","Region",0,false,true,"Record"));
        assertThrows(IllegalArgumentException.class,()->new NewsArticle(ArticleKind.REPORT,"RESCUE","Region",0,false,true,"a".repeat(257)));
    }
    @Test void compactAcademyCardsKeepSpecialtiesAndActionsReadable(){
        for(int w=120;w<=680;w++){
            var card=new AcademyInstructorLayout(w);
            assertTrue(card.actionX>=14&&card.actionX+card.actionWidth==w-14);
            assertTrue(card.actionY+18<=card.cardHeight);
            assertTrue(card.specialtyWidth(true)>=92);
            assertEquals(w-28,card.specialtyWidth(false));
            assertTrue(card.compact?card.specialtyY+10<=card.actionY:14+card.specialtyWidth(true)+6<=card.actionX);
            for(int h=160;h<=1080;h+=17)for(int count:new int[]{0,1,2,3,16,32}){
                var first=new ReadingLayout(h,64,card.pitch,count,0);
                int seen=0;
                for(int p=0;p<first.pages;p++){
                    var reading=new ReadingLayout(h,64,card.pitch,count,p);
                    assertEquals(seen,reading.first);
                    for(int i=reading.first;i<reading.end;i++){
                        assertTrue(reading.y(i)+card.cardHeight<=reading.footer);
                        assertTrue(reading.y(i)+card.actionY+18<=reading.footer);
                        seen++;
                    }
                }
                assertEquals(count,seen);
            }
        }
        assertThrows(IllegalArgumentException.class,()->new AcademyInstructorLayout(119));
    }
    @Test void readingPagesKeepEveryRecordAboveTheControls(){
        for(int h=184;h<=1080;h+=7)for(int[] mode:new int[][]{{64,48},{108,11},{64,11}})
            for(int count:new int[]{0,1,2,3,16,32,128,512}){
                var first=new ReadingLayout(h,mode[0],mode[1],count,0);
                int seen=0;
                for(int page=0;page<first.pages;page++){
                    var layout=new ReadingLayout(h,mode[0],mode[1],count,page);
                    assertEquals(seen,layout.first);assertEquals(page,layout.page);assertTrue(layout.end<=count);
                    for(int i=layout.first;i<layout.end;i++){
                        assertTrue(layout.y(i)>=mode[0]&&layout.y(i)+mode[1]<=layout.footer);seen++;
                    }
                }
                assertEquals(count,seen);
                assertEquals(0,new ReadingLayout(h,mode[0],mode[1],count,-1).page);
                assertEquals(first.pages-1,new ReadingLayout(h,mode[0],mode[1],count,Integer.MAX_VALUE).page);
            }
    }
}
