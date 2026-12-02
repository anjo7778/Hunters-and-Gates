package com.huntersandgates.test.client;

import com.huntersandgates.client.appearance.EpicBodyContour;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.*;

/** Real camera samples from rendered frames in an isolated geometry fixture.
 * Does not override the production camera, ray-trace algorithm or native pose. */
final class NativeCameraProbe {
    private static final Map<String,Object> report=new LinkedHashMap<>();
    private static String requested;
    private static long torsoStart,armStart;
    private static double openDistance;
    private static float originalYaw;
    private static Vec3 movementStart;
    private static boolean walk;
    private NativeCameraProbe(){}
    static void prepare(ServerPlayer p){
        var level=p.serverLevel();
        for(int x=-3;x<=3;x++)for(int z=-5;z<=5;z++)
            for(int y=81;y<=85;y++)level.setBlockAndUpdate(new BlockPos(x,y,z),Blocks.AIR.defaultBlockState());
        p.connection.teleport(.5,81,.5,0,0);p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;
    }
    static boolean ready(Minecraft mc){return mc.player!=null&&mc.player.onGround()&&mc.player.position().distanceToSqr(new Vec3(.5,81,.5))<.2;}
    static void wall(ServerPlayer p,boolean add){
        for(int x=-3;x<=3;x++)for(int y=81;y<=84;y++)
            p.serverLevel().setBlockAndUpdate(new BlockPos(x,y,-2),(add?Blocks.STONE_BRICKS:Blocks.AIR).defaultBlockState());
    }
    static boolean wallSynced(Minecraft mc,boolean present){
        return mc.level.getBlockState(new BlockPos(0,82,-2)).is(Blocks.STONE_BRICKS)==present;
    }
    static void request(String name){
        if(requested!=null)throw new IllegalStateException("Pending camera capture");requested=name;
    }
    static boolean captured(String name){return report.containsKey(name);}
    static void frameStart(){
        if(requested==null)return;
        var audit=EpicBodyContour.audit();torsoStart=audit.torsoDraws();armStart=audit.armDraws();
    }
    static void frame(Minecraft mc,Path output){
        if(requested==null||mc.player==null||mc.screen!=null)return;
        var cam=mc.gameRenderer.getMainCamera();
        if(!cam.isInitialized())return;
        Vec3 eye=mc.player.getEyePosition(1),pos=cam.getPosition();
        double distance=eye.distanceTo(pos);
        boolean first=mc.options.getCameraType().isFirstPerson();
        var audit=EpicBodyContour.audit();long draws=first?audit.armDraws()-armStart:audit.torsoDraws()-torsoStart;
        if(draws<=0)return;
        String name=requested;
        if(name.equals("camera_open")&&(first||distance<2.5))return;
        if(name.equals("camera_wall")&&(first||distance>=openDistance-.5||distance<.1))return;
        if(name.equals("camera_first")&&(!first||distance>.5||movementStart==null||mc.player.position().distanceToSqr(movementStart)<.16))return;
        BlockPos block=BlockPos.containing(pos);
        if(mc.level.getBlockState(block).is(Blocks.STONE_BRICKS))throw new IllegalStateException("Actual camera inside solid obstacle: camera="+pos+", eye="+eye+", distance="+distance+", block="+block);
        try{
            Path file=output.resolve("phase2_"+name+".png");
            try(NativeImage image=Screenshot.takeScreenshot(mc.getMainRenderTarget())){image.writeToFile(file);}
            report.put(name,Map.of("camera",mc.options.getCameraType().name(),"eye_distance",distance,
                "camera_position",List.of(pos.x,pos.y,pos.z),"player_eye",List.of(eye.x,eye.y,eye.z),"outside_wall",true,
                "native_draws_this_frame",draws,"file",file.getFileName().toString(),
                "sha256",HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)))));
            if(name.equals("camera_open"))openDistance=distance;
            requested=null;
        }catch(Exception ex){throw new IllegalStateException("Camera framebuffer capture failed",ex);}
    }
    static void turnAndWalk(Minecraft mc){
        originalYaw=mc.player.getYRot();mc.player.turn(600,0);
        if(Math.abs(net.minecraft.util.Mth.wrapDegrees(mc.player.getYRot()-originalYaw))<80)
            throw new IllegalStateException("Native player turn not applied");
        movementStart=mc.player.position();walk=true;input(mc);
        report.put("turn",Map.of("before",originalYaw,"after",mc.player.getYRot()));
    }
    static void input(Minecraft mc){if(walk&&mc.screen==null)mc.options.keyUp.setDown(true);}
    static boolean serverTurn(ServerPlayer p){
        return Math.abs(net.minecraft.util.Mth.wrapDegrees(p.getYRot()-originalYaw))>=80;
    }
    static void cleanup(Minecraft mc){
        walk=false;requested=null;mc.options.keyUp.setDown(false);
    }
    static Map<String,Object> evidence(){return Map.copyOf(report);}
}
