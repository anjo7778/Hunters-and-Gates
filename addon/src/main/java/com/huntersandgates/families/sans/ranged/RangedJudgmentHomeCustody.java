package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.policy.LastJudgmentInheritance;
import com.huntersandgates.policy.JudgmentAscension;
import com.huntersandgates.policy.PowerPolicyServer;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ChunkLevel;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkPyramid;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;

/** Ephemeral custody of only the original validated Overworld home. Minimal
 * FULL tickets do not force entity/block ticking. No aiming, attack, territory,
 * command coordinates, saved DTO or public capability can request a lease.
 * Recovery reads existing native chunk records before requesting any load. */
final class RangedJudgmentHomeCustody {
    private static final TicketType<UUID> HOME=TicketType.create("huntersgates_judgment_home",UUID::compareTo);
    private static final int MAX_REQUIRED=64;
    private static final int RANGE=0;
    private RangedJudgmentHomeCustody() {}

    static final class Lease implements AutoCloseable {
        private final ServerLevel level;
        private final UUID attempt;
        private final List<ChunkPos> homes;
        private final Map<ChunkPos,ChunkStatus> required;
        private final Map<ChunkPos,CompletableFuture<Optional<CompoundTag>>> reading=new LinkedHashMap<>();
        private final Set<ChunkPos> held=new LinkedHashSet<>();
        private boolean closed,unavailable;
        private int retryAt;
        private String reason="Original home recovery is reading existing native chunks.";
        private Lease(ServerLevel level,UUID attempt,List<ChunkPos> homes,Map<ChunkPos,ChunkStatus> required) {
            this.level=level;this.attempt=attempt;this.homes=List.copyOf(homes);this.required=Map.copyOf(required);
        }
        boolean ready() {
            if(closed||!level.getServer().isSameThread())return false;
            if(unavailable) {
                if(level.getServer().getTickCount()<retryAt)return false;
                unavailable=false;reading.clear();
            }
            if(held.isEmpty()) {
                try {
                    // ChunkMap.read is the original asynchronous disk owner.
                    // It neither requests generation nor adds a loading ticket.
                    for(var entry:required.entrySet()) {
                        var at=entry.getKey();var loaded=level.getChunkSource().getChunkNow(at.x,at.z);
                        if(loaded==null||loaded.getPersistedStatus().isBefore(entry.getValue()))
                            reading.computeIfAbsent(at,key->level.getChunkSource().chunkMap.read(key));
                    }
                    for(var entry:required.entrySet()) {
                        var at=entry.getKey();var loaded=level.getChunkSource().getChunkNow(at.x,at.z);
                        if(loaded!=null&&!loaded.getPersistedStatus().isBefore(entry.getValue()))continue;
                        var future=reading.computeIfAbsent(at,key->level.getChunkSource().chunkMap.read(key));
                        if(!future.isDone())return false;
                        var original=future.join();
                        if(original.isEmpty()||!existing(original.orElseThrow(),at,entry.getValue())) {
                            unavailable=true;retryAt=level.getServer().getTickCount()+100;
                            reason="Original home chunk is missing or incomplete; no terrain was generated.";return false;
                        }
                    }
                    hold();
                } catch(RuntimeException failure) {
                    unavailable=true;retryAt=level.getServer().getTickCount()+100;
                    reason="Original native home storage is unavailable; return history is retained.";release();return false;
                }
            }
            for(var at:homes) {
                var loaded=level.getChunkSource().getChunkNow(at.x,at.z);
                if(loaded==null||loaded.getPersistedStatus().isBefore(ChunkStatus.FULL)) {
                    reason="Waiting for the previously saved original home to load.";return false;
                }
            }
            reason="Original home is retained by bounded native return custody.";return true;
        }
        private void hold() {
            try {
                for(var at:homes) {
                    level.getChunkSource().addRegionTicket(HOME,at,RANGE,attempt);
                    held.add(at);
                }
            } catch(RuntimeException failure) { release();throw failure; }
        }
        private void release() {
            RuntimeException failure=null;
            for(var at:List.copyOf(held)) {
                try { level.getChunkSource().removeRegionTicket(HOME,at,RANGE,attempt);held.remove(at); }
                catch(RuntimeException denied) { if(failure==null)failure=denied;else failure.addSuppressed(denied); }
            }
            if(failure!=null)throw failure;
        }
        String reason() { return reason; }
        int heldChunks() { return held.size(); }
        List<ChunkPos> chunks() { return homes; }
        @Override public void close() {
            if(!level.getServer().isSameThread())throw new IllegalStateException("Native home custody closes on its owning server thread");
            closed=true;release();reading.clear();
        }
    }

    static Optional<Lease> admit(ServerPlayer owner,UUID attempt,Vec3 originalHome) {
        if(owner==null||attempt==null||!owner.server.isSameThread()||owner.serverLevel()!=owner.server.overworld()
                ||owner.server.getPlayerList().getPlayer(owner.getUUID())!=owner||!owner.position().equals(originalHome)
                ||!RangedJobTrial.safe(owner.serverLevel(),owner,originalHome))return Optional.empty();
        var homes=homeChunks(originalHome);var required=requirements(homes);if(required.isEmpty())return Optional.empty();
        var level=owner.serverLevel();
        // The player's real already-loaded home is the only admission input.
        // Never create a new area to make an original reservation possible.
        for(var entry:required.entrySet()) {
            var at=entry.getKey();var loaded=level.getChunkSource().getChunkNow(at.x,at.z);
            if(loaded==null||loaded.getPersistedStatus().isBefore(entry.getValue()))return Optional.empty();
        }
        var lease=new Lease(level,attempt,homes,required);
        try { lease.hold();return Optional.of(lease); }
        catch(RuntimeException failure) { lease.close();return Optional.empty(); }
    }

