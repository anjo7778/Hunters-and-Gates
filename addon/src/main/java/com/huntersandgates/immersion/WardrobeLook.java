package com.huntersandgates.immersion;

import com.huntersandgates.society.life.LifeState.Career;
import java.util.Objects;

/** Only public cosmetic choices cross the network, never a profile or private rank. */
public record WardrobeLook(Role role, int guildColor, DutyKit kit) {
    public enum Role {
        NONE(0,0,0,0,false),
        ASSOCIATION(0x252B36,0x252B36,0xE8EAF0,0x94B6CD,false),
        POLICE(0x1B3454,0x1A273B,0xB8C5D4,0xE4BB55,true),
        MILITARY(0x59634A,0x424D39,0x303A2D,0x9B9B74,true),
        GATE_MINER(0xBB8332,0x3B4145,0xE9C34B,0xE8B23D,true),
        COLLECTOR(0x4A7779,0x353D40,0xA5E1D8,0x386B70,true),
        PORTER(0x626F7A,0x424A50,0xCBD1DB,0x505963,false),
        MEDICAL(0xE6EEF0,0x56878F,0xD54B57,0xE8F1F2,false),
        PRESS(0x53677B,0x42464C,0xF6F2E8,0x887764,false),
        GUILD(0x292F3B,0x292F3B,0xB9C2D3,0x353C49,false);
        public final int jacket,trousers,detail,headgear;
        public final boolean cap;
        Role(int jacket,int trousers,int detail,int headgear,boolean cap) {
            this.jacket=jacket;this.trousers=trousers;this.detail=detail;
            this.headgear=headgear;this.cap=cap;
        }
    }
    public static final WardrobeLook NONE = new WardrobeLook(Role.NONE,-1,DutyKit.NONE);
    public WardrobeLook(Role role,int guildColor){this(role,guildColor,defaultKit(role));}
    public WardrobeLook {
        Objects.requireNonNull(role);
        Objects.requireNonNull(kit);
        if (guildColor < -1 || guildColor > 0xFFFFFF || role==Role.NONE && guildColor!=-1
                || role==Role.GUILD && guildColor==-1 || !allowedKit(role,kit))
            throw new IllegalArgumentException("Invalid public wardrobe");
    }

    public static DutyKit defaultKit(Role role){
        return switch(role){
            case ASSOCIATION -> DutyKit.DOCUMENT_POUCH;
            case POLICE -> DutyKit.RADIO;
            case MILITARY -> DutyKit.FIELD_PACK;
            case GATE_MINER -> DutyKit.MINING_TOOL;
            case COLLECTOR -> DutyKit.SAMPLE_CASE;
            case PORTER -> DutyKit.CARGO_PACK;
            case MEDICAL -> DutyKit.MEDICAL_BAG;
            case PRESS -> DutyKit.PRESS_CAMERA;
            default -> DutyKit.NONE;
        };
    }
    private static boolean allowedKit(Role role,DutyKit kit){
        return kit==defaultKit(role)||role==Role.ASSOCIATION
                &&(kit==DutyKit.GATE_SCANNER||kit==DutyKit.EVALUATION_TABLET||kit==DutyKit.RADIO);
    }

    public static Role profession(Career career, boolean assignedAssociation, boolean medicalDepartment) {
        // A stale office assignment cannot override a changed career before civic
        // reconciliation removes the old assignment. Explicit new roles win.
        if (medicalDepartment && (career==Career.ALCHEMIST || career==Career.ASSOCIATION
                || career==Career.MEDICAL_WORKER)) return Role.MEDICAL;
        if (assignedAssociation && (career==Career.ASSOCIATION || career==Career.INSTRUCTOR
                || career==Career.RESEARCHER || career==Career.ALCHEMIST)) return Role.ASSOCIATION;
        if (career==null) return Role.NONE;
        return switch(career) {
            case POLICE_OFFICER -> Role.POLICE;
            case SOLDIER -> Role.MILITARY;
            case GATE_MINER -> Role.GATE_MINER;
            case MATERIAL_COLLECTOR -> Role.COLLECTOR;
            case PORTER -> Role.PORTER;
            case MEDICAL_WORKER -> Role.MEDICAL;
            case REPORTER -> Role.PRESS;
            default -> Role.NONE;
        };
    }

    public static WardrobeLook of(Role role,int guildColor) {
        return of(role,guildColor,defaultKit(role));
    }
    public static WardrobeLook of(Role role,int guildColor,DutyKit kit) {
        if(role==Role.NONE) {
            if(kit!=DutyKit.NONE) throw new IllegalArgumentException("A missing role cannot carry a duty kit");
            return guildColor==-1?NONE:new WardrobeLook(Role.GUILD,guildColor);
        }
        return new WardrobeLook(role,guildColor,kit);
    }
}
