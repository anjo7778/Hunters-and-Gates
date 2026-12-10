package com.huntersandgates.test;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.families.sans.gametest.SansQualificationFixture;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import java.util.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class SansCorridorGameTests {
    @GameTest(template="formation_arena",batch="sans_corridor_geometry",timeoutTicks=40)
    public static void corridorProjectileAdvancesOnlyCrossedPairsAndSpendsGapFromOriginalRange(GameTestHelper h){
        var a=new SansCorridorGeometry.Pair(UUID.randomUUID(),new SansCorridorGeometry.Endpoint(new Vec3(0,0,3),new Vec3(0,0,-1)),new SansCorridorGeometry.Endpoint(new Vec3(6,0,3),new Vec3(1,0,0)));
        var b=new SansCorridorGeometry.Pair(UUID.randomUUID(),new SansCorridorGeometry.Endpoint(new Vec3(10,0,3),new Vec3(-1,0,0)),new SansCorridorGeometry.Endpoint(new Vec3(10,0,10),new Vec3(0,0,1)));
        Vec3 origin=new Vec3(0,2,0),direction=new Vec3(0,0,1);
        var route=SansCorridorGeometry.trace(origin,direction,30,.4,List.of(a,b),Set.of(),(from,to)->to,point->true);
        var before=SansCorridorProjectile.advance(route,direction,1.1,30);
        h.assertTrue(before.crossed().isEmpty()&&before.end().distanceToSqr(origin.add(0,0,1.1))<.000001&&Math.abs(before.consumed()-1.1)<.000001,
                "A planned future portal never consumes a hop before the native projectile reaches it");
        var crossing=SansCorridorProjectile.advance(route,direction,3,30);
        h.assertTrue(crossing.crossed().equals(List.of(a.identity()))&&!crossing.ended()&&crossing.end().distanceToSqr(new Vec3(6.04,2,3))<.000001
                &&Math.abs(crossing.consumed()-9.04)<.000001,"Exact entrance contact crosses only that pair and pays its6.04-block gap from remaining original path");
        var after=SansCorridorProjectile.advance(route,direction,4.5,30);
        h.assertTrue(after.crossed().equals(List.of(a.identity()))&&after.end().distanceToSqr(new Vec3(7.54,2,3))<.000001
                &&Math.abs(after.segments().stream().mapToDouble(SansCorridorGeometry.Segment::length).sum()-4.5)<.000001,
                "Native visible movement remains4.5blocks while the gap is additional finite path expenditure");
        var complete=SansCorridorProjectile.advance(route,direction,50,30);
        h.assertTrue(complete.ended()&&complete.crossed().equals(List.of(a.identity(),b.identity()))&&Math.abs(complete.consumed()-30)<.000001
                &&complete.end().distanceToSqr(route.end())<.000001,"At most two ordered actual crossings consume the full original budget without a copied projectile");
        var exact=SansCorridorGeometry.trace(origin,direction,9.04,.4,List.of(a),Set.of(),(from,to)->to,point->true);
        var spent=SansCorridorProjectile.advance(exact,direction,3,9.04);
        h.assertTrue(spent.ended()&&spent.crossed().size()==1&&spent.end().equals(exact.end()),"Budget exhaustion at the exit needs no fabricated zero-length ray leg");
        h.succeed();
    }
    @GameTest(template="formation_arena",batch="sans_corridor_geometry",setupTicks=4,timeoutTicks=60)
    public static void corridorUnqualifiedOriginalBoneStillPaysMovesAndHitsItsNativeTarget(GameTestHelper h){
        try(var f=FormationGameTests.prepare(h,PowerMastery.MASTER)){
            var target=FormationGameTests.enemy(h);f.state().Level=81;f.state().prevLevel=81;PowerProfiles.ensureAwakening(f.player);
            f.state().Mana=HunterMana.maximum(f.player);f.state().MP=f.state().Mana;net.solocraft.util.CooldownManager.set(f.player,"mana_refresh",12000);
            var ability=PowerCatalog.get().abilities().get("bone_barrage");double before=HunterMana.current(f.player);float health=target.getHealth();
            HunterAbilityRegistry.cast(f.player,ability.name());
            var bones=h.getLevel().getEntitiesOfClass(com.huntersandgates.entity.PowerConstructEntity.class,f.player.getBoundingBox().inflate(8),
                    bone->bone.ownedBy(f.player)&&bone.kind()==com.huntersandgates.entity.PowerConstructEntity.BONE);
            h.assertTrue(bones.size()==3&&before-HunterMana.current(f.player)==HunterMana.cost(f.player,AbilityCost.LOW),"Original three projectiles retain one actual native entry price");
            var first=bones.getFirst();var point=first.position();first.tick();
            h.assertTrue(Math.abs(first.position().distanceTo(point)-1.1)<.00001&&!SansQualification.trueAuthority(f.player),"Ordinary paid bone retains native1.1block speed with no manufactured corridor qualification");
            for(int i=0;i<16;i++)for(var bone:bones)if(!bone.isRemoved())bone.tick();
            h.assertTrue(target.getHealth()<health&&HunterMana.current(f.player)==before-HunterMana.cost(f.player,AbilityCost.LOW),"Original source actually damages its target without portal routing or another mana debit");
            target.discard();PowerCombat.clear(f.player);
        }
        h.succeed();
    }
    @GameTest(template="formation_arena",timeoutTicks=40,batch="class_job_sanscorridorgametests_c8cc6ec07161")
    public static void corridorGeometryConsumesSpatialDistanceAndNeverReusesAPair(GameTestHelper h){
        var a=new SansCorridorGeometry.Pair(UUID.randomUUID(),
                new SansCorridorGeometry.Endpoint(new Vec3(0,0,3),new Vec3(0,0,-1)),
                new SansCorridorGeometry.Endpoint(new Vec3(6,0,3),new Vec3(1,0,0)));
        var b=new SansCorridorGeometry.Pair(UUID.randomUUID(),
                new SansCorridorGeometry.Endpoint(new Vec3(10,0,3),new Vec3(-1,0,0)),
                new SansCorridorGeometry.Endpoint(new Vec3(10,0,10),new Vec3(0,0,1)));
        var origin=new Vec3(0,2,0);var forward=new Vec3(0,0,1);
        var trace=SansCorridorGeometry.trace(origin,forward,30,.2,List.of(a,b),Set.of(),(from,to)->to,point->true);
        h.assertTrue(trace.pairs().size()==2&&trace.segments().size()==3&&trace.end().distanceToSqr(new Vec3(10,2,20))<.00001,
                "Two distinct paid-path geometry transitions preserve all thirty blocks including spatial gaps");
        h.assertTrue(Math.abs(trace.consumed()-30)<.00001&&trace.segments().stream().mapToDouble(SansCorridorGeometry.Segment::length).sum()<18,
                "Rendered ray length alone cannot hide the thirteen-block portal distance");
        var reused=SansCorridorGeometry.trace(origin,forward,30,.2,List.of(a,b),Set.of(a.identity()),(from,to)->to,point->true);
        h.assertTrue(reused.segments().size()==1&&reused.end().equals(origin.add(forward.scale(30))),"A previously used pair grants no additional transition");
        var shortPath=SansCorridorGeometry.trace(origin,forward,8,.2,List.of(a,b),Set.of(),(from,to)->to,point->true);
        h.assertTrue(shortPath.pairs().isEmpty()&&shortPath.end().equals(origin.add(forward.scale(8))),"Insufficient remaining path retains the original finite ray");
        var closed=SansCorridorGeometry.trace(origin,forward,30,.2,List.of(a,b),Set.of(),(from,to)->to,point->false);
        h.assertTrue(closed.pairs().isEmpty(),"Unavailable exit geometry never creates a remote segment");
        h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=60,batch="class_job_sanscorridorgametests_a16d0660e5b9")
    public static void corridorCannotManufactureNativeAuthorityFromLegacyMastery(GameTestHelper h){
        try(var f=FormationGameTests.prepare(h,PowerMastery.TRANSCENDENT)){
            f.state().Level=100;f.state().prevLevel=100;SansQualificationFixture.newTranscendent(f.player);PowerProfiles.ensureAwakening(f.player);
            f.state().Mana=HunterMana.maximum(f.player);f.state().MP=f.state().Mana;
            var ability=PowerCatalog.get().abilities().get(SansCorridorController.ID);
            h.assertTrue(ability!=null&&HunterAbilityRegistry.byName(ability.name()).isPresent(),"The real root is registered independently");
            h.assertTrue(!SansQualification.trueAuthority(f.player)&&!SansCorridorController.select(f.player,0,true),"Existing Transcendent ownership grants no fabricated true Authority or endpoint");
            double mana=HunterMana.current(f.player);var position=f.player.position();
            HunterAbilityRegistry.cast(f.player,ability.name());
            h.assertTrue(HunterMana.current(f.player)==mana&&f.player.position().equals(position)
                    &&!AbilityCooldowns.isOnCooldown(f.player,"huntersgates",SansCorridorController.ID)
                    &&h.getLevel().getEntitiesOfClass(SansCorridorController.class,f.player.getBoundingBox().inflate(128),c->c.ownedBy(f.player)).isEmpty(),
                    "Unsupported native qualification produces no paid source, movement, cooldown or resource change");
            h.assertTrue(!SansCorridorController.useClosest(f.player),"A targeting command is not a travel grant");PowerCombat.clear(f.player);
        }h.succeed();
    }
}
