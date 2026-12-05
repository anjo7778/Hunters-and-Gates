package com.huntersandgates.client.settings;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel.BorderPolicy;
import com.huntersandgates.country.CountryModel.RoadPolicy;
import com.huntersandgates.country.CountryServer.*;
import com.huntersandgates.society.network.SocietyView;
import com.huntersandgates.society.network.SocietyView.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class TabletHomeDataTest {
    @Test void identityUsesNationalityAndActualResidenceSeparately(){
        var origin=new CountryView(1,"Origin","Government","Association",0,0,100,100,
                BorderPolicy.OPEN,true,true,RoadPolicy.defaults(),List.of(new CityView(0,"Capital",10,10,24,true)),1,0,0,0,0,0,List.of());
        var home=new CountryView(2,"Residence","Government","Association",100,0,200,100,
                BorderPolicy.OPEN,true,true,RoadPolicy.defaults(),List.of(new CityView(0,"Capital",110,10,24,true),
                new CityView(1,"Port",140,40,20,false)),0,1,0,0,0,0,List.of());
        var snapshot=new com.huntersandgates.country.CountryServer.Snapshot(1,true,false,CountryConfig.defaults(),
                List.of(origin,home),List.of(),new CitizenView(1,2,1,0),2,0,"");
        assertEquals(new TabletHomeData.Identity("Origin","Residence","Port"),TabletHomeData.identity(snapshot));
        assertNull(TabletHomeData.identity(null));
        var broken=new com.huntersandgates.country.CountryServer.Snapshot(1,false,false,CountryConfig.defaults(),
                List.of(origin,home),List.of(),new CitizenView(1,2,1,0),2,0,"Unavailable");
        assertNull(TabletHomeData.identity(broken));
    }
    @Test void previewOnlyIncludesBoundedActualNewsRows(){
        var report=new Row("report","Gate report",List.of("Real detail","Origin · day 7 · verified report"),List.of());
        var rumor=new Row("rumor","Unverified report",List.of("Disclosed detail","Origin · day 6 · unverified report"),List.of());
        var standing=new Row("board","Standings",List.of("Rank","Title","Source"),List.of());
        var offer=new Row("offer","Offer",List.of("Private quote","Origin · day 6 · verified report"),
                List.of(new Action("accept_offer","Accept","")));
        var rows=List.of(standing,offer,report,rumor,report,rumor);
        var snapshot=new SocietyView.Snapshot(Page.NEWS,0,rows.size(),1,7,true,false,"loaded","",rows);
        assertEquals(List.of(report,rumor,report),TabletHomeData.publicReports(snapshot));
        assertTrue(TabletHomeData.publicReports(new SocietyView.Snapshot(Page.MARKET,0,rows.size(),1,7,true,false,"loaded","",rows)).isEmpty());
        assertTrue(TabletHomeData.publicReports(new SocietyView.Snapshot(Page.NEWS,0,rows.size(),1,7,false,false,"unavailable","",rows)).isEmpty());
        assertTrue(TabletHomeData.publicReports(null).isEmpty());
    }
}
