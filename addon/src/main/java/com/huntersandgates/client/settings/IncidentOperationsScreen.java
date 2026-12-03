package com.huntersandgates.client.settings;

import com.huntersandgates.society.network.IncidentOperationsView;
import com.huntersandgates.society.network.IncidentOperationsView.*;
import static com.huntersandgates.society.network.IncidentOperationsView.*;
import com.huntersandgates.society.network.SocietyNetwork;
import com.huntersandgates.society.network.SocietyView.Page;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Live owner view; periodic reads are bounded, and a confirmed request is never retried automatically. */
public final class IncidentOperationsScreen extends Screen {
    private static final long POLL_NS=2_000_000_000L, STALE_NS=5_000_000_000L, TIMEOUT_NS=10_000_000_000L;
    private final IncidentCommandScreen parent;
    private final String target;
    private final int breachX,breachZ;
    private IncidentOperationsView view;
    private long revision,requestId=-1,requestedAt,lastReceived,lastPoll,confirmStarted;
    private boolean dispatching,confirming,details,ready,stale,selecting,confirmRecall;
    private java.util.UUID selectedHunter;
    private int focus,page,pickerPage,x,y,w,h;
    private IncidentPickerLayout pickerLayout;
    private String message="Waiting for the first server observation.";
    private IncidentCommandFeedback feedback=IncidentCommandFeedback.none();
    private ReadingLayout reading;
    private List<FormattedCharSequence> text=List.of();

    IncidentOperationsScreen(IncidentCommandScreen parent,String target,int breachX,int breachZ){
        super(Component.literal("Live incident operations"));this.parent=parent;this.target=target;
        this.breachX=breachX;this.breachZ=breachZ;
    }
    String target(){return target;}
    long revision(){return revision;}
    int focus(){return focus;}
    String requestValue(String verb){
        if(verb.equals("incident_dispatch")&&selecting){
            if(selectedCandidate()==null)throw new IllegalStateException("No eligible selected Hunter");
            return focus+"|"+selectedHunter;
        }
        return Integer.toString(focus);
    }
    private Candidate selectedCandidate(){
        if(view==null||selectedHunter==null)return null;
        return view.candidates().stream().filter(c->c.id().equals(selectedHunter)).findFirst().orElse(null);
    }
    private int candidateIndex(){return selectedCandidate()==null?-1:view.candidates().indexOf(selectedCandidate());}
    private boolean canSubmit(){return dispatchAvailable()&&(!selecting||selectedCandidate()!=null);}
    private void chooseCandidate(int index){
        if(!dispatchAvailable()||pending()||confirming||index<0||index>=view.candidates().size())return;
        selectedHunter=view.candidates().get(index).id();rebuildWidgets();
    }
    private void pickHunter(){
        selecting=true;details=false;confirming=false;selectedHunter=null;pickerPage=0;
        if(view!=null&&!view.candidates().isEmpty())selectedHunter=view.candidates().getFirst().id();
        rebuildWidgets();
    }
    public boolean displays(String id){return target.equals(id);}
    public boolean received(){return fresh();}
    public int sampleCount(){return view==null?0:view.terrain().size();}
    public int responderCount(){return view==null?0:view.responders().size();}
    public int onMapResponderCount(){return fresh()?view.onMapCount():0;}
    public boolean showingDetails(){return details;}
    public String commandFeedbackState(){return feedback.state().name();}
    // Read-only client evidence: never expose the selected identity in screenshots.
    public boolean showingHunterPicker(){return selecting;}
    public int pickerCandidateCount(){return selecting&&view!=null?view.candidates().size():0;}
    public int currentEligibleCandidateCount(){return fresh()?view.candidates().size():0;}
    public boolean pickerHasSelection(){return selecting&&selectedCandidate()!=null;}
    public boolean pickerCanRequest(){return selecting&&!pending()&&canSubmit();}
    public int pickerFirstIndex(){return selecting&&pickerLayout!=null?pickerLayout.first:0;}
    public int pickerVisibleRows(){return selecting&&pickerLayout!=null?pickerLayout.end-pickerLayout.first:0;}
    public int pickerSelectedIndex(){return selecting?candidateIndex():-1;}
    public int pickerPageIndex(){return selecting&&pickerLayout!=null?pickerLayout.page:0;}
    public int pickerPageCount(){return selecting&&pickerLayout!=null?pickerLayout.pages:0;}
    public boolean pending(){return requestId>=0;}
    public boolean confirmingDispatch(){return confirming;}
    public boolean dispatchAvailable(){return fresh()&&view.mayRequest();}
    public boolean cancelAvailable(){return fresh()&&view.status()==Dispatch.QUEUED;}
    public boolean recallAvailable(){return fresh()&&view.recallable()>0;}
    public int withdrawnCount(){return view==null?0:view.withdrawn();}
    public boolean confirmingRecall(){return confirming&&confirmRecall;}
    public int assignedCount(){return view==null?0:view.added();}
    public long sampledTick(){return view==null?-1:view.sampledTick();}
    public String dispatchStatus(){return view==null?"UNAVAILABLE":view.status().name();}
    private boolean fresh(){return view!=null&&!stale&&System.nanoTime()-lastReceived<=STALE_NS;}

