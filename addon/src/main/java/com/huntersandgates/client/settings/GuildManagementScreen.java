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
    private final SocietyScreen parent;private final Row row;private final GuildPanel guild;
    private Tab tab=Tab.OVERVIEW;private int page,x,y,w,h,perPage,pages;
    private List<FormattedCharSequence> description=List.of();
    GuildManagementScreen(SocietyScreen parent,Row row,GuildPanel guild){
        super(Component.literal("Guild management"));this.parent=parent;this.row=row;this.guild=guild;
    }
    public boolean displays(String id){return row.id().equals(id);}
    @Override protected void init(){
        font=CivicTypography.body();w=Math.min(680,width-16);h=height-16;x=(width-w)/2;y=8;
        int third=(w-24)/3;
        button("Back to directory",x+w-third-8,y+h-26,third,this::onClose,true);
        if(h<160||w<120)return;
        for(Tab choice:Tab.values()){
            String label=switch(choice){case OVERVIEW->"Overview";case PERSONNEL->"Personnel";case OFFICES->"Regional offices";};
            button(label,x+8+choice.ordinal()*(third+4),y+36,third,()->{tab=choice;page=0;rebuildWidgets();},choice!=tab);
        }
        if(tab==Tab.OVERVIEW){
            var lines=new ArrayList<FormattedCharSequence>();
            for(String line:List.of("Leader: "+guild.leader(),guild.politics(),
                    "Public roster includes disclosed registered NPCs; private records are not listed.",
                    "Native guild operations remain available through the Hunter Society Hub."))
                lines.addAll(font.split(Component.literal(line),w-20));
            description=List.copyOf(lines);perPage=Math.max(1,(h-145)/11);
            pages=Math.max(1,(description.size()+perPage-1)/perPage);
            int i=0;for(Action action:row.actions()){
                if(!action.verb().equals("branch_open")&&!action.verb().equals("guild_sponsor"))continue;
                int half=(w-24)/2;
                button(action.label(),x+8+i++*(half+4),y+96,half,()->submit(action,row.id(),row.title(),row.lines()),true);
            }
        }else if(tab==Tab.PERSONNEL){
            perPage=Math.max(1,(h-90)/25);pages=Math.max(1,(guild.members().size()+perPage-1)/perPage);
        }else {
            perPage=1;pages=Math.max(1,guild.offices().size());
        }
        page=Math.clamp(page,0,pages-1);
        if(tab==Tab.OFFICES&&!guild.offices().isEmpty()){
            var office=guild.offices().get(page);
            if(office.mayClose())button("Close office",x+8,y+99,Math.min(124,w-16),()->submit(
                    new Action("branch_close","Close office","Withdraw unaccepted regional offers and stop future upkeep."),
                    row.id()+"/"+office.country(),office.name(),List.of(office.funded()?"Funded regional office":"Suspended regional office",
                    office.lastRecruitment())),true);
        }
        button("Previous",x+8,y+h-26,third,()->{page--;rebuildWidgets();},page>0);
        button("More",x+12+third,y+h-26,third,()->{page++;rebuildWidgets();},page+1<pages);
    }
    private Button button(String label,int xx,int yy,int ww,Runnable run,boolean active){
        var b=addRenderableWidget(CivicTheme.button(Component.literal(label),ignored->run.run()).bounds(xx,yy,ww,18).build());b.active=active;return b;
    }
    private void submit(Action action,String target,String title,List<String> details){
        if(minecraft==null)return;
        minecraft.setScreen(parent);parent.openAction(action,target,title,details,guild);
    }
    private static String human(String s){return s.replace('_',' ').toLowerCase(Locale.ROOT);}
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float delta){
        CivicTheme.background(g,width,height);CivicTheme.panel(g,x,y,w,h,false);
        CivicTheme.section(g,font,guild.owner()?"SOCIETY / GUILD MANAGEMENT":"SOCIETY / PUBLIC GUILD",x,y,w);
        CivicTheme.heading(g,font,row.title(),x+8,y+21,w-16,1f,CivicTheme.TEXT);
        if(h<160||w<120){CivicTheme.line(g,font,"Increase window size to view the guild.",x+8,y+48,w-16,CivicTheme.MUTED);return;}
        if(tab==Tab.OVERVIEW){
            String[] labels={"Disclosed NPCs","Regional offices","Treasury"};
            String[] values={Integer.toString(guild.members().size()),Integer.toString(guild.offices().size()),
                    guild.owner()?String.format(Locale.ROOT,"%,d G",guild.treasury()):"Owner only"};
            int span=w-16;
            for(int i=0;i<3;i++)CivicTheme.metric(g,font,x+8+i*span/3,y+57,(i+1)*span/3-i*span/3-4,35,labels[i],values[i],0,CivicTheme.TEXT);
            for(int i=page*perPage;i<Math.min(description.size(),(page+1)*perPage);i++)
                g.drawString(font,description.get(i),x+10,y+118+(i-page*perPage)*11,CivicTheme.TEXT,false);
        }else if(tab==Tab.PERSONNEL){
            if(guild.members().isEmpty())CivicTheme.line(g,font,"No disclosed registered NPC members.",x+10,y+61,w-20,CivicTheme.MUTED);
            for(int i=page*perPage;i<Math.min(guild.members().size(),(page+1)*perPage);i++){
                var member=guild.members().get(i);int yy=y+59+(i-page*perPage)*25;
                CivicTheme.surface(g,x+8,yy,w-16,23,CivicStyle.HEADER,CivicStyle.EDGE);
                CivicTheme.line(g,font,member.name(),x+14,yy+3,w-84,CivicTheme.TEXT);
                CivicTheme.line(g,CivicTypography.rank(),member.rank(),x+w-58,yy+4,43,CivicTheme.BLUE);
                if(!member.grade().isEmpty())CivicTheme.line(g,font,human(member.grade()),x+14,yy+13,w-84,CivicTheme.MUTED);
            }
        }else if(guild.offices().isEmpty())CivicTheme.line(g,font,"No regional offices recorded.",x+10,y+61,w-20,CivicTheme.MUTED);
        else{
            var office=guild.offices().get(page);
            CivicTheme.heading(g,font,office.name(),x+10,y+61,w-20,1f,CivicTheme.TEXT);
            CivicTheme.line(g,font,office.funded()?"Funded · open":"Suspended",x+10,y+79,w-20,office.funded()?CivicStyle.GOOD:CivicTheme.GOLD);
            CivicTheme.wrap(g,font,office.lastRecruitment(),x+10,y+123,w-20,Math.max(0,(h-151)/11),CivicTheme.MUTED);
        }
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){if(minecraft!=null)minecraft.setScreen(parent);}
}
