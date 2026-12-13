package com.huntersandgates.test;

import com.huntersandgates.families.sans.ranged.RangedCapacityLedger;
import com.huntersandgates.families.sans.ranged.RangedManaPlanner;
import com.huntersandgates.families.sans.ranged.RangedNativeRecovery;
import com.huntersandgates.families.sans.ranged.RangedPreferences;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.progression.UncappedProgressionRules;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.HunterMana;
import net.solocraft.api.hunter.HunterClassRegistry;
import net.solocraft.procedures.ManaRegenProcedure;

/** Prepared controlled native observer components, not executed/earned ranged
 * casts or trial acceptance. Uses actual PlayerList login and native procedure. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class RangedRecoveryObservationGameTests {
    private static TestHunters owner(GameTestHelper h){
        var f=TestHunters.unawakened(h);f.observeNativePresences();
        f.player.setGameMode(GameType.SURVIVAL);
        GameType.SURVIVAL.updatePlayerAbilities(f.player.getAbilities());f.player.onUpdateAbilities();
        h.assertTrue(HunterClassRegistry.assign(f.player,HunterClassRegistry.FIGHTER),"Actual native awakening fixture");
        f.qualifyJobIdentity(h,"judgment");f.player.setNoGravity(true);
        h.assertTrue(f.player.server.getPlayerList().getPlayer(f.player.getUUID())==f.player,
                "The real native player owner resolves this exact physical fixture");
        f.state().Intelligence=100;return f;
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100,batch="alpha2_ranged_onlytherealnativecallbackcanpublishrangedrecoveryobservations")
    public static void onlyTheRealNativeCallbackCanPublishRangedRecoveryObservations(GameTestHelper h){
        var f=owner(h);
        // The isolated native fixture does not tick SLR's ordinary player-stat
        // updater. Its capability Mana defaults to0, and the pinned procedure
        // compares MP against that field directly (not HunterMana.maximum).
        // Give this controlled fixture a finite native ceiling so a genuine
        // recovery window is exercised without filling it on the first tick.
        f.state().Mana=10_000;f.state().MP=0;
        try{
            h.assertTrue(RangedNativeRecovery.begin(f.player)==null,"An addon caller cannot create a fake natural-regeneration scope");
            for(int tick=1;tick<=21;tick++)h.runAfterDelay(tick,()->ManaRegenProcedure.execute(f.player));
            h.runAfterDelay(22,()->{
                try(f){
                    var sampled=RangedNativeRecovery.snapshot(f.player).orElseThrow();
                    h.assertTrue(sampled.completeRecoveryWindow()&&sampled.baseRecoveredLastSecond()>0,
                            "The actual native callback must supply recovery: complete="+sampled.completeRecoveryWindow()
                                    +", base="+sampled.baseRecoveredLastSecond()+", bank="+sampled.nativeMana()+", capability ceiling="+f.state().Mana);
                    h.assertTrue(sampled.observedManaChangeLastSecond().isPresent()
                                    &&sampled.observedManaChangeLastSecond().getAsDouble()>0,
                            "Actual native MP change is measured separately from natural recovery");
                    h.assertTrue(sampled.current(f.player),"The genuine current native body, bank and callback revision still match");
                }
                h.succeed();
            });
        }catch(RuntimeException|Error failure){f.close();throw failure;}
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="alpha2_ranged_recoverywarmupkeepsnativecashavailableandactualpaymentstalesoldquotes")
    public static void recoveryWarmupKeepsNativeCashAvailableAndActualPaymentStalesOldQuotes(GameTestHelper h){
        try(var f=owner(h)){
            f.state().MP=100;var sampled=RangedNativeRecovery.snapshot(f.player).orElseThrow();
            h.assertTrue(sampled.nativeMana()==100&&!sampled.completeRecoveryWindow()
                            &&sampled.baseRecoveredLastSecond()==0&&sampled.stageRecoveredLastSecond()==0,
                    "Warmup exposes the real native bank and never assumes prospective recovery");
            h.assertTrue(HunterMana.spend(f.player,20)&&f.state().MP==80&&!sampled.current(f.player),
                    "An actual native debit invalidates the old observation without refund or replacement mana");
            var original=RangedPreferences.DEFAULT;var old=original.gaster();
            var manual=new RangedPreferences(original.revision(),new RangedPreferences.Gaster(old.formation(),old.firing(),
                    RangedPreferences.BlasterType.STANDARD,1,1,old.targeting(),old.persistence()),original.bones(),original.gravity(),
                    original.utility(),original.authority(),original.spending(),original.reserveMana(),original.automaticDodge());
            var capacity=new RangedCapacityLedger(f.player.getUUID(),PowerCombat.castSession(f.player));
            var quote=RangedManaPlanner.blasters(f.player,manual,capacity,new RangedCapacityLedger.Limits(1,4),1,0,1,10,
                    List.of(),null,UncappedProgressionRules.Band.NOMINAL);
            h.assertTrue(quote.quote().isPresent()&&quote.quote().orElseThrow().current(f.player,manual)&&f.state().MP==80,
                    "A representable manual output may prepare immediately using actual cash; preparation itself spends nothing");
        }
        h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100,batch="alpha2_ranged_automaticgasterrepricesonlyitsownsmallerbatchthroughactualnativegeometry")
    public static void automaticGasterRepricesOnlyItsOwnSmallerBatchThroughActualNativeGeometry(GameTestHelper h){
        for(var pos:net.minecraft.core.BlockPos.betweenClosed(new net.minecraft.core.BlockPos(2,2,2),new net.minecraft.core.BlockPos(26,12,26)))h.setBlock(pos,net.minecraft.world.level.block.Blocks.AIR);
        try(var f=owner(h)){
            f.state().Mana=10_000;f.state().MP=10_000;
            f.player.setPos(h.absoluteVec(new net.minecraft.world.phys.Vec3(9,2,10.5)));f.player.setYRot(0);f.player.setXRot(0);
            for(int x:new int[]{7,10})for(int y=2;y<=5;y++)for(int z=11;z<=14;z++)h.setBlock(new net.minecraft.core.BlockPos(x,y,z),net.minecraft.world.level.block.Blocks.STONE);
            var target=h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.HUSK,new net.minecraft.core.BlockPos(8,2,20));
            try{
                target.setPos(h.absoluteVec(new net.minecraft.world.phys.Vec3(9,2,20.5)));
                target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);target.setHealth(1000);
                var observed=com.huntersandgates.families.sans.ranged.RangedCombatObservation.capture(f.player,32,target.getUUID(),body->body==target).orElseThrow();
                var base=RangedPreferences.DEFAULT;
                var manual=new RangedPreferences(base.revision(),new RangedPreferences.Gaster(RangedPreferences.Formation.WALL,RangedPreferences.Firing.AUTO,
                        RangedPreferences.BlasterType.STANDARD,4,1,RangedPreferences.Targeting.FOCUS,RangedPreferences.Persistence.FOLLOW),base.bones(),base.gravity(),base.utility(),base.authority(),base.spending(),base.reserveMana(),base.automaticDodge());
                var capacity=new RangedCapacityLedger(f.player.getUUID(),PowerCombat.castSession(f.player));var occupied=capacity.occupied();double mana=HunterMana.current(f.player);
                int sources=com.huntersandgates.platform.extensions.FamilyConstructs.count(f.player);
                var blocked=com.huntersandgates.families.sans.ranged.RangedGasterPlanning.prepare(f.player,manual,observed,capacity,
                        com.huntersandgates.families.sans.ranged.RangedDevelopmentLimits.MASTER,false,List.of(),java.util.Map.of(),null,10,32);
                h.assertTrue(blocked.plan().isEmpty()&&blocked.denial()==com.huntersandgates.families.sans.ranged.RangedGasterPlanning.Denial.GEOMETRY,
                        "Manual four Standard nodes must refuse real stone, never silently shrink: "+blocked.denial()+"/"+blocked.resourceReason()+"/"+blocked.geometryReason());
                var g=manual.gaster();
                var automatic=new RangedPreferences(manual.revision(),new RangedPreferences.Gaster(g.formation(),g.firing(),g.type(),0,g.outputFraction(),g.targeting(),g.persistence()),
                        manual.bones(),manual.gravity(),manual.utility(),manual.authority(),manual.spending(),manual.reserveMana(),manual.automaticDodge());
                var selected=com.huntersandgates.families.sans.ranged.RangedGasterPlanning.prepare(f.player,automatic,observed,capacity,
                        com.huntersandgates.families.sans.ranged.RangedDevelopmentLimits.MASTER,false,List.of(),java.util.Map.of(),null,10,32);
                h.assertTrue(selected.plan().isPresent(),"Auto must rebuild and reprice a real smaller clear native batch: "+selected.denial()+"/"+selected.resourceReason()+"/"+selected.geometryReason());
                var plan=selected.plan().orElseThrow();
                h.assertTrue(plan.geometry().nodes().size()==2&&plan.geometry().weightedPoints()==2&&plan.geometry().actualFormation()==RangedPreferences.Formation.WALL
                                &&plan.geometry().nodes().stream().allMatch(node->node.kind()==com.huntersandgates.families.sans.ranged.RangedBlasterGeometryPlan.Kind.STANDARD)
                                &&plan.resource().numerical().nativeManaCost()>0&&plan.resource().numerical().outputRawIntelligence()==net.solocraft.util.TemporaryStatBonusManager.effectiveIntelligence(f.player),
                        "Actual reduced quote preserves explicit formation/type/full output and prices exactly its two real nodes");
                h.assertTrue(plan.current(f.player,automatic)&&HunterMana.current(f.player)==mana&&capacity.occupied().equals(occupied)
                                &&com.huntersandgates.platform.extensions.FamilyConstructs.count(f.player)==sources,
                        "Native read-only planning cannot debit/refill, reserve capacity, spawn a source or grant an earned stage");
            }finally{target.discard();}
        }
        h.succeed();
    }
}
