package com.huntersandgates.transport.roads;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.SlabType;

/** Explicit material policy for the existing road kernel. It never changes saved geometry or owns routes. */
public final class RoadSurfacePalette {
    public static final String LEGACY_POLICY="legacy_concrete_half_steps_v2";
    public static final String ROADS_POLICY="roads_2_0_layered_half_steps_v1";
    private static final RoadSurfacePalette LEGACY=new RoadSurfacePalette(LEGACY_POLICY,null,null);
    private final String policy;
    private final BlockState full,half;
    private RoadSurfacePalette(String policy,BlockState full,BlockState half){this.policy=policy;this.full=full;this.half=half;}
    public static RoadSurfacePalette legacy(){return LEGACY;}
    public static RoadSurfacePalette roadsLayered(){
        var block=BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath("roads","asphalt"))
                .orElseThrow(()->new IllegalStateException("The selected Roads surface policy requires its native asphalt block"));
        var property=block.getStateDefinition().getProperty("layers");
        if(!(property instanceof IntegerProperty layers)||layers.getPossibleValues().size()!=16
                ||!layers.getPossibleValues().contains(1)||!layers.getPossibleValues().contains(16))
            throw new IllegalStateException("The selected Roads policy requires the reviewed sixteen native layers");
        return new RoadSurfacePalette(ROADS_POLICY,block.defaultBlockState().setValue(layers,16),block.defaultBlockState().setValue(layers,8));
    }
    public String policy(){return policy;}
    public BlockState surface(RoadConstructionPlan.Column column,int x,int z){
        if(full!=null&&!column.shoulder())return column.slab()?half:full;
        // Preserve every original legacy block choice, including shoulder half steps and painted center lines.
        return column.slab()?Blocks.POLISHED_BLACKSTONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE,SlabType.BOTTOM)
                :column.shoulder()?Blocks.SMOOTH_STONE.defaultBlockState()
                :column.distanceFromCenter()==0&&!column.intersection()&&Math.floorMod(x+z,12)<6
                ?Blocks.YELLOW_CONCRETE.defaultBlockState():Blocks.GRAY_CONCRETE.defaultBlockState();
    }
}
