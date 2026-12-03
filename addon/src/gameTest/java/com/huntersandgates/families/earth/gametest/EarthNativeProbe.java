package com.huntersandgates.families.earth.gametest;

import com.huntersandgates.families.earth.FaultField;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.test.extensions.FamilyGameTestProbe;

public final class EarthNativeProbe implements FamilyGameTestProbe {
    public String familyId(){return "earth";}
    public boolean supports(PowerCatalog.Ability ability){return ability.id().equals("earth_fault_line")||ability.id().equals("earth_terraced_battlefield");}
    public Object capture(Context context){return context.target().getHealth();}
    public int maximumObservationTicks(PowerCatalog.Ability ability){return 34;}
    public void verify(Context context,Object before){
        var fields=context.helper().getLevel().getEntitiesOfClass(FaultField.class,context.actor().getBoundingBox().inflate(20),
                field->field.ownedBy(context.actor())&&field.sourceAbility().equals(context.ability().id()));
        context.helper().assertTrue(fields.size()==1,"One native cast creates one canonical Earth controller");
        var field=fields.getFirst(); int expected=context.ability().steps().getFirst().integer("node_count",0);
        context.helper().assertTrue(field.leaseValid()&&field.cells().size()==expected,"Every stone terrace retains loaded connected support and a source lease");
        context.helper().assertTrue(field.hits()>0&&context.target().getHealth()<(Float)before,"The actual grounded field strikes the native eligible target");
    }
}
