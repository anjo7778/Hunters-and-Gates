package com.huntersandgates.test;

import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.families.sans.*;
import com.huntersandgates.families.sans.gametest.SansAuthorityQualificationFixture;
import com.huntersandgates.families.sans.gametest.SansGodQualificationFixture;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerProfiles;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

/** Paid gameplay after the real qualification claims. Earlier encounter witnesses
 * are explicitly synthetic fixture prerequisites; these are not Hall-completion tests. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class SansAuthorityTechniqueGameTests {
    private static final String FINAL="sans_final_judgment",DOMINION="sans_absolute_dominion",ARMAGEDDON="sans_gaster_armageddon";
    private static final float TARGET_HEALTH=1000;
    private static final class Fixture implements AutoCloseable {
        final GameTestHelper h;final TestHunters f;final List<LivingEntity> targets=new ArrayList<>();final boolean needsGod;
        final List<String> teams=new ArrayList<>();boolean closed;Runnable observe;
        Fixture(GameTestHelper h,boolean god){
            this.h=h;needsGod=god;f=FormationGameTests.prepare(h,PowerMastery.TRANSCENDENT);
            try{
                f.state().Level=100;f.state().prevLevel=100;f.state().Player=true;
                SansAuthorityQualificationFixture.qualifyAuthority(f.player);
                h.assertTrue(SansQualification.trueAuthority(f.player),
                        "Combat fixture must obtain its actual production qualification claim");
                PowerProfiles.ensureAwakening(f.player);
                for(int x=1;x<31;x++)for(int z=1;z<31;z++)h.setBlock(new BlockPos(x,1,z),Blocks.STONE);
                var at=h.absolutePos(new BlockPos(8,2,8));f.player.setPos(at.getX()+.5,at.getY(),at.getZ()+.5);
                f.player.setNoGravity(false);f.player.setOnGround(true);f.player.setYRot(0);f.player.setXRot(0);f.player.doTick();
                var patch=EpicFightCapabilities.getServerPlayerPatch(f.player);patch.toEpicFightMode(false);patch.setModelYRot(0,true);
                patch.setStamina(patch.getMaxStamina());
                net.solocraft.util.CooldownManager.set(f.player,"mana_refresh",12000);
                f.state().Mana=HunterMana.maximum(f.player);f.state().MP=f.state().Mana;
                assertEarnedMenu(false);
                h.onEachTick(()->{if(!closed)guard(()->{f.player.doTick();if(observe!=null)observe.run();});});
            }catch(RuntimeException|Error failure){close();throw failure;}
        }
        /** Synthetic useful-outcome witnesses pass through the actual quest on
         * ordinary server ticks; the native clock and saved claim are never seeded. */
        void afterQualification(Runnable action){
            if(!needsGod){guard(action);return;}
            guard(()->{
                for(var goal:SansGodQualificationQuest.goals())for(String id:goal.challenge().abilities()){
                    var ability=PowerCatalog.get().abilities().get(id);
                    h.assertTrue(ability!=null,"The God-quest fixture uses a real Sans native skill: "+id);
                    if(!NativeHunterAccess.hasLearned(f.player,ability.name()))NativeHunterAccess.learn(f.player,ability.name());
                }
                String started=SansGodQualification.start(f.player);
                h.assertTrue(SansAuthorityProgression.godQuest(f.player).flatMap(encoded->SansGodQualificationQuest.decode(f.player.getUUID(),encoded))
                        .filter(SansGodQualificationQuest::started).isPresent(),"Actual post-Authority God quest starts: "+started);
                String[] forms={"spear","staff","eclipse"};
                for(int round=0;round<3;round++){
                    UUID encounter=UUID.randomUUID(),target=UUID.randomUUID();
                    String[] goals={"bone","blaster","soul","spatial",forms[round],"vitality"};
                    for(int slot=0;slot<goals.length;slot++){
                        String goal="sans_god_quest_"+goals[slot];
                        later(round*100+slot+1,()->SansGodQualificationFixture.observeGoal(f.player,goal,encounter,target));
                    }
                }
                later(207,()->SansGodQualificationFixture.observeGoal(f.player,"sans_god_quest_defense",UUID.randomUUID(),UUID.randomUUID()));
                later(208,()->{
                    SansAuthorityQualificationFixture.qualifyGod(f.player);
                    h.assertTrue(SansQualification.godQualified(f.player),"God combat must follow the actual quest claim and separate Ascension checkpoint");
                    // Initialize a fresh combat measurement after the prerequisite quest;
                    // no assertion treats these test resources as an earned refill.
                    f.state().Mana=HunterMana.maximum(f.player);f.state().MP=f.state().Mana;
                    var patch=EpicFightCapabilities.getServerPlayerPatch(f.player);patch.setStamina(patch.getMaxStamina());
                    assertEarnedMenu(true);
                    action.run();
                });
            });
        }
        void assertEarnedMenu(boolean god){
            double before=HunterMana.current(f.player);
            var menu=SansMenuNetwork.snapshot(f.player,false);
            for(String id:List.of(DOMINION,FINAL,SansCorridorController.ID)){
                var row=menu.abilities().stream().filter(a->a.id().equals(id)).findFirst().orElseThrow();
                h.assertTrue(row.learned()&&row.lock().isBlank(),"The real earned Authority menu must unlock its learned root: "+id+"; "+row.lock());
            }
            var armageddon=menu.abilities().stream().filter(a->a.id().equals(ARMAGEDDON)).findFirst().orElseThrow();
            h.assertTrue(god?armageddon.learned()&&armageddon.lock().isBlank():!armageddon.lock().isBlank(),
                    "The real menu must keep Armageddon locked until the separate God quest and Ascension claims: "+armageddon.lock());
            h.assertTrue(menu.progression().contains(god?"God of Judgment earned.":"True Authority earned.")
                    &&HunterMana.current(f.player)==before,"Earned progression readout reflects the actual stage without changing combat resources");
        }
        LivingEntity enemy(int x,int z){
            var target=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(x,2,z));target.setNoGravity(true);
            // Stay below Minecraft's actual 1024 maximum-health attribute cap.
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(TARGET_HEALTH);target.setHealth(TARGET_HEALTH);
            h.assertTrue(target.getHealth()==TARGET_HEALTH,"The native measurement target must retain its requested initial health");
            target.getAttribute(Attributes.ARMOR).setBaseValue(0);target.getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(0);
            // Deliberate native resistance keeps the measurement target stationary;
            // these damage tests do not claim that forced movement was accepted.
            target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);targets.add(target);return target;
        }
        void ally(LivingEntity target){
            var board=h.getLevel().getScoreboard();String id="hg_auth_"+UUID.randomUUID().toString().substring(0,8);
            var team=board.addPlayerTeam(id);team.setAllowFriendlyFire(false);teams.add(id);
            board.addPlayerToTeam(f.player.getScoreboardName(),team);board.addPlayerToTeam(target.getScoreboardName(),team);
            h.assertTrue(PowerTargets.ally(f.player,target)&&!NativeHunterAccess.isValidTarget(f.player,target),
                    "Actual native team protection must apply before asserting a protected victim");
        }
        double cast(String id,double percent,int cooldown){
            var ability=PowerCatalog.get().abilities().get(id);h.assertTrue(ability!=null,"Authored technique exists: "+id);
            double before=HunterMana.current(f.player),price=Math.ceil(HunterMana.maximum(f.player)*percent/100.0);
            HunterAbilityRegistry.cast(f.player,ability.name());
            h.assertTrue(HunterMana.current(f.player)==before-price
                            &&AbilityCooldowns.remainingTicks(f.player,"huntersgates",id)==cooldown,
                    "Exactly one original native opening payment and root cooldown: "+id+"; before="+before+", after="+HunterMana.current(f.player));
            return before-price;
        }
        SansGasterController gaster(SansGasterController.Mode mode){
            var found=h.getLevel().getEntitiesOfClass(SansGasterController.class,f.player.getBoundingBox().inflate(8),
                    source->source.ownedBy(f.player)&&source.mode()==mode);
            h.assertTrue(found.size()==1,"Exactly one paid "+mode+" sequence exists");return found.getFirst();
        }
        double gasterBudget(){return PowerEngine.damage(f.player,12)*(1+SansPassiveRules.stage(f.player).magic());}
        void later(int ticks,Runnable action){h.runAfterDelay(ticks,()->guard(action));}
        void guard(Runnable action){try{action.run();}catch(RuntimeException|Error failure){close();throw failure;}}
        @Override public void close(){
            if(closed)return;closed=true;PowerCombat.clear(f.player);SansCorridorController.clearSelection(f.player);
            for(var target:targets)target.discard();
            var board=h.getLevel().getScoreboard();for(String id:teams){var team=board.getPlayerTeam(id);if(team!=null)board.removePlayerTeam(team);}
            SansAuthorityQualificationFixture.releaseNativeClaim(f.player);
            f.close();
        }
    }

    // Each long-lived native Soul Warden fixture owns the original one-slot
    // vessel claim until cleanup, so these ability tests use separate batches.
    @GameTest(template="formation_arena",batch="sans_authority_final_crowd",setupTicks=4,timeoutTicks=285)
    public static void finalJudgmentKeepsItsCapturedVictimInACrowdAndNeverCopiesItsBudget(GameTestHelper h){
        var t=new Fixture(h,false);t.guard(()->{
            var selected=t.enemy(8,18);double budget=3*t.gasterBudget(),paid=t.cast(FINAL,30,2400);
            var source=t.gaster(SansGasterController.Mode.FINAL);var crowd=new ArrayList<LivingEntity>();
            for(int x=5;x<9;x++)for(int z=10;z<14;z++)crowd.add(t.enemy(x,z));
            var nearby=SansBlasterProfiles.targets(t.f.player,64,16);
            h.assertTrue(nearby.size()==16&&!nearby.contains(selected),
                    "Sixteen nearer hostiles genuinely exclude the captured victim from the generic observation list");
            t.later(55,()->h.assertTrue(selected.getHealth()<TARGET_HEALTH,
                    "The captured victim still receives its real bone stage despite the nearer hostile crowd"));
            t.later(250,()->{
                double actual=TARGET_HEALTH-selected.getHealth();
                h.assertTrue(actual>0&&actual<=budget+.05,"The one selected victim receives at most three same-caster native Gaster budgets: "+actual+" / "+budget);
                h.assertTrue(crowd.stream().allMatch(enemy->enemy.getHealth()==TARGET_HEALTH),"Final Judgment never spends a second copy on nearby hostiles");
                h.assertTrue(source.isRemoved()&&source.visualNodes().isEmpty(),"The complete twelve-second sequence retires all presentation and damage nodes");
                h.assertTrue(HunterMana.current(t.f.player)==paid&&AbilityCooldowns.isOnCooldown(t.f.player,"huntersgates",FINAL),
                        "Expiry preserves the original payment and cooldown without another debit or refund");
                t.close();h.succeed();
            });
        });
    }

    @GameTest(template="formation_arena",batch="sans_judgment_motion_sequence",setupTicks=4,timeoutTicks=85)
    public static void finalJudgmentMovesItsCapturedVictimOnTheFrozenPlaneAndCancelsCleanly(GameTestHelper h){
        var t=new Fixture(h,false);t.guard(()->{
            var selected=t.enemy(8,18);selected.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0);
            Vec3 start=selected.position();double paid=t.cast(FINAL,30,2400);
            var source=t.gaster(SansGasterController.Mode.FINAL);Vec3[] previous={start};
            t.observe=()->{
                Vec3 now=selected.position();
                h.assertTrue(Math.abs(now.z-start.z)<.001,"Only the frozen vertical plane receives authored displacement");
                h.assertTrue(now.distanceTo(previous[0])<=3.001,"Every ordinary server step remains bounded to three blocks");
                previous[0]=now;
            };
            t.later(20,()->{
                h.assertTrue(selected.getY()>start.y+2&&selected.getY()<=start.y+2.401,
                        "The real paid source performs its admitted initial lift");
                h.assertTrue(!PowerOperations.controlled(selected,"interrupt"),
                        "The initial lift releases native control between attacks");
            });
            t.later(42,()->h.assertTrue(Math.abs(selected.getX()-start.x)<.001,
                    "The half-second directional command and warning precede horizontal travel"));
            t.later(48,()->{
                h.assertTrue(selected.getX()<start.x-1&&selected.getX()>=start.x-8,
                        "The first visible left warning is followed by actual resisted leftward travel");
                Vec3 cancelled=selected.position();source.discard();t.observe=null;
                h.assertTrue(!PowerOperations.controlled(selected,"interrupt")&&SansCastMotions.cue(t.f.player).isEmpty(),
                        "Removing the source releases its own native control and caster cue");
                t.later(8,()->{
                    h.assertTrue(selected.position().distanceToSqr(cancelled)<.000001&&selected.getHealth()==TARGET_HEALTH,
                            "Cancellation before bone impact leaves no delayed movement or damage");
                    h.assertTrue(source.visualNodes().isEmpty()&&HunterMana.current(t.f.player)==paid
                                    &&AbilityCooldowns.isOnCooldown(t.f.player,"huntersgates",FINAL),
                            "Cleanup retires presentation while retaining the paid native cost and cooldown");
                    t.close();h.succeed();
                });
            });
        });
    }

    @GameTest(template="formation_arena",batch="sans_judgment_warning_escape",setupTicks=4,timeoutTicks=85)
    public static void finalJudgmentDoesNotChaseAnEscapedVictimWithItsWarningOrThrow(GameTestHelper h){
        var t=new Fixture(h,false);t.guard(()->{
            var selected=t.enemy(8,18);selected.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0);
            t.cast(FINAL,30,2400);var source=t.gaster(SansGasterController.Mode.FINAL);
            t.later(40,()->{
                var warning=source.visualNodes().stream().filter(n->n.kind()==PowerConstructEntity.BONE).findFirst().orElseThrow();
                h.assertTrue(warning.age()<warning.charge(),"Escape starts during a real published bone warning");
                Vec3 marker=warning.position(),escaped=selected.position().add(1,0,0);selected.setPos(escaped);
                t.later(8,()->{
                    var same=source.visualNodes().stream().filter(n->n.kind()==PowerConstructEntity.BONE).findFirst().orElseThrow();
                    h.assertTrue(same.position().distanceToSqr(marker)<.000001,
                            "Already published warning geometry never follows the victim");
                    h.assertTrue(selected.position().distanceToSqr(escaped)<.000001,
                            "The launch does not recapture an independently displaced victim");
                });
                t.later(16,()->{
                    h.assertTrue(selected.getHealth()==TARGET_HEALTH,"Missing the fixed bone geometry causes no hidden impact damage");
                    source.discard();t.close();h.succeed();
                });
            });
        });
    }

    private enum Invalidation { DEATH, COVER, NATIVE_TEAM }
    @GameTest(template="formation_arena",batch="sans_authority_final_death",setupTicks=4,timeoutTicks=80)
    public static void finalJudgmentEndsOnTargetDeathWithoutRetargeting(GameTestHelper h){invalidate(h,Invalidation.DEATH);}
    @GameTest(template="formation_arena",batch="sans_authority_final_cover",setupTicks=4,timeoutTicks=80)
    public static void finalJudgmentEndsWhenItsTargetLosesObservedSight(GameTestHelper h){invalidate(h,Invalidation.COVER);}
    @GameTest(template="formation_arena",batch="sans_authority_final_protection",setupTicks=4,timeoutTicks=80)
    public static void finalJudgmentRechecksNativeProtectionBeforeLaterStages(GameTestHelper h){invalidate(h,Invalidation.NATIVE_TEAM);}
    private static void invalidate(GameTestHelper h,Invalidation reason){
        var t=new Fixture(h,false);t.guard(()->{
            var selected=t.enemy(8,18);double paid=t.cast(FINAL,30,2400);var source=t.gaster(SansGasterController.Mode.FINAL);
            t.later(38,()->{
                var other=t.enemy(9,17);
                switch(reason){
                    case DEATH->selected.setHealth(0);
                    case COVER->{for(int x=3;x<=14;x++)for(int y=2;y<=7;y++)h.setBlock(new BlockPos(x,y,14),Blocks.STONE);}
                    case NATIVE_TEAM->t.ally(selected);
                }
                float protectedHealth=selected.getHealth();
                t.later(8,()->{
                    h.assertTrue(source.isRemoved()&&source.visualNodes().isEmpty(),"Invalid captured target retires its owned sequence: "+reason);
                    h.assertTrue(other.getHealth()==TARGET_HEALTH&&selected.getHealth()==protectedHealth,
                            "Later stages neither retarget another hostile nor strike the now-invalid victim: "+reason);
                    h.assertTrue(HunterMana.current(t.f.player)==paid&&AbilityCooldowns.isOnCooldown(t.f.player,"huntersgates",FINAL),
                            "Invalidation never refunds or restarts the paid finisher");
                    t.close();h.succeed();
                });
            });
        });
    }

    @GameTest(template="formation_arena",batch="sans_authority_dominion",setupTicks=4,timeoutTicks=90)
    public static void absoluteDominionPaysChargesSlowsAndReleasesOnlyEligibleTargets(GameTestHelper h){
        var t=new Fixture(h,false);t.guard(()->{
            var enemy=t.enemy(8,14);enemy.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0);
            var immune=t.enemy(10,14);var ally=t.enemy(6,14);ally.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0);t.ally(ally);
            double speed=enemy.getAttributeValue(Attributes.MOVEMENT_SPEED),immuneSpeed=immune.getAttributeValue(Attributes.MOVEMENT_SPEED),allySpeed=ally.getAttributeValue(Attributes.MOVEMENT_SPEED);
            double paid=t.cast(DOMINION,30,1800);
            var fields=h.getLevel().getEntitiesOfClass(SansSpatialFieldController.class,t.f.player.getBoundingBox().inflate(30),s->s.ownedBy(t.f.player));
            h.assertTrue(fields.size()==1,"One paid Dominion field owns its slow contribution");var field=fields.getFirst();
            t.later(10,()->h.assertTrue(!field.active()&&enemy.getAttributeValue(Attributes.MOVEMENT_SPEED)==speed,
                    "The visible one-second charge has no premature slow"));
            t.later(35,()->{
                h.assertTrue(field.active()&&Math.abs(enemy.getAttributeValue(Attributes.MOVEMENT_SPEED)-speed*.65)<.00001,
                        "A real eligible hostile receives the authored35%native movement reduction");
                h.assertTrue(immune.getAttributeValue(Attributes.MOVEMENT_SPEED)==immuneSpeed&&ally.getAttributeValue(Attributes.MOVEMENT_SPEED)==allySpeed,
                        "Native full resistance and allied protection retain their original movement speed");
                h.assertTrue(t.targets.stream().allMatch(entity->entity.getHealth()==TARGET_HEALTH),"Dominion never invents automatic damage");
                var outside=h.absolutePos(new BlockPos(27,2,27));enemy.setPos(outside.getX()+.5,outside.getY(),outside.getZ()+.5);
                t.later(12,()->{
                    h.assertTrue(enemy.getAttributeValue(Attributes.MOVEMENT_SPEED)==speed,"Leaving the actual spherical field releases its contribution");
                    field.discard();
                    h.assertTrue(HunterMana.current(t.f.player)==paid&&AbilityCooldowns.isOnCooldown(t.f.player,"huntersgates",DOMINION),
                            "Closing the field keeps the single paid native cost and cooldown");
                    t.close();h.succeed();
                });
            });
        });
    }

    @GameTest(template="formation_arena",batch="sans_authority_corridor",setupTicks=4,timeoutTicks=80)
    public static void corridorPaysForObservedEndpointsTravelsAndStopsWhenUpkeepFails(GameTestHelper h){
        var t=new Fixture(h,false);t.guard(()->{
            Vec3 entry=t.f.player.position();
            h.assertTrue(SansCorridorController.select(t.f.player,0,true),"A legitimately qualified owner selects the real observed entrance");
            t.f.player.setPos(entry.add(0,0,8));
            h.assertTrue(SansCorridorController.select(t.f.player,1,true),"The same owner selects a loaded safe exit from their actual current view");
            t.f.player.setPos(entry);
            double paid=t.cast(SansCorridorController.ID,10,900),upkeep=Math.ceil(HunterMana.maximum(t.f.player)*.01);
            var portals=h.getLevel().getEntitiesOfClass(SansCorridorController.class,t.f.player.getBoundingBox().inflate(8),s->s.ownedBy(t.f.player));
            h.assertTrue(portals.size()==1,"One paid source owns the one Authority portal pair");var source=portals.getFirst();
            t.later(3,()->{
                h.assertTrue(source.visualEndpoints().size()==2&&SansCorridorController.useClosest(t.f.player),"The original portal command traverses its admitted pair");
                h.assertTrue(t.f.player.position().distanceTo(entry)>6&&PowerTargets.standable(t.f.player,t.f.player.position()),
                        "The actual native teleport lands at a safe supported exit");
                t.f.acknowledgeNativeTeleports();
                h.assertTrue(!SansCorridorController.useClosest(t.f.player)&&HunterMana.current(t.f.player)==paid,
                        "Travel grants no extra payment, immediate loop or duplicated traveler");
            });
            t.later(23,()->{
                h.assertTrue(!source.isRemoved()&&HunterMana.current(t.f.player)==paid-upkeep,"One live pair pays exactly its first1%native upkeep");
                t.f.state().MP=0;
                t.later(22,()->{
                    h.assertTrue(source.isRemoved()&&source.visualEndpoints().isEmpty()&&!SansCorridorController.useClosest(t.f.player),
                            "Insufficient native upkeep retires both apertures and their travel permission");
                    h.assertTrue(PowerTargets.standable(t.f.player,t.f.player.position())&&AbilityCooldowns.isOnCooldown(t.f.player,"huntersgates",SansCorridorController.ID),
                            "Closing cannot strand the traveler or clear the original cooldown");
                    t.close();h.succeed();
                });
            });
        });
    }

    @GameTest(template="formation_arena",batch="sans_authority_god_corridor",setupTicks=4,timeoutTicks=285)
    public static void earnedGodCorridorPaysSeparatelyForTwoPairs(GameTestHelper h){
        var t=new Fixture(h,true);t.afterQualification(()->{
            Vec3 origin=t.f.player.position();
            for(int slot=0;slot<4;slot++){
                t.f.player.setPos(origin.add(slot>=2?8:0,0,slot%2==1?8:0));
                h.assertTrue(SansCorridorController.select(t.f.player,slot,true),"Each God pair endpoint requires its real observed safe selection: "+slot);
            }
            t.f.player.setPos(origin);double before=HunterMana.current(t.f.player),one=Math.ceil(HunterMana.maximum(t.f.player)*.10),upkeep=Math.ceil(HunterMana.maximum(t.f.player)*.01);
            t.cast(SansCorridorController.ID,10,900);
            var sources=h.getLevel().getEntitiesOfClass(SansCorridorController.class,t.f.player.getBoundingBox().inflate(8),s->s.ownedBy(t.f.player));
            h.assertTrue(sources.size()==1,"Both pairs share one paid native source");var source=sources.getFirst();
            t.later(3,()->h.assertTrue(source.visualEndpoints().size()==4&&HunterMana.current(t.f.player)==before-2*one,
                    "The second pair pays its separate10%native admission before becoming usable"));
            t.later(23,()->{
                h.assertTrue(HunterMana.current(t.f.player)==before-2*one-2*upkeep,"Two pairs each pay1%native upkeep rather than sharing a free second route");
                h.assertTrue(SansCorridorController.close(t.f.player)==1&&source.isRemoved()&&source.visualEndpoints().isEmpty(),"One owner close atomically retires both pairs");
                t.close();h.succeed();
            });
        });
    }

    @GameTest(template="formation_arena",batch="sans_authority_armageddon",setupTicks=4,timeoutTicks=540)
    public static void armageddonHasEightPaidWavesAndOneFiniteFourBlasterBudget(GameTestHelper h){
        var t=new Fixture(h,true);t.afterQualification(()->{
            var selected=t.enemy(8,18);double budget=4*t.gasterBudget(),paid=t.cast(ARMAGEDDON,30,2400);
            double upkeep=Math.ceil(HunterMana.maximum(t.f.player)*.02);var source=t.gaster(SansGasterController.Mode.ARMAGEDDON);
            var origins=new HashSet<Vec3>();var waves=new TreeMap<Integer,Integer>();
            t.observe=()->{if(!source.isRemoved())for(var node:source.visualNodes())if(node.kind()==PowerConstructEntity.BLASTER&&origins.add(node.position()))
                waves.merge(source.controllerAge(),1,Integer::sum);};
            t.later(50,()->h.assertTrue(selected.getHealth()==TARGET_HEALTH,"Deployment and each node's actual charge precede the first damaging ray"));
            t.later(285,()->{
                double actual=TARGET_HEALTH-selected.getHealth();
                h.assertTrue(origins.size()==48&&waves.size()==8&&waves.values().stream().allMatch(count->count==6),
                        "Eight distinct six-skull waves are really admitted: "+waves);
                var ages=new ArrayList<>(waves.keySet());for(int i=1;i<ages.size();i++)h.assertTrue(ages.get(i)-ages.get(i-1)==25,"Successive wave admissions retain the authored1.25-second spacing");
                h.assertTrue(actual>0&&actual<=budget+.05,"All48Standardskulls share at most four same-caster native Gaster budgets: "+actual+" / "+budget);
                h.assertTrue(HunterMana.current(t.f.player)==paid-12*upkeep,"The twelve-second coordination pays exactly twelve actual2%upkeep debits");
                h.assertTrue(source.isRemoved()&&source.visualNodes().isEmpty()&&AbilityCooldowns.isOnCooldown(t.f.player,"huntersgates",ARMAGEDDON),
                        "All finite shots retire without a free persistent formation or cleared cooldown");
                t.close();h.succeed();
            });
        });
    }
}
