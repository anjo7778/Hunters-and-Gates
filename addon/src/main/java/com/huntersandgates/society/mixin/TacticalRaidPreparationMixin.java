package com.huntersandgates.society.mixin;

import com.huntersandgates.society.raid.NativeTacticalReadiness;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyGuildProfile;
import java.util.Random;
import net.solocraft.guild.GuildData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Exact pinned native preparation signatures from audit 46930224201. Never rewrites resolveRaid or its settlement. */
@Pseudo
@Mixin(targets="com.nexshey.huntersociety.simulation.HunterSocietySimulation",remap=false)
public abstract class TacticalRaidPreparationMixin {
    @Inject(method="raidStartChance(Lnet/solocraft/guild/GuildData;"
            +"Lcom/nexshey/huntersociety/data/SocietyGuildProfile;"
            +"Lcom/nexshey/huntersociety/data/HunterSocietySavedData;)D",at=@At("RETURN"),cancellable=true)
    private static void huntersgates$considerActualSquadReadiness(GuildData guild,SocietyGuildProfile profile,
            HunterSocietySavedData data,CallbackInfoReturnable<Double> callback) {
        callback.setReturnValue(NativeTacticalReadiness.startChance(guild,data,callback.getReturnValue()));
    }

    @WrapOperation(method="startRaidPreparation(Lnet/solocraft/guild/GuildData;"
            +"Lcom/nexshey/huntersociety/data/SocietyGuildProfile;"
            +"Lcom/nexshey/huntersociety/data/HunterSocietySavedData;Ljava/util/Random;)V",
            at=@At(value="INVOKE",target="Lcom/nexshey/huntersociety/simulation/HunterSocietySimulation;selectGateRank("
                    +"Lnet/solocraft/guild/GuildData;Lcom/nexshey/huntersociety/data/SocietyGuildProfile;"
                    +"Lcom/nexshey/huntersociety/data/HunterSocietySavedData;Ljava/util/Random;)I"),require=1)
    private static int huntersgates$prepareSaferNativeThreat(GuildData guild,SocietyGuildProfile profile,
            HunterSocietySavedData data,Random random,Operation<Integer> original) {
        int proposed=original.call(guild,profile,data,random);
        return NativeTacticalReadiness.prepareThreat(guild,data,proposed);
    }
}
