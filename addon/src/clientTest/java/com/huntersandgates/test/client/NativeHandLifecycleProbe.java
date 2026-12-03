package com.huntersandgates.test.client;

import com.huntersandgates.client.appearance.EpicBodyContour;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;
import yesman.epicfight.client.events.engine.ControlEngine;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;
import yesman.epicfight.world.damagesource.EpicFightDamageSources;
import yesman.epicfight.world.damagesource.StunType;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;

/** Disposable actual integrated-player weapon transition probe. Swaps via the
 * vanilla KeyMapping click, observes native weapon ownership, and requests
 * actual combo casts. An actual native mob damage source interrupts a live
 * attack; no animation, skill counter, pose or damage result is manufactured. */
final class NativeHandLifecycleProbe {
    private enum Stage { IDLE, OFFHAND, INTERRUPT, RECOVERY }
    private static final Map<String,Object> evidence=new LinkedHashMap<>();
    private static final AtomicReference<Throwable> error=new AtomicReference<>();
    private static volatile Stage stage=Stage.IDLE;
    private static volatile String observedAttack,interruptedAttack,observedHit;
    private static volatile float healthBeforeHit,healthAfterHit;
    private static Set<String> mapped=Set.of();
    private static InputConstants.Key oldSwap,newSwap;
    private static ItemStack oldMain,oldOff;
    private static float oldHealth,oldStunShield;
    private static long torsoBefore,armBefore;
    private static boolean captured;
    private NativeHandLifecycleProbe(){}

