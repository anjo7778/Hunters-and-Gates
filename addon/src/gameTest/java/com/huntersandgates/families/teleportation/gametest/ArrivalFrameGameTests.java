package com.huntersandgates.families.teleportation.gametest;

import com.huntersandgates.families.teleportation.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.test.FamilyTestFixture;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class ArrivalFrameGameTests {
    private static final String PARENT="teleportation_perfect_arrival",ACTION="teleportation_linked_blink";
    private static FamilyTestFixture prepare(GameTestHelper h) {
        var f=FamilyTestFixture.formationArena(h,PowerMastery.TRANSCENDENT); PowerProfiles.assignForTest(f.player,PowerFamily.fromId("teleportation").orElseThrow());
        var portfolio=PowerProgression.get(f.player).orElseThrow(); var old=portfolio.families().get("teleportation");
        var next=portfolio.progress("teleportation",old.preserveLegacy(PowerMastery.TRANSCENDENT,old.legacyAbilities()));
        if(!next.equals(portfolio)) h.assertTrue(PowerProgression.updatePlayer(f.player,portfolio.revision(),next),"Independent fixture mastery is explicit");
        PowerProfiles.ensureAwakening(f.player); f.state().MP=HunterMana.maximum(f.player); net.solocraft.util.CooldownManager.set(f.player,"mana_refresh",12000);
        for(int x=4;x<=25;x++) for(int z=4;z<=13;z++) {
            h.setBlock(new BlockPos(x,1,z),Blocks.STONE); for(int y=2;y<=5;y++) h.setBlock(new BlockPos(x,y,z),Blocks.AIR);
        }
        f.player.setYRot(-90); f.player.setYHeadRot(-90); f.player.setXRot(0); return f;
    }
    private static ArrivalFrames declare(GameTestHelper h,FamilyTestFixture f) {
        double mana=HunterMana.current(f.player); HunterAbilityRegistry.cast(f.player,PowerAbilities.byId(PARENT).name());
        var books=TeleportationModule.books(f.player); h.assertTrue(books.size()==1&&books.getFirst().frames().size()==3&&HunterMana.current(f.player)<mana&&AbilityCooldowns.isOnCooldown(f.player,"huntersgates",PARENT),"One actual native cast pays for three bounded arrival poses"); return books.getFirst();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=350)
    public static void threeOriginalPosesPermitThreeActualPaidArrivalsWithoutReplayOrResourceReset(GameTestHelper h) {
        var f=prepare(h); var book=declare(h,f); var id=book.getUUID(); var origin=f.player.position();
        h.runAfterDelay(25,()->step(h,f,book,id,origin,1));
    }
    private static void step(GameTestHelper h,FamilyTestFixture f,ArrivalFrames book,java.util.UUID id,net.minecraft.world.phys.Vec3 origin,int count) {
        double mana=HunterMana.current(f.player); var start=f.player.position(); HunterAbilityRegistry.cast(f.player,PowerAbilities.byId(ACTION).name());
        h.assertTrue(book.getUUID().equals(id)&&book.arrivals()==count&&HunterMana.current(f.player)<mana&&f.player.position().distanceToSqr(start)>=4
                &&AbilityCooldowns.isOnCooldown(f.player,"huntersgates",ACTION),"Each actual native input pays once, preserves the original allocation and reaches a distinct original pose: "+count);
        if(count<3) { h.runAfterDelay(90,()->step(h,f,book,id,origin,count+1)); return; }
        h.assertTrue(f.player.position().distanceToSqr(origin)<.001&&book.frames().stream().allMatch(p->p.state()==1),"The finite circuit finishes at the original supported pose with three confirmed native outcomes");
        h.runAfterDelay(90,()-> { try(f) {
            double settled=HunterMana.current(f.player); HunterAbilityRegistry.cast(f.player,PowerAbilities.byId(ACTION).name());
            h.assertTrue(HunterMana.current(f.player)==settled&&!AbilityCooldowns.isOnCooldown(f.player,"huntersgates",ACTION)&&book.arrivals()==3,"Real cooldown expiry cannot reopen a consumed arrival or fabricate another payment");
            PowerCombat.clear(f.player); h.succeed();
        }});
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=70)
    public static void aNewHeadObstructionInvalidatesItsPoseAndDoesNotRerouteToAnotherClearPose(GameTestHelper h) {
        var f=prepare(h); var book=declare(h,f); var start=f.player.position();
        h.setBlock(new BlockPos(14,3,8),Blocks.STONE);
        h.runAfterDelay(30,()-> { try(f) {
            double mana=HunterMana.current(f.player); HunterAbilityRegistry.cast(f.player,PowerAbilities.byId(ACTION).name());
            h.assertTrue(book.frames().get(1).state()==2&&book.frames().get(2).state()==0&&book.arrivals()==0&&f.player.position().distanceToSqr(start)<.001
                    &&HunterMana.current(f.player)==mana&&!AbilityCooldowns.isOnCooldown(f.player,"huntersgates",ACTION),"A freshly invalid full-body arrival denies the dependent action without silently selecting another clear frame");
            h.assertTrue(h.getBlockState(new BlockPos(14,3,8)).is(Blocks.STONE),"Arrival validation never repairs or removes changed world geometry");
            PowerCombat.clear(f.player); h.succeed();
        }});
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=70)
    public static void sourceCancellationRetiresEveryUnsavedPoseAndDeniesLaterNativeArrival(GameTestHelper h) {
        var f=prepare(h); var book=declare(h,f); double paid=HunterMana.current(f.player); var start=f.player.position();
        h.assertTrue(!book.getType().canSerialize(),"Stored poses cannot persist a private teleport bank in a saved world"); PowerCombat.clear(f.player);
        h.runAfterDelay(30,()-> { try(f) {
            HunterAbilityRegistry.cast(f.player,PowerAbilities.byId(ACTION).name());
            h.assertTrue(book.isRemoved()&&book.arrivals()==0&&f.player.position().distanceToSqr(start)<.001&&HunterMana.current(f.player)==paid
                    &&!AbilityCooldowns.isOnCooldown(f.player,"huntersgates",ACTION),"Canceled canonical preparation leaves no usable pose, relocation, replay or refund"); h.succeed();
        }});
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=55)
    public static void missingPreparationCannotAuthorizeNativePaymentOrTransport(GameTestHelper h) {
        try(var f=prepare(h)) {
            double mana=HunterMana.current(f.player); var start=f.player.position(); HunterAbilityRegistry.cast(f.player,PowerAbilities.byId(ACTION).name());
            h.assertTrue(TeleportationModule.books(f.player).isEmpty()&&HunterMana.current(f.player)==mana&&f.player.position().equals(start)
                    &&!AbilityCooldowns.isOnCooldown(f.player,"huntersgates",ACTION),"An arrival requires an actual canonical paid preparation"); h.succeed();
        }
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=70)
    public static void aNewProtectedBodyInvalidatesItsArrivalWithoutDisplacingEitherActor(GameTestHelper h) {
        var f=prepare(h); var book=declare(h,f); var start=f.player.position();
        var bystander=h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.VILLAGER,new BlockPos(14,2,8)); bystander.setNoAi(true); bystander.setNoGravity(true); var occupied=bystander.position();
        h.runAfterDelay(30,()-> { try(f) {
            double mana=HunterMana.current(f.player); HunterAbilityRegistry.cast(f.player,PowerAbilities.byId(ACTION).name());
            h.assertTrue(book.frames().get(1).state()==2&&book.arrivals()==0&&f.player.position().distanceToSqr(start)<.001&&bystander.position().distanceToSqr(occupied)<.001
                    &&HunterMana.current(f.player)==mana&&!AbilityCooldowns.isOnCooldown(f.player,"huntersgates",ACTION),"A newly occupied native body volume denies the arrival without moving the bystander, paying or substituting another pose");
            bystander.discard(); PowerCombat.clear(f.player); h.succeed();
        }});
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=55)
    public static void oneHazardousPoseDeniesTheWholeAllocationAndPreservesWorldGeometry(GameTestHelper h) {
        try(var f=prepare(h)) {
            h.setBlock(new BlockPos(14,1,8),Blocks.MAGMA_BLOCK); double mana=HunterMana.current(f.player);
            HunterAbilityRegistry.cast(f.player,PowerAbilities.byId(PARENT).name());
            h.assertTrue(TeleportationModule.books(f.player).isEmpty()&&HunterMana.current(f.player)==mana&&!AbilityCooldowns.isOnCooldown(f.player,"huntersgates",PARENT)
                    &&h.getBlockState(new BlockPos(14,1,8)).is(Blocks.MAGMA_BLOCK),"Partial geometry cannot leak a usable book, charge a failed preparation or repair its rejected world destination"); h.succeed();
        }
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=85)
    public static void linkedBlinkReturnsToASingleSafeAnchorThroughTheSamePaidNativeAction(GameTestHelper h) {
        var f=prepare(h);var origin=f.player.position();double initial=HunterMana.current(f.player);
        HunterAbilityRegistry.cast(f.player,PowerAbilities.byId("teleportation_safe_anchor").name());var books=TeleportationModule.books(f.player);
        h.assertTrue(books.size()==1&&books.getFirst().frames().size()==1&&HunterMana.current(f.player)<initial,"The actual native anchor preparation pays for one original supported return pose");var book=books.getFirst();
        h.runAfterDelay(12,()->{
            f.player.move(net.minecraft.world.entity.MoverType.SELF,new net.minecraft.world.phys.Vec3(6,0,0));
            h.assertTrue(f.player.position().distanceToSqr(origin)>=35.9,"Ordinary clipped native fixture walking leaves the original anchor before any ability return");
        });
        h.runAfterDelay(30,()->{try(f){
            double before=HunterMana.current(f.player);HunterAbilityRegistry.cast(f.player,PowerAbilities.byId(ACTION).name());
            h.assertTrue(f.player.position().distanceToSqr(origin)<.001&&book.arrivals()==1&&HunterMana.current(f.player)<before
                    &&AbilityCooldowns.isOnCooldown(f.player,"huntersgates",ACTION),"Linked Blink itself performs and pays for the actual single-anchor return without resource reset or a duplicate selector");
            PowerCombat.clear(f.player);h.succeed();
        }});
    }
}
