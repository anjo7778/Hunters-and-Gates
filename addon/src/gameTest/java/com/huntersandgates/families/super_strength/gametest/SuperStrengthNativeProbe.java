package com.huntersandgates.families.super_strength.gametest;
import com.huntersandgates.families.super_strength.GroundGrip;
import com.huntersandgates.platform.*;
import com.huntersandgates.test.extensions.FamilyGameTestProbe;
import net.minecraft.world.phys.Vec3;
public final class SuperStrengthNativeProbe implements FamilyGameTestProbe {
    public String familyId(){return "super_strength";}
    public boolean supports(PowerCatalog.Ability ability){return ability.id().equals("super_strength_ground_grapple");}
    private void placeContact(Context context){
        context.target().setPos(context.actor().position().add(0,0,2));context.target().setDeltaMovement(Vec3.ZERO);
    }
    public void beforePreparation(Context context){placeContact(context);}
    public void beforeCast(Context context){placeContact(context);}
    public Object capture(Context context){return context.target().getHealth();}
    public int maximumObservationTicks(PowerCatalog.Ability ability){return 10;}
    public void verify(Context context,Object before){
        var grips=context.helper().getLevel().getEntitiesOfClass(GroundGrip.class,
                context.actor().getBoundingBox().inflate(8),g->g.ownedBy(context.actor()));
        context.helper().assertTrue(grips.size()==1&&grips.getFirst().leaseValid()&&grips.getFirst().holding()
                &&PowerOperations.controlled(context.target(),"tether"),"One paid native contact hold owns an actual close restraint");
        // A native hunter may legitimately keep attacking with its real weapon
        // during the hold. The controller itself never invokes damage.
        if(!context.npc())context.helper().assertTrue(context.target().getHealth()==(Float)before,
                "Player contact input alone grants no free spell damage");
    }
}
