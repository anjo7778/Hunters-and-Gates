package com.huntersandgates.families.poison.gametest;
import com.huntersandgates.families.poison.CorrosiveGlob;
import com.huntersandgates.families.poison.AdhesiveGlob;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.test.extensions.FamilyGameTestProbe;
public final class PoisonNativeProbe implements FamilyGameTestProbe {
    public String familyId(){return "poison";}
    public boolean supports(PowerCatalog.Ability ability){return ability.id().equals("poison_corrosive_spit")||ability.id().equals("poison_adhesive_venom");}
    private void placeAdhesiveScenario(Context context){
        if(context.ability().id().equals("poison_adhesive_venom")){
            context.target().setPos(context.actor().position().add(0,0,7));
            context.target().setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        }
    }
    public void beforePreparation(Context context){placeAdhesiveScenario(context);}
    public void beforeCast(Context context){placeAdhesiveScenario(context);}
    private static final class AdhesiveObservation {
        final float health;AdhesiveGlob glob;
        AdhesiveObservation(float health){this.health=health;}
    }
    public Object capture(Context context){return context.ability().id().equals("poison_adhesive_venom")
            ?new AdhesiveObservation(context.target().getHealth()):context.target().getHealth();}
    public void afterCast(Context context,Object before){
        if(!(before instanceof AdhesiveObservation observation))return;
        var globs=context.helper().getLevel().getEntitiesOfClass(AdhesiveGlob.class,
                context.actor().getBoundingBox().inflate(24),g->g.ownedBy(context.actor()));
        context.helper().assertTrue(globs.size()==1,"One paid native input admits one finite adhesive delivery");
        observation.glob=globs.getFirst();
    }
    public int maximumObservationTicks(PowerCatalog.Ability ability){return 12;}
    public void verify(Context context,Object before){
        if(before instanceof AdhesiveObservation observation){
            var glob=observation.glob;
            context.helper().assertTrue(glob!=null&&glob.heldOnce(),"A swept adhesive contact establishes an actual native floor bond");
            if(glob.isRemoved())context.helper().assertTrue(context.npc()&&!glob.holding()
                            &&!PowerOperations.controlled(context.target(),"root"),
                    "Native NPC combat may sever a bond, which must release its exact control");
            else context.helper().assertTrue(glob.leaseValid()&&glob.holding()&&PowerOperations.controlled(context.target(),"root"),
                    "The visible native bond has one live canonical controller");
            if(!context.npc())context.helper().assertTrue(context.target().getHealth()==observation.health,
                    "Adhesive contact itself adds no spell damage");
            return;
        }
        var globs=context.helper().getLevel().getEntitiesOfClass(CorrosiveGlob.class,
                context.actor().getBoundingBox().inflate(24),g->g.ownedBy(context.actor()));
        context.helper().assertTrue(globs.size()==1 && globs.getFirst().leaseValid() && globs.getFirst().impacted(),
                "One real native poison cast delivers one leased ballistic glob to impact");
        context.helper().assertTrue(context.target().getHealth()<(Float)before && globs.getFirst().hits()>0
                && globs.getFirst().hits()<=3,"The corrosive impact confirms actual bounded hostile damage");
    }
}
