package com.huntersandgates.progression;

import com.huntersandgates.society.SocietyPowerAccess;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.entity.HunterEntity;

/** Native System/settings adapters edit the existing character portfolio; preferences grant no techniques. */
public final class PowerPreferences {
    private PowerPreferences(){}
    public static Optional<AutomationControls> controls(LivingEntity actor,String family){
        return PowerProgression.get(actor).filter(p->p.owns(family)).map(p->p.controlsFor(family));
    }
    public static boolean configure(LivingEntity actor,long expectedRevision,String family,AutomationControls controls){
        var portfolio=PowerProgression.get(actor).orElse(null);
        if(portfolio==null||portfolio.revision()!=expectedRevision||!portfolio.owns(family))return false;
        var next=portfolio.configure(family,controls);if(next==portfolio)return true;
        if(actor instanceof ServerPlayer player)return PowerProgression.updatePlayer(player,expectedRevision,next);
        return actor instanceof HunterEntity hunter&&SocietyPowerAccess.updatePortfolio(hunter,expectedRevision,next);
    }
}
