package com.huntersandgates.families.water.gametest;
import com.huntersandgates.families.water.FundedFixtureController;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.test.extensions.FamilyGameTestProbe;
public final class FundedNativeProbe implements FamilyGameTestProbe {
    public String familyId(){return "water";}
    public boolean supports(PowerCatalog.Ability ability){return ability.id().startsWith("water_funded_");}
    public int maximumObservationTicks(PowerCatalog.Ability ability){return 6;}
    public Object capture(Context context){return context.target().getHealth();}
    public void verify(Context c,Object before){var fields=c.helper().getLevel().getEntitiesOfClass(FundedFixtureController.class,c.actor().getBoundingBox().inflate(16),f->f.ownedBy(c.actor())&&f.sourceAbility().equals(c.ability().id()));
        c.helper().assertTrue(fields.size()==1&&fields.getFirst().fundedActive()&&fields.getFirst().renderAdmitted()&&fields.getFirst().shouldRenderAtSqrDistance(1)&&fields.getFirst().rootDenied&&fields.getFirst().hits>0
                &&c.target().getHealth()<(Float)before,"A real paid canonical fixture activates one exact leased source before its actual hit");}
}
