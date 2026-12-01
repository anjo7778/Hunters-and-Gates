package com.huntersandgates.appearance;

import com.huntersandgates.platform.PowerCatalog;
import java.util.Map;
import java.util.Optional;

/** Read-only icon selection from stable native power identifiers. */
public final class PowerIconCatalog {
    private PowerIconCatalog(){}
    public static final int CELL=32,ATLAS=160;
    public enum Icon {
        UNKNOWN, BONE_BARRAGE, SHORTCUT, GASTER_BLASTER, LIGHTNING_MANTLE,
        ARC_LIGHTNING, SPIRIT_ARSENAL, KINETIC_RELEASE, SANS, ELEMENTAL,
        PHYSICAL, ENERGY, SPATIAL, SUPERNATURAL, WEAPONS_AND_SUMMONS,
        TRANSFORMATIONS, SUPPORT, GATE, OMEGA, WARNING,
        CLOSED, WEAPON, ARMOR, ACCESSORY, RARITY;
        public int u(){return ordinal()%5*CELL;}
        public int v(){return ordinal()/5*CELL;}
    }
    private static final Map<String,Icon> ABILITIES=Map.of(
            "bone_barrage",Icon.BONE_BARRAGE,"shortcut",Icon.SHORTCUT,
            "gaster_blaster",Icon.GASTER_BLASTER,"lightning_mantle",Icon.LIGHTNING_MANTLE,
            "arc_lightning",Icon.ARC_LIGHTNING,"spirit_arsenal",Icon.SPIRIT_ARSENAL,
            "kinetic_release",Icon.KINETIC_RELEASE);
    private static final Map<String,Icon> FAMILIES=Map.of(
            "sans",Icon.SANS,"lightning",Icon.ARC_LIGHTNING,
            "spirit_arsenal",Icon.SPIRIT_ARSENAL,"kinetic",Icon.KINETIC_RELEASE);
    private static final Map<String,Icon> CATEGORIES=Map.of(
            "elemental",Icon.ELEMENTAL,"physical",Icon.PHYSICAL,
            "energy",Icon.ENERGY,"spatial",Icon.SPATIAL,"supernatural",Icon.SUPERNATURAL,
            "weapons_and_summons",Icon.WEAPONS_AND_SUMMONS,"transformations",Icon.TRANSFORMATIONS,
            "support",Icon.SUPPORT);
    public static Icon family(String id){
        if(id==null||id.length()>80)return Icon.UNKNOWN;
        var f=PowerCatalog.get().families().get(id);
        if(f==null)return Icon.UNKNOWN;
        return FAMILIES.getOrDefault(id,CATEGORIES.getOrDefault(f.category(),Icon.UNKNOWN));
    }
    public static Icon ability(String id){
        if(id==null||id.length()>80)return Icon.UNKNOWN;
        var a=PowerCatalog.get().abilities().get(id);
        if(a==null)return Icon.UNKNOWN;
        return ABILITIES.getOrDefault(id,family(a.family()));
    }
    /** Match exact contributed native names; never fuzzy-match other mods. */
    public static Icon nativeName(String name){
        if(name==null||name.length()>100)return Icon.UNKNOWN;
        for(var a:PowerCatalog.get().abilities().values()){
            var f=PowerCatalog.get().families().get(a.family());
            if(f!=null&&f.enabled()&&a.name().equals(name))return ability(a.id());
        }
        return Icon.UNKNOWN;
    }
    /** Standalone image path for explicitly contributed, enabled native skills only. */
    public static Optional<String> nativeTexturePath(String name){
        if(name==null||name.length()>100)return Optional.empty();
        for(var a:PowerCatalog.get().abilities().values()){
            var f=PowerCatalog.get().families().get(a.family());
            if(f!=null&&f.enabled()&&a.name().equals(name)&&ABILITIES.containsKey(a.id()))
                return Optional.of("textures/appearance/skills/"+a.id()+".png");
        }
        return Optional.empty();
    }
    public static Icon gate(GateAppearance a){
        if(a==null||a.state()==GateAppearance.State.UNKNOWN)return Icon.UNKNOWN;
        if(a.state()==GateAppearance.State.CLOSED)return Icon.CLOSED;
        if(a.state().warningMarkers()>0)return Icon.WARNING;
        return a.rank().omega()?Icon.OMEGA:Icon.GATE;
    }
    public static Icon equipment(EquipmentAppearance.Kind kind){
        if(kind==null)return Icon.UNKNOWN;
        return switch(kind){case WEAPON->Icon.WEAPON;case ARMOR->Icon.ARMOR;
            case ACCESSORY->Icon.ACCESSORY;case UNKNOWN->Icon.UNKNOWN;};
    }
}
