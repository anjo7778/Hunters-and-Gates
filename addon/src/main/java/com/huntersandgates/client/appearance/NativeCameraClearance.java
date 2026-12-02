package com.huntersandgates.client.appearance;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.client.mixin.CameraPositionInvoker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Camera;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** Keep a small positive clearance from the solid surface selected by the native
 * camera. Never extend zoom, replace rotation/lock-on or move a first-person,
 * spectator, sleeping or nonlocal camera. This runs after camera setup even when
 * Epic Fight supplies its own transform. */
@EventBusSubscriber(modid=HuntersGates.ID,value=Dist.CLIENT)
public final class NativeCameraClearance {
    private static final double CLEARANCE=.08;
    private NativeCameraClearance(){}
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void correct(ViewportEvent.ComputeCameraAngles event){
        correct(event.getCamera(),(float)event.getPartialTick());
    }
    public static void correct(Camera camera,float partialTick){
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.level==null||camera.getEntity()!=mc.player
            ||mc.options.getCameraType().isFirstPerson()||mc.player.isSpectator()||mc.player.isSleeping())return;
        Vec3 eye=mc.player.getEyePosition(partialTick);
        Vec3 original=camera.getPosition();Vec3 offset=original.subtract(eye);
        double distance=offset.length();
        if(!Double.isFinite(distance)||distance<1e-5||distance>64)return;
        Vec3 direction=offset.scale(1/distance);
        // Probe just beyond the endpoint so exact surface contact cannot turn
        // into interior penetration through floating point rounding.
        var hit=mc.level.clip(new ClipContext(eye,original.add(direction.scale(CLEARANCE)),
                    ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,mc.player));
        if(hit.getType()!=HitResult.Type.BLOCK)return;
        double along=hit.getLocation().subtract(eye).dot(direction);
        if(!Double.isFinite(along)||along<0||along>distance+CLEARANCE)return;
        double safe=Math.max(0,Math.min(distance,along-CLEARANCE));
        if(safe>=distance-1e-6)return;
        Vec3 corrected=eye.add(direction.scale(safe));
        ((CameraPositionInvoker)camera).huntersgates$setPosition(corrected.x,corrected.y,corrected.z);
    }
}
