package com.huntersandgates.appearance;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Cosmetic snapshot only. The equipment provider owns stats, identity, rarity,
 * materials, enchantments, ownership, drop rates and requirements.
 * Unknown metadata never becomes a high-tier or elemental item automatically.
 */
public record EquipmentAppearance(Kind kind,Rarity rarity,Material material,Element element) {
    public EquipmentAppearance {
        Objects.requireNonNull(kind);
        Objects.requireNonNull(rarity);
        Objects.requireNonNull(material);
        Objects.requireNonNull(element);
    }
    public enum Kind { WEAPON, ARMOR, ACCESSORY, UNKNOWN }
    public enum Rarity {
        COMMON(0xB8C4CF),UNCOMMON(0x83D9A2),RARE(0x6CBAFF),EPIC(0xB491FF),
        LEGENDARY(0xFFD278),MYTHIC(0xFF8BA7),UNIQUE(0x8CECE1),UNKNOWN(0x929DAC);
        private final int rgb;
        Rarity(int rgb){this.rgb=rgb;}
        public int argb(){return 0xFF000000|rgb;}
    }
    public enum Material {
        STEEL(0xC3CCD6),GOLD(0xE2B96A),OBSIDIAN(0x393343),CRYSTAL(0xA3DCE8),
        DRACONIC(0xB78976),UNKNOWN(0xFFFFFF);
        private final int rgb;
        Material(int rgb){this.rgb=rgb;}
        // Apply only to an explicitly tintable neutral material layer.
        public int argb(){return 0xFF000000|rgb;}
    }
    public enum Element {
        NONE(0),FIRE(0xFF8244),FROST(0x87E4FF),LIGHTNING(0xB7D5FF),
        SHADOW(0xB276F4),LIGHT(0xFFE49B),UNKNOWN(0);
        private final int rgb;
        Element(int rgb){this.rgb=rgb;}
        public boolean emits(){return this!=NONE&&this!=UNKNOWN;}
        public int argb(){return emits()?0xFF000000|rgb:0;}
    }
    public static EquipmentAppearance of(String kind,String rarity,String material,String element){
        return new EquipmentAppearance(parse(Kind.class,kind,Kind.UNKNOWN),
                parse(Rarity.class,rarity,Rarity.UNKNOWN),parse(Material.class,material,Material.UNKNOWN),
                parse(Element.class,element,Element.UNKNOWN));
    }
    private static <T extends Enum<T>> T parse(Class<T> type,String value,T unknown){
        if(value==null||value.length()>40)return unknown;
        try{return Enum.valueOf(type,value.trim().toUpperCase(Locale.ROOT));}
        catch(IllegalArgumentException invalid){return unknown;}
    }
    public static String label(Enum<?> value){
        String s=value.name().toLowerCase(Locale.ROOT);
        return s.substring(0,1).toUpperCase(Locale.ROOT)+s.substring(1);
    }
    public int materialTintArgb(){return material.argb();}
    public boolean hasElementalEffect(){return kind!=Kind.UNKNOWN&&element.emits();}
    /** Optional embellishments are bounded, independently of rarity or item power. */
    public int optionalLayers(VisualQuality quality){
        if(!hasElementalEffect()||quality==null)return 0;
        return switch(quality){case LOW -> 0;case BALANCED -> 1;case HIGH -> 2;case CINEMATIC -> 3;};
    }
    public double pulse(double ticks){
        if(!Double.isFinite(ticks))return .8;
        double t=((ticks%100)+100)%100/100.0;
        return .84+.12*Math.sin(t*Math.PI*2*(element==Element.LIGHTNING?3:1));
    }
    public record Line(String text,int argb){}
    public List<Line> lines(){
        return List.of(new Line("Rarity: "+label(rarity),rarity.argb()),
                new Line("Material: "+label(material),0xFFE3EAF5),
                new Line("Element: "+label(element),element.emits()?element.argb():0xFFB5C0CE));
    }
}
