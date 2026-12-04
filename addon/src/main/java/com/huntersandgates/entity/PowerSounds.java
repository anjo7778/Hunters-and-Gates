package com.huntersandgates.entity;
import com.huntersandgates.HuntersGates;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.*;

public final class PowerSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS=DeferredRegister.create(Registries.SOUND_EVENT,HuntersGates.ID);
    public static final DeferredHolder<SoundEvent,SoundEvent> CHARGE=SOUNDS.register("gaster_charge",()->SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"gaster_charge")));
    public static final DeferredHolder<SoundEvent,SoundEvent> FIRE=SOUNDS.register("gaster_fire",()->SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"gaster_fire")));
    public static final DeferredHolder<SoundEvent,SoundEvent> AMBULANCE_SIREN=SOUNDS.register("ambulance_siren",
            ()->SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"ambulance_siren")));
    public static final DeferredHolder<SoundEvent,SoundEvent> GATE_WARNING=SOUNDS.register("gate_warning",()->SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"gate_warning")));
    private PowerSounds(){}
}
