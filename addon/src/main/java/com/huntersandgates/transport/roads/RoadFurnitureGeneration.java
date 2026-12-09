package com.huntersandgates.transport.roads;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/** Native signs, physical signal heads and crossings; own-chunk, first-generation only. */
public final class RoadFurnitureGeneration {
    public static final int MAX_WRITES = 4096;
    private RoadFurnitureGeneration() {}
    /** Exact already-authored surface override in the same order as build().
     * Signs and elevated furniture are not inferred as road repair cells. */
    static BlockState surface(RoadConstructionPlan road,RoadFurniturePlan furniture,BlockPos position,BlockState base){
        int x=position.getX(),z=position.getZ(),y=position.getY(),cx=x>>4,cz=z>>4;var result=base;
        for(var head:furniture.heads(cx,cz))if(head.point().x()==x&&head.point().z()==z&&head.groundY()==y)
            result=Blocks.STONE_BRICKS.defaultBlockState();
        for(var signal:furniture.near(cx,cz))for(var head:signal.heads()){
            if(signal.groundY()!=y)continue;
            for(int along=9;along<=11;along++)for(int across=-6;across<=6;across+=2){
                var point=RoadFurniturePlan.offset(signal.junction(),head.approach(),along,across);
                if(point.x()==x&&point.z()==z)result=Blocks.WHITE_CONCRETE.defaultBlockState();
            }
        }
        for(var sign:furniture.signs(cx,cz))if(!sign.id().startsWith("junction/")&&sign.point().x()==x&&sign.point().z()==z
                &&y>=road.surface(x,z).orElseThrow().floorY()&&y<sign.y())result=Blocks.STONE_BRICKS.defaultBlockState();
        return result;
    }
    public static int build(ChunkAccess chunk, RoadConstructionPlan road, RoadFurniturePlan furniture, HolderLookup.Provider registries) {
        if (!chunk.getPersistedStatus().isBefore(ChunkStatus.FEATURES)) throw new IllegalStateException("Road furniture never retrofits a generated chunk");
        int cx = chunk.getPos().x, cz = chunk.getPos().z;
        Map<BlockPos, BlockState> writes = new LinkedHashMap<>();
        for (var head : furniture.heads(cx, cz)) {
            at(writes, chunk, head.point().x(), head.groundY(), head.point().z(), Blocks.STONE_BRICKS.defaultBlockState());
            for (int y = 1; y <= 2; y++) at(writes, chunk, head.point().x(), head.groundY() + y, head.point().z(), Blocks.IRON_BARS.defaultBlockState());
            at(writes, chunk, head.point().x(), head.groundY() + 3, head.point().z(), Blocks.BLACK_STAINED_GLASS.defaultBlockState());
            at(writes, chunk, head.point().x(), head.groundY() + 4, head.point().z(), Blocks.RED_STAINED_GLASS.defaultBlockState());
            at(writes, chunk, head.point().x(), head.groundY() + 5, head.point().z(), Blocks.SEA_LANTERN.defaultBlockState());
        }
        for (var signal : furniture.near(cx, cz)) for (var head : signal.heads()) {
            for (int along = 9; along <= 11; along++) for (int across = -6; across <= 6; across++) if (Math.floorMod(across, 2) == 0) {
                var point = RoadFurniturePlan.offset(signal.junction(), head.approach(), along, across);
                at(writes, chunk, point.x(), signal.groundY(), point.z(), Blocks.WHITE_CONCRETE.defaultBlockState());
            }
        }
        for (var sign : furniture.signs(cx, cz)) {
            int floor = road.surface(sign.point().x(), sign.point().z()).orElseThrow().floorY();
            // Junction signs stand on the signal's full lantern; address and
            // checkpoint signs have a two-block shoulder pillar.
            if (!sign.id().startsWith("junction/")) for (int y = floor; y < sign.y(); y++)
                at(writes, chunk, sign.point().x(), y, sign.point().z(), Blocks.STONE_BRICKS.defaultBlockState());
            int rotation = Math.floorMod(Math.round(sign.facing().toYRot() / 22.5f), 16);
            at(writes, chunk, sign.point().x(), sign.y(), sign.point().z(), Blocks.OAK_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, rotation));
        }
        if (writes.size() > MAX_WRITES) throw new IllegalStateException("Road furniture exceeded its per-chunk write budget");
        // Complete preflight before writing any furniture. The enclosing first
        // generation quarantine covers the earlier road kernel as well.
        for (var entry : writes.entrySet()) {
            BlockPos position = entry.getKey();
            if (!road.reserved(position.getX(), position.getY(), position.getZ()) || position.getY() < chunk.getMinBuildHeight()
                    || position.getY() >= chunk.getMaxBuildHeight() || chunk.getBlockState(position).hasBlockEntity() || chunk.getBlockEntity(position) != null)
                throw new IllegalStateException("Road furniture conflicts with an unowned volume or inventory at " + position);
        }
        var entities = new LinkedHashMap<BlockPos, SignBlockEntity>();
        for (var sign : furniture.signs(cx, cz)) {
            BlockPos position = new BlockPos(sign.point().x(), sign.y(), sign.point().z());
            var nativeSign = new SignBlockEntity(position, writes.get(position)); SignText text = new SignText();
            for (int line = 0; line < 4; line++) text = text.setMessage(line, Component.literal(sign.lines().get(line)));
            // Vanilla setters notify a live Level, which a generation-thread
            // ProtoChunk deliberately does not own. Decode the native saved
            // representation instead, exactly as a chunk load does.
            var encoded = SignText.DIRECT_CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), text).getOrThrow();
            var data = new CompoundTag(); data.put("front_text", encoded); data.put("back_text", encoded.copy()); data.putBoolean("is_waxed", true);
            nativeSign.loadWithComponents(data, registries); entities.put(position, nativeSign);
        }
        writes.forEach((position, state) -> chunk.setBlockState(position, state, false));
        entities.values().forEach(chunk::setBlockEntity);
        if (!writes.isEmpty()) chunk.setUnsaved(true);
        return writes.size();
    }
    private static void at(Map<BlockPos, BlockState> writes, ChunkAccess chunk, int x, int y, int z, BlockState state) {
        if ((x >> 4) == chunk.getPos().x && (z >> 4) == chunk.getPos().z) writes.put(new BlockPos(x, y, z), state);
    }
}
