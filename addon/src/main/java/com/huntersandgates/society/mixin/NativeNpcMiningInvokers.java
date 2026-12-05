package com.huntersandgates.society.mixin;

import com.nexshey.huntersociety.data.GateMiningOperation;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import net.minecraft.server.MinecraftServer;
import net.solocraft.guild.GuildData;
import net.solocraft.guild.GuildHunter;
import net.solocraft.guild.GuildSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Original crew/status and completion methods remain the sole native writers. */
@Pseudo
@Mixin(targets="com.nexshey.huntersociety.gate.GateOperationsManager",remap=false)
public interface NativeNpcMiningInvokers {
    @Invoker("restoreMiningCrewState")
    static void hg$restore(GuildSavedData guilds,HunterSocietySavedData data,GuildData guild,GateMiningOperation op) { throw new AssertionError(); }
    @Invoker("finishMiningSession")
    static void hg$finish(MinecraftServer server,GateMiningOperation op,String reason) { throw new AssertionError(); }
    @Invoker("releaseMiningCrew")
    static void hg$release(MinecraftServer server,GateMiningOperation op,boolean clearTeam) { throw new AssertionError(); }
    @Invoker("isBusy")
    static boolean hg$isBusy(GuildHunter member) { throw new AssertionError(); }
}
