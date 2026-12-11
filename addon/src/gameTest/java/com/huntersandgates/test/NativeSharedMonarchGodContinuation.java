package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.classes.HunterAdvancements;
import com.huntersandgates.monarch.MonarchEndgameQualification;
import com.huntersandgates.monarch.god.NativeGodQualification;
import com.huntersandgates.monarch.god.gametest.NativeGodCompatibilityProbe;
import com.huntersandgates.monarch.god.gametest.NativeGodCompatibilityProbe.Route;
import com.huntersandgates.platform.*;
import com.huntersandgates.power.*;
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
import java.util.function.Consumer;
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
    private final ArrayDeque<BlockPos> route=new ArrayDeque<>();
    private final Set<Route> required;
    private DatapackGateEntity gate;
    private ServerLevel dungeon;
    private DungeonInstanceSavedData.Instance instance;
    private DungeonInstanceSavedData.PlacedRoom room;
    private DungeonInstanceSavedData.EncounterState encounter;
    private DungeonMobEntity boss;
    private NativeGodCompatibilityProbe probe;
    private int age,phase,phaseAt,lastMelee=-40,lastCast=-40,lastPlan=-40;
    private float initialHealth,initialMaximum;
    private boolean closed,paidLeaseRejected,written;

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
        if(age%200==0)System.out.println("HG_SHARED_GOD_PROGRESS "+status());
        if(phase==0){open();next();return false;}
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
            for(int x=room.bounds().min().getX()>>4;x<=room.bounds().max().getX()>>4;x++)
                for(int z=room.bounds().min().getZ()>>4;z<=room.bounds().max().getZ()>>4;z++)force(x,z);
            next();return false;
        }
        h.assertTrue(parent.current(p)&&NativeGodQualification.earned(p)&&p.serverLevel()==dungeon,
                "Native dimension custody retains the exact earned Divine parent");
        if(phase==2){
            h.assertTrue(age-phaseAt<2400,"Original GOD activation and supported approach must finish: "+status());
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
    private void open(){
        var site=p.blockPosition().offset(1,0,1);var area=new AABB(site).inflate(4);
        h.assertTrue(home.getEntitiesOfClass(DatapackGateEntity.class,area).isEmpty()
                        &&GateOpener.openAt(home,site,0,DUNGEON,DungeonRank.GOD),
                "The public opener creates a separately registered GOD gate");
        var gates=home.getEntitiesOfClass(DatapackGateEntity.class,area);
        h.assertTrue(gates.size()==1,"Exactly one original GOD gate");gate=gates.getFirst();
        gate.mobInteract(p,InteractionHand.MAIN_HAND);
        var snapshot=GateEntryManager.buildSnapshot(p,gate,"");
        System.out.println("HG_SHARED_GOD_ENTRY "+new GsonBuilder().create().toJson(
                Map.of("identity",identity,"actor",p.getUUID(),"snapshot",snapshot.toString())));
        h.assertTrue(snapshot.getBoolean("soloAllowed")&&snapshot.getInt("gateRank")==9&&snapshot.getInt("hunterRankScore")==6,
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
    private void cast(String root){
        if(age-lastCast<24||AbilityCooldowns.remainingTicks(p,"huntersgates",root)>0)return;
        var ability=PowerCatalog.get().abilities().get(root);
        h.assertTrue(ability!=null&&HunterSkills.hasLearned(p,ability.name()),"Only an originally learned native kit enters GOD combat: "+root);
        var receipts=new ArrayList<NativeCastCommits.Receipt>();double before=HunterMana.current(p);
        try(var watch=NativeCastCommits.observe(p,1,receipts::add).orElseThrow()){
            HunterAbilityRegistry.cast(p,ability.name());
        }
        lastCast=age;
        if(receipts.isEmpty()){
            h.assertTrue(HunterMana.current(p)==before,"A refused native input cannot secretly withdraw or supply mana");return;
        }
        h.assertTrue(receipts.size()==1&&receipts.getFirst().ability()==ability&&receipts.getFirst().actorId().equals(p.getUUID())
                        &&receipts.getFirst().paidAmount()>0&&!receipts.getFirst().borrowed()
                        &&receipts.getFirst().paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA
                        &&before-HunterMana.current(p)==receipts.getFirst().paidAmount()
                        &&AbilityCooldowns.remainingTicks(p,"huntersgates",root)>0,
                "Every positive native GOD kit input owns one exact canonical payment and clock");
        h.assertTrue(paidInputs.size()<128,"Original GOD input observations remain bounded");
        paidInputs.add(Map.of("ability",root,"receipt",receipts.getFirst().eventId().toString(),
                "native_tick",p.server.getTickCount(),"paid",receipts.getFirst().paidAmount(),
                "mana_before",before,"mana_after",HunterMana.current(p)));
    }

    private void face(Vec3 at){
        var d=at.subtract(p.getEyePosition());float yaw=(float)Math.toDegrees(Math.atan2(-d.x,d.z));
        float pitch=(float)-Math.toDegrees(Math.atan2(d.y,Math.sqrt(d.x*d.x+d.z*d.z)));
        p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Rot(yaw,pitch,p.onGround()));
    }
    private boolean supported(BlockPos at){
        var delta=Vec3.atBottomCenterOf(at).subtract(p.position());
        return dungeon.hasChunkAt(at)&&dungeon.hasChunkAt(at.below())
                &&dungeon.getBlockState(at.below()).isFaceSturdy(dungeon,at.below(),Direction.UP)
                &&PowerCombat.isLoadedAndUnobstructed(dungeon,p,p.getBoundingBox().move(delta));
    }
    private void walk(Vec3 destination,Entity target){
        if(!PowerCombat.hasLoadedBlockSupport(dungeon,p))return;
        if(route.isEmpty()||age-lastPlan>=20){
            route.clear();lastPlan=age;var start=p.blockPosition();var queue=new ArrayDeque<BlockPos>();
            var from=new LinkedHashMap<BlockPos,BlockPos>();from.put(start,null);queue.add(start);BlockPos found=null;
            while(!queue.isEmpty()&&from.size()<=MAX_PATH_CELLS){
                var at=queue.removeFirst();
                if(Vec3.atBottomCenterOf(at).distanceToSqr(destination)<4){found=at;break;}
                for(var direction:List.of(Direction.NORTH,Direction.SOUTH,Direction.EAST,Direction.WEST)){
                    var next=at.relative(direction);
                    if(Math.abs(next.getX()-start.getX())>48||Math.abs(next.getZ()-start.getZ())>48
                            ||from.containsKey(next)||!supported(next))continue;
                    from.put(next,at);queue.add(next);if(from.size()>=MAX_PATH_CELLS)break;
                }
            }
            if(found!=null)while(!found.equals(start)){route.addFirst(found);found=from.get(found);}
        }
        while(!route.isEmpty()&&Vec3.atBottomCenterOf(route.peekFirst()).distanceToSqr(p.position())<.08)route.removeFirst();
        if(route.isEmpty())return;
        var direction=Vec3.atBottomCenterOf(route.peekFirst()).subtract(p.position()).multiply(1,0,1);
        if(direction.lengthSqr()<1e-8)return;var delta=direction.normalize().scale(Math.min(.24,direction.length()));
        var next=p.position().add(delta);var feet=BlockPos.containing(next);
        if(!supported(feet)||!PowerCombat.isLoadedAndUnobstructed(dungeon,p,p.getBoundingBox().move(delta)))return;
        if(target!=null)face(target.getEyePosition());else face(next.add(0,p.getEyeHeight(),0));
        var before=p.position();double mana=HunterMana.current(p);float health=p.getHealth();
        p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.PosRot(next.x,next.y,next.z,p.getYRot(),p.getXRot(),p.onGround()));
        h.assertTrue(p.position().distanceTo(before)<=.240001&&Math.abs(p.getY()-before.y)<1e-7
                        &&HunterMana.current(p)==mana&&p.getHealth()==health,
                "Supported native walking changes no resource or vertical travel authority");
    }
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
        row.put("native_ticks",age);row.put("maximum_ticks",MAX_TICKS);row.put("boss_defeated",false);
        try{
            var path=Path.of("shared-monarch-evidence",identity,"god.original.json");Files.createDirectories(path.getParent());
            Files.writeString(path,new GsonBuilder().setPrettyPrinting().create().toJson(row)+"\n",StandardOpenOption.CREATE_NEW);
        }catch(java.io.IOException failure){throw new IllegalStateException("Preserve original GOD observation",failure);}
        written=true;
    }
    @Override public void close(){
        if(closed)return;closed=true;if(probe!=null)probe.close();NeoForge.EVENT_BUS.unregister(joined);
        if(dungeon!=null)for(var entry:priorForced.entrySet())if(!entry.getValue())
            dungeon.setChunkForced(entry.getKey().x,entry.getKey().z,false);
        // The outer original actor owns travel/cleanup. No clear, defeat,
        // drop, return, identity or resource is supplied by this observer.
    }
}
