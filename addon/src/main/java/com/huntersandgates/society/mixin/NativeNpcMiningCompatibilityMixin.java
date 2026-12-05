package com.huntersandgates.society.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** Install the one checked comparison after the original method wrappers have been merged. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.gate.GateOperationsManager", remap = false, priority = 900)
public abstract class NativeNpcMiningCompatibilityMixin {}
