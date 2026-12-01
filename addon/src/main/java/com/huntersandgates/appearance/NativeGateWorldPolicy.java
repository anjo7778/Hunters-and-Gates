package com.huntersandgates.appearance;

/** Only the audited native Red Gate class discloses a gate type by its own visible identity. */
public final class NativeGateWorldPolicy {
    public static final String ENTITY="net.solocraft.entity.RedGateEntity";
    public static final String RENDERER="net.solocraft.client.renderer.RedGateRenderer";
    public static final int MAX_GATES=16;
    public static final double MAX_DISTANCE=24;
    private NativeGateWorldPolicy(){}

    public static GateAppearance.Kind disclosedType(String entity,String renderer){
        return ENTITY.equals(entity)&&RENDERER.equals(renderer)?
                GateAppearance.Kind.RED:GateAppearance.Kind.UNKNOWN;
    }
    public static boolean eligible(String entity,String renderer,boolean visible,double distanceSquared){
        return disclosedType(entity,renderer)==GateAppearance.Kind.RED&&visible
                &&Double.isFinite(distanceSquared)&&distanceSquared>=0
                &&distanceSquared<=MAX_DISTANCE*MAX_DISTANCE;
    }
    /** Native portal already exists, so the extra halo is entirely optional on Low. */
    public static int haloQuads(VisualQuality quality){
        if(quality==null)return 0;
        return switch(quality){case LOW->0;case BALANCED->1;case HIGH->5;case CINEMATIC->9;};
    }
}
