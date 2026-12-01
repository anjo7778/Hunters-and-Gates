package com.huntersandgates.progression;

import com.huntersandgates.society.SocietyPowerAccess;
import java.util.Optional;
import java.util.Set;
import com.huntersandgates.platform.PowerCatalog;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.entity.HunterEntity;

/** Native System/settings adapters edit the existing character portfolio; preferences grant no techniques. */
public final class PowerPreferences {
    private PowerPreferences(){}
    /** Only controls read by the family's reviewed mechanic are exposed to System adapters. */
    public static Set<String> features(String family){
        var modes=PowerCatalog.get().abilities().values().stream().filter(a->a.family().equals(family))
                .flatMap(a->a.steps().stream()).map(s->s.text("behavior",s.text("mode",""))).collect(java.util.stream.Collectors.toSet());
        if(modes.contains("absolute_judgment"))return Set.of("offense","defense","allies","counters","bones","emergency","reposition","range","constructs","reserve","priority","targets","dismiss");
        if(modes.contains("primordial"))return Set.of("offense","defense","reposition","reserve","dismiss");
        return Set.of();
    }
    public static Optional<AutomationControls> controls(LivingEntity actor,String family){
        return PowerProgression.get(actor).filter(p->p.owns(family)&&!features(family).isEmpty()).map(p->p.controlsFor(family));
    }
    public static boolean configure(LivingEntity actor,long expectedRevision,String family,AutomationControls controls){
        var portfolio=PowerProgression.get(actor).orElse(null);
        if(portfolio==null||portfolio.revision()!=expectedRevision||!portfolio.owns(family)||features(family).isEmpty())return false;
        var next=portfolio.configure(family,controls);if(next==portfolio)return true;
        if(actor instanceof ServerPlayer player)return PowerProgression.updatePlayer(player,expectedRevision,next);
        return actor instanceof HunterEntity hunter&&SocietyPowerAccess.updatePortfolio(hunter,expectedRevision,next);
    }
}
