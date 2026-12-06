package com.huntersandgates.client.settings;

import com.huntersandgates.currency.client.CurrencyClientLabels;

import com.huntersandgates.society.network.SocietyView.*;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Dedicated service record/available actions reader; never performs a transaction on opening. */
public final class ServiceRecordScreen extends Screen {
    private final SocietyScreen parent;
    private final ServiceRecordData data;
    private boolean actions;
    private int page,x,y,w,h;
    private ReadingLayout reading;
    private List<FormattedCharSequence> lines=List.of();
    ServiceRecordScreen(SocietyScreen parent,Snapshot snapshot,Row row){
        super(Component.literal("Service record"));this.parent=parent;data=ServiceRecordData.from(snapshot,row);
    }
    public boolean displays(String id){return data.record().id().equals(id);}
    public String recordId(){return data.record().id();}
    public String recordKind(){return data.kind().name();}
    public long snapshotDay(){return data.source().cycle();}
    public boolean showingActions(){return actions;}
    public boolean ready(){return reading!=null;}
    public int offeredActions(){return data.record().actions().size();}
    public String contractStatus(){return data.record().card() instanceof ServiceContract c?c.status().name():"";}
    public long contractEnds(){return data.record().card() instanceof ServiceContract c?c.endsCycle():-1;}
    public long contractRetainer(){return data.record().card() instanceof ServiceContract c?c.unusedRetainer():-1;}
    public long quoteGold(){return data.record().card() instanceof QuotePreview q?q.gold():-1;}
    public int quoteDays(){return data.record().card() instanceof QuotePreview q?q.days():-1;}
    private boolean current(){return data.current(parent.snapshot(),parent.pending());}
    @Override protected void init(){
        font=CivicTypography.body();w=Math.min(680,Math.max(0,width-16));h=Math.max(0,height-16);
        x=(width-w)/2;y=(height-h)/2;reading=null;
        int pitch=Math.max(11,font.lineHeight+2);
        if(w<180||h<160||h-96<Math.max(24,pitch)){
            if(w>=40&&h>=30)button("Back",x+8,y+h-26,w-16,this::onClose,true,false,"Return without submitting");
            return;
        }
        int half=(w-24)/2,third=(w-24)/3;
        button("Details",x+8,y+36,half,()->{actions=false;page=0;rebuildWidgets();},true,!actions,"Read authorized record");
        button("Actions",x+16+half,y+36,half,()->{actions=true;page=0;rebuildWidgets();},true,actions,"Review available native actions");
        var row=data.record();
        if(actions){
            reading=new ReadingLayout(h,64,24,row.actions().size(),page);
            for(int i=reading.first;i<reading.end;i++){
                var action=row.actions().get(i);
                button(action.label(),x+8,y+reading.y(i),w-16,()->review(action),current(),false,action.valueHint());
            }
        }else{
            var content=new ArrayList<FormattedCharSequence>();
            append(content,"Received society day "+snapshotDay()+" · Refresh the directory for current records.");
            append(content,row.title());
            for(String detail:row.lines())append(content,detail);
            for(String detail:SocietyCardPresentation.reviewLines(row.card()))append(content,detail);
            if(row.card() instanceof WorkProgress work)append(content,"Recorded work: "+work.completed()+"/"+work.required()+" working days.");
            if(row.card() instanceof ServiceContract contract){
                append(content,"Contract status: "+contract.status().name());
                append(content,"End society day: "+contract.endsCycle());
                append(content,"Unused retainer: "+String.format(java.util.Locale.ROOT,CurrencyClientLabels.text("%,d Credits"),contract.unusedRetainer()));
                append(content,"Unused retainer is recorded escrow, not a guaranteed refund or new payment.");
            }
            for(Action action:row.actions()){
                append(content,action.label());
                if(!action.valueHint().isBlank())append(content,action.valueHint());
            }
            append(content,CurrencyClientLabels.text("Opening or paging this record does not spend Credits, consume materials, finish work or change a contract."));
            if(!current())append(content,"This record is no longer current. Return and refresh before taking action.");
            lines=List.copyOf(content);
            reading=new ReadingLayout(h,64,pitch,lines.size(),page);
        }
        page=reading.page;
        button("Previous",x+8,y+h-26,third,()->{page--;rebuildWidgets();},page>0,false,"Previous page");
        button("More",x+12+third,y+h-26,third,()->{page++;rebuildWidgets();},page+1<reading.pages,false,"Next page");
        button("Back",x+w-third-8,y+h-26,third,this::onClose,true,false,"Return without submitting");
    }
    private void append(List<FormattedCharSequence> lines,String text){lines.addAll(font.split(Component.literal(text),w-20));}
    private Button button(String label,int xx,int yy,int ww,Runnable run,boolean enabled,boolean selected,String hint){
        var b=addRenderableWidget(CivicTheme.button(Component.literal(label),ignored->run.run()).bounds(xx,yy,ww,18).selected(selected).build());
        b.active=enabled;
        b.setTooltip(Tooltip.create(Component.literal(hint.isBlank()?label:label+" · "+hint)));
        return b;
    }
    private void review(Action action){
        if(minecraft==null||reading==null||!current()||!data.offers(action))return;
        var row=data.record();
        var form=SocietyActionForm.of(action.verb());
        // The directory retains its existing direct actions. Within this
        // dedicated record every direct action first receives explicit review.
        if(form.kind()==SocietyActionForm.Kind.DIRECT)
            form=new SocietyActionForm(SocietyActionForm.Kind.CONFIRM,"Review this exact native action.");
        minecraft.setScreen(new SocietyActionScreen(parent,action,row.id(),row.title(),row.lines(),form,row.card()));
    }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float delta){
        CivicTheme.background(g,width,height);CivicTheme.panel(g,x,y,w,h,false);
        CivicTheme.section(g,font,"SOCIETY / "+recordKind().replace('_',' '),x,y,w);
        CivicTheme.heading(g,font,data.record().title(),x+8,y+21,w-40,1f,CivicTheme.TEXT);
        if(reading==null){
            if(w>=40&&h>=66)CivicTheme.line(g,font,"Increase window size or lower GUI scale.",x+8,y+48,w-16,CivicTheme.MUTED);
            return;
        }
        SocietyCardPresentation.icon(g,data.record().card(),x+w-26,y+18);
        if(actions){
            if(data.record().actions().isEmpty())CivicTheme.line(g,font,"No authorized actions in this record.",x+10,y+64,w-20,CivicTheme.MUTED);
        }else{
            for(int i=reading.first;i<reading.end;i++)g.drawString(font,lines.get(i),x+10,y+reading.y(i),CivicTheme.TEXT,false);
        }
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){if(minecraft!=null)minecraft.setScreen(parent);}
}
