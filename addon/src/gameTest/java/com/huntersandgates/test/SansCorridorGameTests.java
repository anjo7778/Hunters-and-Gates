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
    @GameTest(template="formation_arena",timeoutTicks=40)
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
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=60)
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