    static void prepare(ServerPlayer p){
        var patch=EpicFightCapabilities.getServerPlayerPatch(p);
        if(patch==null||!patch.isEpicFightMode()||p.isCreative()||p.isSpectator())
            throw new IllegalStateException("Native survival combat fixture required");
        oldMain=p.getMainHandItem().copy();oldOff=p.getOffhandItem().copy();
        oldHealth=p.getHealth();oldStunShield=patch.getStunShield();
        p.setHealth(p.getMaxHealth());
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD));
        p.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
    }
    static void setupKey(Minecraft mc){
        oldSwap=mc.options.keySwapOffhand.getKey();
        Set<InputConstants.Key> used=new HashSet<>();
        for(var key:mc.options.keyMappings)if(!key.isUnbound())used.add(key.getKey());
        for(int code:new int[]{GLFW.GLFW_KEY_F6,GLFW.GLFW_KEY_F7,GLFW.GLFW_KEY_F8,GLFW.GLFW_KEY_F9,
                GLFW.GLFW_KEY_F10,GLFW.GLFW_KEY_KP_7,GLFW.GLFW_KEY_KP_8}){
            var key=InputConstants.Type.KEYSYM.getOrCreate(code);
            if(!used.contains(key)){newSwap=key;break;}
        }
        if(newSwap==null)throw new IllegalStateException("No unused disposable swap mapping");
        mc.options.keySwapOffhand.setKey(newSwap);KeyMapping.resetMapping();
        evidence.put("swap_binding",Map.of("original",oldSwap.getName(),"temporary",newSwap.getName(),"unused_before_rebind",true));
    }
    private static boolean items(PlayerPatch<?> patch,boolean off){
        if(patch==null||!patch.isEpicFightMode())return false;
        var p=patch.getOriginal();
        return off?p.getMainHandItem().isEmpty()&&p.getOffhandItem().is(Items.IRON_SWORD)
                :p.getMainHandItem().is(Items.IRON_SWORD)&&p.getOffhandItem().isEmpty();
    }
    private static boolean owner(PlayerPatch<?> patch,boolean off){
        if(!items(patch,off))return false;
        var hand=off?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND;
        return patch.getPrimaryHand()==hand&&patch.getOriginal().getItemInHand(hand).getCount()==1
                &&patch.getPrimaryItemCapability()==EpicFightCapabilities.getItemStackCapability(patch.getOriginal().getItemInHand(hand))
                &&(!off||patch.isOffhandItemValid());
    }
    static boolean clientOwner(Minecraft mc,boolean off){
        var patch=EpicFightCapabilities.getLocalPlayerPatch(mc.player);
        if(!owner(patch,off)||!patch.getEntityState().canSwitchHoldingItem())return false;
        evidence.put(off?"client_offhand":"client_mainhand",patch.getPrimaryHand().name());
        return true;
    }
    static boolean serverOwner(ServerPlayer p,boolean off){
        var patch=EpicFightCapabilities.getServerPlayerPatch(p);
        if(!owner(patch,off)||!patch.getEntityState().canSwitchHoldingItem())return false;
        evidence.put(off?"server_offhand":"server_mainhand",patch.getPrimaryHand().name());
        return true;
    }
    static void swap(Minecraft mc){
        var patch=EpicFightCapabilities.getLocalPlayerPatch(mc.player);
        if(patch==null||!patch.getEntityState().canSwitchHoldingItem()||newSwap==null)
            throw new IllegalStateException("Native hand switch unavailable");
        if(ControlEngine.shouldDisableSwapHandItems())throw new IllegalStateException("Native swap is currently prohibited");
        KeyMapping.click(newSwap);
    }
    static void begin(Minecraft mc,String name){
        if(stage!=Stage.IDLE)throw new IllegalStateException("Previous hand lifecycle stage unfinished");
        Stage next=Stage.valueOf(name);
        var patch=EpicFightCapabilities.getLocalPlayerPatch(mc.player);
        if(!owner(patch,next==Stage.OFFHAND)||!Phase2AppearanceProbe.recovered(mc)||!mc.player.onGround())
            throw new IllegalStateException("Native hand attack not ready");
        var motions=patch.getPrimaryItemCapability().getAutoAttackMotion(patch);
        if(motions==null||motions.isEmpty())throw new IllegalStateException("Missing native primary-hand attack mapping");
        var ids=new TreeSet<String>();for(var motion:motions)ids.add(motion.registryName().toString());
        mapped=Set.copyOf(ids);
        observedAttack=null;interruptedAttack=null;observedHit=null;
        error.set(null);captured=false;stage=next;
        var cast=patch.getSkill(SkillSlots.COMBO_ATTACKS).sendCastRequest(patch,ControlEngine.getInstance());
        if(!cast.isExecutable())throw new IllegalStateException("Native attack request rejected: "+name);
        evidence.put(name.toLowerCase(Locale.ROOT)+"_mapped",ids);
    }
    private static String animation(PlayerPatch<?> patch){
        var player=patch.getAnimator().getPlayerFor(null);
        return player==null||player.getRealAnimation()==null?"":String.valueOf(player.getRealAnimation().registryName());
    }
    static void serverTick(ServerPlayer p){
        Stage current=stage;
        if(current==Stage.IDLE||error.get()!=null)return;
        try{
            var patch=EpicFightCapabilities.getServerPlayerPatch(p);
            if(!owner(patch,current==Stage.OFFHAND))throw new IllegalStateException("Native weapon ownership changed unexpectedly during action");
            if(current!=Stage.INTERRUPT){
                String anim=animation(patch);
                if(mapped.contains(anim))observedAttack=anim;
                return;
            }
            if(interruptedAttack!=null)return;
            String anim=animation(patch);
            if(!mapped.contains(anim)||!patch.getEntityState().inaction())return;
            // A native attack damage source with its ordinary LONG-stun property,
            // not a forced hit animation. Clear fixture-only prior stun shield.
            patch.setStunShield(0);
            var facing=p.getViewVector(1).multiply(1,0,1).normalize();
            var pos=p.position().add(facing.scale(-1.8));
            Husk attacker=EntityType.HUSK.create(p.serverLevel());
            if(attacker==null)throw new IllegalStateException("Missing native damage-source actor");
            attacker.setNoAi(true);attacker.setNoGravity(true);attacker.setPos(pos.x,pos.y,pos.z);
            p.serverLevel().addFreshEntity(attacker);
            try{
                healthBeforeHit=p.getHealth();p.invulnerableTime=0;
                var source=EpicFightDamageSources.mobAttack(attacker).setStunType(StunType.LONG).setBaseImpact(6);
                if(!p.hurt(source,4)||!(p.getHealth()<healthBeforeHit))
                    throw new IllegalStateException("Actual native interruption damage was not applied");
                healthAfterHit=p.getHealth();
                String hit=animation(patch);
                if(hit.equals(anim)||!patch.getEntityState().hurt()||patch.getEntityState().canBasicAttack())
                    throw new IllegalStateException("Actual incoming damage did not interrupt the native attack: "+anim+" -> "+hit);
                interruptedAttack=anim;observedHit=hit;
            }finally{attacker.discard();}
        }catch(RuntimeException ex){error.compareAndSet(null,ex);}
    }
    static void frameStart(){
        if(stage==Stage.IDLE)return;
        var audit=EpicBodyContour.audit();torsoBefore=audit.torsoDraws();armBefore=audit.armDraws();
    }
    static void frame(Minecraft mc,Path output){
        if(stage==Stage.IDLE||captured||mc.player==null||mc.screen!=null)return;
        checkError();
        var patch=EpicFightCapabilities.getLocalPlayerPatch(mc.player);
        if(patch==null)return;
        boolean first=mc.options.getCameraType().isFirstPerson();
        var audit=EpicBodyContour.audit();
        long draws=first?audit.armDraws()-armBefore:audit.torsoDraws()-torsoBefore;
        if(draws<=0)return;
        String anim=animation(patch);
        if(stage==Stage.INTERRUPT){
            if(observedHit==null||!observedHit.equals(anim)||!patch.getEntityState().hurt()
                ||Math.abs(mc.player.getHealth()-healthAfterHit)>.01)return;
        }else if(observedAttack==null||!observedAttack.equals(anim))return;
        try{
            String name=stage.name().toLowerCase(Locale.ROOT);
            Path file=output.resolve("phase2_hands_"+name+".png");
            try(NativeImage image=Screenshot.takeScreenshot(mc.getMainRenderTarget())){image.writeToFile(file);}
            var row=new LinkedHashMap<String,Object>();
            row.put("file",file.getFileName().toString());
            row.put("sha256",HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file))));
            row.put("client_animation",anim);row.put("primary_hand",patch.getPrimaryHand().name());
            row.put("camera",mc.options.getCameraType().name());row.put("native_draws_this_frame",draws);
            if(stage==Stage.INTERRUPT){
                row.put("interrupted_attack",interruptedAttack);row.put("server_animation",observedHit);
                row.put("health_before",healthBeforeHit);row.put("health_after",healthAfterHit);
                row.put("client_health",mc.player.getHealth());row.put("native_hurt",true);
            }else row.put("server_animation",observedAttack);
            evidence.put(name,row);captured=true;
        }catch(Exception ex){throw new IllegalStateException("Actual native hand lifecycle framebuffer",ex);}
    }
    private static void checkError(){var ex=error.get();if(ex!=null)throw new IllegalStateException("Native hand lifecycle failed",ex);}
    static boolean done(){checkError();return captured;}
    static void end(){if(!done())throw new IllegalStateException("Missing hand lifecycle evidence");stage=Stage.IDLE;}
    static boolean recoveredServer(ServerPlayer p){
        var patch=EpicFightCapabilities.getServerPlayerPatch(p);
        return patch!=null&&!patch.getEntityState().hurt()&&!patch.getEntityState().inaction()
            &&patch.getEntityState().canBasicAttack()&&patch.getEntityState().canSwitchHoldingItem();
    }
    static void restore(ServerPlayer p){
        var patch=EpicFightCapabilities.getServerPlayerPatch(p);
        p.setItemInHand(InteractionHand.MAIN_HAND,oldMain);p.setItemInHand(InteractionHand.OFF_HAND,oldOff);
        p.setHealth(Math.min(oldHealth,p.getMaxHealth()));patch.setStunShield(oldStunShield);
    }
    static void cleanup(Minecraft mc){
        stage=Stage.IDLE;
        if(oldSwap!=null){mc.options.keySwapOffhand.setDown(false);mc.options.keySwapOffhand.setKey(oldSwap);KeyMapping.resetMapping();
            evidence.put("swap_binding_restored",mc.options.keySwapOffhand.getKey().equals(oldSwap));}
    }
    static Map<String,Object> evidence(){return Map.copyOf(evidence);}
}
