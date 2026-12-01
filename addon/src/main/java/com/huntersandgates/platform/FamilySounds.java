package com.huntersandgates.platform;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.LivingEntity;

/** Native sound-bank cues are resolved at runtime; no Mojang audio is bundled. */
public final class FamilySounds {
    private FamilySounds() {}
    public static void cast(LivingEntity actor,String family){
        SoundEvent cue=switch(FamilyVisuals.get(family).shape()){
            case "flame"->SoundEvents.BLAZE_SHOOT;
            case "water"->SoundEvents.PLAYER_SPLASH;
            case "rock"->SoundEvents.STONE_BREAK;
            case "metal","slash"->SoundEvents.IRON_GOLEM_ATTACK;
            case "wind"->SoundEvents.ELYTRA_FLYING;
            case "spatial","void"->SoundEvents.ENDERMAN_TELEPORT;
            case "blood","venom"->SoundEvents.SPLASH_POTION_BREAK;
            case "crystal","storm"->SoundEvents.AMETHYST_BLOCK_CHIME;
            default->SoundEvents.ENCHANTMENT_TABLE_USE;
        };
        if(actor.level() instanceof ServerLevel level)level.playSound(null,actor.blockPosition(),cue,SoundSource.PLAYERS,.45f,.9f+actor.getRandom().nextFloat()*.2f);
    }
}
