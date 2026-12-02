package com.huntersandgates.client.settings;

import com.huntersandgates.society.network.SocietyView.*;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Public overview and processing notices; no additional requests or private records. */
public final class SocietyOverviewScreen extends Screen {
    private final SocietyScreen parent;
    private final SocietyOverviewData data;
    private boolean notices,grid;
    private int x,y,w,h,page;
    private ReadingLayout reading;
    private List<FormattedCharSequence> lines=List.of();
    SocietyOverviewScreen(SocietyScreen parent,Snapshot snapshot){
        super(Component.literal("Society dashboard"));this.parent=parent;
        if(snapshot==null||!snapshot.healthy()||snapshot.page()!=Page.OVERVIEW)
            throw new IllegalArgumentException("Overview requires a healthy public overview response");
        data=SocietyOverviewData.from(snapshot.cycle(),snapshot.rows().stream()
                .filter(row->row.card() instanceof Plain&&row.actions().isEmpty())
                .map(row->new SocietyOverviewData.Entry(row.id(),row.title(),row.lines())).toList());
    }
    public boolean displays(String id){return data.includes(id);}
    public boolean hasCoreRecords(){return data.hasCoreRecords();}
    public boolean showingNotices(){return notices;}
    public int noticeCount(){return data.notices().size();}
    public long snapshotDay(){return data.day();}
    @Override protected void init(){
        font=CivicTypography.body();w=Math.min(680,Math.max(0,width-16));h=Math.max(0,height-16);
        x=(width-w)/2;y=(height-h)/2;reading=null;grid=false;
        if(w<120||h<160){
            if(w>=32&&h>=28)button("Back to directory","Back",x+8,y+h-26,w-16,this::onClose,true,false);
            return;
        }
        int half=(w-24)/2,third=(w-24)/3;
        button("Overview","Overview",x+8,y+36,half,()->{notices=false;page=0;rebuildWidgets();},notices,!notices);
        button("Notices","Notices",x+16+half,y+36,half,()->{notices=true;page=0;rebuildWidgets();},!notices,notices);
        grid=!notices&&data.showMetricGrid(w,h);
        var text=new ArrayList<FormattedCharSequence>();
        append(text,"Public snapshot · Society day "+data.day()+". Return to the directory and refresh to update.");
        if(!data.hasCoreRecords())append(text,"Some core overview records are missing from this directory page. Select Summary and clear the search for a fuller view.");
        if(notices){
            append(text,"Processing and registry notices included in this snapshot, not a live emergency feed or personal unread inbox.");
            if(data.notices().isEmpty())append(text,"No processing notice is included in the current response.");
            else for(var notice:data.notices())appendRecord(text,notice);
            if(!data.includes("registry-capacity"))append(text,"No registry-capacity notice is included in the current response.");
            append(text,"Open Association for reported emergencies, or News for recorded events.");
        }else{
            append(text,"Native identity counts are population aggregates, not the number of disclosed Hunter profiles.");
            if(data.summaries().isEmpty())append(text,"No summary records are included in this response.");
            else for(var summary:data.summaries())appendRecord(text,summary);
        }
        lines=List.copyOf(text);reading=new ReadingLayout(h,grid?146:64,11,lines.size(),page);page=reading.page;
        button("Previous","Prev",x+8,y+h-26,third,()->{page--;rebuildWidgets();},page>0,false);
        button("More","More",x+12+third,y+h-26,third,()->{page++;rebuildWidgets();},page+1<reading.pages,false);
        button("Back to directory","Back",x+w-third-8,y+h-26,third,this::onClose,true,false);
    }
    private void append(List<FormattedCharSequence> out,String text){out.addAll(font.split(Component.literal(text),w-20));}
    private void appendRecord(List<FormattedCharSequence> out,SocietyOverviewData.Entry entry){
        append(out,"— "+entry.title()+" —");
        for(String line:entry.lines())append(out,line);
    }
    private Button button(String label,String shortLabel,int xx,int yy,int ww,Runnable run,boolean active,boolean selected){
        String visible=font.width(label)>ww-8?shortLabel:label;
        var b=addRenderableWidget(CivicTheme.button(Component.literal(visible),ignored->run.run())
                .bounds(xx,yy,ww,18).selected(selected).build());
        if(font.width(label)>ww-8)b.setTooltip(Tooltip.create(Component.literal(label)));
        b.active=active;return b;
    }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float partial){
        CivicTheme.background(g,width,height);CivicTheme.panel(g,x,y,w,h,false);
        CivicTheme.section(g,font,notices?"SOCIETY / PROCESSING NOTICES":"SOCIETY / DASHBOARD",x,y,w);
        CivicTheme.heading(g,font,"Society day "+data.day()+" · last received snapshot",x+8,y+21,w-16,1f,CivicTheme.TEXT);
        if(reading==null){
            CivicTheme.line(g,font,"Increase window size to view the dashboard.",x+8,y+48,w-16,CivicTheme.MUTED);
            return;
        }
        if(grid){
            int span=w-16;
            for(int i=0;i<data.metrics().size();i++){
                var m=data.metrics().get(i);int col=i%3;
                CivicTheme.metric(g,font,x+8+col*span/3,y+60+i/3*42,
                        (col+1)*span/3-col*span/3-4,40,m.label(),m.display(),m.icon(),CivicTheme.TEXT);
            }
        }
        for(int i=reading.first;i<reading.end;i++)g.drawString(font,lines.get(i),x+10,y+reading.y(i),CivicTheme.TEXT,false);
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){if(minecraft!=null)minecraft.setScreen(parent);}
}
