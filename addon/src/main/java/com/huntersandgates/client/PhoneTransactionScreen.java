package com.huntersandgates.client;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Explicit review of bounded player-entered prices, durations and destructive transfers. */
final class PhoneTransactionScreen extends Screen {
    record Field(String label,long min,long max,long initial){
        Field{if(min<0||max<min||initial<min||initial>max)throw new IllegalArgumentException("Invalid input range");}
    }
    private final Screen parent;
    private final List<Field> fields;
    private final Function<long[],String> review;
    private final Consumer<long[]> submit;
    private EditBox[] inputs;
    private Button confirm;
    private int left,top,frameWidth,frameHeight,fieldStep,summaryY,reviewScroll;
    private boolean tooSmall,reviewComplete;
    PhoneTransactionScreen(Screen parent,String title,List<Field> fields,Function<long[],String> review,Consumer<long[]> submit){
        super(Component.literal(title));this.parent=parent;this.fields=List.copyOf(fields);this.review=review;this.submit=submit;
        if(fields.size()>2)throw new IllegalArgumentException("Too many transaction fields");
    }
    @Override protected void init(){
        frameWidth=Math.max(1,Math.min(320,width-12));frameHeight=Math.max(1,Math.min(210,height-8));
        left=(width-frameWidth)/2;top=(height-frameHeight)/2;
        fieldStep=frameHeight<170?28:35;
        reviewScroll=0;reviewComplete=false;
        tooSmall=frameHeight<20+fields.size()*fieldStep+45;
        if(tooSmall){
            addRenderableWidget(Button.builder(Component.literal("Back"),ignored->onClose()).bounds(left+8,top+frameHeight-23,Math.max(1,frameWidth-16),20).build());
            return;
        }
        inputs=new EditBox[fields.size()];
        for(int i=0;i<fields.size();i++){
            var field=fields.get(i);
            var input=new EditBox(font,left+8,top+25+i*fieldStep,Math.max(1,frameWidth-16),18,Component.literal(field.label()));
            input.setMaxLength(16);input.setFilter(v->v.chars().allMatch(c->c>='0'&&c<='9'));
            input.setValue(Long.toString(field.initial()));inputs[i]=addRenderableWidget(input);
        }
        summaryY=top+20+fields.size()*fieldStep;
        int bw=Math.max(1,(frameWidth-20)/2),by=top+frameHeight-23;
        confirm=addRenderableWidget(Button.builder(Component.literal("Confirm"),ignored->confirm()).bounds(left+8,by,bw,20).build());
        addRenderableWidget(Button.builder(Component.literal("Back"),ignored->onClose()).bounds(left+12+bw,by,bw,20).build());
        for(var input:inputs)input.setResponder(ignored->refresh());
        refresh();
    }
    private long[] values(){
        var values=new long[fields.size()];
        try{
            for(int i=0;i<fields.size();i++){
                var field=fields.get(i);long value=Long.parseLong(inputs[i].getValue());
                if(value<field.min()||value>field.max())return null;
                values[i]=value;
            }
            return values;
        }catch(NumberFormatException invalid){return null;}
    }
    private void refresh(){reviewScroll=0;reviewComplete=false;if(confirm!=null)confirm.active=false;}
    private void confirm(){
        long[] values=values();if(values==null||!reviewComplete||tooSmall)return;
        minecraft.setScreen(parent);submit.accept(values);
    }
    @Override public void renderBackground(GuiGraphics g,int mouseX,int mouseY,float delta){
        g.fill(0,0,width,height,0x99050910);
        g.fill(left,top,left+frameWidth,top+frameHeight,0xff0b1524);
        g.drawString(font,font.plainSubstrByWidth(title.getString(),Math.max(1,frameWidth-16)),left+8,top+5,0xffdceeff,false);
        if(tooSmall){
            g.drawString(font,font.plainSubstrByWidth("Lower GUI scale to review payment.",Math.max(1,frameWidth-16)),left+8,top+18,0xffffca85,false);
            return;
        }
        for(int i=0;i<fields.size();i++)
            g.drawString(font,fields.get(i).label(),left+8,top+16+i*fieldStep,0xffa8bdd5,false);
        long[] values=values();String text=values==null?"Enter a value within the stated limits.":review.apply(values);
        int y=summaryY;
        var lines=font.split(Component.literal(text),Math.max(1,frameWidth-16));
        int capacity=Math.max(1,(top+frameHeight-37-summaryY)/10);
        reviewScroll=Math.clamp(reviewScroll,0,Math.max(0,lines.size()-capacity));
        for(int i=reviewScroll;i<Math.min(lines.size(),reviewScroll+capacity);i++){
            g.drawString(font,lines.get(i),left+8,y,0xffffca85,false);y+=10;
        }
        if(reviewScroll+capacity>=lines.size()&&values!=null)reviewComplete=true;
        confirm.active=values!=null&&reviewComplete;
        if(lines.size()>capacity)g.drawString(font,reviewComplete?"Review complete":"Scroll to review all terms",left+8,top+frameHeight-35,0xffa8bdd5,false);
    }
    @Override public boolean mouseScrolled(double x,double y,double sx,double sy){
        if(!tooSmall&&y>=summaryY&&sy!=0){reviewScroll=Math.max(0,reviewScroll+(sy>0?-1:1));return true;}
        return super.mouseScrolled(x,y,sx,sy);
    }
    @Override public void onClose(){minecraft.setScreen(parent);}
    @Override public boolean isPauseScreen(){return false;}
}
