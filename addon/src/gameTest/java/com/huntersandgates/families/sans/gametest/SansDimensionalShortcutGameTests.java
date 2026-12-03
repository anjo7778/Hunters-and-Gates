package com.huntersandgates.families.sans.gametest;

import com.huntersandgates.families.sans.SansDimensionalRoutes;
import com.huntersandgates.families.sans.SansDimensionalShortcut;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.power.PowerAbilities;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.test.FamilyTestFixture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.api.vessel.VesselRegistry;
import net.solocraft.util.ShadowExchangeManager;

/** Native vessel/shadow inventory is fixture setup. Runestone learning, anchor creation, payment and travel are actual runtime operations. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class SansDimensionalShortcutGameTests {
    private static FamilyTestFixture prepare(GameTestHelper h){
        var fixture=FamilyTestFixture.formationArena(h,PowerMastery.MASTER);var owner=fixture.player;
        fixture.state().Level=95;fixture.state().prevLevel=95;PowerProfiles.ensureAwakening(owner);
        var feet=h.absolutePos(new BlockPos(8,2,8));h.getLevel().setBlockAndUpdate(feet.below(),Blocks.STONE.defaultBlockState());
        owner.setNoGravity(false);owner.connection.teleport(feet.getX()+.5,feet.getY(),feet.getZ()+.5,0,0);
        NativeHunterAccess.learn(owner,PowerAbilities.byId(SansDimensionalRoutes.ID).name());
        fixture.state().MP=HunterMana.maximum(owner);fixture.state().syncPlayerVariables(owner);
        return fixture;
    }
    private static Vec3 nativeRoute(GameTestHelper h,FamilyTestFixture fixture){
        var owner=fixture.player;var source=owner.position();
        h.assertTrue(VesselRegistry.assign(owner,VesselRegistry.byLegacyJobId(1).orElseThrow()),"Fixture assigns the real native Shadow Monarch vessel, never a substitute job flag");
        var stone=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("sololeveling:runestone_shadow_exchange")));
        h.assertTrue(!stone.isEmpty(),"The pinned native runestone must exist");owner.setItemInHand(InteractionHand.MAIN_HAND,stone);
        stone.getItem().use(h.getLevel(),owner,InteractionHand.MAIN_HAND);
        h.assertTrue(SansDimensionalRoutes.nativeAuthorized(owner),"Only the actual native runestone unlocks this fixture's exchange permission");
        PowerProfiles.ensureAwakening(owner);NativeHunterAccess.learn(owner,PowerAbilities.byId(SansDimensionalRoutes.ID).name());
        h.assertTrue(NativeHunterAccess.hasLearned(owner,PowerAbilities.byId(SansDimensionalRoutes.ID).name()),"The native-compatible owner has actually learned Dimensional Shortcut");
        fixture.state().ordshadowmax=1; // One already-owned ordinary shadow, supplied as inventory fixture data.
        var destination=h.absolutePos(new BlockPos(13,2,8));
        h.getLevel().setBlockAndUpdate(destination.below(),Blocks.STONE.defaultBlockState());
        for(int dx:new int[]{-4,4})for(int dz:new int[]{-4,4})h.getLevel().getChunkAt(destination.offset(dx,0,dz));
        owner.connection.teleport(destination.getX()+.5,destination.getY(),destination.getZ()+.5,0,0);
        h.assertTrue(ShadowExchangeManager.saveAnchor(h.getLevel(),owner,"knight","Native route fixture"),"Native anchor is discovered by standing at a real safe location");
        h.assertTrue(SansDimensionalRoutes.select(owner,1),"Select only the caller's actual native anchor slot");
        owner.connection.teleport(source.x,source.y,source.z,0,0);
        return Vec3.atBottomCenterOf(destination);
    }
    @GameTest(template="formation_arena",batch="sans_dimensional_permission",setupTicks=4,timeoutTicks=100)
    public static void dimensionalShortcutCannotFabricateNativeJobOrRoute(GameTestHelper h){
        try(var fixture=prepare(h)){
            var owner=fixture.player;double mana=HunterMana.current(owner);var at=owner.position();
            var job=VesselRegistry.of(owner);
            h.assertTrue(!SansDimensionalRoutes.nativeAuthorized(owner)&&!SansDimensionalRoutes.select(owner,1),"Sans ownership alone cannot create native Shadow Monarch permission or a waypoint");
            var receipts=new java.util.ArrayList<com.huntersandgates.power.NativeCastCommits.Receipt>();
            h.assertTrue(HunterAbilityRegistry.byName(PowerAbilities.byId(SansDimensionalRoutes.ID).name()).isPresent(),"The actual native registry retains the route root");
            try(var watch=com.huntersandgates.power.NativeCastCommits.observe(owner,20,()->true,receipts::add).orElseThrow()){
                HunterAbilityRegistry.cast(owner,PowerAbilities.byId(SansDimensionalRoutes.ID).name());
            }
            h.assertTrue(receipts.isEmpty(),"A route without actual native permission cannot commit a paid cast");
            h.assertTrue(HunterMana.current(owner)==mana&&!AbilityCooldowns.isOnCooldown(owner,"huntersgates",SansDimensionalRoutes.ID)
                    &&owner.position().equals(at)&&VesselRegistry.of(owner).equals(job),"Denied route preserves mana, cooldown, location and native job");
        }h.succeed();
    }
    @GameTest(template="formation_arena",batch="sans_dimensional_actual_route",setupTicks=4,timeoutTicks=400)
    public static void dimensionalShortcutPaysAndCompletesActualNativeAnchorAfterSixtyTicks(GameTestHelper h){
        var fixture=prepare(h);var owner=fixture.player;Vec3 destination=nativeRoute(h,fixture),origin=owner.position();
        double[] paid={0};
        h.startSequence().thenIdle(220).thenExecute(()->{
            paid[0]=HunterMana.current(owner);int price=(int)Math.ceil(HunterMana.maximum(owner)*.18);
            h.assertTrue(HunterAbilityRegistry.cast(owner,PowerAbilities.byId(SansDimensionalRoutes.ID).name()),"Actual paid native Dimensional Shortcut admits the discovered route");
            h.assertTrue(HunterMana.current(owner)==paid[0]-price,"One real 18-percent native entry payment: before="+paid[0]+" now="+HunterMana.current(owner)+" price="+price+" reason="+SansDimensionalRoutes.unavailableReason(owner)+" evolution="+com.huntersandgates.platform.PowerEvolution.canUse(owner,com.huntersandgates.platform.PowerCatalog.get().abilities().get(SansDimensionalRoutes.ID))+" controllers="+owner.serverLevel().getEntitiesOfClass(SansDimensionalShortcut.class,owner.getBoundingBox().inflate(8),s->s.ownedBy(owner)).size());
            h.assertTrue(AbilityCooldowns.isOnCooldown(owner,"huntersgates",SansDimensionalRoutes.ID),"The real root starts its 60-second native cooldown");
        }).thenExecuteAfter(40,()->{
            h.assertTrue(owner.position().distanceToSqr(origin)<.01&&ShadowExchangeManager.hasAnchor(owner,1),"Channel cannot teleport or consume the native anchor early");
        }).thenWaitUntil(()->{
            h.assertTrue(owner.position().distanceToSqr(destination)<.01,"Sixty native controller ticks must complete the real native exchange");
        }).thenExecute(()->{
            try{
                h.assertTrue(!ShadowExchangeManager.hasAnchor(owner,1),"The native owner consumes its one-use anchor exactly once");
                h.assertTrue(net.solocraft.util.CooldownManager.isOnCooldown(owner,"shadow_exchange"),"Native Shadow Exchange recovery is retained");
                h.assertTrue(SansDimensionalRoutes.nativeAuthorized(owner),"Travel preserves the existing compatible native job and permission");
            }finally{fixture.close();}
        }).thenSucceed();
    }
    @GameTest(template="formation_arena",batch="sans_dimensional_interruption",setupTicks=4,timeoutTicks=350)
    public static void dimensionalShortcutMovementCancelsPaidChannelWithoutConsumingAnchor(GameTestHelper h){
        var fixture=prepare(h);var owner=fixture.player;Vec3 destination=nativeRoute(h,fixture);
        h.startSequence().thenIdle(220).thenExecute(()->{
            h.assertTrue(HunterAbilityRegistry.cast(owner,PowerAbilities.byId(SansDimensionalRoutes.ID).name()),"Actual native route starts its paid channel");
            h.assertTrue(AbilityCooldowns.isOnCooldown(owner,"huntersgates",SansDimensionalRoutes.ID),"Admission must commit a real native root clock: "+SansDimensionalRoutes.unavailableReason(owner));
        }).thenExecuteAfter(5,()->owner.connection.teleport(owner.getX()+.3,owner.getY(),owner.getZ(),0,0)).thenExecuteAfter(65,()->{
            try{
                h.assertTrue(owner.position().distanceToSqr(destination)>1&&ShadowExchangeManager.hasAnchor(owner,1),"Stationary-channel interruption preserves the unconsumed native anchor");
                h.assertTrue(AbilityCooldowns.isOnCooldown(owner,"huntersgates",SansDimensionalRoutes.ID),"Interruption never rewinds the paid root cooldown");
                h.assertTrue(owner.serverLevel().getEntitiesOfClass(SansDimensionalShortcut.class,owner.getBoundingBox().inflate(8),s->s.ownedBy(owner)).isEmpty(),"Interrupted source cleans up its actual native controller");
            }finally{fixture.close();}
        }).thenSucceed();
    }
}
