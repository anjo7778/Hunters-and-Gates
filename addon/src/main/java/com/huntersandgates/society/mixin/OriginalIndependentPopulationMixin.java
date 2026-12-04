package com.huntersandgates.society.mixin;

import com.huntersandgates.society.generation.NativeOriginalIndependentFactory;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.hunter.IndependentHunterPopulation;
import java.util.Random;
import net.minecraft.server.level.ServerLevel;
import net.solocraft.guild.GuildHunter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Exact pinned native founding batch: retain scheduling and the one native registration. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.hunter.IndependentHunterPopulation", remap = false)
public abstract class OriginalIndependentPopulationMixin {
    private static final String BATCH = "ensureBatch(Lnet/minecraft/server/level/ServerLevel;"
            + "Lcom/nexshey/huntersociety/data/HunterSocietySavedData;I)"
            + "Lcom/nexshey/huntersociety/hunter/IndependentHunterPopulation$PopulationReport;";

    @Inject(method = BATCH, at = @At("HEAD"), cancellable = true)
    private static void huntersgates$stopAtFoundingBudget(ServerLevel level, HunterSocietySavedData owner, int budget,
            CallbackInfoReturnable<IndependentHunterPopulation.PopulationReport> callback) {
        if (NativeOriginalIndependentFactory.room(owner) == 0)
            callback.setReturnValue(new IndependentHunterPopulation.PopulationReport(0,
                    IndependentHunterPopulation.count(owner), IndependentHunterPopulation.available(owner, level.getGameTime())));
    }

    @ModifyVariable(method = BATCH, at = @At("HEAD"), argsOnly = true, index = 2)
    private static int huntersgates$boundFoundingBudget(int budget, ServerLevel level, HunterSocietySavedData owner, int supplied) {
        int room = NativeOriginalIndependentFactory.room(owner);
        return room < 0 ? budget : Math.min(budget, room);
    }

    @ModifyConstant(method = BATCH, constant = @Constant(intValue = 420))
    private static int huntersgates$useSavedIndependentTarget(int original, ServerLevel level,
            HunterSocietySavedData owner, int budget) {
        return NativeOriginalIndependentFactory.target(owner);
    }

    @Redirect(method = BATCH, at = @At(value = "INVOKE",
            target = "Lcom/nexshey/huntersociety/hunter/IndependentHunterPopulation;createProfile("
                    + "Lnet/solocraft/guild/GuildHunter;Ljava/lang/String;Ljava/lang/String;Ljava/util/Random;J)"
                    + "Lcom/nexshey/huntersociety/data/SocietyHunterProfile;"))
    private static SocietyHunterProfile huntersgates$foundingProfile(GuildHunter recruit, String rank, String country,
            Random random, long cycle, ServerLevel level, HunterSocietySavedData owner, int budget) {
        return NativeOriginalIndependentFactory.create(owner, recruit, rank, country, random, cycle);
    }

    @Redirect(method = BATCH, at = @At(value = "INVOKE",
            target = "Lcom/nexshey/huntersociety/data/HunterSocietySavedData;putHunterProfile("
                    + "Lcom/nexshey/huntersociety/data/SocietyHunterProfile;)V"))
    private static void huntersgates$commitFoundingProfile(HunterSocietySavedData owner, SocietyHunterProfile profile) {
        NativeOriginalIndependentFactory.register(owner, profile);
    }
}
