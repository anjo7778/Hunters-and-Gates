package com.huntersandgates.families.sans;

import java.util.*;

/** Original small single-arm gestures; radians relative to the native bind pose.
 * These contain no donor keyframes, root motion, timing or combat behavior. */
public enum SansCastGesture {
    NONE(0), FLICK(8), RAISE(10), SLAM(8),
    JUDGMENT_LEFT(10), JUDGMENT_RIGHT(10), JUDGMENT_UP(10), JUDGMENT_DOWN(10);
    public enum Arm {
        LEFT("_L"), RIGHT("_R");
        private final String suffix;
        Arm(String suffix){this.suffix=suffix;}
        public String joint(String name){return name+suffix;}
    }
    public record Angles(float x,float y,float z){
        public static final Angles REST=new Angles(0,0,0);
        public Angles{if(!Float.isFinite(x)||!Float.isFinite(y)||!Float.isFinite(z)||Math.max(Math.abs(x),Math.max(Math.abs(y),Math.abs(z)))>1.6f)throw new IllegalArgumentException("Unbounded cast rotation");}
        Angles lerp(Angles other,float t){return new Angles(x+(other.x-x)*t,y+(other.y-y)*t,z+(other.z-z)*t);}
    }
    public record Key(float seconds,Angles rotation){}
    private final int ticks;
    SansCastGesture(int ticks){this.ticks=ticks;}
    public int durationTicks(){return ticks;}
    public float seconds(){return ticks/20f;}
    public Arm arm(){return this==JUDGMENT_LEFT?Arm.LEFT:Arm.RIGHT;}
    public Set<String> animatedJoints(){return this==NONE?Set.of():Set.of(arm().joint("Shoulder"),arm().joint("Arm"),arm().joint("Hand"));}
    public List<Key> keyframes(String joint){
        if(!animatedJoints().contains(joint))return List.of();
        Angles first,second;
        switch(this){
            case FLICK->{first=switch(joint){case "Shoulder_R"->new Angles(-.65f,-.15f,.04f);case "Arm_R"->new Angles(-.85f,0,0);default->new Angles(0,0,.12f);};
                second=switch(joint){case "Shoulder_R"->new Angles(-.90f,-.10f,.02f);case "Arm_R"->new Angles(-.35f,0,0);default->new Angles(-.20f,0,-.35f);};}
            case RAISE->{first=switch(joint){case "Shoulder_R"->new Angles(-1f,.05f,.12f);case "Arm_R"->new Angles(-.8f,0,0);default->new Angles(.35f,0,.10f);};
                second=switch(joint){case "Shoulder_R"->new Angles(-1.25f,.05f,.12f);case "Arm_R"->new Angles(-.65f,0,0);default->new Angles(.35f,0,.10f);};}
            case SLAM->{first=switch(joint){case "Shoulder_R"->new Angles(-1.35f,0,.05f);case "Arm_R"->new Angles(-.35f,0,0);default->new Angles(.25f,0,0);};
                second=switch(joint){case "Shoulder_R"->new Angles(-.35f,.05f,.05f);case "Arm_R"->new Angles(-.15f,0,0);default->new Angles(-.35f,0,0);};}
            case JUDGMENT_LEFT, JUDGMENT_RIGHT, JUDGMENT_UP, JUDGMENT_DOWN->{return judgmentKeys(joint);}
            default->{return List.of();}
        }
        return List.of(new Key(0,Angles.REST),new Key(this==SLAM?.08f:this==RAISE?.12f:.10f,first),
                new Key(this==RAISE?.32f:.20f,second),new Key(seconds(),Angles.REST));
    }
    // Original arm-only clips. Preserve the native root, legs, other arm and combat animator.
    private List<Key> judgmentKeys(String joint){
        String rightJoint=arm()==Arm.LEFT?joint.replace("_L","_R"):joint;
        Angles ready=switch(rightJoint){case "Shoulder_R"->new Angles(-.50f,0,.10f);case "Arm_R"->new Angles(-.55f,0,0);default->new Angles(.15f,0,0);};
        Angles command=switch(this){
            case JUDGMENT_LEFT,JUDGMENT_RIGHT->switch(rightJoint){case "Shoulder_R"->new Angles(-.95f,-.95f,.30f);case "Arm_R"->new Angles(-.25f,-.20f,0);default->new Angles(-.15f,0,-.35f);};
            case JUDGMENT_UP->switch(rightJoint){case "Shoulder_R"->new Angles(-1.5f,0,.10f);case "Arm_R"->new Angles(-.55f,0,0);default->new Angles(.30f,0,0);};
            case JUDGMENT_DOWN->switch(rightJoint){case "Shoulder_R"->new Angles(-.20f,0,.08f);case "Arm_R"->new Angles(-.15f,0,0);default->new Angles(-.40f,0,0);};
            default->Angles.REST;
        };
        // Reflection across the biped's sagittal plane preserves flexion (X)
        // and reverses lateral yaw/roll (Y/Z), including the ready pose.
        if(arm()==Arm.LEFT){ready=mirror(ready);command=mirror(command);}
        return List.of(new Key(0,Angles.REST),new Key(.10f,ready),new Key(.28f,command),new Key(.40f,command),new Key(seconds(),Angles.REST));
    }
    private static Angles mirror(Angles value){return new Angles(value.x(),-value.y(),-value.z());}
    static SansCastGesture judgment(SansJudgmentTimeline.Direction direction){
        return switch(direction){case LEFT->JUDGMENT_LEFT;case RIGHT->JUDGMENT_RIGHT;case UP->JUDGMENT_UP;case DOWN->JUDGMENT_DOWN;};
    }
    public Angles sample(String joint,float seconds){
        var keys=keyframes(joint);if(keys.isEmpty()||!Float.isFinite(seconds)||seconds<=0||seconds>=seconds())return Angles.REST;
        for(int i=1;i<keys.size();i++)if(seconds<=keys.get(i).seconds()){
            var a=keys.get(i-1);var b=keys.get(i);return a.rotation().lerp(b.rotation(),(seconds-a.seconds())/(b.seconds()-a.seconds()));
        }return Angles.REST;
    }
    public static SansCastGesture forAbility(String id){
        if(id==null)return NONE;
        return switch(id){
            case "bone_barrage","gaster_blaster","sans_blaster_wall","sans_twin_blasters","sans_quad_blasters","sans_crossfire",
                 "sans_blaster_barrage","sans_tracking_blasters","sans_blaster_shield","sans_counter_blaster","sans_orbital_blasters",
                 "sans_blaster_formation","sans_concentrated_judgment","sans_blaster_dome","sans_blaster_tunnel","sans_judgment_rain",
                 "sans_blastermination"->FLICK;
            case "sans_bone_spikes","sans_bone_wall","sans_bone_prison","sans_bone_wave","sans_bone_armor","sans_blue_bones",
                 "sans_bone_storm","sans_autonomous_bone_manipulation","sans_blue_soul","sans_gravity_reversal","sans_soul_immobilization",
                 "sans_judgment_domain","sans_absolute_judgment","sans_authority","sans_skeletal_reconstruction","sans_soul_dominion","sans_skeletal_cataclysm","sans_osteoforge"->RAISE;
            case "sans_soul_slam"->SLAM;
            default->NONE;
        };
    }
}
