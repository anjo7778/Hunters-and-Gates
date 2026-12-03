package com.huntersandgates.test;

/** Test sampling only. A delayed ordinary movement packet cannot count as
 * coherent native riding progress. Speed and head-distance checks remain
 * separate, unchanged requirements of the actual journey observer. */
public final class NativePassengerObservation {
    public static final double MAX_RIDER_POSE_ERROR=8;
    public enum Decision { ACCEPT, DEFER_DELAYED_POSITION, DEFER_SAME_NATIVE_TICK, INVALID, OUTSIDE_NATIVE_BODY, UNEXPLAINED_JUMP }
    private NativePassengerObservation(){}
    public static Decision assess(double poseError,double displacement,long elapsedTicks){
        return assess(poseError,displacement,elapsedTicks,0,62);
    }
    public static Decision assess(double poseError,double displacement,long elapsedTicks,double headDistance,double bodyAllowance){
        if(!Double.isFinite(poseError)||poseError<0||!Double.isFinite(displacement)||displacement<0||elapsedTicks<0
                ||!Double.isFinite(headDistance)||headDistance<0||!Double.isFinite(bodyAllowance)||bodyAllowance<0)
            return Decision.INVALID;
        // No continuity or progress decision is made from an old movement
        // packet. The unchanged caller deadline bounds recovery of this view.
        if(!coherent(poseError))return Decision.DEFER_DELAYED_POSITION;
        if(headDistance>bodyAllowance)return Decision.OUTSIDE_NATIVE_BODY;
        if(elapsedTicks==0)return Decision.DEFER_SAME_NATIVE_TICK;
        return displacement<=8+12d*elapsedTicks?Decision.ACCEPT:Decision.UNEXPLAINED_JUMP;
    }
    public static boolean coherent(double nativeRiderPoseError){
        return Double.isFinite(nativeRiderPoseError)&&nativeRiderPoseError>=0
                &&nativeRiderPoseError<=MAX_RIDER_POSE_ERROR;
    }
}
