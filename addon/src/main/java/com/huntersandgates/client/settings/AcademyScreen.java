package com.huntersandgates.client.settings;

import com.huntersandgates.society.network.SocietyView.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Existing academy, disclosed instructor specialties and authenticated NPC mentor selection. */
public final class AcademyScreen extends Screen {
    private final SocietyScreen parent;
    private final Row row;
    private final AcademyPanel academy;
    private boolean instructors;
    private int page,x,y,w,h;
    private ReadingLayout layout;
    private AcademyInstructorLayout instructorLayout;
    private List<FormattedCharSequence> summary=List.of();
    AcademyScreen(SocietyScreen parent,Row row,AcademyPanel academy){
        super(Component.literal("Hunter academy"));this.parent=parent;this.row=row;this.academy=academy;
    }
    public boolean displays(String id){return row.id().equals(id);}
    public boolean showingInstructors(){return instructors;}
    @Override protected void init(){
        font=CivicTypography.body();w=Math.min(680,width-16);h=height-16;x=(width-w)/2;y=8;layout=null;
        if(w<120||h<160){
            button("Back to directory",x+5,y+h-26,w-10,this::onClose,true);return;
        }
        instructorLayout=new AcademyInstructorLayout(w);
        int half=(w-24)/2,third=(w-24)/3;
        button("Overview",x+8,y+36,half,()->{instructors=false;page=0;rebuildWidgets();},instructors);
        button("Instructors",x+16+half,y+36,half,()->{instructors=true;page=0;rebuildWidgets();},!instructors);
        if(instructors){
            layout=new ReadingLayout(h,64,instructorLayout.pitch,academy.instructors().size(),page);page=layout.page;
            for(int i=layout.first;i<layout.end;i++){
                var instructor=academy.instructors().get(i);
                if(academy.canAssign()&&!instructor.assignmentTarget().isEmpty()){
                    var assignButton=button("Assign "+instructor.name(),x+instructorLayout.actionX,
                            y+layout.y(i)+instructorLayout.actionY,instructorLayout.actionWidth,
                            ()->assign(instructor),true);
                    assignButton.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Assign an eligible NPC student to "+instructor.name())));
                }
            }
        }else{
            var lines=new ArrayList<FormattedCharSequence>();
            if(instructorLayout.compact){
                for(String metric:List.of("Listed instructors: "+academy.instructors().size(),
                        "Mentored NPCs: "+academy.students(),"Completed lessons: "+academy.completedLessons()))
                    lines.addAll(font.split(Component.literal(metric),w-20));
            }
            for(String text:List.of("Region: "+academy.region(),
                    "This academy records existing NPC mentorships and completed lessons.",
                    "Students need compatible specialties and current residence in the same country. Instructors must be sufficiently experienced and available.",
                    "Each instructor may mentor up to four students. Native tuition, fatigue and work time govern actual completed lessons.",
                    academy.canAssign()?"Select a published instructor to assign a unique, compatible NPC student. Assignment itself does not charge tuition or grant experience.":"NPC mentorship assignments are managed by the world owner.",
                    "Personal practical courses and examinations are available in the Your courses section. Your certificates do not change native rank or abilities."))
                lines.addAll(font.split(Component.literal(text),w-20));
            summary=List.copyOf(lines);layout=new ReadingLayout(h,instructorLayout.compact?64:108,11,summary.size(),page);page=layout.page;
        }
        button("Previous",x+8,y+h-26,third,()->{page--;rebuildWidgets();},page>0);
        button("More",x+12+third,y+h-26,third,()->{page++;rebuildWidgets();},page+1<layout.pages);
        button("Back to directory",x+w-third-8,y+h-26,third,this::onClose,true);
    }
    private Button button(String label,int xx,int yy,int ww,Runnable run,boolean active){
        String visible=w<290?switch(label){case "Back to directory"->"Back";case "Previous"->"Prev";default->label;}:label;
        var b=addRenderableWidget(CivicTheme.button(Component.literal(visible),ignored->run.run()).bounds(xx,yy,ww,18).build());
        if(!visible.equals(label))b.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(label)));
        b.active=active;return b;
    }
    private void assign(AcademyInstructor instructor){
        if(minecraft==null)return;
        String target=academy.target(instructor);
        var action=new Action("academy_assign","Assign NPC student",
                "Enter the full name of a disclosed, compatible NPC student in this region. Existing native mentor eligibility is checked. Lessons are paid when performed.");
        minecraft.setScreen(parent);
        parent.openAction(action,target,instructor.name()+" · "+instructor.specialty(),List.of(),academy);
    }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float partial){
        CivicTheme.background(g,width,height);CivicTheme.panel(g,x,y,w,h,false);
        CivicTheme.section(g,font,"ACADEMIES / TRAINING NETWORK",x,y,w);
        CivicTheme.heading(g,font,row.title(),x+8,y+21,w-16,1f,CivicTheme.TEXT);
        if(layout==null){CivicTheme.line(g,font,"Increase the window size to inspect the academy.",x+8,y+49,w-16,CivicTheme.MUTED);return;}
        if(instructors){
            if(layout.count==0)CivicTheme.line(g,font,"No published local instructors.",x+10,y+64,w-20,CivicTheme.MUTED);
            for(int i=layout.first;i<layout.end;i++){
                var instructor=academy.instructors().get(i);int yy=y+layout.y(i);
                CivicTheme.surface(g,x+8,yy,w-16,instructorLayout.cardHeight,CivicStyle.HEADER,CivicStyle.EDGE);
                CivicTheme.line(g,font,instructor.name(),x+14,yy+6,w-28,CivicTheme.TEXT);
                boolean action=academy.canAssign()&&!instructor.assignmentTarget().isEmpty();
                CivicTheme.line(g,font,instructor.specialty().toLowerCase(Locale.ROOT).replace('_',' '),
                        x+14,yy+instructorLayout.specialtyY,instructorLayout.specialtyWidth(action),CivicTheme.BLUE);
            }
        }else{
            String[] labels={"Listed instructors","Mentored NPCs","Completed lessons"};
            int[] values={academy.instructors().size(),academy.students(),academy.completedLessons()};
            int span=w-16;
            if(!instructorLayout.compact)for(int i=0;i<3;i++)CivicTheme.metric(g,font,x+8+i*span/3,y+58,(i+1)*span/3-i*span/3-4,40,
                    labels[i],String.format(Locale.ROOT,"%,d",values[i]),2,CivicTheme.TEXT);
            for(int i=layout.first;i<layout.end;i++)g.drawString(font,summary.get(i),x+10,y+layout.y(i),CivicTheme.TEXT,false);
        }
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){if(minecraft!=null)minecraft.setScreen(parent);}
}
