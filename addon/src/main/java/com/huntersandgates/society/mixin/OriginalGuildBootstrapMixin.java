package com.huntersandgates.society.mixin;

import com.huntersandgates.society.generation.NativeOriginalGuildDefinitions;
import com.huntersandgates.society.generation.NativeOriginalGuildMembers;
import com.huntersandgates.society.generation.NativeOriginalPopulationGuard;
import com.huntersandgates.society.generation.NativeOriginalIndependentFactory;
import com.huntersandgates.society.SocietyServices;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyGuildProfile;
import com.nexshey.huntersociety.guild.NpcGuildDefinition;
import com.nexshey.huntersociety.guild.NpcGuildBootstrap;
import java.util.List;
import java.util.Set;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.solocraft.guild.GuildSavedData;
import net.solocraft.guild.GuildData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Pinned SLHS contract: initialization, pending batches and core repairs share ensureDefinition. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.guild.NpcGuildBootstrap", remap = false)
public abstract class OriginalGuildBootstrapMixin {
    private static final String ENSURE = "ensureDefinition(Lnet/minecraft/server/level/ServerLevel;"
            + "Lnet/solocraft/guild/GuildSavedData;Lcom/nexshey/huntersociety/data/HunterSocietySavedData;"
            + "Lcom/nexshey/huntersociety/guild/NpcGuildDefinition;Ljava/util/Set;)I";

    @Redirect(method = "initialize", at = @At(value = "INVOKE",
            target = "Lcom/nexshey/huntersociety/guild/NpcGuildRegistry;definitionsFor(J)Ljava/util/List;"))
    private static List<NpcGuildDefinition> huntersgates$savedActiveGuilds(long seed, MinecraftServer server,
                                                                         @Coerce Object state) {
        return NativeOriginalGuildDefinitions.bootstrapDefinitions(server, seed);
    }

    @ModifyConstant(method = {"initialize", "finalizeIfReady", "status"}, constant = @Constant(intValue = 420))
    private static int huntersgates$savedIndependentTarget(int original) {
        var server = ServerLifecycleHooks.getCurrentServer();
        return server == null || !server.isSameThread() ? original
                : NativeOriginalIndependentFactory.target(SocietyServices.nativeData(server));
    }

    @Redirect(method = ENSURE, at = @At(value = "INVOKE",
            target = "Lcom/nexshey/huntersociety/guild/NpcGuildBootstrap;enforceCoreBaseline("
                    + "Lnet/solocraft/guild/GuildData;Lcom/nexshey/huntersociety/data/SocietyGuildProfile;)V"))
    private static void huntersgates$preserveOriginalResources(GuildData guild, SocietyGuildProfile profile,
            ServerLevel level, GuildSavedData guilds, HunterSocietySavedData owner,
            NpcGuildDefinition definition, Set<String> usedNames) {
        if (!NativeOriginalGuildDefinitions.suppressCanonicalBaseline(owner, guild, profile))
            NpcGuildBootstrap.enforceCoreBaseline(guild, profile);
    }

    @Inject(method = "enforceCoreBaseline", at = @At("HEAD"), cancellable = true)
    private static void huntersgates$protectSavedEraBaseline(GuildData guild, SocietyGuildProfile profile,
                                                            CallbackInfo callback) {
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server != null && server.isSameThread() && NativeOriginalGuildDefinitions.suppressCanonicalBaseline(
                SocietyServices.nativeData(server), guild, profile)) callback.cancel();
    }

    @Redirect(method = ENSURE, at = @At(value = "INVOKE",
            target = "Lcom/nexshey/huntersociety/hunter/HunterProfileBootstrap;ensureGuildProfiles("
                    + "Lnet/minecraft/server/level/ServerLevel;Lnet/solocraft/guild/GuildData;"
                    + "Lcom/nexshey/huntersociety/data/HunterSocietySavedData;)I"))
    private static int huntersgates$projectNewFounderExperience(ServerLevel level, GuildData guild,
            HunterSocietySavedData owner, ServerLevel suppliedLevel, GuildSavedData guilds,
            HunterSocietySavedData suppliedOwner, NpcGuildDefinition definition, Set<String> usedNames) {
        return NativeOriginalGuildMembers.ensureProfiles(level, guild, owner, definition.id());
    }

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
     * Targeted pinned audit 46930224201 confirms the actual seeding method
     * constructs its roster before organizeNpcTeamsUnchecked and the caller
     * then registers profiles. Assign deterministic member IDs before either
     * downstream native consumer can capture the temporary recruit IDs.
     */
    @Inject(method = "seedNewGuild(Lnet/solocraft/guild/GuildData;"
            + "Lcom/nexshey/huntersociety/guild/NpcGuildDefinition;"
            + "Lcom/nexshey/huntersociety/data/HunterSocietySavedData;JLjava/util/Set;)V",
            at = @At(value = "INVOKE", target = "Lcom/nexshey/huntersociety/guild/NpcGuildBootstrap;organizeNpcTeamsUnchecked(Lnet/solocraft/guild/GuildData;)V",
                    shift = At.Shift.BEFORE))
    private static void huntersgates$projectSeededMembers(GuildData guild, NpcGuildDefinition definition,
            HunterSocietySavedData owner, long seed, Set<String> usedNames, CallbackInfo callback) {
        NativeOriginalGuildMembers.beforeNativeTeams(owner, guild, definition.id(), usedNames);
    }
}
