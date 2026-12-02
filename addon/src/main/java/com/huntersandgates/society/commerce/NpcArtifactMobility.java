package com.huntersandgates.society.commerce;

import com.huntersandgates.equipment.CatalogArtifactEffects;
import com.huntersandgates.platform.PowerTargets;
import java.util.Optional;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.solocraft.entity.HunterEntity;

/** Paid emergency blink away from the currently validated monster, not a new navigation or gate system. */
final class NpcArtifactMobility {
    static Optional<Vec3> prepare(HunterEntity actor,CatalogArtifactEffects.Effect e,LivingEntity foe){
        if(e.mode()!=CatalogArtifactEffects.Mode.BLINK||!NpcArtifactUse.eligible(actor)
                ||!NpcArtifactCombat.validTarget(actor,foe)||actor.isPassenger()
                ||!actor.onGround()||actor.isUnderWater()||actor.fallDistance>0
                ||actor.getHealth()>actor.getMaxHealth()*.35F||foe.distanceToSqr(actor)>16)return Optional.empty();
        Vec3 away=actor.position().subtract(foe.position()).multiply(1,0,1);
        return CatalogArtifactEffects.sweptDestination(actor,away,e.amount())
            .filter(p->p.distanceToSqr(foe.position())>actor.distanceToSqr(foe)+4);
    }
    static boolean stillValid(HunterEntity actor,CatalogArtifactEffects.Effect e,LivingEntity foe,Vec3 prepared){
        return prepared!=null&&prepare(actor,e,foe).filter(p->p.distanceToSqr(prepared)<1e-8).isPresent();
    }
    static boolean apply(HunterEntity actor,CatalogArtifactEffects.Effect e,LivingEntity foe,Vec3 prepared){
        if(!stillValid(actor,e,foe,prepared))return false;
        Vec3 before=actor.position();
        if(!PowerTargets.safeTeleport(actor,prepared))return false;
        // A foreign teleport veto must not count as successful displacement.
        if(actor.position().distanceToSqr(before)<1e-8)return false;
        actor.getNavigation().stop();
        return true;
    }
    private NpcArtifactMobility(){}
}
