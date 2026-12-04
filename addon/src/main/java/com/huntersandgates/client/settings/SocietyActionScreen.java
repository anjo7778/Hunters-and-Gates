package com.huntersandgates.client.settings;

import com.huntersandgates.currency.client.CurrencyClientLabels;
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
    private final String fixedValue;
    public boolean reviews(SocietyScreen origin,String record,String label){
        return parent==origin&&target.equals(record)&&action.label().equals(label);
    }
    private String value="";
    private EditBox input;
    private Button confirm,previous,next;
    private List<FormattedCharSequence> lines=List.of();
    private int x,y,w,h,visibleLines,detailPage;
    private SocietyReviewLayout geometry;
    SocietyActionScreen(SocietyScreen parent,Action action,String target,String title,List<String> details,SocietyActionForm form,Card card){
        this(parent,action,target,title,details,form,card,"");
    }
    SocietyActionScreen(SocietyScreen parent,Action action,String target,String title,List<String> details,SocietyActionForm form,Card card,String fixedValue){
        super(Component.literal(action.label()));
        if(fixedValue==null||fixedValue.length()>128||!fixedValue.isEmpty()&&form.kind()!=SocietyActionForm.Kind.CONFIRM)
            throw new IllegalArgumentException("Invalid fixed review value");
        this.parent=parent;this.action=action;this.target=target;this.title=title;
        this.details=List.copyOf(details);this.form=form;this.card=card;this.fixedValue=fixedValue;
    }
    @Override protected void init(){
        font=CivicTypography.body();
        geometry=new SocietyReviewLayout(width,height,form.hasInput());
        x=geometry.x;y=geometry.y;w=geometry.w;h=geometry.h;
        input=null;confirm=null;previous=null;next=null;
        visibleLines=geometry.visibleLines;
        if(!geometry.ready){
            if(geometry.cancelWidth>0)
                addRenderableWidget(CivicTheme.button(Component.literal("Cancel"),b->onClose())
                        .bounds(x+geometry.cancelX,y+geometry.cancelY,geometry.cancelWidth,18).build());
            return;
        }
        int footer=y+geometry.footer,inputY=y+geometry.inputY,pagerY=y+geometry.pagerY;
        var wrapped=new ArrayList<FormattedCharSequence>();
        wrapped.addAll(font.split(Component.literal("Record: "+title),w-22));
        if(form.kind()==SocietyActionForm.Kind.CONFIRM||card instanceof ItemPreview)
            for(String line:details)wrapped.addAll(font.split(Component.literal(line),w-22));
        for(String line:SocietyCardPresentation.reviewLines(card))
            wrapped.addAll(font.split(Component.literal(line),w-22));
        if(!action.valueHint().isBlank())wrapped.addAll(font.split(Component.literal(action.valueHint()),w-22));
        if(form.hasInput())wrapped.addAll(font.split(Component.literal("Input: "+form.prompt()),w-22));
        lines=List.copyOf(wrapped);
        detailPage=Math.min(detailPage,maxPage());
        previous=reviewButton("Previous details","Previous",x+10,pagerY,(w-26)/2,18,()->{detailPage--;update();});
        next=reviewButton("More details","More",x+16+(w-26)/2,pagerY,(w-26)/2,18,()->{detailPage++;update();});
        if(form.hasInput()){
            input=new CivicEditBox(font,x+10,inputY,w-20,20,Component.literal("Amount or selection"));
            input.setMaxLength(128);input.setHint(Component.literal(form.prompt()));
            input.setValue(value);input.setResponder(v->{value=v;update();});addRenderableWidget(input);
            setInitialFocus(input);
        }
        int half=(w-26)/2;
        confirm=reviewButton("Confirm action","Confirm",x+10,footer,half,20,this::submit);
        addRenderableWidget(CivicTheme.button(Component.literal("Cancel"),b->onClose()).bounds(x+16+half,footer,half,20).build());
        update();
    }
    private Button reviewButton(String label,String compact,int xx,int yy,int ww,int hh,Runnable run){
        String visible=font.width(label)>ww-8?compact:label;
        var button=addRenderableWidget(CivicTheme.button(Component.literal(visible),ignored->run.run()).bounds(xx,yy,ww,hh).build());
        if(!visible.equals(label))button.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(label)));
        return button;
    }
    private int maxPage(){return Math.max(0,(lines.size()+visibleLines-1)/visibleLines-1);}
    private void update(){
        if(confirm!=null)confirm.active=form.valid(value);
        if(previous!=null){previous.visible=maxPage()>0;previous.active=detailPage>0;}
        if(next!=null){next.visible=maxPage()>0;next.active=detailPage<maxPage();}
    }
    private void submit(){
        if(minecraft==null||geometry==null||!geometry.ready||!form.valid(value))return;
        var client=minecraft;client.setScreen(parent);
        parent.submitAction(action,target,form.hasInput()?value.strip():fixedValue);
    }
    @Override public void renderBackground(GuiGraphics g,int mouseX,int mouseY,float partialTick){
        CivicTheme.background(g,width,height);CivicTheme.panel(g,x,y,w,h,false);
        if(!geometry.ready){
            if(h>=48&&w>=32){
                CivicTheme.line(g,font,"Review unavailable",x+8,y+6,w-16,CivicTheme.GOLD);
                CivicTheme.wrap(g,font,"Increase window size or lower GUI scale. No action submitted.",x+8,y+18,w-16,Math.max(0,(h-44)/11),CivicTheme.MUTED);
            }
            return;
        }
        CivicTheme.heading(g,font,action.label(),x+10,y+10,w-40,1f,CivicTheme.TEXT);
        boolean icon=SocietyCardPresentation.icon(g,card,x+w-28,y+8);
        CivicTheme.line(g,font,title,x+10,y+27,w-(icon?40:20),CivicTheme.BLUE);
        String heading=card instanceof QuotePreview quote
                ?String.format(java.util.Locale.ROOT,CurrencyClientLabels.text("%,d Credits · %d society days"),quote.gold(),quote.days())
                :form.hasInput()?"ACTION DETAILS":"ACTION REVIEW";
        CivicTheme.line(g,font,heading,x+10,y+43,w-20,card instanceof QuotePreview?CivicTheme.GOLD:CivicTheme.MUTED);
        int start=detailPage*visibleLines;
        for(int i=start;i<Math.min(lines.size(),start+visibleLines);i++)
            g.drawString(font,lines.get(i),x+10,y+SocietyReviewLayout.BODY_TOP+(i-start)*SocietyReviewLayout.LINE_PITCH,CivicTheme.TEXT,false);
        if(form.hasInput())
            CivicTheme.line(g,font,form.prompt(),x+10,y+geometry.promptY,w-20,CivicTheme.BLUE);
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){if(minecraft!=null)minecraft.setScreen(parent);}
}
