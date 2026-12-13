package com.huntersandgates.families.sans;

import java.util.*;

/** Original small right-hand gestures; radians relative to the native bind pose.
 * These contain no donor keyframes, root motion, timing or combat behavior. */
public enum SansCastGesture {
    NONE(0), FLICK(8), RAISE(10), SLAM(8),
    AIM(10), FAN(9), PULL(10), PUSH(8), CONVERGE(10), PRONOUNCE(10);
    public boolean ranged(){return ordinal()>=AIM.ordinal();}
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
    /** A world-time sync can jump either way during a paid gesture. The native
     * arm animation advances with this body. Client ticks independently bound
     * the lifetime if that body stops ticking. No combat clock reads this. */
    public long presentationAge(long worldAge,long bodyAge,long clientAge){
        if(!ranged())return worldAge;
        if(bodyAge<0||clientAge<0||clientAge>=ticks)return ticks;
        return bodyAge;
    }
    public Set<String> animatedJoints(){return this==NONE?Set.of():Set.of("Shoulder_R","Arm_R","Hand_R");}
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
            // Wind up across the torso, then unfold toward the firing line.
            case AIM->{first=switch(joint){case "Shoulder_R"->new Angles(-.74f,.40f,-.10f);case "Arm_R"->new Angles(-1.18f,0,0);default->new Angles(.35f,.08f,.30f);};
                second=switch(joint){case "Shoulder_R"->new Angles(-1.45f,.06f,.04f);case "Arm_R"->new Angles(-.08f,0,0);default->new Angles(.05f,0,-.12f);};}
            // Open the forearm laterally as the bone pattern spreads.
            case FAN->{first=switch(joint){case "Shoulder_R"->new Angles(-.62f,.55f,.22f);case "Arm_R"->new Angles(-.94f,0,0);default->new Angles(.28f,0,.52f);};
                second=switch(joint){case "Shoulder_R"->new Angles(-.84f,-.62f,-.64f);case "Arm_R"->new Angles(-.26f,0,0);default->new Angles(-.12f,-.22f,-.58f);};}
            case PULL->{first=switch(joint){case "Shoulder_R"->new Angles(-1.41f,-.22f,-.15f);case "Arm_R"->new Angles(-.13f,0,0);default->new Angles(.48f,0,0);};
                second=switch(joint){case "Shoulder_R"->new Angles(-.55f,.19f,0);case "Arm_R"->new Angles(-1.42f,0,0);default->new Angles(-.25f,0,.40f);};}
            case PUSH->{first=switch(joint){case "Shoulder_R"->new Angles(-.32f,.14f,.10f);case "Arm_R"->new Angles(-1.48f,0,0);default->new Angles(-.42f,0,.05f);};
                second=switch(joint){case "Shoulder_R"->new Angles(-1.32f,-.14f,-.20f);case "Arm_R"->new Angles(-.11f,0,0);default->new Angles(-.56f,0,.15f);};}
            case CONVERGE->{first=switch(joint){case "Shoulder_R"->new Angles(-.54f,-.41f,-.77f);case "Arm_R"->new Angles(-.48f,0,0);default->new Angles(.16f,0,-.47f);};
                second=switch(joint){case "Shoulder_R"->new Angles(-.92f,.61f,.21f);case "Arm_R"->new Angles(-1.32f,0,0);default->new Angles(.26f,.09f,.35f);};}
            case PRONOUNCE->{first=switch(joint){case "Shoulder_R"->new Angles(-1.56f,-.17f,-.27f);case "Arm_R"->new Angles(-.68f,0,0);default->new Angles(.38f,0,.24f);};
                second=switch(joint){case "Shoulder_R"->new Angles(-.91f,.11f,-.02f);case "Arm_R"->new Angles(-.08f,0,0);default->new Angles(.54f,0,-.24f);};}
            default->{return List.of();}
        }
        if(this==AIM){
            // Set the wrist, extend, then draw back slightly as the beam
            // leaves. Only the original three arm joints move. No events or
            // timing for the charged source are derived from these frames.
            return List.of(new Key(0,Angles.REST),new Key(.125f,first),
                    new Key(.325f,second),new Key(.40f,second.lerp(first,.18f)),new Key(seconds(),Angles.REST));
        }
        if(ranged())return List.of(new Key(0,Angles.REST),new Key(seconds()*.30f,first),
                new Key(seconds()*.60f,second),new Key(seconds()*.73f,second),new Key(seconds(),Angles.REST));
        return List.of(new Key(0,Angles.REST),new Key(this==SLAM?.08f:this==RAISE?.12f:.10f,first),
                new Key(this==RAISE?.32f:.20f,second),new Key(seconds(),Angles.REST));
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
