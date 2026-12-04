package com.huntersandgates.test;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Real native survival fixtures; prior mastery is seeded and is not claimed as earned gameplay. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class SansV2GameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void sansV2SustainedRecoverySharesItsNativeCooldownAndDamageCancelsRemainingDelivery(GameTestHelper h) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var f=FormationGameTests.prepare(h,PowerMastery.MASTER);var p=f.player;
        try{
            f.state().Level=100;f.state().prevLevel=100;PowerProfiles.ensureAwakening(p);SansV2Loadouts.migrate(p);
            p.getFoodData().setFoodLevel(10);p.getFoodData().setSaturation(0);
            net.solocraft.util.CooldownManager.set(p,"mana_refresh",12000);f.state().MP=HunterMana.maximum(p);
            var command=p.createCommandSourceStack().withPermission(0).withSuppressedOutput();
            h.assertTrue(p.server.getCommands().getDispatcher().execute("huntersans restoration sustained",command)==1,"Earned sustained recovery is an owner profile");
            p.setHealth(p.getMaxHealth()*.5f);float before=p.getHealth(),budget=SansTechniqueRules.restoration(before,p.getMaxHealth());
            var a=PowerCatalog.get().abilities().get("sans_soul_restoration");double mana=HunterMana.current(p);
            HunterAbilityRegistry.cast(p,a.name());double paid=HunterMana.current(p);
            h.assertTrue(paid<mana&&p.getHealth()==before&&SansV2Restoration.active(p),"One real native payment stages a finite heal without immediate delivery");
            HunterAbilityRegistry.cast(p,PowerCatalog.get().abilities().get("sans_skeletal_reconstruction").name());
            h.assertTrue(HunterMana.current(p)==paid&&!AbilityCooldowns.isOnCooldown(p,"huntersgates","sans_skeletal_reconstruction"),"A sibling cannot bypass the shared native recovery clock");
            h.runAfterDelay(10,()->{try{h.assertTrue(p.getHealth()==before,"No early sustained delivery");}catch(RuntimeException|Error error){f.close();throw error;}});
            final float[] injured={0};
            h.runAfterDelay(30,()->{
                try{
                    h.assertTrue(p.getHealth()>before&&p.getHealth()<before+budget&&SansV2Restoration.active(p),"A measured partial delivery remains inside the single paid budget");
                    p.hurt(p.damageSources().magic(),1);injured[0]=p.getHealth();
                    h.assertTrue(!SansV2Restoration.active(p),"Actual damage interrupts the remaining recovery");
                }catch(RuntimeException|Error error){f.close();throw error;}
            });
            h.runAfterDelay(70,()->{try{
                h.assertTrue(Math.abs(p.getHealth()-injured[0])<.001&&HunterMana.current(p)==paid,"Cancelled pulses cannot heal later or refund the committed native price");h.succeed();
            }finally{PowerCombat.clear(p);f.close();}});
        }catch(RuntimeException|Error error){f.close();throw error;}
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void sansV2BoneWallCreatesOwnedDestructibleCollisionAndCleansUpItsPanel(GameTestHelper h){
        var f=FormationGameTests.prepare(h,PowerMastery.ADVANCED);var p=f.player;
        try{
            var a=PowerCatalog.get().abilities().get("sans_bone_wall");double before=HunterMana.current(p);int quote=NativeCastCommits.previewPlayerMana(p,a);
            HunterAbilityRegistry.cast(p,a.name());
            h.assertTrue(quote>0&&HunterMana.current(p)==before-quote,"Physical wall retains its actual native band payment");
            h.runAfterDelay(20,()->{
                try{
                    var panels=h.getLevel().getEntitiesOfClass(SansBonePanel.class,p.getBoundingBox().inflate(12),panel->panel.sourceAbility().equals(a.id()));
                    h.assertTrue(panels.size()==1&&panels.getFirst().solid()&&panels.getFirst().getMaxHealth()>0,"The paid wall has one real, durable physical collision surface");
                    h.assertTrue(!h.getLevel().noCollision(p,panels.getFirst().getBoundingBox().deflate(.01)),"The formed wall blocks actual entity collision");
                    PowerCombat.clear(p);h.assertTrue(panels.getFirst().isRemoved(),"Ordinary owner cleanup removes the panel exactly once");h.succeed();
                }finally{PowerCombat.clear(p);f.close();}
            });
        }catch(RuntimeException|Error error){f.close();throw error;}
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=120)
    public static void sansV2LastCorridorPaysItsNativeEntryAndWarnedPulseThenStopsOnUnfundedUpkeep(GameTestHelper h){
        var f=FormationGameTests.prepare(h,PowerMastery.TRANSCENDENT);var p=f.player;
        var target=FormationGameTests.enemy(h);
        try{
            f.state().Level=100;f.state().prevLevel=100;
            com.huntersandgates.families.sans.gametest.SansQualificationFixture.newTranscendent(p);
            f.state().MP=HunterMana.maximum(p);var a=PowerCatalog.get().abilities().get("sans_last_corridor");
            double before=HunterMana.current(p);float health=target.getHealth();int quote=NativeCastCommits.previewPlayerMana(p,a);
            HunterAbilityRegistry.cast(p,a.name());
            h.assertTrue(quote>0&&HunterMana.current(p)==before-quote,"Actual paid native Last Corridor entry after disclosed seeded earlier qualification");
            h.runAtTickTime(45,()->{
                try{
                    var sources=h.getLevel().getEntitiesOfClass(SansSpatialFieldController.class,p.getBoundingBox().inflate(24),s->s.ownedBy(p)&&s.mode()==SansSpatialFieldController.Mode.LAST_CORRIDOR);
                    h.assertTrue(sources.size()==1&&sources.getFirst().fundedActive()&&sources.getFirst().active(),"One maintained actual paid territory");
                    h.assertTrue(target.getHealth()<health&&!sources.getFirst().visualNodes().isEmpty(),"Warned real collision lanes cause measured damage and publish bone/skull geometry");
                    h.assertTrue(HunterMana.current(p)<before-quote,"Real active-second upkeep follows entry payment");
                    f.state().MP=0;
                }catch(Throwable error){target.discard();f.close();throw error;}
            });
            h.runAtTickTime(85,()->{
                try{
                    h.assertTrue(h.getLevel().getEntitiesOfClass(SansSpatialFieldController.class,p.getBoundingBox().inflate(24),s->s.ownedBy(p)).isEmpty(),"Unfunded upkeep retires the territory and its source-owned visual nodes");
                    h.assertTrue(h.getLevel().getEntitiesOfClass(ColossusBody.class,p.getBoundingBox().inflate(32)).isEmpty(),"Territory never creates a creature");
                    h.succeed();
                }finally{target.discard();PowerCombat.clear(p);f.close();}
            });
        }catch(Throwable error){target.discard();f.close();throw error;}
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void sansV2QuantityUsesOnePaidNativeFormationAndFutureChangesCannotResizeItsQuote(GameTestHelper h){
        try(var f=FormationGameTests.prepare(h,PowerMastery.ADVANCED)){
            var p=f.player;SansV2Loadouts.migrate(p);double before=HunterMana.current(p);
            h.assertTrue(SansBlasterProfiles.quantity(p,3),"Three nodes select an actually learned four-node parent capacity");
            String id=SansV2Loadouts.selected(p,SansV2Powers.GASTER_BLASTER_MANIPULATION);var a=PowerCatalog.get().abilities().get(id);
            int quote=NativeCastCommits.previewPlayerMana(p,a);AbilityCooldowns.clear(p,"huntersgates",id);
            HunterAbilityRegistry.cast(p,a.name());
            var sources=h.getLevel().getEntitiesOfClass(com.huntersandgates.entity.PowerFormationEntity.class,p.getBoundingBox().inflate(24),s->s.ownedBy(p));
            h.assertTrue(sources.size()==1&&sources.getFirst().nodeCount()==3&&HunterMana.current(p)==before-quote,"Exactly one native payment admits exactly three logical nodes");
            h.assertTrue(SansBlasterProfiles.quantity(p,1)&&sources.getFirst().nodeCount()==3,"Future quantity intent cannot mutate an admitted quote");
            h.assertTrue(!SansBlasterProfiles.quantity(p,24),"An Advanced owner cannot buy an unearned Master wall by selecting a quantity");
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void sansV2LegacyMigrationRetiresSlotsAndNativeCastsWithoutChangingOwnedResources(GameTestHelper h){
        try(var f=FormationGameTests.prepare(h,PowerMastery.TRANSCENDENT)){
            var p=f.player;f.state().Level=100;f.state().prevLevel=100;
            var inventory=p.getInventory();inventory.setItem(7,new ItemStack(Items.DIAMOND,3));
            var beforeInventory=inventory.getItem(7).copy();var progression=p.getData(PowerProfiles.PROGRESSION).copy();
            double mana=HunterMana.current(p);var job=JudgmentNativeAccess.view(p);
            int slot=1;
            for(String id:java.util.List.of("sans_gaster_colossus","sans_soul_drain","sans_causality_lock")){
                var a=PowerCatalog.get().abilities().get(id);NativeHunterAccess.learn(p,a.name());
                h.assertTrue(NativeHunterAccess.equip(p,a.name(),slot++),"Legacy native equipped save fixture");
                AbilityCooldowns.set(p,"huntersgates",id,77);
            }
            h.assertTrue(SansV2Loadouts.migrate(p)&&SansV2Loadouts.migrate(p),"Migration and replay succeed exactly once");
            for(int i=1;i<=3;i++)h.assertTrue(NativeHunterAccess.equipped(p,i).isEmpty(),"Retired native slot cleared");
            for(String id:java.util.List.of("sans_gaster_colossus","sans_soul_drain","sans_causality_lock")){
                var a=PowerCatalog.get().abilities().get(id);AbilityCooldowns.clear(p,"huntersgates",id);
                HunterAbilityRegistry.cast(p,a.name());
                h.assertTrue(NativeHunterAccess.hasLearned(p,a.name())&&!PowerEvolution.canUse(p,a),"Legacy ID remains readable and inert");
                h.assertTrue(!AbilityCooldowns.isOnCooldown(p,"huntersgates",id),"Rejected native legacy cast creates no new cooldown");
            }
            h.assertTrue(HunterMana.current(p)==mana&&PowerCombat.activeConstructs(p)==0,"No recurring summon, refund, or cast debit");
            h.assertTrue(ItemStack.matches(beforeInventory,inventory.getItem(7))&&progression.equals(p.getData(PowerProfiles.PROGRESSION))
                    &&job.equals(JudgmentNativeAccess.view(p)),"Inventory, legitimate family evidence and native job are preserved");
            var snapshot=SansMenuNetwork.snapshot(p,false);
            h.assertTrue(snapshot.abilities().size()==67&&snapshot.abilities().stream().noneMatch(a->SansV2Powers.retired(a.id())),"Only retained V2 techniques enter the menu packet");
            var next=p.getData(SansV2Loadouts.DATA).copy();next.putInt("version",3);p.setData(SansV2Loadouts.DATA,next);
            h.assertTrue(!SansV2Loadouts.migrate(p)&&p.getData(SansV2Loadouts.DATA).equals(next),"Unknown future migration version is preserved");
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void sansV2SelectionsCannotUnlockAuthorityProfilesOrSpendNativeResources(GameTestHelper h){
        try(var f=FormationGameTests.prepare(h,PowerMastery.ADVANCED)){
            var p=f.player;SansV2Loadouts.migrate(p);double mana=HunterMana.current(p);
            h.assertTrue(!SansV2Loadouts.select(p,SansV2Powers.SHORTCUT,"sans_infinite_corridor"),"Owning ordinary Shortcut never unlocks Authority passages");
            h.assertTrue(!SansV2Loadouts.select(p,SansV2Powers.FINAL_JUDGMENT,"sans_final_judgment"),"Menu preference cannot manufacture a finisher entitlement");
            h.assertTrue(!SansV2Evolution.start(p)&&!SansV2Evolution.claim(p),"Native level/mastery alone cannot grant post-God tiers");
            h.assertTrue(SansV2Loadouts.select(p,SansV2Powers.BONE_MANIPULATION,"bone_barrage"),"Owned awakening technique remains selectable");
            h.assertTrue(SansV2Loadouts.preset(p,1,true)&&SansV2Loadouts.preset(p,1,false),"Saved preset round-trip preserves valid choices");
            h.assertTrue(HunterMana.current(p)==mana&&!AbilityCooldowns.isOnCooldown(p,"huntersgates","bone_barrage"),"Configuring techniques and presets is not a cast/payment");
        }h.succeed();
    }
}
