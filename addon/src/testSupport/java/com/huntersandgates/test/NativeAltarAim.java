package com.huntersandgates.test;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Fixture prediction of the original Entity.lookAt input, without moving an actor. */
final class NativeAltarAim {
    record Rotation(float pitch,float yaw) {}
    static Rotation toward(Vec3 eyes,Vec3 aim) {
        double dx=aim.x-eyes.x,dy=aim.y-eyes.y,dz=aim.z-eyes.z;
        float pitch=Mth.wrapDegrees((float)(-(Mth.atan2(dy,Math.sqrt(dx*dx+dz*dz))*180.0F/(float)Math.PI)));
        float yaw=Mth.wrapDegrees((float)(Mth.atan2(dz,dx)*180.0F/(float)Math.PI)-90.0F);
        return new Rotation(pitch,yaw);
    }
    static Vec3 direction(Entity player,Vec3 eyes,Vec3 aim) {
        var rotation=toward(eyes,aim);
        return player.calculateViewVector(rotation.pitch(),rotation.yaw());
    }
    private NativeAltarAim() {}
}
