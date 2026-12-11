package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.power.PowerCombat;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Read-only normal dry jump/knockback admission. Never a flight/hover toggle,
 * vertical displacement, gravity mutation or permission inferred from MP. */
final class RangedAirborneEvasion {
    private RangedAirborneEvasion(){}
    static boolean metadata(ServerPlayer p,double gravity){
        return p!=null&&!p.onGround()&&!p.isNoGravity()&&!p.getAbilities().flying&&!p.isFallFlying()
                &&!p.isInFluidType()&&!p.onClimbable()&&!p.shouldDiscardFriction()
                &&!p.hasEffect(MobEffects.LEVITATION)&&!p.hasEffect(MobEffects.SLOW_FALLING)
                &&Double.isFinite(gravity)&&gravity>0&&gravity<=1&&Double.compare(p.getGravity(),gravity)==0
                &&Double.isFinite(p.getDeltaMovement().lengthSqr())&&Math.abs(p.getDeltaMovement().y)<=4;
    }
    /** Re-run at every original full validation boundary. The original native
     * onGround flag alone cannot manufacture an airborne state over a floor.
     * Require real feet clearance and a nearby full-body safe landing volume. */
    static boolean current(ServerPlayer p,double gravity,Vec3 destination){
        if(!metadata(p,gravity)||destination==null||!Double.isFinite(destination.lengthSqr())
                ||Math.abs(destination.y-p.getY())>.001)return false;
        var body=p.getBoundingBox();
        if(RangedLoadedSpace.terrain(p,body)!=RangedLoadedSpace.Result.CLEAR)return false;
        var feet=new AABB(body.minX+1e-4,body.minY-.05,body.minZ+1e-4,body.maxX-1e-4,body.minY+1e-5,body.maxZ-1e-4);
        if(!RangedWorldWorkBudget.tryUse(p,feet,8))return false;
        if(PowerCombat.loadedTerrainView(p.serverLevel()).getBlockCollisions(p,feet).iterator().hasNext())return false;
        var floor=RangedLoadedBeamTrace.clip(p,destination,destination.add(0,-4,0),.02).trace().orElse(null);
        if(floor==null||!floor.obstructed())return false;
        var landing=body.move(destination.subtract(p.position())).move(0,floor.end().y-destination.y,0);
        return RangedMobilityRoute.supportedForecast(p,landing);
    }
}
