package com.huntersandgates.test;

/** Test sampling only. A delayed ordinary movement packet cannot count as
 * coherent native riding progress. Speed and head-distance checks remain
 * separate, unchanged requirements of the actual journey observer. */
public final class NativePassengerObservation {
    public static final double MAX_RIDER_POSE_ERROR=8;
    public enum Decision { ACCEPT, DEFER_DELAYED_POSITION, INVALID, UNEXPLAINED_JUMP }
    private NativePassengerObservation(){}
    public static Decision assess(double poseError,double displacement,long elapsedTicks){
        if(!Double.isFinite(poseError)||poseError<0||!Double.isFinite(displacement)||displacement<0||elapsedTicks<0)
            return Decision.INVALID;
        if(!coherent(poseError))return Decision.DEFER_DELAYED_POSITION;
        return displacement<=8+12d*elapsedTicks?Decision.ACCEPT:Decision.UNEXPLAINED_JUMP;
    }
    public static boolean coherent(double nativeRiderPoseError){
        return Double.isFinite(nativeRiderPoseError)&&nativeRiderPoseError>=0
                &&nativeRiderPoseError<=MAX_RIDER_POSE_ERROR;
    }
}
