package com.huntersandgates.society.mixin;

import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.Random;
import net.solocraft.guild.GuildHunter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Exact pinned independent profile factory; retain native initialization of new people. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.hunter.IndependentHunterPopulation", remap = false)
public interface OriginalEliteFactoryInvoker {
    @Invoker("createProfile")
    static SocietyHunterProfile huntersgates$createProfile(GuildHunter recruit, String rank, String country,
                                                             Random random, long cycle) {
        throw new AssertionError("Untransformed native profile factory");
    }
}
