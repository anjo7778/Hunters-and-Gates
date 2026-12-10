package com.huntersandgates.city.infrastructure;

import com.huntersandgates.worldgen.provider.CityPlanningIntegration;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Objects;
import java.util.Optional;

/** Full finite vessel envelope, not nine-point or fluid-only admission. No chunk loading or completion ownership. */
public final class FullWaterFootprint {
    public static final String POLICY="complete_water_footprint_v1";
    public enum Cell {AIR,WATER,FROZEN,BLOCKED}
    @FunctionalInterface public interface Column {Cell at(int y);default String identity(int y){return at(y).name();}}
    @FunctionalInterface public interface Columns {Column at(int x,int z);}
    public record Proof(String policy,int width,int depth,int waterY,int minimumWaterDepth,int clearance,int columns,String sha256){
        public Proof {
            if(!POLICY.equals(policy)||width<1||width>512||depth<1||depth>512||waterY<63||waterY>128
                    ||minimumWaterDepth<4||minimumWaterDepth>16||clearance<7||clearance>32||columns!=Math.multiplyExact(width,depth)
                    ||sha256==null||!sha256.matches("[0-9a-f]{64}"))throw new IllegalArgumentException("Invalid complete native water footprint proof");
        }
        public boolean matches(InfrastructurePlan.Footprint footprint,int expectedWater,int requiredDepth){
            return width==footprint.width()&&depth==footprint.depth()&&waterY==expectedWater&&minimumWaterDepth==requiredDepth&&clearance==7;
        }
    }
    /** Detached original columns and immutable world-height bounds; never retains a world. */
    public record Source(Columns columns,int minY,int maxY){
        public Source {Objects.requireNonNull(columns);if(minY< -4096||maxY>4096||maxY<=minY)throw new IllegalArgumentException("Invalid original native column bounds");}
        public Optional<Proof> inspect(InfrastructurePlan.Footprint box,int waterY,int requiredDepth){return FullWaterFootprint.inspect(box,waterY,requiredDepth,minY,maxY,columns);}
        public void requireReplay(InfrastructurePlan.Footprint box,int waterY,int requiredDepth,Proof saved){
            if(saved==null||!saved.matches(box,waterY,requiredDepth)||!inspect(box,waterY,requiredDepth).filter(saved::equals).isPresent())
                throw new IllegalStateException("Original complete water footprint changed; saved infrastructure remains unadmitted");
        }
    }
    private FullWaterFootprint(){}
    public static Optional<Proof> inspect(InfrastructurePlan.Footprint box,int waterY,int minimumDepth,int minY,int maxY,Columns columns){
        Objects.requireNonNull(box);Objects.requireNonNull(columns);
        if(box.width()>512||box.depth()>512||waterY<63||waterY>128||minimumDepth<4||minimumDepth>16)throw new IllegalArgumentException("Unsupported finite native water footprint");
        if(waterY-minimumDepth<minY||waterY+6>=maxY)return Optional.empty();
        try{
            MessageDigest hash=MessageDigest.getInstance("SHA-256");hash.update(POLICY.getBytes(StandardCharsets.UTF_8));
            hash.update(ByteBuffer.allocate(36).putInt(box.minX()).putInt(box.minZ()).putInt(box.maxX()).putInt(box.maxZ()).putInt(waterY).putInt(minimumDepth).putInt(7).putInt(minY).putInt(maxY).array());
            int count=0;
            for(int z=box.minZ();z<=box.maxZ();z++)for(int x=box.minX();x<=box.maxX();x++){
                Column column=Objects.requireNonNull(columns.at(x,z),"Original native column is unavailable");count++;
                hash.update(ByteBuffer.allocate(8).putInt(x).putInt(z).array());
                for(int below=1;below<=minimumDepth;below++){
                    Cell value=Objects.requireNonNull(column.at(waterY-below));if(value!=Cell.WATER)return Optional.empty();hash.update((byte)value.ordinal());hash.update(column.identity(waterY-below).getBytes(StandardCharsets.UTF_8));hash.update((byte)0);
                }
                for(int up=0;up<7;up++){
                    Cell value=Objects.requireNonNull(column.at(waterY+up));if(value!=Cell.AIR)return Optional.empty();hash.update((byte)value.ordinal());hash.update(column.identity(waterY+up).getBytes(StandardCharsets.UTF_8));hash.update((byte)0);
                }
            }
            return Optional.of(new Proof(POLICY,box.width(),box.depth(),waterY,minimumDepth,7,count,HexFormat.of().formatHex(hash.digest())));
        }catch(java.security.NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
    }
    public static Columns nativeColumns(CityPlanningIntegration.ColumnSource original){
        Objects.requireNonNull(original);
        return (x,z)->{var column=Objects.requireNonNull(original.column(x,z));return new Column(){
            @Override public Cell at(int y){return NativeCells.classify(column.getBlock(y));}
            @Override public String identity(int y){return column.getBlock(y).toString();}
        };};
    }
    private static final class NativeCells {
        private static Cell classify(net.minecraft.world.level.block.state.BlockState state){
            if(state.isAir())return Cell.AIR;
            if(state.is(net.minecraft.world.level.block.Blocks.ICE)||state.is(net.minecraft.world.level.block.Blocks.PACKED_ICE)
                    ||state.is(net.minecraft.world.level.block.Blocks.BLUE_ICE)||state.is(net.minecraft.world.level.block.Blocks.FROSTED_ICE)
                    ||state.is(net.minecraft.world.level.block.Blocks.SNOW)||state.is(net.minecraft.world.level.block.Blocks.SNOW_BLOCK))return Cell.FROZEN;
            // Full water with no collision may contain harmless vegetation; solid waterlogged blocks cannot hide behind their fluid state.
            if(state.getFluidState().is(net.minecraft.tags.FluidTags.WATER)&&state.getFluidState().isSource()
                    &&(state.is(net.minecraft.world.level.block.Blocks.WATER)||state.getCollisionShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE,net.minecraft.core.BlockPos.ZERO).isEmpty()))return Cell.WATER;
            return Cell.BLOCKED;
        }
    }
}
