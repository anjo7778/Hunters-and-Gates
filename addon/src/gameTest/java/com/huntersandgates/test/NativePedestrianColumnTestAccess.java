package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.NativeParkingEndpoint;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.OptionalInt;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

/** Test-owned read/invoke access, following the existing native test reflection
 * seam. No production module package or native admission API is added. */
final class NativePedestrianColumnTestAccess {
    private static final Method COLUMN=method("com.huntersandgates.city.infrastructure.NativeStorefrontObservation",
            "pedestrianColumn",BlockGetter.class,int.class,int.class,int.class,String.class,Predicate.class);
    private static final Method COVERED_COLUMN=method("com.huntersandgates.city.infrastructure.NativeStorefrontObservation",
            "pedestrianColumn",BlockGetter.class,int.class,int.class,int.class,String.class,Predicate.class,boolean.class);
    private static final Method STAIR=method("com.huntersandgates.city.infrastructure.NativePedestrianSupport",
            "straightStairSurface16",BlockGetter.class,BlockPos.class);
    private static final Method ORIGINAL_CELL=method("com.huntersandgates.citylife.CityLifeService",
            "safeSpawn",ServerLevel.class,BlockPos.class,Entity.class);
    private static final Method NATIVE_CELL=method("com.huntersandgates.citylife.CityLifeService",
            "safeNativePedestrianCell",ServerLevel.class,BlockPos.class,Entity.class);
    private static final Method SAVED_CELL=method("com.huntersandgates.citylife.CityLifeService",
            "safeNativeSavedCell",ServerLevel.class,BlockPos.class);
    static NativeParkingEndpoint.Column column(BlockGetter blocks,BlockPos feet,String lot,
            Predicate<BlockState> material) {
        return (NativeParkingEndpoint.Column)invoke(COLUMN,blocks,feet.getX(),feet.getZ(),feet.getY(),lot,material);
    }
    static NativeParkingEndpoint.Column coveredColumn(BlockGetter blocks,BlockPos feet,String lot,Predicate<BlockState> material){
        return (NativeParkingEndpoint.Column)invoke(COVERED_COLUMN,blocks,feet.getX(),feet.getZ(),feet.getY(),lot,material,true);
    }
    static OptionalInt stair(BlockGetter blocks,BlockPos support) {
        return (OptionalInt)invoke(STAIR,blocks,support);
    }
    static boolean originalCell(ServerLevel level,BlockPos feet,Entity ignored){
        return (Boolean)invoke(ORIGINAL_CELL,level,feet,ignored);
    }
    static boolean nativeCell(ServerLevel level,BlockPos feet,Entity ignored){
        return (Boolean)invoke(NATIVE_CELL,level,feet,ignored);
    }
    static boolean savedCell(ServerLevel level,BlockPos feet){
        return (Boolean)invoke(SAVED_CELL,level,feet);
    }
    private static Method method(String owner,String name,Class<?>... parameters) {
        try {
            var method=Class.forName(owner).getDeclaredMethod(name,parameters);method.setAccessible(true);return method;
        }catch(ReflectiveOperationException failure){throw new IllegalStateException("Original native physical reader unavailable",failure);}
    }
    private static Object invoke(Method method,Object... arguments) {
        try{return method.invoke(null,arguments);}
        catch(InvocationTargetException failure){
            if(failure.getCause() instanceof RuntimeException original)throw original;
            if(failure.getCause() instanceof Error original)throw original;
            throw new IllegalStateException("Original native physical reader failed",failure.getCause());
        }catch(IllegalAccessException failure){throw new IllegalStateException("Original native physical reader inaccessible",failure);}
    }
    private NativePedestrianColumnTestAccess() {}
}
