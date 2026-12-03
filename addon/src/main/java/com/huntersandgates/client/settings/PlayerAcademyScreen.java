package com.huntersandgates.client.settings;

import com.huntersandgates.society.network.SocietyView.*;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Personal academy qualifications, with only the server's currently offered actions. */
public final class PlayerAcademyScreen extends Screen {
    private final SocietyScreen parent;
    private final Snapshot snapshot;
    private final Row row;
    private final PlayerAcademy course;
    private int x,y,w,h,page;
    private boolean certificates;
    private ReadingLayout reading;
    private List<FormattedCharSequence> lines=List.of();
    PlayerAcademyScreen(SocietyScreen parent,Snapshot snapshot,Row row){
        super(Component.literal("Academy qualifications"));
        if(snapshot==null||!snapshot.healthy()||snapshot.page()!=Page.ACADEMY||!snapshot.rows().contains(row)
                ||snapshot.rows().stream().filter(r->r.id().equals(row.id())).count()!=1
                ||!(row.card() instanceof PlayerAcademy actual))
            throw new IllegalArgumentException("Academy course needs a unique personal record");
        this.parent=parent;this.snapshot=snapshot;this.row=row;this.course=actual;
    }
    public boolean displays(String id){return row.id().equals(id);}
    public boolean showingCertificates(){return certificates;}
    public int certificateCount(){return course.certificates().size();}
    public int progress(){return course.progress();}
    public int required(){return course.required();}
    public boolean enrolled(){return course.enrolled();}
    public boolean ready(){return reading!=null;}
    public long snapshotDay(){return snapshot.cycle();}
    public boolean canExam(){return offered("academy_exam");}
    private boolean current(){return parent.snapshot()==snapshot&&!parent.pending();}
    private boolean offered(String verb){return current()&&row.actions().stream().anyMatch(a->a.verb().equals(verb));}
    @Override protected void init(){
        font=CivicTypography.body();w=Math.max(0,Math.min(680,width-16));h=Math.max(0,height-16);x=(width-w)/2;y=(height-h)/2;reading=null;
        int pitch=Math.max(11,font.lineHeight+2);
        if(w<180||!ReadingLayout.canFit(h,105,pitch)){
            if(w>=40&&h>=32)button("Back",8,h-26,w-16,this::onClose,true,false,"Return without applying");
            return;
        }
        int half=(w-24)/2,third=(w-24)/3;
        button("Course",8,36,half,()->{certificates=false;page=0;rebuildWidgets();},true,!certificates,"Your current course and examination");
        button("Certificates",16+half,36,half,()->{certificates=true;page=0;rebuildWidgets();},true,certificates,"Earned personal qualifications");
        var wrapped=new ArrayList<FormattedCharSequence>();
        int top=64;
        if(certificates){
            String[] names={"Field fundamentals","Advanced field practice","Elite field qualification"};
            if(course.certificates().isEmpty())append(wrapped,"No practical qualification has been earned yet.");
            for(int i=0;i<course.certificates().size();i++){
                var c=course.certificates().get(i);append(wrapped,names[i]);
                append(wrapped,"Academy region #"+(c.country()+1)+" · Awarded society day "+c.awarded());
            }
            append(wrapped,"These are earned personal academic records, not combat ranks or new abilities.");
        }else{
            int slots=Math.max(1,row.actions().size());
            int bw=(w-16-(slots-1)*4)/slots;
            for(int i=0;i<row.actions().size();i++){
                var action=row.actions().get(i);
                button(action.label(),8+i*(bw+4),80,bw,()->review(action),current(),false,action.valueHint());
            }
            top=105;
            for(String detail:row.lines())append(wrapped,detail);
            if(course.enrolled())append(wrapped,"Enrolled on society day "+course.started()+".");
            append(wrapped,"Course sequence: 1 new verified clear, then 3, then 5. The instructor must be available when you enroll and take your exam.");
            append(wrapped,"There is no tuition or automatic training reward in this practical qualification track.");
            if(!current())append(wrapped,"Refresh this record before taking any further action.");
        }
        lines=List.copyOf(wrapped);reading=new ReadingLayout(h,top,pitch,lines.size(),page);page=reading.page;
        button("Previous",8,h-26,third,()->{page--;rebuildWidgets();},page>0,false,"Previous page");
        button("More",12+third,h-26,third,()->{page++;rebuildWidgets();},page+1<reading.pages,false,"Next page");
        button("Back",w-third-8,h-26,third,this::onClose,true,false,"Return without applying");
    }
    private void append(List<FormattedCharSequence> out,String text){out.addAll(font.split(Component.literal(text),w-20));}
    private Button button(String label,int xx,int yy,int ww,Runnable run,boolean active,boolean selected,String hint){
        var b=addRenderableWidget(CivicTheme.button(Component.literal(label),ignored->run.run()).bounds(x+xx,y+yy,ww,18).selected(selected).build());
        b.active=active;b.setTooltip(Tooltip.create(Component.literal(hint.isBlank()?label:label+" · "+hint)));return b;
    }
    private void review(Action action){
        if(minecraft==null||reading==null||!current()||!row.actions().contains(action))return;
        minecraft.setScreen(parent);parent.openAction(action,row.id(),row.title(),row.lines(),row.card());
    }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float delta){
        CivicTheme.background(g,width,height);CivicTheme.panel(g,x,y,w,h,false);
        CivicTheme.section(g,font,"ACADEMY / YOUR QUALIFICATIONS",x,y,w);
        CivicTheme.heading(g,font,certificates?"Earned certificates":course.nextCourse(),x+8,y+21,w-16,1f,CivicTheme.TEXT);
        if(reading==null){
            if(w>=40&&h>=65)CivicTheme.line(g,font,"Enlarge this window to view this record.",x+8,y+48,w-16,CivicTheme.MUTED);
            return;
        }
        if(!certificates){
            String status=course.enrolled()?course.progress()+"/"+course.required()+" new verified clears":course.required()==0?"All 3 courses complete":"Not enrolled · "+course.required()+" new clears required";
            CivicTheme.line(g,font,status,x+10,y+61,w-20,course.ready()?CivicTheme.GREEN:CivicTheme.BLUE);
            if(course.enrolled()){
                int bar=w-20;CivicTheme.surface(g,x+10,y+72,bar,5,CivicStyle.HEADER,CivicStyle.EDGE);
                int filled=(int)((long)(bar-2)*course.progress()/course.required());
                if(filled>0)g.fill(x+11,y+73,x+11+filled,y+76,CivicTheme.GREEN);
            }
        }
        for(int i=reading.first;i<reading.end;i++)g.drawString(font,lines.get(i),x+10,y+reading.y(i),CivicTheme.TEXT,false);
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){if(minecraft!=null)minecraft.setScreen(parent);}
}