    static Optional<Lease> recover(ServerPlayer owner,LastJudgmentInheritance original) {
        if(owner==null||original==null||!owner.server.isSameThread()||!original.returnPending()
                ||!original.owner().equals(owner.getUUID())||owner.server.getPlayerList().getPlayer(owner.getUUID())!=owner
                ||!PowerPolicyServer.authorityHealthy(owner.server)
                ||PowerPolicyServer.authorityLedger(owner.server).lastJudgments().get(original.attempt())!=original)return Optional.empty();
        var homes=homeChunks(new Vec3(original.homeX(),original.homeY(),original.homeZ()));
        var required=requirements(homes);if(required.isEmpty())return Optional.empty();
        return Optional.of(new Lease(owner.server.overworld(),original.attempt(),homes,required));
    }

    /** The exact pending ascension owner is a separate authenticated input;
     * a caller cannot turn an arbitrary remembered coordinate into a load. */
    static Optional<Lease> recover(ServerPlayer owner,JudgmentAscension original) {
        if(owner==null||original==null||!owner.server.isSameThread()||!original.returnPending()
                ||!original.owner().equals(owner.getUUID())||owner.server.getPlayerList().getPlayer(owner.getUUID())!=owner
                ||!PowerPolicyServer.authorityHealthy(owner.server)
                ||PowerPolicyServer.authorityLedger(owner.server).judgmentAscensions().get(original.attempt())!=original)return Optional.empty();
        var homes=homeChunks(new Vec3(original.homeX(),original.homeY(),original.homeZ()));
        var required=requirements(homes);if(required.isEmpty())return Optional.empty();
        return Optional.of(new Lease(owner.server.overworld(),original.attempt(),homes,required));
    }

    /** The same two-block fallback box as the original safe-return owner. */
    static List<ChunkPos> homeChunks(Vec3 home) {
        if(home==null||!Double.isFinite(home.lengthSqr())||Math.abs(home.x)>29_999_000||Math.abs(home.z)>29_999_000)return List.of();
        int x=(int)Math.floor(home.x),z=(int)Math.floor(home.z);var result=new ArrayList<ChunkPos>(4);
        for(int cx=(x-2)>>4;cx<=(x+2)>>4;cx++)for(int cz=(z-2)>>4;cz<=(z+2)>>4;cz++)result.add(new ChunkPos(cx,cz));
        return result.size()<=4?List.copyOf(result):List.of();
    }

    /** Match the pinned native accessible-chunk and loading-pyramid
     * prerequisites. A recorded home must not fall back to generation merely
     * because one of its original light dependencies is absent on disk. */
    static Map<ChunkPos,ChunkStatus> requirements(List<ChunkPos> homes) {
        if(homes==null||homes.isEmpty()||homes.size()>4||new HashSet<>(homes).size()!=homes.size())return Map.of();
        var result=new LinkedHashMap<ChunkPos,ChunkStatus>();
        for(var home:homes)for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)
            require(result,new ChunkPos(home.x+dx,home.z+dz),ChunkLevel.getStatusAroundFullChunk(Math.max(Math.abs(dx),Math.abs(dz))));
        for(int pass=0;pass<4;pass++) {
            int previous=result.size();boolean changed=false;
            for(var entry:List.copyOf(result.entrySet())) {
                var dependencies=ChunkPyramid.LOADING_PYRAMID.getStepTo(entry.getValue()).accumulatedDependencies();
                int radius=dependencies.getRadius();if(radius<0||radius>4)return Map.of();
                for(int dx=-radius;dx<=radius;dx++)for(int dz=-radius;dz<=radius;dz++)
                    changed|=require(result,new ChunkPos(entry.getKey().x+dx,entry.getKey().z+dz),dependencies.get(Math.max(Math.abs(dx),Math.abs(dz))));
            }
            if(result.size()>MAX_REQUIRED)return Map.of();
            if(!changed&&result.size()==previous)return Map.copyOf(result);
        }
        return Map.of();
    }
    private static boolean require(Map<ChunkPos,ChunkStatus> required,ChunkPos at,ChunkStatus status) {
        if(status==null)return false;var prior=required.get(at);
        if(prior==null||status.isAfter(prior)){required.put(at,status);return true;}return false;
    }
    static boolean existing(CompoundTag original,ChunkPos at,ChunkStatus required) {
        if(original==null||at==null||required==null||!original.contains("xPos",Tag.TAG_INT)||!original.contains("zPos",Tag.TAG_INT)
                ||original.getInt("xPos")!=at.x||original.getInt("zPos")!=at.z||!original.contains("Status",Tag.TAG_STRING))return false;
        var id=ResourceLocation.tryParse(original.getString("Status"));
        var status=id==null?null:BuiltInRegistries.CHUNK_STATUS.getOptional(id).orElse(null);
        return status!=null&&!status.isBefore(required);
    }
}
