package com.huntersandgates.test.client;

import com.huntersandgates.client.appearance.EpicBodyContour;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;
import yesman.epicfight.api.event.EpicFightEventHooks;
import yesman.epicfight.api.event.IdentifierProvider;
import yesman.epicfight.api.utils.AttackResult;
import yesman.epicfight.client.input.EpicFightKeyMappings;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.network.EpicFightNetworkManager;
import yesman.epicfight.registry.entries.EpicFightSkills;
import yesman.epicfight.skill.Skill;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;

/** Actual integrated-server player, native key mapping and real entity damage.
 * Test-only skill/gear setup is not survival acquisition or a production grant.
 * No native damage outcome, hold state, dodge animation or result is forced. */
final class LiveDefenseProbe {
    private enum Stage { IDLE, GUARD, PARRY, REAR, DODGE }
    private record Incoming(boolean canceled,boolean parried,String result,float damage){}
    private record Result(String stage,String animation,boolean hurtReturned,Incoming incoming,
                          float healthBefore,float healthAfter,float staminaBefore,float staminaAfter){}
    private static final IdentifierProvider OBS=IdentifierProvider.constant("huntersgates_test:live_defense");
    private static final Map<String,Object> evidence=new LinkedHashMap<>();
    private static final AtomicReference<Throwable> error=new AtomicReference<>();
    private static volatile Stage stage=Stage.IDLE;
    private static volatile Result result;
    private static volatile Incoming incoming;
    private static InputConstants.Key oldGuard,oldDodge,newGuard,newDodge;
    private static Skill savedGuard,savedDodge;
    private static ItemStack savedMain,savedOff;
    private static float savedStamina,savedHealth;
    private static boolean guardDown,dodgeDown,captured;
    private static long torsoBefore,armsBefore;
    private static float rollStart;
    private LiveDefenseProbe(){}
    private static InputConstants.Key freeKey(Minecraft mc){
        var used=new HashSet<InputConstants.Key>();
        for(var k:mc.options.keyMappings)if(!k.isUnbound())used.add(k.getKey());
        for(int code:new int[]{GLFW.GLFW_KEY_F6,GLFW.GLFW_KEY_F7,GLFW.GLFW_KEY_F8,GLFW.GLFW_KEY_F9,GLFW.GLFW_KEY_F10,
                              GLFW.GLFW_KEY_KP_7,GLFW.GLFW_KEY_KP_8,GLFW.GLFW_KEY_KP_9}){
            var key=InputConstants.Type.KEYSYM.getOrCreate(code);
            if(!used.contains(key))return key;
        }
        throw new IllegalStateException("No unused key in disposable fixture");
    }
    static void setupKeys(Minecraft mc){
        oldGuard=EpicFightKeyMappings.GUARD.getKey();oldDodge=EpicFightKeyMappings.DODGE.getKey();
        newGuard=freeKey(mc);EpicFightKeyMappings.GUARD.setKey(newGuard);
        newDodge=freeKey(mc);EpicFightKeyMappings.DODGE.setKey(newDodge);
        KeyMapping.resetMapping();
        evidence.put("bindings",Map.of("guard_original",oldGuard.getName(),"guard_temporary",newGuard.getName(),
            "dodge_original",oldDodge.getName(),"dodge_temporary",newDodge.getName(),"distinct_unused",true));
    }
    static void prepare(ServerPlayer p){
        var patch=EpicFightCapabilities.getServerPlayerPatch(p);
        if(patch==null||!patch.isEpicFightMode()||p.isCreative()||p.isSpectator())
            throw new IllegalStateException("Actual survival native battle player required");
        savedGuard=patch.getSkill(SkillSlots.GUARD).getSkill();
        savedDodge=patch.getSkill(SkillSlots.DODGE).getSkill();
        savedMain=p.getMainHandItem().copy();savedOff=p.getOffhandItem().copy();
        savedStamina=patch.getStamina();savedHealth=p.getHealth();
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD));
        p.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
        patch.getEventListener().registerContextAwareEvent(EpicFightEventHooks.Entity.TAKE_DAMAGE_INCOME,
            (event,context)->incoming=new Incoming(event.isCanceled(),event.isParried(),event.getResult().name(),event.getDamage()),
            OBS,Integer.MIN_VALUE+1);
        setSkill(p,SkillSlots.GUARD,EpicFightSkills.GUARD.get());
        setSkill(p,SkillSlots.DODGE,EpicFightSkills.ROLL.get());
        patch.setStamina(patch.getMaxStamina());
    }
    private static void setSkill(ServerPlayer p,SkillSlots slot,Skill skill){
        var patch=EpicFightCapabilities.getServerPlayerPatch(p);
        var container=patch.getSkill(slot);
        container.setSkill(skill,true);
        EpicFightNetworkManager.sendToPlayer(container.createSyncPacketToLocalPlayer(),p);
    }
    static void parry(ServerPlayer p){setSkill(p,SkillSlots.GUARD,EpicFightSkills.PARRYING.get());}
    static void normalGuard(ServerPlayer p){setSkill(p,SkillSlots.GUARD,EpicFightSkills.GUARD.get());}
    static boolean ready(Minecraft mc,boolean parry){
        var patch=EpicFightCapabilities.getLocalPlayerPatch(mc.player);
        return patch!=null&&patch.isEpicFightMode()&&mc.player.onGround()&&!patch.isHoldingAny()&&Phase2AppearanceProbe.recovered(mc)
            &&mc.player.getMainHandItem().is(Items.IRON_SWORD)&&mc.player.getOffhandItem().isEmpty()
            &&patch.getSkill(SkillSlots.GUARD).getSkill()==(parry?EpicFightSkills.PARRYING.get():EpicFightSkills.GUARD.get())
            &&patch.getSkill(SkillSlots.DODGE).getSkill()==EpicFightSkills.ROLL.get();
    }
    static void begin(Minecraft mc,String name){
        if(stage!=Stage.IDLE)throw new IllegalStateException("Previous defense not released");
        result=null;incoming=null;error.set(null);captured=false;
        stage=Stage.valueOf(name);
        if(stage==Stage.DODGE){dodgeDown=true;KeyMapping.set(newDodge,true);KeyMapping.click(newDodge);}
        else{guardDown=true;KeyMapping.set(newGuard,true);}
    }
    static void input(Minecraft mc){
        if(stage==Stage.IDLE||mc.screen!=null)return;
        if(newGuard!=null)KeyMapping.set(newGuard,guardDown);
        if(newDodge!=null)KeyMapping.set(newDodge,dodgeDown);
    }
    private static String animation(PlayerPatch<?> patch){
        var player=patch.getAnimator().getPlayerFor(null);
        if(player==null||player.getRealAnimation()==null||player.getRealAnimation().registryName()==null)return "";
        return player.getRealAnimation().registryName().toString();
    }
    static void serverTick(ServerPlayer p){
        Stage s=stage;if(s==Stage.IDLE||result!=null||error.get()!=null)return;
        try{
            var patch=EpicFightCapabilities.getServerPlayerPatch(p);
            if(patch==null)return;
            if(s==Stage.DODGE){
                String anim=animation(patch);
                if(!Animations.BIPED_ROLL_FORWARD.registryName().toString().equals(anim))return;
                if(!(rollStart>patch.getStamina()))throw new IllegalStateException("Native roll did not debit actual stamina");
                result=new Result(s.name(),anim,false,null,p.getHealth(),p.getHealth(),rollStart,patch.getStamina());
                return;
            }
            var slot=patch.getSkill(SkillSlots.GUARD);
            if(!slot.isActivated()||slot.getSkill()==null||!patch.isHoldingSkill(slot.getSkill()))return;
            var view=p.getViewVector(1).multiply(1,0,1).normalize();
            var pos=p.position().add(view.scale(s==Stage.REAR?-1.8:1.8));
            Husk attacker=EntityType.HUSK.create(p.serverLevel());
            if(attacker==null)throw new IllegalStateException("Native attacker unavailable");
            attacker.setPos(pos.x,pos.y,pos.z);attacker.setNoAi(true);attacker.setNoGravity(true);
            p.serverLevel().addFreshEntity(attacker);
            try{
                p.invulnerableTime=0;
                float health=p.getHealth(),stamina=patch.getStamina();
                incoming=null;
                boolean hurt=p.hurt(p.damageSources().mobAttack(attacker),s==Stage.REAR?4:12);
                Incoming hit=incoming;
                if(hit==null)throw new IllegalStateException("Logged-in hurt did not reach Epic Fight's native incoming hook");
                if(s==Stage.REAR){
                    if(hit.canceled||hit.parried||!"SUCCESS".equals(hit.result)||!hurt||!(p.getHealth()<health))
                        throw new IllegalStateException("Actual rear hit was not applied: "+hit);
                }else{
                    if(!hit.canceled||!hit.result.equals("BLOCKED")||hit.parried!=(s==Stage.PARRY)||hurt||
                        p.getHealth()!=health||!(patch.getStamina()<stamina))
                        throw new IllegalStateException("Native held defense result/health/cost differs: "+hit);
                }
                result=new Result(s.name(),animation(patch),hurt,hit,health,p.getHealth(),stamina,patch.getStamina());
            }finally{attacker.discard();}
        }catch(RuntimeException ex){error.compareAndSet(null,ex);}
    }
    static void prepareRoll(ServerPlayer p){
        var patch=EpicFightCapabilities.getServerPlayerPatch(p);
        patch.setStamina(patch.getMaxStamina());rollStart=patch.getStamina();
    }
    static void frameStart(){
        if(stage==Stage.IDLE)return;
        var audit=EpicBodyContour.audit();torsoBefore=audit.torsoDraws();armsBefore=audit.armDraws();
    }
    static void frame(Minecraft mc,Path output){
        if(stage==Stage.IDLE||captured||mc.player==null||mc.screen!=null)return;
        checkError();
        Result hit=result;if(hit==null||!hit.stage.equals(stage.name()))return;
        var patch=EpicFightCapabilities.getLocalPlayerPatch(mc.player);if(patch==null)return;
        if(stage!=Stage.REAR&&!hit.animation.equals(animation(patch)))return;
        var audit=EpicBodyContour.audit();
        boolean first=mc.options.getCameraType().isFirstPerson();
        long draws=first?audit.armDraws()-armsBefore:audit.torsoDraws()-torsoBefore;
        if(draws<=0)return;
        // A rear hit must have reached the actual synchronized client health too.
        if(Math.abs(mc.player.getHealth()-hit.healthAfter)>.01)return;
        try{
            String name=stage.name().toLowerCase(Locale.ROOT);
            Path file=output.resolve("phase2_live_"+name+".png");
            try(NativeImage image=Screenshot.takeScreenshot(mc.getMainRenderTarget())){image.writeToFile(file);}
            var row=new LinkedHashMap<String,Object>();row.put("server",hit);
            row.put("client_animation",animation(patch));row.put("camera",mc.options.getCameraType().name());
            row.put("client_health",mc.player.getHealth());row.put("native_draws_this_frame",draws);
            row.put("file",file.getFileName().toString());
            row.put("sha256",HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file))));
            evidence.put(name,row);captured=true;
        }catch(Exception ex){throw new IllegalStateException("Native live defense framebuffer",ex);}
    }
    private static void checkError(){var ex=error.get();if(ex!=null)throw new IllegalStateException("Integrated native defense failed",ex);}
    static boolean done(){checkError();return captured&&result!=null;}
    static void end(Minecraft mc){
        if(!done())throw new IllegalStateException("No native live defense evidence");
        stage=Stage.IDLE;guardDown=false;dodgeDown=false;
        KeyMapping.set(newGuard,false);KeyMapping.set(newDodge,false);
        EpicFightKeyMappings.GUARD.setDown(false);EpicFightKeyMappings.DODGE.setDown(false);
    }
    static boolean released(Minecraft mc){
        var patch=EpicFightCapabilities.getLocalPlayerPatch(mc.player);
        return patch!=null&&!patch.isHoldingAny()&&!patch.getSkill(SkillSlots.GUARD).isActivated()&&Phase2AppearanceProbe.recovered(mc);
    }
    static boolean releasedServer(ServerPlayer p){
        var patch=EpicFightCapabilities.getServerPlayerPatch(p);
        return patch!=null&&!patch.isHoldingAny()&&!patch.getSkill(SkillSlots.GUARD).isActivated()&&
            !patch.getEntityState().inaction()&&patch.getEntityState().canBasicAttack();
    }
    static void restore(ServerPlayer p){
        var patch=EpicFightCapabilities.getServerPlayerPatch(p);
        patch.getEventListener().removeListenersBelongTo(OBS);
        setSkill(p,SkillSlots.GUARD,savedGuard);setSkill(p,SkillSlots.DODGE,savedDodge);
        p.setItemInHand(InteractionHand.MAIN_HAND,savedMain);p.setItemInHand(InteractionHand.OFF_HAND,savedOff);
        patch.setStamina(savedStamina);p.setHealth(Math.min(savedHealth,p.getMaxHealth()));
    }
    static void cleanupKeys(){
        stage=Stage.IDLE;guardDown=false;dodgeDown=false;
        if(newGuard!=null)KeyMapping.set(newGuard,false);
        if(newDodge!=null)KeyMapping.set(newDodge,false);
        if(oldGuard!=null&&oldDodge!=null){
            EpicFightKeyMappings.GUARD.setDown(false);EpicFightKeyMappings.DODGE.setDown(false);
            EpicFightKeyMappings.GUARD.setKey(oldGuard);EpicFightKeyMappings.DODGE.setKey(oldDodge);KeyMapping.resetMapping();
            evidence.put("bindings_restored",EpicFightKeyMappings.GUARD.getKey().equals(oldGuard)&&EpicFightKeyMappings.DODGE.getKey().equals(oldDodge));
        }
    }
    static Map<String,Object> evidence(){return Map.copyOf(evidence);}
}
