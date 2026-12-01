package com.huntersandgates.client.settings;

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
    public boolean hasFramedAppGrid(){return grid!=null&&grid.fits();}
    private record App(String title,String description,int icon,Runnable action){}
    public HunterTabletScreen(Screen nativeHub){
        super(Component.literal("Hunter Tablet"));this.nativeHub=nativeHub;
    }
    public boolean hasDesktopApps(){return layout!=null&&layout.wide;}
    @Override protected void init(){
        layout=new CivicLayout(width,height,true,37,40);
        var apps=List.of(
            new App("Hunters","Public Hunter identities and careers",1,()->SocietyClient.open(this,Page.HUNTERS)),
            new App("Guild roster","Open the original authorized guild Hunter roster",0,this::openGuildRoster),
            new App("Market","Actual auctions and escrow",3,()->SocietyClient.open(this,Page.MARKET)),
            new App("News","Reported events from the running world",6,()->SocietyClient.open(this,Page.NEWS)),
            new App("Native Hunter Hub","Guilds, teams, gates, raids and original Hunter profile",9,()->minecraft.setScreen(nativeHub)),
            new App("Hunter Society","Public society dashboard",10,()->SocietyClient.open(this,Page.OVERVIEW)),
            new App("Services","Native quotes, contracts and commissions",4,()->SocietyClient.open(this,Page.SERVICES)),
            new App("Academies","Training, students and instructors",2,()->SocietyClient.open(this,Page.ACADEMY)),
            new App("Countries","National rankings, residence and laws",8,()->CountryClient.openWorld(this)),
            new App("Association","Registration and public records",5,()->SocietyClient.open(this,Page.ASSOCIATION)),
            new App("Power settings","World awakening settings and controls",11,()->PowerSettingsClient.openWorld(this)),
            new App("Policies","Public policies; only the world owner may edit",7,()->SocietyClient.open(this,Page.SETTINGS))
        );
        grid=new TabletGrid(layout.bodyX+8,49,layout.bodyWidth-16,layout.bottom-56,layout.wide);
        for(int i=0;i<apps.size();i++){
            var app=apps.get(i);
            var button=addRenderableWidget(CivicTheme.button(Component.literal(app.title()),ignored->app.action().run())
                    .bounds(grid.x(i),grid.y(i),grid.tileWidth,grid.tileHeight).icon(app.icon()).app().build());
            button.setTooltip(Tooltip.create(Component.literal(app.title()+" • "+app.description())));
        }
        int closeW=Math.min(150,layout.width-16);
        addRenderableWidget(CivicTheme.button(Component.literal("Close tablet"),ignored->onClose())
                .bounds(layout.left+layout.width-closeW,height-28,closeW,20).build());
    }
    @Override public void renderBackground(GuiGraphics g,int mouseX,int mouseY,float delta){
        super.renderBackground(g,mouseX,mouseY,delta);
        CivicTheme.bezel(g,layout.left-18,1,layout.width+36,height-2);
        CivicTheme.header(g,font,layout.left+5,11,layout.width-10,"HUNTER TABLET • HUNTERS & GATES","Home  /  Hunter network");
        CivicTheme.panel(g,layout.bodyX,45,layout.bodyWidth,layout.bottom-45,false);
        if(layout.wide){
            int pictureY=48,pictureH=Math.min(102,Math.max(0,grid.y(0)-pictureY-7));
            CivicTheme.panorama(g,layout.bodyX+5,pictureY,layout.bodyWidth-10,pictureH);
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
            }
            x=layout.detailX;w=layout.detailWidth;
            CivicTheme.panel(g,x,y,w,layout.bottom-y,false);
            CivicTheme.line(g,font,"HUNTER NETWORK",x+7,y+7,w-14,CivicTheme.BLUE);
            CivicTheme.panorama(g,x+7,y+24,w-14,54);
            String[] headings={"Society reports","Contracts & services","Guilds & gate operations"};
            String[] descriptions={"View recorded news in the News app.","Open Services to see available contracts.","Open Native Hunter Hub for live operations."};
            int[] icons={6,4,9};
            int yy=y+84;
            for(int i=0;i<headings.length&&yy+47<layout.bottom;i++){
                CivicTheme.panel(g,x+6,yy,w-12,43,false);
                CivicTheme.icon(g,icons[i],x+12,yy+8,16);
                CivicTheme.line(g,font,headings[i],x+33,yy+6,w-40,CivicTheme.TEXT);
                CivicTheme.wrap(g,font,descriptions[i],x+33,yy+18,w-40,2,CivicTheme.MUTED);
                yy+=47;
            }
            if(yy+48<layout.bottom)CivicTheme.art(g,x+(w-40)/2,layout.bottom-49,40,40,48,24,32,24);
        }
        CivicTheme.line(g,font,"HOME  •  Connected to the running world",layout.left+7,height-21,
                Math.max(1,layout.width-165),CivicTheme.MUTED);
    }
    private void openGuildRoster(){
        minecraft.setScreen(nativeHub);
        com.nexshey.huntersociety.network.HunterSocietyNetwork.request("hunters",1,"");
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){minecraft.setScreen(null);}
}
