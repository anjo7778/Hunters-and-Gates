package com.huntersandgates.monarch.input.client;

import com.huntersandgates.monarch.input.MonarchInputArbiter.Action;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Presentation/input only. The installed client owner binds the server-issued
 * epoch and sends the bounded Choice payload only after this RELEASED outcome.
 * Choice REPLACES the wire SAVE_WHEEL intention and consumes its live server
 * lease; forwarding both would close the lease before the setting arrives.
 * Server native preference/qualification/payment checks remain required.
 * Opening a Screen releases KeyMappings; track the initiating physical release
 * here rather than interpreting that synthetic mapping reset as a selection.
 * The client owner must retain suppressed keys until an actual focused release. */
public final class MonarchWheelScreen extends Screen {
    public record Choice(int value,Component label,boolean enabled,Component lockedReason){
        public Choice {if(value<0||value>1024)throw new IllegalArgumentException("Bounded wheel choice required");
            Objects.requireNonNull(label);Objects.requireNonNull(lockedReason);}
    }
    public enum Reason { RELEASED,CANCELLED,SESSION_LOST }
    public record Outcome(Action action,Reason reason,InputConstants.Key initiatingKey,
            boolean initiatingKeyStillHeld,OptionalInt requestedChoice) {}
    private final Action action;
    private final InputConstants.Key initiatingKey;
    private final List<Choice> choices;
    private final int saved;
    private final BooleanSupplier currentSession,modifiersHeld;
    private final Consumer<Outcome> finished;
    private Component choiceHint=Component.empty();
    private boolean held=true,closed;
    private int hovered=-1;

