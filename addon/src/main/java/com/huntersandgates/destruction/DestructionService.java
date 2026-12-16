package com.huntersandgates.destruction;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.integration.SaveCheckpointGuard;
import com.huntersandgates.monster.MonsterGuardEntity;
import com.huntersandgates.tournament.TournamentService;
import com.mojang.logging.LogUtils;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.solocraft.entity.HunterEntity;

/** Explicit attack impacts, saved block ownership and funded repair; no render-time terrain changes. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class DestructionService {
    public static final TagKey<Block> IMMUNE=tag("destruction_immune"),FRAGILE=tag("destruction_fragile"),REINFORCED=tag("destruction_reinforced");
    private static final int MAX_JOBS=128,MAX_QUEUED_POSITIONS=32768,MAX_REQUESTS_PER_ACTOR_TICK=16;
    private static final UUID PUBLIC_FUNDER=new UUID(0,0);
    private static final Map<MinecraftServer,DestructionSavedData> DATA=new WeakHashMap<>();
    private static final Map<MinecraftServer,Session> SESSIONS=java.util.Collections.synchronizedMap(new WeakHashMap<>());
    private static final ThreadLocal<Map<DestructionLedger.Key,BlockState>> WRITING=ThreadLocal.withInitial(HashMap::new);
    public record Snapshot(long revision,boolean healthy,boolean canEdit,DestructionPolicy policy,int pending,int conflicts,String notice){}
    private static final class Pending {
        final UUID actor,incident;
        final ResourceKey<Level> dimension;
        final List<BlockPos> cells;
        final DestructionProfile profile;
        final double power;
        final long admitted;
        final int cap;
        int cursor,written;
        Pending(LivingEntity actor,UUID incident,List<BlockPos> cells,DestructionProfile profile,double power,int cap,long now) {
            this.actor=actor.getUUID();this.incident=incident;dimension=actor.level().dimension();this.cells=cells;
            this.profile=profile;this.power=power;this.cap=cap;admitted=now;
        }
    }
    private static final class Session {
        final ArrayDeque<Pending> pending=new ArrayDeque<>();
        final Map<UUID,Integer> requests=new HashMap<>();
        long tick=-1,policyRevision;
        DestructionPolicy lastPolicy;
        int inspected,mutated,particles,queued,repairCursor,sectionCursor,refundCursor,submissions,observations;
        long observationCursor;
        com.huntersandgates.transport.service.TransportState projectionTarget;
        boolean repairing,projecting;
        volatile com.huntersandgates.citylife.InstalledCounters retail;
        void budget(long now){if(tick!=now){tick=now;inspected=mutated=particles=submissions=observations=0;requests.clear();}}
        long revisionFor(DestructionPolicy policy) {
            if(lastPolicy==null)lastPolicy=policy;
            else if(!lastPolicy.equals(policy)) {
                policyRevision=Math.incrementExact(policyRevision);lastPolicy=policy;
            }
            return policyRevision;
        }
    }
    private DestructionService(){}
    private static TagKey<Block> tag(String id){return TagKey.create(Registries.BLOCK,ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,id));}
    public static DestructionLedger.Key key(ServerLevel level,BlockPos pos){return new DestructionLedger.Key(level.dimension().location().toString(),pos.asLong());}
    public static boolean canEdit(ServerPlayer player){return player!=null&&(CountryServer.canEdit(player)||player.hasPermissions(2));}
    public static DestructionSavedData data(MinecraftServer server){return load(server,false);}
    /** One bounded saved-journal replay before this particular transport ledger
     * is exposed. No chunks are requested and no restoration is inferred. */
    public static void prepareTransport(MinecraftServer server,com.huntersandgates.transport.service.TransportState transport) {
        var session=SESSIONS.computeIfAbsent(server,ignored->new Session());
        if(session.projecting||session.projectionTarget==transport&&transport.destructionProjectionReady())return;
        transport.destructionProjectionReady(false);
        var saved=data(server);if(!saved.healthy(server.overworld().getSeed()))return;
        session.projecting=true;
        try {
            // The journal codec already enforces MAX_ENTRIES (8192). This
            // synchronous startup barrier prevents offscreen travel preceding
            // reconciliation; routine observation below remains 32 per tick.
            for(var entry:saved.ledger().entries())DestructionIntegrationEvents.observe(server,entry,false);
            session.projectionTarget=transport;transport.destructionProjectionReady(true);
        } finally {session.projecting=false;}
    }
    private static void observeJournal(MinecraftServer server,DestructionLedger ledger,Session session) {
        if(session.projecting||session.observations>=32)return;
        var batch=ledger.entriesAfter(session.observationCursor,32-session.observations);
        if(batch.isEmpty()){session.observationCursor=0;batch=ledger.entriesAfter(0,32-session.observations);}
        for(var entry:batch){session.observationCursor=entry.id();session.observations++;DestructionIntegrationEvents.observe(server,entry,false);}
    }
    private static void cancelDamage(MinecraftServer server,DestructionLedger ledger,DestructionLedger.Entry entry) {
        DestructionIntegrationEvents.observe(server,entry,true);
        ledger.cancelDamage(entry.id());
    }
    private static DestructionSavedData load(MinecraftServer server,boolean fresh) {
        if(server==null||!server.isSameThread()||server.overworld()==null)throw new IllegalStateException("Destruction requires the owning server thread");
        if(DATA.containsKey(server))return DATA.get(server);
        var storage=server.overworld().getDataStorage();
        var factory=new SavedData.Factory<DestructionSavedData>(() -> new DestructionSavedData(server.overworld().getSeed()),DestructionSavedData::load,null);
        var saved=storage.get(factory,DestructionSavedData.NAME);
        if(saved==null) {
            var root=server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
            if(SaveCheckpointGuard.mayHaveCheckpoint(root.resolve("data"),DestructionSavedData.NAME)) {
                saved=DestructionSavedData.unreadable();LogUtils.getLogger().error("Hunters & Gates preserved unreadable destruction checkpoint.");
            }else {
                saved=new DestructionSavedData(server.overworld().getSeed());
                var owner=server.getSingleplayerProfile();
                if(fresh&&!server.isDedicatedServer()&&owner!=null) {
                    var initial=NewWorldDestructionHandoff.consume(root,owner.getId());
                    if(initial.isPresent())saved.ledger().policy(initial.get());
                }
                storage.set(DestructionSavedData.NAME,saved);
            }
        }
        DATA.put(server,saved);return saved;
    }
    public static Snapshot snapshot(ServerPlayer viewer) {
        var saved=data(viewer.getServer());boolean healthy=saved.healthy(viewer.getServer().overworld().getSeed());
        if(!healthy)return new Snapshot(0,false,false,DestructionPolicy.defaults(),0,0,"Saved destruction data is unavailable and has been preserved.");
        int pending=0,conflicts=0;
        for(var entry:saved.ledger().entries()){if(entry.active())pending++;if(entry.status()==DestructionLedger.Status.CONFLICT)conflicts++;}
        String notice=DestructionCityBridge.available()?"Public rebuilding uses eligible city workshops and existing funds."
                :"Public rebuilding awaits city services. Recorded repairs can be sponsored with /hgdestruction repair.";
        long interrupted=saved.sections().stream().filter(s->s.cancelled).count();
        if(interrupted>0)notice+=" "+interrupted+" structural jobs stopped when their authority became unavailable.";
        if(saved.ledger().jobs().stream().anyMatch(j->j.closed()&&j.available()>0))notice+=" Some paid repair requests are awaiting settlement.";
        var policy=saved.ledger().policy();
        var session=SESSIONS.computeIfAbsent(viewer.getServer(),ignored->new Session());
        return new Snapshot(session.revisionFor(policy),true,canEdit(viewer),policy,pending,conflicts,notice);
    }
    public static Snapshot apply(ServerPlayer viewer,long expectedRevision,DestructionPolicy policy) {
        Snapshot old=snapshot(viewer);String reason=null;
        if(!old.healthy())return old;
        if(!old.canEdit())reason="Only the world owner or a server operator can change these settings.";
        else if(old.revision()!=expectedRevision)reason="Destruction settings changed. Reload the current settings before applying.";
        if(reason!=null)return new Snapshot(old.revision(),old.healthy(),old.canEdit(),old.policy(),old.pending(),old.conflicts(),reason);
        var saved=data(viewer.getServer());saved.ledger().policy(policy);saved.setDirty();
        if(!policy.physical())cancelPending(viewer.getServer());
        Snapshot next=snapshot(viewer);
        return new Snapshot(next.revision(),true,next.canEdit(),next.policy(),next.pending(),next.conflicts(),"Destruction settings saved.");
    }
    public static void impact(LivingEntity actor,UUID attackId,Vec3 center,DestructionProfile profile,double radius,double power) {
        if(!DestructionGeometry.valid(center)||!Double.isFinite(radius)||radius<=0)return;
        submit(actor,attackId,center,()->DestructionGeometry.impact(center,Math.min(radius,DestructionGeometry.MAX_RADIUS)),profile,power);
    }
    public static void beam(LivingEntity actor,UUID attackId,Vec3 start,Vec3 end,DestructionProfile profile,double radius,double power) {
        if(!Double.isFinite(radius)||radius<=0||!DestructionGeometry.valid(start)||!DestructionGeometry.valid(end))return;
        submit(actor,attackId,end,()->DestructionGeometry.beam(start,end,Math.min(radius,3)),profile,power);
    }
    private static void submit(LivingEntity actor,UUID attackId,Vec3 effect,Supplier<List<BlockPos>> geometry,DestructionProfile profile,double power) {
        if(actor==null||attackId==null||profile==null||!Double.isFinite(power)||power<=0
                ||!(actor.level() instanceof ServerLevel level)||!liveActor(level,actor)||!DestructionGeometry.valid(effect))return;
        var server=level.getServer();var saved=data(server);if(!saved.healthy(server.overworld().getSeed()))return;
        var ledger=saved.ledger();var policy=ledger.policy();if(!policy.admits(source(actor)))return;
        var session=SESSIONS.computeIfAbsent(server,ignored->new Session());long now=server.overworld().getGameTime();session.budget(now);
        int requests=session.requests.getOrDefault(actor.getUUID(),0);
        if(requests>=MAX_REQUESTS_PER_ACTOR_TICK||session.submissions>=64||session.pending.size()>=MAX_JOBS||session.queued>=MAX_QUEUED_POSITIONS)return;
        if(!ledger.acceptAttack(attackId,now))return;
        session.requests.put(actor.getUUID(),requests+1);session.submissions++;saved.setDirty();
        if(!policy.physical()) {
            if(session.particles++<16&&loaded(level,BlockPos.containing(effect)))
                level.sendParticles(ParticleTypes.CLOUD,effect.x,effect.y,effect.z,8,.35,.3,.35,.025);
            return;
        }
        // Geometry is deliberately lazy: OFF, VISUAL, duplicate and saturated requests never sample blocks.
        List<BlockPos> cells=geometry.get();if(cells.isEmpty()||session.queued+cells.size()>MAX_QUEUED_POSITIONS)return;
        var gate=DestructionCityBridge.incidentFor(level,actor,BlockPos.containing(effect));
        if(gate.isPresent()&&!saved.markGateIncident(gate.get()))return;
        UUID incident=gate.orElseGet(()->UUID.nameUUIDFromBytes(("hg-local-damage:"+level.dimension().location()+":"
                +Math.floorDiv((int)Math.floor(effect.x),64)+":"+Math.floorDiv((int)Math.floor(effect.z),64)+":"+Math.floorDiv(now,24000)).getBytes(StandardCharsets.UTF_8)));
        session.pending.add(new Pending(actor,incident,cells,profile,Math.min(power,1_000_000),profile.blockLimit(policy.mode()),now));
        session.queued+=cells.size();
    }
    private static DestructionPolicy.Source source(LivingEntity actor) {
        if(actor instanceof ServerPlayer)return DestructionPolicy.Source.PLAYER;
        if(actor instanceof HunterEntity)return DestructionPolicy.Source.NPC;
        return actor instanceof MonsterGuardEntity||actor.getType().getCategory()==MobCategory.MONSTER||actor.getPersistentData().hasUUID("hs_gate_break_id")
                ?DestructionPolicy.Source.MONSTER:DestructionPolicy.Source.NPC;
    }
    private static boolean authority(ServerLevel level,LivingEntity actor) {
        return level!=null&&actor!=null&&level.getServer().isSameThread()&&level.dimension().equals(Level.OVERWORLD)
                &&!actor.isRemoved()&&!actor.isSpectator()&&actor.level()==level&&level.getEntity(actor.getUUID())==actor
                &&loaded(level,actor.blockPosition())&&!TournamentService.protectedEntity(actor);
    }
    private static boolean liveActor(ServerLevel level,LivingEntity actor){return authority(level,actor)&&actor.isAlive();}
    public static boolean loaded(ServerLevel level,BlockPos pos){return DestructionCityBridge.loaded(level,pos);}
    /** Read-only exclusion for the older explosion journal; unknown ownership cannot be reassigned. */
    public static boolean excludesLegacyRepair(ServerLevel level,BlockPos pos) {
        if(!loaded(level,pos)||level.getServer().overworld()==null)return true;
        var saved=DATA.get(level.getServer());
        return saved==null||!saved.healthy(level.getServer().overworld().getSeed())
                ||saved.ledger().activeEntry(key(level,pos)).isPresent();
    }
    /** No data initialization during terrain generation; observe actual changes to already tracked cells. */
    public static void externalMutation(ServerLevel level,BlockPos pos) {
        if(!level.getServer().isSameThread()||level.getServer().overworld()==null)return;
        var saved=DATA.get(level.getServer());if(saved==null||!saved.healthy(level.getServer().overworld().getSeed()))return;
        var key=key(level,pos);BlockState expected=WRITING.get().get(key);
        if(expected!=null&&level.getBlockState(pos)==expected)return;
        if(saved.ledger().externalEdit(key,level.getServer().overworld().getGameTime())) {
            saved.setDirty();level.destroyBlockProgress(crackId(pos),pos,-1);
            saved.ledger().entry(key).ifPresent(entry->DestructionIntegrationEvents.observe(level.getServer(),entry,false));
        }
        recheckSupports(saved,level,pos);
    }
    private static boolean ownedWrite(ServerLevel level,BlockPos pos,BlockState state,int flags) {
        var key=key(level,pos);if(WRITING.get().putIfAbsent(key,state)!=null)return false;
        try{return level.setBlock(pos,state,flags);}finally{WRITING.get().remove(key);}
    }
    private static int crackId(BlockPos pos){return -1-Math.floorMod(Long.hashCode(pos.asLong()),Integer.MAX_VALUE-1);}
    private static boolean protectedArea(DestructionSavedData saved,ServerLevel level,BlockPos pos) {
        if(!loaded(level,pos)||TournamentService.protectedBlock(level,pos)||DestructionCityBridge.trainingProtected(level,pos))return true;
        String dimension=level.dimension().location().toString();
        return saved.zones().stream().anyMatch(zone->zone.contains(dimension,pos));
    }
    private static boolean protectedPosition(DestructionSavedData saved,ServerLevel level,BlockPos pos) {
        if(protectedArea(saved,level,pos))return true;
        var property=DestructionCityBridge.propertyAt(level,pos);
        return property.kind()==DestructionCityBridge.PropertyKind.UNAVAILABLE
                ||!saved.ledger().policy().playerProperty()&&property.kind()==DestructionCityBridge.PropertyKind.PRIVATE;
    }
    private static boolean eligibleBlock(ServerLevel level,BlockPos pos,BlockState state,DestructionProfile profile,DestructionPolicy policy) {
        if(state.isAir()||state.hasBlockEntity()||level.getBlockEntity(pos)!=null||!state.getFluidState().isEmpty()
                ||state.is(IMMUNE)||state.is(BlockTags.WITHER_IMMUNE)||state.is(Blocks.NETHER_PORTAL)||state.is(Blocks.END_PORTAL)
                ||state.is(Blocks.END_PORTAL_FRAME)||state.is(Blocks.SPAWNER)||state.is(DestructionBlocks.RUBBLE.get())||state.is(DestructionBlocks.SCORCHED.get()))return false;
        double hardness=state.getDestroySpeed(level,pos);if(hardness<0||!Double.isFinite(hardness))return false;
        if(state.is(FRAGILE))hardness=Math.min(hardness,.5);
        return (profile!=DestructionProfile.FRAIL_BREACH||state.is(FRAGILE))&&hardness<=profile.maxHardness(policy.mode());
    }
    private static boolean mayBreak(ServerLevel level,LivingEntity actor,BlockPos pos,BlockState before) {
        if(!before.canEntityDestroy(level,pos,actor)||!EventHooks.onEntityDestroyBlock(actor,pos,before))return false;
        if(actor instanceof ServerPlayer player) {
            return level.mayInteract(player,pos)&&!NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level,pos,before,player)).isCanceled();
        }
        return EventHooks.canEntityGrief(level,actor);
    }
    private static boolean damage(DestructionSavedData saved,Session session,ServerLevel level,LivingEntity actor,UUID incident,
                                  BlockPos pos,DestructionProfile profile,double power,boolean structural) {
        if(protectedPosition(saved,level,pos)||!legacyClear(level,pos)||!structural&&pos.equals(actor.blockPosition().below()))return false;
        BlockState before=level.getBlockState(pos);var ledger=saved.ledger();var policy=ledger.policy();
        if(!eligibleBlock(level,pos,before,profile,policy)||!mayBreak(level,actor,pos,before))return false;
        var key=key(level,pos);if(ledger.activeEntry(key).isPresent())return false;
        String original=DestructionBlockStates.encode(before);
        double resistance=before.is(FRAGILE)?.5:Math.max(.5,before.getDestroySpeed(level,pos))*3;
        if(before.is(REINFORCED))resistance*=3;
        long now=level.getServer().overworld().getGameTime();
        if(!ledger.accumulate(key,original,structural?resistance:profile.force(power),resistance,now)) {
            ledger.fracture(key).ifPresent(f->level.destroyBlockProgress(crackId(pos),pos,Math.clamp((int)(f.damage()/f.resistance()*10),0,9)));
            return false;
        }
        if(!(structural?authority(level,actor):liveActor(level,actor))||level.getBlockState(pos)!=before||protectedPosition(saved,level,pos))return false;
        BlockState after=Blocks.AIR.defaultBlockState();
        if(profile.fire()&&!before.is(FRAGILE)&&!before.is(BlockTags.LOGS)&&!before.is(BlockTags.PLANKS)&&before.isSolidRender(level,pos))
            after=DestructionBlocks.SCORCHED.get().defaultBlockState();
        else if((profile.collapse()||structural)&&!before.is(FRAGILE)&&Math.floorMod(pos.hashCode(),3)==0
                &&loaded(level,pos.below())&&level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),Direction.UP))
            after=DestructionBlocks.RUBBLE.get().defaultBlockState();
        var staged=ledger.stageDamage(incident,actor.getUUID(),key,original,DestructionBlockStates.encode(after),now).orElse(null);
        if(staged==null)return false;
        saved.setDirty();
        DestructionIntegrationEvents.observe(level.getServer(),staged,false);
        session.mutated++; // Charge the attempt before any reentrant block callback.
        try{ownedWrite(level,pos,after,3);}
        catch(RuntimeException failure){LogUtils.getLogger().debug("Destruction block callback failed at {}",pos,failure);}
        if(!loaded(level,pos))return false; // Keep STAGED for bounded reconciliation once the chunk is available.
        BlockState actual=level.getBlockState(pos);
        level.destroyBlockProgress(crackId(pos),pos,-1);
        if(ledger.entry(staged.id()).filter(e->e.status()==DestructionLedger.Status.STAGED).isEmpty())return false;
        if(actual!=after) {
            if(actual==before)cancelDamage(level.getServer(),ledger,staged);else ledger.markConflict(staged.id(),now);
            recheckSupports(saved,level,pos);return false;
        }
        if(!ledger.confirmDamage(staged.id()))return false;
        DestructionIntegrationEvents.observe(level.getServer(),ledger.entry(staged.id()).orElseThrow(),false);
        if(session.particles++<16) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,before),pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,10,.4,.35,.4,.04);
            if(profile.fire())level.sendParticles(ParticleTypes.SMOKE,pos.getX()+.5,pos.getY()+.8,pos.getZ()+.5,5,.2,.3,.2,.02);
        }
        if(!structural&&policy.mode()!=DestructionPolicy.Mode.LIMITED)for(var section:saved.sections())
            if(!section.triggered&&section.dimension.equals(key.dimension())&&section.supports.contains(pos.asLong())) {
                refreshSupports(section,level);
                if(section.lost.size()*2>=section.supports.size()) {
                    section.triggered=true;section.cancelled=false;section.incident=incident;section.actor=actor.getUUID();section.source=source(actor);
                }
            }
        return true;
    }
    private static void refreshSupports(DestructionSavedData.Section section,ServerLevel level) {
        for(long encoded:section.supports) {
            BlockPos pos=BlockPos.of(encoded);if(!loaded(level,pos))continue;
            if(level.getBlockState(pos).isFaceSturdy(level,pos,Direction.UP))section.lost.remove(encoded);else section.lost.add(encoded);
        }
    }
    private static void recheckSupports(DestructionSavedData saved,ServerLevel level,BlockPos changed) {
        for(var section:saved.sections())if(section.dimension.equals(level.dimension().location().toString())&&section.supports.contains(changed.asLong())) {
            refreshSupports(section,level);
            boolean allPresent=section.supports.stream().allMatch(p->loaded(level,BlockPos.of(p))&&level.getBlockState(BlockPos.of(p)).isFaceSturdy(level,BlockPos.of(p),Direction.UP));
            if(allPresent)section.rearm();
            saved.setDirty();
        }
    }
    private static void cancelSection(DestructionSavedData saved,DestructionSavedData.Section section) {
        section.cancelled=true;section.cursor=section.volume();saved.setDirty();
    }
    public static void process(MinecraftServer server) {
        var saved=data(server);if(!saved.healthy(server.overworld().getSeed()))return;
        var ledger=saved.ledger();long before=ledger.changes(),now=server.overworld().getGameTime();
        var session=SESSIONS.computeIfAbsent(server,ignored->new Session());session.budget(now);var policy=ledger.policy();
        if(!policy.physical()) {
            cancelPending(server);
            for(var section:saved.sections())if(section.triggered&&!section.cancelled&&section.cursor<section.volume())cancelSection(saved,section);
        }
        int turns=session.pending.size();
        while(turns-->0&&!session.pending.isEmpty()&&session.inspected<policy.perTickInspections()&&session.mutated<policy.perTickMutations()) {
            Pending job=session.pending.removeFirst();var level=server.getLevel(job.dimension);
            LivingEntity actor=level!=null&&level.getEntity(job.actor) instanceof LivingEntity living?living:null;
            if(actor==null||!liveActor(level,actor)||!policy.admits(source(actor))||now-job.admitted>200){session.queued-=job.cells.size()-job.cursor;continue;}
            int work=0;
            while(job.cursor<job.cells.size()&&job.written<job.cap&&work++<64&&session.inspected<policy.perTickInspections()&&session.mutated<policy.perTickMutations()) {
                BlockPos pos=job.cells.get(job.cursor++);session.queued--;session.inspected++;
                if(damage(saved,session,level,actor,job.incident,pos,job.profile,job.power,false))job.written++;
            }
            if(job.cursor<job.cells.size()&&job.written<job.cap)session.pending.addLast(job);else session.queued-=job.cells.size()-job.cursor;
        }
        if(policy.physical())collapse(server,saved,session);
        if(server.getTickCount()%20==0)repair(server,saved,session);
        int maintenance=Math.min(32,Math.max(0,policy.perTickInspections()-session.inspected));
        var expired=ledger.expireFracturesBounded(now,maintenance);session.inspected+=expired.inspected();
        for(var fracture:expired.expired()) {
            var level=level(server,fracture.key());BlockPos pos=BlockPos.of(fracture.key().position());
            if(level!=null&&loaded(level,pos))level.destroyBlockProgress(crackId(pos),pos,-1);
        }
        if(ledger.changes()!=before)saved.setDirty();
        observeJournal(server,ledger,session);
    }
    private static void collapse(MinecraftServer server,DestructionSavedData saved,Session session) {
        var policy=saved.ledger().policy();var sections=saved.sections();if(sections.isEmpty())return;
        int checked=0;
        while(checked++<sections.size()&&session.inspected<policy.perTickInspections()&&session.mutated<policy.perTickMutations()) {
            if(session.sectionCursor>=sections.size())session.sectionCursor=0;
            var section=sections.get(session.sectionCursor++);if(!section.triggered||section.cancelled||section.cursor>=section.volume())continue;
            if(policy.mode()==DestructionPolicy.Mode.LIMITED||!policy.admits(section.source)){cancelSection(saved,section);continue;}
            var level=server.getLevel(ResourceKey.create(Registries.DIMENSION,ResourceLocation.parse(section.dimension)));
            LivingEntity actor=level!=null&&level.getEntity(section.actor) instanceof LivingEntity living?living:null;
            // A structural failure can outlive the attack, but cannot invent a permission-bearing source.
            if(actor==null||!authority(level,actor)){cancelSection(saved,section);continue;}
            for(int work=0;work<16&&section.cursor<section.volume()&&session.inspected<policy.perTickInspections()&&session.mutated<policy.perTickMutations();work++) {
                BlockPos pos=section.position(section.cursor);if(!loaded(level,pos))break;
                section.cursor++;session.inspected++;
                damage(saved,session,level,actor,section.incident,pos,DestructionProfile.COLOSSUS,100,true);saved.setDirty();
            }
        }
    }
    public static String resumeSection(ServerPlayer player,UUID id) {
        if(!canEdit(player))return "Only the world owner or an operator can resume a structural job.";
        var saved=data(player.getServer());if(!saved.healthy(player.getServer().overworld().getSeed()))return "Saved records are unavailable.";
        var section=saved.sections().stream().filter(s->s.id.equals(id)).findFirst().orElse(null);
        if(section==null||!section.triggered||!section.cancelled||!section.dimension.equals(player.level().dimension().location().toString()))return "No interrupted section in this dimension.";
        if(!saved.ledger().policy().physical()||!saved.ledger().policy().players())return "Enable physical player destruction before resuming.";
        section.actor=player.getUUID();section.source=DestructionPolicy.Source.PLAYER;section.cancelled=false;section.cursor=0;saved.setDirty();
        return "Structural work resumed with your current block permissions.";
    }
    public static String sponsor(ServerPlayer player,UUID incident) {
        var saved=data(player.getServer());if(!saved.healthy(player.getServer().overworld().getSeed()))return "Saved destruction records are unavailable.";
        if(!saved.ledger().incidents().contains(incident)||saved.ledger().progress(incident).pending()==0)return "No pending damage for that incident.";
        if(DestructionFunding.balance(player).isEmpty())return "The native wallet service is unavailable.";
        var job=saved.ledger().createRepairJob(incident,player.getUUID()).orElse(null);
        if(job==null)return "A repair job could not be admitted.";
        saved.setDirty();return "Repair sponsorship recorded: one native currency unit per restored block. Work waits for safe, loaded positions and available funds.";
    }
    /** Internal scheduler entry shares attack budgets; no caller can obtain an unfunded repair. */
    public static void processRepairs(MinecraftServer server) {
        var saved=data(server);if(!saved.healthy(server.overworld().getSeed()))return;
        var session=SESSIONS.computeIfAbsent(server,ignored->new Session());session.budget(server.overworld().getGameTime());
        long before=saved.ledger().changes();repair(server,saved,session);if(saved.ledger().changes()!=before)saved.setDirty();
        observeJournal(server,saved.ledger(),session);
    }
    /** One installation per server session. A new survey cannot remove an earlier veto. */
    public static void bindRetailRepairs(ServerLevel level, com.huntersandgates.citylife.InstalledCounters counters) {
        var server=level.getServer();
        if(!server.isSameThread()||level!=server.overworld()||counters==null||!counters.installedIn(level))
            throw new IllegalArgumentException("Expected the live Overworld");
        var session=SESSIONS.computeIfAbsent(server,ignored->new Session());
        if(session.repairing || session.retail!=null && session.retail!=counters)
            throw new IllegalStateException("Repair session already bound or in progress");
        session.retail=counters;
    }
    /** Existing installation identity only. Never creates a session, commissions a district
     * or loads a chunk. Off-thread hooks may check presence but must not use world state. */
    public static com.huntersandgates.citylife.InstalledCounters boundInstallation(MinecraftServer server) {
        var session = SESSIONS.get(server);
        return session == null ? null : session.retail;
    }

    private static boolean retailClear(Session session, ServerLevel level, DestructionSavedData saved,
                                       DestructionLedger.Entry entry) {
        if(session.retail==null)return true;
        try{return session.retail.permitsRepair(level,saved,entry);}
        catch(RuntimeException unavailable){return false;}
    }
    private static boolean legacyClear(ServerLevel level,BlockPos pos) {
        return DestructionCityBridge.legacyRepairOwnership(level,pos)==DestructionCityBridge.LegacyOwnership.ABSENT;
    }
    private static boolean payerAllowed(ServerLevel level,BlockPos pos,ServerPlayer payer,DestructionCityBridge.PropertyInfo property) {
        if(property.kind()==DestructionCityBridge.PropertyKind.UNAVAILABLE)return false;
        if(property.kind()==DestructionCityBridge.PropertyKind.PRIVATE
                &&(payer==null||!payer.getUUID().equals(property.ownerId())&&!canEdit(payer)))return false;
        return payer==null||level.mayInteract(payer,pos)&&DestructionCityBridge.mayAlter(payer,pos);
    }
    private static boolean restorationAllowed(DestructionSavedData saved,ServerLevel level,BlockPos pos,ServerPlayer payer) {
        return !protectedArea(saved,level,pos)&&legacyClear(level,pos)
                &&payerAllowed(level,pos,payer,DestructionCityBridge.propertyAt(level,pos));
    }
    private static boolean ownsRepair(DestructionSavedData saved,DestructionLedger.Entry entry) {
        return saved.ledger().entry(entry.id()).filter(e->e.status()==DestructionLedger.Status.DAMAGED
                &&e.key().equals(entry.key())&&e.incident().equals(entry.incident())).isPresent();
    }
    private static boolean observedOriginal(ServerLevel level,BlockPos pos,BlockState original) {
        return loaded(level,pos)&&level.getBlockState(pos)==original;
    }
    private static boolean restoreBlock(DestructionSavedData saved,Session session,ServerLevel level,DestructionLedger.Entry entry,BlockState original,ServerPlayer payer) {
        BlockPos pos=BlockPos.of(entry.key().position());BlockState damaged=level.getBlockState(pos);
        if(!ownsRepair(saved,entry)||!restorationAllowed(saved,level,pos,payer)
                ||!DestructionBlockStates.encode(damaged).equals(entry.damaged()))return false;
        if(!retailClear(session,level,saved,entry))return false;
        var snapshot=BlockSnapshot.create(level.dimension(),level,pos);boolean approved=false;
        try {
            session.mutated++; // The caller has reserved two attempts, including a possible rollback.
            ownedWrite(level,pos,original,2);
            if(observedOriginal(level,pos,original)&&ownsRepair(saved,entry)
                    &&!EventHooks.onBlockPlace(payer,snapshot,Direction.UP)
                    &&restorationAllowed(saved,level,pos,payer)&&ownsRepair(saved,entry)) {
                approved=true;level.updateNeighborsAt(pos,original.getBlock());
                if(observedOriginal(level,pos,original)&&ownsRepair(saved,entry)
                        &&restorationAllowed(saved,level,pos,payer))return true;
            }
        }catch(RuntimeException failure) {
            LogUtils.getLogger().debug("Reconstruction callback failed at {}",pos,failure);
            // A notification can throw after the authorized write has fully succeeded.
            if(approved&&observedOriginal(level,pos,original)&&ownsRepair(saved,entry)
                    &&restorationAllowed(saved,level,pos,payer))return true;
        }
        // A callback that changed this cell owns its new state; never roll an external edit back.
        if(observedOriginal(level,pos,original)&&ownsRepair(saved,entry)) {
            session.mutated++;
            try{ownedWrite(level,pos,damaged,3);}
            catch(RuntimeException failure){LogUtils.getLogger().debug("Reconstruction rollback callback failed at {}",pos,failure);}
        }
        // Settlement follows the observed state, including a rollback callback that threw after writing.
        return approved&&observedOriginal(level,pos,original)&&ownsRepair(saved,entry)
                &&restorationAllowed(saved,level,pos,payer);
    }
    private static UUID repairReceipt(UUID job,long entry) {
        return DestructionLedger.repairReceipt(job,entry);
    }
    private static boolean safeToRefund(ServerLevel level,DestructionLedger.Entry entry) {
        BlockPos pos=BlockPos.of(entry.key().position());
        // An unexpected replacement may contain a partially completed repair; preserve it and hold the credit.
        return loaded(level,pos)&&DestructionBlockStates.encode(level.getBlockState(pos)).equals(entry.damaged());
    }
    private static void repair(MinecraftServer server,DestructionSavedData saved,Session session) {
        if(session.repairing)return;
        session.repairing=true;
        try{repairWork(server,saved,session);}finally{session.repairing=false;}
    }
    private static void repairWork(MinecraftServer server,DestructionSavedData saved,Session session) {
        var ledger=saved.ledger();var policy=ledger.policy();long now=server.overworld().getGameTime();
        var entries=ledger.entries();if(entries.isEmpty())return;
        int visited=0,limit=Math.min(32,entries.size());
        while(visited++<limit&&session.inspected<policy.perTickInspections()) {
            if(session.repairCursor>=entries.size())session.repairCursor=0;
            var entry=entries.get(session.repairCursor++);if(!entry.active())continue;
            var level=level(server,entry.key());BlockPos pos=BlockPos.of(entry.key().position());if(level==null||!loaded(level,pos))continue;
            session.inspected++;
            String current=DestructionBlockStates.encode(level.getBlockState(pos));
            if(entry.status()==DestructionLedger.Status.STAGED) {
                if(current.equals(entry.damaged()))ledger.confirmDamage(entry.id());
                else if(current.equals(entry.original()))cancelDamage(server,ledger,entry);
                else ledger.markConflict(entry.id(),now);
                ledger.entry(entry.id()).ifPresent(observed->DestructionIntegrationEvents.observe(server,observed,false));
                continue;
            }
            if(!current.equals(entry.damaged())){ledger.markConflict(entry.id(),now);continue;}
            if(session.mutated+2>policy.perTickMutations())continue;
            if(now-entry.lastDamageTick()<policy.repairDelayTicks())continue;
            var clearance=DestructionCityBridge.clearance(server,entry.incident());
            if(clearance==DestructionGateRules.Clearance.ACTIVE||saved.isGateIncident(entry.incident())&&clearance!=DestructionGateRules.Clearance.CLEARED)continue;
            if(session.pending.stream().anyMatch(job->job.incident.equals(entry.incident()))
                    ||saved.sections().stream().anyMatch(s->s.triggered&&!s.cancelled&&s.cursor<s.volume()&&entry.incident().equals(s.incident)))continue;
            if(!level.getEntitiesOfClass(Mob.class,new AABB(pos).inflate(16),mob->mob.isAlive()
                    &&(mob.getTarget()!=null||mob.getType().getCategory()==MobCategory.MONSTER||mob.getPersistentData().hasUUID("hs_gate_break_id"))).isEmpty())continue;
            if(!level.getEntities((net.minecraft.world.entity.Entity)null,new AABB(pos),entity->entity instanceof LivingEntity||entity.canBeCollidedWith()).isEmpty())continue;
            BlockState original=DestructionBlockStates.decode(entry.original()).orElse(null);
            if(original==null||original.hasBlockEntity()||!original.getFluidState().isEmpty()){ledger.markConflict(entry.id(),now);continue;}
            if(!original.canSurvive(level,pos)||protectedArea(saved,level,pos)||!legacyClear(level,pos)
                    ||!retailClear(session,level,saved,entry))continue;
            var property=DestructionCityBridge.propertyAt(level,pos);
            var job=ledger.jobs().stream().filter(j->!j.closed()&&j.incident().equals(entry.incident())&&!j.funder().equals(PUBLIC_FUNDER))
                    .filter(j->{var p=server.getPlayerList().getPlayer(j.funder());return p!=null
                            &&DestructionFunding.balance(p).orElse(0)>=1&&payerAllowed(level,pos,p,property);}).findFirst().orElse(null);
            ServerPlayer sponsor=job==null?null:server.getPlayerList().getPlayer(job.funder());
            var quote=sponsor==null&&policy.automaticPublicRepairs()&&clearance==DestructionGateRules.Clearance.CLEARED
                    &&payerAllowed(level,pos,null,property)?DestructionFunding.quotePublic(level,pos,entry.incident()).orElse(null):null;
            if(sponsor==null&&quote==null)continue;
            if(sponsor==null)job=ledger.createRepairJob(entry.incident(),PUBLIC_FUNDER).orElse(null);
            if(job==null||!restorationAllowed(saved,level,pos,sponsor))continue;
            UUID receiptId=repairReceipt(job.id(),entry.id());
            if(!ledger.canRecordCredit(job.id(),receiptId,1))continue;
            BooleanSupplier owns=()->retailClear(session,level,saved,entry)
                    &&ledger.entry(entry.id()).filter(e->e.status()==DestructionLedger.Status.DAMAGED).isPresent()
                    &&loaded(level,pos)&&DestructionBlockStates.encode(level.getBlockState(pos)).equals(entry.damaged());
            ServerPlayer payer=sponsor;
            BooleanSupplier write=()->owns.getAsBoolean()&&restoreBlock(saved,session,level,entry,original,payer);
            BooleanSupplier refundable=()->safeToRefund(level,entry);
            if(sponsor==null&&!saved.putPublicRefundOrigin(job.id(),quote))continue;
            var receipt=sponsor!=null?DestructionFunding.restorePlayer(sponsor,1,owns,write,refundable)
                    :DestructionFunding.restorePublic(level,quote,owns,write,refundable);
            if(receipt.charged()>0) {
                if(!ledger.recordCredit(job.id(),receiptId,receipt.charged()))throw new IllegalStateException("Preflighted reconstruction receipt was rejected");
                if(receipt.restored()) {
                    if(!ledger.spendRepair(job.id(),entry.id(),1))throw new IllegalStateException("Funded reconstruction lost journal ownership");
                    DestructionIntegrationEvents.observe(server,ledger.entry(entry.id()).orElseThrow(),false);
                }else if(receipt.refundPending()) {
                    ledger.advanceRepairCursor(job.id(),entry.id());ledger.closeRepair(job.id());
                }
            }
            if(sponsor==null&&ledger.job(job.id()).orElseThrow().available()==0)saved.clearPublicRefundOrigin(job.id());
            if(receipt.restored()) {
                recheckSupports(saved,level,pos);
                if(session.particles++<16)level.sendParticles(ParticleTypes.CLOUD,pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,3,.2,.2,.2,.01);
            }
            ledger.advanceRepairCursor(job.id(),entry.id());saved.setDirty();
        }
        // Closed, fully settled jobs can be explicitly acknowledged; they still count toward capacity until retirement.
        for(var job:ledger.jobs())if(!job.closed()&&ledger.progress(job.incident()).pending()==0)ledger.closeRepair(job.id());
        int refunds=0,checked=0;var jobs=ledger.jobs();
        while(checked++<jobs.size()&&refunds<8&&session.inspected<policy.perTickInspections()) {
            if(session.refundCursor>=jobs.size())session.refundCursor=0;
            var job=jobs.get(session.refundCursor++);
            if(!job.closed()||job.available()<=0)continue;
            var held=ledger.entry(job.cursor()).orElse(null);
            if(held==null||!held.incident().equals(job.incident())||!ledger.hasReceipt(repairReceipt(job.id(),held.id())))continue;
            var heldLevel=level(server,held.key());
            if(heldLevel==null||!loaded(heldLevel,BlockPos.of(held.key().position())))continue;
            session.inspected++;if(!safeToRefund(heldLevel,held))continue;
            UUID refund=UUID.nameUUIDFromBytes(("hg-refund:"+job.id()+":"+job.credited()+":"+job.refunded()).getBytes(StandardCharsets.UTF_8));
            if(!ledger.canRecordRefund(job.id(),refund,job.available()))continue;
            boolean returned;
            if(job.funder().equals(PUBLIC_FUNDER)) {
                var origin=saved.publicRefundOrigin(job.id()).orElse(null);if(origin==null)continue;
                refunds++;returned=DestructionFunding.refundPublic(heldLevel,origin,job.available());
            }else {
                var player=server.getPlayerList().getPlayer(job.funder());if(player==null)continue;
                refunds++;returned=DestructionFunding.refund(player,job.available());
            }
            if(returned) {
                if(!ledger.recordRefund(job.id(),refund,job.available()))throw new IllegalStateException("Preflighted refund receipt was rejected");
                if(job.funder().equals(PUBLIC_FUNDER))saved.clearPublicRefundOrigin(job.id());
                saved.setDirty();
            }
        }
    }
    private static ServerLevel level(MinecraftServer server,DestructionLedger.Key key) {
        ResourceLocation id=ResourceLocation.tryParse(key.dimension());return id==null?null:server.getLevel(ResourceKey.create(Registries.DIMENSION,id));
    }
    private static void cancelPending(MinecraftServer server){var s=SESSIONS.get(server);if(s!=null){s.pending.clear();s.queued=0;}}
    @SubscribeEvent(priority=EventPriority.HIGHEST)public static void loaded(LevelEvent.Load event) {
        if(event.getLevel() instanceof ServerLevel level&&level.dimension().equals(Level.OVERWORLD))
            load(level.getServer(),!((ServerLevelData)level.getLevelData()).isInitialized());
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)public static void tick(ServerTickEvent.Post event){process(event.getServer());}
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){DATA.remove(event.getServer());SESSIONS.remove(event.getServer());WRITING.remove();}
}
