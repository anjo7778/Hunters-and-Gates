package com.huntersandgates.integration.system.mixin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
/** The optional config plugin edits only the target's existing subscriber annotation. */
@Pseudo
@Mixin(targets="fr.saruki.slrdungeons.client.SystemTakeover",remap=false)
public abstract class SystemRouteAnchorMixin{}
