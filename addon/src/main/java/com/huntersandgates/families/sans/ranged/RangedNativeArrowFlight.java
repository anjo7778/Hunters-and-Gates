package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.mixin.RangedArrowFlightAccess;
import net.minecraft.world.entity.projectile.AbstractArrow;

/** Native embedded arrows keep a nonzero hit-displacement vector. It is not
 * their future velocity. A later native fall can make the arrow airborne again;
 * this read is deliberately fresh and never records a permanent exclusion. */
public final class RangedNativeArrowFlight {
    private RangedNativeArrowFlight(){}
    public static boolean airborne(AbstractArrow arrow){
        return arrow!=null&&!arrow.isRemoved()&&arrow.isAlive()
                &&!((RangedArrowFlightAccess)arrow).huntersgates$arrowInGround();
    }
}
