package com.huntersandgates.test;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.platform.*;
import com.huntersandgates.power.*;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeSocietySansCastGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=70)
    public static void managedNativeHunterKeepsIdentityFatigueAndBodyOwner(GameTestHelper h){
        var fixture=new ManagedFamilyFixture(h,PowerFamily.SANS);var actor=fixture.hunter;
        fixture.qualifyMonarch(PowerCatalog.get().abilities().get("bone_barrage"));
        boolean ai=actor.isNoAi(),gravity=actor.isNoGravity(),physics=actor.noPhysics;
        h.assertTrue(PowerEngine.castNpc(actor,PowerCatalog.get().abilities().get("bone_barrage")),"Managed native hunter performs the real paid skill");
        var cue=SansCastMotions.cue(actor).orElseThrow();
        h.assertTrue(cue.source().equals("bone_barrage")&&cue.gesture()==SansCastGesture.FLICK&&fixture.cooldown("bone_barrage")&&fixture.fatigue()>0,"The same native cast retains its existing fatigue/cadence owner and source cue");
        h.assertTrue(actor.isNoAi()==ai&&actor.isNoGravity()==gravity&&actor.noPhysics==physics,"Cosmetics do not create an NPC AI or physics owner");
        h.runAfterDelay(12,()->{try(fixture){h.assertTrue(SansCastMotions.cue(actor).isEmpty()&&actor.isNoAi()==ai&&actor.isNoGravity()==gravity&&actor.noPhysics==physics,"Native hunter cosmetic expiry preserves its original flags");PowerCombat.clear(actor);h.succeed();}});
    }
}
