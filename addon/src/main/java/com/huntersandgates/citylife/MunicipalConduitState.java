package com.huntersandgates.citylife;

import java.util.*;

/** Physical continuity observations inside the original Citylife owner.
 * Unknown fragments are never intact. The derived frozen layout binds once;
 * a different layout must not relabel any retained physical observation. */
final class MunicipalConduitState {
    static final String POLICY="road_conduits_v1";
    static final int MAX_FRAGMENTS=65536;
    static final long MAX_TANK_LEVELS=(1L<<48)-1;
    private final NavigableMap<String,Long> tanks=new TreeMap<>();
    private String fingerprint;
    private int boundFragments=-1;
    private final NavigableMap<Integer,Integer> observations=new TreeMap<>();
    MunicipalConduitState(){this("",Map.of());}
    MunicipalConduitState(String fingerprint,Map<Integer,Integer> observations){
        if(fingerprint==null||!fingerprint.isEmpty()&&!fingerprint.matches("[a-f0-9]{64}")
                ||observations==null||observations.size()>MAX_FRAGMENTS||fingerprint.isEmpty()&&!observations.isEmpty())
            throw new IllegalArgumentException("Invalid physical municipal observation owner");
        this.fingerprint=fingerprint;
        for(var entry:observations.entrySet()){
            check(entry.getKey(),entry.getValue());this.observations.put(entry.getKey(),entry.getValue());
        }
    }
    boolean bind(String expected,int fragments){
        if(expected==null||!expected.matches("[a-f0-9]{64}")||fragments<0||fragments>MAX_FRAGMENTS)
            throw new IllegalArgumentException("Invalid frozen municipal layout binding");
        if(!fingerprint.isEmpty()&&!fingerprint.equals(expected)||boundFragments>=0&&boundFragments!=fragments
                ||observations.keySet().stream().anyMatch(i->i>=fragments))return false;
        if(fingerprint.isEmpty())fingerprint=expected;
        boundFragments=fragments;
        return true;
    }
    boolean record(int fragment,int mask){
        check(fragment,mask);if(fingerprint.isEmpty()||boundFragments<0||fragment>=boundFragments)throw new IllegalStateException("Physical observations require an exact bound original layout fragment");
        var before=observations.put(fragment,mask);return before==null||before!=mask;
    }
    boolean forget(int fragment){if(fragment<0||fragment>=MAX_FRAGMENTS)throw new IllegalArgumentException("Invalid municipal fragment");return observations.remove(fragment)!=null;}
    int reading(int fragment){return boundFragments<0||fragment<0||fragment>=boundFragments?-1:observations.getOrDefault(fragment,-1);}
    boolean recordTanks(String facility,long levels){
        if(facility==null||facility.isEmpty()||facility.length()>128||levels<0||levels>MAX_TANK_LEVELS)throw new IllegalArgumentException("Invalid original cistern observation");
        if(!tanks.containsKey(facility)&&tanks.size()>=MunicipalDistrict.MAX_DISTRICTS)throw new IllegalArgumentException("Too many municipal cistern observations");
        var before=tanks.put(facility,levels);return before==null||before!=levels;
    }
    long tankLevels(String facility){return tanks.getOrDefault(facility,-1L);}
    boolean forgetTanks(String facility){return tanks.remove(facility)!=null;}
    Map<String,Long> tanks(){return Collections.unmodifiableMap(tanks);}
    String fingerprint(){return fingerprint;}
    Map<Integer,Integer> observations(){return Collections.unmodifiableMap(observations);}
    private static void check(Integer fragment,Integer mask){
        if(fragment==null||fragment<0||fragment>=MAX_FRAGMENTS||mask==null||mask<0||mask>3)
            throw new IllegalArgumentException("Invalid bounded municipal continuity observation");
    }
}
