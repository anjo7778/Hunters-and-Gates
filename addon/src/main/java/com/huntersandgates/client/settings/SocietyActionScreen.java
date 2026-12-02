package com.huntersandgates.client.settings;

import com.huntersandgates.society.network.SocietyView.Action;
import com.huntersandgates.society.network.SocietyView.Card;
import com.huntersandgates.society.network.SocietyView.ItemPreview;
import com.huntersandgates.society.network.SocietyView.QuotePreview;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Action-scoped review: no packet, escrow or policy mutation until the user confirms. */
public final class SocietyActionScreen extends Screen {
    private final SocietyScreen parent;
    private final Action action;
    private final String target,title;
    private final List<String> details;
    private final SocietyActionForm form;
    private final Card card;
    public boolean reviews(SocietyScreen origin,String record,String label){
        return parent==origin&&target.equals(record)&&action.label().equals(label);
    }
    private String value="";
    private EditBox input;
    private Button confirm,previous,next;
    private List<FormattedCharSequence> lines=List.of();
    private int x,y,w,h,visibleLines,detailPage;
    SocietyActionScreen(SocietyScreen parent,Action action,String target,String title,List<String> details,SocietyActionForm form,Card card){
        super(Component.literal(action.label()));
        this.parent=parent;this.action=action;this.target=target;this.title=title;
        this.details=List.copyOf(details);this.form=form;this.card=card;
    }
    @Override protected void init(){
        font=CivicTypography.body();
        w=Math.min(430,width-24);h=Math.min(232,height-18);
        x=(width-w)/2;y=(height-h)/2;
        input=null;confirm=null;previous=null;next=null;
        int footer=y+h-29;
        int inputY=footer-28;
        int pagerY=(form.hasInput()?inputY-35:footer-23);
        visibleLines=Math.max(1,(pagerY-y-62)/11);
        var wrapped=new ArrayList<FormattedCharSequence>();
        if(form.kind()==SocietyActionForm.Kind.CONFIRM||card instanceof ItemPreview)
            for(String line:details)wrapped.addAll(font.split(Component.literal(line),w-22));
        for(String line:SocietyCardPresentation.lines(card))
            wrapped.addAll(font.split(Component.literal(line),w-22));
        if(!action.valueHint().isBlank())wrapped.addAll(font.split(Component.literal(action.valueHint()),w-22));
        lines=List.copyOf(wrapped);
        detailPage=Math.min(detailPage,maxPage());
        previous=addRenderableWidget(CivicTheme.button(Component.literal("Previous details"),b->{detailPage--;update();})
                .bounds(x+10,pagerY,(w-26)/2,18).build());
        next=addRenderableWidget(CivicTheme.button(Component.literal("More details"),b->{detailPage++;update();})
                .bounds(x+16+(w-26)/2,pagerY,(w-26)/2,18).build());
        if(form.hasInput()){
            input=new CivicEditBox(font,x+10,inputY,w-20,20,Component.literal("Amount or selection"));
            input.setMaxLength(128);input.setHint(Component.literal(form.prompt()));
            input.setValue(value);input.setResponder(v->{value=v;update();});addRenderableWidget(input);
            setInitialFocus(input);
        }
        int half=(w-26)/2;
        confirm=addRenderableWidget(CivicTheme.button(Component.literal("Confirm action"),b->submit()).bounds(x+10,footer,half,20).build());
        addRenderableWidget(CivicTheme.button(Component.literal("Cancel"),b->onClose()).bounds(x+16+half,footer,half,20).build());
        update();
    }
    private int maxPage(){return Math.max(0,(lines.size()+visibleLines-1)/visibleLines-1);}
    private void update(){
        if(confirm!=null)confirm.active=form.valid(value);
        if(previous!=null){previous.visible=maxPage()>0;previous.active=detailPage>0;}
        if(next!=null){next.visible=maxPage()>0;next.active=detailPage<maxPage();}
    }
    private void submit(){
        if(minecraft==null||!form.valid(value))return;
        var client=minecraft;client.setScreen(parent);
        parent.submitAction(action,target,form.hasInput()?value.strip():"");
    }
    @Override public void renderBackground(GuiGraphics g,int mouseX,int mouseY,float partialTick){
        CivicTheme.background(g,width,height);CivicTheme.panel(g,x,y,w,h,false);
        CivicTheme.heading(g,font,action.label(),x+10,y+10,w-40,1f,CivicTheme.TEXT);
        boolean icon=SocietyCardPresentation.icon(g,card,x+w-28,y+8);
        CivicTheme.line(g,font,title,x+10,y+27,w-(icon?40:20),CivicTheme.BLUE);
        String heading=card instanceof QuotePreview quote
                ?String.format(java.util.Locale.ROOT,"%,d gold · %d society days",quote.gold(),quote.days())
                :form.hasInput()?"ACTION DETAILS":"SERVER QUOTE REVIEW";
        CivicTheme.line(g,font,heading,x+10,y+43,w-20,card instanceof QuotePreview?CivicTheme.GOLD:CivicTheme.MUTED);
        int start=detailPage*visibleLines;
        for(int i=start;i<Math.min(lines.size(),start+visibleLines);i++)
            g.drawString(font,lines.get(i),x+10,y+57+(i-start)*11,CivicTheme.TEXT,false);
        if(form.hasInput())
            CivicTheme.line(g,font,form.prompt(),x+10,y+h-69,w-20,CivicTheme.BLUE);
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){if(minecraft!=null)minecraft.setScreen(parent);}
}
