package com.huntersandgates.test;

import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Read-only shared arbitration proofs; no new family content or mutation capability. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class ExternalMotionQueryGameTests {
    private static FamilyTestFixture prepare(GameTestHelper helper,String family){
        var fixture=FamilyTestFixture.formationArena(helper,PowerMastery.TRANSCENDENT);
        PowerProfiles.assignForTest(fixture.player,PowerFamily.fromId(family).orElseThrow());
        PowerProfiles.ensureAwakening(fixture.player);fixture.state().MP=HunterMana.maximum(fixture.player);return fixture;
    }
    private static void cast(FamilyTestFixture fixture,String id){HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId(id).name());}
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=70,batch="class_job_externalmotionquerygametests_4e979cc94a9a")
    public static void actualCanonicalRootAndSuppressionBlockUntilOwnerCleanup(GameTestHelper helper){
        try(var fixture=prepare(helper,"sealing")){
            var target=FamilyTestFixture.enemy(helper);
            helper.assertTrue(!PowerOperations.externalMotionBlocked(target),"An unbound live hostile has no shared motion owner");
            cast(fixture,"sealing_1");
            helper.assertTrue(PowerOperations.controlled(target,"root")&&PowerOperations.externalMotionBlocked(target),"A paid canonical Binding Sigil blocks external family forces");
            var velocity=target.getDeltaMovement();var data=target.getPersistentData().copy();
            PowerOperations.externalMotionBlocked(target);
            helper.assertTrue(target.getDeltaMovement().equals(velocity)&&target.getPersistentData().equals(data),"The query does not move, repair or replace native control state");
            PowerCombat.clear(fixture.player);
            helper.assertTrue(!PowerOperations.controlled(target,"root")&&!PowerOperations.externalMotionBlocked(target),"Normal owner cleanup releases live root and its binding modifier");
            fixture.state().MP=HunterMana.maximum(fixture.player);cast(fixture,"sealing_2");
            helper.assertTrue(PowerOperations.suppressed(target)&&PowerOperations.externalMotionBlocked(target),"A canonical live suppression blocks external motion without depending on a speed modifier");
            PowerCombat.clear(fixture.player);
            helper.assertTrue(!PowerOperations.suppressed(target)&&!PowerOperations.externalMotionBlocked(target),"Source cleanup releases suppression rather than leaving incidental immunity");target.discard();
        }helper.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=70,batch="class_job_externalmotionquerygametests_6c5703573b3a")
    public static void canonicalStasisBlocksAndCleanupRestoresItsOriginalAi(GameTestHelper helper){
        var fixture=prepare(helper,"time");var target=FamilyTestFixture.enemy(helper);target.setPos(fixture.player.position().add(0,0,3));
        ((Mob)target).setNoAi(false); // Explicit fixture baseline; spawnWithNoFreeWill disables AI.
        helper.assertTrue(target instanceof Mob&&!((Mob)target).isNoAi(),"The native target starts with normal physical AI ownership");cast(fixture,"time_1");
        helper.runAfterDelay(22,()->{try(fixture){
            helper.assertTrue(PowerOperations.controlled(target,"stasis")&&PowerOperations.externalMotionBlocked(target),"A real paid Temporal Lock pulse owns stasis before a family can move its target");
            PowerCombat.clear(fixture.player);
            helper.assertTrue(!((Mob)target).isNoAi()&&!PowerOperations.externalMotionBlocked(target),"Source cleanup restores original AI and removes every source-owned binding marker");target.discard();helper.succeed();
        }});
    }
    @GameTest(template="empty",batch="class_job_externalmotionquerygametests_2b5fdea4aa67")
    public static void naturalNoAiIsMovableButSourceOwnedResidualTagsFailClosedWithoutRepair(GameTestHelper helper){
        var target=helper.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(1,2,1));target.setNoGravity(true);target.setNoAi(true);
        helper.assertTrue(!PowerOperations.externalMotionBlocked(target),"Natural Mob.isNoAi alone is not an external-force immunity");
        target.getPersistentData().putBoolean("huntersgates_controlled_no_ai",true);var before=target.getPersistentData().copy();
        helper.assertTrue(PowerOperations.externalMotionBlocked(target)&&target.getPersistentData().equals(before)&&target.isNoAi(),"A residual source marker blocks but the query does not repair tags or AI");
        target.getPersistentData().remove("huntersgates_controlled_no_ai");target.getPersistentData().putBoolean("huntersgates_original_no_ai",false);
        helper.assertTrue(PowerOperations.externalMotionBlocked(target),"A retained source snapshot also blocks even when its saved boolean is false");
        target.getPersistentData().remove("huntersgates_original_no_ai");
        helper.assertTrue(!PowerOperations.externalMotionBlocked(target)&&target.isNoAi(),"Removing source-owned remnants leaves naturally disabled AI untouched and movable");target.discard();helper.succeed();
    }
    @GameTest(template="empty",batch="class_job_externalmotionquerygametests_a0b1f01af88e")
    public static void residualBindingModifierBlocksWithoutBeingRemovedByTheQuery(GameTestHelper helper){
        var target=helper.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(1,2,1));target.setNoGravity(true);
        var speed=target.getAttribute(Attributes.MOVEMENT_SPEED);var id=ResourceLocation.fromNamespaceAndPath("huntersgates","binding_control");
        var binding=new AttributeModifier(id,-1,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);speed.addTransientModifier(binding);
        helper.assertTrue(PowerOperations.externalMotionBlocked(target)&&speed.getModifier(id)==binding,"A source-owned residual binding modifier blocks and remains intact after the query");
        speed.removeModifier(id);helper.assertTrue(!PowerOperations.externalMotionBlocked(target),"Removing the actual binding marker releases arbitration");target.discard();helper.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=70,batch="class_job_externalmotionquerygametests_9fc20632789a")
    public static void dashAndPhaseOwnMotionButPortalAndAnchorDoNotGrantImmunity(GameTestHelper helper){
        try(var fixture=prepare(helper,"super_speed")){
            cast(fixture,"super_speed_1");helper.assertTrue(PowerOperations.activeCount(fixture.player)>0&&PowerOperations.externalMotionBlocked(fixture.player),"An active canonical dash owns its actor's motion");
            PowerCombat.clear(fixture.player);helper.assertTrue(!PowerOperations.externalMotionBlocked(fixture.player),"Dash cleanup releases shared motion ownership");
        }
        try(var fixture=prepare(helper,"intangibility")){
            cast(fixture,"intangibility_1");helper.assertTrue(fixture.player.noPhysics&&PowerOperations.externalMotionBlocked(fixture.player),"A canonical phase owns collision while active");
            PowerCombat.clear(fixture.player);helper.assertTrue(!PowerOperations.externalMotionBlocked(fixture.player),"Phase cleanup releases ownership");
        }
        try(var fixture=prepare(helper,"portals")){
            cast(fixture,"portals_1");helper.assertTrue(PowerOperations.activeCount(fixture.player)>0&&!PowerOperations.externalMotionBlocked(fixture.player),"A lingering real portal has no incidental external-force immunity");
            PowerCombat.clear(fixture.player);
        }
        try(var fixture=prepare(helper,"teleportation")){
            cast(fixture,"teleportation_2");helper.assertTrue(PowerOperations.activeCount(fixture.player)>0&&!PowerOperations.externalMotionBlocked(fixture.player),"A retained return anchor does not claim ordinary movement");
            PowerCombat.clear(fixture.player);
        }helper.succeed();
    }
    @GameTest(template="empty",batch="class_job_externalmotionquerygametests_d6fd6f38e444")
    public static void invalidOrOffThreadContextFailsClosedWithoutReadingControlMaps(GameTestHelper helper){
        helper.assertTrue(PowerOperations.externalMotionBlocked(null),"A missing entity is not a valid mutation context");
        var target=helper.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(1,2,1));target.setNoGravity(true);
        helper.assertTrue(CompletableFuture.supplyAsync(()->PowerOperations.externalMotionBlocked(target)).join(),"Off-server-thread callers fail closed before shared map access");
        target.discard();helper.assertTrue(PowerOperations.externalMotionBlocked(target),"Removed entities fail closed");helper.succeed();
    }
}
