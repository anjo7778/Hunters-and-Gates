package com.huntersandgates.families.dragon.gametest;
import com.huntersandgates.families.dragon.BreathSweepController;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.test.extensions.FamilyGameTestProbe;
public final class DragonNativeProbe implements FamilyGameTestProbe {
    private static final class Before { final float health; BreathSweepController breath; Before(float health) { this.health=health; } }
    public String familyId() { return "dragon"; }
    public boolean supports(PowerCatalog.Ability ability) { return ability.id().equals("dragon_breath_sweep"); }
    public void beforeCast(Context context) { context.actor().setYRot(0);context.actor().setXRot(0);context.target().setPos(context.actor().position().add(0,0,3));context.target().setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO); }
    public Object capture(Context context) { return new Before(context.target().getHealth()); }
    public int maximumObservationTicks(PowerCatalog.Ability ability) { return 70; }
    public void afterCast(Context context,Object before) {
        var breaths=context.helper().getLevel().getEntitiesOfClass(BreathSweepController.class,context.actor().getBoundingBox().inflate(12),b->b.ownedBy(context.actor()));
        context.helper().assertTrue(breaths.size()==1&&breaths.getFirst().fundedActive()&&breaths.getFirst().leaseValid(),"One native payment activates one actual source-owned breath channel");
        ((Before)before).breath=breaths.getFirst();
    }
    public void verify(Context context,Object before) {
        var prior=(Before)before;
        context.helper().assertTrue(prior.breath!=null&&prior.breath.confirmedHits()>0&&prior.breath.confirmedHits()<=8
                &&prior.breath.isRemoved()&&context.target().getHealth()<prior.health,
                "The actual clipped breath settles useful native hits within its finite budget and then expires");
    }
}
