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
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=50)
    public static void sansV2NativeRefinementAtLevel100KeepsOnePositivePaidCast(GameTestHelper h){refinement(h,100);}
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=50)
    public static void sansV2NativeRefinementAtLevel1000KeepsOnePositivePaidCast(GameTestHelper h){refinement(h,1000);}
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=50)
    public static void sansV2NativeRefinementAtLevel10000KeepsOnePositivePaidCast(GameTestHelper h){refinement(h,10000);}
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=50)
    public static void sansV2NativeRefinementAtLevel1000000KeepsOnePositivePaidCast(GameTestHelper h){refinement(h,1000000);}
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=50)
    public static void sansV2NativeRefinementAboveLongRangeKeepsOnePositivePaidCast(GameTestHelper h){refinement(h,1e100);}
    private static void refinement(GameTestHelper h,double level){
        try(var f=FormationGameTests.prepare(h,PowerMastery.MASTER)){
            var p=f.player;f.state().Level=f.state().prevLevel=level;PowerProfiles.ensureAwakening(p);SansV2Loadouts.migrate(p);
            double r=SansV2Evolution.refinement(p);var a=PowerCatalog.get().abilities().get("sans_blaster_wall");
            var quote=SansBlasterProfiles.snapshot(p,a);double range=quote.maximumRange(p);int charge=quote.chargeTicks(0,a.steps().getFirst().integer("charge_ticks",20));
            h.assertTrue(NativeHunterAccess.refinementLevel(p)==level&&Double.isFinite(r)&&r>=0&&quote.eligible(p),"Full finite native levels survive beyond integer and long readers without granting mastery or God");
            h.assertTrue(range>=a.steps().getFirst().number("range",24)&&range<=1024&&charge>=4&&charge<=a.steps().getFirst().integer("charge_ticks",20),"Real quote captures bounded range and manifestation refinement");
            f.state().MP=HunterMana.maximum(p);double before=HunterMana.current(p);int price=NativeCastCommits.previewPlayerMana(p,a);
            HunterAbilityRegistry.cast(p,a.name());
            var sources=h.getLevel().getEntitiesOfClass(com.huntersandgates.entity.PowerFormationEntity.class,p.getBoundingBox().inflate(32),s->s.ownedBy(p));
            h.assertTrue(price>0&&HunterMana.current(p)==before-price&&sources.size()==1&&sources.getFirst().renderAdmitted(),"Exactly one real positive native payment admits the high-level cast");
            int remaining=AbilityCooldowns.remainingTicks(p,"huntersgates",a.id());
            h.assertTrue(remaining>=1&&remaining<=a.cooldown()&&!SansQualification.trueAuthority(p)&&!SansQualification.godQualified(p),"Recovery remains positive and level cannot grant Authority, God or divine tiers");
            f.state().Level=f.state().prevLevel=100;
            h.assertTrue(quote.maximumRange(p)==range&&quote.chargeTicks(0,a.steps().getFirst().integer("charge_ticks",20))==charge,"Admitted geometry and timing remain captured when native level changes");
            h.assertTrue(!SansV2Evolution.start(p)&&!SansV2Evolution.claim(p),"Large levels never bypass fresh post-God progression");
            PowerCombat.clear(p);h.assertTrue(sources.getFirst().isRemoved()&&HunterMana.current(p)==before-price,"Cleanup never refunds or duplicates the paid admission");
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=240)
    public static void sansV2RapidTwentyFourNodeFormationCannotCopyItsOriginalPerVictimPackage(GameTestHelper h){
        var f=FormationGameTests.prepare(h,PowerMastery.TRANSCENDENT);var p=f.player;var target=FormationGameTests.enemy(h);
        try{
            f.state().Level=f.state().prevLevel=100;PowerProfiles.ensureAwakening(p);SansV2Loadouts.migrate(p);net.solocraft.util.CooldownManager.set(p,"mana_refresh",12000);f.state().MP=HunterMana.maximum(p);
            h.assertTrue(SansV2BlasterMatrix.formation(p,"wall")&&SansV2BlasterMatrix.firing(p,"rapid_fire")&&SansV2BlasterMatrix.targeting(p,"tracking")&&SansBlasterProfiles.quantity(p,24),"The large earned combination is configured through real owner controls");
            var a=PowerCatalog.get().abilities().get(SansV2Loadouts.selected(p,SansV2Powers.GASTER_BLASTER_MANIPULATION));var quote=SansBlasterProfiles.snapshot(p,a);
            double mana=HunterMana.current(p);int price=NativeCastCommits.previewPlayerMana(p,a);float health=target.getHealth();
            double budget=quote.matrixDamageBudget(PowerEngine.damage(p,a.steps().getFirst().number("damage",0)),a.steps().getFirst().integer("duration_ticks",20));
            HunterAbilityRegistry.cast(p,a.name());var sources=h.getLevel().getEntitiesOfClass(com.huntersandgates.entity.PowerFormationEntity.class,p.getBoundingBox().inflate(32),s->s.ownedBy(p));
            h.assertTrue(sources.size()==1&&sources.getFirst().nodeCount()==24&&HunterMana.current(p)==mana-price,"One actual native payment owns all24skulls");
            int finish=quote.chargeTicks(0,a.steps().getFirst().integer("charge_ticks",30))+23*4+a.steps().getFirst().integer("duration_ticks",20)+4;
            h.runAfterDelay(finish,()->{try{
                double actual=health-target.getHealth();h.assertTrue(actual>0&&actual<=budget+.05,"The complete staggered24-node sequence stays inside its original aggregate per-victim package: "+actual+" / "+budget);
                h.assertTrue(sources.getFirst().isRemoved()&&HunterMana.current(p)==mana-price,"The finite paid sequence retires without refunds or free persistent shots");h.succeed();
            }finally{target.discard();PowerCombat.clear(p);f.close();}});
        }catch(RuntimeException|Error error){target.discard();PowerCombat.clear(p);f.close();throw error;}
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void sansV2ParallelSoulPresetPaysItsOwnAdmissionAndMovesThreeResistedTargets(GameTestHelper h) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var f=FormationGameTests.prepare(h,PowerMastery.TRANSCENDENT);var p=f.player;var targets=new java.util.ArrayList<net.minecraft.world.entity.LivingEntity>();
        try{
            f.state().Level=f.state().prevLevel=100;com.huntersandgates.families.sans.gametest.SansQualificationFixture.newTranscendent(p);PowerProfiles.ensureAwakening(p);SansV2Loadouts.migrate(p);
            net.solocraft.util.CooldownManager.set(p,"mana_refresh",12000);f.state().MP=HunterMana.maximum(p);
            for(int i=0;i<3;i++){var target=FormationGameTests.enemy(h);target.setPos(target.position().add((i-1)*1.6,0,0));target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0);targets.add(target);}
            var command=p.createCommandSourceStack().withPermission(0).withSuppressedOutput();
            h.assertTrue(p.server.getCommands().getDispatcher().execute("huntersans soul targets 3",command)==1&&SansV2Loadouts.preset(p,4,true)
                    &&p.server.getCommands().getDispatcher().execute("huntersans soul targets 1",command)==1&&SansV2Loadouts.preset(p,4,false)
                    &&SansV2Loadouts.soulTargets(p)==3,"Qualified native presets capture and restore the independently earned multi-target setting");
            var a=PowerCatalog.get().abilities().get("sans_soul_marionette");double balance=HunterMana.current(p);int price=NativeCastCommits.previewPlayerMana(p,a);
            HunterAbilityRegistry.cast(p,a.name());h.assertTrue(HunterMana.current(p)==balance-price,"One actual native entry funds the original soul root");
            h.runAfterDelay(5,()->{try{
                int parallel=(int)Math.ceil(HunterMana.maximum(p)*.03);
                h.assertTrue(HunterMana.current(p)==balance-price-parallel,"Parallel control pays its own additional native admission rather than copying the root payment");
                var sources=h.getLevel().getEntitiesOfClass(SansSoulController.class,p.getBoundingBox().inflate(32),s->s.ownedBy(p));
                h.assertTrue(sources.size()==1&&sources.getFirst().fundedActive(),"One actual maintained soul controller owns the captured group");
                var before=targets.stream().map(net.minecraft.world.entity.Entity::position).toList();
                h.assertTrue(sources.getFirst().impulse(p,SansSoulController.Impulse.PULL),"Manual directional impulse uses the paid native source");
                double moved=0;for(int i=0;i<3;i++){double distance=before.get(i).distanceTo(targets.get(i).position());h.assertTrue(distance>.1&&distance<=3.001,"Each real hostile moves within its separately resisted collision bound");moved+=distance;}
                h.assertTrue(moved<=12.001&&!sources.getFirst().impulse(p,SansSoulController.Impulse.PULL),"All targets share one finite displacement budget and immediate replay cannot bypass the response window");
                h.assertTrue(sources.getFirst().release(p)&&sources.getFirst().isRemoved(),"Owner release retires every parallel link without a refund");h.succeed();
            }finally{targets.forEach(net.minecraft.world.entity.Entity::discard);PowerCombat.clear(p);f.close();}});
        }catch(RuntimeException|Error error){targets.forEach(net.minecraft.world.entity.Entity::discard);PowerCombat.clear(p);f.close();throw error;}
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void sansV2ManualConvergingFormationUsesOneSharedObservedAimPoint(GameTestHelper h){
        try(var f=FormationGameTests.prepare(h,PowerMastery.MASTER)){
            var p=f.player;f.state().Level=f.state().prevLevel=100;PowerProfiles.ensureAwakening(p);SansV2Loadouts.migrate(p);
            h.assertTrue(SansV2BlasterMatrix.formation(p,"wall")&&SansV2BlasterMatrix.firing(p,"converging")&&SansV2BlasterMatrix.targeting(p,"manual")&&SansBlasterProfiles.quantity(p,3),"Earned manual convergence composes with the independently selected three-node wall");
            var a=PowerCatalog.get().abilities().get(SansV2Loadouts.selected(p,SansV2Powers.GASTER_BLASTER_MANIPULATION));
            var quote=SansBlasterProfiles.snapshot(p,a);var common=p.getEyePosition().add(0,.4,0).add(PowerTargets.aim(p).scale(quote.maximumRange(p)));
            double mana=HunterMana.current(p);int price=NativeCastCommits.previewPlayerMana(p,a);HunterAbilityRegistry.cast(p,a.name());
            var sources=h.getLevel().getEntitiesOfClass(com.huntersandgates.entity.PowerFormationEntity.class,p.getBoundingBox().inflate(32),s->s.ownedBy(p));
            h.assertTrue(sources.size()==1&&sources.getFirst().nodeCount()==3&&sources.getFirst().renderAdmitted()&&HunterMana.current(p)==mana-price,"One native payment admits all three manual rays");
            var nodes=sources.getFirst().visualNodes();
            h.assertTrue(nodes.stream().allMatch(n->n.enabled()&&n.direction().normalize().cross(common.subtract(n.position())).length()<.004),"Actual packed warned rays converge at the same manual aim point instead of accidentally remaining parallel");
            h.assertTrue(nodes.getFirst().direction().distanceToSqr(nodes.getLast().direction())>.0001,"Distinct muzzles have distinct inward directions");
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=110)
    public static void sansV2BlasterMatrixKeepsFormationFiringAndTargetingIndependentAcrossPaidSources(GameTestHelper h){
        var f=FormationGameTests.prepare(h,PowerMastery.MASTER);var p=f.player;var target=FormationGameTests.enemy(h);
        try{
            f.state().Level=f.state().prevLevel=100;PowerProfiles.ensureAwakening(p);SansV2Loadouts.migrate(p);
            net.solocraft.util.CooldownManager.set(p,"mana_refresh",12000);f.state().MP=HunterMana.maximum(p);
            h.assertTrue(SansV2BlasterMatrix.formation(p,"wall")&&SansV2BlasterMatrix.firing(p,"charged")&&SansV2BlasterMatrix.targeting(p,"tracking")
                    &&SansBlasterProfiles.quantity(p,3),"Individually earned formation, firing and targeting compose without changing their entitlement owners");
            String id=SansV2Loadouts.selected(p,SansV2Powers.GASTER_BLASTER_MANIPULATION);var a=PowerCatalog.get().abilities().get(id);
            var quote=SansBlasterProfiles.snapshot(p,a);double mana=HunterMana.current(p);int price=NativeCastCommits.previewPlayerMana(p,a);float health=target.getHealth();
            HunterAbilityRegistry.cast(p,a.name());
            var sources=h.getLevel().getEntitiesOfClass(com.huntersandgates.entity.PowerFormationEntity.class,p.getBoundingBox().inflate(32),s->s.ownedBy(p));
            h.assertTrue(sources.size()==1&&sources.getFirst().renderAdmitted()&&sources.getFirst().nodeCount()==3&&HunterMana.current(p)==mana-price,"Three-node matrix admits only after one exact native payment");
            var first=sources.getFirst();int charge=first.visualCharge(0);
            h.assertTrue(quote.matrix().formation()==SansV2BlasterMatrix.Formation.WALL&&quote.matrix().firing()==SansV2BlasterMatrix.Firing.CHARGED
                    &&charge>=a.steps().getFirst().integer("charge_ticks",30),"Quantity changes preserve the selected independent wall and longer charged warning");
            h.assertTrue(SansV2Loadouts.preset(p,2,true)&&SansV2BlasterMatrix.formation(p,"twin")&&SansV2BlasterMatrix.firing(p,"continuous"),"Future formation and firing preferences can change independently");
            var second=PowerCatalog.get().abilities().get(SansV2Loadouts.selected(p,SansV2Powers.GASTER_BLASTER_MANIPULATION));int secondPrice=NativeCastCommits.previewPlayerMana(p,second);
            HunterAbilityRegistry.cast(p,second.name());
            h.assertTrue(h.getLevel().getEntitiesOfClass(com.huntersandgates.entity.PowerFormationEntity.class,p.getBoundingBox().inflate(32),s->s.ownedBy(p)).size()==2
                    &&HunterMana.current(p)==mana-price-secondPrice&&first.nodeCount()==3&&first.visualCharge(0)==charge,"Separately paid simultaneous formations preserve each original immutable composition");
            h.assertTrue(SansV2Loadouts.preset(p,2,false)&&SansBlasterProfiles.snapshot(p,a).matrix().firing()==SansV2BlasterMatrix.Firing.CHARGED,"Preset restores the matrix without recasting either source");
            h.runAfterDelay(75,()->{try{h.assertTrue(target.getHealth()<health,"Composed charged/tracking and continuous formations cause actual native hostile damage");h.succeed();}finally{target.discard();PowerCombat.clear(p);f.close();}});
        }catch(RuntimeException|Error error){target.discard();PowerCombat.clear(p);f.close();throw error;}
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void sansV2BoneProfilesQuoteOnePaymentAndCannotMutateAnAdmittedVolley(GameTestHelper h) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var f=FormationGameTests.prepare(h,PowerMastery.ADVANCED);var p=f.player;
        var target=FormationGameTests.enemy(h);
        try{
            SansV2Loadouts.migrate(p);var a=PowerCatalog.get().abilities().get("bone_barrage");
            var command=p.createCommandSourceStack().withPermission(0).withSuppressedOutput();
            h.assertTrue(p.server.getCommands().getDispatcher().execute("huntersans bones quantity 6",command)==1
                    &&p.server.getCommands().getDispatcher().execute("huntersans bones size 1.4",command)==1,"Earned owner controls configure six larger projectiles");
            h.assertTrue(p.server.getCommands().getDispatcher().execute("huntersans bones quantity 16",command)==0,"A quantity setting cannot purchase unearned control capacity");
            var quote=SansV2BoneProfiles.snapshot(p,a);int price=NativeCastCommits.previewPlayerMana(p,a);double mana=HunterMana.current(p);float health=target.getHealth();
            var receipts=new java.util.ArrayList<NativeCastCommits.Receipt>();
            try(var watch=NativeCastCommits.observe(p,40,receipts::add).orElseThrow()){HunterAbilityRegistry.cast(p,a.name());}
            var volley=h.getLevel().getEntitiesOfClass(com.huntersandgates.entity.PowerConstructEntity.class,p.getBoundingBox().inflate(32),e->e.ownedBy(p)&&e.kind()==com.huntersandgates.entity.PowerConstructEntity.BONE);
            h.assertTrue(volley.size()==6&&volley.stream().allMatch(e->Math.abs(e.boneScale()-1.4)<.001&&e.renderAdmitted()),"Every paid projectile captures its own admitted physical and rendered size");
            h.assertTrue(receipts.size()==1&&receipts.getFirst().paidAmount()==price&&price>0&&HunterMana.current(p)==mana-price,"The complete volley has one exact native price and receipt");
            h.assertTrue(p.server.getCommands().getDispatcher().execute("huntersans bones size 0.5",command)==1&&volley.stream().allMatch(e->Math.abs(e.boneScale()-1.4)<.001),"Future settings cannot mutate admitted geometry");
            h.assertTrue(quote.damageShare()<=1&&quote.quantity()*quote.damageShare()<=quote.original(),"Additional nodes divide the original aggregate damage budget");
            AbilityCooldowns.clear(p,"huntersgates",a.id());var corrupted=p.getData(SansV2Loadouts.DATA).copy();var bones=corrupted.getCompound("bones");bones.putDouble("size",Double.NaN);corrupted.put("bones",bones);p.setData(SansV2Loadouts.DATA,corrupted);
            HunterAbilityRegistry.cast(p,a.name());h.assertTrue(HunterMana.current(p)==mana-price&&!AbilityCooldowns.isOnCooldown(p,"huntersgates",a.id()),"Malformed persisted profiles fail before native payment or cooldown");
            // Restore valid future intent; the existing quote remains independent of that preference.
            bones.putDouble("size",.5);corrupted.put("bones",bones);p.setData(SansV2Loadouts.DATA,corrupted);
            h.runAfterDelay(25,()->{try{h.assertTrue(target.getHealth()<health,"Actual paid projectiles hit a real hostile through the native damage boundary");h.succeed();}finally{target.discard();PowerCombat.clear(p);f.close();}});
        }catch(RuntimeException|Error error){target.discard();PowerCombat.clear(p);f.close();throw error;}
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void sansV2SustainedRecoverySharesItsNativeCooldownAndDamageCancelsRemainingDelivery(GameTestHelper h) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var f=FormationGameTests.prepare(h,PowerMastery.MASTER);var p=f.player;
        try{
            f.state().Level=100;f.state().prevLevel=100;PowerProfiles.ensureAwakening(p);SansV2Loadouts.migrate(p);
            p.getFoodData().setFoodLevel(10);p.getFoodData().setSaturation(0);
            net.solocraft.util.CooldownManager.set(p,"mana_refresh",12000);f.state().MP=HunterMana.maximum(p);
            var command=p.createCommandSourceStack().withPermission(0).withSuppressedOutput();
            h.assertTrue(p.server.getCommands().getDispatcher().execute("huntersans restoration sustained",command)==1,"Earned sustained recovery is an owner profile");
            h.assertTrue(SansV2Loadouts.preset(p,3,true)&&p.server.getCommands().getDispatcher().execute("huntersans restoration instant",command)==1
                    &&!SansV2Restoration.selected(p)&&SansV2Loadouts.preset(p,3,false)&&SansV2Restoration.selected(p),"Native preset round-trip captures sustained recovery intent without a cast or free cooldown reset");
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
