package com.huntersandgates.test.client;

import com.huntersandgates.client.appearance.EpicBodyContour;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Disposable full-pack client fixture. Only native KeyMapping inputs and a
 * server-built course drive traversal. Never calls Action.start/finish, forces
 * pose/stamina/velocity, or asks Epic Fight to play a parkour animation.
 *
 * The exact public optional ParCool getters are resolved once here, not in
 * production or dedicated-server code. This keeps the ordinary addon build
 * free from a compile-time ParCool dependency and never enumerates methods
 * which might resolve client-only types on a dedicated server.
 */
final class NativeParkourProbe {
    private static final String ROOT="com.alrex.parcool.";
    private enum Stage { IDLE, RUN, SLIDE, TUNNEL, STAIRS, VAULT }
    private record ActionState(boolean doing,int ticks){}
    private record Api(Method attachment, Method action, Method doing, Method ticks,Map<String,Class<?>> types){}
    private record ServerSample(String stage,boolean doing,int ticks,double x,double y,double z,
                                String pose,float height){}
    private static volatile Stage stage=Stage.IDLE;
    private static Api api;
    private static KeyMapping runKey,crawlKey;
    private static InputConstants.Key oldCrawl,newCrawl;
    private static boolean holdingRun,holdingCrawl,holdingForward;
    private static volatile boolean releasedUnderRoof;
    private static volatile ServerSample serverSeen,serverUnderRoof,serverExit;
    private static final AtomicReference<Throwable> serverFailure=new AtomicReference<>();
    private static final Map<String,Object> report=new LinkedHashMap<>();
    private static Vec3 start;
    private static long frameStart;
    private static boolean captured;
    private static double maximumY;
    private static int oldFood;
    private static float oldSaturation;
    private NativeParkourProbe(){}

    private static Api load(){
        try{
            Class<?> attachment=Class.forName(ROOT+"common.attachment.common.Parkourability");
            Class<?> action=Class.forName(ROOT+"common.action.Action");
            Map<String,Class<?>> types=new HashMap<>();
            for(String name:List.of("FastRun","Slide","Crawl","Vault"))
                types.put(name,Class.forName(ROOT+"common.action.impl."+name));
            return new Api(attachment.getMethod("get",Player.class),attachment.getMethod("get",Class.class),
                    action.getMethod("isDoing"),action.getMethod("getDoingTick"),Map.copyOf(types));
        }catch(ReflectiveOperationException ex){throw new IllegalStateException("Pinned ParCool action API unavailable",ex);}
    }
    private static ActionState action(Player player,String name){
        try{
            var p=api.attachment.invoke(null,player);
            var a=api.action.invoke(p,api.types.get(name));
            return new ActionState((boolean)api.doing.invoke(a),(int)api.ticks.invoke(a));
        }catch(ReflectiveOperationException ex){throw new IllegalStateException("Native ParCool observation failed: "+name,ex);}
    }
    private static KeyMapping mapping(Minecraft mc,String name){
        return Arrays.stream(mc.options.keyMappings).filter(k->k.getName().equals(name)).findFirst()
                .orElseThrow(()->new IllegalStateException("Missing actual registered mapping "+name));
    }
    static void setup(Minecraft mc){
        if(mc.player==null||mc.getSingleplayerServer()==null)throw new IllegalStateException("Local disposable world required");
        api=load();runKey=mapping(mc,"key.parcool.FastRun");crawlKey=mapping(mc,"key.parcool.Crawl");
        oldCrawl=crawlKey.getKey();
        Set<InputConstants.Key> used=new HashSet<>();
        for(var key:mc.options.keyMappings)if(!key.isUnbound())used.add(key.getKey());
        newCrawl=null;
        for(int code:new int[]{GLFW.GLFW_KEY_F6,GLFW.GLFW_KEY_F7,GLFW.GLFW_KEY_F8,GLFW.GLFW_KEY_F9,
                GLFW.GLFW_KEY_F10,GLFW.GLFW_KEY_KP_7,GLFW.GLFW_KEY_KP_8,GLFW.GLFW_KEY_KP_9}){
            var key=InputConstants.Type.KEYSYM.getOrCreate(code);
            if(!used.contains(key)){newCrawl=key;break;}
        }
        if(newCrawl==null)throw new IllegalStateException("No unused disposable crawl mapping");
        crawlKey.setDown(false);crawlKey.setKey(newCrawl);KeyMapping.resetMapping();
        if(!crawlKey.getKey().equals(newCrawl))throw new IllegalStateException("Native crawl rebind rejected");
        report.put("crawl_binding",Map.of("original",oldCrawl.getName(),"temporary",newCrawl.getName(),
                "mapping",crawlKey.getName(),"unused_before_rebind",true));
        report.put("input","native KeyMapping transitions, including global remapped-key dispatch; not physical OS input");
        report.put("native_api",ROOT+"common.attachment.common.Parkourability#get");
    }

