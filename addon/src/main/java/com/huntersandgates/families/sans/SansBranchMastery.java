package com.huntersandgates.families.sans;

import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.progression.FamilyProgress;
import com.huntersandgates.progression.MasteryChallenge;
import com.huntersandgates.progression.MasteryEvidence;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.huntersandgates.progression.MasteryEvidence.Kind.*;
import static com.huntersandgates.progression.MasteryEvidence.Tactic.*;

/** Optional, post-Master certificates. Never replace the ordinary family mastery path. */
public final class SansBranchMastery {
    public enum Branch {
        BONE("Bone"), BLASTER("Blaster / Personal combat"), SOUL("Soul"), SPATIAL("Spatial"),
        OSTEOFORGE("Osteoforge"), VITALITY("Vitality");
        private final String label;
        Branch(String label){this.label=label;}
        public String label(){return label;}
        public int bit(){return 1<<ordinal();}
    }
    public record Certificate(Branch branch, MasteryChallenge challenge){}
    private SansBranchMastery(){}
    private static MasteryChallenge goal(String id,Set<MasteryEvidence.Kind> kinds,Set<String> abilities,
            int outcomes,int targets,int encounters,int interval,double magnitude,Set<MasteryEvidence.Tactic> tactics){
        return new MasteryChallenge(id,PowerMastery.MASTER,kinds,abilities,outcomes,targets,encounters,interval,magnitude,false,tactics);
    }
    private static final List<Certificate> CERTIFICATES=List.of(
        new Certificate(Branch.BONE,goal("sans_cert_bone",Set.of(HIT),
                Set.of("bone_barrage","sans_bone_lance","sans_bone_spikes","sans_bone_wave","sans_bone_storm"),
                12,5,4,100,1,Set.of(UNDER_PRESSURE))),
        new Certificate(Branch.BLASTER,goal("sans_cert_blaster_beams",Set.of(BEAM),
                Set.of("sans_blaster_wall","sans_blaster_formation","sans_crossfire","sans_concentrated_judgment"),
                10,5,4,140,1,Set.of(FORMATION,UNDER_PRESSURE))),
        new Certificate(Branch.BLASTER,goal("sans_cert_blaster_personal",Set.of(HIT,BEAM),
                Set.of("bone_barrage","sans_bone_lance","sans_osteoforge","gaster_blaster"),6,3,3,100,1,Set.of(UNDER_PRESSURE))),
        new Certificate(Branch.SOUL,goal("sans_cert_soul",Set.of(CONTROL),
                Set.of("sans_blue_soul","sans_soul_grip","sans_soul_crush","sans_soul_immobilization","sans_gravity_reversal","sans_soul_slam","sans_karmic_retribution"),
                10,5,4,100,1,Set.of(UNDER_PRESSURE))),
        new Certificate(Branch.SPATIAL,goal("sans_cert_spatial_travel",Set.of(TELEPORT),
                Set.of("shortcut","sans_chain_shortcut","sans_emergency_shortcut"),
                6,3,4,100,2,Set.of(UNDER_PRESSURE))),
        new Certificate(Branch.SPATIAL,goal("sans_cert_spatial_defense",Set.of(DODGE),
                Set.of("sans_instinctive_dodge","sans_emergency_shortcut"),
                4,3,3,100,1,Set.of(UNDER_PRESSURE))),
        new Certificate(Branch.OSTEOFORGE,goal("sans_cert_osteoforge_spear",Set.of(HIT),Set.of("sans_osteoforge"),
                3,1,1,20,1,Set.of(UNDER_PRESSURE,PAID_NATIVE_WEAPON,OSTEOFORGE_SPEAR))),
        new Certificate(Branch.OSTEOFORGE,goal("sans_cert_osteoforge_staff",Set.of(HIT),Set.of("sans_osteoforge"),
                3,1,1,20,1,Set.of(UNDER_PRESSURE,PAID_NATIVE_WEAPON,OSTEOFORGE_STAFF))),
        new Certificate(Branch.OSTEOFORGE,goal("sans_cert_osteoforge_eclipse",Set.of(HIT),Set.of("sans_osteoforge"),
                3,1,1,20,1,Set.of(UNDER_PRESSURE,PAID_NATIVE_WEAPON,OSTEOFORGE_ECLIPSE))),
        new Certificate(Branch.OSTEOFORGE,goal("sans_cert_osteoforge_defense",Set.of(GUARD),Set.of("sans_osteoforge"),
                3,1,1,20,1,Set.of(UNDER_PRESSURE,PAID_NATIVE_WEAPON))),
        new Certificate(Branch.OSTEOFORGE,goal("sans_cert_osteoforge_transition",Set.of(TRANSFORMATION),Set.of("sans_osteoforge"),
                2,1,2,20,1,Set.of(UNDER_PRESSURE,PAID_NATIVE_WEAPON))),
        new Certificate(Branch.OSTEOFORGE,goal("sans_cert_osteoforge_encounters",Set.of(HIT,GUARD,TRANSFORMATION),Set.of("sans_osteoforge"),
                4,1,4,20,1,Set.of(UNDER_PRESSURE,PAID_NATIVE_WEAPON))),
        new Certificate(Branch.VITALITY,goal("sans_cert_vitality",Set.of(HEAL),
                Set.of("sans_soul_restoration"),5,1,5,200,1,Set.of(UNDER_PRESSURE)))
    );
    public static List<Certificate> certificates(){return CERTIFICATES;}
    public static List<MasteryChallenge> requirements(Branch branch){
        return CERTIFICATES.stream().filter(c->c.branch()==branch).map(Certificate::challenge).toList();
    }
    public static boolean eligible(FamilyProgress progress){
        return progress!=null&&progress.earned().ordinal()>=PowerMastery.MASTER.ordinal();
    }
    /** A completed legacy summon certificate remains earned; partial journals are never translated. */
    public static boolean certificateCompleted(Set<String> completed,String id){
        return completed!=null&&id!=null&&(completed.contains(id)
                ||id.equals("sans_cert_blaster_personal")&&completed.contains("sans_cert_blaster_colossus"));
    }
    /** Append only once ordinary Master is earned; never make new certificates a legacy stage gate. */
    public static List<MasteryChallenge> withCertificates(FamilyProgress progress,List<MasteryChallenge> normal){
        if(!eligible(progress)||normal.size()+CERTIFICATES.size()>64)return normal;
        var ids=new HashSet<String>();
        for(var challenge:normal)if(!ids.add(challenge.id()))return normal;
        for(var certificate:CERTIFICATES)if(!ids.add(certificate.challenge().id()))return normal;
        // All new challenges unlock MASTER, so adding them after Master cannot
        // change the normal next-stage requirements (TRANSCENDENT).
        var combined=new ArrayList<>(normal);
        for(var certificate:CERTIFICATES)combined.add(certificate.challenge());
        return List.copyOf(combined);
    }
    public static int mask(FamilyProgress progress){
        if(!eligible(progress))return 0;
        int mask=0;
        for(var branch:Branch.values()){
            var required=requirements(branch);
            // Missing requirements never become a vacuous certificate.
            if(!required.isEmpty()&&required.stream().allMatch(c->certificateCompleted(progress.completed(),c.id())))mask|=branch.bit();
        }
        return mask;
    }
}
