package com.huntersandgates.client.appearance;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.appearance.GateInspection;
import com.huntersandgates.appearance.HunterSocietyGatePin;
import com.huntersandgates.appearance.NativeGateDisclosure;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * An additive presentation of the native screen's existing rank label.
 * No world query, packet, native entry action, replacement screen or timer.
 */
@EventBusSubscriber(modid=HuntersGates.ID,bus=EventBusSubscriber.Bus.GAME,value=Dist.CLIENT)
public final class NativeGateScreenBridge {
    public static final String NATIVE_SCREEN="com.nexshey.huntersociety.client.GateEntryScreen";
    public static final int BADGE_X=8,BADGE_Y=7,BADGE_WIDTH=104,BADGE_HEIGHT=24;
    private NativeGateScreenBridge(){}

    private static final class Pinned {
        static final boolean SUPPORTED=verify();
        private static boolean verify(){
            // Check the actual file for the optional mod, not a filename or a
            // version label. No class from the optional provider is linked.
            if(!ModList.get().isLoaded("hunter_society"))return false;
            var file=ModList.get().getModFileById("hunter_society");
            return file!=null&&HunterSocietyGatePin.matches(file.getFile().getFilePath());
        }
    }
    public static boolean isSupported(){return Pinned.SUPPORTED;}
    public static Optional<GateInspection> read(CompoundTag disclosed){
        if(!isSupported()||disclosed==null||!disclosed.contains("gateRankLabel",Tag.TAG_STRING))
            return Optional.empty();
        return NativeGateDisclosure.rankOnly(disclosed.getString("gateRankLabel"));
    }
    public static Optional<GateInspection> snapshot(Screen screen){
        if(!isSupported()||screen==null||!NATIVE_SCREEN.equals(screen.getClass().getName())
                ||!(screen instanceof NativeGateScreenSnapshot source))return Optional.empty();
        return source.huntersgates$disclosedGate();
    }
    public static boolean fits(Screen screen){
        // Preserve the ordinary centered entry layout on small windows.
        return screen!=null&&screen.width>=440&&screen.height>=230;
    }
    @SubscribeEvent public static void render(ScreenEvent.Render.Post event){
        var mc=Minecraft.getInstance();
        Screen screen=event.getScreen();
        if(mc.player==null||mc.level==null||screen!=mc.screen||!fits(screen))return;
        snapshot(screen).ifPresent(disclosed->{
            var rank=disclosed.appearance().rank();
            var graphics=event.getGuiGraphics();
            int x=BADGE_X,y=BADGE_Y,w=BADGE_WIDTH,h=BADGE_HEIGHT;
            graphics.fill(x,y,x+w,y+h,0xEF101927);
            graphics.fill(x,y,x+3,y+h,rank.argb());
            graphics.drawString(mc.font,"REPORTED GATE RANK",x+8,y+3,0xFFB6C5D7,false);
            graphics.drawString(mc.font,disclosed.rankText(),x+8,y+13,rank.argb(),false);
        });
    }
}
