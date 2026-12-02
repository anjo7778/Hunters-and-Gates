package com.huntersandgates.client.controls;

import com.huntersandgates.client.appearance.AppearanceScreen;
import com.huntersandgates.client.appearance.LocalAvatarSkins;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.network.chat.Component;
import java.util.*;

/** Explicit, reversible native-key review reachable from the existing world settings. */
public final class ControlReviewScreen extends Screen {
    private final Screen parent;
    private ControlPlan.Review review;
    private ControlPlan.Receipt receipt;
    private final Set<Integer> selected=new HashSet<>();
    private int page,rows,rowsTop,pagerY,statusY,footerY,left,bodyWidth;
    private String status="Review the suggestions, then apply the ones you want.";
    public ControlReviewScreen(Screen parent){super(Component.literal("Controls & appearance"));this.parent=parent;}
    public ControlPlan.Review review(){return review;}
    public ControlPlan.Receipt receipt(){return receipt;}
    public String status(){return status;}
    public int page(){return page;}
    public int pages(){return review==null?1:Math.max(1,(review.changes().size()+rows-1)/rows);}
    public int visibleRows(){return review==null?0:Math.min(rows,Math.max(0,review.changes().size()-page*rows));}
    public boolean fits(){return rowsTop+visibleRows()*44<=pagerY-4&&footerY+20<=height;}
    @Override protected void init(){
        if(review==null)refresh();
        bodyWidth=Math.min(780,Math.max(1,width-20));left=(width-bodyWidth)/2;
        int linksY=height>=230?40:24;
        rowsTop=linksY+26;footerY=height-24;statusY=footerY-28;pagerY=statusY-23;
        rows=Math.max(1,(pagerY-4-rowsTop)/44);page=Math.min(page,pages()-1);
        int linkWidth=(bodyWidth-4)/2;
        addRenderableWidget(Button.builder(Component.literal("Key Binds..."),b->minecraft.setScreen(new KeyBindsScreen(this,minecraft.options)))
                .bounds(left,linksY,linkWidth,20).tooltip(Tooltip.create(Component.literal("Use Minecraft's native editor to choose any keyboard, mouse or modifier binding."))).build());
        var appearance=addRenderableWidget(Button.builder(Component.literal("Appearance..."),b->minecraft.setScreen(new AppearanceScreen(this)))
                .bounds(left+linkWidth+4,linksY,linkWidth,20).build());
        appearance.active=LocalAvatarSkins.allowed(minecraft);
        if(review!=null)for(int row=0;row<visibleRows();row++){
            int index=page*rows+row,y=rowsTop+row*44;
            var change=review.changes().get(index);
            var toggle=addRenderableWidget(Button.builder(Component.literal(selected.contains(index)?"On":"+"),b->{
                if(!selected.remove(index))selected.add(index);rebuildWidgets();
            }).bounds(left,y+7,24,24).build());
            toggle.setTooltip(Tooltip.create(Component.literal(change.label()+"\n"+change.reason()+"\n"
                    +String.join("\n",change.ids().stream().map(id->review.source().get(id).label()).toList()))));
        }
        var previous=addRenderableWidget(Button.builder(Component.literal("Previous"),b->{page--;rebuildWidgets();})
                .bounds(left,pagerY,Math.min(88,bodyWidth/4),20).build());previous.active=page>0;
        var next=addRenderableWidget(Button.builder(Component.literal("Next"),b->{page++;rebuildWidgets();})
                .bounds(left+bodyWidth-Math.min(88,bodyWidth/4),pagerY,Math.min(88,bodyWidth/4),20).build());next.active=page+1<pages();
        int w=(bodyWidth-12)/4;
        var apply=addRenderableWidget(Button.builder(Component.literal("Apply "+selected.size()),b->applySelected()).bounds(left,footerY,w,20).build());
        apply.active=review!=null&&!selected.isEmpty();
        addRenderableWidget(Button.builder(Component.literal("Refresh"),b->{refresh();rebuildWidgets();}).bounds(left+w+4,footerY,w,20).build());
        var undo=addRenderableWidget(Button.builder(Component.literal("Undo"),b->undo()).bounds(left+2*(w+4),footerY,w,20).build());undo.active=receipt!=null;
        addRenderableWidget(Button.builder(Component.literal("Done"),b->onClose()).bounds(left+3*(w+4),footerY,w,20).build());
    }
    private void refresh(){
        selected.clear();page=0;
        try{
            review=NativeControlReview.review(minecraft);
            // Defaults are a proposal only: select them for review, never apply on open.
            for(int i=0;i<review.changes().size();i++)selected.add(i);
        }catch(RuntimeException ex){
            review=null;status="Cannot review these bindings. "+(ex.getMessage()==null?"Use native Key Binds.":ex.getMessage());
        }
    }
    private void applySelected(){
        try{
            var changes=selected.stream().sorted().map(i->review.changes().get(i)).toList();
            receipt=NativeControlReview.apply(minecraft,review,changes);
            status="Saved "+changes.stream().mapToInt(c->c.ids().size()).sum()+" bindings. Undo preserves any later personal edits.";
            refresh();
        }catch(RuntimeException ex){status=ex.getMessage();}
        rebuildWidgets();
    }
    private void undo(){
        try{
            var result=NativeControlReview.undo(minecraft,receipt);
            status="Undid "+result.changes().size()+" groups; kept "+result.skipped()+" groups changed or occupied since Apply.";
            receipt=null;refresh();
        }catch(RuntimeException ex){status=ex.getMessage();}
        rebuildWidgets();
    }
    @Override public void onClose(){minecraft.setScreen(parent);}
    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partial){
        // Pinned NeoForge Screen.render owns the background/blur pass.
        // Draw descriptive text afterward so it is never blurred a second time.
        super.render(g,mouseX,mouseY,partial);
        g.drawCenteredString(font,title,width/2,7,0xffffff);
        if(height>=230)g.drawCenteredString(font,font.plainSubstrByWidth("Review overlapping actions before changing bindings.",bodyWidth),width/2,22,0xaac9db);
        for(int row=0;review!=null&&row<visibleRows();row++){
            var change=review.changes().get(page*rows+row);int x=left+31,y=rowsTop+row*44;
            g.drawString(font,font.plainSubstrByWidth(change.label(),bodyWidth-35),x,y+2,0xffffff);
            g.drawString(font,font.plainSubstrByWidth(NativeControlReview.display(change.before())+" → "+NativeControlReview.display(change.after()),bodyWidth-35),x,y+14,0x9edbac);
            g.drawString(font,font.plainSubstrByWidth(change.reason(),bodyWidth-35),x,y+26,0xaaaaaa);
        }
        if(review!=null&&review.changes().isEmpty()){
            String empty=review.unresolved()>0?"Some overlaps need a choice in Key Binds.":"No suggested changes for the current bindings.";
            g.drawCenteredString(font,font.plainSubstrByWidth(empty,bodyWidth),width/2,rowsTop+12,0xaac9db);
        }
        g.drawCenteredString(font,(page+1)+" / "+pages()+((review!=null&&review.unresolved()>0)?" • "+review.unresolved()+" manual":""),width/2,pagerY+6,0xffffff);
        var lines=font.split(Component.literal(status),bodyWidth);
        for(int i=0;i<Math.min(2,lines.size());i++)g.drawString(font,lines.get(i),left,statusY+i*10,0xd5dce4);
    }
}