    public MonarchWheelScreen(Component title,Action action,InputConstants.Key initiatingKey,List<Choice> choices,int saved,
            BooleanSupplier currentSession,BooleanSupplier modifiersHeld,Consumer<Outcome> finished){
        super(Objects.requireNonNull(title));this.action=Objects.requireNonNull(action);
        this.initiatingKey=Objects.requireNonNull(initiatingKey);this.choices=List.copyOf(choices);this.saved=saved;
        this.currentSession=Objects.requireNonNull(currentSession);this.modifiersHeld=Objects.requireNonNull(modifiersHeld);
        this.finished=Objects.requireNonNull(finished);
        if(choices.isEmpty()||choices.size()>12||choices.stream().map(Choice::value).distinct().count()!=choices.size())
            throw new IllegalArgumentException("One bounded set of unique wheel choices required");
    }
    @Override public boolean isPauseScreen(){return false;}
    /** Optional profile guidance; it has no effect on selection or admission. */
    void choiceHint(Component hint){choiceHint=Objects.requireNonNull(hint);}
    /** Screen-owned physical release edges, independent of KeyMapping.releaseAll.
     * The client host keeps the initiating arbiter gesture held while this is
     * true and separately suppresses it until real release after cancellation. */
    public boolean initiatingKeyHeld(){return held;}
    public boolean interactionOpen(){return !closed;}
    /** Only the focused native client host calls this after reading the real
     * initiating key up; KeyMapping.releaseAll is never accepted as that edge. */
    void physicalReleased(){held=false;}
    @Override public void tick(){
        if(closed)return;
        if(minecraft==null||minecraft.screen!=this||minecraft.player==null||!minecraft.player.isAlive()
                ||!minecraft.isWindowActive()||!currentSession.getAsBoolean()){
            finish(Reason.SESSION_LOST,OptionalInt.empty());return;
        }
        if(!held||!modifiersHeld.getAsBoolean()){
            OptionalInt requested=hovered>=0&&choices.get(hovered).enabled()
                    ?OptionalInt.of(choices.get(hovered).value()):OptionalInt.empty();
            finish(Reason.RELEASED,requested);
        }
    }
    private void finish(Reason reason,OptionalInt choice){
        if(closed)return;closed=true;
        try{finished.accept(new Outcome(action,reason,initiatingKey,held,choice));}
        finally{if(minecraft!=null&&minecraft.screen==this)minecraft.setScreen(null);}
    }
    @Override public void onClose(){finish(Reason.CANCELLED,OptionalInt.empty());}
    @Override public void removed(){if(!closed){closed=true;finished.accept(new Outcome(action,Reason.CANCELLED,initiatingKey,held,OptionalInt.empty()));}}
    @Override public boolean keyReleased(int key,int scan,int modifiers){
        if(initiatingKey.equals(InputConstants.getKey(key,scan))){held=false;return true;}
        return super.keyReleased(key,scan,modifiers);
    }
    @Override public boolean mouseReleased(double x,double y,int button){
        if(initiatingKey.getType()==InputConstants.Type.MOUSE&&initiatingKey.getValue()==button){held=false;return true;}
        return true;
    }
    @Override public boolean keyPressed(int key,int scan,int modifiers){
        if(key==GLFW.GLFW_KEY_ESCAPE){onClose();return true;}
        if(initiatingKey.equals(InputConstants.getKey(key,scan)))return true;
        if(key==GLFW.GLFW_KEY_LEFT||key==GLFW.GLFW_KEY_UP)hovered=Math.floorMod((hovered<0?0:hovered)-1,choices.size());
        else if(key==GLFW.GLFW_KEY_RIGHT||key==GLFW.GLFW_KEY_DOWN)hovered=Math.floorMod((hovered<0?-1:hovered)+1,choices.size());
        return true;
    }
    private double radius(){return Math.min(110,Math.min(width,height)*.35);}
    private void point(double x,double y){
        if(!Double.isFinite(x)||!Double.isFinite(y))return;
        double dx=x-width*.5,dy=y-height*.5,distance=Math.hypot(dx,dy),radius=radius();
        if(distance<radius*.4||distance>radius*1.5){hovered=-1;return;}
        double angle=Math.atan2(dy,dx)+Math.PI*.5+Math.PI/choices.size();
        angle=(angle%(Math.PI*2)+Math.PI*2)%(Math.PI*2);
        hovered=(int)(angle/(Math.PI*2)*choices.size());
    }
    @Override public void mouseMoved(double x,double y){point(x,y);}
    @Override public boolean mouseClicked(double x,double y,int button){point(x,y);return true;}
    @Override public void render(GuiGraphics graphics,int mouseX,int mouseY,float partialTick){
        double radius=radius();int centerX=width/2,centerY=height/2;
        int tileWidth=(int)Math.min(76,Math.max(32,2*radius*Math.sin(Math.PI/choices.size())-8));
        for(int i=0;i<choices.size();i++){
            var choice=choices.get(i);double angle=-Math.PI*.5+Math.PI*2*i/choices.size();
            int x=centerX+(int)Math.round(Math.cos(angle)*radius),y=centerY+(int)Math.round(Math.sin(angle)*radius);
            boolean selected=i==hovered;int background=selected?0xED305A76:choice.value()==saved?0xDD35495A:0xCC161E28;
            graphics.fill(x-tileWidth/2,y-13,x+tileWidth/2,y+13,background);
            float scale=Math.min(1f,(tileWidth-8)/(float)Math.max(1,font.width(choice.label())));
            graphics.pose().pushPose();graphics.pose().translate(x,y-4*scale,0);graphics.pose().scale(scale,scale,1);
            graphics.drawCenteredString(font,choice.label(),0,0,choice.enabled()?0xFFFFFFFF:0xFF8E9AA6);
            graphics.pose().popPose();
        }
        graphics.drawCenteredString(font,title,centerX,centerY-18,0xFFF5FAFF);
        if(hovered>=0){
            var choice=choices.get(hovered);
            graphics.drawCenteredString(font,choice.label(),centerX,centerY,0xFFFFFFFF);
            if(!choice.enabled())graphics.drawCenteredString(font,choice.lockedReason(),centerX,centerY+15,0xFFFFC080);
        }
        if(!choiceHint.getString().isEmpty())graphics.drawCenteredString(font,choiceHint,centerX,centerY+30,0xFFB8C8DD);
        graphics.drawCenteredString(font,Component.translatable("gui.huntersgates.monarch.wheel.release"),centerX,height-18,0xFFE0EAF2);
        super.render(graphics,mouseX,mouseY,partialTick);
    }
}
