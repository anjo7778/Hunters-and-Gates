package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.society.SocietyServices;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/** Observations around original native calls only. No feature selection,
 * RNG invocation, artificial growth, clock, cold tree enrollment or item
 * grant. Only the explicitly versioned original public bed can participate. */
public final class MunicipalForestryNative {
    private record Binding(CityLifeState state,InfrastructurePlan.Facility source,MunicipalForestryState forest){}
    private record Growth(Binding binding,BlockPos bed,Map<BlockPos,BlockState> before){}
    private record Mutation(MunicipalForestryState forest,BlockPos position,BlockState before,BlockState after){}
    private static final Map<ServerLevel,Mutation> MUTATION=new WeakHashMap<>();
    private static final Map<ServerLevel,Mutation> SAPLING_STAGE=new WeakHashMap<>();
    private record Joined(ItemEntity entity,EntityJoinLevelEvent event){}
    private record Leaf(Binding binding,BlockPos position,RepairBlock before,boolean decay,List<Joined> drops){}
    private static final Map<ServerLevel,Growth> GROWTH=new WeakHashMap<>();
    private static final Map<ServerLevel,Leaf> LEAF=new WeakHashMap<>();
    static final String DROP_SOURCE="HG_MUNICIPAL_FORESTRY_SOURCE",DROP_GENERATION="HG_MUNICIPAL_FORESTRY_GENERATION";
    private MunicipalForestryNative(){}
    static Position position(BlockPos p){return new Position(p.getX(),p.getY(),p.getZ());}
    private static <T extends Comparable<T>> String value(Property<T> property,BlockState block){return property.getName(block.getValue(property));}
    static RepairBlock block(BlockPos pos,BlockState state){
        var properties=new TreeMap<String,String>();for(var property:state.getProperties())properties.put(property.getName(),value(property,state));
        return new RepairBlock(position(pos),BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(),properties);
    }
    static MunicipalForestryState forest(CityLifeState state,InfrastructurePlan.Facility source){
        var d=state==null||source==null?null:state.district(source.id());
        return source!=null&&source.municipalForestry()&&d!=null&&d.supplier.equals(source.id())?d.forestry:null;
    }
    static boolean bound(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,MunicipalForestryState f){
        if(state==null||source==null||f==null||!level.getServer().isSameThread()||!level.dimension().equals(Level.OVERWORLD))return false;
        var plan=InfrastructureServer.planFor(level).orElse(null);var p=state.property(source.id());
        return SocietyServices.publishedCityState(level.getServer()).orElse(null)==state&&MunicipalPowerService.bound(state,plan)
                &&plan.repairSupplier(source.site()).filter(source::equals).isPresent()&&forest(state,source)==f
                &&f.infrastructure.equals(state.infrastructureFingerprint())&&f.supplier.equals(source.id())
                &&f.bed.equals(position(MunicipalForestryYard.bed(source)))&&f.phase!=MunicipalForestryState.Phase.UNCERTAIN
                &&p!=null&&p.owner.kind()==OwnerKind.PUBLIC&&!p.locked&&!p.listed&&p.renter==null
                &&state.business(source.id())!=null&&InfrastructureServer.isReady(level,source.id());
    }
    private static Binding at(ServerLevel level,BlockPos position,boolean bed){
        if(!level.getServer().isSameThread()||!level.dimension().equals(Level.OVERWORLD))return null;
        var state=SocietyServices.publishedCityState(level.getServer()).orElse(null);var plan=InfrastructureServer.planFor(level).orElse(null);
        if(state==null||plan==null)return null;
        var source=plan.at(position.getX(),position.getY(),position.getZ()).orElse(null);var f=forest(state,source);
        return bound(level,state,source,f)&&(bed?f.bed.equals(position(position)):f.standing.containsKey(position(position)))?new Binding(state,source,f):null;
    }
    static void changed(ServerLevel level,CityLifeState state){state.changed();SocietyServices.changed(level.getServer());}
    private static boolean bound(ServerLevel level,Binding b){return b!=null&&bound(level,b.state,b.source,b.forest);}
    /** Only the actual original SaplingBlock.advanceTree call may mature
     * its own original stage0 seed. This is not a generic sapling edit permit
     * and it does not observe/generate a tree or create another seed receipt. */
    public static void beforeSaplingStage(ServerLevel level,BlockPos bed,BlockState sapling){
        if(SAPLING_STAGE.containsKey(level)||!sapling.is(Blocks.OAK_SAPLING)
                ||sapling.getValue(SaplingBlock.STAGE)!=0||!level.getBlockState(bed).equals(sapling))return;
        var b=at(level,bed,true);
        if(b==null||b.state.reconstructionCommit||b.forest.phase!=MunicipalForestryState.Phase.GROWING)return;
        SAPLING_STAGE.put(level,new Mutation(b.forest,bed.immutable(),sapling,sapling.setValue(SaplingBlock.STAGE,1)));
    }
    public static void afterSaplingStage(ServerLevel level,BlockPos bed){
        var stage=SAPLING_STAGE.get(level);
        if(stage!=null&&stage.position.equals(bed))SAPLING_STAGE.remove(level,stage);
    }
    public static void beforeGrowth(ServerLevel level,BlockPos bed,BlockState sapling){
        if(GROWTH.containsKey(level)||!sapling.is(Blocks.OAK_SAPLING)||!level.getBlockState(bed).equals(sapling))return;
        var b=at(level,bed,true);if(b==null||b.state.reconstructionCommit||b.forest.phase!=MunicipalForestryState.Phase.GROWING)return;
        var cells=MunicipalForestryYard.observedCells(b.source);var before=new LinkedHashMap<BlockPos,BlockState>();
        for(var p:cells){if(!level.hasChunkAt(p)||!level.getWorldBorder().isWithinBounds(p))return;before.put(p,level.getBlockState(p));}
        GROWTH.put(level,new Growth(b,bed.immutable(),before));
    }
    public static void afterGrowth(ServerLevel level,BlockPos bed,boolean success){
        var g=GROWTH.get(level);if(g==null||!g.bed.equals(bed))return;GROWTH.remove(level);
        if(!success||!bound(level,g.binding)||g.binding.state.reconstructionCommit)return;
        var observed=new LinkedHashMap<Position,RepairBlock>();boolean unknown=false;
        for(var entry:g.before.entrySet()){
            var p=entry.getKey();if(!level.hasChunkAt(p)){unknown=true;break;}
            var after=level.getBlockState(p);if(after.equals(entry.getValue()))continue;
            if(!after.is(Blocks.OAK_LOG)&&!after.is(Blocks.OAK_LEAVES))continue;
            if(!entry.getValue().isAir()&&!p.equals(bed)){unknown=true;break;}
            observed.put(position(p),block(p,after));
        }
        if(unknown||!g.binding.forest.grown(observed))g.binding.forest.phase=MunicipalForestryState.Phase.UNCERTAIN;
        changed(level,g.binding.state);
    }
    public static void beforeLeaf(ServerLevel level,BlockPos p,BlockState before,boolean decay){
        if(LEAF.containsKey(level)||!before.is(Blocks.OAK_LEAVES)||!before.equals(level.getBlockState(p)))return;
        var b=at(level,p,false);if(b==null||b.state.reconstructionCommit||!block(p,before).equals(b.forest.standing.get(position(p))))return;
        LEAF.put(level,new Leaf(b,p.immutable(),block(p,before),decay,new ArrayList<>()));
    }
    /** The event object is retained until native RETURN, so a later event
     * cancellation cannot become an accepted native drop receipt. */
    static void joined(EntityJoinLevelEvent event){
        if(event.loadedFromDisk()||!(event.getLevel() instanceof ServerLevel level)||!(event.getEntity() instanceof ItemEntity item))return;
        var leaf=LEAF.get(level);if(leaf==null||!leaf.decay||leaf.drops.size()>=4||!bound(level,leaf.binding))return;
        if(item.position().distanceToSqr(leaf.position.getCenter())>4)return;
        item.setUnlimitedLifetime();leaf.drops.add(new Joined(item,event));
    }
    public static void afterLeaf(ServerLevel level,BlockPos p,boolean decay){
        var leaf=LEAF.get(level);if(leaf==null||!leaf.position.equals(p)||leaf.decay!=decay)return;LEAF.remove(level);
        if(!bound(level,leaf.binding))return;var f=leaf.binding.forest;var after=level.getBlockState(p);boolean accepted;
        if(!decay){
            accepted=after.is(Blocks.OAK_LEAVES)&&f.leafUpdated(position(p),leaf.before,block(p,after));
        }else if(!after.isAir())return;
        else{
            var drops=new LinkedHashMap<UUID,MunicipalForestryState.Output>();accepted=true;
            for(var joined:leaf.drops){
                var item=joined.entity;var actual=item.getItem();String id=BuiltInRegistries.ITEM.getKey(actual.getItem()).toString();
                if(joined.event.isCanceled()||item.isRemoved()||!item.isAddedToLevel()
                        ||!MunicipalRepairSupply.matches(actual,actual.getItem())){accepted=false;break;}
                try{drops.put(item.getUUID(),new MunicipalForestryState.Output(position(p),id,actual.getCount()));}
                catch(IllegalArgumentException invalid){accepted=false;break;}
            }
            if(accepted)accepted=f.nativeDecayed(position(p),leaf.before,true,drops);
            if(accepted)for(var joined:leaf.drops){
                joined.entity.getPersistentData().putString(DROP_SOURCE,f.supplier);
                joined.entity.getPersistentData().putLong(DROP_GENERATION,f.generation);
            }
        }
        if(!accepted)f.phase=MunicipalForestryState.Phase.UNCERTAIN;
        changed(level,leaf.binding.state);
    }
    /** Exact original gateway for one attended harvest/plant edit. The
     * reconstruction guard alone cannot authorize arbitrary world changes. */
    static boolean change(ServerLevel level,MunicipalForestryState forest,BlockPos position,BlockState before,BlockState after){
        if(MUTATION.containsKey(level)||!level.getBlockState(position).equals(before))return false;
        MUTATION.put(level,new Mutation(forest,position.immutable(),before,after));
        try{return level.setBlock(position,after,3);}
        finally{MUTATION.remove(level);}
    }
    /** The existing actual chunk mutation boundary sees commands, other
     * mods, place-then-remove and destruction too. A cold matching block can
     * never silently rejoin the previous observed native generation. */
    public static void mutated(ServerLevel level,BlockPos p,BlockState before,BlockState after){
        if(!level.getServer().isSameThread()||before.equals(after))return;
        var state=SocietyServices.publishedCityState(level.getServer()).orElse(null);var plan=InfrastructureServer.planFor(level).orElse(null);
        if(state==null||plan==null||state.municipalDistricts.isEmpty())return;
        var source=plan.at(p.getX(),p.getY(),p.getZ()).orElse(null);var f=forest(state,source);
        if(!bound(level,state,source,f)||!f.inside(position(p)))return;
        // Non-tree source furniture remains under the original repair owner.
        // Its real repair must not invalidate a separate observed tree.
        if(!f.bed.equals(position(p))&&!f.standing.containsKey(position(p))
                &&!after.is(Blocks.OAK_LOG)&&!after.is(Blocks.OAK_LEAVES)&&!after.is(Blocks.OAK_SAPLING))return;
        var stage=SAPLING_STAGE.get(level);
        if(stage!=null&&stage.forest==f&&stage.position.equals(p)&&stage.before.equals(before)&&stage.after.equals(after)){
            SAPLING_STAGE.remove(level,stage);return; // Exact native stage0->1, single use.
        }
        var growth=GROWTH.get(level);
        if(growth!=null&&growth.binding.forest==f&&growth.before.containsKey(p))return;
        var leaf=LEAF.get(level);
        if(leaf!=null&&leaf.binding.forest==f&&leaf.position.equals(p)&&leaf.before.equals(block(p,before)))return;
        var mutation=MUTATION.get(level);
        if(mutation!=null&&mutation.forest==f&&mutation.position.equals(p)&&mutation.before.equals(before)&&mutation.after.equals(after)){
            MUTATION.remove(level);return; // The exact permit is single use.
        }
        f.phase=MunicipalForestryState.Phase.UNCERTAIN;changed(level,state);
    }
    static void stopped(ServerLevel level){GROWTH.remove(level);LEAF.remove(level);MUTATION.remove(level);SAPLING_STAGE.remove(level);}
}
