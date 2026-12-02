package com.huntersandgates.society.mixin;

import com.huntersandgates.society.generation.NativeOriginalGuildDefinitions;
import com.huntersandgates.society.generation.NativeOriginalGuildMembers;
import com.huntersandgates.society.generation.NativeOriginalPopulationGuard;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.guild.NpcGuildDefinition;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.solocraft.guild.GuildSavedData;
import net.solocraft.guild.GuildData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Pinned SLHS contract: initialization, pending batches and core repairs share ensureDefinition. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.guild.NpcGuildBootstrap", remap = false)
public abstract class OriginalGuildBootstrapMixin {
    @Inject(method = "ensureDefinition(Lnet/minecraft/server/level/ServerLevel;"
            + "Lnet/solocraft/guild/GuildSavedData;"
            + "Lcom/nexshey/huntersociety/data/HunterSocietySavedData;"
            + "Lcom/nexshey/huntersociety/guild/NpcGuildDefinition;Ljava/util/Set;)I",
            at = @At("HEAD"), cancellable = true)
    private static void huntersgates$protectUnknownDefinition(ServerLevel level, GuildSavedData guilds,
            HunterSocietySavedData owner, NpcGuildDefinition definition, Set<String> usedNames,
            CallbackInfoReturnable<Integer> callback) {
        if (NativeOriginalPopulationGuard.blockGuildDefinition(owner, definition.id())) callback.setReturnValue(0);
    }

    @ModifyVariable(method = "ensureDefinition(Lnet/minecraft/server/level/ServerLevel;"
            + "Lnet/solocraft/guild/GuildSavedData;"
            + "Lcom/nexshey/huntersociety/data/HunterSocietySavedData;"
            + "Lcom/nexshey/huntersociety/guild/NpcGuildDefinition;Ljava/util/Set;)I",
            at = @At("HEAD"), argsOnly = true, index = 3)
    private static NpcGuildDefinition huntersgates$useFoundingNames(NpcGuildDefinition original,
            ServerLevel level, GuildSavedData guilds, HunterSocietySavedData owner,
            NpcGuildDefinition supplied, Set<String> usedNames) {
        return NativeOriginalGuildDefinitions.projectSaved(owner, original);
    }

    /**
     * Actual native first-seeding boundary, before ensureDefinition calls
     * ensureGuildProfiles. The full-manifest adapter refuses a roster that
     * already contains registered profiles. Exact-source GameTests must prove
     * the ordering and native name bookkeeping before original mode is enabled.
     */
    @Inject(method = "seedNewGuild(Lnet/solocraft/guild/GuildData;"
            + "Lcom/nexshey/huntersociety/guild/NpcGuildDefinition;"
            + "Lcom/nexshey/huntersociety/data/HunterSocietySavedData;JLjava/util/Set;)V",
            at = @At("RETURN"))
    private static void huntersgates$projectSeededMembers(GuildData guild, NpcGuildDefinition definition,
            HunterSocietySavedData owner, long seed, Set<String> usedNames, CallbackInfo callback) {
        NativeOriginalGuildMembers.afterNativeSeed(owner, guild, definition.id(), usedNames);
    }
}