    void waiting(long id,String verb){
        requestId=id;dispatching=!verb.equals("incident_live");requestedAt=lastPoll=System.nanoTime();confirming=false;
        if(dispatching)feedback=IncidentCommandFeedback.begin(verb);
        rebuildWidgets();
    }
    void receive(SocietyNetwork.Reply reply){
        if(requestId<0||reply.requestId()!=requestId||reply.snapshot().page()!=Page.ASSOCIATION)return;
        var snapshot=reply.snapshot();boolean submitted=dispatching;
        requestId=-1;dispatching=false;confirming=false;
        if(submitted){
            feedback=IncidentCommandFeedback.reply(snapshot.status(),snapshot.message());
            // Read-only refreshes must never erase the last command's reason.
            if(feedback.needsDetails()){selecting=false;details=true;page=0;}
            else if(selecting){selecting=false;details=false;page=0;}
        }
        message=snapshot.message();
        if(snapshot.healthy()&&snapshot.rows().size()==1&&snapshot.rows().getFirst().id().equals(target)
                &&snapshot.rows().getFirst().card() instanceof IncidentOperationsView current){
            view=current;focus=current.focus();revision=snapshot.revision();lastReceived=System.nanoTime();stale=false;
        }else{
            view=null;stale=true;
            if(!submitted&&snapshot.status().equals("invalid")&&focus!=0){focus=0;page=0;}
        }
        rebuildWidgets();
    }
    private void request(String verb){
        if(!ready||pending()||minecraft==null||minecraft.player==null||minecraft.level==null)return;
        if(verb.equals("incident_dispatch")&&!canSubmit()||verb.equals("incident_cancel")&&!cancelAvailable()
                ||verb.equals("incident_recall")&&!recallAvailable())return;
        SocietyClient.requestOperations(this,verb);
    }
    private void focus(int next){
        if(pending()||view==null||next<0||next>=view.focusCount()||next==focus)return;
        focus=next;page=0;confirming=false;stale=true;request("incident_live");
    }
    @Override public void tick(){
        super.tick();
        long now=System.nanoTime();
        if(pending()&&now-requestedAt>TIMEOUT_NS){
            if(dispatching){
                feedback=IncidentCommandFeedback.timeout();selecting=false;details=true;page=0;
            }
            requestId=-1;dispatching=false;stale=true;message="No server observation received. Retrying read-only refresh.";
            rebuildWidgets();
        }
        // Disable mutation controls at the actual freshness deadline, even
        // while a read-only poll is outstanding. Never resend a mutation.
        if(view!=null&&!stale&&now-lastReceived>STALE_NS){
            stale=true;confirming=false;confirmRecall=false;rebuildWidgets();
        }else if(confirming&&(!fresh()||now-confirmStarted>STALE_NS)){
            confirming=false;confirmRecall=false;rebuildWidgets();
        }
        if(!pending()&&!confirming&&ready&&now-lastPoll>=POLL_NS)request("incident_live");
    }
    private void reviewDispatch(){
        if(pending()||!canSubmit())return;
        if(confirming&&!confirmRecall){request("incident_dispatch");return;}
        if(selecting&&pickerLayout!=null&&candidateIndex()>=0)pickerPage=pickerLayout.pageFor(candidateIndex());
        confirmRecall=false;confirming=true;confirmStarted=System.nanoTime();rebuildWidgets();
    }
    private void reviewRecall(){
        if(pending()||!recallAvailable())return;
        if(confirming&&confirmRecall){request("incident_recall");return;}
        confirmRecall=true;confirming=true;confirmStarted=System.nanoTime();rebuildWidgets();
    }
    @Override protected void init(){
        font=CivicTypography.body();
        w=Math.min(720,Math.max(0,width-16));h=Math.max(0,height-16);x=(width-w)/2;y=(height-h)/2;
        ready=w>=200&&h>=190;reading=null;pickerLayout=null;
        if(!ready){
            if(w>=32&&h>=28)button("Back","Back",x+8,y+h-26,w-16,this::onClose,true,false);
            return;
        }
        int third=(w-24)/3,half=(w-24)/2;
        if(selecting){
            pickerLayout=new IncidentPickerLayout(h,view==null?0:view.candidates().size(),pickerPage);
            pickerPage=pickerLayout.page;
            button("Previous page","Prev",x+8,y+36,third,()->{pickerPage--;rebuildWidgets();},
                    !pending()&&!confirming&&pickerPage>0,false);
            button("Next page","Next",x+12+third,y+36,third,()->{pickerPage++;rebuildWidgets();},
                    !pending()&&!confirming&&pickerPage+1<pickerLayout.pages,false);
            if(view!=null)for(int i=pickerLayout.first;i<pickerLayout.end;i++){
                final int index=i;
                var candidate=view.candidates().get(index);
                String label="#"+(index+1)+"  ["+candidate.rank()+"] "+candidate.name();
                String shortLabel=CivicTheme.clip(font,label,w-28);
                var row=button(label,shortLabel,x+8,y+pickerLayout.y(index),w-16,()->chooseCandidate(index),
                        !pending()&&!confirming&&dispatchAvailable(),candidate.id().equals(selectedHunter));
                row.setTooltip(Tooltip.create(Component.literal(label)));
            }
        }else{
            button("Previous area","Prev area",x+8,y+36,third,()->focus(focus-1),!pending()&&!confirming&&view!=null&&focus>0,false);
            button("Next area","Next area",x+12+third,y+36,third,()->focus(focus+1),!pending()&&!confirming&&view!=null&&focus+1<view.focusCount(),false);
        }
        button("Refresh","Refresh",x+w-third-8,y+36,third,()->{confirming=false;request("incident_live");},!pending(),false);
        boolean queued=view!=null&&view.status()==Dispatch.QUEUED;
        if(queued){
            var cancel=button("Cancel queued request","Cancel queued",x+8,y+h-47,half,
                    ()->request("incident_cancel"),!pending()&&cancelAvailable(),false);
            cancel.setTooltip(Tooltip.create(Component.literal("Cancel an unconsumed request only. Existing Hunter assignments will not be recalled.")));
        }else{
            if(confirming&&confirmRecall){
                var recall=button("Confirm recall","Confirm",x+8,y+h-47,half,this::reviewRecall,!pending()&&recallAvailable(),true);
                recall.setTooltip(Tooltip.create(Component.literal("Withdraw the currently loaded eligible response members to a reserved debrief state. New teams may respond; the incident remains active.")));
            }else{
                String label=confirming?"Confirm request":selecting?"Request selected Hunter":"Request reinforcement";
                var dispatch=button(label,confirming?"Confirm":selecting?"Request Hunter":"Reinforce",x+8,y+h-47,half,this::reviewDispatch,
                        !pending()&&canSubmit(),confirming);
                dispatch.setTooltip(Tooltip.create(Component.literal(selecting?
                        "Request this exact Hunter. Native eligibility is rechecked; no other Hunter will substitute.":
                        "Request eligible additional native Hunters. No Hunter is created, no border policy is bypassed, and no assignment is guaranteed.")));
            }
            if(confirming)button("Cancel request","Cancel",x+16+half,y+h-47,half,()->{confirming=false;confirmRecall=false;rebuildWidgets();},true,false);
            else if(!selecting){
                var recall=button("Recall team","Recall",x+16+half,y+h-47,half,this::reviewRecall,!pending()&&recallAvailable(),false);
                recall.setTooltip(Tooltip.create(Component.literal("Review withdrawal of living, physically loaded responders. Unloaded and unverified Hunters are not recalled.")));
            }
        }
        if(selecting){
            button("Map","Map",x+8,y+h-26,half,()->{selecting=false;confirming=false;rebuildWidgets();},!pending(),false);
            button("Back","Back",x+16+half,y+h-26,half,this::onClose,true,false);
        }else if(details){
            var lines=new ArrayList<FormattedCharSequence>();
            append(lines,"Current incident operations · "+(fresh()?"recent observation":"unavailable or last received sample"));
            if(feedback.state()!=IncidentCommandFeedback.State.NONE){
                append(lines,feedback.label());
                append(lines,feedback.message());
            }
            append(lines,dispatchText());
            if(view==null)append(lines,message);
            else{
                append(lines,"Observed game tick "+view.sampledTick()+" · area "+(view.focus()+1)+"/"+view.focusCount()
                        +" · center X "+view.centerX()+" / Z "+view.centerZ());
                append(lines,"Terrain: "+view.terrain().size()+"/"+MAX_TERRAIN+" sampled surface columns; blank cells are unknown or outside reported areas.");
                if(!view.terrain().isEmpty()){
                    int min=view.terrain().stream().mapToInt(Terrain::height).min().orElseThrow();
                    int max=view.terrain().stream().mapToInt(Terrain::height).max().orElseThrow();
                    append(lines,"Observed surface heights: "+min+" to "+max+" blocks. Brighter cells are higher within the sample.");
                    append(lines,"Gold cross: reported breach. Bright green dots: loaded native responders. Blue: water; orange: lava; green: vegetation; grey: rock; tan: sand.");
                }
                append(lines,rosterText());
                append(lines,"Positions are actual loaded native response Hunters, not historical deployments or inferred positions.");
                for(int i=0;i<view.responders().size();i++){
                    var responder=view.responders().get(i);
                    append(lines,"Observed responder "+(i+1)+": X "+responder.x()+" / Z "+responder.z()+(view.onMap(responder)?"":" · outside current map"));
                }
            }
            append(lines,"Pending requests are session-only. Cancel a queued request before its native callback consumes it. Requests also expire; reopening a world never resends one.");
            append(lines,"The original native response chooses qualified Hunters and owns movement, injuries, clearance, rewards and persistence.");
            append(lines,"Recall withdraws only verified loaded Hunters. They remain reserved for debrief; actual health and historical participation survive a save. Native clearance and release settle them. Other Hunters may respond.");
            text=List.copyOf(lines);reading=new ReadingLayout(h-24,64,Math.max(11,font.lineHeight+2),text.size(),page);page=reading.page;
            int fourth=(w-28)/4;
            button("Previous","Prev",x+8,y+h-26,fourth,()->{page--;rebuildWidgets();},page>0,false);
            button("More","More",x+12+fourth,y+h-26,fourth,()->{page++;rebuildWidgets();},page+1<reading.pages,false);
            button("Map","Map",x+16+2*fourth,y+h-26,fourth,()->{details=false;page=0;rebuildWidgets();},true,false);
            button("Back","Back",x+20+3*fourth,y+h-26,fourth,this::onClose,true,false);
        }else{
            button("Details","Details",x+8,y+h-26,third,()->{details=true;page=0;rebuildWidgets();},!confirming,false);
            button("Select Hunter","Hunter",x+12+third,y+h-26,third,this::pickHunter,!pending()&&!confirming,false);
            button("Back","Back",x+w-third-8,y+h-26,third,this::onClose,true,false);
        }
    }
    private void append(List<FormattedCharSequence> lines,String s){lines.addAll(font.split(Component.literal(s),w-20));}
    private Button button(String label,String shortLabel,int xx,int yy,int ww,Runnable action,boolean enabled,boolean selected){
        String shown=font.width(label)>ww-8?shortLabel:label;
        var b=addRenderableWidget(CivicTheme.button(Component.literal(shown),ignored->action.run()).bounds(xx,yy,ww,18).selected(selected).build());
        if(!shown.equals(label))b.setTooltip(Tooltip.create(Component.literal(label)));
        b.active=enabled;return b;
    }
    private String dispatchText(){
        if(dispatching)return "Submitting emergency command";
        if(confirming)return confirmRecall?"Recall "+(view==null?0:view.recallable())+" observed Hunters to debrief reserve?":
                selecting?"Confirm the exact selected native Hunter":"Confirm a lawful native reinforcement request";
        if(view==null||!fresh())return "Dispatch unavailable until a current response is received";
        return switch(view.status()){
            case UNAVAILABLE->"No active native response available";
            case READY->view.mayRequest()?"Reinforcement request available":"Reinforcement cooldown or response unavailable";
            case QUEUED->"Queued for the next native response cycle";
            case DISPATCHED->"Native response assigned "+view.added()+" additional Hunters";
            case NO_ADDITIONAL_TEAM->"Native response assigned no additional Hunters";
            case EXPIRED->"Request expired without a native command result";
            case CANCELLED->"Queued request cancelled; existing deployments unchanged";
            case WITHDRAWN->"Native response withdrew "+view.withdrawn()+" Hunters to debrief reserve";
            case NO_WITHDRAWAL->"No selected physical responders remained eligible";
        };
    }
    private String rosterText(){
        if(view==null||view.activeRoster()<0)return "Current response roster unavailable";
        return view.responders().size()+"/"+view.activeRoster()+" physically observed · "+view.onMapCount()+" on map";
    }
    private static int shade(Surface surface,int height,int min,int max){
        int base=switch(surface){
            case LAND->0x66725a;case WATER->0x37679c;case LAVA->0xb95729;case VEGETATION->0x507b48;case ROCK->0x93959a;case SAND->0xb8a879;
        };
        double factor=max==min?1:.68+.32*(height-min)/(double)(max-min);
        return 0xff000000|((int)(((base>>16)&255)*factor)<<16)|((int)(((base>>8)&255)*factor)<<8)|(int)((base&255)*factor);
    }
    @Override public void renderBackground(GuiGraphics g,int mouseX,int mouseY,float delta){
        CivicTheme.background(g,width,height);CivicTheme.panel(g,x,y,w,h,false);
        CivicTheme.section(g,font,"ASSOCIATION / LIVE OPERATIONS",x,y,w);
        CivicTheme.heading(g,font,pending()?"Synchronizing native response":dispatchText(),
                x+8,y+21,w-16,1f,CivicTheme.TEXT);
        if(!ready){CivicTheme.line(g,font,"Increase window size or lower GUI scale.",x+8,y+48,w-16,CivicTheme.MUTED);return;}
        if(selecting){
            var candidate=selectedCandidate();int n=view==null?0:view.candidates().size();
            String roster=(fresh()?"":"STALE · ")+"Eligible: "+n+" · Page "+(pickerLayout.page+1)+"/"+pickerLayout.pages;
            CivicTheme.line(g,font,roster,x+10,y+57,w-20,fresh()?CivicTheme.BLUE:CivicTheme.MUTED);
            String selection=candidate==null?(selectedHunter==null?"Select an eligible Hunter":"Selection no longer eligible — choose a Hunter"):
                    "Selected #"+(candidateIndex()+1)+": ["+candidate.rank()+"] "+candidate.name();
            CivicTheme.line(g,font,selection,x+10,y+69,w-20,candidate!=null&&fresh()?CivicTheme.TEXT:CivicTheme.MUTED);
            if(n==0)CivicTheme.wrap(g,font,fresh()?"No eligible candidates are currently reported.":"Refresh to get a current candidate list.",
                    x+10,y+IncidentPickerLayout.TOP,w-20,Math.max(1,(h-IncidentPickerLayout.FOOTER_RESERVE-IncidentPickerLayout.TOP)/(font.lineHeight+1)),CivicTheme.MUTED);
        }else if(details){
            for(int i=reading.first;i<reading.end;i++)g.drawString(font,text.get(i),x+10,y+reading.y(i),CivicTheme.TEXT,false);
        }else if(view==null){
            CivicTheme.wrap(g,font,message,x+10,y+64,w-20,Math.max(1,(h-126)/11),CivicTheme.MUTED);
        }else{
            CivicTheme.line(g,font,"Area "+(view.focus()+1)+"/"+view.focusCount()+" · X "+view.centerX()+" / Z "+view.centerZ()+" · north ↑",
                    x+10,y+57,w-20,CivicTheme.BLUE);
            renderTerrain(g);
            CivicTheme.line(g,font,(fresh()?"":"STALE · ")+"Terrain "+view.terrain().size()+"/"+MAX_TERRAIN+" · blank = unknown",
                    x+10,y+h-75,w-20,CivicTheme.MUTED);
            CivicTheme.line(g,font,(fresh()?"":"Last sample · ")+rosterText(),x+10,y+h-64,w-20,CivicTheme.GREEN);
        }
        if(!selecting&&!details&&view!=null){
            if(feedback.state()!=IncidentCommandFeedback.State.NONE)
                CivicTheme.line(g,font,feedback.label()+" · Details",x+10,y+h-98,w-20,
                        feedback.needsDetails()?CivicTheme.GOLD:CivicTheme.BLUE);
            CivicTheme.line(g,font,(fresh()?"":"Last sample · ")+"Recall eligible: "+view.recallable()+" · Withdrawn: "+view.withdrawn(),x+10,y+h-86,w-20,
                    fresh()?CivicTheme.GOLD:CivicTheme.MUTED);
        }
    }
    private void renderTerrain(GuiGraphics g){
        int reserved=feedback.state()==IncidentCommandFeedback.State.NONE?160:172;
        int cell=Math.max(1,Math.min(w-20,h-reserved)/GRID),size=cell*GRID;
        int px=x+(w-size)/2,py=y+70;
        CivicTheme.surface(g,px-1,py-1,size+2,size+2,CivicStyle.HEADER,CivicStyle.EDGE);
        int min=view.terrain().stream().mapToInt(Terrain::height).min().orElse(0),
                max=view.terrain().stream().mapToInt(Terrain::height).max().orElse(0);
        for(var terrain:view.terrain()){
            int xx=px+(terrain.index()%GRID)*cell,yy=py+(terrain.index()/GRID)*cell;
            g.fill(xx,yy,xx+cell,yy+cell,shade(terrain.surface(),terrain.height(),min,max));
        }
        for(int i=1;i<GRID;i++){
            g.fill(px+i*cell,py,px+i*cell+1,py+size,0x30202020);
            g.fill(px,py+i*cell,px+size,py+i*cell+1,0x30202020);
        }
        if(breachX>=view.minX()&&breachX<view.minX()+GRID*STEP&&breachZ>=view.minZ()&&breachZ<view.minZ()+GRID*STEP){
            int xx=px+(int)((long)(breachX-view.minX())*size/(GRID*STEP));
            int yy=py+(int)((long)(breachZ-view.minZ())*size/(GRID*STEP));
            g.fill(Math.max(px,xx-3),yy,Math.min(px+size,xx+4),yy+1,CivicTheme.GOLD);
            g.fill(xx,Math.max(py,yy-3),xx+1,Math.min(py+size,yy+4),CivicTheme.GOLD);
        }
        if(fresh())for(var r:view.responders())if(view.onMap(r)){
            int xx=px+(int)((long)(r.x()-view.minX())*size/(GRID*STEP));
            int yy=py+(int)((long)(r.z()-view.minZ())*size/(GRID*STEP));
            g.fill(Math.max(px,xx-2),Math.max(py,yy-2),Math.min(px+size,xx+3),Math.min(py+size,yy+3),0xff10251c);
            g.fill(Math.max(px,xx-1),Math.max(py,yy-1),Math.min(px+size,xx+2),Math.min(py+size,yy+2),0xff71f7b2);
        }
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){if(minecraft!=null)minecraft.setScreen(parent);}
}
