package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.classes.HunterAdvancements;
import com.huntersandgates.monarch.MonarchEndgameQualification;
import com.huntersandgates.monarch.god.NativeGodQualification;
import com.huntersandgates.monarch.god.gametest.NativeGodCompatibilityProbe;
import com.huntersandgates.monarch.god.gametest.NativeGodCompatibilityProbe.Route;
import com.huntersandgates.platform.*;
import com.huntersandgates.power.*;
import com.nexshey.huntersociety.compat.DungeonExpansionCompatibility;
import com.nexshey.huntersociety.gate.GateEntryManager;
import fr.saruki.slrdungeons.api.DungeonRank;
import fr.saruki.slrdungeons.compat.solocraft.GateOpener;
import fr.saruki.slrdungeons.config.SlrGameRules;
import fr.saruki.slrdungeons.dungeon.DivineAltars;
import fr.saruki.slrdungeons.entity.mob.DungeonMobEntity;
import fr.saruki.slrdungeons.progress.GodDominion;
import fr.saruki.slrdungeons.progress.MonarchIdentity;
import java.nio.file.*;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.solocraft.api.*;
import net.solocraft.api.skill.*;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.dungeon.runtime.*;
import net.solocraft.entity.DatapackGateEntity;

/** The same earned Divine actor enters a separate, genuinely generated GOD
 * encounter through public input. No identity, ward, statistics, mana, health,
 * outcome, death or qualification is supplied. Positive evidence qualifies
 * protected combat routes; it does not claim a God victory or loot acquisition. */
final class NativeSharedMonarchGodContinuation implements AutoCloseable {
    private static final ResourceLocation DUNGEON=ResourceLocation.parse("slrdungeons:the_absolute_being");
    private static final ResourceLocation LAIR=ResourceLocation.parse("slrdungeons:the_absolute_being_lair");
    private static final ResourceLocation BOSS=ResourceLocation.parse("slrdungeons:that_which_made_them");
    private static final int MAX_TICKS=6000,MAX_PATH_CELLS=4096,MAX_CHUNKS=64;
    private final GameTestHelper h;
    private final ServerPlayer p;
    private final ServerLevel home;
    private final String identity,attackRoot,manifestationRoot;
    private final MonarchEndgameQualification.EarnedGod parent;
    private final Set<DungeonMobEntity> originals=Collections.newSetFromMap(new IdentityHashMap<>());
    private final Map<ChunkPos,Boolean> priorForced=new LinkedHashMap<>();
    private final Consumer<EntityJoinLevelEvent> joined=this::joined;
    private final List<Map<String,Object>> paidInputs=new ArrayList<>();
    private final ArrayDeque<Walking.Point> route=new ArrayDeque<>();
    private final List<Walking.Region> walkingRegions=new ArrayList<>();
    private final Set<Route> required;
    private DatapackGateEntity gate;
    private ServerLevel dungeon;
    private DungeonInstanceSavedData.Instance instance;
    private DungeonInstanceSavedData.PlacedRoom room;
    private DungeonInstanceSavedData.EncounterState encounter;
    private DungeonMobEntity boss;
    private NativeGodCompatibilityProbe probe;
    private int age,phase,phaseAt,lastMelee=-40,lastCast=-40,lastPlan=-40;
    private int lairRegion=-1,walkingInputs,walkingPlans,walkingPrefixes;
    private String walkingStatus="not_started";
    private float initialHealth,initialMaximum;
    private boolean closed,paidLeaseRejected,written;
    private Map<String,Object> contextualReceipt;
    private TrialSupplyInputs provisions;
    private int lastProvision=-100;

