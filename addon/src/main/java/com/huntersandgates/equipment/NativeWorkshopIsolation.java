package com.huntersandgates.equipment;

import java.lang.reflect.Method;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.items.IItemHandler;

/** Read-only, conservative isolated native Mana Anvil/Pylon pair check.
 * The pinned donor network remains the only energy authority. */
public final class NativeWorkshopIsolation {
    private static final ResourceLocation ANVIL=ResourceLocation.parse("slrforge:mana_anvil");
    private static final ResourceLocation PYLON=ResourceLocation.parse("slrforge:mana_pylon");
    private record Api(Class<?> anvil,Class<?> pylon,Class<?> stationMenu,Class<?> pylonMenu,
                       Method pylons,Method available,Method capacity,Method networkBlock){
        static Optional<Api> load(){
            try{
                var network=Class.forName("net.slrforge.util.ManaNetwork");
                return Optional.of(new Api(Class.forName("net.slrforge.block.entity.ManaAnvilTileEntity"),
                    Class.forName("net.slrforge.block.entity.ManaPylonTileEntity"),
                    Class.forName("net.slrforge.world.inventory.AbstractStationMenu"),
                    Class.forName("net.slrforge.world.inventory.ManaPylonMenu"),
                    network.getMethod("pylons",Level.class,BlockPos.class),
                    network.getMethod("available",Level.class,BlockPos.class),
                    network.getMethod("capacity",Level.class,BlockPos.class),
                    network.getMethod("isNetworkBlock",BlockState.class)));
            }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return Optional.empty();}
        }
    }
    private static final class Lazy{static final Optional<Api> API=Api.load();}
    private static boolean loaded(ServerLevel level,BlockPos pos){
        return !level.isOutsideBuildHeight(pos)&&level.getWorldBorder().isWithinBounds(pos)
            &&level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4)!=null;
    }
    private static boolean block(ServerLevel level,BlockPos pos,ResourceLocation expected){
        return loaded(level,pos)&&expected.equals(BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()));
    }
    private static boolean half(ServerLevel level,BlockPos pos,DoubleBlockHalf half){
        var state=level.getBlockState(pos);
        return state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)&&state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF)==half;
    }
    private static boolean noMenus(ServerLevel level,Api api){
        // The public native menu API does not expose its controller identity.
        // Refuse to start a job while any player has a native Forgeworks
        // station/Pylon menu open. Do not forcibly close unrelated menus.
        for(var player:level.getServer().getPlayerList().getPlayers())
            if(api.stationMenu().isInstance(player.containerMenu)||api.pylonMenu().isInstance(player.containerMenu))
                return false;
        return true;
    }
    private static int number(Method method,Object owner,Object... args)throws ReflectiveOperationException{
        return ((Number)method.invoke(owner,args)).intValue();
    }
    /** Require exactly one real Pylon, its upper block, and no other adjacent
     * native network node. Check donor-reported energy from both endpoints.
     * Zero is only used to observe an already-started job after energy consumption. */
    public static boolean isolated(ServerLevel level,BlockPos station,BlockPos pylon,int requiredMana){
        return isolatedFuel(level,station,pylon,requiredMana,net.minecraft.world.item.ItemStack.EMPTY);
    }
    /** For the separate fuel journal only: allow empty or the exact single
     * witnessed fuel stack. All topology/menu checks remain identical. */
    public static boolean isolatedFuel(ServerLevel level,BlockPos station,BlockPos pylon,int requiredMana,
                                       net.minecraft.world.item.ItemStack expected){
        if(expected==null||!expected.isEmpty()&&(expected.getCount()!=1||!WorkshopSupplyCatalog.plain(expected)
                ||!WorkshopSupplyCatalog.FUEL.equals(WorkshopSupplyCatalog.id(expected))))return false;
        if(level==null||station==null||pylon==null||requiredMana<0||!level.getServer().isSameThread()
                ||!ModList.get().isLoaded("slrforge")||station.getY()!=pylon.getY()
                ||Math.abs((long)station.getX()-pylon.getX())+Math.abs((long)station.getZ()-pylon.getZ())!=1)
            return false;
        var api=Lazy.API.orElse(null);if(api==null)return false;
        try{
            var upper=pylon.above();
            if(!block(level,station,ANVIL)||!block(level,pylon,PYLON)||!block(level,upper,PYLON)
                    ||!half(level,pylon,DoubleBlockHalf.LOWER)||!half(level,upper,DoubleBlockHalf.UPPER)
                    ||!noMenus(level,api))return false;
            var anvil=level.getBlockEntity(station);var source=level.getBlockEntity(pylon);
            if(!api.anvil().isInstance(anvil)||!api.pylon().isInstance(source)||anvil.isRemoved()||source.isRemoved())
                return false;
            var cells=Set.of(station.immutable(),pylon.immutable(),upper);
            for(var cell:cells)for(var face:Direction.values()){
                var adjacent=cell.relative(face);
                if(cells.contains(adjacent))continue;
                if(!loaded(level,adjacent)||Boolean.TRUE.equals(api.networkBlock().invoke(null,level.getBlockState(adjacent))))
                    return false;
            }
            var fuel=source.getClass().getMethod("getItemHandler",Direction.class).invoke(source,(Object)null);
            if(!(fuel instanceof IItemHandler inventory)||inventory.getSlots()!=1)return false;
            var actual=inventory.getStackInSlot(0);
            if(!actual.isEmpty()&&!net.minecraft.world.item.ItemStack.matches(actual,expected))return false;
            int stored=number(source.getClass().getMethod("storedMana"),source);
            int max=api.pylon().getField("CAPACITY").getInt(null);
            if(stored<requiredMana||max!=10000||stored>max)return false;
            for(var cell:List.of(station,pylon)){
                var network=api.pylons().invoke(null,level,cell);
                if(!(network instanceof List<?> providers)||providers.size()!=1||providers.getFirst()!=source
                        ||number(api.available(),null,level,cell)!=stored||number(api.capacity(),null,level,cell)!=max)
                    return false;
            }
            return true;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError incompatible){return false;}
    }
    private NativeWorkshopIsolation(){}
}
