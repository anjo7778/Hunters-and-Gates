package com.huntersandgates.test.ranged;

import com.huntersandgates.test.TestHunters;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;

/** Original native body/facing/eye/silence geometry only. Actual hostile goal,
 * visibility, funding and safe movement still require the native journeys. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class RangedEyePerceptionGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void passiveCloseWarningUsesOriginalNativeEyesFacingAndSilence(GameTestHelper h){
        try(var f=TestHunters.unawakened(h)){
            f.player.setPos(h.absoluteVec(new Vec3(10.5,4,10.5)));f.player.setYRot(0);f.player.setXRot(0);
            var original=f.player.position();var velocity=f.player.getDeltaMovement();float health=f.player.getHealth();
            double mana=net.solocraft.api.HunterMana.current(f.player);boolean gravity=f.player.isNoGravity();
            var body=EntityType.HUSK.create(h.getLevel());h.assertTrue(body!=null,"Original native geometry body required");
            body.setPos(original.add(0,0,-2.5));h.assertTrue(h.getLevel().addFreshEntity(body),"Actual native body registration required");
            try{
                h.assertTrue(!body.isSilent()&&!body.isInvisible()&&!body.isNoAi()&&!body.noPhysics,
                        "Unmodified native body metadata must supply the geometric observation");
                h.assertTrue(RangedNativeProbe.closeMeleeWarning(f.player,body),
                        "Actual native eyes behind the original player's facing can enter only the limited close warning geometry");
                body.setSilent(true);
                h.assertTrue(!RangedNativeProbe.closeMeleeWarning(f.player,body),
                        "Actual original silence must veto the close rear warning immediately");
                body.setSilent(false);body.setPos(original.add(0,0,-4.1));
                h.assertTrue(!RangedNativeProbe.closeMeleeWarning(f.player,body),
                        "Actual rear body beyond four blocks remains outside this bounded passive channel");
                body.setSilent(true);body.setPos(original.add(0,0,7));
                h.assertTrue(RangedNativeProbe.closeMeleeWarning(f.player,body),
                        "Native frontal geometry retains its original visual reach even for a silent body");
                body.setPos(original.add(0,0,-2.5));f.player.setYRot(180);
                h.assertTrue(RangedNativeProbe.closeMeleeWarning(f.player,body),
                        "Original native facing, not a cached earlier rear classification, supplies ordinary vision");
                f.player.setYRot(0);body.setSilent(false);
                var arrow=new net.minecraft.world.entity.projectile.Arrow(EntityType.ARROW,h.getLevel());
                arrow.setOwner(body);arrow.setPos(f.player.getEyePosition().add(0,0,-2.5));
                h.assertTrue(h.getLevel().addFreshEntity(arrow)&&!arrow.isInvisible()&&!arrow.noPhysics,"Original visible native projectile body required");
                try{
                    h.assertTrue(RangedNativeProbe.closeProjectileWarning(f.player,arrow),"Actual close rear arrow enters finite passive warning geometry");
                    arrow.setSilent(true);h.assertTrue(!RangedNativeProbe.closeProjectileWarning(f.player,arrow),"Quiet original arrow counters rear warning");
                    arrow.setSilent(false);body.setSilent(true);h.assertTrue(!RangedNativeProbe.closeProjectileWarning(f.player,arrow),"Quiet original shooter also counters rear warning");
                    body.setSilent(false);arrow.setPos(f.player.getEyePosition().add(0,0,-4.1));
                    h.assertTrue(!RangedNativeProbe.closeProjectileWarning(f.player,arrow),"Real distant rear arrow remains outside bounded passive geometry");
                    body.setSilent(true);arrow.setPos(f.player.getEyePosition().add(0,0,7));
                    h.assertTrue(RangedNativeProbe.closeProjectileWarning(f.player,arrow),"Real frontal arrow keeps original visual geometry despite source silence");
                }finally{arrow.discard();}
                h.assertTrue(f.player.position().equals(original)&&f.player.getDeltaMovement().equals(velocity)
                                &&f.player.getHealth()==health&&net.solocraft.api.HunterMana.current(f.player)==mana&&f.player.isNoGravity()==gravity,
                        "Geometry cannot move, damage, debit, refill or change original gravity; no attack or paid dodge is asserted here");
            }finally{body.discard();}
        }
        h.succeed();
    }
}
