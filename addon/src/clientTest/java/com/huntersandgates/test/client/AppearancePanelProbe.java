package com.huntersandgates.test.client;

import com.huntersandgates.client.appearance.AppearanceScreen;
import com.huntersandgates.client.controls.ControlReviewScreen;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;

/** Original native appearance-panel framebuffer; independent verification
 * checks the actual text pixels after the native background pass.
 */
final class AppearancePanelProbe {
    private static Screen parent;
    private static Map<String,Object> evidence=Map.of();
    private AppearancePanelProbe(){}
    static void open(Minecraft mc){
        if(!(mc.screen instanceof ControlReviewScreen))throw new IllegalStateException("Appearance panel needs the actual controls parent");
        parent=mc.screen;
        var button=parent.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(b->b.getMessage().getString().equals("Appearance...")).findFirst().orElseThrow();
        if(!button.active||!button.visible||!parent.mouseClicked(button.getX()+button.getWidth()/2.0,button.getY()+button.getHeight()/2.0,0)
                ||!(mc.screen instanceof AppearanceScreen))throw new IllegalStateException("Native appearance link did not open its panel");
        mc.screen.mouseReleased(button.getX()+button.getWidth()/2.0,button.getY()+button.getHeight()/2.0,0);
    }
    static void capture(Minecraft mc,Path output){
        if(!(mc.screen instanceof AppearanceScreen screen))throw new IllegalStateException("Appearance panel absent before capture");
        try{
            String name="phase2_appearance_panel.png";Path file=output.resolve(name);
            try(NativeImage image=Screenshot.takeScreenshot(mc.getMainRenderTarget())){image.writeToFile(file);}
            evidence=Map.of("file",name,"sha256",HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file))),
                    "gui_width",screen.width,"gui_height",screen.height,"gui_scale",mc.options.guiScale().get(),
                    "title",screen.getTitle().getString());
        }catch(Exception ex){throw new IllegalStateException("Native appearance panel framebuffer",ex);}
    }
    static void close(Minecraft mc){
        if(!(mc.screen instanceof AppearanceScreen))throw new IllegalStateException("Appearance panel closed before navigation check");
        mc.screen.onClose();
        if(mc.screen!=parent)throw new IllegalStateException("Appearance panel did not return to its actual controls parent");
        parent=null;
    }
    static void cleanup(Minecraft mc){if(parent!=null){mc.setScreen(parent);parent=null;}}
    static Map<String,Object> evidence(){return evidence;}
}
