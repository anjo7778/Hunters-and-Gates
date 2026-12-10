package com.huntersandgates.cityprovider;

import com.huntersandgates.cityprovider.mixin.CityWorldConstructionMaskAccess;
import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Support.PlatMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** A call-local validator around original native lot dispatch. No writer, world cache or completion state. */
public final class NativeProceduralAdmission {
    public static final String POLICY="complete_native_procedural_native_roof_envelope_decline_v4";
    private record Scope(BoundingBox bounds,int minY,int maxY){}
    private static final ThreadLocal<Scope> CURRENT=new ThreadLocal<>();
    private NativeProceduralAdmission(){}
    public static final class CallScope implements AutoCloseable {
        private final Scope previous,entered;private final boolean admitted;private boolean closed;
        private CallScope(Scope previous,Scope entered,boolean admitted){this.previous=previous;this.entered=entered;this.admitted=admitted;}
        /** The exact original native call is omitted for a declined complete footprint. */
        public void call(Runnable original){
            java.util.Objects.requireNonNull(original);
            if(closed)throw new IllegalStateException("Native building admission was already closed");
            if(admitted)original.run();
        }
        /** Preserve the original boolean result; a declined complete call never runs. */
        public boolean result(java.util.function.BooleanSupplier original){
            java.util.Objects.requireNonNull(original);
            if(closed)throw new IllegalStateException("Native building admission was already closed");
            return admitted&&original.getAsBoolean();
        }
        @Override public void close(){
            if(closed)return;closed=true;if(entered==null)return;
            boolean same=CURRENT.get()==entered;
            if(previous==null)CURRENT.remove();else CURRENT.set(previous);
            if(!same)throw new IllegalStateException("Native building validation scope closed out of order");
        }
    }
    public static CallScope enter(PlatLot lot,CityWorldGenerator generator,PlatMap map,int minY,int maxY){
        var mask=((CityWorldConstructionMaskAccess)(Object)generator).hg$constructionMask();
        if(!(mask instanceof GeographicConstructionPolicy geographic)||!geographic.geographic()||lot.style!=PlatLot.LotStyle.STRUCTURE)
            return new CallScope(null,null,true);
        if(map.generator!=generator||map.getMapLot(lot.getChunkX(),lot.getChunkZ())!=lot)
            throw new IllegalStateException("Native building dispatch lost its original plan/context identity");
        return enterFootprint(mask,completeBounds(lot,map,minY,maxY),minY,maxY);
    }
    /** Pure original native plan extent, including original subclass roof offsets and trim.
     * Nothing here writes a block, alters the lot/dice or publishes admission. */
    public static BoundingBox completeBounds(PlatLot lot,PlatMap map,int minY,int maxY){
        java.util.Objects.requireNonNull(lot);java.util.Objects.requireNonNull(map);
        int minX=lot.getChunkX()*16-overhangX(lot),maxX=lot.getChunkX()*16+15+overhangX(lot);
        int minZ=lot.getChunkZ()*16-overhangZ(lot),maxZ=lot.getChunkZ()*16+15+overhangZ(lot);
        for(int z=0;z<PlatMap.Width;z++)for(int x=0;x<PlatMap.Width;x++){
            var peer=map.getLot(x,z);if(peer==null||(peer!=lot&&!lot.isConnected(peer)))continue;
            int px=(map.originX+x)*16,pz=(map.originZ+z)*16;
            minX=Math.min(minX,px-overhangX(peer));maxX=Math.max(maxX,px+15+overhangX(peer));
            minZ=Math.min(minZ,pz-overhangZ(peer));maxZ=Math.max(maxZ,pz+15+overhangZ(peer));
        }
        return new BoundingBox(minX,minY,minZ,maxX,maxY-1,maxZ);
    }
    private static int overhangX(PlatLot lot){return lot instanceof me.daddychurchill.CityWorld.Plats.FinishedBuildingLot finished?finished.hgProceduralOverhangX():0;}
    private static int overhangZ(PlatLot lot){return lot instanceof me.daddychurchill.CityWorld.Plats.FinishedBuildingLot finished?finished.hgProceduralOverhangZ():0;}
    /** The ordinary dispatch and directed controls share this exact admission boundary. */
    public static CallScope enterFootprint(me.daddychurchill.CityWorld.worldgen.ExternalConstructionMask mask,BoundingBox bounds,int minY,int maxY){
        if(!NativeClipboardAdmission.allowsFootprint(mask,bounds,minY,maxY))return new CallScope(null,null,false);
        var scope=new Scope(bounds,minY,maxY);var previous=CURRENT.get();CURRENT.set(scope);return new CallScope(previous,scope,true);
    }
    /** Called only at the two original native write sinks, after palette substitution and actual height translation. */
    public static void beforeWrite(BlockPos actual,BlockState state){
        var scope=CURRENT.get();if(scope==null)return;
        validateFinalBlock(scope.bounds(),scope.minY(),scope.maxY(),actual,state);
    }
    public static void validateFinalBlock(BoundingBox bounds,int minY,int maxY,BlockPos actual,BlockState state){
        java.util.Objects.requireNonNull(actual);java.util.Objects.requireNonNull(state);
        // A native out-of-height air clear writes no structural block. Preserve that original ignored operation.
        if(state.isAir()&&(actual.getY()<minY||actual.getY()>=maxY))return;
        if(actual.getY()<minY||actual.getY()>=maxY||!bounds.isInside(actual))
            throw new IllegalStateException("Final native procedural building block escaped its complete admitted world footprint: actual="+actual+" state="+state+" bounds="+bounds+" height=["+minY+","+maxY+")");
    }
}
