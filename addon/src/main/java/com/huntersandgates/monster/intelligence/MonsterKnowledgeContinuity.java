package com.huntersandgates.monster.intelligence;

import com.huntersandgates.monster.MonsterSocietySavedData;
import com.huntersandgates.monster.MonsterSocietyState;
import com.huntersandgates.monster.MonsterDisasters;
import com.huntersandgates.monster.intelligence.group.ColonyIntelligence;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;

/** Knowledge-only bridge at the existing exclusive native-to-colony census handoff. */
public final class MonsterKnowledgeContinuity {
    private MonsterKnowledgeContinuity(){}

    /** An aggregate colony is not the same individual as a future sentry. Preserve the original mind;
     * communicate only this verified survivor's direct facts, with their original receipt and witness. */
    public static boolean adoptedEscape(ServerLevel level,Mob source,UUID incident,MonsterSocietyState.Region home,
            MonsterSocietySavedData owner,long adoptedDay){
        if(level==null||source==null||incident==null||home==null||owner==null||!level.getServer().isSameThread()
                ||source.level()!=level||level.getEntity(source.getUUID())!=source||!source.isAlive()||source.isRemoved()
                ||source.getTarget()!=null||!owner.healthy(level.getServer().overworld().getSeed())
                ||!source.getPersistentData().hasUUID("hs_gate_break_id")
                ||!incident.equals(source.getPersistentData().getUUID("hs_gate_break_id")))return false;
        var member=owner.state().disasters().incident(incident).stream().flatMap(i->i.members().stream())
                .filter(m->m.id().equals(source.getUUID())&&m.status()==MonsterDisasters.MemberStatus.TRANSFERRED&&home.equals(m.home())).findFirst();
        if(member.isEmpty())return false;
        var cognition=MonsterIntelligenceRuntime.data(level);
        if(!cognition.healthy(level.getServer().overworld().getSeed())||!cognition.enabled())return false;
        var mind=cognition.find(source.getUUID()).orElse(null);if(mind==null)return false;
        owner.state().configureIntelligence(cognition.settings(),true);long tick=level.getServer().overworld().getGameTime();boolean changed=false;
        // The exclusive native handoff already authenticated this ecology date before transferring
        // its conserved member. Native observation and delivery timestamps remain elapsed ticks.
        owner.state().configureIntelligenceClock(adoptedDay<0?java.util.Optional.empty():
                java.util.Optional.of(new ColonyIntelligence.Clock(tick,adoptedDay)));
        for(var fact:mind.observationsForSharing(tick,cognition.settings()).stream().limit(6).toList()){
            var report=ColonyIntelligence.Report.direct(fact);
            if(report.isPresent())changed|=owner.state().reportEscapeKnowledge(incident,source.getUUID(),home,report.get(),tick);
        }
        // This real survival/return is activity, not another exposure or a new identity.
        cognition.touch(source.getUUID(),tick);if(changed)owner.setDirty();return changed;
    }
}
