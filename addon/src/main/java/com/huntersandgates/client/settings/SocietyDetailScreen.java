package com.huntersandgates.client.settings;

import com.huntersandgates.society.network.SocietyView.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import net.solocraft.entity.HunterEntity;

/** Read-only, explicit dossier and observed incident views, not a mutation endpoint. */
public final class SocietyDetailScreen extends Screen {
    private static HunterEntity drawingPortrait;
    static {
        NeoForge.EVENT_BUS.addListener((RenderNameTagEvent event)->{
            if(event.getEntity()==drawingPortrait)event.setCanRender(TriState.FALSE);
        });
    }
    private final SocietyScreen parent;
    private final Row record;
    private boolean map;
    private int x,y,w,h,detailPage,visibleLines,pitch;
    private DossierLayout dossierLayout;
    private boolean portraitDrawn;
    private String portraitEntity="",portraitSkin="";
    private List<FormattedCharSequence> lines=List.of();
    private Button previous,next;
    SocietyDetailScreen(SocietyScreen parent,Row record){
        super(Component.literal(record.card() instanceof Crisis?"Incident details":"Hunter dossier"));
        this.parent=parent;this.record=record;
    }
    public boolean displays(String id){return record.id().equals(id);}
    public boolean showingMap(){return map;}
    public boolean portraitAvailable(){return portraitDrawn;}
    public String portraitEntityId(){return portraitEntity;}
    public String portraitProfileId(){return record.id();}
    public String portraitSkinKey(){return portraitSkin;}
    @Override protected void init(){
        font=CivicTypography.body();
        w=Math.max(0,Math.min(680,width-16));h=Math.max(0,height-16);x=(width-w)/2;y=8;
        pitch=Math.max(11,font.lineHeight+2);dossierLayout=record.card() instanceof Dossier?new DossierLayout(w,h,pitch):null;
        portraitDrawn=false;portraitEntity="";portraitSkin="";
        if(dossierLayout!=null&&!dossierLayout.ready){
            if(w>=40&&h>=32)addRenderableWidget(CivicTheme.button(Component.literal("Back to directory"),b->onClose())
                    .bounds(x+8,y+h-26,w-16,18).build());
            return;
        }
        if(record.card() instanceof Crisis){
            int half=(w-24)/2;
            addRenderableWidget(CivicTheme.button(Component.literal("Incident summary"),b->{map=false;detailPage=0;rebuildWidgets();})
                    .bounds(x+8,y+36,half,18).selected(!map).build()).active=map;
            addRenderableWidget(CivicTheme.button(Component.literal("Witness map"),b->{map=true;rebuildWidgets();})
                    .bounds(x+16+half,y+36,half,18).selected(map).build()).active=!map;
        }
        var wrapped=new ArrayList<FormattedCharSequence>();
        if(record.card() instanceof Dossier d){
            if(d.registered()){
                wrapped.addAll(font.split(Component.literal("Country: "+d.country()+" · License: "+human(d.license())),w-20));
                wrapped.addAll(font.split(Component.literal("Public title: "+d.title()),w-20));
                wrapped.addAll(font.split(Component.literal("Recorded raids: "+number(d.raids())+" · Recorded rescues: "+number(d.rescues())
                        +" · Discoveries: "+number(d.discoveries())),w-20));
            }else wrapped.addAll(font.split(Component.literal("No published Association registration. Achievement counters unavailable."),w-20));
            if(d.evolution()!=null){
                var evolution=d.evolution();
                for(String line:List.of("Owner inspection · Level "+evolution.level(),
                        "Earned levels since adoption: "+evolution.earnedLevels()+" · XP: "+evolution.xp(),
                        "Learning efficiency: ×"+evolution.efficiency(),
                        "Innate strength: "+evolution.innateStrength()+" · Combat strength: "+evolution.combatStrength(),
                        "Progression: "+(evolution.growthActive()?"active":"paused")+" · Ordinary Hunter progression; no System granted.",
                        "Registered rank is separate. Levels do not grant God qualification, Authority or Ascension."))
                    wrapped.addAll(font.split(Component.literal(line),w-20));
            }
        }
        for(String line:record.lines())wrapped.addAll(font.split(Component.literal(line),w-20));
        lines=List.copyOf(wrapped);
        visibleLines=Math.max(1,(h-32-DossierLayout.TEXT_TOP)/pitch);
        detailPage=Math.min(detailPage,maxPage());
        int buttonW=(w-24)/3;
        previous=addRenderableWidget(CivicTheme.button(Component.literal("Previous details"),b->{detailPage--;update();})
                .bounds(x+8,y+h-26,buttonW,20).build());
        next=addRenderableWidget(CivicTheme.button(Component.literal("More details"),b->{detailPage++;update();})
                .bounds(x+12+buttonW,y+h-26,buttonW,20).build());
        addRenderableWidget(CivicTheme.button(Component.literal("Back to directory"),b->onClose())
                .bounds(x+w-buttonW-8,y+h-26,buttonW,20).build());
        update();
    }
    private int maxPage(){return Math.max(0,(lines.size()+visibleLines-1)/visibleLines-1);}
    private void update(){
        previous.visible=!map&&maxPage()>0;previous.active=detailPage>0;
        next.visible=!map&&maxPage()>0;next.active=detailPage<maxPage();
    }
    private static String human(String text){return text.toLowerCase(Locale.ROOT).replace('_',' ');}
    private static String number(long n){return String.format(Locale.ROOT,"%,d",n);}
    @Override public void renderBackground(GuiGraphics g,int mouseX,int mouseY,float delta){
        CivicTheme.background(g,width,height);CivicTheme.panel(g,x,y,w,h,false);
        CivicTheme.section(g,font,record.card() instanceof Crisis?"ASSOCIATION / INCIDENT COMMAND":
                record.card() instanceof Dossier dossier&&dossier.evolution()!=null?"HUNTERS / OWNER INSPECTION":"HUNTERS / PUBLIC DOSSIER",x,y,w);
        CivicTheme.heading(g,font,record.title(),x+8,y+21,w-16,1f,CivicTheme.TEXT);
        portraitDrawn=false;portraitEntity="";portraitSkin="";
        if(dossierLayout!=null&&!dossierLayout.ready){
            if(w>=40&&h>=65)CivicTheme.line(g,font,"Enlarge this window to view this record.",x+8,y+48,w-16,CivicTheme.MUTED);
            return;
        }
        if(map&&record.card() instanceof Crisis crisis){renderMap(g,crisis);return;}
        if(record.card() instanceof Crisis c){
            metricRow(g,y+60,new String[]{"Threat assessment","Witnessed areas","Hunter deployments"},new String[]{
                    c.severity()+" / 6",number(c.witnessedAreas()),number(c.deployedHunters())});
            CivicTheme.line(g,font,"Phase: "+human(c.phase().name())+" · Confirmed losses: "+number(c.confirmedLosses()),x+10,y+104,w-20,CivicTheme.GOLD);
        } else if(record.card() instanceof Dossier d){
            renderPortrait(g,d,mouseX,mouseY);
            metricRow(g,x+dossierLayout.metricsX,y+60,dossierLayout.metricsWidth,
                    w<420?new String[]{"Raids","Rescues","Finds"}:new String[]{"Recorded raids","Recorded rescues","Discoveries"},new String[]{
                    d.registered()?number(d.raids()):"—",d.registered()?number(d.rescues()):"—",d.registered()?number(d.discoveries()):"—"});
            CivicTheme.line(g,CivicTypography.rank(),"REGISTERED RANK "+d.rank(),x+dossierLayout.metricsX+2,y+41,dossierLayout.metricsWidth-4,CivicTheme.BLUE);
            CivicTheme.line(g,font,d.evolution()==null?"Public record":"Owner progression view",x+dossierLayout.metricsX+2,y+104,dossierLayout.metricsWidth-4,CivicTheme.MUTED);
        }
        int start=detailPage*visibleLines;
        for(int i=start;i<Math.min(lines.size(),start+visibleLines);i++)
            g.drawString(font,lines.get(i),x+10,y+DossierLayout.TEXT_TOP+(i-start)*pitch,CivicTheme.TEXT,false);
    }
    private void metricRow(GuiGraphics g,int top,String[] labels,String[] values){
        metricRow(g,x+8,top,w-16,labels,values);
    }
    private void metricRow(GuiGraphics g,int start,int top,int span,String[] labels,String[] values){
        for(int i=0;i<3;i++){
            int left=start+i*span/3,cell=(i+1)*span/3-i*span/3-4;
            CivicTheme.metric(g,font,left,top,cell,40,labels[i],values[i],0,CivicTheme.TEXT);
        }
    }
    private void renderPortrait(GuiGraphics g,Dossier dossier,int mouseX,int mouseY){
        int px=x+DossierLayout.PORTRAIT_X,py=y+DossierLayout.PORTRAIT_Y,pw=dossierLayout.portraitWidth;
        CivicTheme.surface(g,px,py,pw,DossierLayout.PORTRAIT_HEIGHT,CivicStyle.HEADER,CivicStyle.EDGE);
        HunterEntity actor=null;
        if(dossier.presenceEntityId()!=null&&minecraft!=null&&minecraft.level!=null&&minecraft.player!=null){
            for(var entity:minecraft.level.entitiesForRendering())if(entity instanceof HunterEntity hunter
                    &&dossier.presenceEntityId().equals(hunter.getUUID())&&hunter.isAlive()&&!hunter.isRemoved()
                    &&!hunter.isInvisibleTo(minecraft.player)){actor=hunter;break;}
        }
        if(actor==null){
            CivicTheme.wrap(g,font,"Portrait unavailable",px+5,py+26,pw-10,3,CivicTheme.MUTED);
            return;
        }
        // The dossier heading already identifies this Hunter. Hide only this
        // draw's floating world label without changing the native entity state.
        var previousPortrait=drawingPortrait;drawingPortrait=actor;
        try{
            InventoryScreen.renderEntityInInventoryFollowsMouse(g,px+1,py+1,px+pw-1,py+DossierLayout.PORTRAIT_HEIGHT-1,
                    Math.min(31,(pw-8)/2),0f,mouseX,mouseY,actor);
        }finally{drawingPortrait=previousPortrait;}
        portraitDrawn=true;portraitEntity=actor.getUUID().toString();
        portraitSkin=com.nexshey.huntersociety.presence.HunterAppearanceResolver.syncedSkinKey(actor);
    }
    private void renderMap(GuiGraphics g,Crisis crisis){
        int px=x+10,py=y+61,pw=w-20,ph=h-120;
        if(pw<16||ph<16)return;
        CivicTheme.surface(g,px,py,pw,ph,CivicStyle.HEADER,CivicStyle.EDGE);
        for(int i=1;i<4;i++){
            int xx=px+i*pw/4,yy=py+i*ph/4;
            g.fill(xx,py+1,xx+1,py+ph-1,CivicStyle.EDGE);
            g.fill(px+1,yy,px+pw-1,yy+1,CivicStyle.EDGE);
        }
        var plot=IncidentMapLayout.fit(crisis,pw,ph);
        for(var point:plot.witnesses())
            g.fill(px+point.x()-2,py+point.y()-2,px+point.x()+3,py+point.y()+3,CivicTheme.BLUE);
        var o=plot.origin();
        g.fill(px+o.x()-3,py+o.y()-1,px+o.x()+4,py+o.y()+2,CivicTheme.GOLD);
        g.fill(px+o.x()-1,py+o.y()-3,px+o.x()+2,py+o.y()+4,CivicTheme.GOLD);
        CivicTheme.line(g,font,"N ↑  ·  X east / Z south",px+4,py+4,pw-8,CivicTheme.MUTED);
        CivicTheme.line(g,font,"Gold: breach at "+crisis.originX()+", "+crisis.originZ(),x+10,y+h-56,w-20,CivicTheme.GOLD);
        CivicTheme.line(g,font,"Blue: "+crisis.markers().size()+" of "+crisis.witnessedAreas()+" witnessed region centers (not terrain or borders)",x+10,y+h-43,w-20,CivicTheme.BLUE);
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){if(minecraft!=null)minecraft.setScreen(parent);}
}
