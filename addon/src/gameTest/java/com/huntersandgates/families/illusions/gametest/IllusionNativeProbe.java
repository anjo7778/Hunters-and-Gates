package com.huntersandgates.families.illusions.gametest;
import com.huntersandgates.entity.PowerDecoyEntity;
import com.huntersandgates.families.illusions.MirrorArrangement;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.test.extensions.FamilyGameTestProbe;
import java.util.List;

public final class IllusionNativeProbe implements FamilyGameTestProbe {
    @Override public String familyId() { return "illusions"; }
    @Override public boolean supports(PowerCatalog.Ability ability) { return ability.steps().stream().anyMatch(step->step.text("handler","").equals("illusions:mirror_arrangement")); }
    @Override public List<Prerequisite> prerequisites(PowerCatalog.Ability ability) {
        return ability.id().equals("illusions_perception_reading")?List.of(new Prerequisite("illusions_illusory_marker",8)):List.of();
    }
    @Override public Object capture(Context context) { return context.actor().getUUID(); }
    @Override public int maximumObservationTicks(PowerCatalog.Ability ability) { return 12; }
    @Override public void verify(Context context,Object before) {
        var fields=context.helper().getLevel().getEntitiesOfClass(MirrorArrangement.class,context.actor().getBoundingBox().inflate(24),
                field->field.ownedBy(context.actor())&&field.sourceAbility().equals(context.ability().id()));
        context.helper().assertTrue(fields.size()==1&&fields.getFirst().leaseValid(),"A canonical paid source owns one finite image arrangement");
        var field=fields.getFirst();int active=0;
        for(int i=0;i<3;i++)if(field.active(i)) {
            active++;
            context.helper().assertTrue(field.image(i)instanceof PowerDecoyEntity image&&image.ownerId().equals(before)
                            &&image.getMaxHealth()==1&&image.getMainHandItem().isEmpty(),
                    "Images are native fragile decoys, never copies of inventory, skills or native identity");
        }
        context.helper().assertTrue(active>0&&active<=3&&context.actor().getUUID().equals(before),"Image allocation is bounded and the actual caster identity survives");
        if(field.mode().equals("reading"))context.helper().assertTrue(field.observer()==context.target(),"Perception reads a real public native decoy target");
        else context.helper().assertTrue(field.shifts()==1,"The source admits one initial finite arrangement without another AI owner");
    }
}
