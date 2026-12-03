package com.huntersandgates.client.settings;

import com.huntersandgates.society.network.SocietyView.Page;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class SocietyNetworkUxTest {
    @Test void navigationFits(){
        for(int w=320;w<=1920;w+=8)for(int h=240;h<=1080;h+=8){
            var l=new CivicLayout(w,h,true,79,16,true);
            var n=new SocietyNavigation(l,Page.values().length);
            var body=new SocietyPageLayout(n.bodyTop(),l.bottom,h,l.wide,l.wide);
            if(body.sectionsInBody)assertTrue(body.sectionY+18<=body.filterY);
            assertTrue(body.listHeight>=48);
            for(int i=0;i<Page.values().length;i++){
                assertTrue(n.x(i)>=l.left&&n.x(i)+n.width(i)<=l.left+l.width);
                assertTrue(n.y(i)+CivicTabs.HEIGHT<=l.bottom);
                if(l.wide)assertTrue(n.x(i)+n.width(i)<l.bodyX);
                else assertTrue(n.y(i)+CivicTabs.HEIGHT<n.bodyTop());
            }
        }
    }
    @Test void actionValuesAreScopedAndValidated(){
        var gold=SocietyActionForm.of("auction_bid");
        assertTrue(gold.valid("1000000000"));assertFalse(gold.valid("-1"));assertFalse(gold.valid("junk"));
        assertFalse(SocietyActionForm.of("commission").valid(" "));
        assertTrue(SocietyActionForm.of("tournament_create").valid("training open E"));
        assertEquals(SocietyActionForm.Kind.CONFIRM,SocietyActionForm.of("accept_offer").kind());
        assertEquals(SocietyActionForm.Kind.DIRECT,SocietyActionForm.of("insurance").kind());
        assertEquals(SocietyActionForm.Kind.DIRECT,SocietyActionForm.of("tournament_enabled").kind());
        assertTrue(SocietyActionForm.of("tournament_arena_create").valid(""));
        assertFalse(SocietyActionForm.of("family_year").valid("999999999999999"));
    }
    @Test void everyTabHasDistinctPurpose(){
        assertEquals(Page.values().length,java.util.Arrays.stream(Page.values()).map(p->SocietyPageProfile.of(p).heading()).distinct().count());
        assertEquals(Page.values().length,java.util.Arrays.stream(Page.values()).map(p->SocietyPageProfile.of(p).inspector()).distinct().count());
    }
    @Test void selectedNpcEnrollmentRequiresExplicitReviewWithoutAnEditableIdentity(){
        var form=SocietyActionForm.of("tournament_enroll_selected");
        assertEquals(SocietyActionForm.Kind.CONFIRM,form.kind());
        assertFalse(form.hasInput());
        assertTrue(form.valid(""));
        assertEquals(SocietyActionForm.Kind.TEXT,SocietyActionForm.of("tournament_enroll").kind(),
                "The existing explicit-UUID command form remains compatible");
    }
}
