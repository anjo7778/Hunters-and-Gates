package com.huntersandgates.client.settings;

import com.huntersandgates.currency.client.CurrencyClientLabels;

import com.huntersandgates.society.network.SocietyView.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Owner-only administration of the exact received native guild; never manufactures staff or funds. */
public final class GuildAdministrationScreen extends Screen {
    private enum Tab { FINANCES, PERSONNEL, LOGISTICS, DIPLOMACY }
    private final GuildManagementScreen origin;
    private final SocietyScreen parent;
    private final Snapshot snapshot;
    private final Row row;
    private final GuildPanel guild;
    private final GuildAdministration admin;
    private Tab tab=Tab.FINANCES;
    private int memberIndex,regionIndex,page,x,y,w,h;
    private ReadingLayout reading;
    private List<FormattedCharSequence> lines=List.of();
    GuildAdministrationScreen(GuildManagementScreen origin,SocietyScreen parent,Snapshot snapshot,Row row,GuildPanel guild){
        super(Component.literal("Guild administration"));
        if(snapshot==null||!snapshot.healthy()||snapshot.page()!=Page.OVERVIEW||!snapshot.rows().contains(row)
                ||snapshot.rows().stream().filter(r->r.id().equals(row.id())).count()!=1
                ||row.card()!=guild||!guild.owner()||guild.administration()==null)
            throw new IllegalArgumentException("Owner administration requires the exact native guild record");
        this.origin=origin;this.parent=parent;this.snapshot=snapshot;this.row=row;this.guild=guild;this.admin=guild.administration();
    }
    public boolean displays(String id){return row.id().equals(id);}
    public String guildId(){return row.id();}
    public String activeTab(){return tab.name();}
    public String selectedMemberTarget(){return guild.members().isEmpty()?"":guild.members().get(memberIndex).managementTarget();}
    public String selectedMemberGrade(){return guild.members().isEmpty()?"":guild.members().get(memberIndex).grade();}
    public long treasury(){return guild.treasury();}
    public int nativeRoster(){return admin.roster();}
    public boolean ready(){return reading!=null;}
    private boolean current(){return parent.snapshot()==snapshot&&!parent.pending();}
    @Override protected void init(){
        font=CivicTypography.body();w=Math.max(0,Math.min(680,width-16));h=Math.max(0,height-16);x=(width-w)/2;y=(height-h)/2;reading=null;
        int pitch=Math.max(11,font.lineHeight+2);
        var geometry=new GuildAdministrationLayout(w,h,pitch);
        if(!geometry.ready){
            if(w>=40&&h>=32)button("Back",8,h-26,w-16,this::onClose,true,false,"Return without submitting");
            return;
        }
        int top=geometry.controlsTop;
        for(Tab choice:Tab.values()){
            int i=choice.ordinal();String label=switch(choice){case FINANCES->"Finances";case PERSONNEL->"Personnel";case LOGISTICS->"Logistics";case DIPLOMACY->"Diplomacy";};
            button(label,geometry.tabX(i),geometry.tabY(i),geometry.tabWidth,()->{tab=choice;page=0;rebuildWidgets();},true,choice==tab,label);
        }
        var wrapped=new ArrayList<FormattedCharSequence>();
        int half=(w-24)/2,third=(w-24)/3;
        switch(tab){
            case FINANCES -> {
                button("Native management",8,top,w-16,this::nativeHub,true,false,"Open the original Hunter Society management controls");
                append(wrapped,"Native guild treasury: "+gold(guild.treasury()));
                append(wrapped,"Recorded daily salaries of listed living NPCs: "+gold(admin.dailySalary()));
                append(wrapped,"Scheduled funded regional-office upkeep: "+gold(admin.officeUpkeep())+" per society day.");
                append(wrapped,CurrencyClientLabels.text("New regional office setup: 500 guild Credits; funded days cost 25 per office."));
                append(wrapped,"These are recorded amounts, not a predicted balance. Recruitment bonuses, native contracts and other debits remain native.");
            }
            case LOGISTICS -> {
                button("Native management",8,top,w-16,this::nativeHub,true,false,"Open the native guild roster, team and procurement controls");
                append(wrapped,"Native roster entries: "+admin.roster()+" / 50.");
                append(wrapped,"Native recruitment target: "+(admin.target()<0?"Unavailable":admin.target()));
                append(wrapped,"Recorded native teams: "+admin.teams());
                append(wrapped,"Available listed Hunters: "+admin.available());
                append(wrapped,"Recovering listed Hunters: "+admin.recovering());
                append(wrapped,"Other current commitments: "+admin.committed());
                append(wrapped,"Native team assignment, equipment, procurement and raids remain owned by the original guild controls.");
            }
            case PERSONNEL -> {
                memberIndex=Math.clamp(memberIndex,0,Math.max(0,guild.members().size()-1));
                button("Previous member",8,top,half,()->{memberIndex--;page=0;rebuildWidgets();},memberIndex>0,false,"Previous disclosed member");
                button("Next member",16+half,top,half,()->{memberIndex++;page=0;rebuildWidgets();},memberIndex+1<guild.members().size(),false,"Next disclosed member");
                if(guild.members().isEmpty())append(wrapped,"No disclosed native guild members are available.");
                else{
                    var member=guild.members().get(memberIndex);
                    boolean manage=current()&&!member.managementTarget().isEmpty();
                    String[] roles={"MEMBER","OFFICER","VICE_MASTER"};String[] labels={"Member","Officer","Vice master"};
                    for(int i=0;i<roles.length;i++){
                        String role=roles[i];
                        button(labels[i],8+i*(third+4),top+22,third,()->grade(member,role),manage&&!role.equals(member.grade()),
                                role.equals(member.grade()),"Review assignment to "+labels[i]);
                    }
                    append(wrapped,"Member "+(memberIndex+1)+"/"+guild.members().size()+": "+member.name());
                    append(wrapped,"Registered Hunter rank: "+member.rank()+" · Administrative grade: "+human(member.grade()));
                    append(wrapped,manage?"An available ordinary member may receive an administrative grade after confirmation.":
                            "This member is not currently offered for administrative changes.");
                    append(wrapped,"A grade assignment does not change combat rank, powers, salary, guild ownership or native contracts. Existing native promotion rules continue.");
                }
            }
            case DIPLOMACY -> {
                regionIndex=Math.clamp(regionIndex,0,Math.max(0,admin.regions().size()-1));
                button("Previous region",8,top,half,()->{regionIndex--;page=0;rebuildWidgets();},regionIndex>0,false,"Previous actual region");
                button("Next region",16+half,top,half,()->{regionIndex++;page=0;rebuildWidgets();},regionIndex+1<admin.regions().size(),false,"Next actual region");
                append(wrapped,"Guild home: "+(admin.home()<0?"Unregistered":admin.homeName()));
                if(admin.regions().isEmpty())append(wrapped,"No other registered regions are available.");
                else{
                    var region=admin.regions().get(regionIndex);
                    button("Review office opening",8,top+22,w-16,()->openRegion(region),current()&&region.mayOpen(),false,
                            CurrencyClientLabels.text("Review 500 guild Credits setup and 25 per funded day"));
                    append(wrapped,"Region "+(regionIndex+1)+"/"+admin.regions().size()+": "+region.name());
                    append(wrapped,"Recorded national relation: "+human(region.relation()));
                    append(wrapped,"Ordinary reciprocal travel: "+(region.travel()?"Allowed":"Restricted"));
                    append(wrapped,"Emergency cooperation: "+(region.emergency()?"Allowed":"Restricted"));
                    append(wrapped,"Existing office: "+(region.office()?"Recorded":"None"));
                    append(wrapped,region.mayOpen()?"Office opening is currently offered; the native service rechecks travel, capacity and funds.":
                            "Office opening is not currently offered.");
                    append(wrapped,"Relations and border laws are governed by the Countries interface; guilds cannot rewrite national policy.");
                }
            }
        }
        lines=List.copyOf(wrapped);
        reading=new ReadingLayout(h,geometry.textTop(tab==Tab.PERSONNEL||tab==Tab.DIPLOMACY),pitch,lines.size(),page);page=reading.page;
        button("Previous",8,h-26,third,()->{page--;rebuildWidgets();},page>0,false,"Previous details");
        button("More",12+third,h-26,third,()->{page++;rebuildWidgets();},page+1<reading.pages,false,"More details");
        button("Back",w-third-8,h-26,third,this::onClose,true,false,"Return without submitting");
    }
    private static String gold(long amount){return String.format(Locale.ROOT,CurrencyClientLabels.text("%,d Credits"),amount);}
    private static String human(String value){return value.isBlank()?"Unavailable":value.replace('_',' ').toLowerCase(Locale.ROOT);}
    private void append(List<FormattedCharSequence> out,String text){out.addAll(font.split(Component.literal(text),w-20));}
    private Button button(String label,int xx,int yy,int ww,Runnable run,boolean active,boolean selected,String hint){
        var b=addRenderableWidget(CivicTheme.button(Component.literal(label),ignored->run.run()).bounds(x+xx,y+yy,ww,18).selected(selected).build());
        b.active=active;b.setTooltip(Tooltip.create(Component.literal(hint)));return b;
    }
    private void nativeHub(){
        if(minecraft!=null&&net.neoforged.fml.ModList.get().isLoaded("hunter_society"))
            com.nexshey.huntersociety.client.HunterSocietyClient.openHub();
    }
    private void grade(GuildMember member,String role){
        if(minecraft==null||!current()||!guild.members().contains(member)||member.managementTarget().isEmpty()||member.grade().equals(role)
                ||!java.util.Set.of("MEMBER","OFFICER","VICE_MASTER").contains(role))return;
        var action=new Action("guild_grade_"+role.toLowerCase(Locale.ROOT),"Assign "+human(role),"Confirm native administrative grade only.");
        minecraft.setScreen(new SocietyActionScreen(parent,action,row.id()+"/"+member.managementTarget(),
                member.name(),List.of("Current grade: "+human(member.grade()),"Requested grade: "+human(role),
                "Native salary, contract, rank and ownership are unchanged."),SocietyActionForm.of(action.verb()),guild,member.grade()));
    }
    private void openRegion(GuildRegion region){
        if(minecraft==null||!current()||!admin.regions().contains(region)||!region.mayOpen())return;
        var action=new Action("branch_open_region","Open regional office","Actual native costs, lawful travel and available office capacity are rechecked.");
        minecraft.setScreen(new SocietyActionScreen(parent,action,row.id()+"/"+region.country(),region.name(),
                List.of("Guild: "+row.title(),CurrencyClientLabels.text("Setup: 500 native guild Credits"),CurrencyClientLabels.text("Funded upkeep: 25 Credits per society day"),
                        "Recruitment salaries and signing bonuses are additional."),SocietyActionForm.of(action.verb()),guild));
    }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float delta){
        CivicTheme.background(g,width,height);CivicTheme.panel(g,x,y,w,h,false);
        CivicTheme.section(g,font,"SOCIETY / GUILD ADMINISTRATION",x,y,w);
        CivicTheme.heading(g,font,row.title(),x+8,y+21,w-16,1f,CivicTheme.TEXT);
        if(reading==null){
            if(w>=40&&h>=65)CivicTheme.line(g,font,"Enlarge this window to view this record.",x+8,y+48,w-16,CivicTheme.MUTED);
            return;
        }
        for(int i=reading.first;i<reading.end;i++)g.drawString(font,lines.get(i),x+10,y+reading.y(i),CivicTheme.TEXT,false);
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){if(minecraft!=null)minecraft.setScreen(origin);}
}
