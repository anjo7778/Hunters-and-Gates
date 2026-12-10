package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.families.sans.ColossusBody;
import com.huntersandgates.families.sans.ColossusCombatController;
import com.huntersandgates.families.sans.ColossusLeaseAnchor;
import com.huntersandgates.families.sans.ColossusSkillRules;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerProfiles;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Temporary component qualification only. This holder must not enter the final
 * original native inventory. It uses real paid sources, original native ticks
 * and actual hurt callbacks; it neither edits the original certificate case nor
 * invokes the private strike routine or fabricates a scheduler ticket. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class ColossusAutomaticCollateralDiagnosticGameTests {
    @GameTest(template="formation_arena",batch="colossus_guard_diagnostic",setupTicks=4,timeoutTicks=200)
    public static void automaticGuardRejectsNeutralCollateral(GameTestHelper h){run(h,Mode.GUARD);}
    @GameTest(template="formation_arena",batch="colossus_follow_diagnostic",setupTicks=4,timeoutTicks=200)
    public static void automaticFollowRejectsNeutralCollateral(GameTestHelper h){run(h,Mode.FOLLOW);}
    @GameTest(template="formation_arena",batch="colossus_reentrant_diagnostic",setupTicks=4,timeoutTicks=200)
    public static void automaticImpactRechecksAggressionAfterEarlierNativeDamage(GameTestHelper h){run(h,Mode.REENTRANT);}
    @GameTest(template="formation_arena",batch="colossus_manual_diagnostic",setupTicks=4,timeoutTicks=200)
    public static void manualStrikeRetainsExplicitNeutralTarget(GameTestHelper h){run(h,Mode.MANUAL);}
    @GameTest(template="formation_arena",batch="colossus_attack_diagnostic",setupTicks=4,timeoutTicks=200)
    public static void explicitAttackOrderRetainsNeutralTarget(GameTestHelper h){run(h,Mode.ATTACK);}

    private enum Mode { GUARD, FOLLOW, REENTRANT, MANUAL, ATTACK }
    private static void run(GameTestHelper h,Mode mode){
        var scenario=new Scenario(h,mode);
        try{scenario.start();h.onEachTick(scenario::tick);}
        catch(RuntimeException|Error failure){scenario.finish(false,"setup_failure");throw failure;}
    }

    private static final class Scenario {
        final GameTestHelper h;
        final Mode mode;
        final TestHunters fixture;
        final long began;
        final List<Mob> declaredBodies=new ArrayList<>();
        final List<Map<String,Object>> damage=new ArrayList<>();
        final List<Map<String,Object>> targetSetup=new ArrayList<>();
        final Consumer<LivingDamageEvent.Post> listener=this::damage;
        ColossusLeaseAnchor source;
        ColossusBody body;
        Mob primary,secondary,neutral;
        ColossusCombatController.Ticket originalTicket;
        int paidCount,paidAmount,expectedCost,primaryHits,secondaryHits,neutralHits;
        long firstDamageTick=-1;
        float ownerHealth,primaryHealth,secondaryHealth,neutralHealth;
        double initialMana;
        boolean started,closed,registered,neutralInitiallyIdle,neutralLegal,neutralReach,secondaryInitiallyAggressive,secondaryReach,secondaryCleared;
        String captureFailure="";

        Scenario(GameTestHelper h,Mode mode){
            this.h=h;this.mode=mode;fixture=FormationGameTests.prepare(h,PowerMastery.TRANSCENDENT);
            began=h.getLevel().getGameTime();ownerHealth=fixture.player.getHealth();
            h.testInfo.addListener(new GameTestListener(){
                @Override public void testStructureLoaded(GameTestInfo info){}
                @Override public void testPassed(GameTestInfo info,GameTestRunner runner){finish(true,"framework_passed");}
                @Override public void testFailed(GameTestInfo info,GameTestRunner runner){finish(false,"framework_failed_or_timed_out");}
                @Override public void testAddedForRerun(GameTestInfo old,GameTestInfo next,GameTestRunner runner){finish(false,"framework_rerun");}
            });
        }
        boolean automatic(){return mode==Mode.GUARD||mode==Mode.FOLLOW||mode==Mode.REENTRANT;}
        void start(){
            fixture.state().Level=50;fixture.state().prevLevel=50;PowerProfiles.ensureAwakening(fixture.player);
            ownerHealth=fixture.player.getHealth();
            net.solocraft.util.CooldownManager.set(fixture.player,"mana_refresh",12000);
            initialMana=HunterMana.maximum(fixture.player);fixture.state().Mana=initialMana;fixture.state().MP=initialMana;
            command("huntercolossus repair false");command("huntercolossus reconstruct false");command("huntercolossus beam disabled");
            NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class,listener);registered=true;
            var receipts=new ArrayList<NativeCastCommits.Receipt>();
            try(var watch=NativeCastCommits.observe(fixture.player,100,receipts::add).orElseThrow()){
                HunterAbilityRegistry.cast(fixture.player,PowerCatalog.get().abilities().get(ColossusSkillRules.ID).name());
            }
            paidCount=receipts.size();expectedCost=ColossusSkillRules.summonCost(initialMana);
            paidAmount=receipts.isEmpty()?0:receipts.getFirst().paidAmount();
            h.assertTrue(paidCount==1&&paidAmount==expectedCost&&HunterMana.current(fixture.player)==initialMana-expectedCost,
                    "One ordinary native paid cast must create this component source");
        }
        void tick(){
            if(closed)return;
            try{
                h.assertTrue(captureFailure.isEmpty(),"Original native damage capture failed: "+captureFailure);
                if(!started){if(h.getTick()<32)return;setupTargets();started=true;}
                observeTicket();
                h.assertTrue(fixture.player.isAlive()&&fixture.player.getHealth()==ownerHealth,
                        "The component must not heal, replace or protect its original survival owner");
                h.assertTrue(body.isAlive()&&h.getLevel().getEntity(body.getUUID())==body,
                        "The same ordinary paid body remains registered through real impact");
                if(firstDamageTick>=0&&h.getLevel().getGameTime()>firstDamageTick){verify();finish(true,"observed_original_native_impact");h.succeed();}
            }catch(RuntimeException|Error failure){finish(false,"component_assertion_failure");throw failure;}
        }
        void setupTargets(){
            var sources=h.getLevel().getEntitiesOfClass(ColossusLeaseAnchor.class,fixture.player.getBoundingBox().inflate(40),a->a.ownedBy(fixture.player)&&!a.isRemoved());
            var bodies=h.getLevel().getEntitiesOfClass(ColossusBody.class,fixture.player.getBoundingBox().inflate(40),
                    b->b.getPersistentData().getString("huntersgates_summoner").equals(fixture.player.getUUID().toString())&&b.isAlive());
            h.assertTrue(sources.size()==1&&bodies.size()==1,"One actual source and assembled body must exist");
            source=sources.getFirst();body=bodies.getFirst();
            h.assertTrue(source.command(fixture.player,ColossusCombatController.Command.HOLD,null,null),"Original owner hold reaches the actual scheduler");
            var frame=body.visualFrame();Vec3 forward=new Vec3(frame.getDouble("look_x"),0,frame.getDouble("look_z")).normalize();
            if(forward.lengthSqr()<.1)forward=new Vec3(0,0,1);
            Vec3 side=new Vec3(-forward.z,0,forward.x),origin=body.position().add(0,.2,0);
            if(automatic()){
                primary=spawn(origin.add(forward.scale(3.0)),fixture.player);primaryHealth=primary.getHealth();
                if(mode==Mode.REENTRANT){secondary=spawn(origin.add(forward.scale(3.5)).add(side.scale(.8)),body);secondaryHealth=secondary.getHealth();
                    secondaryInitiallyAggressive=secondary.getTarget()==body;h.assertTrue(secondaryInitiallyAggressive,"Second native candidate actually targets the original Colossus");}
                neutral=spawn(origin.add(forward.scale(3.3)).add(side.scale(-.8)),null);
            }else neutral=spawn(origin.add(forward.scale(3.3)),null);
            neutralHealth=neutral.getHealth();
            neutralInitiallyIdle=neutral.getTarget()==null;
            h.assertTrue(neutralInitiallyIdle&&NativeHunterAccess.isValidTarget(fixture.player,neutral)&&!PowerTargets.ally(fixture.player,neutral),
                    "Declared neutral body is a native legal nonally target with no aggression");
            h.assertTrue(h.getLevel().getEntitiesOfClass(Mob.class,body.getBoundingBox().inflate(5),declaredBodies::contains).containsAll(declaredBodies),
                    "All declared control bodies are visible to the original native impact query");
            var order=mode==Mode.FOLLOW?ColossusCombatController.Command.FOLLOW:mode==Mode.ATTACK?ColossusCombatController.Command.ATTACK:ColossusCombatController.Command.GUARD;
            h.assertTrue(source.command(fixture.player,order,mode==Mode.ATTACK?neutral:null,order==ColossusCombatController.Command.GUARD?fixture.player.position():null),
                    "The exact original owner command reaches the native body and scheduler");
            if(mode==Mode.MANUAL)h.assertTrue(source.strike(fixture.player,ColossusCombatController.Attack.CLAW,neutral),
                    "Explicit manual target uses the original public paid-source strike entry point");
            observeTicket();
        }
        Mob spawn(Vec3 position,LivingEntity target){
            var mob=EntityType.HUSK.create(h.getLevel());h.assertTrue(mob!=null,"Original native hostile type exists");
            declaredBodies.add(mob);
            mob.setNoGravity(true);mob.setPersistenceRequired();
            mob.setPos(position);mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);mob.setHealth(1024);
            var setup=new LinkedHashMap<String,Object>();setup.put("uuid",mob.getUUID().toString());targetSetup.add(setup);
            setup.put("before_publication",selectors(mob));
            h.assertTrue(h.getLevel().addFreshEntity(mob),"Publish this component-owned target once");
            setup.put("after_publication",selectors(mob));
            // Native publication installs provider attack/chase goals. Match
            // GameTestHelper.spawnWithNoFreeWill's post-publication setup order,
            // before any native tick or attack: clear both selectors and assign
            // this component's declared target once. No later reset occurs
            // except the explicit reentrant withdrawal inside the hurt callback.
            mob.removeFreeWill();mob.targetSelector.removeAllGoals(goal->true);mob.setTarget(target);
            setup.put("after_component_setup",selectors(mob));
            h.assertTrue(mob.goalSelector.getAvailableGoals().isEmpty()&&mob.targetSelector.getAvailableGoals().isEmpty()&&!mob.isNoAi(),
                    "Component target selectors are declared once while native entity ticking remains enabled");return mob;
        }
        Map<String,Object> selectors(Mob mob){
            var goals=mob.goalSelector.getAvailableGoals();var targets=mob.targetSelector.getAvailableGoals();
            var row=new LinkedHashMap<String,Object>();row.put("native_tick",h.getLevel().getGameTime());row.put("entity_tick",mob.tickCount);
            row.put("ordinary_count",goals.size());row.put("ordinary_goals",goals.stream().limit(16).map(g->g.getGoal().getClass().getName()).sorted().toList());
            row.put("ordinary_omitted",Math.max(0,goals.size()-16));row.put("target_count",targets.size());
            row.put("target_goals",targets.stream().limit(16).map(g->g.getGoal().getClass().getName()).sorted().toList());row.put("target_omitted",Math.max(0,targets.size()-16));
            row.put("no_ai",mob.isNoAi());row.put("target",mob.getTarget()==null?null:mob.getTarget().getUUID().toString());return row;
        }
        void observeTicket(){
            var ticket=(ColossusCombatController.Ticket)field(body,"attack");
            if(ticket==null)return;
            if(originalTicket==null)originalTicket=ticket;
            h.assertTrue(ticket==originalTicket&&ticket.attack==ColossusCombatController.Attack.CLAW&&ticket.body.equals(source.getUUID())
                            &&ticket.manual==(mode==Mode.MANUAL),
                    "The unchanged native scheduler creates one exact ordinary claw ticket");
        }
        void damage(LivingDamageEvent.Post event){
            if(closed||body==null||event.getSource().getDirectEntity()!=body||event.getSource().getEntity()!=fixture.player)return;
            try{
                var victim=event.getEntity();var row=new LinkedHashMap<String,Object>();
                row.put("native_tick",h.getLevel().getGameTime());row.put("test_tick",h.getTick());row.put("victim",victim.getUUID().toString());
                row.put("amount",event.getNewDamage());row.put("health",victim.getHealth());
                row.put("target_before_component_callback",victim instanceof Mob mob&&mob.getTarget()!=null?mob.getTarget().getUUID().toString():null);
                row.put("direct_body",body.getUUID().toString());row.put("owner",fixture.player.getUUID().toString());
                if(damage.size()>=32)throw new IllegalStateException("Too many original impact events");damage.add(row);
                if(victim==primary){
                    primaryHits++;firstDamageTick=h.getLevel().getGameTime();
                    neutralLegal=neutral.getTarget()==null&&NativeHunterAccess.isValidTarget(fixture.player,neutral)&&!PowerTargets.ally(fixture.player,neutral);
                    neutralReach=physicalReach(neutral);
                    if(mode==Mode.REENTRANT&&!secondaryCleared){
                        secondaryReach=secondary.getTarget()==body&&physicalReach(secondary)&&secondary.getHealth()==secondaryHealth;
                        // This component-owned second aggressor withdraws during
                        // the first original hurt callback, after selection has
                        // already captured both native impact candidates.
                        secondary.setTarget(null);secondaryCleared=true;
                    }
                }else if(victim==secondary)secondaryHits++;
                else if(victim==neutral){neutralHits++;if(!automatic())firstDamageTick=h.getLevel().getGameTime();}
            }catch(RuntimeException failure){captureFailure=failure.getClass().getName()+": "+failure.getMessage();}
        }
        boolean physicalReach(LivingEntity target){
            try{var method=ColossusBody.class.getDeclaredMethod("physicalReach",LivingEntity.class,ColossusCombatController.Attack.class);method.setAccessible(true);
                return (Boolean)method.invoke(body,target,ColossusCombatController.Attack.CLAW);
            }catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}
        }
        void verify(){
            h.assertTrue(originalTicket!=null&&firstDamageTick==originalTicket.strikeTick,"Real damage occurs at the original single-use ticket's native strike tick");
            if(automatic()){
                h.assertTrue(primaryHits==1&&primary.getHealth()<primaryHealth,"Original automatic claw really damages its attacker");
                h.assertTrue(neutralLegal&&neutralReach&&neutralHits==0&&neutral.getHealth()==neutralHealth,
                        "A geometrically reachable legal neutral bystander receives no automatic collateral damage");
                if(mode==Mode.REENTRANT)h.assertTrue(secondaryReach&&secondaryCleared&&secondary.getTarget()==null&&secondaryHits==0&&secondary.getHealth()==secondaryHealth,
                        "Later area candidate is revalidated after the earlier real damage callback withdraws its aggression");
            }else h.assertTrue(neutralHits==1&&neutral.getHealth()<neutralHealth,
                    "Explicit manual strike or ATTACK order still damages its original legal neutral target");
        }
        void command(String command){
            try{h.assertTrue(fixture.player.server.getCommands().getDispatcher().execute(command,fixture.player.createCommandSourceStack().withPermission(0))==1,
                    "Original owner configuration command succeeds: "+command);
            }catch(com.mojang.brigadier.exceptions.CommandSyntaxException failure){throw new IllegalStateException(failure);}
        }
        void finish(boolean passed,String stage){
            if(closed)return;closed=true;
            try{
                var row=new LinkedHashMap<String,Object>();row.put("schema",1);row.put("scope","Temporary actual-damage component diagnostic; no original certificate or full-suite acceptance substitution");
                row.put("source_commit",System.getenv().getOrDefault("GITHUB_SHA","unknown"));row.put("scenario",mode.name().toLowerCase(java.util.Locale.ROOT));row.put("passed",passed);row.put("terminal_stage",stage);
                row.put("elapsed_native_ticks",h.getLevel().getGameTime()-began);row.put("original_paid_cast_count",paidCount);row.put("original_paid_cast_amount",paidAmount);row.put("expected_summon_cost",expectedCost);
                row.put("source_uuid",source==null?null:source.getUUID().toString());row.put("body_uuid",body==null?null:body.getUUID().toString());
                row.put("native_ticket",originalTicket==null?null:Map.of("attack",originalTicket.attack.name(),"manual",originalTicket.manual,"strike_tick",originalTicket.strikeTick));
                row.put("original_registered_body",body!=null&&h.getLevel().getEntity(body.getUUID())==body&&body.isAlive());row.put("owner_alive",fixture.player.isAlive());
                row.put("owner_initial_health",ownerHealth);row.put("owner_final_health",fixture.player.getHealth());row.put("initial_mana",initialMana);row.put("final_mana",HunterMana.current(fixture.player));
                row.put("primary_damage_events",primaryHits);row.put("secondary_damage_events",secondaryHits);row.put("neutral_damage_events",neutralHits);
                row.put("neutral_initial_target_absent",neutralInitiallyIdle);
                row.put("neutral_native_legal_at_impact",neutralLegal);row.put("neutral_in_original_reach_at_impact",neutralReach);
                row.put("secondary_initially_attacked_body",secondaryInitiallyAggressive);row.put("secondary_in_reach_before_clear",secondaryReach);row.put("secondary_cleared_inside_primary_damage",secondaryCleared);
                row.put("capture_failure",captureFailure);row.put("damage_events",damage);row.put("damage_event_limit",32);
                row.put("target_setup",targetSetup);row.put("target_setup_entity_limit",3);row.put("target_setup_goal_class_limit",16);
                byte[] bytes=new GsonBuilder().setPrettyPrinting().serializeNulls().create().toJson(row).getBytes(StandardCharsets.UTF_8);
                if(bytes.length>256*1024)throw new IllegalStateException("Diagnostic exceeds its fixed receipt bound");
                var path=h.getLevel().getServer().getWorldPath(LevelResource.ROOT).resolve("colossus-collateral-diagnostic-evidence").resolve(mode.name().toLowerCase(java.util.Locale.ROOT)+".json");
                Files.createDirectories(path.getParent());Files.write(path,bytes);
            }catch(java.io.IOException failure){throw new IllegalStateException(failure);}
            finally{
                if(registered){NeoForge.EVENT_BUS.unregister(listener);registered=false;}
                try{PowerCombat.clear(fixture.player);}finally{
                    try{for(var mob:declaredBodies)if(!mob.isRemoved())mob.discard();}finally{fixture.close();}
                }
            }
        }
        static Object field(Object owner,String name){
            try{var field=ColossusBody.class.getDeclaredField(name);field.setAccessible(true);return field.get(owner);}
            catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}
        }
    }
}
