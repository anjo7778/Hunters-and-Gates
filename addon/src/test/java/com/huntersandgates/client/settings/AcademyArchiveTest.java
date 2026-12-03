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
    @Test void transactionReviewHasNoOverlappingTermsOrActions(){
        for(int w=1;w<=1000;w+=13)for(int h=1;h<=900;h+=11)for(boolean input:new boolean[]{false,true}){
            var r=new SocietyReviewLayout(w,h,input);
            assertTrue(r.x>=0&&r.y>=0&&r.x+r.w<=w&&r.y+r.h<=h);
            if(r.ready){
                assertTrue(r.w>=176&&r.visibleLines>0);
                assertTrue(SocietyReviewLayout.BODY_TOP+r.visibleLines*SocietyReviewLayout.LINE_PITCH<=r.pagerY);
                assertTrue(r.footer+20<=r.h);
                if(input){
                    assertTrue(r.pagerY+18<=r.promptY);assertTrue(r.promptY+11<=r.inputY);assertTrue(r.inputY+20<=r.footer);
                }else assertTrue(r.pagerY+18<=r.footer);
            }else{
                assertEquals(0,r.visibleLines);
                if(r.cancelWidth>0){
                    assertTrue(r.cancelX>=0&&r.cancelX+r.cancelWidth<=r.w);
                    assertTrue(r.cancelY>=0&&r.cancelY+18<=r.h);
                }
            }
        }
        assertFalse(new SocietyReviewLayout(199,600,true).ready);
        assertFalse(new SocietyReviewLayout(600,177,true).ready);
        assertTrue(new SocietyReviewLayout(200,178,true).ready);
        assertFalse(new SocietyReviewLayout(600,137,false).ready);
        assertTrue(new SocietyReviewLayout(200,138,false).ready);
    }
    @Test void guildRecordsPageWithoutCrossingManagementControls(){
        for(int w=120;w<=680;w+=4)for(int h=160;h<=1080;h+=17){
            var g=new GuildPanelLayout(w);
            assertTrue(g.overviewActionY+18<=g.overviewTextY);
            assertTrue(g.officeActionY+18<=g.officeTextY);
            for(int[] mode:new int[][]{{g.overviewTextY,11},{64,g.memberPitch},{g.officeTextY,11}})
                for(int count:new int[]{0,1,5,32,128}){
                    var first=new ReadingLayout(h,mode[0],mode[1],count,0);int seen=0;
                    for(int p=0;p<first.pages;p++){
                        var r=new ReadingLayout(h,mode[0],mode[1],count,p);
                        assertEquals(seen,r.first);
                        for(int i=r.first;i<r.end;i++){assertTrue(r.y(i)+mode[1]<=r.footer);seen++;}
                    }
                    assertEquals(count,seen);
                }
        }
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
    @Test void shortQualificationAndAdministrationPanelsKeepControlsAndReadingSeparate(){
        // A 320x180 viewport leaves a 304x164 panel. Every tab must remain
        // reachable at this size without changing the global GUI scale.
        assertTrue(ReadingLayout.canFit(164,105,12));
        var compact=new GuildAdministrationLayout(304,164,12);
        assertTrue(compact.ready);assertEquals(4,compact.columns);
        assertEquals(2,new GuildAdministrationLayout(304,224,12).columns);
        assertFalse(new GuildAdministrationLayout(199,224,12).ready);
        for(int width=200;width<=680;width+=19)for(int height=146;height<=720;height+=13)
            for(int pitch:new int[]{11,12,14}){
                var layout=new GuildAdministrationLayout(width,height,pitch);
                if(!layout.ready)continue;
                int third=(width-24)/3,half=(width-24)/2;
                for(boolean selectors:new boolean[]{false,true}){
                    var controls=new ArrayList<int[]>();
                    for(int i=0;i<4;i++)controls.add(new int[]{layout.tabX(i),layout.tabY(i),layout.tabWidth,18});
                    if(selectors){
                        controls.add(new int[]{8,layout.controlsTop,half,18});
                        controls.add(new int[]{16+half,layout.controlsTop,half,18});
                        for(int i=0;i<3;i++)controls.add(new int[]{8+i*(third+4),layout.controlsTop+22,third,18});
                    }else controls.add(new int[]{8,layout.controlsTop,width-16,18});
                    for(int i=0;i<3;i++)controls.add(new int[]{i==2?width-third-8:8+i*(third+4),height-26,third,18});
                    for(int i=0;i<controls.size();i++){
                        var a=controls.get(i);
                        assertTrue(a[0]>=0&&a[1]>=0&&a[2]>0&&a[0]+a[2]<=width&&a[1]+a[3]<=height);
                        for(int j=i+1;j<controls.size();j++){
                            var b=controls.get(j);
                            assertTrue(a[0]+a[2]<=b[0]||b[0]+b[2]<=a[0]||a[1]+a[3]<=b[1]||b[1]+b[3]<=a[1],
                                    "Administration controls must not overlap");
                        }
                    }
                    var first=new ReadingLayout(height,layout.textTop(selectors),pitch,33,0);
                    assertTrue(first.perPage>0);
                    int seen=0;
                    for(int page=0;page<first.pages;page++){
                        var reading=new ReadingLayout(height,layout.textTop(selectors),pitch,33,page);
                        for(int i=reading.first;i<reading.end;i++){
                            int top=reading.y(i),bottom=top+pitch;
                            for(var control:controls)assertTrue(bottom<=control[1]||top>=control[1]+control[3],
                                    "Reading lines must not enter a control row");
                            seen++;
                        }
                    }
                    assertEquals(33,seen);
                }
            }
    }
}
