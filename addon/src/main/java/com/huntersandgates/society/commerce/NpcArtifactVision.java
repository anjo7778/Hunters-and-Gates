package com.huntersandgates.society.commerce;

import com.huntersandgates.equipment.CatalogArtifactEffects;
import java.util.Comparator;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.solocraft.entity.HunterEntity;

/** Paid darkness awareness for an already native-detectable approaching threat.
 * Does not bypass concealment, alter darkness/light, extend attack reach, or
 * recruit an idle Hunter into someone else's combat. */
final class NpcArtifactVision {
    private static final int MAX_LIGHT=7;
    static boolean supports(CatalogArtifactEffects.Effect e){
        return e!=null&&e.mode()==CatalogArtifactEffects.Mode.SELF_STATUS&&MobEffects.NIGHT_VISION.equals(e.status());
    }
    private static boolean dark(ServerLevel level,BlockPos pos){
        return !level.isOutsideBuildHeight(pos)&&level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4)!=null
            &&level.getMaxLocalRawBrightness(pos)<=MAX_LIGHT;
    }
    private static boolean ready(HunterEntity actor){
        return NpcArtifactUse.eligible(actor)&&!actor.isNoAi()&&!actor.isPassenger()&&actor.getTarget()==null
            &&actor.level() instanceof ServerLevel level&&level.getServer().isSameThread()
            &&dark(level,BlockPos.containing(actor.getEyePosition()));
    }
    static boolean valid(HunterEntity actor,LivingEntity foe){
        return ready(actor)&&foe instanceof Mob mob&&foe instanceof Enemy&&mob.getTarget()==actor
            &&!foe.isInvisible()&&actor.canAttack(foe)&&NpcArtifactCombat.detectableTarget(actor,foe)
            &&dark((ServerLevel)actor.level(),BlockPos.containing(foe.getEyePosition()));
    }
    static LivingEntity prepare(HunterEntity actor){
        if(!ready(actor))return null;
        var level=(ServerLevel)actor.level();
        // Existing native entity index only. No chunk loads, path creation or
        // target replacement. Rank/hostility/LOS remain the native authority.
        return level.getEntitiesOfClass(Mob.class,actor.getBoundingBox().inflate(8),
                mob->mob instanceof Enemy&&mob.getTarget()==actor&&!mob.isInvisible())
            .stream().sorted(Comparator.comparingDouble((Mob mob)->mob.distanceToSqr(actor)).thenComparing(Mob::getUUID))
            .limit(16).filter(mob->valid(actor,mob)).findFirst().orElse(null);
    }
    static boolean noticeActive(HunterEntity actor){
        if(!actor.hasEffect(MobEffects.NIGHT_VISION))return false;
        var foe=prepare(actor);
        if(!valid(actor,foe))return false;
        actor.setTarget(foe);
        return actor.getTarget()==foe;
    }
    static boolean apply(HunterEntity actor,CatalogArtifactEffects.Effect effect,LivingEntity foe){
        if(!supports(effect)||!valid(actor,foe)||!CatalogArtifactEffects.applyStatus(actor,effect))return false;
        // The ordinary native target setter still owns acceptance and any
        // event veto. A successful status application is a delivered benefit;
        // never refund it blindly if the target callback changes or vetoes it.
        if(valid(actor,foe))actor.setTarget(foe);
        return true;
    }
    private NpcArtifactVision(){}
}
