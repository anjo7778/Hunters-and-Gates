package com.huntersandgates.society.mixin;

import com.nexshey.huntersociety.data.SocietyHunterProfile;
import net.minecraft.server.level.ServerLevel;
import net.solocraft.entity.HunterEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The native presence factory and checkpoint remain the only Hunter view lifecycle. */
@Pseudo
@Mixin(targets="com.nexshey.huntersociety.presence.HunterPresenceManager",remap=false)
public interface CityHunterPresenceInvoker {
    @Invoker("spawnAtAnchor")
    static HunterEntity hg$spawn(ServerLevel level, SocietyHunterProfile profile, long now) { throw new AssertionError(); }
    @Invoker("savePhysicalState")
    static void hg$save(SocietyHunterProfile profile, HunterEntity hunter, long now) { throw new AssertionError(); }
    @Invoker("discardManaged")
    static void hg$discard(ServerLevel level, HunterEntity hunter) { throw new AssertionError(); }
}
