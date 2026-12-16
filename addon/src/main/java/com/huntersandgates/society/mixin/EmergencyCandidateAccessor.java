package com.huntersandgates.society.mixin;

import com.huntersandgates.society.raid.NativeRescueChooser;
import java.util.List;
import net.solocraft.guild.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets="com.nexshey.huntersociety.gate.EmergencyOperationsManager$Candidate",remap=false)
public interface EmergencyCandidateAccessor extends NativeRescueChooser.Proposal {
    @Accessor("guild") GuildData hg$rescueGuild();
    @Accessor("team") GuildTeam hg$rescueTeam();
    @Accessor("members") List<GuildHunter> hg$rescueMembers();
}
