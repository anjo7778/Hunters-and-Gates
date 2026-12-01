package com.huntersandgates.families.poison.gametest;
import com.huntersandgates.families.poison.CorrosiveGlob;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.test.extensions.FamilyGameTestProbe;
public final class PoisonNativeProbe implements FamilyGameTestProbe {
    public String familyId(){return "poison";}
    public boolean supports(PowerCatalog.Ability ability){return ability.id().equals("poison_corrosive_spit");}
    public Object capture(Context context){return context.target().getHealth();}
    public int maximumObservationTicks(PowerCatalog.Ability ability){return 12;}
    public void verify(Context context,Object before){
        var globs=context.helper().getLevel().getEntitiesOfClass(CorrosiveGlob.class,
                context.actor().getBoundingBox().inflate(24),g->g.ownedBy(context.actor()));
        context.helper().assertTrue(globs.size()==1 && globs.getFirst().leaseValid() && globs.getFirst().impacted(),
                "One real native poison cast delivers one leased ballistic glob to impact");
        context.helper().assertTrue(context.target().getHealth()<(Float)before && globs.getFirst().hits()>0
                && globs.getFirst().hits()<=3,"The corrosive impact confirms actual bounded hostile damage");
    }
}
