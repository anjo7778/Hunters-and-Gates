package com.huntersandgates.client.settings;

import com.huntersandgates.society.network.SocietyView.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Read-only command views: locations and reports from one authorized Association snapshot. */
public final class IncidentCommandScreen extends Screen {
    private enum Mode { REGION, WITNESSES, REPORT }
    private final SocietyScreen parent;
    private final String openedFrom;
    private final List<Row> sourceRows;
    private final IncidentCommandData data;
    private Mode mode=Mode.REGION;
    private int selected,page,x,y,w,h;
    private boolean ready;
    private ReadingLayout reading;
    private List<FormattedCharSequence> lines=List.of();

    IncidentCommandScreen(SocietyScreen parent,Snapshot snapshot,Row source){
        super(Component.literal("Association command center"));this.parent=parent;
        if(snapshot==null||!snapshot.healthy()||snapshot.page()!=Page.ASSOCIATION
                ||!snapshot.rows().contains(source)||!(source.card() instanceof Crisis)&&!source.id().equals("license"))
            throw new IllegalArgumentException("Command center requires an authorized Association response");
        openedFrom=source.id();
        sourceRows=snapshot.rows().stream().filter(row->row.card() instanceof Crisis).toList();
        data=IncidentCommandData.from(snapshot.cycle(),sourceRows.stream().map(row->{
            var crisis=(Crisis)row.card();
            return new IncidentCommandData.Incident(row.id(),new IncidentCommandData.Site(crisis.originX(),crisis.originZ()),
                    crisis.markers().stream().map(marker->new IncidentCommandData.Site(marker.x()*256L+128,marker.z()*256L+128)).toList());
        }).toList());
        selected=data.indexOf(source.id());
        if(selected<0&&!data.incidents().isEmpty())selected=0;
    }
    public boolean openedFrom(String id){return openedFrom.equals(id);}
    public String selectedId(){return selected<0?"":data.incidents().get(selected).id();}
    public long snapshotDay(){return data.day();}
    public int incidentCount(){return data.incidents().size();}
    public boolean showingRegionalMap(){return mode==Mode.REGION;}
    public boolean showingWitnessMap(){return mode==Mode.WITNESSES;}
    public boolean showingReport(){return mode==Mode.REPORT;}
    public int witnessedMarkerCount(){return selected<0?0:data.incidents().get(selected).witnesses().size();}
    private Row selectedRow(){
        String id=selectedId();
        return selected<0?null:sourceRows.stream().filter(row->row.id().equals(id)).findFirst().orElseThrow();
    }
    @Override protected void init(){
        font=CivicTypography.body();w=Math.min(680,Math.max(0,width-16));h=Math.max(0,height-16);
        x=(width-w)/2;y=(height-h)/2;reading=null;ready=w>=120&&h>=160;
        if(!ready){
            if(w>=32&&h>=28)button("Back to directory",x+8,y+h-26,w-16,this::onClose,true,false);
            return;
        }
        int third=(w-24)/3,half=(w-24)/2;
        String[] labels={"Regional map","Witness map","Report"};
        for(Mode choice:Mode.values()){
            int col=choice.ordinal();
            button(labels[col],x+8+col*(third+4),y+36,third,()->{mode=choice;page=0;rebuildWidgets();},choice!=mode,choice==mode);
        }
        button("Previous incident",x+8,y+58,half,()->{selected--;page=0;rebuildWidgets();},selected>0,false);
        button("Next incident",x+16+half,y+58,half,()->{selected++;page=0;rebuildWidgets();},
                selected>=0&&selected+1<data.incidents().size(),false);
        if(mode==Mode.REPORT){
            var body=new ArrayList<FormattedCharSequence>();
            append(body,"Last received Association snapshot · Society day "+data.day());
            append(body,data.incidents().size()+" incident records on this directory page, not a world-wide incident census.");
            var row=selectedRow();
            if(row==null)append(body,"No reported incident is included in this response. Browse Emergencies and clear the search for more records.");
            else{
                var crisis=(Crisis)row.card();
                append(body,row.title());
                append(body,"Incident "+(selected+1)+" of "+data.incidents().size()+" · "+human(crisis.phase().name()));
                append(body,"Reported breach origin: X "+crisis.originX()+" / Z "+crisis.originZ());
                append(body,"Assessed severity: "+crisis.severity()+" / 6 (not a Hunter rank)");
                append(body,"Witnessed region centers displayed: "+crisis.markers().size()+" of "+crisis.witnessedAreas());
                append(body,"Confirmed monster losses: "+crisis.confirmedLosses());
                append(body,"Cumulative Hunter deployments: "+crisis.deployedHunters()+" (not current troop positions)");
                append(body,"Reported world day: "+crisis.reportedDay());
                for(String line:row.lines())append(body,line);
            }
            append(body,"Return to the directory and refresh for updated reports. Owner-authorized live terrain and reinforcement requests are available in Live operations from either map tab.");
            lines=List.copyOf(body);reading=new ReadingLayout(h,84,11,lines.size(),page);page=reading.page;
            button("Previous",x+8,y+h-26,third,()->{page--;rebuildWidgets();},page>0,false);
            button("More",x+12+third,y+h-26,third,()->{page++;rebuildWidgets();},page+1<reading.pages,false);
            button("Back to directory",x+w-third-8,y+h-26,third,this::onClose,true,false);
        }else if(selected>=0&&parent.snapshot()!=null&&parent.snapshot().canEdit()){
            button("Live operations",x+8,y+h-26,half,()->{
                if(minecraft!=null&&selectedRow()!=null&&selectedRow().card() instanceof Crisis crisis)
                    minecraft.setScreen(new IncidentOperationsScreen(this,selectedId(),crisis.originX(),crisis.originZ()));
            },true,false);
            button("Back to directory",x+16+half,y+h-26,half,this::onClose,true,false);
        }else button("Back to directory",x+8,y+h-26,w-16,this::onClose,true,false);
    }
    private void append(List<FormattedCharSequence> out,String text){out.addAll(font.split(Component.literal(text),w-20));}
    private static String human(String text){return text.toLowerCase(Locale.ROOT).replace('_',' ');}
    private Button button(String label,int xx,int yy,int ww,Runnable run,boolean active,boolean selectedTab){
        String shortLabel=switch(label){
            case "Back to directory"->"Back";case "Previous"->"Prev";case "Previous incident"->"Prev incident";
            case "Next incident"->"Next";case "Regional map"->"Region";case "Witness map"->"Witness";
            case "Live operations"->"Live";default->label;
        };
        String visible=font.width(label)>ww-8?shortLabel:label;
        var b=addRenderableWidget(CivicTheme.button(Component.literal(visible),ignored->run.run())
                .bounds(xx,yy,ww,18).selected(selectedTab).build());
        if(font.width(label)>ww-8)b.setTooltip(Tooltip.create(Component.literal(label)));
        b.active=active;return b;
    }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float delta){
        CivicTheme.background(g,width,height);CivicTheme.panel(g,x,y,w,h,false);
        CivicTheme.section(g,font,"ASSOCIATION / COMMAND CENTER",x,y,w);
        CivicTheme.heading(g,font,"Society day "+data.day()+" · received incident records",x+8,y+21,w-16,1f,CivicTheme.TEXT);
        if(!ready){
            CivicTheme.line(g,font,"Increase window size to view the command center.",x+8,y+48,w-16,CivicTheme.MUTED);
            return;
        }
        if(mode==Mode.REPORT){
            for(int i=reading.first;i<reading.end;i++)g.drawString(font,lines.get(i),x+10,y+reading.y(i),CivicTheme.TEXT,false);
        }else renderMap(g);
    }
    private void renderMap(GuiGraphics g){
        var row=selectedRow();
        if(row==null){
            CivicTheme.wrap(g,font,"No reported incident is included in this response. This does not mean no emergencies exist. Browse Emergencies or clear the search.",
                    x+10,y+84,w-20,Math.max(1,(h-116)/11),CivicTheme.MUTED);
            return;
        }
        var crisis=(Crisis)row.card();
        CivicTheme.line(g,font,(selected+1)+"/"+data.incidents().size()+" · "+row.title()+" · Severity "+crisis.severity()+"/6",
                x+10,y+81,w-20,CivicTheme.GOLD);
        int px=x+10,py=y+94,pw=w-20,ph=IncidentCommandData.mapHeight(h);
        if(ph==0){
            CivicTheme.wrap(g,font,"Increase window height for the map, or use Report to read exact coordinates.",
                    x+10,y+95,w-20,Math.max(1,(h-130)/11),CivicTheme.MUTED);return;
        }
        CivicTheme.surface(g,px,py,pw,ph,CivicStyle.HEADER,CivicStyle.EDGE);
        for(int i=1;i<4;i++){
            int xx=px+i*pw/4,yy=py+i*ph/4;
            g.fill(xx,py+1,xx+1,py+ph-1,CivicStyle.EDGE);
            g.fill(px+1,yy,px+pw-1,yy+1,CivicStyle.EDGE);
        }
        boolean focused=mode==Mode.WITNESSES;
        var plot=data.fit(selected,focused,pw,ph);
        for(var marker:plot.witnesses())g.fill(px+marker.x()-2,py+marker.y()-2,px+marker.x()+3,py+marker.y()+3,CivicTheme.BLUE);
        for(var origin:plot.origins())if(origin.index()!=selected){
            var p=origin.pixel();g.fill(px+p.x()-2,py+p.y()-2,px+p.x()+3,py+p.y()+3,CivicTheme.MUTED);
        }
        for(var origin:plot.origins())if(origin.index()==selected){
            var p=origin.pixel();int xx=px+p.x(),yy=py+p.y();
            g.fill(xx-3,yy-1,xx+4,yy+2,CivicTheme.GOLD);g.fill(xx-1,yy-3,xx+2,yy+4,CivicTheme.GOLD);
        }
        CivicTheme.line(g,font,"N ↑ · X east / Z south",px+4,py+4,pw-8,CivicTheme.MUTED);
        CivicTheme.line(g,font,"Gold: selected breach X "+crisis.originX()+" / Z "+crisis.originZ(),x+10,y+h-47,w-20,CivicTheme.GOLD);
        String legend=focused?"Blue: "+crisis.markers().size()+"/"+crisis.witnessedAreas()+" witnessed centers · not terrain":
                "Grey: other reported breach origins · points may overlap · not terrain";
        CivicTheme.line(g,font,legend,x+10,y+h-36,w-20,focused?CivicTheme.BLUE:CivicTheme.MUTED);
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){if(minecraft!=null)minecraft.setScreen(parent);}
}