    NativeSharedMonarchGodContinuation(GameTestHelper h,ServerPlayer player){
        this.h=h;p=player;home=p.server.overworld();
        identity=HunterAdvancements.definition(p).orElseThrow().id();
        parent=MonarchEndgameQualification.earnedGod(p).orElseThrow();
        h.assertTrue(p.serverLevel()==home&&parent.current(p)&&NativeGodQualification.earned(p),
                "Only the same physically returned original Divine owner starts donor GOD combat");
        attackRoot=switch(identity){
            case "destruction"->"monarch_destruction_breath";case "frost"->"monarch_frost_domain";
            case "evolution"->"monarch_evolution_pack";case "plague"->"monarch_plague_domain";
            case "iron_body"->"monarch_iron_manifestation";case "creation"->"monarch_creation_construct";
            case "void"->"monarch_void_domain";
            default->throw new IllegalArgumentException("Original shared Monarch required");
        };
        manifestationRoot="monarch_"+(identity.equals("iron_body")?"iron":identity)+"_manifestation";
        required=identity.equals("frost")?Set.of(Route.NATIVE_MELEE,Route.PAID_MONARCH,Route.FROST_GUARDIAN)
                :identity.equals("iron_body")?Set.of(Route.NATIVE_MELEE,Route.PAID_MANIFESTATION_MELEE)
                :Set.of(Route.NATIVE_MELEE,Route.PAID_MONARCH);
        NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class,joined);
    }

    boolean tick(){
        h.assertTrue(!closed&&++age<=MAX_TICKS,"Protected donor GOD component exceeded its finite budget: "+status());
        h.assertTrue(p.isAlive()&&!p.isRemoved()&&!p.isCreative()&&!p.isSpectator()&&!p.isInvulnerable()&&!p.noPhysics
                        &&!HunterMana.isFree(p)&&p.server.getPlayerList().getPlayer(p.getUUID())==p,
                "The original vulnerable Survival owner survives without refill or replacement: "+status());
        if(contextual()){
            if(age==1){
                NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class,raidObserver);
                observingImpacts=true;
            }
            if(age==1||age<=240&&age%10==0||phase==0&&age%100==0)
                System.out.println("HG_CHALLENGE_APPROACH "+status()+" max_hp="+p.getMaxHealth()
                        +" armor="+p.getArmorValue()+" food="+p.getFoodData().getFoodLevel()
                        +" world_tick="+p.serverLevel().getGameTime()+" fall="+p.fallDistance+" floor="+p.onGround());
        }
        if(age%200==0)System.out.println("HG_SHARED_GOD_PROGRESS "+status());
        if(phase==0){
            if(contextual()){
                if(provisions==null)provisions=new TrialSupplyInputs(h,p,()->phase==0&&!closed&&parent.current(p)
                        &&!com.huntersandgates.monarch.MonarchAuthorityTrials.ownsReturn(p));
                if(!provisions.settled(age))return false;
                if(!com.huntersandgates.assessment.GateCombatReadiness.prepared(p.getHealth(),p.getMaxHealth(),
                        com.huntersandgates.integration.NativeHunterAccess.mana(p),
                        com.huntersandgates.integration.NativeHunterAccess.maxMana(p),p.getFoodData().getFoodLevel())){
                    int food=p.getFoodData().getFoodLevel();
                    if("1".equals(System.getenv("HG_ALPHA21_FIELD_BALANCE"))&&(age==1||age%100==0)){
                        var items=new java.util.TreeMap<String,Integer>();
                        for(int slot=0;slot<p.getInventory().getContainerSize();slot++){
                            var stack=p.getInventory().getItem(slot);
                            if(!stack.isEmpty())items.merge(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(),
                                    stack.getCount(),Integer::sum);
                        }
                        System.out.println("HG_FIELD_RESOURCES age="+age+" food="+food+" hp="+p.getHealth()
                                +" native_gold="+p.getCapability(net.solocraft.network.SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow().golds+" owned="+items);
                    }
                    if(provisions.fieldDue(age,age-lastProvision)){
                        lastProvision=age;
                        provisions.tryInput(food);
                        if(!provisions.settled(age))return false;
                    }
                    h.assertTrue(age<1200,"Native recovery required before discretionary solo challenge: "+status()
                            +" max_hp="+p.getMaxHealth()+" food="+food+" saturation="+p.getFoodData().getSaturationLevel()
                            +" available="+provisions.hasInput(food)+" shop="+provisions.shop());
                    return false;
                }
                // After Divine the previous attempt met a guard only 262 ticks
                // after a paid 300-tick Rebuke. Rest on the original world clock
                // before committing to a new raid. Never adjust native deadlines.
                if("1".equals(System.getenv("HG_ALPHA21_FIELD_BALANCE"))){
                    int guard=AbilityCooldowns.remainingTicks(p,"huntersgates","monarch_iron_rebuke");
                    int form=AbilityCooldowns.remainingTicks(p,"huntersgates","monarch_iron_manifestation");
                    if(age==1||age%20==0||guard==0&&form==0)
                        System.out.println("HG_FIELD_PREP age="+age+" tick="+p.server.getTickCount()
                                +" rebuke="+guard+" form="+form+" mana="+HunterMana.current(p)+" hp="+p.getHealth());
                    h.assertTrue(guard>=0&&form>=0&&age<1200,"Original paid defenses must recover before the field test");
                    if(guard>0||form>0)return false;
                }
                openContextual();
            }else open();
            next();return false;
        }
        if(phase==1){
            h.assertTrue(age-phaseAt<1800,"Original public GOD entry must finish within its native bound: "+status());
            if(p.serverLevel()==home||p.isChangingDimension()||!DatapackDungeonGateHandler.isGenerated(gate))return false;
            dungeon=p.serverLevel();if(!parent.current(p)||!NativeGodQualification.earned(p))return false;
            String id=p.getPersistentData().getString("slr_dungeon_instance");if(id.isBlank())return false;
            instance=DungeonInstanceSavedData.get(p.server).getInstance(UUID.fromString(id)).orElseThrow();
            h.assertTrue(instance.dungeonId().equals(DUNGEON)&&instance.dimension().equals(dungeon.dimension())
                            &&!instance.completed()&&instance.participants().equals(Set.of(p.getUUID()))
                            &&id.equals(gate.getPersistentData().getString("slr_datapack_gate_instance")),
                    "Actual public entry creates this original solo GOD instance");
            var rooms=instance.rooms().stream().filter(r->r.roomId().equals(LAIR.toString())).toList();
            h.assertTrue(rooms.size()==1,"The donor generates one authored GOD boss room");room=rooms.getFirst();
            var encounters=instance.encounters().stream().filter(e->e.boss()
                    &&e.markers().stream().anyMatch(m->room.bounds().contains(m.position()))).toList();
            h.assertTrue(encounters.size()==1&&encounters.getFirst().markers().size()==1,"One original boss encounter and marker");
            encounter=encounters.getFirst();
            for(var placed:instance.rooms()){
                if(placed.equals(room))lairRegion=walkingRegions.size();
                walkingRegions.add(new Walking.Region(bounds(placed.bounds()),false));
            }
            for(var connection:instance.carvedConnections())walkingRegions.add(new Walking.Region(bounds(connection),true));
            h.assertTrue(lairRegion>=0&&walkingRegions.size()<=256,
                    "Walking reads a bounded original room and carved-connection inventory");
            for(int x=room.bounds().min().getX()>>4;x<=room.bounds().max().getX()>>4;x++)
                for(int z=room.bounds().min().getZ()>>4;z<=room.bounds().max().getZ()>>4;z++)force(x,z);
            next();return false;
        }
        h.assertTrue(parent.current(p)&&NativeGodQualification.earned(p)&&p.serverLevel()==dungeon,
                "Native dimension custody retains the exact earned Divine parent");
        if(phase==2){
            h.assertTrue(age-phaseAt<2400,"Original GOD activation and supported approach must finish: "+status());
            if(contextual()&&"1".equals(System.getenv("HG_ALPHA21_FIELD_BALANCE"))&&defendApproach())return false;
            if(!encounter.activated()||encounter.trackedMobs().isEmpty()){
                walk(Vec3.atBottomCenterOf(encounter.markers().getFirst().position()),null);return false;
            }
            h.assertTrue(encounter.trackedMobs().size()==1,"One original GOD body is tracked");
            Entity current=dungeon.getEntity(encounter.trackedMobs().iterator().next());if(current==null)return false;
            h.assertTrue(current instanceof DungeonMobEntity&&BuiltInRegistries.ENTITY_TYPE.getKey(current.getType()).equals(BOSS),
                    "The genuine donor encounter spawns That Which Made Them");
            boss=(DungeonMobEntity)current;
            h.assertTrue(originals.contains(boss)&&boss.isAlive()&&!boss.isRemoved()&&!boss.isNoAi()&&!boss.noPhysics
                            &&boss.getPersistentData().getBoolean(DungeonMobLevelAdapter.RUNTIME_SPAWN_TAG)
                            &&instance.id().toString().equals(boss.getPersistentData().getString(DungeonMobLevelAdapter.INSTANCE_TAG))
                            &&encounter.key().equals(boss.getPersistentData().getString(DungeonMobLevelAdapter.ENCOUNTER_TAG))
                            &&encounter.markers().getFirst().id().equals(boss.getPersistentData().getString(DungeonMobLevelAdapter.MARKER_TAG)),
                    "The observed native factory body preserves exact instance, encounter and marker lineage");
            if(!p.hasLineOfSight(boss)||!p.canInteractWithEntity(boss,0)){walk(boss.position(),boss);return false;}
            if(DivineAltars.isOpen(boss))return false;
            h.assertTrue(boss.getHealth()==boss.getMaxHealth()&&dungeon.getGameRules().getBoolean(SlrGameRules.GOD_INVINCIBLE)
                            &&GodDominion.isDivine(boss)&&!MonarchIdentity.complete(p)
                            &&!GodDominion.wieldsDivineBlade(p.damageSources().playerAttack(p)),
                    "The untouched full-health God has no Shadow, Blade or open-altar exception");
            initialHealth=boss.getHealth();initialMaximum=boss.getMaxHealth();
            probe=new NativeGodCompatibilityProbe(h,p,boss);probe.rejectPublicScopes();next();return false;
        }
        h.assertTrue(boss.isAlive()&&dungeon.getEntity(boss.getUUID())==boss&&encounter.trackedMobs().contains(boss.getUUID())
                        &&Float.compare(boss.getMaxHealth(),initialMaximum)==0
                        &&dungeon.getGameRules().getBoolean(SlrGameRules.GOD_INVINCIBLE),
                "Positive routes retain the original live God body, maximum health and donor protection");
        if(DivineAltars.isOpen(boss))return false;
        face(boss.getEyePosition());
        if(!p.hasLineOfSight(boss)||!p.canInteractWithEntity(boss,0)){walk(boss.position(),boss);return false;}
        if(!positive(Route.NATIVE_MELEE)&&age-lastMelee>=24){p.attack(boss);lastMelee=age;return false;}
        if(!paidLeaseRejected){
            var original=probe.originalPaidManifestation(manifestationRoot);
            if(original!=null){probe.rejectPublicPaidLease(original);paidLeaseRejected=true;}else cast(manifestationRoot);
            return false;
        }
        if(required.contains(Route.PAID_MANIFESTATION_MELEE)&&!positive(Route.PAID_MANIFESTATION_MELEE)){
            if(probe.originalPaidManifestation(manifestationRoot)==null)cast(manifestationRoot);
            else if(age-lastMelee>=24){p.attack(boss);lastMelee=age;}
            return false;
        }
        if(required.contains(Route.PAID_MONARCH)&&(!positive(Route.PAID_MONARCH)
                ||paidInputs.stream().noneMatch(input->attackRoot.equals(input.get("ability"))))){cast(attackRoot);return false;}
        if(required.contains(Route.FROST_GUARDIAN)&&!positive(Route.FROST_GUARDIAN)){cast("monarch_frost_domain");return false;}
        write(probe.assertQualified(required));return true;
    }
    // Diagnostic S expedition only. Use a separate traversal object so
    // the original GOD phase, payments, ward checks and limits start clean.
    private static final ResourceLocation CITADEL=ResourceLocation.parse("slrdungeons:corrupted_celestial_citadel");
    private double initialLevel,initialXp,initialPoints,observedXp;
    private int raidHits,impactSamples,citadelRefusals;
    private boolean observingImpacts,measuringCitadel;
    private final Consumer<LivingDamageEvent.Post> raidObserver=this::observeRaidDamage;

    private void observeRaidDamage(LivingDamageEvent.Post event){
        if(closed||!observingImpacts||event.getEntity()!=p||impactSamples>=128)return;
        impactSamples++;
        var source=event.getSource();var attacker=source.getEntity();
        var row=new LinkedHashMap<String,Object>();
        row.put("actor",p.getStringUUID());row.put("age",age);row.put("tick",p.server.getTickCount());
        row.put("damage",event.getNewDamage());row.put("health",p.getHealth());row.put("kind",source.getMsgId());
        row.put("attacker",attacker==null?null:attacker.getStringUUID());
        row.put("type",attacker==null?null:BuiltInRegistries.ENTITY_TYPE.getKey(attacker.getType()).toString());
        row.put("tracked",attacker!=null&&witnessed.contains(attacker.getUUID()));
        row.put("walking",walkingStatus);row.put("contacts",raidHits);row.put("paid",paidInputs.size());
        if(attacker!=null){
            row.put("attacker_distance",p.distanceTo(attacker));
            row.put("attacker_visible",p.hasLineOfSight(attacker));
            if(attacker instanceof DungeonMobEntity seen&&PowerCombat.hasLoadedLineOfSight(p,seen)){
                row.put("visible_action",seen.currentAction());row.put("visible_sequence",seen.actionSequence());
            }
        }
        if(!measuringCitadel&&contextual()){
            row.put("phase",phase);row.put("world",p.serverLevel().dimension().location().toString());
            row.put("position",p.position());row.put("fall",p.fallDistance);row.put("supported",p.onGround());
            row.put("instance",instance==null?null:instance.id());
            row.put("direct",source.getDirectEntity()==null?null:BuiltInRegistries.ENTITY_TYPE.getKey(
                    source.getDirectEntity().getType()).toString());
            row.put("armor",p.getArmorValue());row.put("maximum",p.getMaxHealth());row.put("mana",HunterMana.current(p));
            row.put("boss",boss!=null&&boss==attacker);
            row.put("approach_payments",approachInputs.size());
            row.put("approach_swings",approachSwings);
            row.put("approach_hits",approachHits);
            row.put("lateral_steps",lateralSteps);
            if(phase==2&&"1".equals(System.getenv("HG_ALPHA21_FIELD_BALANCE"))
                    &&event.getNewDamage()>0&&p.isAlive()&&p.serverLevel()==dungeon
                    &&footing.hurt(age,point(p.position())))
                row.put("avoid_ground",p.position());
            // First incoming contact is real. Do not look up invisible actors,
            // read an attack plan, extend the window on pulses or dodge in the callback.
            if(phase==2&&"1".equals(System.getenv("HG_ALPHA21_FIELD_BALANCE"))
                    &&event.getNewDamage()>0&&p.isAlive()&&p.serverLevel()==dungeon
                    &&attacker instanceof net.minecraft.world.entity.Mob sourceMob
                    &&sourceMob.level()==dungeon&&sourceMob.isAlive()&&sourceMob==source.getDirectEntity()
                    &&dungeon.getEntity(sourceMob.getUUID())==sourceMob&&p.canAttack(sourceMob)
                    &&!p.isAlliedTo(sourceMob)&&PowerCombat.hasLoadedLineOfSight(p,sourceMob)
                    &&(observedBurst==null||age-observedBurst.start()>=40)){
                var cue=Walking.Burst.observe(age,point(p.position()),point(sourceMob.position()));
                if(cue!=null){observedBurst=cue;burstStarts++;}
            }
            row.put("burst_starts",burstStarts);row.put("burst_steps",burstSteps);
            row.put("original_damage",event.getOriginalDamage());
            row.put("pre_hit_snapshot",lastApproach);
        }
        System.out.println((!measuringCitadel&&contextual()?"HG_CHALLENGE_IMPACT ":"HG_CITADEL_IMPACT ")+new GsonBuilder().serializeNulls().create().toJson(row));
    }
    private boolean exitUsed;
    private final Set<UUID> witnessed=new HashSet<>();

    private void sample(String step){
        var state=p.getCapability(net.solocraft.network.SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow();
        if(age==1){initialLevel=state.Level;initialXp=state.Xp;initialPoints=state.SkillPoints;}
        double gain=8*(state.Level*state.Level-initialLevel*initialLevel)+state.Xp-initialXp;
        h.assertTrue(Double.isFinite(gain)&&state.Level>=initialLevel&&state.Level==Math.rint(state.Level)
                        &&state.Xp>=0&&state.SkillPoints==initialPoints+3*(state.Level-initialLevel)
                        &&gain>=observedXp-1e-6,"Original Citadel native XP and unspent point conservation");
        if(step!=null||Math.abs(gain-observedXp)>1e-6||age%200==0||age<=200&&age%20==0){
            var row=new LinkedHashMap<String,Object>();
            row.put("actor",p.getStringUUID());row.put("identity",identity);row.put("age",age);
            row.put("step",step==null?"observed":step);row.put("gate",gate==null?null:gate.getStringUUID());
            row.put("instance",instance==null?null:instance.id());row.put("health",p.getHealth());
            row.put("mana",HunterMana.current(p));row.put("level",state.Level);row.put("xp",state.Xp);
            row.put("points",state.SkillPoints);row.put("cumulative_native_xp_delta",gain);
            row.put("food",p.getFoodData().getFoodLevel());
            row.put("active_defenses",PowerRuntime.activeTechniques(p,PowerCatalog.Operator.TRANSFORMATION,
                    PowerCatalog.Operator.BARRIER,PowerCatalog.Operator.BUFF));
            row.put("observed_targets",witnessed.size());row.put("actual_contacts",raidHits);
            row.put("route",walkingStatus);row.put("walk_inputs",walkingInputs);
            System.out.println("HG_ALPHA21_CITADEL "+new GsonBuilder().serializeNulls().create().toJson(row));
        }
        observedXp=gain;
    }
    boolean tickCitadel(){
        h.assertTrue(!closed&&++age<=18000&&parent.current(p)&&NativeGodQualification.earned(p)
                        &&identity.equals("iron_body")&&p.isAlive()&&!p.isRemoved()
                        &&p.server.getPlayerList().getPlayer(p.getUUID())==p,
                "Same living Divine owner throughout the bounded actual Citadel run");
        if(age==1){
            NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class,raidObserver);
            observingImpacts=true;
        }
        measuringCitadel=true;
        sample(age==1?"before":null);
        if(phase==0){
            // Preparation uses time from this same raid. Keep the original
            // bank at age one and never refill a returned actor in the pilot.
            if(provisions==null)provisions=new TrialSupplyInputs(h,p,()->phase==0&&!closed&&parent.current(p)
                    &&gate==null&&!com.huntersandgates.monarch.MonarchAuthorityTrials.ownsReturn(p));
            if(!provisions.settled(age))return false;
            int food=p.getFoodData().getFoodLevel();
            if(provisions.fieldDue(age,age-lastProvision)){
                lastProvision=age;
                provisions.tryInput(food);
                if(!provisions.settled(age))return false;
            }
            boolean healing=com.huntersandgates.monarch.MonarchTrialPreparationRules.foodSupportsRecovery(
                    p.getFoodData().getFoodLevel(),home.getGameRules().getBoolean(
                            net.minecraft.world.level.GameRules.RULE_NATURAL_REGENERATION));
            boolean resting=age<600&&healing&&p.getHealth()<p.getMaxHealth();
            if(age==1||age%100==0||!resting){
                var items=new java.util.TreeMap<String,Integer>();
                for(int slot=0;slot<p.getInventory().getContainerSize();slot++){
                    var stack=p.getInventory().getItem(slot);
                    if(!stack.isEmpty())items.merge(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(),
                            stack.getCount(),Integer::sum);
                }
                System.out.println("HG_CITADEL_REST actor="+p.getUUID()+" age="+age+" resting="+resting
                        +" hp="+p.getHealth()+" max="+p.getMaxHealth()+" food="+p.getFoodData().getFoodLevel()
                        +" armor="+p.getArmorValue()+" shop="+provisions.shop()+" owned="+items);
            }
            if(resting)return false;
            var site=p.blockPosition().offset(1,0,1);var area=new AABB(site).inflate(4);
            h.assertTrue(home.getEntitiesOfClass(DatapackGateEntity.class,area).isEmpty()
                    &&GateOpener.openAt(home,site,0,CITADEL,DungeonRank.S),"Open shipped S Citadel");
            var gates=home.getEntitiesOfClass(DatapackGateEntity.class,area);
            h.assertTrue(gates.size()==1,"Exactly one original Citadel gate");gate=gates.getFirst();
            gate.mobInteract(p,InteractionHand.MAIN_HAND);
            var admission=GateEntryManager.buildSnapshot(p,gate,"");
            h.assertTrue(DungeonExpansionCompatibility.gateRank(gate)==6&&admission.getBoolean("soloAllowed")
                            &&admission.getBoolean("soloPowerRequirement"),
                    "Original S admission must succeed after Divine without a bypass: "+admission);
            GateEntryManager.handleAction(p,gate.getStringUUID(),"solo");
            h.assertTrue(p.getPersistentData().hasUUID("hs_active_gate")
                            &&gate.getUUID().equals(p.getPersistentData().getUUID("hs_active_gate")),
                    "Same participant owns this Society admission");
            next();return false;
        }
        if(phase==1){
            h.assertTrue(age-phaseAt<1800,"Citadel must generate through actual native entry");
            if(p.serverLevel()==home||p.isChangingDimension()||!DatapackDungeonGateHandler.isGenerated(gate))return false;
            dungeon=p.serverLevel();
            String id=p.getPersistentData().getString("slr_dungeon_instance");if(id.isBlank())return false;
            instance=DungeonInstanceSavedData.get(p.server).getInstance(UUID.fromString(id)).orElseThrow();
            h.assertTrue(instance.dungeonId().equals(CITADEL)&&instance.dimension().equals(dungeon.dimension())
                            &&!instance.completed()&&instance.participants().equals(Set.of(p.getUUID()))
                            &&id.equals(gate.getPersistentData().getString("slr_datapack_gate_instance"))
                            &&instance.rooms().size()>=9&&instance.rooms().size()<=12,
                    "Actual pinned Citadel instance, original room count and solo participant");
            for(var placed:instance.rooms())walkingRegions.add(new Walking.Region(bounds(placed.bounds()),false));
            for(var c:instance.carvedConnections())walkingRegions.add(new Walking.Region(bounds(c),true));
            h.assertTrue(walkingRegions.size()<=256&&instance.encounters().size()<=128,"Bounded Citadel geometry");
            sample("entered");next();return false;
        }
        if(p.isChangingDimension())return false;
        if(p.serverLevel()==home){
            h.assertTrue(exitUsed&&instance.completed()&&raidHits>0&&!paidInputs.isEmpty()&&walkingInputs>0,
                    "A real Citadel clear, paid combat, walking and portal interaction precede return");
            if(phase==2){next();return false;}
            if(age-phaseAt<20)return false;
            h.assertTrue(observedXp>0&&!p.getPersistentData().hasUUID("hs_active_gate"),
                    "Observed native XP gain and real participant release required after return");
            sample("returned");return true;
        }
        h.assertTrue(phase==2&&p.serverLevel()==dungeon,"Original Citadel dimension only");
        if(instance.completed()){
            var exits=dungeon.getEntitiesOfClass(net.solocraft.entity.Portal12Entity.class,
                    p.getBoundingBox().inflate(64),e->e.isAlive()&&!e.isRemoved());
            h.assertTrue(exits.size()<=1,"Unambiguous physical exit");if(exits.isEmpty())return false;
            var exit=exits.getFirst();
            if(!p.canInteractWithEntity(exit,0)||!p.hasLineOfSight(exit))walk(exit.position(),exit);
            else if(!exitUsed){face(exit.getEyePosition());exit.mobInteract(p,InteractionHand.MAIN_HAND);exitUsed=true;}
            return false;
        }
        net.minecraft.world.entity.Mob nearest=null,exposed=null;
        DungeonMobEntity reacting=null;
        var nearby=new ArrayList<Walking.Point>();
        for(var candidate:instance.encounters())for(var id:candidate.trackedMobs()){
            if(!(dungeon.getEntity(id) instanceof net.minecraft.world.entity.Mob body)||!body.isAlive()||body.isRemoved())continue;
            h.assertTrue(instance.id().toString().equals(body.getPersistentData().getString(DungeonMobLevelAdapter.INSTANCE_TAG))
                            &&body.getPersistentData().getBoolean(DungeonMobLevelAdapter.RUNTIME_SPAWN_TAG)
                            &&!body.isNoAi()&&!body.noPhysics,"Only actual active original Citadel enemies");
            witnessed.add(id);h.assertTrue(witnessed.size()<=256,"Bounded combat inventory");
            double distance=p.distanceToSqr(body);
            if(nearest==null||distance<p.distanceToSqr(nearest))nearest=body;
            // 16731986119 lost 104.49723 HP at 11.32 m to a visible
            // Sanctified Beam while walking straight into the next room.
            // Only the public animation can start a response. No target
            // prediction from hidden server timers or impact callbacks.
            if(distance<=18*18&&!body.isInvisible()&&p.canAttack(body)&&!p.isAlliedTo(body)
                    &&PowerCombat.hasLoadedLineOfSight(p,body)){
                if(distance<=64&&nearby.size()<=16)nearby.add(point(body.position()));
                if(body instanceof DungeonMobEntity seen){
                    int elapsed=warnings.observe(body.getUUID(),seen.actionSequence(),age);
                    if(Walking.citadelCue(seen.currentAction(),elapsed,distance)
                            &&(reacting==null||distance<p.distanceToSqr(reacting)))reacting=seen;
                }
            }
            // A closer body behind a partition cannot hide an exposed attacker.
            if(distance<=32*32&&(exposed==null||distance<p.distanceToSqr(exposed))&&p.hasLineOfSight(body))exposed=body;
        }
        if(nearest!=null){
            if(reacting!=null&&PowerCombat.hasLoadedBlockSupport(dungeon,p)){
                var at=point(p.position());var enemy=point(reacting.position());
                var shape=box(p.getBoundingBox().move(p.position().scale(-1)));
                double lift=Math.min(.6,Math.max(0,p.maxUpStep()));
                var terrain=walkingTerrain(dungeon,p);
                Predicate<Walking.Point> allowed=pos->walkingRegions.stream().anyMatch(r->r.bounds().contains(pos));
                var away=Walking.citadelClose(reacting.currentAction())
                        ?Walking.withdraw(at,enemy,nearby,shape,lift,terrain,allowed)
                        :Walking.evadeSpecial(reacting.currentAction(),at,enemy,nearby,shape,lift,terrain,allowed);
                if(publicSignals<128){
                    publicSignals++;
                    System.out.println("HG_CITADEL_CUE age="+age+" id="+reacting.getUUID()
                            +" action="+reacting.currentAction()+" seq="+reacting.actionSequence()
                            +" range="+p.distanceTo(reacting)+" at="+at+" choice="+away);
                }
                if(away!=null){
                    face(reacting.getEyePosition());route.clear();walkingStatus="visible_citadel_response";
                    moveSupported(away,lift);
                    return false;
                }
            }
            if(exposed!=null)nearest=exposed;
            face(nearest.getEyePosition());
            boolean visible=exposed!=null||p.hasLineOfSight(nearest);
            // In the recorded Citadel the first defense went up 90 ticks
            // before first damage. Both 180-tick effects ended before the
            // fatal melee blow. Save them for actual approach and contact.
            if(exposed!=null&&age-lastCast>=24){
                int before=paidInputs.size();
                var active=PowerRuntime.activeTechniques(p,PowerCatalog.Operator.TRANSFORMATION,
                        PowerCatalog.Operator.BARRIER,PowerCatalog.Operator.BUFF);
                boolean transformed=active.contains(manifestationRoot);
                Predicate<String> ready=id->{
                    var ability=PowerCatalog.get().abilities().get(id);
                    return ability!=null&&HunterSkills.hasLearned(p,ability.name())
                            &&AbilityCooldowns.remainingTicks(p,"huntersgates",id)<=0;
                };
                boolean guarded=active.contains("monarch_iron_rebuke")||active.contains("reinforcement_1")
                        ||active.contains("reinforcement_2");
                String input=ChamberRetreat.citadelCover(p.distanceToSqr(exposed),transformed,guarded,
                        AbilityCooldowns.remainingTicks(p,"huntersgates","monarch_iron_rebuke"),ready);
                if(input==null)input=ChamberRetreat.citadelInput(p.distanceToSqr(exposed),transformed,ready);
                if(input!=null)cast(input);
                if(paidInputs.size()>before){
                    var debit=new LinkedHashMap<>(paidInputs.getLast());
                    debit.put("actor",p.getStringUUID());debit.put("instance",instance.id());
                    debit.put("age",age);debit.put("cooldown",AbilityCooldowns.remainingTicks(p,"huntersgates",input));
                    System.out.println("HG_CITADEL_PAID "+new GsonBuilder().create().toJson(debit));
                    sample("defense");
                }
            }
            if(!visible||!p.canInteractWithEntity(nearest,0)){walk(nearest.position(),nearest);return false;}
            route.clear();
            if(age-lastMelee>=20&&p.getAttackStrengthScale(0)>=.99f&&nearest.invulnerableTime<=10){
                float before=nearest.getHealth();p.attack(nearest);lastMelee=age;
                if(nearest.getHealth()<before)raidHits++;
            }
            return false;
        }
        var nextEncounter=instance.encounters().stream().filter(e->!e.completed()&&!e.markers().isEmpty())
                .min(Comparator.comparing((DungeonInstanceSavedData.EncounterState e)->e.boss())
                        .thenComparingDouble(e->p.distanceToSqr(Vec3.atBottomCenterOf(e.markers().getFirst().position()))))
                .orElse(null);
        if(nextEncounter==null)return false;
        if(nextEncounter!=encounter){
            encounter=nextEncounter;route.clear();
            room=instance.rooms().stream().filter(r->r.bounds().contains(encounter.markers().getFirst().position()))
                    .findFirst().orElseThrow();
            lairRegion=instance.rooms().indexOf(room);
        }
        walk(Vec3.atBottomCenterOf(encounter.markers().getFirst().position()),null);
        return false;
    }
    private boolean contextual(){
        return NativeSharedMonarchJourneyGameTests.CONTEXTUAL.equals(h.testInfo.getTestName());
    }
    private void openContextual(){
        var site=p.blockPosition().offset(1,0,1);var area=new AABB(site).inflate(4);
        h.assertTrue(identity.equals("iron_body")&&parent.current(p)&&NativeGodQualification.earned(p)
                &&home.getEntitiesOfClass(DatapackGateEntity.class,area).isEmpty()
                &&GateOpener.openAt(home,site,0,DUNGEON,DungeonRank.GOD),"Open separate contextual GOD encounter");
        var gates=home.getEntitiesOfClass(DatapackGateEntity.class,area);
        h.assertTrue(gates.size()==1,"Exactly one original GOD gate");
        gate=gates.getFirst();
        gate.mobInteract(p,InteractionHand.MAIN_HAND);
        var before=GateEntryManager.buildSnapshot(p,gate,"");
        System.out.println("HG_ALPHA21_CONTEXTUAL_BEFORE "+before);
        h.assertTrue(DungeonExpansionCompatibility.gateRank(gate)==9
                        &&com.huntersandgates.assessment.GateCombatReadiness.candidate(before,gate.getUUID()),
                "Require the original numerical rejection and exact native Gate");
        GateEntryManager.handleAction(p,gate.getStringUUID(),"solo");
        var denied=GateEntryManager.buildSnapshot(p,gate,"");
        h.assertTrue(!p.getPersistentData().hasUUID("hs_active_gate")
                        &&com.huntersandgates.assessment.GateCombatReadiness.candidate(denied,gate.getUUID())
                        &&before.getLong("hunterPower")==denied.getLong("hunterPower")
                        &&before.getLong("playerGold")==denied.getLong("playerGold"),
                "Standard solo must remain rejected without changing estimate or wallet");
        long gold=com.nexshey.huntersociety.market.PlayerGuildFunds.balance(p);
        var advice=com.huntersandgates.society.gate.ContextualSolo.advice(p,gate,denied);
        home.getServer().getCommands().performPrefixedCommand(p.createCommandSourceStack(),"huntergates readiness");
        h.assertTrue(advice.contains("/huntergates challenge confirm")
                        &&!p.getPersistentData().hasUUID("hs_active_gate")
                        &&com.nexshey.huntersociety.market.PlayerGuildFunds.balance(p)==gold
                        &&!com.huntersandgates.society.gate.ContextualSolo.consider(p,gate.getStringUUID(),"solo",gate)
                        &&com.huntersandgates.assessment.GateCombatReadiness.candidate(
                                GateEntryManager.buildSnapshot(p,gate,""),gate.getUUID()),
                "Reading private advice must neither reserve entry nor accept the challenge");
        home.getServer().getCommands().performPrefixedCommand(p.createCommandSourceStack(),"huntergates challenge confirm");
        h.assertTrue(p.getPersistentData().hasUUID("hs_active_gate")
                        &&p.getPersistentData().getUUID("hs_active_gate").equals(gate.getUUID())
                        &&com.nexshey.huntersociety.market.PlayerGuildFunds.balance(p)==gold
                        &&!before.getBoolean("soloAllowed")&&parent.current(p)
                        &&!com.huntersandgates.society.gate.ContextualSolo.consider(p,gate.getStringUUID(),"solo",gate),
                "Exact native participant, retained Divine, no permit, no retained authorization");
        contextualReceipt=Map.of("case",h.testInfo.getTestName(),"actor",p.getStringUUID(),
                "gate",gate.getStringUUID(),"native_rank",DungeonExpansionCompatibility.gateRank(gate),
                "solo_state",denied.getString("soloState"),"ordinary_denied",true,"challenge_registered",true,
                "power",denied.getLong("hunterPower"),"gold_before",gold,
                "gold_after",com.nexshey.huntersociety.market.PlayerGuildFunds.balance(p));
        System.out.println("HG_ALPHA21_CONTEXTUAL_ADMISSION "+new GsonBuilder().create().toJson(contextualReceipt));
    }
    private void open(){
        var site=p.blockPosition().offset(1,0,1);var area=new AABB(site).inflate(4);
        h.assertTrue(home.getEntitiesOfClass(DatapackGateEntity.class,area).isEmpty()
                        &&GateOpener.openAt(home,site,0,DUNGEON,DungeonRank.GOD),
                "The public opener creates a separately registered GOD gate");
        var gates=home.getEntitiesOfClass(DatapackGateEntity.class,area);
        h.assertTrue(gates.size()==1,"Exactly one original GOD gate");gate=gates.getFirst();
        gate.mobInteract(p,InteractionHand.MAIN_HAND);
        var snapshot=GateEntryManager.buildSnapshot(p,gate,"");
        int nativeGateRank=DungeonExpansionCompatibility.gateRank(gate);
        System.out.println("HG_SHARED_GOD_ENTRY "+new GsonBuilder().create().toJson(
                Map.of("identity",identity,"actor",p.getUUID(),"snapshot",snapshot.toString(),
                        "native_gate_rank",nativeGateRank,"native_gate_rank_source","DungeonExpansionCompatibility.gateRank",
                        "reported_gate_rank",snapshot.getInt("gateRank"),"assessment_state",snapshot.getString("assessmentState"))));
        // The provisional public estimate is independent of native GOD entry.
        h.assertTrue(snapshot.getBoolean("soloAllowed")&&nativeGateRank==9&&snapshot.getInt("hunterRankScore")==6,
                "The surviving player must satisfy actual GOD solo admission without a permit or power bypass: "+snapshot);
        GateEntryManager.handleAction(p,gate.getStringUUID(),"solo");
        h.assertTrue(p.getPersistentData().hasUUID("hs_active_gate")
                        &&p.getPersistentData().getUUID("hs_active_gate").equals(gate.getUUID()),
                "The real Society confirmation admits the original GOD participant");
    }

    private void joined(EntityJoinLevelEvent event){
        if(!(event.getEntity() instanceof DungeonMobEntity body)||!BuiltInRegistries.ENTITY_TYPE.getKey(body.getType()).equals(BOSS))return;
        boolean nativeFactory=StackWalker.getInstance().walk(frames->frames.anyMatch(frame->
                frame.getClassName().equals(DungeonMobLevelAdapter.class.getName())&&frame.getMethodName().equals("spawnExact")));
        boolean nativeReload=event.loadedFromDisk()&&originals.stream().anyMatch(prior->prior!=body&&prior.isRemoved()
                &&prior.getRemovalReason()==Entity.RemovalReason.UNLOADED_TO_CHUNK&&prior.getUUID().equals(body.getUUID())
                &&prior.getType()==body.getType()
                &&List.of(DungeonMobLevelAdapter.INSTANCE_TAG,DungeonMobLevelAdapter.ENCOUNTER_TAG,DungeonMobLevelAdapter.MARKER_TAG)
                    .stream().allMatch(key->!prior.getPersistentData().getString(key).isBlank()
                        &&prior.getPersistentData().getString(key).equals(body.getPersistentData().getString(key))));
        if(nativeFactory||nativeReload){h.assertTrue(originals.size()<8,"Original factory/reload observations remain finite");originals.add(body);}
    }
    private boolean positive(Route value){
        var observed=probe.observations().get(value);return observed!=null&&observed.hits()>0&&observed.damage()>0;
    }
    private final List<Map<String,Object>> approachInputs=new ArrayList<>();
    private int approachSwings,approachHits,lateralSteps;
    private Walking.Burst observedBurst;
    private final Walking.Footing footing=new Walking.Footing();
    private final Walking.WarningWindow warnings=new Walking.WarningWindow();
    private int publicSignals;
    private int burstSteps,burstStarts;
    private Map<String,Object> lastApproach;
    // The first field comparison walked into a visible First Draft at age 155.
    // Hold the current cell against approaching guards rather than walking
    // through them. Keep every gate debit separate from the protected God probe.
    private boolean defendApproach(){
        net.minecraft.world.entity.Mob threat=null;
        double nearest=18*18;
        var close=new ArrayList<Walking.Point>();
        DungeonMobEntity warning=null;
        double warningRange=64;
        DungeonMobEntity distant=null;
        double distantRange=18*18;
        for(var mob:dungeon.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,p.getBoundingBox().inflate(18))){
            if(!mob.isAlive()||mob.isRemoved()||mob.isNoAi()||mob.noPhysics||mob.getTarget()!=p
                    ||BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).equals(BOSS)
                    ||!p.canAttack(mob)||p.isAlliedTo(mob)||p.distanceToSqr(mob)>18*18
                    ||!PowerCombat.hasLoadedLineOfSight(p,mob))continue;
            double distance=p.distanceToSqr(mob);
            if(distance<=64&&close.size()<=16)close.add(point(mob.position()));
            // Public animation on a visible hostile only. No private strike
            // clock, hidden attacker coordinates or native state changes.
            if(mob instanceof DungeonMobEntity seen){
                String action=seen.currentAction();
                int elapsed=warnings.observe(mob.getUUID(),seen.actionSequence(),age);
                if(elapsed==0)footing.seen(age,action);
                boolean special=Walking.fieldSpecial(action);
                if(publicSignals<128&&elapsed==0){
                    publicSignals++;
                    System.out.println("HG_FIELD_SIGNAL age="+age+" target="+mob.getUUID()+" action="+action
                            +" sequence="+seen.actionSequence()+" distance="+Math.sqrt(distance));
                }
                // In the 1406-tick attempt one spawn_split was still
                // displayed 49 ticks later. Its continued display is not a
                // fresh warning. Keep the actor in normal threat selection.
                if(Walking.WarningWindow.reacting(elapsed)&&distance<=warningRange&&(special||Walking.attackCue(action))){
                    warningRange=distance;warning=seen;
                }else if(Walking.WarningWindow.reacting(elapsed)&&special&&distance>64&&distance<=distantRange){
                    distant=seen;distantRange=distance;
                }
            }
            if(distance<=nearest){threat=mob;nearest=distance;}
        }
        if(footing.active(age)&&PowerCombat.hasLoadedBlockSupport(dungeon,p)){
            var here=point(p.position());
            double step=Math.min(.6,Math.max(0,p.maxUpStep()));
            var away=footing.escape(age,here,close,box(p.getBoundingBox().move(p.position().scale(-1))),
                    step,walkingTerrain(dungeon,p),at->walkingRegions.stream().anyMatch(r->r.bounds().contains(at)));
            if(away!=null){
                face(vector(away).add(0,p.getEyeHeight(),0));
                route.clear();walkingStatus="visible_collapse_escape";
                moveSupported(away,step);
                if(p.position().distanceToSqr(vector(here))>1e-10)lateralSteps++;
                return true;
            }
        }
        if(warning!=null&&PowerCombat.hasLoadedBlockSupport(dungeon,p)){
            var here=point(p.position());
            var destination=Walking.withdraw(here,point(warning.position()),close,
                    box(p.getBoundingBox().move(p.position().scale(-1))),Math.min(.6,Math.max(0,p.maxUpStep())),
                    walkingTerrain(dungeon,p),at->walkingRegions.stream().anyMatch(r->r.bounds().contains(at)));
            boolean pinched=destination==null;
            if(pinched)destination=Walking.breakPin(here,point(warning.position()),close,
                    box(p.getBoundingBox().move(p.position().scale(-1))),Math.min(.6,Math.max(0,p.maxUpStep())),
                    walkingTerrain(dungeon,p),at->walkingRegions.stream().anyMatch(r->r.bounds().contains(at)));
            if(pinched&&contextual()&&age%3==0)System.out.println("HG_FIELD_PIN age="+age+" at="+here
                    +" warning="+point(warning.position())+" visible="+close+" choice="+destination);
            if(destination!=null){
                face(warning.getEyePosition());
                route.clear();walkingStatus="visible_swing_withdrawal";
                lastApproach=Map.of("tick",p.server.getTickCount(),"target",warning.getStringUUID(),
                        "armor",p.getArmorValue(),"health",p.getHealth(),"max_health",p.getMaxHealth(),
                        "action",warning.currentAction(),"active",List.copyOf(PowerRuntime.activeTechniques(p,
                        PowerCatalog.Operator.TRANSFORMATION,PowerCatalog.Operator.BARRIER,PowerCatalog.Operator.BUFF)));
                moveSupported(destination,Math.min(.6,Math.max(0,p.maxUpStep())));
                if(p.position().distanceToSqr(vector(here))>1e-10)lateralSteps++;
                if(age%4==0)System.out.println("HG_FIELD_CUE age="+age+" action="+warning.currentAction()
                        +" sequence="+warning.actionSequence()+" before="+Math.sqrt(warningRange)+" after="+p.distanceTo(warning));
                return true;
            }
        }
        // At range only move on a live, visible special. Do not turn it
        // into a hit receipt or refresh the independent post-impact memory.
        if(distant!=null&&PowerCombat.hasLoadedBlockSupport(dungeon,p)){
            var at=point(p.position());
            double step=Math.min(.6,Math.max(0,p.maxUpStep()));
            var next=Walking.evadeSpecial(distant.currentAction(),at,point(distant.position()),close,
                    box(p.getBoundingBox().move(p.position().scale(-1))),step,walkingTerrain(dungeon,p),
                    pos->walkingRegions.stream().anyMatch(region->region.bounds().contains(pos)));
            if(next!=null){
                route.clear();walkingStatus="visible_special_sidestep";face(distant.getEyePosition());
                moveSupported(next,step);
                if(p.position().distanceToSqr(vector(at))>1e-10)lateralSteps++;
                if(age%10==0)System.out.println("HG_FIELD_SPECIAL age="+age+" action="+distant.currentAction()
                        +" target="+distant.getUUID()+" distance="+p.distanceTo(distant));
                return true;
            }
        }
        if(observedBurst!=null&&observedBurst.active(age)&&PowerCombat.hasLoadedBlockSupport(dungeon,p)){
            var start=point(p.position());
            double step=Math.min(.6,Math.max(0,p.maxUpStep()));
            var next=observedBurst.escape(age,start,close,box(p.getBoundingBox().move(p.position().scale(-1))),
                    step,walkingTerrain(dungeon,p),at->walkingRegions.stream().anyMatch(r->r.bounds().contains(at)));
            if(next!=null){
                lastApproach=Map.of("tick",p.server.getTickCount(),"target","evading","armor",p.getArmorValue(),
                        "health",p.getHealth(),"max_health",p.getMaxHealth(),
                        "active",List.copyOf(PowerRuntime.activeTechniques(p,PowerCatalog.Operator.TRANSFORMATION,
                                PowerCatalog.Operator.BARRIER,PowerCatalog.Operator.BUFF)));
                route.clear();walkingStatus="observed_burst_evasion";
                moveSupported(next,step);
                if(p.position().distanceToSqr(vector(start))>1e-10)burstSteps++;
                if(age-observedBurst.start()==1||age%10==0)
                    System.out.println("HG_FIELD_EVADE age="+age+" starts="+burstStarts+" steps="+burstSteps
                            +" displacement="+observedBurst.origin().horizontalDistance(point(p.position())));
                return true;
            }
        }
        if(threat==null)return false;
        if(witnessed.add(threat.getUUID())){
            h.assertTrue(witnessed.size()<=256,"Bounded approach contacts");
            System.out.println("HG_FIELD_THREAT age="+age+" target="+threat.getUUID()+" type="
                    +BuiltInRegistries.ENTITY_TYPE.getKey(threat.getType())+" health="+threat.getHealth()
                    +" distance="+p.distanceTo(threat)+" actor="+p.getUUID()+" instance="+instance.id());
        }
        var active=List.copyOf(PowerRuntime.activeTechniques(p,PowerCatalog.Operator.TRANSFORMATION,
                PowerCatalog.Operator.BARRIER,PowerCatalog.Operator.BUFF));
        lastApproach=Map.of("tick",p.server.getTickCount(),"target",threat.getStringUUID(),
                "health",p.getHealth(),"max_health",p.getMaxHealth(),"armor",p.getArmorValue(),"active",active);
        face(threat.getEyePosition());
        if(age-lastCast>=24){
            for(String root:List.of("monarch_iron_rebuke","reinforcement_2","super_strength_2")){
                int range=switch(root){case "monarch_iron_rebuke"->12;case "reinforcement_2"->7;default->18;};
                if(nearest>range*range||AbilityCooldowns.remainingTicks(p,"huntersgates",root)>0
                        ||active.contains(root))continue;
                var ability=PowerCatalog.get().abilities().get(root);
                if(ability==null||!HunterSkills.hasLearned(p,ability.name()))continue;
                int before=approachInputs.size();
                cast(root,approachInputs);
                if(approachInputs.size()>before){
                    var paid=new LinkedHashMap<>(approachInputs.getLast());
                    paid.put("actor",p.getStringUUID());paid.put("instance",instance.id());
                    paid.put("target",threat.getStringUUID());paid.put("age",age);
                    paid.put("cooldown",AbilityCooldowns.remainingTicks(p,"huntersgates",root));
                    approachInputs.set(before,Map.copyOf(paid));
                    System.out.println("HG_FIELD_PAID "+new GsonBuilder().create().toJson(paid));
                    return true;
                }
                break;
            }
        }
        // c34ea449d stood still between swings with a live First Draft
        // approaching. Never use a movement packet in the same decision
        // as a melee input. Recheck loaded body space on every attempt.
        boolean reach=p.canInteractWithEntity(threat,0);
        boolean swing=reach&&age-lastMelee>=20&&p.getAttackStrengthScale(0)>=.99f&&threat.invulnerableTime<=10;
        if(!swing&&nearest<=64&&PowerCombat.hasLoadedBlockSupport(dungeon,p)){
            var start=point(p.position());
            var body=box(p.getBoundingBox().move(p.position().scale(-1)));
            double step=Math.min(.6,Math.max(0,p.maxUpStep()));
            var rooms=Walking.regions(walkingRegions,start,Set.of(lairRegion));
            Walking.Point next=null;
            boolean spacing=false;
            if(!rooms.isEmpty()){
                var current=walkingRegions.get(rooms.getFirst()).bounds();
                var goal=rooms.size()>1?walkingRegions.get(rooms.get(1)).bounds():current;
                var aim=rooms.size()>1?new Walking.Point((goal.minX()+goal.maxX())*.5,start.y(),(goal.minZ()+goal.maxZ())*.5)
                        :point(Vec3.atBottomCenterOf(encounter.markers().getFirst().position()));
                // A single tangent toward the exit ran between two visible guards.
                // Try to leave the overlap before spending another step on the exit.
                next=Walking.spaceGroup(start,aim,close,body,step,walkingTerrain(dungeon,p),
                        at->current.contains(at)||goal.contains(at));
                spacing=next!=null;
                if(!spacing)next=Walking.passGuard(start,aim,close,body,step,walkingTerrain(dungeon,p),
                        at->current.contains(at)||goal.contains(at));
            }
            boolean advancing=next!=null;
            if(next==null&&close.size()==1)next=Walking.flank(start,point(threat.position()),body,step,walkingTerrain(dungeon,p),
                    at->walkingRegions.stream().anyMatch(region->region.bounds().contains(at)));
            // With one visible guard and both tangents blocked the old
            // driver waited in the corner until the next attack. Look for
            // a supported side exit between cues, then re-check every tick.
            if(next==null&&warning==null&&close.size()==1){
                var slide=Walking.cornerStep(start,point(threat.position()),body,step,walkingTerrain(dungeon,p),
                        at->walkingRegions.stream().anyMatch(region->region.bounds().contains(at)));
                if(slide!=null){
                    route.clear();walkingStatus="visible_corner_exit";moveSupported(slide,step);
                    if(p.position().distanceToSqr(vector(start))>1e-10)lateralSteps++;
                    return true;
                }
            }
            if(next!=null){
                route.clear();
                walkingStatus=spacing?"visible_group_spacing":advancing?"supported_guard_pass":"visible_guard_flank";
                moveSupported(next,step);
                if(p.position().distanceToSqr(vector(start))>1e-10)lateralSteps++;
                if(age%20==0)System.out.println("HG_FIELD_PROGRESS age="+age+" route="+walkingStatus
                        +" position="+p.position()+" target="+threat.getUUID()+" rooms="+rooms.size()
                        +" guards="+close.size()+" before="+Math.sqrt(nearest)+" after="+p.distanceTo(threat));
                return true;
            }
        }
        if(reach){
            if(age-lastMelee>=20&&p.getAttackStrengthScale(0)>=.99f&&threat.invulnerableTime<=10){
                float before=threat.getHealth();
                p.attack(threat);lastMelee=age;
                if(threat.getHealth()<before)approachHits++;
                if(++approachSwings<=128)System.out.println("HG_FIELD_CONTACT age="+age+" target="+threat.getUUID()
                        +" before="+before+" after="+threat.getHealth()+" player_health="+p.getHealth());
            }
            return true;
        }
        if(!swing&&nearest<=64&&close.size()>1)return true;
        return nearest<=25&&threat.getDeltaMovement().dot(p.position().subtract(threat.position()))>0;
    }

    private void cast(String root){cast(root,paidInputs);}
    private void cast(String root,List<Map<String,Object>> ledger){
        if(age-lastCast<24||AbilityCooldowns.remainingTicks(p,"huntersgates",root)>0)return;
        var ability=PowerCatalog.get().abilities().get(root);
        h.assertTrue(ability!=null&&HunterSkills.hasLearned(p,ability.name()),"Only an originally learned native kit enters GOD combat: "+root);
        var receipts=new ArrayList<NativeCastCommits.Receipt>();double before=HunterMana.current(p);
        try(var watch=NativeCastCommits.observe(p,1,receipts::add).orElseThrow()){
            HunterAbilityRegistry.cast(p,ability.name());
        }
        lastCast=age;
        if(receipts.isEmpty()){
            h.assertTrue(HunterMana.current(p)==before,"A refused native input cannot secretly withdraw or supply mana");
            if(observingImpacts&&citadelRefusals++<32)
                System.out.println((!measuringCitadel&&contextual()?"HG_CHALLENGE_REFUSED actor=":"HG_CITADEL_REFUSED actor=")+p.getUUID()+" age="+age+" ability="+root+" mana="+before);
            return;
        }
        h.assertTrue(receipts.size()==1&&receipts.getFirst().ability()==ability&&receipts.getFirst().actorId().equals(p.getUUID())
                        &&receipts.getFirst().paidAmount()>0&&!receipts.getFirst().borrowed()
                        &&receipts.getFirst().paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA
                        &&before-HunterMana.current(p)==receipts.getFirst().paidAmount()
                        &&AbilityCooldowns.remainingTicks(p,"huntersgates",root)>0,
                "Every positive native GOD kit input owns one exact canonical payment and clock");
        h.assertTrue(paidInputs.size()+approachInputs.size()<128,"Original GOD input observations remain bounded");
        ledger.add(Map.of("ability",root,"receipt",receipts.getFirst().eventId().toString(),
                "native_tick",p.server.getTickCount(),"paid",receipts.getFirst().paidAmount(),
                "mana_before",before,"mana_after",HunterMana.current(p)));
    }

    private void face(Vec3 at){
        var d=at.subtract(p.getEyePosition());float yaw=(float)Math.toDegrees(Math.atan2(-d.x,d.z));
        float pitch=(float)-Math.toDegrees(Math.atan2(d.y,Math.sqrt(d.x*d.x+d.z*d.z)));
        p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Rot(yaw,pitch,p.onGround()));
    }
    static Walking.Point point(Vec3 value){return new Walking.Point(value.x,value.y,value.z);}
    static Vec3 vector(Walking.Point value){return new Vec3(value.x(),value.y(),value.z());}
    static Walking.Box box(AABB value){
        return new Walking.Box(value.minX,value.minY,value.minZ,value.maxX,value.maxY,value.maxZ);
    }
    private static AABB box(Walking.Box value){
        return new AABB(value.minX(),value.minY(),value.minZ(),value.maxX(),value.maxY(),value.maxZ());
    }
    static Walking.Box bounds(DungeonInstanceSavedData.Bounds value){
        return new Walking.Box(value.min().getX(),value.min().getY(),value.min().getZ(),
                value.max().getX()+1.0,value.max().getY()+1.0,value.max().getZ()+1.0);
    }
    private static boolean loaded(ServerLevel dungeon,AABB area){
        if(area.minY<dungeon.getMinBuildHeight()||area.maxY>dungeon.getMaxBuildHeight()
                ||!dungeon.getWorldBorder().isWithinBounds(area))return false;
        for(int x=(int)Math.floor(area.minX)>>4;x<=((int)Math.floor(Math.nextDown(area.maxX))>>4);x++)
            for(int z=(int)Math.floor(area.minZ)>>4;z<=((int)Math.floor(Math.nextDown(area.maxZ))>>4);z++)
                if(dungeon.getChunkSource().getChunkNow(x,z)==null)return false;
        return true;
    }
    static Walking.Terrain walkingTerrain(ServerLevel dungeon,ServerPlayer p){
        var view=PowerCombat.loadedTerrainView(dungeon);
        return new Walking.Terrain(){
            public List<Walking.Box> floors(Walking.Box query){
                var area=box(query);if(!loaded(dungeon,area))return List.of();
                var result=new ArrayList<Walking.Box>();
                for(var shape:view.getBlockCollisions(p,area))for(var part:shape.toAabbs())result.add(box(part));
                return result;
            }
            public boolean clear(Walking.Box query){
                var area=box(query);if(!loaded(dungeon,area)||!view.noCollision(p,area))return false;
                var min=BlockPos.containing(area.minX,area.minY,area.minZ);
                var max=BlockPos.containing(Math.nextDown(area.maxX),Math.nextDown(area.maxY),Math.nextDown(area.maxZ));
                for(var at:BlockPos.betweenClosed(min,max))if(!view.getFluidState(at).isEmpty())return false;
                return true;
            }
        };
    }
    private boolean walkingReach(Walking.Point at,Entity target){
        var eye=vector(at).add(0,p.getEyeHeight(),0);
        return Walking.inReach(at,p.getEyeHeight(),box(target.getBoundingBox()),p.entityInteractionRange())
                &&PowerCombat.blockedEnd(dungeon,p,eye,target.getEyePosition()).distanceToSqr(target.getEyePosition())<1.0e-8;
    }
    private void walk(Vec3 destination,Entity target){
        if(!PowerCombat.hasLoadedBlockSupport(dungeon,p)){walkingStatus="waiting_for_native_floor_support";return;}
        var terrain=walkingTerrain(dungeon,p);var start=point(p.position());
        var body=box(p.getBoundingBox().move(p.position().scale(-1)));
        double step=Math.min(.6,Math.max(0,p.maxUpStep()));
        if(route.isEmpty()||age-lastPlan>=20){
            route.clear();lastPlan=age;walkingPlans++;
            var destinations=new HashSet<Integer>();
            if(target!=null)for(int i=0;i<walkingRegions.size();i++)
                if(walkingRegions.get(i).bounds().contains(point(destination)))destinations.add(i);
            if(destinations.isEmpty())destinations.add(lairRegion);
            var rooms=Walking.regions(walkingRegions,start,destinations);
            if(rooms.isEmpty()){walkingStatus="no_observed_room_connection";return;}
            var current=walkingRegions.get(rooms.getFirst()).bounds();
            var next=rooms.size()>1?walkingRegions.get(rooms.get(1)).bounds():current;
            Predicate<Walking.Point> allowed=at->current.contains(at)||next.contains(at);
            var activation=target!=null?current:encounter.triggerBounds()
                    .map(NativeSharedMonarchGodContinuation::bounds).orElse(bounds(room.bounds()));
            Predicate<Walking.Point> goal=rooms.size()>1?next::contains
                    :target==null?activation::contains:at->walkingReach(at,target);
            ToDoubleFunction<Walking.Point> distance=rooms.size()>1?next::horizontalDistance
                    :target==null?activation::horizontalDistance:at->at.horizontalDistance(point(destination));
            var plan=Walking.search(start,MAX_PATH_CELLS,48,
                    at->Walking.neighbors(at,body,step,terrain,allowed),goal,distance);
            route.addAll(plan.points());
            if(!plan.complete()&&!route.isEmpty())walkingPrefixes++;
            walkingStatus=(plan.complete()?"complete_local_path":route.isEmpty()?"no_reachable_local_path":"bounded_advancing_prefix")
                    +" cells="+plan.visited()+" regions="+rooms;
        }
        while(!route.isEmpty()&&vector(route.peekFirst()).distanceToSqr(p.position())<1.0e-8)route.removeFirst();
        if(route.isEmpty())return;
        Predicate<Walking.Point> observed=at->walkingRegions.stream().anyMatch(region->region.bounds().contains(at));
        var next=Walking.advance(start,route.peekFirst(),.24,body,step,terrain,observed);
        if(next==null){route.clear();walkingStatus="current_loaded_sweep_blocked";return;}
        if(target!=null)face(target.getEyePosition());else face(vector(next).add(0,p.getEyeHeight(),0));
        moveSupported(next,step);
    }
    private void moveSupported(Walking.Point next,double step){
        if(phase==2&&footing.returning(age,point(p.position()),next)){
            route.clear();walkingStatus="holding_clear_of_impact";return;
        }
        var before=p.position();double mana=HunterMana.current(p);float health=p.getHealth();
        p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.PosRot(next.x(),next.y(),next.z(),p.getYRot(),p.getXRot(),p.onGround()));
        walkingInputs++;
        if(walkingStatus.startsWith("visible_")&&walkingInputs%4==0&&contextual())
            System.out.println("HG_FIELD_STEP age="+age+" action="+walkingStatus+" requested="+vector(next).subtract(before)
                    +" actual="+p.position().subtract(before)+" from="+before+" to="+p.position());
        h.assertTrue(Math.hypot(p.getX()-before.x,p.getZ()-before.z)<=.240001
                        &&Math.abs(p.getY()-before.y)<=step+1.0e-6&&PowerCombat.hasLoadedBlockSupport(dungeon,p)
                        &&HunterMana.current(p)==mana&&p.getHealth()==health,
                "Loaded floor and ordinary native step inputs preserve resources and movement bounds");
        if(p.position().distanceToSqr(before)<1.0e-10){route.clear();walkingStatus="native_movement_refused";}
    }

    // BEGIN PURE WALKING PLANNER -- compiled directly by the focused JDK controls.
    /** Bounds guide the search; only current loaded collision geometry admits an
     * edge. Room/corridor waypoints let a finite local search advance through the
     * original multi-room instance without requiring a far-away final marker.
     * Feet come from real shape tops, never from a raised encounter marker. */
    static final class Walking {
        private static final double EPS=1.0e-6,SAMPLE=.12;
        record Point(double x,double y,double z){
            boolean finite(){return Double.isFinite(x)&&Double.isFinite(y)&&Double.isFinite(z);}
            double horizontalDistance(Point other){return Math.hypot(x-other.x,z-other.z);}
        }
        record Box(double minX,double minY,double minZ,double maxX,double maxY,double maxZ){
            boolean contains(Point at){return at.x>=minX&&at.x<maxX&&at.y>=minY&&at.y<maxY&&at.z>=minZ&&at.z<maxZ;}
            boolean intersects(Box other){return minX<other.maxX&&maxX>other.minX&&minY<other.maxY
                    &&maxY>other.minY&&minZ<other.maxZ&&maxZ>other.minZ;}
            boolean joins(Box other){return minY<other.maxY&&maxY>other.minY
                    &&((minX<other.maxX&&maxX>other.minX&&minZ<=other.maxZ&&maxZ>=other.minZ)
                    ||(minX<=other.maxX&&maxX>=other.minX&&minZ<other.maxZ&&maxZ>other.minZ));}
            Box move(Point at){return new Box(minX+at.x,minY+at.y,minZ+at.z,maxX+at.x,maxY+at.y,maxZ+at.z);}
            Box union(Box other){return new Box(Math.min(minX,other.minX),Math.min(minY,other.minY),Math.min(minZ,other.minZ),
                    Math.max(maxX,other.maxX),Math.max(maxY,other.maxY),Math.max(maxZ,other.maxZ));}
            double horizontalDistance(Point at){return Math.hypot(Math.max(minX-at.x,Math.max(0,at.x-maxX)),
                    Math.max(minZ-at.z,Math.max(0,at.z-maxZ)));}
            double distanceSquared(Point at){
                double x=Math.max(minX-at.x,Math.max(0,at.x-maxX)),y=Math.max(minY-at.y,Math.max(0,at.y-maxY));
                double z=Math.max(minZ-at.z,Math.max(0,at.z-maxZ));return x*x+y*y+z*z;
            }
            Box sole(){return new Box(minX+1.0e-4,minY-1.0e-3,minZ+1.0e-4,maxX-1.0e-4,minY+1.0e-5,maxZ-1.0e-4);}
        }
        record Region(Box bounds,boolean connection){}
        record Plan(List<Point> points,int visited,boolean complete){}
        interface Terrain {
            /** Actual block collision boxes intersecting a loaded query; absent terrain supplies no floor. */
            List<Box> floors(Box query);
            /** The whole swept body must be loaded, collision-free and outside liquids. */
            boolean clear(Box query);
        }
        // Encounter triggers can all be active before the first step. Only
        // pursue a tracked body through the recorded room/connection graph.
        static int pursuitRegion(List<Region> graph,Point start,Point target){
            if(!target.finite()||graph.size()>256)return -1;
            Set<Integer> goals=new LinkedHashSet<>();
            for(int i=0;i<graph.size();i++)if(graph.get(i).bounds.contains(target))goals.add(i);
            var path=regions(graph,start,goals);
            return path.isEmpty()?-1:path.getLast();
        }
        static List<Integer> regions(List<Region> regions,Point start,Set<Integer> goals){
            if(!start.finite()||regions.size()>256||goals.isEmpty())return List.of();
            var queue=new ArrayDeque<Integer>();var from=new LinkedHashMap<Integer,Integer>();
            for(int i=0;i<regions.size();i++)if(regions.get(i).bounds.contains(start)){queue.add(i);from.put(i,-1);}
            while(!queue.isEmpty()){
                int at=queue.removeFirst();
                if(goals.contains(at)){
                    var result=new ArrayList<Integer>();
                    for(int node=at;node!=-1;node=from.get(node))result.add(node);
                    Collections.reverse(result);return List.copyOf(result);
                }
                for(int next=0;next<regions.size();next++)if(!from.containsKey(next)){
                    var a=regions.get(at);var b=regions.get(next);
                    // Adjacent room shells alone do not establish a doorway.
                    if((a.connection||b.connection)&&a.bounds.joins(b.bounds)){
                        from.put(next,at);queue.addLast(next);
                    }
                }
            }
            return List.of();
        }
        static boolean inReach(Point feet,double eyeHeight,Box target,double reach){
            return feet.finite()&&Double.isFinite(eyeHeight)&&Double.isFinite(reach)&&reach>0
                    &&target.distanceSquared(new Point(feet.x,feet.y+eyeHeight,feet.z))<reach*reach;
        }
        static boolean supported(Point at,Box body,Terrain terrain){
            var actual=body.move(at);var sole=actual.sole();
            return terrain.clear(actual)&&terrain.floors(sole).stream().anyMatch(sole::intersects);
        }
        static boolean stepClear(Point from,Point to,Box body,double step,Terrain terrain){
            if(Math.abs(to.y-from.y)>step+EPS)return false;
            var before=body.move(from);var after=body.move(to);
            // Vanilla step-up clearance: rise before moving across the lip.
            // Descents cross above the edge before lowering onto the next floor.
            var corner=body.move(to.y>=from.y?new Point(from.x,to.y,from.z):new Point(to.x,from.y,to.z));
            return terrain.clear(before.union(corner))&&terrain.clear(corner.union(after));
        }
        private static Point floor(Point from,double x,double z,Box body,double step,Terrain terrain){
            var footprint=body.move(new Point(x,from.y,z));
            var query=new Box(footprint.minX+1.0e-4,footprint.minY-step-1.0e-3,footprint.minZ+1.0e-4,
                    footprint.maxX-1.0e-4,footprint.minY+step+1.0e-5,footprint.maxZ-1.0e-4);
            var heights=new TreeSet<Double>(Comparator.<Double>comparingDouble(y->Math.abs(y-from.y)).thenComparingDouble(y->y));
            for(var shape:terrain.floors(query))if(shape.intersects(query)){
                double y=shape.maxY-body.minY;
                if(Math.abs(y-from.y)<=step+EPS)heights.add(y);
            }
            for(double y:heights){
                var next=new Point(x,y,z);
                if(supported(next,body,terrain)&&stepClear(from,next,body,step,terrain))return next;
            }
            return null;
        }
        static Point traverse(Point from,double x,double z,Box body,double step,Terrain terrain,Predicate<Point> allowed){
            double distance=Math.hypot(x-from.x,z-from.z);
            if(!from.finite()||!Double.isFinite(distance)||distance<=EPS||distance>Math.sqrt(2)+EPS
                    ||!Double.isFinite(step)||step<0||step>.6+EPS||!supported(from,body,terrain))return null;
            int samples=(int)Math.ceil(distance/SAMPLE);var at=from;
            for(int i=1;i<=samples;i++){
                var next=floor(at,from.x+(x-from.x)*i/samples,from.z+(z-from.z)*i/samples,body,step,terrain);
                if(next==null||!allowed.test(next))return null;
                at=next;
            }
            return at;
        }
        static List<Point> neighbors(Point at,Box body,double step,Terrain terrain,Predicate<Point> allowed){
            var result=new ArrayList<Point>();
            for(var column:NpcGroundColumns.neighbors(at.x,at.z)){
                var next=traverse(at,column.x(),column.z(),body,step,terrain,allowed);
                if(next!=null)result.add(next);
            }
            return result;
        }
        // The path graph subdivides the whole edge equally. A packet has
        // a different sample boundary (.24 or .12). Reject departures the
        // current player cannot actually start, then search other headings.
        static List<Point> departures(Point start,Point at,Box body,double step,Terrain terrain,Predicate<Point> allowed){
            var edges=neighbors(at,body,step,terrain,allowed);
            if(!at.equals(start))return edges;
            return edges.stream().filter(goal->advance(at,goal,.24,body,step,terrain,allowed)!=null).toList();
        }
        static Point advance(Point from,Point goal,double limit,Box body,double step,Terrain terrain,Predicate<Point> allowed){
            double distance=from.horizontalDistance(goal);
            if(!Double.isFinite(distance)||distance<=EPS||limit<=0||limit>.24+EPS)return null;
            double amount=Math.min(limit,distance);
            var next=traverse(from,from.x+(goal.x-from.x)*amount/distance,from.z+(goal.z-from.z)*amount/distance,
                    body,step,terrain,allowed);
            // Several legal sample rises must not become one oversized packet.
            if(next!=null&&Math.abs(next.y-from.y)<=step+EPS)return next;
            if(amount<=SAMPLE)return null;
            return advance(from,goal,SAMPLE,body,step,terrain,allowed);
        }
        // In 49197195090 five contacts ten ticks apart landed at almost
        // the same coordinates. Sidestep relative to the last visible hit
        // from outside melee range, respecting every nearer visible body.
        // Exact public clip names from the three observed guard families.
        // Neither a hidden action nor an arbitrary animation grants a cue.
        private static final Set<String> SPECIALS=Set.of(
                "special_signature_first_draft","special_signature_first_draft_surge","special_signature_first_draft_echo",
                "special_signature_unnamed_thing","special_signature_unnamed_thing_surge","special_signature_unnamed_thing_echo",
                "special_signature_the_last_experiment","special_signature_the_last_experiment_surge",
                "special_signature_the_last_experiment_echo","special_devour","special_spawn_split",
                "special_chaos_maul","special_warp_charge","special_void_rend","special_collapse");
        // The synchronized sequence is per attacker. Do not refresh an
        // earlier warning on a duplicate frame or after losing sight.
        static final class WarningWindow {
            private record Seen(int sequence,int first){}
            private final Map<UUID,Seen> attackers=new HashMap<>();
            static boolean reacting(int elapsed){return elapsed>=0&&elapsed<12;}
            int observe(UUID id,int sequence,int age){
                if(id==null||age<0)return -1;
                var prior=attackers.get(id);
                if(prior==null){
                    if(attackers.size()>=256)return -1;
                }else{
                    if(age<prior.first()||sequence<prior.sequence())return -1;
                    if(sequence==prior.sequence())return age-prior.first();
                }
                attackers.put(id,new Seen(sequence,age));
                return 0;
            }
        }
        // Use a recently seen public cue and the player's own first hurt
        // location. This is a precaution, not knowledge of an ability target.
        static final class Footing {
            private int warning=-1,hit=-1;
            private Point origin;
            void seen(int age,String name){
                if(age>=0&&age>warning&&"special_collapse".equals(name))warning=age;
            }
            boolean hurt(int age,Point at){
                if(warning<0||age<warning||age-warning>40||at==null||!at.finite()||age<=hit)return false;
                warning=-1;
                if(active(age))return false;
                origin=at;hit=age;
                return true;
            }
            boolean active(int age){return origin!=null&&age>hit&&age-hit<=80;}
            boolean returning(int age,Point at,Point next){
                return active(age)&&at.horizontalDistance(origin)>=6&&next.horizontalDistance(origin)<6;
            }
            Point escape(int age,Point at,List<Point> close,Box body,double step,Terrain terrain,Predicate<Point> allowed){
                if(!active(age)||!at.finite()||!allowed.test(at)||close.size()>16)return null;
                double radius=at.horizontalDistance(origin);
                if(radius>=6)return null;
                double angle=Math.atan2(at.z-origin.z,at.x-origin.x);
                Point best=null;double score=-1;
                for(int i=0;i<16;i++){
                    double bearing=angle+i*Math.PI/8;
                    Point goal=new Point(at.x+Math.cos(bearing),at.y,at.z+Math.sin(bearing));
                    Point next=advance(at,goal,.24,body,step,terrain,allowed);
                    if(next==null||next.horizontalDistance(origin)<=radius+EPS)continue;
                    double clearance=8;
                    for(Point other:close){
                        if(!other.finite()||next.horizontalDistance(other)+EPS<Math.min(5,at.horizontalDistance(other))){
                            clearance=-1;break;
                        }
                        clearance=Math.min(clearance,next.horizontalDistance(other));
                    }
                    if(clearance<0)continue;
                    double gain=next.horizontalDistance(origin)-radius+.05*clearance;
                    if(gain>score+EPS){score=gain;best=next;}
                }
                return best;
            }
        }
        // Short-range tells actually seen at 3.2 to 5.2 blocks in the
        // Citadel. This does not classify them as GOD approach attacks.
        static boolean citadelClose(String name){
            return attackCue(name)||"special_seraphic_guard".equals(name)||"special_radiant_slam".equals(name)
                    ||"special_broken_wings".equals(name)||"special_fallen_light".equals(name);
        }
        static boolean citadelCue(String name,int elapsed,double squared){
            if(!Double.isFinite(squared)||squared<=0||!WarningWindow.reacting(elapsed))return false;
            return citadelClose(name)?squared<=64:"special_sanctified_beam".equals(name)&&squared>64&&squared<=324;
        }
        static boolean fieldSpecial(String name){return name!=null&&SPECIALS.contains(name);}
        static Point evadeSpecial(String action,Point at,Point source,List<Point> close,Box body,double step,
                                  Terrain terrain,Predicate<Point> allowed){
            double gap=at.horizontalDistance(source);
            if(!(fieldSpecial(action)||"special_sanctified_beam".equals(action))||!at.finite()||!source.finite()||gap<=8||gap>18
                    ||!allowed.test(at)||close.size()>16)return null;
            double dx=(at.x-source.x)/gap,dz=(at.z-source.z)/gap;
            for(int side:new int[]{1,-1}){
                var aim=new Point(at.x-side*dz,at.y,at.z+side*dx);
                var next=advance(at,aim,.24,body,step,terrain,allowed);
                if(next!=null&&next.horizontalDistance(source)>=gap&&close.stream().allMatch(other->
                        other.finite()&&next.horizontalDistance(other)+EPS>=Math.min(7.5,at.horizontalDistance(other))))return next;
            }
            return null;
        }
        static boolean attackCue(String animation){
            return animation!=null&&animation.length()<=16&&animation.matches("attack(?:_?[0-9]+)?");
        }
        // Even a single guard reached the old five-block tangent. During a
        // visible attack, increase the gap before resuming the route. A step
        // must not bring another visible attacker into the same danger area.
        static Point withdraw(Point at,Point guard,List<Point> close,Box body,double step,
                              Terrain terrain,Predicate<Point> allowed){
            if(!at.finite()||!guard.finite()||close.size()>16||!close.contains(guard)||!allowed.test(at))return null;
            double before=at.horizontalDistance(guard);
            if(before<=EPS||before>=7.5)return null;
            double direction=Math.atan2(at.z-guard.z,at.x-guard.x);
            Point best=null;double distance=before+EPS;
            for(int i=0;i<9;i++){
                double angle=direction+(i%2==0?1:-1)*((i+1)/2)*Math.PI/8;
                var goal=new Point(at.x+Math.cos(angle),at.y,at.z+Math.sin(angle));
                var next=advance(at,goal,.24,body,step,terrain,allowed);
                if(next==null||next.horizontalDistance(guard)<=distance)continue;
                boolean safe=true;
                for(var other:close){
                    if(!other.finite()||next.horizontalDistance(other)+EPS<Math.min(7.5,at.horizontalDistance(other))){
                        safe=false;break;
                    }
                }
                if(safe){best=next;distance=next.horizontalDistance(guard);}
            }
            return best;
        }
        // With a wall and guards on opposite sides a full retreat can
        // be impossible. Only on a fresh visible warning, trade clearance
        // beyond four blocks for an increase in the nearest threat distance.
        static Point breakPin(Point at,Point warning,List<Point> close,Box body,double step,
                              Terrain terrain,Predicate<Point> allowed){
            if(close.size()<2||close.size()>16||!at.finite()||!warning.finite()
                    ||!close.contains(warning)||!allowed.test(at))return null;
            double old=at.horizontalDistance(warning);
            if(old<=EPS||old>=4)return null;
            for(var p:close)if(!p.finite()||at.horizontalDistance(p)+EPS<old)return null;
            Point best=null;double clearance=old+EPS;
            double angle=Math.atan2(at.z-warning.z,at.x-warning.x);
            for(int i=-8;i<=8;i++){
                double a=angle+i*Math.PI/16;
                var next=advance(at,new Point(at.x+Math.cos(a),at.y,at.z+Math.sin(a)),.24,body,step,terrain,allowed);
                if(next==null)continue;
                double gap=next.horizontalDistance(warning);
                for(var p:close){
                    double after=next.horizontalDistance(p);
                    if(after+EPS<Math.min(4,at.horizontalDistance(p))){gap=-1;break;}
                    gap=Math.min(gap,after);
                }
                if(gap>clearance){best=next;clearance=gap;}
            }
            return best;
        }
        record Burst(int start,Point origin,double dx,double dz){
            static Burst observe(int age,Point at,Point source){
                double d=at.horizontalDistance(source);
                if(age<0||!at.finite()||!source.finite()||!(d>8&&d<=24))return null;
                return new Burst(age,at,(at.x-source.x)/d,(at.z-source.z)/d);
            }
            boolean active(int age){return age>start&&age-start<=30;}
            Point escape(int age,Point at,List<Point> close,Box body,double step,Terrain terrain,Predicate<Point> allowed){
                if(!active(age)||!at.finite()||close.size()>16||!allowed.test(at)||at.horizontalDistance(origin)>=6)return null;
                Point best=null;double bestScore=0;
                for(int side:new int[]{1,-1})for(double back:new double[]{0,.7}){
                    var goal=new Point(at.x+back*dx-side*dz,at.y,at.z+back*dz+side*dx);
                    var next=advance(at,goal,.24,body,step,terrain,allowed);
                    if(next==null||next.horizontalDistance(origin)<=at.horizontalDistance(origin)+EPS)continue;
                    double score=next.horizontalDistance(origin);
                    for(var guard:close){
                        if(!guard.finite())return null;
                        double gap=next.horizontalDistance(guard),old=at.horizontalDistance(guard);
                        if(gap+EPS<Math.min(4,old)){score=-1;break;}
                        score+=Math.min(5,gap)-Math.min(5,old);
                    }
                    if(score>bestScore){best=next;bestScore=score;}
                }
                return best;
            }
        }
        // Only current visible, attacking bodies enter this list. Prefer room progress
        // outside the overlap. Inside, a short retreat is legal if it improves minimum
        // clearance without closing on another nearby guard.
        static Point spaceGroup(Point at,Point aim,List<Point> close,Box body,double step,
                                Terrain terrain,Predicate<Point> allowed){
            if(close.size()<2||close.size()>16||!at.finite()||!aim.finite()||!allowed.test(at))return null;
            double margin=7.5,minimum=margin;
            for(var guard:close){
                if(!guard.finite())return null;
                minimum=Math.min(minimum,at.horizontalDistance(guard));
            }
            double distance=at.horizontalDistance(aim);
            if(distance<.25&&minimum>=margin)return null;
            double heading=Math.atan2(aim.z-at.z,aim.x-at.x);
            Point best=null;
            double bestScore=Double.NEGATIVE_INFINITY;
            for(int i=0;i<16;i++){
                double angle=heading+i*Math.PI/8;
                Point goal=new Point(at.x+Math.cos(angle),at.y,at.z+Math.sin(angle));
                Point next=advance(at,goal,.24,body,step,terrain,allowed);
                if(next==null)continue;
                double clearance=margin;
                for(var guard:close){
                    double after=next.horizontalDistance(guard);
                    if(after+EPS<Math.min(margin,at.horizontalDistance(guard))){clearance=-1;break;}
                    clearance=Math.min(clearance,after);
                }
                if(clearance<0)continue;
                double gain=distance-next.horizontalDistance(aim);
                if(minimum<margin?clearance<=minimum+EPS:gain<-.03)continue;
                double score=clearance-minimum+.35*gain;
                if(score>bestScore+EPS){best=next;bestScore=score;}
            }
            return best;
        }

        // Move around visible guards toward the next connected region. A
        // tangent chosen solely from a moving hostile can trace a closed orbit.
        static Point passGuard(Point at,Point aim,List<Point> close,Box body,double step,
                               Terrain terrain,Predicate<Point> allowed){
            if(!at.finite()||!aim.finite()||!allowed.test(at)||close.isEmpty()||close.size()>16)return null;
            double distance=at.horizontalDistance(aim);
            if(distance<.25)return null;
            double heading=Math.atan2(aim.z-at.z,aim.x-at.x);
            Point best=null;
            double bestScore=-.04;
            for(int i=0;i<16;i++){
                double angle=heading+i*Math.PI/8;
                Point goal=new Point(at.x+Math.cos(angle),at.y,at.z+Math.sin(angle));
                Point next=advance(at,goal,.24,body,step,terrain,allowed);
                if(next==null)continue;
                double gain=distance-next.horizontalDistance(aim);
                if(gain<-.03)continue;
                double clearance=0;
                boolean safe=true;
                for(var guard:close){
                    if(!guard.finite())return null;
                    double before=at.horizontalDistance(guard),after=next.horizontalDistance(guard);
                    if(after+EPS<Math.min(5,before)){safe=false;break;}
                    clearance+=Math.min(5,after)-Math.min(5,before);
                }
                if(!safe)continue;
                double score=gain+.25*clearance/close.size();
                if(score>bestScore+EPS){bestScore=score;best=next;}
            }
            return best;
        }
        // A short fan along the obstruction. Require an uninterrupted
        // three-block exit with eventual gain, no close pass through the
        // hostile, and a real adjacent supported first step. Only that
        // first step can be sent. Later ticks reacquire threats and terrain.
        static Point cornerStep(Point at,Point guard,Box body,double step,Terrain terrain,Predicate<Point> allowed){
            double gap=at.horizontalDistance(guard);
            if(!at.finite()||!guard.finite()||gap<1.75||gap>6||!allowed.test(at))return null;
            Point choice=null;
            double best=0;
            for(int i=0;i<16;i++){
                double angle=i*Math.PI/8,dx=Math.cos(angle),dz=Math.sin(angle);
                double toward=((guard.x-at.x)*dx+(guard.z-at.z)*dz)/gap;
                if(toward>.65)continue;
                // Project onto the complete segment, including points
                // between the three terrain probes.
                double t=Math.min(3,Math.max(0,toward*gap));
                double closest=Math.hypot(at.x+t*dx-guard.x,at.z+t*dz-guard.z);
                if(closest<Math.max(1.7,gap-.55))continue;
                Point last=at;
                for(int j=1;j<=3;j++){
                    var goal=traverse(last,at.x+j*dx,at.z+j*dz,body,step,terrain,allowed);
                    if(goal==null)break;
                    last=goal;
                    if(j!=3||goal.horizontalDistance(guard)<=gap+.03)continue;
                    double score=goal.horizontalDistance(guard)+2*closest;
                    if(score<=best)continue;
                    var start=advance(at,new Point(at.x+dx,at.y,at.z+dz),.24,body,step,terrain,allowed);
                    if(start!=null){choice=start;best=score;}
                }
            }
            return choice;
        }
        static Point flank(Point at,Point threat,Box body,double step,Terrain terrain,Predicate<Point> allowed){
            double distance=at.horizontalDistance(threat);
            if(!at.finite()||!threat.finite()||distance<=EPS||distance>8)return null;
            double dx=(at.x-threat.x)/distance,dz=(at.z-threat.z)/distance;
            // Keep the same tangent until blocked, keeping some separation
            // inside reach. Both alternatives use the ordinary swept step.
            double back=distance<4?.65:0;
            for(int side:new int[]{1,-1}){
                var goal=new Point(at.x+back*dx-side*dz,at.y,at.z+back*dz+side*dx);
                var next=advance(at,goal,.24,body,step,terrain,allowed);
                if(next!=null&&next.horizontalDistance(threat)>distance)return next;
            }
            return null;
        }
        // Controlled Beginner approach only. Prefer a conservative clear
        // shoulder and corridor to the visible eye. Does not call the planner,
        // inspect hidden targets, assign a hostile, reserve a head or pay.
        // Committed Standard aim cannot follow an enemy pushed sideways
        // while the volley charges. Never infer a hit from this short hold.
        static final class SightHold {
            private UUID target;
            private int first,last;
            private Point start;
            boolean settled(UUID key,int age,Point position){
                if(key==null||age<0||position==null||!position.finite()){target=null;return false;}
                if(!key.equals(target)||last+1!=age||start.horizontalDistance(position)>.18
                        ||Math.abs(start.y-position.y)>.12){
                    target=key;start=position;first=age;
                }
                last=age;
                return age-first>=2;
            }
        }
        static boolean standardLane(Point feet,Point eye,Terrain terrain){
            double horizontal=feet.horizontalDistance(eye);
            if(!feet.finite()||!eye.finite()||horizontal<.25||horizontal>10+EPS
                    ||Math.abs(eye.y-feet.y)>10)return false;
            double dx=(eye.x-feet.x)/horizontal,dz=(eye.z-feet.z)/horizontal;
            Point start=new Point(feet.x+1.6*dz,feet.y+1.8,feet.z-1.6*dx);
            Point last=start;
            for(int i=1;i<=16;i++){
                double f=i/16.0;
                Point to=new Point(start.x+(eye.x-start.x)*f,start.y+(eye.y-start.y)*f,start.z+(eye.z-start.z)*f);
                if(!terrain.clear(new Box(Math.min(last.x,to.x)-.5,Math.min(last.y,to.y)-.5,Math.min(last.z,to.z)-.5,
                        Math.max(last.x,to.x)+.5,Math.max(last.y,to.y)+.5,Math.max(last.z,to.z)+.5)))return false;
                last=to;
            }
            return true;
        }
        static Plan sightPath(Point start,Point target,Box body,double step,Terrain terrain,
                              Predicate<Point> allowed,Predicate<Point> visible){
            if(!start.finite()||!target.finite()||!allowed.test(start))return new Plan(List.of(),0,false);
            return search(start,256,16,at->neighbors(at,body,step,terrain,allowed),
                    at->at.horizontalDistance(target)<=16&&visible.test(at),
                    at->Math.max(0,at.horizontalDistance(target)-16));
        }
        private record Open(Point at,double cost,double estimate,long order){}
        static Plan search(Point start,int maximum,int radius,Function<Point,List<Point>> neighbors,
                           Predicate<Point> goal,ToDoubleFunction<Point> distance){
            if(!start.finite()||maximum<1||maximum>4096||radius<1||radius>48)return new Plan(List.of(),0,false);
            var from=new LinkedHashMap<Point,Point>();var costs=new HashMap<Point,Double>();
            var queue=new PriorityQueue<Open>(Comparator.comparingDouble(Open::estimate).thenComparingLong(Open::order));
            double initial=distance.applyAsDouble(start);if(!Double.isFinite(initial)||initial<0)return new Plan(List.of(),0,false);
            long order=0;from.put(start,null);costs.put(start,0.0);queue.add(new Open(start,0,initial,order++));
            Point best=start;double closest=initial;boolean complete=false;
            while(!queue.isEmpty()){
                var entry=queue.remove();var at=entry.at;
                if(entry.cost>costs.get(at)+EPS)continue;
                if(goal.test(at)){best=at;complete=true;break;}
                for(var next:neighbors.apply(at)){
                    if(!next.finite()||Math.abs(next.x-start.x)>radius||Math.abs(next.z-start.z)>radius)continue;
                    double length=at.horizontalDistance(next)+Math.abs(at.y-next.y);
                    if(length<=EPS)continue;
                    double cost=entry.cost+length;
                    if(cost>=costs.getOrDefault(next,Double.POSITIVE_INFINITY)-EPS)continue;
                    if(!from.containsKey(next)&&from.size()>=maximum)continue;
                    double remaining=distance.applyAsDouble(next);if(!Double.isFinite(remaining)||remaining<0)continue;
                    from.put(next,at);costs.put(next,cost);queue.add(new Open(next,cost,cost+remaining,order++));
                    if(remaining<closest-EPS){best=next;closest=remaining;}
                }
            }
            var points=new ArrayList<Point>();
            for(var at=best;!at.equals(start);at=from.get(at))points.add(at);
            Collections.reverse(points);return new Plan(List.copyOf(points),from.size(),complete);
        }
    }
    // END PURE WALKING PLANNER

    private void force(int x,int z){
        var chunk=new ChunkPos(x,z);if(priorForced.containsKey(chunk))return;
        h.assertTrue(priorForced.size()<MAX_CHUNKS,"Original GOD room residency remains bounded");
        boolean prior=dungeon.getForcedChunks().contains(chunk.toLong());
        priorForced.put(chunk,prior);if(!prior)dungeon.setChunkForced(x,z,true);
    }
    private void next(){phase++;phaseAt=age;route.clear();}
    private String status(){return "identity="+identity+" phase="+phase+" age="+age
            +" world="+p.serverLevel().dimension().location()+" position="+p.position()
            +" hp="+p.getHealth()+" mp="+HunterMana.current(p)+" boss="+(boss==null?"none":boss.getHealth())
            +" walking="+walkingStatus+" walking_inputs="+walkingInputs
            +" routes="+(probe==null?Map.of():probe.observations());}
    private void write(Map<Route,NativeGodCompatibilityProbe.Observation> observations){
        h.assertTrue(!written&&!paidInputs.isEmpty()&&paidLeaseRejected,"Original paid inputs and rejection evidence are required");
        var row=new LinkedHashMap<String,Object>();
        row.put("schema",1);row.put("status","passed");row.put("identity",identity);row.put("actor",p.getUUID().toString());
        row.put("scope","actual_protected_donor_GOD_combat_routes_not_God_victory_or_loot");
        row.put("divine_attempt",parent.attempt().toString());row.put("divine_return",parent.returnReceipt().toString());
        row.put("gate",gate.getUUID().toString());row.put("instance",instance.id().toString());row.put("boss",boss.getUUID().toString());
        row.put("original_factory_body",originals.contains(boss));row.put("native_god_protection",true);
        row.put("native_shadow_identity",MonarchIdentity.complete(p));
        row.put("native_divine_blade",GodDominion.wieldsDivineBlade(p.damageSources().playerAttack(p)));
        row.put("initial_boss_health",initialHealth);row.put("initial_boss_max",initialMaximum);
        row.put("final_boss_health",boss.getHealth());row.put("final_boss_max",boss.getMaxHealth());
        row.put("routes",observations);row.put("required_routes",required);row.put("paid_inputs",paidInputs);
        row.put("public_scope_rejected",true);row.put("original_paid_lease_replay_rejected",paidLeaseRejected);
        if(contextual()){
            row.put("contextual",java.util.Objects.requireNonNull(contextualReceipt));
            row.put("approach_inputs",List.copyOf(approachInputs));
        }
        row.put("native_ticks",age);row.put("maximum_ticks",MAX_TICKS);row.put("boss_defeated",false);
        row.put("walking",Map.of("inputs",walkingInputs,"plans",walkingPlans,"prefixes",walkingPrefixes,
                "observed_regions",walkingRegions.size(),"last_status",walkingStatus));
        try{
            var path=Path.of("shared-monarch-evidence",identity,contextual()?"god.contextual.json":"god.original.json");Files.createDirectories(path.getParent());
            Files.writeString(path,new GsonBuilder().setPrettyPrinting().create().toJson(row)+"\n",StandardOpenOption.CREATE_NEW);
        }catch(java.io.IOException failure){throw new IllegalStateException("Preserve original GOD observation",failure);}
        written=true;
    }
    @Override public void close(){
        if(closed)return;closed=true;
        if(observingImpacts){observingImpacts=false;NeoForge.EVENT_BUS.unregister(raidObserver);}
        if(probe!=null)probe.close();NeoForge.EVENT_BUS.unregister(joined);
        if(dungeon!=null)for(var entry:priorForced.entrySet())if(!entry.getValue())
            dungeon.setChunkForced(entry.getKey().x,entry.getKey().z,false);
        // The outer original actor owns travel/cleanup. No clear, defeat,
        // drop, return, identity or resource is supplied by this observer.
    }
}
