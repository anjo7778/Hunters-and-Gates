package com.huntersandgates.society.mixin;

import com.huntersandgates.society.life.LifeFamilyService;
import com.huntersandgates.society.generation.NativeOriginalEliteFactory;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.Random;
import net.solocraft.guild.GuildHunter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.hunter.IndependentHunterPopulation", remap = false)
public abstract class LifeFamilyFactoryMixin {
    @Inject(method = "createProfile(Lnet/solocraft/guild/GuildHunter;Ljava/lang/String;Ljava/lang/String;Ljava/util/Random;J)Lcom/nexshey/huntersociety/data/SocietyHunterProfile;", at = @At("HEAD"))
    private static void huntersgates$familyCandidate(GuildHunter recruit, String rank, String country, Random random,
                                                    long cycle, CallbackInfoReturnable<SocietyHunterProfile> callback) {
        if (!NativeOriginalEliteFactory.isFoundingRecruit(recruit))
            LifeFamilyService.prepareNativeReplacement(recruit, country, cycle);
    }
}
