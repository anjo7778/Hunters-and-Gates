package com.huntersandgates.families.portals.gametest;

import com.huntersandgates.families.portals.PortalGraph;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.test.FamilyTestFixture;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class PortalSafetyGameTests {
    private static final String PAIR="portals_linked_pair";
    private static FamilyTestFixture prepare(GameTestHelper h) {
        var f=FamilyTestFixture.formationArena(h,PowerMastery.TRANSCENDENT);
        PowerProfiles.assignForTest(f.player,PowerFamily.fromId("portals").orElseThrow());
        var portfolio=PowerProgression.get(f.player).orElseThrow(); var old=portfolio.families().get("portals");
        var next=portfolio.progress("portals",old.preserveLegacy(PowerMastery.TRANSCENDENT,old.legacyAbilities()));
        if(!next.equals(portfolio)) h.assertTrue(PowerProgression.updatePlayer(f.player,portfolio.revision(),next),"Independent fixture mastery is explicit");
        PowerProfiles.ensureAwakening(f.player); f.state().MP=HunterMana.maximum(f.player);
        net.solocraft.util.CooldownManager.set(f.player,"mana_refresh",12000);
        for(int x=4;x<=25;x++) for(int z=4;z<=13;z++) {
            h.setBlock(new BlockPos(x,1,z),Blocks.STONE);
            for(int y=2;y<=5;y++) h.setBlock(new BlockPos(x,y,z),Blocks.AIR);
        }
        f.player.setYRot(-90); f.player.setYHeadRot(-90); f.player.setXRot(0); return f;
    }
    private static PortalGraph cast(GameTestHelper h,FamilyTestFixture f) {
        double mana=HunterMana.current(f.player); HunterAbilityRegistry.cast(f.player,PowerAbilities.byId(PAIR).name());
        var graphs=h.getLevel().getEntitiesOfClass(PortalGraph.class,f.player.getBoundingBox().inflate(24),g -> g.ownedBy(f.player));
        h.assertTrue(graphs.size()==1 && HunterMana.current(f.player)<mana && AbilityCooldowns.isOnCooldown(f.player,"huntersgates",PAIR),"The real native cast pays for one temporary graph");
        return graphs.getFirst();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=60)
    public static void aFreshlyObstructedExitClosesThePairBeforeAnyTransport(GameTestHelper h) {
        var f=prepare(h); var start=f.player.position(); var graph=cast(h,f); double paid=HunterMana.current(f.player);
        h.runAfterDelay(3,()->h.setBlock(new BlockPos(14,3,8),Blocks.STONE));
        h.runAfterDelay(25,()-> { try(f) {
            h.assertTrue(graph.isRemoved() && graph.transits()==0 && graph.invalidated()==1 && f.player.position().distanceToSqr(start)<.01,
                    "Full native body clearance is freshly checked, closing both dependent endpoints before charge completes");
            h.assertTrue(HunterMana.current(f.player)==paid && h.getBlockState(new BlockPos(14,3,8)).is(Blocks.STONE),"Closing an unsafe route retains its native cost and never removes the obstruction");
            PowerCombat.clear(f.player); h.succeed();
        }});
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=60)
    public static void aProtectedLivingBodyAtTheExitPreventsOverlapWithoutMovingIt(GameTestHelper h) {
        var f=prepare(h); var start=f.player.position(); var graph=cast(h,f);
        var bystander=h.spawnWithNoFreeWill(EntityType.VILLAGER,new BlockPos(14,2,8)); bystander.setNoAi(true); bystander.setNoGravity(true);
        var position=bystander.position();
        h.runAfterDelay(25,()-> { try(f) {
            h.assertTrue(graph.transits()==0 && graph.isRemoved() && f.player.position().distanceToSqr(start)<.01
                    && bystander.position().distanceToSqr(position)<.01,"A newly occupied exit cannot relocate the caster into another native body or force the bystander aside");
            bystander.discard(); PowerCombat.clear(f.player); h.succeed();
        }});
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=60)
    public static void canonicalCancellationBeforeChargeCannotLeaveAnExitOrRefundTheCast(GameTestHelper h) {
        var f=prepare(h); var start=f.player.position(); var graph=cast(h,f); double paid=HunterMana.current(f.player);
        h.assertTrue(!graph.getType().canSerialize(),"The transient graph is not a saved world object");
        h.runAfterDelay(3,()->PowerCombat.clear(f.player));
        h.runAfterDelay(25,()-> { try(f) {
            h.assertTrue(graph.isRemoved() && graph.transits()==0 && f.player.position().distanceToSqr(start)<.01 && HunterMana.current(f.player)==paid,
                    "The current source lease cancels every pending route without a teleport, replay or fabricated refund");
            h.succeed();
        }});
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=50)
    public static void hazardousOrUnsupportedGeometryDeniesAdmissionWithoutWorldRepair(GameTestHelper h) {
        try(var f=prepare(h)) {
            h.setBlock(new BlockPos(14,1,8),Blocks.MAGMA_BLOCK); double mana=HunterMana.current(f.player);
            HunterAbilityRegistry.cast(f.player,PowerAbilities.byId(PAIR).name());
            h.assertTrue(h.getLevel().getEntitiesOfClass(PortalGraph.class,f.player.getBoundingBox().inflate(24),g -> g.ownedBy(f.player)).isEmpty()
                    && HunterMana.current(f.player)==mana && !AbilityCooldowns.isOnCooldown(f.player,"huntersgates",PAIR),"A hazardous destination creates no graph and commits no native payment");
            h.assertTrue(h.getBlockState(new BlockPos(14,1,8)).is(Blocks.MAGMA_BLOCK),"The family never repairs or permanently edits a rejected world destination");
            h.succeed();
        }
    }
}
