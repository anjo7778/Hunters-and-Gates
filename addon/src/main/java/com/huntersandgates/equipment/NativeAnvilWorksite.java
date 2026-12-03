package com.huntersandgates.equipment;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Inspect the actual loaded Forgeworks controller and an adjacent physical
 * pylon. Neither proximity nor stored pylon mana proves a private network
 * lease or authorizes writing to a public machine.
 */
public final class NativeAnvilWorksite {
    private static final ResourceLocation ANVIL=ResourceLocation.parse("slrforge:mana_anvil");
    private static final ResourceLocation PYLON=ResourceLocation.parse("slrforge:mana_pylon");
    public record Observation(BlockPos station,BlockPos pylon,String mode,int storedPylonMana,int outputSlot,int patternSlot){
        public Observation{station=station.immutable();pylon=pylon.immutable();}
    }
    private record Api(Class<?> anvil,Class<?> pylon){
        static Optional<Api> load(){
            try{return Optional.of(new Api(Class.forName("net.slrforge.block.entity.ManaAnvilTileEntity"),
                Class.forName("net.slrforge.block.entity.ManaPylonTileEntity")));}
            catch(ReflectiveOperationException|LinkageError|RuntimeException unavailable){return Optional.empty();}
        }
    }
    private static final class Lazy{static final Optional<Api> API=Api.load();}
    private static boolean loaded(ServerLevel level,BlockPos pos){
        return !level.isOutsideBuildHeight(pos)&&level.getWorldBorder().isWithinBounds(pos)
            &&level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4)!=null;
    }
    private static BlockEntity controller(ServerLevel level,BlockPos pos,ResourceLocation id,Class<?> type){
        if(!loaded(level,pos))return null;
        var entity=level.getBlockEntity(pos);
        return entity!=null&&!entity.isRemoved()&&type.isInstance(entity)
            &&id.equals(BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()))?entity:null;
    }
    private static int integer(Object owner,String method)throws ReflectiveOperationException{
        return ((Number)owner.getClass().getMethod(method).invoke(owner)).intValue();
    }
    /** Simulate native slot admission only. Never insert, extract, set a mode, or debit energy. */
    public static Optional<Observation> inspect(ServerLevel level,BlockPos pos,NativeStationWorkPlan.Plan plan){
        return inspect(level,pos,plan,ignored->{});
    }
    private static Optional<Observation> rejected(java.util.function.Consumer<String> reason,String detail){
        reason.accept(detail);return Optional.empty();
    }
    /** Identical admission rules, with a rejection reason for native regression evidence. */
    public static Optional<Observation> inspect(ServerLevel level,BlockPos pos,NativeStationWorkPlan.Plan plan,
                                                java.util.function.Consumer<String> reason){
        if(level==null||pos==null||plan==null||!level.getServer().isSameThread()||!ModList.get().isLoaded("slrforge"))
            return rejected(reason,"server thread, plan or Forgeworks unavailable");
        var stage=plan.stage();
        if(!NativeStationWorkPlan.requirements(ResourceLocation.parse(stage.recipe())).filter(stage::equals).isPresent())
            return rejected(reason,"unreviewed stage: "+stage.recipe());
        var api=Lazy.API.orElse(null);
        if(api==null)return rejected(reason,"native API unavailable");
        try{
            var station=controller(level,pos,ANVIL,api.anvil());
            if(station==null)return rejected(reason,"missing actual loaded Anvil at "+pos);
            BlockEntity pylon=null;
            // Inspect only the four adjacent cells, and do not conclude
            // uniqueness when an unloaded neighbor cannot be inspected.
            for(var direction:List.of(Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST)){
                var candidate=pos.relative(direction);
                if(!loaded(level,candidate))return rejected(reason,"unloaded neighbor "+candidate);
                var found=controller(level,candidate,PYLON,api.pylon());
                if(found!=null){if(pylon!=null)return rejected(reason,"multiple adjacent Pylons");pylon=found;}
            }
            if(pylon==null)return rejected(reason,"no adjacent native Pylon");
            int mana=integer(pylon,"storedMana");
            if(mana<stage.mana())return rejected(reason,"stored mana "+mana+" below "+stage.mana());
            Object mode=station.getClass().getMethod("mode").invoke(station);
            if(!(mode instanceof Enum<?> value)||!stage.mode().equals(value.name()))return rejected(reason,"native mode "+mode+" expected "+stage.mode());
            boolean usesPattern=(Boolean)station.getClass().getMethod("usesPattern").invoke(station);
            // The native controller exposes a dedicated physical pattern slot
            // in both modes. Recipe requirements are validated by the actual
            // registered recipe and plan, not by assuming that this station
            // capability flag is false for assembly.
            if(stage.pattern()!=null&&!usesPattern)return rejected(reason,"native shaping station does not support the required pattern");
            if((stage.pattern()==null)!=plan.pattern().isEmpty())
                return rejected(reason,"packed pattern differs from the reviewed recipe");
            Object handler=station.getClass().getMethod("getItemHandler",Direction.class).invoke(station,(Object)null);
            if(!(handler instanceof IItemHandler inventory)||integer(station,"inputSlots")!=2)return rejected(reason,"native handler or two-input layout unavailable");
            int output=integer(station,"outputSlot"),pattern=integer(station,"patternSlot");
            if(output<2||pattern<2||output==pattern||output>=inventory.getSlots()||pattern>=inventory.getSlots()
                    ||inventory.getSlots()>16)return rejected(reason,"invalid slots: output="+output+", pattern="+pattern+", total="+inventory.getSlots());
            for(int slot=0;slot<inventory.getSlots();slot++)if(!inventory.getStackInSlot(slot).isEmpty())return rejected(reason,"occupied native slot "+slot+": "+inventory.getStackInSlot(slot));
            var packed=plan.inputs();
            if(packed.size()!=2)return rejected(reason,"incorrect packed input count");
            for(int slot=0;slot<2;slot++){
                var item=packed.get(slot);
                if(!item.isEmpty()&&!inventory.insertItem(slot,item.copy(),true).isEmpty())return rejected(reason,"native slot "+slot+" rejected "+item);
            }
            var template=plan.pattern();
            if(!template.isEmpty()&&!inventory.insertItem(pattern,template.copy(),true).isEmpty())return rejected(reason,"native pattern slot rejected "+template);
            // Recheck even after simulation; an incompatible donor cannot
            // make an occupied machine eligible for later transfer.
            for(int slot=0;slot<inventory.getSlots();slot++)if(!inventory.getStackInSlot(slot).isEmpty())return rejected(reason,"occupied native slot "+slot+": "+inventory.getStackInSlot(slot));
            return Optional.of(new Observation(pos,pylon.getBlockPos(),value.name(),mana,output,pattern));
        }catch(ReflectiveOperationException|LinkageError|RuntimeException incompatible){return rejected(reason,"native API failure: "+incompatible); }
    }
    private NativeAnvilWorksite(){}
}
