package com.huntersandgates.equipment;

import java.util.*;

/** Versioned discovery tables; preserve the original order, weights and empty results for old receipts. */
public final class ExceptionalTreasureRules {
    public static final int BASIS=10_000;
    public record Entry(String id,String grade,String kind,int weight){}
    public static final int CURRENT_VERSION=2;
    private static final List<Entry> TABLE_V1=List.of(
        new Entry("huntersgates:sovereign_blade","OMEGA","gear",80),
        new Entry("huntersgates:origin_edge","GOD","gear",10),
        new Entry("huntersgates:celestial_guard_helmet","OMEGA","gear",80),
        new Entry("huntersgates:celestial_guard_chestplate","OMEGA","gear",80),
        new Entry("huntersgates:celestial_guard_leggings","OMEGA","gear",80),
        new Entry("huntersgates:celestial_guard_boots","OMEGA","gear",80),
        new Entry("huntersgates:origin_regalia_helmet","GOD","gear",10),
        new Entry("huntersgates:origin_regalia_chestplate","GOD","gear",10),
        new Entry("huntersgates:origin_regalia_leggings","GOD","gear",10),
        new Entry("huntersgates:origin_regalia_boots","GOD","gear",10),
        new Entry("huntersgates:precision_omega_runestone","OMEGA","equipment_runestone",50),
        new Entry("huntersgates:fury_omega_runestone","OMEGA","equipment_runestone",50),
        new Entry("huntersgates:protection_omega_runestone","OMEGA","equipment_runestone",50),
        new Entry("huntersgates:vitality_god_runestone","GOD","equipment_runestone",10),
        new Entry("huntersgates:swiftness_god_runestone","GOD","equipment_runestone",10),
        new Entry("huntersgates:skill_runestone_blink_omega","OMEGA","skill_runestone",50),
        new Entry("huntersgates:skill_runestone_blink_god","GOD","skill_runestone",10),
        new Entry("huntersgates:skill_runestone_sanctuary_omega","OMEGA","skill_runestone",50),
        new Entry("huntersgates:skill_runestone_sanctuary_god","GOD","skill_runestone",10),
        new Entry("huntersgates:skill_runestone_cleansing_wave_omega","OMEGA","skill_runestone",50),
        new Entry("huntersgates:skill_runestone_cleansing_wave_god","GOD","skill_runestone",10),
        new Entry("huntersgates:skill_runestone_shield_pulse_omega","OMEGA","skill_runestone",50),
        new Entry("huntersgates:skill_runestone_shield_pulse_god","GOD","skill_runestone",10),
        new Entry("huntersgates:skill_runestone_stasis_field_omega","OMEGA","skill_runestone",50),
        new Entry("huntersgates:skill_runestone_stasis_field_god","GOD","skill_runestone",10)
    );
    private static final List<Entry> TABLE_V2=java.util.stream.Stream.concat(TABLE_V1.stream(),List.of(
        new Entry("huntersgates:monarchs_crown","GOD","artifact",10),
        new Entry("huntersgates:nullstone_relic","OMEGA","artifact",50)
    ).stream()).toList();
    public static List<Entry> table(int version){
        return switch(version){case 1->TABLE_V1;case 2->TABLE_V2;default->throw new IllegalArgumentException("Unknown treasure table version");};
    }
    public static List<Entry> table(){return table(CURRENT_VERSION);}
    public static String outcome(int roll){return outcome(CURRENT_VERSION,roll);}
    public static String outcome(int version,int roll){
        if(roll<0||roll>=BASIS)throw new IllegalArgumentException("Invalid treasure roll");
        int cumulative=0;
        for(var entry:table(version)){cumulative+=entry.weight();if(roll<cumulative)return entry.id();}
        return "";
    }
    private static long mix(long n){
        n=(n^(n>>>30))*0xbf58476d1ce4e5b9L;n=(n^(n>>>27))*0x94d049bb133111ebL;return n^(n>>>31);
    }
    public static int roll(long seed,UUID instance){
        Objects.requireNonNull(instance);
        long hash=mix(seed^0x43d877352c92fe09L)^mix(instance.getMostSignificantBits())^mix(instance.getLeastSignificantBits());
        return (int)Long.remainderUnsigned(mix(hash),BASIS);
    }
    private ExceptionalTreasureRules(){}
}
