package com.huntersandgates.families.sans;

import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.platform.extensions.LeasedFamilyController;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerCombat;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** One native paid Phantom Step. Planning has no stamina, animation or motion effects. */
public final class SansPhantomController extends LeasedFamilyController {
    private ServerPlayer owner;
    private Vec3 origin,destination;
    private boolean started,moved;
    public SansPhantomController(EntityType<? extends SansPhantomController> type,Level level){super(type,level);}
    @Override protected void defineFamilyData(SynchedEntityData.Builder builder) {}
    @Override protected boolean initialize(FamilyExecution e) {
        if(!(e.actor() instanceof ServerPlayer p)||!SansPassiveRules.qualified(p,65,PowerMastery.EXPERT)
                ||!SansNativeEvade.ready(p)||!SansNativeEvade.canPay(p))return false;
        owner=p;origin=p.position();destination=plan(p);if(destination==null)return false;
        setPos(origin);return true;
    }
    private static Vec3 plan(ServerPlayer p) {
        Vec3 look=p.getLookAngle();var direction=new Vec3(look.x,0,look.z);
        if(direction.lengthSqr()<.001)return null;direction=direction.normalize();
        for(double range=6;range>=1;range-=.5){
            Vec3 next=p.position().add(direction.scale(range));
            if(PowerTargets.standable(p,next)&&clearPath(p,p.position(),next))return next;
        }
        return null;
    }
    private static boolean clearPath(ServerPlayer p,Vec3 from,Vec3 to) {
        return PowerCombat.isLoadedAndUnobstructed(p.serverLevel(),p,p.getBoundingBox().move(from.subtract(p.position())).expandTowards(to.subtract(from)));
    }
    @Override protected boolean validateFundedPlan(FamilyExecution e) {
        return owner!=null&&e.planningValid()&&SansNativeEvade.ready(owner)&&SansNativeEvade.canPay(owner)
                &&origin.distanceToSqr(owner.position())<.0625&&PowerTargets.standable(owner,destination)&&clearPath(owner,origin,destination);
    }
    @Override protected void serverTick(FamilyExecution e,int age) {
        if(!started){
            if(committedPlayerMana()<=0||!validateFundedPlan(e)
                    ||!SansNativeEvade.beginPhantom(owner,getUUID(),()->!isRemoved()&&leaseValid())){discard();return;}
            started=true;e.effect(PowerEffectEntity.PORTAL,origin,origin.add(0,.2,0),.5f,3);
        }
        if(age==4){
            if(!SansNativeEvade.phantomCommitted(owner,getUUID())||origin.distanceToSqr(owner.position())>.25
                    ||!PowerTargets.standable(owner,destination)||!clearPath(owner,origin,destination)
                    ||!e.teleport(destination)){discard();return;}
            // Keep the paid source beside its actor before revalidating custody.
            // The departure body's vertical center is just outside a six-block
            // sphere after a full-range blink; it must not retire its own permit.
            setPos(destination);
            if(!SansNativeEvade.armPhantom(owner,getUUID())){discard();return;}
            moved=true;
        }
        if(age>=12||age>4&&!moved)discard();
    }
    @Override protected void cleanup(FamilyExecution e){if(owner!=null)SansNativeEvade.revoke(owner,getUUID());}
}
