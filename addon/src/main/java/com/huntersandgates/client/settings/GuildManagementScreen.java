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

/** Uses existing native guild ownership and office actions; no new guild or treasury state. */
public final class GuildManagementScreen extends Screen {
    private enum Tab { OVERVIEW, PERSONNEL, OFFICES }
    private final SocietyScreen parent;private final Snapshot source;private final Row row;private final GuildPanel guild;
    private Tab tab=Tab.OVERVIEW;private int page,officeIndex,x,y,w,h;
    private GuildPanelLayout geometry;
    private ReadingLayout reading;
    private List<FormattedCharSequence> description=List.of();
    GuildManagementScreen(SocietyScreen parent,Row row,GuildPanel guild){
        super(Component.literal("Guild management"));this.parent=parent;this.source=parent.snapshot();this.row=row;this.guild=guild;
    }
    public boolean displays(String id){return row.id().equals(id);}
    @Override protected void init(){
        font=CivicTypography.body();w=Math.min(680,Math.max(0,width-16));h=Math.max(0,height-16);x=(width-w)/2;y=(height-h)/2;
        reading=null;geometry=null;
        if(h<160||w<120){
            if(h>=28&&w>=32)button("Back to directory",x+8,y+h-26,w-16,this::onClose,true);
            return;
        }
        geometry=new GuildPanelLayout(w);
        int third=(w-24)/3,half=(w-24)/2;
        for(Tab choice:Tab.values()){
            String label=switch(choice){case OVERVIEW->"Overview";case PERSONNEL->"Personnel";case OFFICES->"Regional offices";};
            button(label,x+8+choice.ordinal()*(third+4),y+36,third,()->{tab=choice;page=0;officeIndex=0;rebuildWidgets();},choice!=tab);
        }
        var lines=new ArrayList<FormattedCharSequence>();
        if(tab==Tab.OVERVIEW){
            if(geometry.compact){
                append(lines,"Disclosed NPCs: "+guild.members().size());
                append(lines,"Regional offices: "+guild.offices().size());
                append(lines,"Treasury: "+treasury());
            }
            for(String line:List.of("Leader: "+guild.leader(),guild.politics(),
                    "Public roster includes disclosed registered NPCs; private records are not listed.",
                    "Native guild operations remain available through the Hunter Society Hub."))append(lines,line);
            int i=0;
            if(guild.owner()&&guild.administration()!=null){
                button("Administration",x+8+i++*(third+4),y+geometry.overviewActionY,third,
                        ()->{if(minecraft!=null&&parent.snapshot()==source&&!parent.pending())
                            minecraft.setScreen(new GuildAdministrationScreen(this,parent,source,row,guild));},
                        parent.snapshot()==source&&!parent.pending());
            }
            for(String verb:List.of("branch_open","guild_sponsor")){
                var action=row.actions().stream().filter(a->a.verb().equals(verb)).findFirst().orElse(null);
                if(action!=null)button(action.label(),x+8+i++*(third+4),y+geometry.overviewActionY,third,
                        ()->submit(action,row.id(),row.title(),row.lines()),true);
            }
            description=List.copyOf(lines);
            reading=new ReadingLayout(h,geometry.overviewTextY,11,description.size(),page);
        }else if(tab==Tab.PERSONNEL){
            reading=new ReadingLayout(h,64,geometry.memberPitch,guild.members().size(),page);
        }else{
            officeIndex=Math.clamp(officeIndex,0,Math.max(0,guild.offices().size()-1));
            button("Previous office",x+8,y+58,half,()->{officeIndex--;page=0;rebuildWidgets();},officeIndex>0);
            button("Next office",x+16+half,y+58,half,()->{officeIndex++;page=0;rebuildWidgets();},officeIndex+1<guild.offices().size());
            if(guild.offices().isEmpty())append(lines,"No regional offices recorded.");
            else{
                var office=guild.offices().get(officeIndex);
                append(lines,"Office "+(officeIndex+1)+" of "+guild.offices().size()+": "+office.name());
                append(lines,office.funded()?"Funded · open":"Suspended");
                append(lines,office.lastRecruitment());
                if(office.mayClose())button("Close office",x+8,y+geometry.officeActionY,Math.min(124,w-16),()->submit(
                        new Action("branch_close","Close office","Withdraw unaccepted regional offers and stop future upkeep."),
                        row.id()+"/"+office.country(),office.name(),List.of(office.funded()?"Funded regional office":"Suspended regional office",
                        office.lastRecruitment())),true);
            }
            description=List.copyOf(lines);
            reading=new ReadingLayout(h,geometry.officeTextY,11,description.size(),page);
        }
        page=reading.page;
        button("Previous",x+8,y+h-26,third,()->{page--;rebuildWidgets();},page>0);
        button("More",x+12+third,y+h-26,third,()->{page++;rebuildWidgets();},page+1<reading.pages);
        button("Back to directory",x+w-third-8,y+h-26,third,this::onClose,true);
    }
    private void append(List<FormattedCharSequence> lines,String text){lines.addAll(font.split(Component.literal(text),w-20));}
    private String treasury(){return guild.owner()?String.format(Locale.ROOT,"%,d G",guild.treasury()):"Owner only";}
    private Button button(String label,int xx,int yy,int ww,Runnable run,boolean active){
        String visible=font.width(label)>ww-8?switch(label){
            case "Back to directory"->"Back";case "Previous"->"Prev";case "Regional offices"->"Offices";
            case "Previous office"->"Prev office";default->label;
        }:label;
        var b=addRenderableWidget(CivicTheme.button(Component.literal(visible),ignored->run.run()).bounds(xx,yy,ww,18).build());
        if(!visible.equals(label)||font.width(label)>ww-8)b.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(label)));
        b.active=active;return b;
    }
    private void submit(Action action,String target,String title,List<String> details){
        if(minecraft==null||parent.snapshot()!=source||parent.pending())return;
        minecraft.setScreen(parent);parent.openAction(action,target,title,details,guild);
    }
    private static String human(String s){return s.replace('_',' ').toLowerCase(Locale.ROOT);}
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float delta){
        CivicTheme.background(g,width,height);CivicTheme.panel(g,x,y,w,h,false);
        CivicTheme.section(g,font,guild.owner()?"SOCIETY / GUILD MANAGEMENT":"SOCIETY / PUBLIC GUILD",x,y,w);
        CivicTheme.heading(g,font,row.title(),x+8,y+21,w-16,1f,CivicTheme.TEXT);
        if(reading==null){CivicTheme.line(g,font,"Increase window size to view the guild.",x+8,y+48,w-16,CivicTheme.MUTED);return;}
        if(tab==Tab.PERSONNEL){
            if(guild.members().isEmpty())CivicTheme.line(g,font,"No disclosed registered NPC members.",x+10,y+64,w-20,CivicTheme.MUTED);
            for(int i=reading.first;i<reading.end;i++){
                var member=guild.members().get(i);int yy=y+reading.y(i);
                CivicTheme.surface(g,x+8,yy,w-16,geometry.memberPitch-2,CivicStyle.HEADER,CivicStyle.EDGE);
                if(geometry.compact){
                    CivicTheme.line(g,font,member.name(),x+14,yy+3,w-28,CivicTheme.TEXT);
                    CivicTheme.line(g,CivicTypography.rank(),member.rank(),x+14,yy+13,w-28,CivicTheme.BLUE);
                    if(!member.grade().isEmpty())CivicTheme.line(g,font,human(member.grade()),x+14,yy+23,w-28,CivicTheme.MUTED);
                }else{
                    CivicTheme.line(g,font,member.name(),x+14,yy+3,w-84,CivicTheme.TEXT);
                    CivicTheme.line(g,CivicTypography.rank(),member.rank(),x+w-58,yy+4,43,CivicTheme.BLUE);
                    if(!member.grade().isEmpty())CivicTheme.line(g,font,human(member.grade()),x+14,yy+13,w-84,CivicTheme.MUTED);
                }
            }
            return;
        }
        if(tab==Tab.OVERVIEW&&!geometry.compact){
            String[] labels={"Disclosed NPCs","Regional offices","Treasury"};
            String[] values={Integer.toString(guild.members().size()),Integer.toString(guild.offices().size()),treasury()};
            int span=w-16;
            for(int i=0;i<3;i++)CivicTheme.metric(g,font,x+8+i*span/3,y+57,(i+1)*span/3-i*span/3-4,35,labels[i],values[i],0,CivicTheme.TEXT);
        }
        for(int i=reading.first;i<reading.end;i++)g.drawString(font,description.get(i),x+10,y+reading.y(i),CivicTheme.TEXT,false);
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){if(minecraft!=null)minecraft.setScreen(parent);}
}
