package com.huntersandgates.client.appearance;

import com.huntersandgates.appearance.EyeAnchor;
import com.huntersandgates.appearance.EyeAnchorStore;
import java.io.IOException;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;

/** This preference applies only to the local player's own rendered head. */
public final class ClientEyePlacement {
    private static EyeAnchor current;
    private ClientEyePlacement(){}
    private static Path file(){return Minecraft.getInstance().gameDirectory.toPath()
            .resolve("config/huntersgates-eye-placement.txt");}
    public static EyeAnchor current(){
        if(current==null)current=EyeAnchorStore.load(file());
        return current;
    }
    public static EyeAnchor forPlayer(AbstractClientPlayer player){
        return player!=null&&player==Minecraft.getInstance().player?current():EyeAnchor.DEFAULT;
    }
    public static boolean set(EyeAnchor anchor){
        try{
            EyeAnchorStore.save(file(),anchor);
            current=EyeAnchorStore.load(file());
            return true;
        }catch(IOException error){return false;}
    }
}
