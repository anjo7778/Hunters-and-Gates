package com.huntersandgates.test.client;

import com.huntersandgates.appearance.VisualQuality;
import com.huntersandgates.client.appearance.ClientVisualSettings;
import com.huntersandgates.client.appearance.NativeArmorGlow;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Test actual local Epic Fight worn gear; never create a replacement skeleton. */
final class AnimatedArmorSmoke {
    private static final List<EquipmentSlot> SLOTS=List.of(EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET);
    private static final String OUTER="huntersgates:textures/appearance/equipment/pilot/netherite_layer_1.png";
    private static final String INNER="huntersgates:textures/appearance/equipment/pilot/netherite_layer_2.png";
    private final Minecraft mc;
    private final Map<EquipmentSlot,ItemStack> saved=new EnumMap<>(EquipmentSlot.class);
    private final Map<String,Object> evidence=new LinkedHashMap<>();
    private int idleSignature;
    AnimatedArmorSmoke(Minecraft mc){this.mc=mc;}
    Map<String,Object> evidence(){return Map.copyOf(evidence);}
    private static void check(boolean ok,String message){if(!ok)throw new IllegalStateException(message);}
    private static ItemStack expected(EquipmentSlot slot){
        return new ItemStack(switch(slot){
            case HEAD->Items.NETHERITE_HELMET;case CHEST->Items.NETHERITE_CHESTPLATE;
            case LEGS->Items.NETHERITE_LEGGINGS;case FEET->Items.NETHERITE_BOOTS;
            default->throw new IllegalArgumentException("Not a reviewed armor slot");
        });
    }
    void equip(ServerPlayer p){
        for(var slot:SLOTS){saved.put(slot,p.getItemBySlot(slot).copy());p.setItemSlot(slot,expected(slot));}
        p.serverLevel().setDayTime(18000);
    }
    boolean equipped(){
        if(mc.player==null)return false;
        for(var slot:SLOTS)if(!ItemStack.isSameItemSameComponents(mc.player.getItemBySlot(slot),expected(slot)))return false;
        return true;
    }
    boolean active(){
        var r=NativeArmorGlow.animatedReceipt();
        return equipped()&&r.baseLayers()>=4&&r.glowLayers()>=4
                &&r.masks().getOrDefault(OUTER,0)>=3&&r.masks().getOrDefault(INNER,0)>=1;
    }
    boolean absent(){
        var r=NativeArmorGlow.animatedReceipt();
        return equipped()&&r.baseLayers()>=4&&r.glowLayers()==0&&r.masks().isEmpty();
    }
    void recordIdle(){
        check(active(),"Missing actual local Epic Fight animated armor glow");
        var r=NativeArmorGlow.animatedReceipt();idleSignature=r.poseSignature();
        evidence.put("idle_base_layers",r.baseLayers());evidence.put("idle_glow_layers",r.glowLayers());
        evidence.put("idle_masks",r.masks());evidence.put("idle_pose_signature",idleSignature);
    }
    void low(){check(ClientVisualSettings.set(VisualQuality.LOW),"Cannot select Low quality");}
    void high(){check(ClientVisualSettings.set(VisualQuality.HIGH),"Cannot restore High quality");}
    void recordLow(){check(absent(),"Low quality did not preserve native armor while suppressing glow");evidence.put("low_disabled",true);}
    boolean attackReady(){return active()&&NativeArmorGlow.animatedReceipt().poseSignature()!=idleSignature;}
    void recordAttack(){
        check(attackReady(),"Native attack armor pose did not change");
        var r=NativeArmorGlow.animatedReceipt();
        evidence.put("attack_base_layers",r.baseLayers());evidence.put("attack_glow_layers",r.glowLayers());
        evidence.put("attack_masks",r.masks());evidence.put("attack_pose_signature",r.poseSignature());
    }
    void recordOptOut(){
        check(absent(),"Glow opt-out did not preserve native animated armor");
        evidence.put("optout_disabled",true);evidence.put("optout_base_layers",NativeArmorGlow.animatedReceipt().baseLayers());
    }
    void restore(ServerPlayer p){
        for(var slot:SLOTS)p.setItemSlot(slot,saved.get(slot));
        p.serverLevel().setDayTime(6000);
    }
    boolean restored(){
        if(mc.player==null||saved.size()!=4)return false;
        for(var slot:SLOTS)if(!ItemStack.isSameItemSameComponents(mc.player.getItemBySlot(slot),saved.get(slot)))return false;
        evidence.put("original_armor_restored",true);return true;
    }
}
