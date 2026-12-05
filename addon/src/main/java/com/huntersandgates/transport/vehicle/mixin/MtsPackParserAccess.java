package com.huntersandgates.transport.vehicle.mixin;

import java.io.File;
import java.util.Map;
import minecrafttransportsimulator.packloading.PackParser;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Reads the source actually selected by MTS, including packs found beside its engine JAR. */
@Mixin(value = PackParser.class, remap = false)
public interface MtsPackParserAccess {
    @Accessor("packJarMap")
    static Map<String, File> hg$packJars() { throw new AssertionError("MTS pack source accessor did not apply"); }
}
