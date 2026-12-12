package com.huntersandgates.test;
import com.huntersandgates.families.spirit_arsenal.PowerArmamentEntity;
import com.huntersandgates.families.fire.PowerMarks;
import com.huntersandgates.families.fire.PowerFieldEntity;

import com.google.gson.GsonBuilder;
import com.huntersandgates.entity.*;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.power.*;
import com.huntersandgates.test.monarch.MonarchQualificationFixture;
import com.huntersandgates.test.monarch.MonarchLineageFixture;
import com.huntersandgates.test.monarch.MonarchMaterialFixture;
import com.huntersandgates.test.monarch.MonarchRouteFixture;
import com.huntersandgates.monarch.MonarchTechniques;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.policy.PowerPolicyServer;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.entity.HunterEntity;

/** Every retained identifier gets real class/job gameplay or explicit registered-runtime retirement rejection. */
@GameTestHolder("huntersgates")
public final class FamilyKitGameTests {
    /** Optional native adapter boundary retained for the society branch's focused fixtures. */
    public interface ManagedFixture extends AutoCloseable {
        HunterEntity hunter();LivingEntity target();void reset();void beforeCast(PowerCatalog.Ability ability);void verifyPayment(PowerCatalog.Ability ability);void close();
    }
    private static final Map<String,Set<String>> PLAYERS=new LinkedHashMap<>(),NPCS=new LinkedHashMap<>();
    private static final Map<String,Map<String,Object>> PLAYER_CLASS_ADMISSION=new LinkedHashMap<>(),NPC_CLASS_ADMISSION=new LinkedHashMap<>();
    private static final Map<String,Map<String,Object>> PLAYER_RETIRED_DENIED=new LinkedHashMap<>(),NPC_RETIRED_DENIED=new LinkedHashMap<>();
    private static final Map<LivingEntity,Float> DAMAGE=new WeakHashMap<>();
    private static final Set<String> NPC_AUTHORITY_DENIED=new LinkedHashSet<>();
    private static final Map<String,String> PLAYER_NATIVE_QUALIFICATION_DENIED=new LinkedHashMap<>();
    private static final Map<String,Map<String,Object>> PLAYER_MONARCH_QUALIFICATIONS=new LinkedHashMap<>();
    private static final Map<String,Map<String,Object>> PLAYER_LINEAGE_FIXTURES=new LinkedHashMap<>(),NPC_LINEAGE_FIXTURES=new LinkedHashMap<>();
    private static final Map<String,Map<String,Object>> PLAYER_MATERIAL_FIXTURES=new LinkedHashMap<>(),NPC_MATERIAL_FIXTURES=new LinkedHashMap<>();
    private static final Map<String,Map<String,Object>> PLAYER_ROUTE_FIXTURES=new LinkedHashMap<>(),NPC_ROUTE_FIXTURES=new LinkedHashMap<>();
    private static boolean listening;
    private FamilyKitGameTests() {}
    private static com.huntersandgates.monarch.MonarchRoster.Definition requiredClassJob(PowerCatalog.Ability ability){
        if(com.huntersandgates.classes.HunterRole.forSkill(ability.id()).isPresent())return null;
        return com.huntersandgates.monarch.MonarchRoster.definitions().stream()
                .filter(job->com.huntersandgates.classes.HunterAdvancements.supports(job,ability)).findFirst().orElse(null);
    }
    private static boolean classOrJobTechnique(PowerCatalog.Ability ability){
        return com.huntersandgates.classes.HunterRole.forSkill(ability.id()).isPresent()||requiredClassJob(ability)!=null;
    }
    private static boolean usesMovementLane(PowerCatalog.Ability ability){
        return ability.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.TELEPORT||s.type()==PowerCatalog.Operator.PORTAL
                ||s.type()==PowerCatalog.Operator.DASH||s.type()==PowerCatalog.Operator.CONTROL&&s.text("mode","").equals("blink_strike"));
    }
    @GameTestGenerator public static Collection<TestFunction> kits(){
        if(!listening){NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,LivingIncomingDamageEvent.class,e->DAMAGE.put(e.getEntity(),e.getAmount()));listening=true;}
        List<TestFunction> tests=new ArrayList<>();int index=0;
        for(var family:PowerCatalog.get().enabledFamilies()){
            String batch="family_wave_"+(index++/6),id=family.id();
            boolean monarchKit=PowerCatalog.get().abilities().values().stream().anyMatch(a->a.family().equals(id)&&requiredClassJob(a)!=null);
            boolean opposing=PowerCatalog.get().abilities().values().stream().filter(a->a.family().equals(id))
                    .anyMatch(com.huntersandgates.test.extensions.FamilyGameTestProbes::opposingPlayers);
            boolean large=PowerCatalog.get().abilities().values().stream().filter(a->a.family().equals(id)).flatMap(a->a.steps().stream()).anyMatch(s->s.integer("node_count",0)>0);
            boolean movement=PowerCatalog.get().abilities().values().stream().filter(a->a.family().equals(id)).anyMatch(FamilyKitGameTests::usesMovementLane);
            // Successful GameTests discard every non-player inside their own
            // bounds. Reserve the whole pursuit lane so a neighbouring test's
            // cleanup cannot remove this trial's paid native caster or target.
            String template=large||movement?"huntersgates:formation_arena":"huntersgates:empty";
            int deadline=150+PowerCatalog.get().abilities().values().stream().filter(a->a.family().equals(id))
                    .mapToInt(a->Math.max(a.steps().stream().mapToInt(s->s.integer("charge_ticks",0)+22).max().orElse(40),
                            com.huntersandgates.test.extensions.FamilyGameTestProbes.observationBudget(a))+30
                            +com.huntersandgates.test.extensions.FamilyGameTestProbes.preparationBudget(a)).sum();
            // Actual native unique claims cannot be shared by parallel player/NPC fixture actors.
            // Separate these complete trials; the production limit is never relaxed for test coverage.
            tests.add(new TestFunction(monarchKit?"monarch_family_player_"+id:opposing?PvpBatchFixture.ENABLED_BATCH:batch,"huntersgates:family_player_"+id,template,deadline+(opposing?70:0),large?4:0,true,h->new Trial(h,id,false).start()));
            if(net.neoforged.fml.ModList.get().isLoaded("hunter_society"))tests.add(new TestFunction(monarchKit?"monarch_family_npc_"+id:batch,"huntersgates:family_npc_"+id,template,deadline,large?4:0,true,h->new Trial(h,id,true).start()));
        }
        return tests;
    }
    private static final class Trial {
        final GameTestHelper h;final String family;final boolean npc;final List<PowerCatalog.Ability> kit;
        TestHunters fixture;LivingEntity actor,target;TestHunters enemy;
        ManagedFamilyFixture managed;
        SansReconstructionObservation reconstructionObservation;
        int preparedTeleport=-1;
        int movementRetries;
        int preparedField=-1;
        final boolean large,opposing;boolean closed;int cleanupIndex=-1;
        Runnable abilityCleanup=()->{};PvpBatchFixture.Registration registration;
        MonarchQualificationFixture.Scope monarchQualification;boolean defenseReduced;
        MonarchLineageFixture.Scope lineageQualification;
        MonarchMaterialFixture.Scope materialFixture;
        MonarchRouteFixture.Scope routeFixture;
        double nativeLevel;String nativeRank,nativeClass;Vec3 start,targetStart;float beforeHealth,beforeTarget;int beforeRepair;double beforeAttack,beforeSpeed,beforeArmor,beforeScale,beforeAttackSpeed;
        Trial(GameTestHelper h,String family,boolean npc){this.h=h;this.family=family;this.npc=npc;kit=PowerCatalog.get().abilities().values().stream().filter(a->a.family().equals(family)&&(npc?!a.tier().equals("authority")&&!PowerEvolution.playerOnly(a):!MonarchTechniques.npcOnly(a.id()))).toList();large=kit.stream().flatMap(a->a.steps().stream()).anyMatch(s->s.integer("node_count",0)>0);opposing=!npc&&kit.stream().anyMatch(com.huntersandgates.test.extensions.FamilyGameTestProbes::opposingPlayers);}
        void start(){
            registration=PvpBatchFixture.observe(h,opposing,this::close);
            (npc?NPCS:PLAYERS).computeIfAbsent(family,key->new LinkedHashSet<>());
            fixture=opposing?TestHunters.opposing(h):TestHunters.awakened(h);
            if(npc){
                managed=new ManagedFamilyFixture(h,PowerFamily.fromId(family).orElseThrow());
                var hunter=managed.hunter;actor=hunter;managed.target.discard();place(actor,3.5,1.5);
                if(PowerCatalog.get().families().get(family).authorityEligible()){
                    h.assertTrue(!PowerEngine.castNpc(hunter,PowerCatalog.get().abilities().get(family+"_authority")),"Mastery alone must not grant NPC Authority");NPC_AUTHORITY_DENIED.add(family);
                }
            }else{
                actor=fixture.player;if(opposing)fixture.observeNativePresences();
                place(actor,large?8.5:3.5,large?8.5:1.5);actor.setNoGravity(true);
                if(!opposing){h.getLevel().addNewPlayer(fixture.player);for(int i=0;i<61;i++)fixture.player.tick();}
                fixture.state().Intelligence=100;
                PowerProfiles.ensureAwakening(fixture.player);
            }
            if(opposing){
                enemy=TestHunters.opposing(h);enemy.observeNativePresences();target=enemy.player;
                place(target,large?8.5:3.5,large?13.5:4.5);target.setNoGravity(true);
                h.assertTrue(NativeHunterAccess.isAwakened(actor)&&NativeHunterAccess.isAwakened(target)
                        &&!fixture.player.isCreative()&&!enemy.player.isCreative(),"Opposing fixtures are genuinely logged-in awakened survival players");
            }else if(family.equals("copy")||family.equals("ability_theft")){
                if(npc){
                    enemy=TestHunters.awakened(h);target=enemy.player;h.getLevel().addNewPlayer(enemy.player);
                    net.solocraft.api.hunter.HunterClassRegistry.assign(enemy.player,net.solocraft.api.hunter.HunterClassRegistry.COMBAT_MAGE);
                    PowerProfiles.ensureAwakening(enemy.player);
                    for(int i=0;i<61;i++)enemy.player.tick();
                    actor.getPersistentData().putInt("slr_hunter_defense_cd",100);actor.invulnerableTime=0;
                    h.assertTrue(actor.hurt(actor.damageSources().playerAttack(enemy.player),1),"A genuine hostile player hit establishes native retaliation");
                }else{
                var type=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("sololeveling:hunter"));
                var opponent=(HunterEntity)type.create(h.getLevel());opponent.setNoAi(true);opponent.setNoGravity(true);opponent.getPersistentData().putString("huntersgates_family_v1","fire");NpcPowerProfiles.ensure(opponent);target=opponent;
                h.getLevel().addFreshEntity(target);
                }place(target,3.5,4.5);
            }else{target=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(3,2,5));((Mob)target).setNoAi(true);target.setNoGravity(true);}
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);target.setHealth(500);target.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD));
            if(actor instanceof HunterEntity hunter)hunter.setTarget(target);
            if(opposing)later(65,()->{if(!closed){h.assertTrue(NativeHunterAccess.isValidTarget(actor,target),family+" logged-in opponents must pass native PvP validation after real spawn grace");run(0);}});
            else{h.assertTrue(NativeHunterAccess.isValidTarget(actor,target),family+" fixture must respect native target validation");run(0);}
        }
        void place(LivingEntity entity,double x,double z){var origin=h.absolutePos(BlockPos.ZERO);entity.setPos(origin.getX()+x,origin.getY()+2,origin.getZ()+z);entity.setYRot(0);entity.setXRot(0);}
        void reset(){
            defenseReduced=false;
            if(actor instanceof ServerPlayer p){PowerCombat.clear(p);fixture.state().MP=HunterMana.maximum(p);}else managed.reset();
            for(var e:h.getLevel().getEntitiesOfClass(PowerConstructEntity.class,actor.getBoundingBox().inflate(40),e->e.ownedBy(actor)))e.discard();
            for(var e:h.getLevel().getEntitiesOfClass(PowerDecoyEntity.class,actor.getBoundingBox().inflate(40),e->e.ownerId().equals(actor.getUUID())))e.discard();
            place(actor,large?8.5:3.5,large?8.5:1.5);place(target,large?8.5:3.5,large?13.5:4.5);actor.setDeltaMovement(Vec3.ZERO);target.setDeltaMovement(Vec3.ZERO);target.setHealth(target.getMaxHealth());if(!opposing){target.invulnerableTime=0;actor.invulnerableTime=0;}
            actor.removeAllEffects();target.removeAllEffects();actor.setHealth(Math.max(1,actor.getMaxHealth()*.5f));actor.clearFire();target.clearFire();
            var blade=new ItemStack(Items.IRON_SWORD);blade.setDamageValue(100);actor.setItemInHand(InteractionHand.MAIN_HAND,blade);
            if(actor instanceof HunterEntity hunter)hunter.setTarget(target);
        }
        void run(int index){
            if(closed||h.testInfo.isDone())return;
            if(index>=kit.size()){close();writeEvidence();h.succeed();return;}
            try{
                if(preparedField!=index)reset();else{actor.setHealth(Math.max(1,actor.getMaxHealth()*.5f));target.setHealth(target.getMaxHealth());}
                var ability=kit.get(index);
                if(!classOrJobTechnique(ability)){
                    cleanupAbility();verifyRetiredClassTechnique(ability);run(index+1);return;
                }
                if(family.equals("poison")){
                    var expected=ability.id().equals(MonarchTechniques.PLAGUE_DOMAIN)?EntityType.PILLAGER:EntityType.HUSK;
                    if(target.getType()!=expected){
                        target.discard();target=h.spawnWithNoFreeWill(expected,new BlockPos(3,2,5));
                        ((Mob)target).setNoAi(true);target.setNoGravity(true);place(target,large?8.5:3.5,large?13.5:4.5);
                        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);target.setHealth(500);
                        target.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD));
                        if(actor instanceof HunterEntity hunter)hunter.setTarget(target);
                    }
                }
                if(cleanupIndex!=index){
                    cleanupAbility();cleanupIndex=index;prepareClassAdmission(ability);
                    abilityCleanup=com.huntersandgates.test.extensions.FamilyGameTestProbes.cleanupScope(context(ability));
                    if(ability.id().equals(MonarchTechniques.PLAGUE_DOMAIN)){
                        // Isolate actual infection from autonomous close-range melee
                        // and its real hurt window; keep native AI and immunity intact.
                        var terrain=new LinkedHashMap<BlockPos,net.minecraft.world.level.block.state.BlockState>();
                        for(var at:List.of(actor.blockPosition(),actor.blockPosition().above())){
                            terrain.put(at,h.getLevel().getBlockState(at));
                            h.getLevel().setBlockAndUpdate(at,Blocks.COBWEB.defaultBlockState());
                        }
                        var previousCleanup=abilityCleanup;
                        abilityCleanup=()->PvpBatchFixture.cleanupAll(()->terrain.forEach((at,state)->h.getLevel().setBlockAndUpdate(at,state)),previousCleanup);
                        place(target,large?8.5:3.5,large?13.5:6.5);
                        h.assertTrue(actor.distanceTo(target)>4&&actor.distanceToSqr(target)<49
                                        &&PowerCombat.hasLoadedLineOfSight(actor,target),
                                "The actual infection witness is visible and inside the field, outside ordinary melee");
                    }
                }
                boolean warmTransfer=ability.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.FIELD_ACTION&&s.text("mode","").equals("warmth_transfer"));
                boolean arsenalRecall=ability.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.FORMATION&&s.text("behavior","").equals("arsenal_recall"));
                if((warmTransfer||arsenalRecall)&&preparedField!=index){
                    var preparation=PowerCatalog.get().abilities().get(warmTransfer?"fire_crown_of_embers":"arsenal_citadel");
                    if(npc)h.assertTrue(PowerEngine.castNpc((HunterEntity)actor,preparation),"A real paid native cast prepares an owned warm zone");
                    else{fixture.state().MP=HunterMana.maximum(actor);HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId(preparation.id()).name());}
                    preparedField=index;later(110,()->run(index));return;
                }
                if(npc&&usesMovementLane(ability)){
                    boolean rangerSlipstream="wind_2".equals(ability.id());
                    int distance=Math.max(14,(int)ability.steps().stream().filter(s->s.type()==PowerCatalog.Operator.TELEPORT||s.type()==PowerCatalog.Operator.PORTAL).mapToDouble(s->s.number("range",6)+4).max().orElse(14));
                    boolean dashImpact=ability.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.DASH)
                            &&ability.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.AREA_ATTACK);
                    if(dashImpact)distance=(int)(ability.steps().stream().filter(s->s.type()==PowerCatalog.Operator.DASH).mapToDouble(s->s.number("range",7)).sum()
                            +ability.steps().stream().filter(s->s.type()==PowerCatalog.Operator.AREA_ATTACK).mapToDouble(s->s.number("radius",5)).min().orElse(5)-1);
                    // Fourteen blocks is already the Ranger's native firing
                    // distance, where HOLD_DISTANCE is legitimate and cannot
                    // fund Slipstream. A nearby controlled threat instead asks
                    // the original owner for a real retreat, with floor behind
                    // the actor and on both native lateral choices.
                    if(rangerSlipstream)distance=6;
                    double actorX=rangerSlipstream?12.5:3.5,laneZ=rangerSlipstream?15.5:1.5;
                    int minX=rangerSlipstream?2:0,maxX=rangerSlipstream?24:distance+5;
                    int minZ=rangerSlipstream?11:1,maxZ=rangerSlipstream?20:1;
                    h.assertTrue(h.getBounds().contains(h.absoluteVec(new Vec3(minX+.5,1.5,minZ+.5)))
                                    &&h.getBounds().contains(h.absoluteVec(new Vec3(maxX+.5,5.5,maxZ+.5))),
                            "The complete native movement lane must fit its allocated GameTest arena: "+ability.id());
                    // Stay inside this test column; a long Z path crosses the
                    // next row's real GameTest block and correctly fails LOS.
                    for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++){
                        h.setBlock(new BlockPos(x,1,z),Blocks.STONE);
                        for(int y=2;y<=5;y++)h.setBlock(new BlockPos(x,y,z),Blocks.AIR);
                    }
                    // Place both participants on the same supported lane even
                    // when a large kit normally starts at (8.5,8.5).
                    place(actor,actorX,laneZ);actor.setDeltaMovement(Vec3.ZERO);
                    place(target,actorX+distance,laneZ);
                    h.assertTrue(Math.abs(actor.distanceTo(target)-distance)<.01,
                            "The native movement fixture preserves its authored approach distance");
                    if(preparedTeleport!=index){preparedTeleport=index;later(2,()->run(index));return;}
                }
                if(ability.steps().stream().anyMatch(s->s.integer("cleanse",0)>0))actor.addEffect(new MobEffectInstance(MobEffects.POISON,200),actor);
                if(!npc){
                    fixture.state().Player=monarchQualification!=null||ability.tier().equals("authority");
                    fixture.state().Level=Math.max(monarchQualification!=null?100:1,PowerEvolution.minimumLevel(ability));fixture.state().prevLevel=fixture.state().Level;
                    if(MonarchQualificationFixture.supports(ability.id())&&monarchQualification==null){
                        monarchQualification=MonarchQualificationFixture.prepare(fixture.player,ability.id());
                        PLAYER_MONARCH_QUALIFICATIONS.put(ability.id(),monarchQualification.evidence());
                    }
                    if(MonarchQualificationFixture.supports(ability.id()))PLAYER_MONARCH_QUALIFICATIONS.put(ability.id(),monarchQualification.evidence());
                    PowerProfiles.ensureAwakening(fixture.player);fixture.state().Mana=HunterMana.maximum(actor);fixture.state().MP=fixture.state().Mana;
                    net.solocraft.util.CooldownManager.set(fixture.player,"mana_refresh",12000);
                    nativeLevel=fixture.state().Level;nativeRank=NativeHunterAccess.rank(actor);nativeClass=NativeHunterAccess.hunterClass(actor).toString();
                }
                if(npc)qualifyNativeMonarch(ability);
                if(lineageQualification==null&&MonarchTechniques.requiredIdentity(ability.id()).isPresent()){
                    lineageQualification=MonarchLineageFixture.prepare(actor,ability.id());
                    var lineage=lineageQualification.evidence();
                    if(lineage.get("certificate_ids") instanceof List<?> ids&&!ids.isEmpty())
                        (npc?NPC_LINEAGE_FIXTURES:PLAYER_LINEAGE_FIXTURES).put(ability.id(),lineage);
                }
                if(materialFixture==null)materialFixture=MonarchMaterialFixture.prepare(actor,fixture.player,ability.id());
                if(routeFixture==null){
                    routeFixture=MonarchRouteFixture.prepare(actor,ability.id());
                    if(routeFixture.active())h.getLevel().setBlockAndUpdate(actor.blockPosition().below(),Blocks.STONE.defaultBlockState());
                }
                AbilityCooldowns.clear(actor,"huntersgates",ability.id());AbilityCooldowns.clear(actor,"huntersgates","npc_cast_interval");
                if(!npc&&unavailableNativeQualification(ability)){
                    verifyUnavailableNativeQualification(ability);cleanupAbility();run(index+1);return;
                }
                if(!opposing&&ability.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.COPY&&s.text("mode","").equals("replay"))){
                    var capture=PowerCatalog.get().abilities().get(family+"_1");PowerEngine.execute(actor,capture);
                }
                if(!opposing&&ability.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.KINETIC_RELEASE)){
                    if(npc)managed.nativeBlock(target,6);else{
                    PowerRuntime.activate(actor,"fixture_kinetic_brace",new PowerCatalog.Step(PowerCatalog.Operator.BARRIER,Map.of("mode",new com.google.gson.JsonPrimitive("kinetic_guard"),"capacity",new com.google.gson.JsonPrimitive(4))));
                    actor.hurt(actor.damageSources().mobAttack(target),6);actor.invulnerableTime=0;
                    }
                    h.assertTrue(PowerCombat.kineticEnergy(actor)>0,"Kinetic fixture must absorb an actual reduced hit");
                }
                var prerequisites=com.huntersandgates.test.extensions.FamilyGameTestProbes.prerequisites(ability);
                if(prerequisites.isEmpty()){
                    com.huntersandgates.test.extensions.FamilyGameTestProbes.beforePreparation(context(ability));
                    castPrepared(index,ability,false);
                }
                else{
                    // Independent fixture admission occurs once before the first paid cast.
                    // Never refill mana/fatigue or clear cadence between prerequisites.
                    if(!npc)for(var prerequisite:prerequisites)
                        AbilityCooldowns.clear(actor,"huntersgates",prerequisite.abilityId());
                    com.huntersandgates.test.extensions.FamilyPrerequisiteRunner.run(context(ability),prerequisites,
                            candidate->!npc||managed.prepareForAbility(candidate,target),
                            ()->castPrepared(index,ability,true),this::close);
                }
            }catch(Throwable error){failCase(error);}
        }
        com.huntersandgates.test.extensions.FamilyGameTestProbe.Context context(PowerCatalog.Ability ability){
            return new com.huntersandgates.test.extensions.FamilyGameTestProbe.Context(h,actor,target,ability,npc);
        }
        void prepareClassAdmission(PowerCatalog.Ability ability){
            var role=com.huntersandgates.classes.HunterRole.forSkill(ability.id());
            if(role.isPresent()){
                if(npc)managed.nativeClass(role.get());
                else h.assertTrue(net.solocraft.api.hunter.HunterClassRegistry.assign(fixture.player,
                        net.solocraft.api.hunter.HunterClassRegistry.byId(ResourceLocation.parse(role.get().nativeId())).orElseThrow()),
                        "The original native registry assigns the explicit disposable class fixture");
            }
            var job=requiredClassJob(ability);
            if(!npc&&job!=null){
                monarchQualification=MonarchQualificationFixture.prepareJob(fixture.player,job.id());
                var portfolio=com.huntersandgates.progression.PowerProgression.get(fixture.player).orElseThrow();
                var progress=portfolio.families().get(family);
                h.assertTrue(portfolio.families().keySet().equals(job.supportedFamilies())
                                &&com.huntersandgates.classes.HunterAdvancements.definition(fixture.player).filter(job::equals).isPresent(),
                        "The actual native job owns exactly its own research groups");
                if(progress==null){
                    // This stable Sans catalogue ID is an explicit Shadow
                    // Exchange adapter. Its native owner cannot acquire Sans
                    // research merely because the matrix is grouped by family.
                    h.assertTrue(ability.id().equals(com.huntersandgates.families.sans.SansDimensionalRoutes.ID)
                                    &&job.id().equals("shadow")&&!portfolio.owns("sans"),
                            "Only the exact native Shadow route may cross the catalogue family boundary");
                }else{
                    var next=portfolio.progress(family,progress.preserveLegacy(com.huntersandgates.policy.PowerMastery.TRANSCENDENT,progress.legacyAbilities()));
                    if(!next.equals(portfolio))h.assertTrue(com.huntersandgates.progression.PowerProgression.updatePlayer(fixture.player,portfolio.revision(),next),
                            "Explicit synthetic advanced research isolates mechanics after genuine native job selection; this is not an earning playthrough");
                }
            }
            if(!npc){PowerProfiles.ensureAwakening(fixture.player);h.assertTrue(!fixture.player.hasData(PowerProfiles.FAMILY),
                    "Native class/job fixtures create no independent family assignment");}
        }
        void recordClassAdmission(PowerCatalog.Ability ability){
            h.assertTrue(PowerCombat.canUseAbility(actor,ability.id()),"Successful gameplay retains its current native class/job authority");
            var role=com.huntersandgates.classes.HunterClassAccess.role(actor).orElseThrow();
            var job=com.huntersandgates.classes.HunterAdvancements.definition(actor);
            var owner=npc?com.huntersandgates.society.SocietyPowerAccess.identity((HunterEntity)actor).orElseThrow():actor.getUUID();
            (npc?NPC_CLASS_ADMISSION:PLAYER_CLASS_ADMISSION).put(ability.id(),Map.of(
                    "kind",com.huntersandgates.classes.HunterRole.forSkill(ability.id()).isPresent()?"ordinary_class":"guarded_native_job",
                    "native_class",role.nativeId(),"native_job",job.map(com.huntersandgates.monarch.MonarchRoster.Definition::id).orElse(""),
                    "native_vessel",job.map(com.huntersandgates.monarch.MonarchRoster.Definition::nativeVesselId).orElse(""),
                    "native_claim_confirmed",job.isPresent(),"owner_uuid",owner.toString(),"progression_playthrough",false));
        }
        void verifyRetiredClassTechnique(PowerCatalog.Ability ability){
            h.assertTrue(!classOrJobTechnique(ability)&&!PowerCombat.canUseAbility(actor,ability.id()),
                    "A retained definition cannot authorize a technique outside every current class/job: "+ability.id());
            var role=com.huntersandgates.classes.HunterClassAccess.role(actor).orElseThrow();
            h.assertTrue(com.huntersandgates.classes.HunterAdvancements.definition(actor).isEmpty(),
                    "Retired-class rejection fixture carries no unrelated rare-job permission");
            if(!npc)NativeHunterAccess.learn(fixture.player,PowerAbilities.byId(ability.id()).name());
            var variables=npc?null:fixture.state().serializeNBT(fixture.player.registryAccess()).copy();
            double mana=npc?0:HunterMana.current(actor);
            int cooldown=AbilityCooldowns.remainingTicks(actor,"huntersgates",ability.id());
            var at=actor.position();float health=actor.getHealth(),targetHealth=target.getHealth();
            int constructs=PowerCombat.activeConstructs(actor);
            Runnable denial=()->{
                if(npc)h.assertTrue(!PowerEngine.castNpc((HunterEntity)actor,ability),"Actual native NPC runtime rejects the retired class technique");
                else{
                    h.assertTrue(NativeHunterAccess.hasLearned(actor,PowerAbilities.byId(ability.id()).name()),"A deliberately stale native learned name cannot supply permission");
                    HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId(ability.id()).name());
                    h.assertTrue(!PowerEngine.execute(actor,ability),"Direct execution also rejects the retired definition");
                }
            };
            if(npc)managed.deniedWithoutPayment(denial);else denial.run();
            h.assertTrue(AbilityCooldowns.remainingTicks(actor,"huntersgates",ability.id())==cooldown
                            &&(npc||HunterMana.current(actor)==mana&&variables.equals(fixture.state().serializeNBT(fixture.player.registryAccess())))
                            &&actor.position().equals(at)&&actor.getHealth()==health&&target.getHealth()==targetHealth
                            &&PowerCombat.activeConstructs(actor)==constructs,
                    "Retirement rejection preserves resources, cooldowns, native class/progress, position, health and actual owned effects: "+ability.id());
            (npc?NPC_RETIRED_DENIED:PLAYER_RETIRED_DENIED).put(ability.id(),Map.of("native_class",role.nativeId(),"native_job","",
                    "registered_runtime_denied",true,"resource_unchanged",true,"cooldown_unchanged",true,
                    "native_state_unchanged",true,"no_effects",true));
        }
        void qualifyNativeMonarch(PowerCatalog.Ability ability){
            var job=requiredClassJob(ability);if(job==null)return;
            var marker=PowerCatalog.get().abilities().get(MonarchTechniques.abilityIds(job.id()).getFirst());
            if(!job.id().equals("judgment")){managed.qualifyMonarch(marker);return;}
            // Judgment is an explicit native-NPC capability, while the default
            // restricted Sans family excludes future NPC acquisition. Declare
            // that isolated fixture precondition only during real enrollment;
            // every paid cast runs after the exact original policy is restored.
            var server=h.getLevel().getServer();var original=PowerPolicyServer.policy(server);
            var families=new LinkedHashMap<>(original.families());var old=families.get(family);
            h.assertTrue(!old.reservePlayer(),"The isolated Judgment fixture cannot replace a player-reserved family");
            families.put(family,new PowerPolicy.FamilyRule(PowerPolicy.Availability.SHARED,old.rarity(),old.playerWeight(),old.npcWeight(),true,old.reservePlayer(),old.npcMastery()));
            var temporary=new PowerPolicy(families,original.playerPools(),original.npcPools(),original.npcMastery(),original.playerStart(),original.monarchs());
            try{
                PowerPolicyServer.update(server,PowerPolicyServer.revision(server),temporary);
                h.assertTrue(PowerPolicyServer.policy(server).equals(temporary),"Scoped Judgment family admission must commit through the real world owner");
                managed.qualifyMonarch(marker);
            }finally{
                PowerPolicyServer.update(server,PowerPolicyServer.revision(server),original);
                h.assertTrue(PowerPolicyServer.policy(server).equals(original),"The exact prior family policy must be restored before any Judgment cast");
            }
        }
        boolean unavailableNativeQualification(PowerCatalog.Ability ability){
            if(!ability.family().equals("sans"))return false;
            if(com.huntersandgates.families.sans.ranged.RangedUtilityRules.mode(ability.id()).isPresent()){
                h.assertTrue(PowerPolicyServer.healthy(fixture.player.server)&&PowerPolicyServer.sansRangedVersion(fixture.player.server)==0,
                        "The legacy matrix must retain its actual healthy unadopted world for new utility denials");
                h.assertTrue(!com.huntersandgates.families.sans.ranged.RangedUtilityPlanning.available(fixture.player,ability)
                                &&!com.huntersandgates.families.sans.ranged.RangedLearningEligibility.automaticLearningAllowed(fixture.player,ability),
                        "A legacy native Job and mastery cannot enable or automatically learn an adopted-only utility");
                return true;
            }
            return com.huntersandgates.families.sans.SansRoadmapRules.requiresTrueAuthority(ability.id())
                    &&!com.huntersandgates.families.sans.SansQualification.trueAuthority(fixture.player)
                    ||com.huntersandgates.families.sans.SansRoadmapRules.requiresGodQualification(ability.id())
                    &&!com.huntersandgates.families.sans.SansQualification.godQualified(fixture.player)
                    ||ability.id().equals(com.huntersandgates.families.sans.SansDimensionalRoutes.ID)
                    &&!com.huntersandgates.families.sans.SansDimensionalRoutes.nativeAuthorized(fixture.player);
        }
        void verifyUnavailableNativeQualification(PowerCatalog.Ability ability){
            var player=fixture.player;var nativeAbility=PowerAbilities.byId(ability.id());
            // A retained learned skill is deliberately insufficient. This seeds
            // only learned-state fixture data, never attunement, a job or God rank.
            NativeHunterAccess.learn(player,nativeAbility.name());
            h.assertTrue(NativeHunterAccess.hasLearned(player,nativeAbility.name()),"The unavailable-stage fixture retains its native learned root");
            double mana=HunterMana.current(player);var at=player.position();float health=player.getHealth();
            var nativeState=fixture.state().serializeNBT(player.registryAccess());int constructs=PowerCombat.activeConstructs(player);
            h.assertTrue(!PowerEvolution.canUse(player,ability),"Actual native qualification gate must deny "+ability.id());
            var commits=new ArrayList<NativeCastCommits.Receipt>();
            h.assertTrue(HunterAbilityRegistry.byName(nativeAbility.name()).isPresent(),"Unavailable root must exist in the actual native registry");
            try(var watch=NativeCastCommits.observe(player,20,()->true,commits::add).orElseThrow()){
                HunterAbilityRegistry.cast(player,nativeAbility.name());
            }
            h.assertTrue(commits.isEmpty(),"Unavailable qualification cannot commit a native cast: "+ability.id());
            h.assertTrue(HunterMana.current(player)==mana&&player.getHealth()==health&&player.position().equals(at),
                    "A denied native-stage cast cannot spend resources or move the player: "+ability.id());
            h.assertTrue(!AbilityCooldowns.isOnCooldown(player,"huntersgates",ability.id()),"Denied qualification cannot start a cooldown: "+ability.id());
            h.assertTrue(fixture.state().Level==nativeLevel&&NativeHunterAccess.rank(player).equals(nativeRank)
                    &&NativeHunterAccess.hunterClass(player).toString().equals(nativeClass),"Denied roots preserve actual native level, rank and class");
            h.assertTrue(nativeState.equals(fixture.state().serializeNBT(player.registryAccess()))&&PowerCombat.activeConstructs(player)==constructs,
                    "Denied roots preserve every original native variable and owned effect: "+ability.id());
            PLAYER_NATIVE_QUALIFICATION_DENIED.put(ability.id(),
                    com.huntersandgates.families.sans.ranged.RangedUtilityRules.mode(ability.id()).isPresent()?"native adopted ranged utility unavailable in legacy fixture"
                    :ability.id().equals(com.huntersandgates.families.sans.SansDimensionalRoutes.ID)?"native discovered route unavailable in fixture"
                    :com.huntersandgates.families.sans.SansRoadmapRules.requiresGodQualification(ability.id())?"native God qualification unavailable":"native true Authority qualification unavailable");
        }
        void castPrepared(int index,PowerCatalog.Ability ability,boolean preservePrerequisites){
            if(closed||h.testInfo.isDone())return;
            try{
                if((npc&&!managed.prepareForAbility(ability,target))||(preservePrerequisites&&!com.huntersandgates.test.extensions.FamilyPrerequisiteRunner.nativeReady(context(ability),ability))){
                    h.assertTrue(++movementRetries<=(preservePrerequisites?20:10),"Native cast window must become available: "+ability.id()+(npc?managed.diagnostic(ability.id()):""));
                    // Setup already ran. Retry the native window without resetting
                    // geometry/resources or repeating a family preparation hook.
                    later(6,()->castPrepared(index,ability,preservePrerequisites));return;
                }
                movementRetries=0;
                com.huntersandgates.test.extensions.FamilyGameTestProbes.beforeCast(context(ability));
                if(routeFixture!=null)routeFixture.beforeCast();
                // Capture final controlled geometry/state after setup. No AI tick
                // occurs between this hook, observation and the native action.
                start=actor.position();targetStart=target.position();beforeHealth=actor.getHealth();beforeTarget=target.getHealth();beforeRepair=actor.getMainHandItem().getDamageValue();
                beforeAttack=value(Attributes.ATTACK_DAMAGE);beforeSpeed=value(Attributes.MOVEMENT_SPEED);beforeArmor=value(Attributes.ARMOR);beforeScale=value(Attributes.SCALE);beforeAttackSpeed=value(Attributes.ATTACK_SPEED);
                double mana=npc?0:HunterMana.current(actor);
                reconstructionObservation=SansReconstructionObservation.start(context(ability));
                var extensionEvidence=com.huntersandgates.test.extensions.FamilyGameTestProbes.capture(
                        new com.huntersandgates.test.extensions.FamilyGameTestProbe.Context(h,actor,target,ability,npc));
                if(ability.id().equals(MonarchTechniques.PLAGUE_DOMAIN))observePlague("before_cast");
                boolean performed;
                if(npc)performed=PowerEngine.castNpc((HunterEntity)actor,ability);
                else{h.assertTrue(NativeHunterAccess.hasLearned(actor,PowerAbilities.byId(ability.id()).name()),"Native skill must be learned before cast: "+ability.id());HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId(ability.id()).name());performed=AbilityCooldowns.isOnCooldown(actor,"huntersgates",ability.id());}
                h.assertTrue(performed,"Real family cast failed: "+ability.id()+(npc?managed.diagnostic(ability.id()):""));
                if(materialFixture!=null&&materialFixture.supplied()){
                    materialFixture.verifySpent();
                    (npc?NPC_MATERIAL_FIXTURES:PLAYER_MATERIAL_FIXTURES).put(ability.id(),materialFixture.evidence());
                }
                if(routeFixture!=null&&routeFixture.active()){
                    routeFixture.verifyPlaced();
                    (npc?NPC_ROUTE_FIXTURES:PLAYER_ROUTE_FIXTURES).put(ability.id(),routeFixture.evidence());
                }
                h.assertTrue(npc?managed.cooldown(ability.id()):AbilityCooldowns.isOnCooldown(actor,"huntersgates",ability.id()),"Native cooldown missing: "+ability.id());
                if(npc)h.assertTrue(managed.fatigue()>0,"Successful native NPC cast pays its existing fatigue: "+ability.id());
                if(!npc)h.assertTrue(HunterMana.current(actor)<mana,"Native survival mana must be spent exactly through the existing registry: "+ability.id()+"; actionLocked="+com.huntersandgates.integration.EpicFightGuardBridge.isActionLocked(fixture.player)+"; targetRange="+actor.distanceTo(target)+"; targetValid="+NativeHunterAccess.isValidTarget(actor,target)+"; targetInvulnerability="+target.invulnerableTime+"; targetHealth="+target.getHealth());
                if(ability.id().equals(MonarchTechniques.PLAGUE_DOMAIN))observePlague("after_cast");
                trigger(ability);
                if(extensionEvidence!=null)extensionEvidence.afterCast();
                if(reconstructionObservation!=null)reconstructionObservation.afterCast();
                if(ability.id().equals(com.huntersandgates.families.sans.SkeletalCataclysmRules.ID)){
                    // The aimed centre is an intentional safe gap. Move the controlled
                    // opponent into a real, already marked first-wave cell; never
                    // create synthetic damage or change the production hit geometry.
                    var fields=h.getLevel().getEntitiesOfClass(PowerFormationEntity.class,
                            actor.getBoundingBox().inflate(32),f->f.ownedBy(actor)&&f.sourceAbility().equals(ability.id()));
                    h.assertTrue(fields.size()==1,"Cataclysm must allocate one actual controller");
                    var first=fields.getFirst().visualNodes().subList(0,8).stream()
                            .filter(n->n.enabled()&&n.length()==0).findFirst().orElseThrow();
                    target.setPos(first.position().x,first.position().y,first.position().z);
                    target.setDeltaMovement(Vec3.ZERO);
                }
                if(ability.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.BONE_FIELD&&s.text("bone_pattern","").equals("blue"))){
                    int activation=ability.steps().stream().mapToInt(s->s.integer("charge_ticks",0)+2).max().orElse(1);
                    later(activation,()->{
                        if(target instanceof Mob mob)mob.getMoveControl().setWantedPosition(target.getX()+.65,target.getY(),target.getZ(),1);
                        target.move(MoverType.SELF,new Vec3(.65,0,0));
                    });
                }
                if(ability.steps().stream().anyMatch(s->java.util.Set.of("shield","counter","absolute_judgment").contains(s.text("behavior",""))
                        ||s.type()==PowerCatalog.Operator.FIELD&&s.text("mode","").equals("firebreak")
                        ||s.type()==PowerCatalog.Operator.FORMATION&&s.text("behavior","").equals("armament")&&java.util.Set.of("guard","parry","escort","citadel","dominion").contains(s.text("mode","")))){
                    int activation=ability.steps().stream().mapToInt(s->s.integer("charge_ticks",0)+1).max().orElse(1);
                    later(activation,()->{
                        if(npc)actor.getPersistentData().putInt("slr_hunter_defense_cd",72000);
                        var arrow=new net.minecraft.world.entity.projectile.Arrow(EntityType.ARROW,h.getLevel());arrow.setOwner(target);arrow.setNoGravity(true);
                        Vec3 direction=target.getEyePosition().subtract(actor.getEyePosition()).normalize();arrow.setPos(actor.getEyePosition().add(direction.scale(3)));arrow.setDeltaMovement(direction.scale(-1));
                        h.assertTrue(h.getLevel().addFreshEntity(arrow),"A real hostile projectile enters the defensive formation trial");
                    });
                }
                int observation=ability.steps().stream().anyMatch(s->s.integer("node_count",0)>0)?ability.steps().stream().mapToInt(s->s.integer("charge_ticks",0)+10).max().orElse(30):30;
                if(extensionEvidence!=null)observation=Math.max(observation,extensionEvidence.observationTicks());
                // Advancing the next ability can add native scheduled work while
                // this callback is being visited. Validate its original outcome
                // once before advancing; a replay must not inspect reset state.
                boolean[] verified={false};
                later(observation,()->{if(closed||verified[0])return;try{if(extensionEvidence!=null)extensionEvidence.verify();verify(ability,extensionEvidence!=null);recordClassAdmission(ability);verified[0]=true;(npc?NPCS:PLAYERS).computeIfAbsent(family,k->new LinkedHashSet<>()).add(ability.id());cleanupAbility();run(index+1);}catch(Throwable error){failCase(error);}});
            }catch(Throwable error){failCase(error);}
        }
        void observePlague(String phase){
            org.slf4j.LoggerFactory.getLogger(FamilyKitGameTests.class).info("HG_PLAGUE_STATE phase={} tick={} npc={} hp={} before={} hurt={} fire={} poison={} affectable={} distance={} active={} domains={} actualIncoming={} actor={} target={}",
                    phase,h.getLevel().getGameTime(),npc,target.getHealth(),beforeTarget,target.invulnerableTime,target.isOnFire(),target.hasEffect(MobEffects.POISON),target.canBeAffected(new MobEffectInstance(MobEffects.POISON,40)),actor.distanceTo(target),PowerRuntime.activeCount(actor),PowerRuntime.activeTechniques(actor,PowerCatalog.Operator.DOMAIN),DAMAGE.get(target),actor.position(),target.position());
        }
        double value(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute){var a=actor.getAttribute(attribute);return a==null?0:a.getValue();}
        void trigger(PowerCatalog.Ability ability){
            if(opposing)return; // Family probes supply genuine paid opponent actions; no synthetic hurt/retaliation in PvP cases.
            for(var spec:ability.steps()){
                if(spec.type()==PowerCatalog.Operator.COUNTER){target.invulnerableTime=0;DAMAGE.remove(target);target.hurt(actor.damageSources().mobAttack(actor),4);h.assertTrue(DAMAGE.getOrDefault(target,0f)>4,"Charged counter must augment an actual melee damage event");}
                if(spec.type()==PowerCatalog.Operator.REVIVE){actor.invulnerableTime=0;actor.hurt(actor.damageSources().genericKill(),10000);h.assertTrue(actor.isAlive()&&actor.getHealth()>0,"Rebirth must cancel real lethal damage");}
                if(spec.type()==PowerCatalog.Operator.PHASE){h.assertTrue(actor.noPhysics,"Phase must change actual collision state");actor.move(MoverType.SELF,new Vec3(0,0,1));}
                if(spec.type()==PowerCatalog.Operator.BARRIER||spec.type()==PowerCatalog.Operator.AUTOMATIC_DEFENSE){
                    if(npc)actor.getPersistentData().putInt("slr_hunter_defense_cd",72000);
                    boolean emergency=spec.text("mode","").equals("emergency_shortcut");
                    boolean reduced=false;for(int attempt=0;attempt<(emergency?1:16);attempt++){actor.setHealth(emergency?2:actor.getMaxHealth());actor.invulnerableTime=0;DAMAGE.remove(actor);actor.hurt(actor.damageSources().mobAttack(target),8);reduced|=DAMAGE.getOrDefault(actor,8f)<8;}
                    defenseReduced|=reduced;
                    if(!spec.text("mode","").equals("reflect_projectiles")&&!spec.text("mode","").equals("infinity"))h.assertTrue(reduced,"Defense must reduce a real incoming hit: "+ability.id());
                }
                if(spec.type()==PowerCatalog.Operator.COPY&&!spec.text("mode","").equals("replay")){
                    h.assertTrue(PowerOperations.hasCapturedTechnique(actor),"Capture stores a policy-eligible reviewed technique; canonical replay is tested separately");
                }
            }
        }
        void verify(PowerCatalog.Ability ability,boolean familyProbeVerified){
            boolean evidence=false;
            for(var spec:ability.steps()){
                evidence|=switch(spec.type()){
                    case PROJECTILE,CHAIN,KINETIC_RELEASE,AREA_ATTACK -> target.getHealth()<beforeTarget;
                    case FORMATION -> spec.text("behavior","").equals("arsenal_recall")
                            ?!h.getLevel().getEntitiesOfClass(PowerArmamentEntity.class,actor.getBoundingBox().inflate(64),f->f.ownedBy(actor)&&f.recalls()>0).isEmpty()
                            :spec.text("behavior","").equals("armament")&&java.util.Set.of("guard","parry","escort","citadel").contains(spec.text("mode",""))
                                ?!h.getLevel().getEntitiesOfClass(PowerArmamentEntity.class,actor.getBoundingBox().inflate(64),f->f.ownedBy(actor)&&f.interceptions()>0).isEmpty()
                                :target.getHealth()<beforeTarget;
                    case BEAM -> spec.text("behavior","offense").equals("shield")
                            ?!h.getLevel().getEntitiesOfClass(PowerFormationEntity.class,actor.getBoundingBox().inflate(24),f->f.ownedBy(actor)&&f.interceptions()>0).isEmpty()
                            :target.getHealth()<beforeTarget;
                    case BONE_FIELD -> spec.text("behavior","offense").equals("shield")
                            ?!h.getLevel().getEntitiesOfClass(PowerFormationEntity.class,actor.getBoundingBox().inflate(24),f->f.ownedBy(actor)&&f.interceptions()>0).isEmpty()
                            :target.getHealth()<beforeTarget||target.getAttribute(Attributes.MOVEMENT_SPEED).getValue()<.001;
                    case FIELD -> spec.text("mode","").equals("firebreak")?!h.getLevel().getEntitiesOfClass(PowerFieldEntity.class,actor.getBoundingBox().inflate(24),f->f.ownedBy(actor)&&f.interceptions()>0).isEmpty():target.getHealth()<beforeTarget;
                    case FIELD_ACTION -> spec.text("mode","").equals("kindle")?PowerMarks.has(actor,target,"fire"):actor.getHealth()>beforeHealth;
                    case DOMAIN -> ability.id().equals(MonarchTechniques.PLAGUE_DOMAIN)
                            ?target.hasEffect(MobEffects.POISON)&&target.getHealth()<beforeTarget
                            :spec.text("mode","").equals("soul_dominion")
                            ?PowerOperations.controlled(target,"soul_dominion")&&target.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(ResourceLocation.fromNamespaceAndPath("huntersgates","sans_dominion_control"))!=null
                            :target.getHealth()<beforeTarget||PowerOperations.suppressed(target)||target.getActiveEffects().size()>0||target instanceof Mob mob&&mob.isNoAi();
                    case BUFF,TRANSFORMATION -> value(Attributes.ATTACK_DAMAGE)!=beforeAttack||value(Attributes.MOVEMENT_SPEED)!=beforeSpeed||value(Attributes.ARMOR)!=beforeArmor||value(Attributes.SCALE)!=beforeScale||value(Attributes.ATTACK_SPEED)!=beforeAttackSpeed;
                    case AURA,HEAL -> ability.id().equals("monarch_creation_workshop")
                             ?actor.getMainHandItem().getDamageValue()<beforeRepair
                             :ability.id().equals("sans_skeletal_reconstruction")
                             ?actor.getHealth()>beforeHealth
                             :actor.getHealth()>beforeHealth||!actor.hasEffect(MobEffects.POISON);
                    case REPAIR -> actor.getMainHandItem().getDamageValue()<beforeRepair;
                    case TELEPORT,DASH,PORTAL,PHASE -> actor.position().distanceToSqr(start)>.1;
                    case ANCHOR -> ability.id().equals("monarch_void_route")
                            ?(npc?NPC_ROUTE_FIXTURES:PLAYER_ROUTE_FIXTURES).containsKey(ability.id())
                            :PowerOperations.activeCount(actor)>0;
                    case SUMMON -> h.getLevel().getEntitiesOfClass(LivingEntity.class,actor.getBoundingBox().inflate(20),t->t.getPersistentData().getString("huntersgates_summoner").equals(actor.getUUID().toString())).size()>0&&target.getHealth()<beforeTarget||spec.text("mode","").equals("healer")&&actor.getHealth()>beforeHealth;
                    case CONTROL,DEBUFF -> target.getHealth()<beforeTarget||!target.getActiveEffects().isEmpty()||PowerOperations.suppressed(target)
                            ||target.position().distanceToSqr(targetStart)>.01||PowerOperations.controlled(target,spec.text("mode",""))
                            ||target.getAttribute(Attributes.MOVEMENT_SPEED).getValue()<.001;
                    case DECOY -> h.getLevel().getEntitiesOfClass(PowerDecoyEntity.class,actor.getBoundingBox().inflate(10),e->e.ownerId().equals(actor.getUUID())).size()>0;
                    case COPY -> spec.text("mode","").equals("replay")?target.getHealth()<beforeTarget:PowerOperations.hasCapturedTechnique(actor);
                    case BARRIER,AUTOMATIC_DEFENSE -> ability.id().equals(com.huntersandgates.monarch.MonarchTechniques.IRON_REBUKE)
                            ?defenseReduced // The finite reserve may be exhausted by the real sixteen-hit trial.
                            :DAMAGE.getOrDefault(actor,8f)<8||PowerRuntime.activeCount(actor)>0||PowerOperations.activeCount(actor)>0;
                    case COUNTER -> target.getHealth()<beforeTarget;
                    case REVIVE -> actor.isAlive()&&actor.getHealth()>0;
                    case EXTENSION -> familyProbeVerified;
                };
            }
            var reconstruction=reconstructionObservation;reconstructionObservation=null;
            if(reconstruction!=null)reconstruction.finish(evidence);
            if(ability.id().equals(MonarchTechniques.PLAGUE_DOMAIN))observePlague("verify");
            h.assertTrue(evidence,"No functional gameplay outcome for "+ability.id()+(ability.id().equals(MonarchTechniques.PLAGUE_DOMAIN)
                    ?"; hp="+target.getHealth()+" before="+beforeTarget+" hurt="+target.invulnerableTime+" fire="+target.isOnFire()+" poison="+target.hasEffect(MobEffects.POISON)+" distance="+actor.distanceTo(target)
                    :npc?managed.diagnostic(ability.id()):""));
            if(!npc){h.assertTrue(fixture.state().Level==nativeLevel&&NativeHunterAccess.rank(actor).equals(nativeRank)&&NativeHunterAccess.hunterClass(actor).toString().equals(nativeClass),"Power changed native progression: "+ability.id());}
        }
        void cleanupAbility(){
            var reconstruction=reconstructionObservation;reconstructionObservation=null;
            var cleanup=abilityCleanup;abilityCleanup=()->{};
            var qualification=monarchQualification;monarchQualification=null;
            var lineage=lineageQualification;lineageQualification=null;
            var materials=materialFixture;materialFixture=null;
            var routes=routeFixture;routeFixture=null;
            PvpBatchFixture.cleanupAll(()->{if(reconstruction!=null)reconstruction.close();},cleanup,()->{if(routes!=null)routes.close();},()->{if(materials!=null)materials.close();},()->{if(lineage!=null)lineage.close();},()->{if(qualification!=null)qualification.close();});
        }
        /** Preserve the original failure and every cleanup failure in this
         * case's native result; an AssertionError must not kill the full server. */
        void failCase(Throwable failure){
            try{close();}catch(Throwable cleanup){if(cleanup!=failure)failure.addSuppressed(cleanup);}
            h.testInfo.fail(failure);
        }
        void later(int ticks,Runnable action){
            h.runAfterDelay(ticks,()->{
                if(closed||h.testInfo.isDone())return;
                try{action.run();}catch(Throwable failure){failCase(failure);}
            });
        }
        void close(){
            if(closed)return;closed=true;
            try{PvpBatchFixture.cleanupAll(this::cleanupAbility,
                    ()->{if(actor!=null)PowerCombat.clear(actor);},()->{if(actor!=null)actor.discard();},
                    ()->{if(target!=null)PowerCombat.clear(target);},()->{if(target!=null)target.discard();},
                    ()->{if(managed!=null)managed.close();},()->{if(enemy!=null)enemy.close();},()->{if(fixture!=null)fixture.close();});}
            finally{if(registration!=null)registration.close();}
        }
    }
    private static void writeEvidence(){
        try{var result=new LinkedHashMap<String,Object>();result.put("schema",2);result.put("character_system","native_hunter_classes_v1");result.put("source_commit",System.getenv().getOrDefault("GITHUB_SHA","local"));result.put("catalog_sha256",PowerCatalog.fingerprint());result.put("players",PLAYERS);result.put("npcs",NPCS);result.put("class_admission",Map.of("players",PLAYER_CLASS_ADMISSION,"npcs",NPC_CLASS_ADMISSION));result.put("retired_class_denied",Map.of("players",PLAYER_RETIRED_DENIED,"npcs",NPC_RETIRED_DENIED));result.put("npc_authority_denied",NPC_AUTHORITY_DENIED);result.put("player_native_qualification_denied",PLAYER_NATIVE_QUALIFICATION_DENIED);result.put("player_monarch_qualification_fixtures",PLAYER_MONARCH_QUALIFICATIONS);result.put("player_lineage_fixtures",PLAYER_LINEAGE_FIXTURES);result.put("npc_lineage_fixtures",NPC_LINEAGE_FIXTURES);result.put("player_material_fixtures",PLAYER_MATERIAL_FIXTURES);result.put("npc_material_fixtures",NPC_MATERIAL_FIXTURES);result.put("player_route_fixtures",PLAYER_ROUTE_FIXTURES);result.put("npc_route_fixtures",NPC_ROUTE_FIXTURES);result.put("npc_only_capabilities",npcOnlyCapabilities());Files.writeString(Path.of("family-evidence.json"),new GsonBuilder().setPrettyPrinting().create().toJson(result));}
        catch(java.io.IOException e){throw new IllegalStateException("Cannot write family gameplay evidence",e);}
    }
    private static Map<String,Map<String,String>> npcOnlyCapabilities(){
        var result=new LinkedHashMap<String,Map<String,String>>();
        for(var ability:PowerCatalog.get().abilities().values())if(MonarchTechniques.npcOnly(ability.id()))
            result.put(ability.id(),Map.of("actor_scope","npc_only","native_player_owner","sololeveling:ashborn"));
        return Map.copyOf(result);
    }
}
