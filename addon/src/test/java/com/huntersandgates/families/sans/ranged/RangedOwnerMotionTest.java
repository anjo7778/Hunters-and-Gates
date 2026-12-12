package com.huntersandgates.families.sans.ranged;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import net.minecraft.world.phys.Vec3;
final class RangedOwnerMotionTest {
    @Test void actualPositionsDistinguishStationaryPinnedBodyFromTranslation(){var m=new RangedOwnerMotion();assertTrue(m.observe(1,Vec3.ZERO).isEmpty());assertEquals(Vec3.ZERO,m.observe(2,Vec3.ZERO).orElseThrow());assertEquals(new Vec3(.2,0,0),m.observe(3,new Vec3(.2,0,0)).orElseThrow());}
    @Test void sameTickNativeInputCanUpdateTheOriginalObservation(){var m=new RangedOwnerMotion();m.observe(1,Vec3.ZERO);m.observe(2,Vec3.ZERO);assertEquals(new Vec3(.4,0,0),m.observe(2,new Vec3(.4,0,0)).orElseThrow());}
    @Test void knownPaidCorrectionDoesNotMasqueradeAsVoluntaryInput(){var m=new RangedOwnerMotion();m.observe(1,Vec3.ZERO);m.observe(2,new Vec3(.25,0,0));m.paidCorrection(2,new Vec3(.25,0,0),new Vec3(1.5,0,0));assertEquals(new Vec3(.25,0,0),m.observe(2,new Vec3(1.5,0,0)).orElseThrow());assertEquals(Vec3.ZERO,m.observe(3,new Vec3(1.5,0,0)).orElseThrow());}
    @Test void MissingTicksAndOldTimeCannotManufactureMovementKnowledge(){var m=new RangedOwnerMotion();m.observe(1,Vec3.ZERO);assertTrue(m.observe(4,new Vec3(3,0,0)).isEmpty());assertThrows(IllegalArgumentException.class,()->m.observe(3,Vec3.ZERO));}
}
