package com.huntersandgates.society.mixin;

import com.huntersandgates.society.generation.NativeOriginalGuildDefinitions;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.guild.NpcGuildDefinition;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.solocraft.guild.GuildSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Pinned SLHS contract: initialization, pending batches and core repairs share ensureDefinition. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.guild.NpcGuildBootstrap", remap = false)
public abstract class OriginalGuildBootstrapMixin {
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
}
