package com.huntersandgates.client.settings;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.network.CountryNetwork;
import com.huntersandgates.society.network.SocietyNetwork;
import com.huntersandgates.society.network.SocietyView;
import com.huntersandgates.society.network.SocietyView.Page;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** In-world home screen, using the native Hub supplied by the original mod. */
public final class HunterTabletScreen extends Screen {
    private final Screen nativeHub;
    private CivicLayout layout;
    private TabletGrid grid;
    private CountryServer.Snapshot countryRecords;
    private SocietyView.Snapshot newsRecords;
    private long countryRequest=-1,newsRequest=-1,requestStarted;
    private boolean needsRefresh=true;
    private CivicTheme.CivicButton refresh;
    private String countryStatus="Loading country records",newsStatus="Loading public reports";
    public boolean hasFramedAppGrid(){return grid!=null&&grid.fits();}
    public boolean hasCompactIdentityStrip(){return grid!=null&&!layout.wide&&TabletGrid.identityHeight(false,height)>0&&TabletHomeData.identity(countryRecords)!=null;}
    public boolean hasLiveHomeRecords(){
        return countryRequest<0&&newsRequest<0&&TabletHomeData.identity(countryRecords)!=null
                &&newsRecords!=null&&newsRecords.healthy()&&newsRecords.page()==Page.NEWS;
    }
    public int publicReportCount(){return TabletHomeData.publicReports(newsRecords).size();}
    private record App(String title,String description,int icon,Runnable action){}
    public HunterTabletScreen(Screen nativeHub){
        super(Component.literal("Hunter Tablet"));this.nativeHub=nativeHub;
    }
    public boolean hasDesktopApps(){return layout!=null&&layout.wide;}
    @Override protected void init(){
        font=CivicTypography.body();
        layout=new CivicLayout(width,height,true,37,40);
        var apps=List.of(
            new App("My assignment","Your registered Gate, entrance directions and compass settings",9,this::openAssignment),
            new App("Hunters","Public Hunter identities and careers",1,()->SocietyClient.open(this,Page.HUNTERS)),
            new App("Guild roster","Original authorized roster. Alt+Home returns; Alt+F toggles optional frame.",0,this::openGuildRoster),
            new App("Market","Actual auctions and escrow",3,()->SocietyClient.open(this,Page.MARKET)),
            new App("News","Reported events from the running world",6,()->SocietyClient.open(this,Page.NEWS)),
            new App("Native Hunter Hub","Original guilds, teams, gates and profile. Alt+Home returns; Alt+F toggles optional frame.",9,this::openNativeHub),
            new App("Hunter Society","Public society dashboard",10,()->SocietyClient.open(this,Page.OVERVIEW)),
            new App("Services","Native quotes, contracts and commissions",4,()->SocietyClient.open(this,Page.SERVICES)),
            new App("Academies","Training, students and instructors",2,()->SocietyClient.open(this,Page.ACADEMY)),
            new App("Countries","National rankings, residence and laws",8,()->CountryClient.openWorld(this)),
            new App("Association","Registration and public records",5,()->SocietyClient.open(this,Page.ASSOCIATION)),
            new App("Tournaments","Live brackets, rank limits, entry, surrender and recorded results",9,()->SocietyClient.open(this,Page.TOURNAMENTS)),
            new App("Power settings","World awakening settings and controls",11,()->PowerSettingsClient.openWorld(this)),
            new App("Policies","Public policies; only the world owner may edit",7,()->SocietyClient.open(this,Page.SETTINGS))
        );
        int reserve=TabletGrid.identityHeight(layout.wide,height);
        grid=new TabletGrid(layout.bodyX+8,65+reserve,layout.bodyWidth-16,layout.bottom-72-reserve,layout.wide,apps.size());
        for(int i=0;i<apps.size();i++){
            var app=apps.get(i);
            var button=addRenderableWidget(CivicTheme.button(Component.literal(app.title()),ignored->app.action().run())
                    .bounds(grid.x(i),grid.y(i),grid.tileWidth,grid.tileHeight).icon(app.icon()).selected(i==0).app().build());
            button.setTooltip(Tooltip.create(Component.literal(app.title()+" • "+app.description())));
        }
        int closeW=Math.min(118,layout.width/3),refreshW=Math.min(110,layout.width/3);
        int right=layout.left+layout.width;
        refresh=addRenderableWidget(CivicTheme.button(Component.literal("Refresh home"),ignored->refreshHome())
                .bounds(right-closeW-refreshW-5,height-28,refreshW,20).build());
        addRenderableWidget(CivicTheme.button(Component.literal("Close tablet"),ignored->onClose())
                .bounds(right-closeW,height-28,closeW,20).build());
        if(needsRefresh){
            needsRefresh=false;
            refreshHome();
        }
        updateRefresh();
    }
    private void refreshHome(){
        if(countryRequest>=0||newsRequest>=0||minecraft==null||minecraft.player==null||minecraft.level==null)return;
        countryRecords=null;newsRecords=null;
        countryStatus="Loading country records";newsStatus="Loading public reports";
        requestStarted=System.nanoTime();
        CountryClient.readTablet(this);
        SocietyClient.readTabletNews(this);
        updateRefresh();
    }
    private void updateRefresh(){if(refresh!=null)refresh.active=countryRequest<0&&newsRequest<0;}
    void waitingCountries(long id){countryRequest=id;}
    void waitingNews(long id){newsRequest=id;}
    void receiveCountries(CountryNetwork.Reply reply){
        if(countryRequest<0||reply.requestId()!=countryRequest)return;
        countryRequest=-1;
        countryRecords=reply.snapshot();
        countryStatus=TabletHomeData.identity(countryRecords)==null?"Country records unavailable":"Country records loaded";
        updateRefresh();
    }
    void receiveNews(SocietyNetwork.Reply reply){
        if(newsRequest<0||reply.requestId()!=newsRequest||reply.snapshot().page()!=Page.NEWS)return;
        newsRequest=-1;newsRecords=reply.snapshot();
        newsStatus=newsRecords.healthy()?"Public reports loaded":"Public reports unavailable";
        updateRefresh();
    }
    @Override public void tick(){
        super.tick();
        if((countryRequest>=0||newsRequest>=0)&&System.nanoTime()-requestStarted>10_000_000_000L){
            if(countryRequest>=0){countryRequest=-1;countryStatus="No country response; refresh to retry";}
            if(newsRequest>=0){newsRequest=-1;newsStatus="No news response; refresh to retry";}
            updateRefresh();
        }
    }
    @Override public void removed(){
        super.removed();
        // A reply for a previously open screen must not be applied when
        // navigating back; request fresh snapshots on the next actual visit.
        countryRequest=newsRequest=-1;needsRefresh=true;
    }
    @Override public void renderBackground(GuiGraphics g,int mouseX,int mouseY,float delta){
        CivicTheme.background(g,width,height);
        var national=TabletHomeData.identity(countryRecords);
        String subtitle=!layout.wide&&TabletGrid.identityHeight(false,height)==0&&national!=null
                ?"Residence: "+national.residence()+" • "+national.city():"Home / Hunter network";
        CivicTheme.header(g,font,layout.left,4,layout.width,"HUNTER TABLET • HUNTERS & GATES",subtitle);
        CivicTheme.panel(g,layout.bodyX,42,layout.bodyWidth,layout.bottom-42,false);
        CivicTheme.section(g,font,"APPLICATIONS",layout.bodyX,42,layout.bodyWidth);
        if(TabletGrid.identityHeight(layout.wide,height)>0){
            int x=layout.bodyX+6,w=layout.bodyWidth-12;
            CivicTheme.panel(g,x,65,w,22,false);
            String[] labels={"NATIONALITY","RESIDENCE","CITY"};
            String[] values=national==null?new String[]{countryStatus,"—","—"}:new String[]{national.nationality(),national.residence(),national.city()};
            for(int i=0;i<3;i++){
                int left=x+5+i*(w-10)/3,cell=(w-10)/3-5;
                CivicTheme.line(g,font,labels[i],left,67,cell,CivicTheme.BLUE);
                CivicTheme.line(g,font,values[i],left,77,cell,CivicTheme.TEXT);
            }
        }
        if(layout.wide){
            int x=layout.left,w=layout.railWidth,y=45;
            CivicTheme.panel(g,x,y,w,layout.bottom-y,false);
            CivicTheme.line(g,font,"HUNTER IDENTITY",x+7,y+7,w-14,CivicTheme.BLUE);
            if(minecraft.player!=null){
                var p=minecraft.player;
                CivicTheme.panel(g,x+7,y+22,46,46,true);
                var skin=p.getSkin().texture();
                g.blit(skin,x+10,y+25,40,40,8,8,8,8,64,64);
                g.blit(skin,x+10,y+25,40,40,40,8,8,8,64,64);
                CivicTheme.heading(g,font,p.getGameProfile().getName(),x+59,y+26,w-66,1.25f,CivicTheme.TEXT);
                CivicTheme.line(g,font,"Connected",x+59,y+48,w-66,CivicTheme.GREEN);
                CivicTheme.line(g,font,"LOCAL PLAYER",x+7,y+79,w-14,CivicTheme.BLUE);
                CivicTheme.line(g,font,"Health  "+Math.round(p.getHealth())+" / "+Math.round(p.getMaxHealth()),x+7,y+100,w-14,CivicTheme.TEXT);
                int barW=w-14;g.fill(x+7,y+112,x+7+barW,y+116,0xff303b4b);
                int filled=Math.min(barW,Math.max(0,(int)(barW*p.getHealth()/Math.max(1f,p.getMaxHealth()))));
                if(filled>0)g.fill(x+7,y+112,x+7+filled,y+116,0xffcb5c71);
                CivicTheme.line(g,font,"Armor  "+p.getArmorValue(),x+7,y+127,w-14,CivicTheme.MUTED);
                CivicTheme.line(g,font,"Food  "+p.getFoodData().getFoodLevel()+" / 20",x+7,y+140,w-14,CivicTheme.MUTED);
                CivicTheme.line(g,font,"XP level  "+p.experienceLevel,x+7,y+153,w-14,CivicTheme.MUTED);
                if(y+182<layout.bottom-10){
                    CivicTheme.line(g,font,"NATIONAL RECORD",x+7,y+174,w-14,CivicTheme.BLUE);
                    var identity=TabletHomeData.identity(countryRecords);
                    int yy=y+189;
                    if(identity==null)CivicTheme.wrap(g,font,countryStatus,x+7,yy,w-14,Math.max(0,(layout.bottom-yy-7)/11),CivicTheme.MUTED);
                    else{
                        String[] lines={"Nationality: "+identity.nationality(),"Residence: "+identity.residence(),"City: "+identity.city()};
                        for(String line:lines){
                            if(yy+11>=layout.bottom-5)break;
                            CivicTheme.line(g,font,line,x+7,yy,w-14,CivicTheme.TEXT);yy+=14;
                        }
                    }
                }
            }
            x=layout.detailX;w=layout.detailWidth;
            CivicTheme.panel(g,x,y,w,layout.bottom-y,false);
            renderReports(g,x,y,w);
        }
        String status=countryRequest>=0||newsRequest>=0?"HOME  •  Synchronizing records":
                hasLiveHomeRecords()?"HOME  •  Live country and public News records":"HOME  •  "+(TabletHomeData.identity(countryRecords)==null?countryStatus:newsStatus);
        int statusW=layout.width-Math.min(118,layout.width/3)-Math.min(110,layout.width/3)-20;
        CivicTheme.line(g,font,status,layout.left+7,height-21,Math.max(1,statusW),CivicTheme.MUTED);
    }
    private void renderReports(GuiGraphics g,int x,int y,int w){
        CivicTheme.section(g,font,"PUBLIC REPORTS",x,y,w);
        int yy=y+24;
        var reports=TabletHomeData.publicReports(newsRecords);
        if(reports.isEmpty()){
            String detail=newsRequest>=0?"Requesting reports from the running world...":
                    newsRecords==null||!newsRecords.healthy()?newsStatus:
                    "No event reports in the current News page. Open News to browse standings, events and memorials.";
            CivicTheme.wrap(g,font,detail,x+9,yy,w-18,Math.max(1,Math.min(7,(layout.bottom-yy-24)/11)),CivicTheme.MUTED);
        }else{
            for(var row:reports){
                if(yy+60>layout.bottom-16)break;
                CivicTheme.panel(g,x+6,yy,w-12,56,false);
                CivicTheme.icon(g,6,x+12,yy+7,18);
                CivicTheme.line(g,font,row.title(),x+36,yy+7,w-43,CivicTheme.TEXT);
                CivicTheme.wrap(g,font,row.lines().getFirst(),x+36,yy+20,w-43,2,CivicTheme.MUTED);
                CivicTheme.line(g,font,row.lines().getLast(),x+12,yy+43,w-24,CivicTheme.BLUE);
                yy+=61;
            }
        }
        CivicTheme.line(g,font,"News app • full public records",x+7,layout.bottom-13,w-14,CivicTheme.MUTED);
    }
    private void openAssignment(){
        minecraft.setScreen(new GateAssignmentScreen(this,this::openNativeHub,
                ()->openNativePage(HunterHubRoutes.Page.OPERATIONS),
                ()->openNativePage(HunterHubRoutes.Page.CAREER)));
    }
    private void openNativeHub(){
        NativeTabletShell.open(this,nativeHub);
    }
    private void openNativePage(HunterHubRoutes.Page page){
        if(NativeTabletShell.open(this,nativeHub))HunterHubRoutes.open(nativeHub,page);
    }
    private void openGuildRoster(){
        if(NativeTabletShell.open(this,nativeHub))
            com.nexshey.huntersociety.network.HunterSocietyNetwork.request("hunters",1,"");
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){minecraft.setScreen(null);}
}
