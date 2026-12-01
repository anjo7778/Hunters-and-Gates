package com.huntersandgates.appearance;

/**
 * Exact native model/renderer candidates only. A visible portal's Java class
 * is NOT evidence of its disclosed rank, type or emergency state.
 */
public final class NativeGateWorldPolicy {
    public static final String ENTITY="net.solocraft.entity.RedGateEntity";
    public static final String RENDERER="net.solocraft.client.renderer.RedGateRenderer";
    public static final String ORDINARY="net.solocraft.entity.Portal1Entity";
    public static final String DATAPACK="net.solocraft.entity.DatapackGateEntity";
    public static final String PORTAL_RENDERER="net.solocraft.client.renderer.Portal1Renderer";
    public static final String DATAPACK_RENDERER="net.solocraft.client.renderer.DatapackGateRenderer";
    public static final int MAX_GATES=16;
    public static final double MAX_DISTANCE=24;
    private NativeGateWorldPolicy(){}

    public static boolean reviewedPair(String entity,String renderer){
        return ENTITY.equals(entity)&&RENDERER.equals(renderer)
                ||ORDINARY.equals(entity)&&PORTAL_RENDERER.equals(renderer)
                ||DATAPACK.equals(entity)&&(PORTAL_RENDERER.equals(renderer)||DATAPACK_RENDERER.equals(renderer));
    }
    public static boolean eligible(String entity,String renderer,boolean visible,double distanceSquared){
        return reviewedPair(entity,renderer)&&visible
                &&Double.isFinite(distanceSquared)&&distanceSquared>=0
                &&distanceSquared<=MAX_DISTANCE*MAX_DISTANCE;
    }
    /** Native portal already exists, so the extra halo is entirely optional on Low. */
    public static int haloQuads(VisualQuality quality){
        if(quality==null)return 0;
        return switch(quality){case LOW->0;case BALANCED->1;case HIGH->5;case CINEMATIC->9;};
    }
}
