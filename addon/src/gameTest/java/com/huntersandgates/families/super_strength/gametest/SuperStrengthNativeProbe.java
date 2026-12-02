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
    private static final class Observation {
        final float health;
        GroundGrip grip;
        Observation(float health){this.health=health;}
    }
    public Object capture(Context context){return new Observation(context.target().getHealth());}
    public void afterCast(Context context,Object before){
        var grips=context.helper().getLevel().getEntitiesOfClass(GroundGrip.class,
                context.actor().getBoundingBox().inflate(8),g->g.ownedBy(context.actor()));
        context.helper().assertTrue(grips.size()==1,"One paid native contact input admits exactly one controller");
        ((Observation)before).grip=grips.getFirst();
    }
    public int maximumObservationTicks(PowerCatalog.Ability ability){return 10;}
    public void verify(Context context,Object before){
        var observation=(Observation)before;var grip=observation.grip;
        context.helper().assertTrue(grip!=null&&grip.heldOnce(),
                "The admitted controller establishes an actual native restraint before combat can sever it; removed="
                        +(grip!=null&&grip.isRemoved())+"; distance="+context.actor().distanceTo(context.target()));
        if(grip.isRemoved())context.helper().assertTrue(context.npc()&&!grip.holding()
                        &&!PowerOperations.controlled(context.target(),"tether"),
                "Native combat may sever an NPC grip, which must release its restraint");
        else context.helper().assertTrue(grip.leaseValid()&&grip.holding()
                        &&PowerOperations.controlled(context.target(),"tether"),
                "A surviving hold retains one valid source-owned restraint");
        // A native hunter may legitimately keep attacking with its real weapon
        // during the hold. The controller itself never invokes damage.
        if(!context.npc())context.helper().assertTrue(context.target().getHealth()==observation.health,
                "Player contact input alone grants no free spell damage");
    }
}
