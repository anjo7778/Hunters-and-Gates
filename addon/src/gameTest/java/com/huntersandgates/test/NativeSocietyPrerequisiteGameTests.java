package com.huntersandgates.test;

import com.huntersandgates.families.spirit_arsenal.PowerArmamentEntity;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.test.extensions.*;
import java.util.List;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;

/** Managed native identity and fatigue remain the NPC payment owner. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeSocietyPrerequisiteGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=350)
    public static void managedHunterPaysForPreparationAndDependentActionWithoutResettingCadence(GameTestHelper h){
        var fixture=new ManagedFamilyFixture(h,PowerFamily.SPIRIT_ARSENAL);
        var parent=PowerCatalog.get().abilities().get("arsenal_recall");
        var context=new FamilyGameTestProbe.Context(h,fixture.hunter,fixture.target,parent,true);
        Runnable cleanup=()->{PowerCombat.clear(fixture.hunter);fixture.close();};
        FamilyPrerequisiteRunner.run(context,List.of(new FamilyGameTestProbe.Prerequisite("arsenal_citadel",90)),fixture::prepareForAbility,()->{
            var owned=h.getLevel().getEntitiesOfClass(PowerArmamentEntity.class,fixture.hunter.getBoundingBox().inflate(64),e->e.ownedBy(fixture.hunter));
            h.assertTrue(owned.size()==1,"Native NPC preparation allocation survives the real charge/cadence window");
            var allocation=owned.getFirst();
            FamilyPrerequisiteRunner.castPaid(context,parent);
            h.assertTrue(allocation.recalls()==1&&!allocation.isRemoved()&&fixture.cooldown(parent.id()),"Dependent action uses the same allocation and commits its native deadline; castPaid observes the exact fatigue commit");
            cleanup.run();h.succeed();
        },cleanup);
    }
}