    static void prepareRun(ServerPlayer p){
        oldFood=p.getFoodData().getFoodLevel();oldSaturation=p.getFoodData().getSaturationLevel();
        p.getFoodData().setFoodLevel(20);p.getFoodData().setSaturation(5);
        var level=p.serverLevel();
        for(int x=9;x<=11;x++)for(int z=-13;z<=28;z++){
            level.setBlockAndUpdate(new BlockPos(x,80,z),Blocks.SMOOTH_STONE.defaultBlockState());
            for(int y=81;y<=84;y++)level.setBlockAndUpdate(new BlockPos(x,y,z),Blocks.AIR.defaultBlockState());
        }
        p.connection.teleport(10.5,81,-10.5,0,0);
        p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;
    }
    static boolean atRunStart(Minecraft mc){
        return mc.player!=null&&mc.player.onGround()&&mc.player.position().distanceToSqr(new Vec3(10.5,81,-10.5))<.25;
    }
    static void prepareTunnel(ServerPlayer p){
        var level=p.serverLevel();
        for(int z=-1;z<=10;z++){
            for(int x=11;x<=13;x++){
                level.setBlockAndUpdate(new BlockPos(x,80,z),Blocks.SMOOTH_STONE.defaultBlockState());
                for(int y=81;y<=84;y++)level.setBlockAndUpdate(new BlockPos(x,y,z),Blocks.AIR.defaultBlockState());
            }
            if(z>=3&&z<=6){
                level.setBlockAndUpdate(new BlockPos(12,82,z),Blocks.STONE_BRICKS.defaultBlockState());
                for(int x:new int[]{11,13})for(int y=81;y<=82;y++)
                    level.setBlockAndUpdate(new BlockPos(x,y,z),Blocks.STONE_BRICKS.defaultBlockState());
            }
        }
        p.connection.teleport(12.5,81,.5,0,0);p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;
    }
    static boolean atTunnelStart(Minecraft mc){
        return mc.player!=null&&mc.player.onGround()&&mc.player.position().distanceToSqr(new Vec3(12.5,81,.5))<.25
                &&mc.level.getBlockState(new BlockPos(12,82,3)).is(Blocks.STONE_BRICKS);
    }
    static void prepareStairs(ServerPlayer p){
        var level=p.serverLevel();
        for(int x=-13;x<=-11;x++)for(int z=-1;z<=8;z++){
            level.setBlockAndUpdate(new BlockPos(x,80,z),Blocks.SMOOTH_STONE.defaultBlockState());
            for(int y=81;y<=84;y++)level.setBlockAndUpdate(new BlockPos(x,y,z),Blocks.AIR.defaultBlockState());
            if(z>=3)level.setBlockAndUpdate(new BlockPos(x,81,z),
                    z==3?Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING,Direction.SOUTH):Blocks.STONE_BRICKS.defaultBlockState());
        }
        p.connection.teleport(-11.5,81,.5,0,0);p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;
    }
    static boolean atStairsStart(Minecraft mc){
        return mc.player!=null&&mc.player.onGround()&&mc.player.position().distanceToSqr(new Vec3(-11.5,81,.5))<.25;
    }
    static void prepareVault(ServerPlayer p){
        var level=p.serverLevel();
        for(int x=14;x<=16;x++)for(int z=-1;z<=18;z++){
            level.setBlockAndUpdate(new BlockPos(x,80,z),Blocks.SMOOTH_STONE.defaultBlockState());
            for(int y=81;y<=85;y++)level.setBlockAndUpdate(new BlockPos(x,y,z),Blocks.AIR.defaultBlockState());
            if(z==8)level.setBlockAndUpdate(new BlockPos(x,81,z),Blocks.STONE_BRICKS.defaultBlockState());
        }
        p.connection.teleport(15.5,81,.5,0,0);p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;
    }
    static boolean atVaultStart(Minecraft mc){
        return mc.player!=null&&mc.player.onGround()&&mc.player.position().distanceToSqr(new Vec3(15.5,81,.5))<.25
            &&mc.level.getBlockState(new BlockPos(15,81,8)).is(Blocks.STONE_BRICKS);
    }
    static void vault(Minecraft mc){
        begin(mc,Stage.VAULT);holdingRun=true;holdingForward=true;holdingCrawl=false;input(mc);
    }
    static boolean vaultReady(Minecraft mc){
        checkFailure();return stage==Stage.VAULT&&captured&&serverSeen!=null&&serverSeen.stage.equals("VAULT")
            &&serverExit!=null&&maximumY>=81.8&&mc.player.getZ()>9.3;
    }
    static void finishVault(Minecraft mc){
        if(!vaultReady(mc))throw new IllegalStateException("Vault did not establish obstacle crossing on both sides");
        report.put("vault_server",serverSeen);report.put("vault_exit_server",serverExit);
        report.put("vault_height_delta",maximumY-start.y);stop(mc);
    }
    static void restoreCourse(ServerPlayer p){
        var level=p.serverLevel();
        for(int z=3;z<=6;z++){
            level.setBlockAndUpdate(new BlockPos(12,82,z),Blocks.AIR.defaultBlockState());
            for(int x:new int[]{11,13})for(int y=81;y<=82;y++)
                level.setBlockAndUpdate(new BlockPos(x,y,z),Blocks.AIR.defaultBlockState());
        }
        for(int x=-13;x<=-11;x++)for(int z=3;z<=8;z++)
            level.setBlockAndUpdate(new BlockPos(x,81,z),Blocks.AIR.defaultBlockState());
        for(int x=14;x<=16;x++)level.setBlockAndUpdate(new BlockPos(x,81,8),Blocks.AIR.defaultBlockState());
        p.getFoodData().setFoodLevel(oldFood);p.getFoodData().setSaturation(oldSaturation);
    }
    private static void begin(Minecraft mc,Stage next){
        if(api==null)throw new IllegalStateException("Parkour probe not configured");
        stage=Stage.IDLE;
        serverSeen=null;serverUnderRoof=null;serverExit=null;serverFailure.set(null);
        start=mc.player.position();maximumY=start.y;captured=false;releasedUnderRoof=false;
        stage=next;
    }
    static void run(Minecraft mc){
        begin(mc,Stage.RUN);holdingRun=true;holdingForward=true;holdingCrawl=false;input(mc);
    }
    static void slide(Minecraft mc){
        if(!runReady(mc))throw new IllegalStateException("Fast run did not reach native slide prerequisites");
        begin(mc,Stage.SLIDE);holdingRun=true;holdingForward=true;holdingCrawl=true;input(mc);
    }
    static void tunnel(Minecraft mc){
        begin(mc,Stage.TUNNEL);holdingRun=false;holdingForward=true;holdingCrawl=true;input(mc);
    }
    static void stairs(Minecraft mc){
        begin(mc,Stage.STAIRS);holdingRun=false;holdingForward=true;holdingCrawl=false;input(mc);
    }
    static void input(Minecraft mc){
        if(stage==Stage.IDLE||mc.player==null||mc.screen!=null)return;
        mc.options.keyUp.setDown(holdingForward);
        mc.options.keySprint.setDown(holdingRun);
        runKey.setDown(holdingRun);
        // Dispatch through the global mapping table using the *changed* key,
        // not directly through Crawl's action instance or a forced pose.
        KeyMapping.set(newCrawl,holdingCrawl);
    }
    static void releaseUnderRoof(Minecraft mc){
        if(!insideTunnel(mc.player)||!action(mc.player,"Crawl").doing)throw new IllegalStateException("Release must occur under the low ceiling");
        holdingCrawl=false;KeyMapping.set(newCrawl,false);releasedUnderRoof=true;
        report.put("crawl_released_under_roof",Map.of("z",mc.player.getZ(),"height",mc.player.getBbHeight()));
    }
    private static boolean insideTunnel(Player p){return p.getX()>12.2&&p.getX()<12.8&&p.getZ()>3.35&&p.getZ()<6.65;}
    private static boolean low(Player p){return p.getPose()==Pose.SWIMMING&&p.getBbHeight()<1.0f;}
    static boolean inTunnel(Minecraft mc){return insideTunnel(mc.player)&&low(mc.player)&&action(mc.player,"Crawl").doing;}
    private static String nativeAnimation(Minecraft mc){
        var patch=EpicFightCapabilities.getLocalPlayerPatch(mc.player);
        if(patch==null)return "";
        var playing=patch.getClientAnimator().getPlayerFor(null).getRealAnimation();
        return playing==null||playing.registryName()==null?"":playing.registryName().toString();
    }
    private static boolean bridge(Minecraft mc,String suffix){return nativeAnimation(mc).equals("epicparcool:biped/"+suffix);}
    static boolean runReady(Minecraft mc){
        checkFailure();
        return stage==Stage.RUN&&captured&&serverSeen!=null&&serverSeen.stage.equals("RUN")
                &&action(mc.player,"FastRun").doing&&action(mc.player,"FastRun").ticks>=8&&mc.player.position().distanceToSqr(start)>1;
    }
    static boolean slideReady(){
        checkFailure();return stage==Stage.SLIDE&&captured&&serverSeen!=null&&serverSeen.stage.equals("SLIDE");
    }
    static boolean tunnelReady(Minecraft mc){
        checkFailure();
        return stage==Stage.TUNNEL&&captured&&serverUnderRoof!=null&&serverExit!=null&&releasedUnderRoof
                &&mc.player.getZ()>7.35&&!action(mc.player,"Crawl").doing&&mc.player.getPose()==Pose.STANDING;
    }
    static boolean stairsReady(Minecraft mc){
        checkFailure();
        return stage==Stage.STAIRS&&captured&&serverSeen!=null&&serverSeen.stage.equals("STAIRS")
                &&maximumY>=start.y+.9&&mc.player.getZ()>4.0;
    }
    static void serverTick(ServerPlayer p){
        Stage s=stage;
        if(s==Stage.IDLE||api==null)return;
        try{
            String name=s==Stage.RUN?"FastRun":s==Stage.SLIDE?"Slide":s==Stage.VAULT?"Vault":"Crawl";
            ActionState state=action(p,name);
            var sample=new ServerSample(s.name(),state.doing,state.ticks,p.getX(),p.getY(),p.getZ(),p.getPose().name(),p.getBbHeight());
            if((s==Stage.RUN||s==Stage.SLIDE||s==Stage.VAULT)&&state.doing)serverSeen=sample;
            if(s==Stage.VAULT&&p.getZ()>9.3&&!state.doing&&p.onGround())serverExit=sample;
            if(s==Stage.TUNNEL&&releasedUnderRoof&&insideTunnel(p)&&state.doing&&low(p))serverUnderRoof=sample;
            if(s==Stage.TUNNEL&&releasedUnderRoof&&p.getZ()>7.35&&!state.doing&&p.getPose()==Pose.STANDING)serverExit=sample;
            if(s==Stage.STAIRS&&p.getY()>=81.9&&p.getZ()>4&&!state.doing)serverSeen=sample;
        }catch(RuntimeException ex){serverFailure.compareAndSet(null,ex);}
    }
    private static void checkFailure(){
        var ex=serverFailure.get();if(ex!=null)throw new IllegalStateException("Integrated server parkour probe failed",ex);
    }
    static void frameStart(){if(stage!=Stage.IDLE)frameStart=EpicBodyContour.audit().torsoDraws();}
    static void frame(Minecraft mc,Path output){
        if(stage==Stage.IDLE||mc.player==null||mc.screen!=null)return;
        checkFailure();maximumY=Math.max(maximumY,mc.player.getY());
        if(captured||EpicBodyContour.audit().torsoDraws()<=frameStart)return;
        String id;ActionState state;
        switch(stage){
            case RUN->{
                state=action(mc.player,"FastRun");
                if(!state.doing||state.ticks<8||!bridge(mc,"fast_run"))return;
                id="fast_run";
            }
            case SLIDE->{
                state=action(mc.player,"Slide");
                if(!state.doing||!bridge(mc,"slide"))return;
                id="slide";
            }
            case TUNNEL->{
                state=action(mc.player,"Crawl");
                if(!releasedUnderRoof||!inTunnel(mc))return;
                id="crawl_under_roof";
            }
            case STAIRS->{
                state=action(mc.player,"Crawl");
                if(mc.player.getY()<81.9||mc.player.getZ()<4||state.doing)return;
                id="stairs";
            }
            case VAULT->{
                state=action(mc.player,"Vault");
                if(!state.doing||!nativeAnimation(mc).startsWith("epicparcool:biped/vault_"))return;
                id="vault";
            }
            default->{return;}
        }
        try{
            Path file=output.resolve("phase2_parkour_"+id+".png");
            try(NativeImage image=Screenshot.takeScreenshot(mc.getMainRenderTarget())){image.writeToFile(file);}
            Map<String,Object> row=new LinkedHashMap<>();
            row.put("file",file.getFileName().toString());
            row.put("sha256",HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file))));
            row.put("action_active",state.doing);row.put("action_ticks",state.ticks);
            row.put("animation",nativeAnimation(mc));row.put("position",List.of(mc.player.getX(),mc.player.getY(),mc.player.getZ()));
            row.put("pose",mc.player.getPose().name());row.put("height",mc.player.getBbHeight());
            row.put("camera",mc.options.getCameraType().name());
            row.put("native_torso_draws_this_frame",EpicBodyContour.audit().torsoDraws()-frameStart);
            report.put(id,row);captured=true;
        }catch(Exception ex){throw new IllegalStateException("Parkour framebuffer capture",ex);}
    }
    static void finishRun(Minecraft mc){
        if(!runReady(mc))throw new IllegalStateException("Fast run lacks native evidence");
        report.put("fast_run_server",serverSeen);
        // Keep sprint keys held for the immediate subsequent slide request.
    }
    static void finishSlide(Minecraft mc){
        if(!slideReady())throw new IllegalStateException("Slide lacks native evidence");
        report.put("slide_server",serverSeen);stop(mc);
    }
    static void finishTunnel(Minecraft mc){
        if(!tunnelReady(mc))throw new IllegalStateException("Low-ceiling persistence/exit not observed");
        report.put("crawl_under_roof_server",serverUnderRoof);report.put("crawl_exit_server",serverExit);
        stop(mc);
    }
    static void finishStairs(Minecraft mc){
        if(!stairsReady(mc))throw new IllegalStateException("Stair climb lacks native evidence");
        report.put("stairs_server",serverSeen);report.put("stairs_height_delta",maximumY-start.y);stop(mc);
    }
    static boolean recovered(Minecraft mc){
        return mc.player!=null&&!action(mc.player,"FastRun").doing&&!action(mc.player,"Slide").doing
                &&!action(mc.player,"Crawl").doing&&!action(mc.player,"Vault").doing
                &&mc.player.onGround()&&mc.player.getPose()==Pose.STANDING&&Phase2AppearanceProbe.recovered(mc);
    }
    private static void stop(Minecraft mc){
        holdingRun=false;holdingForward=false;holdingCrawl=false;
        if(runKey!=null)runKey.setDown(false);
        if(newCrawl!=null)KeyMapping.set(newCrawl,false);
        if(crawlKey!=null)crawlKey.setDown(false);
        mc.options.keySprint.setDown(false);mc.options.keyUp.setDown(false);
        stage=Stage.IDLE;
    }
    static void cleanup(Minecraft mc){
        stop(mc);
        if(crawlKey!=null&&oldCrawl!=null){
            crawlKey.setKey(oldCrawl);KeyMapping.resetMapping();
            report.put("crawl_binding_restored",crawlKey.getKey().equals(oldCrawl));
        }
    }
    static Map<String,Object> evidence(){return Map.copyOf(report);}
}
