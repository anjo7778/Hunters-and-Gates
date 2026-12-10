package com.huntersandgates.citylife;

import java.util.*;

/** Physical continuity observations inside the original Citylife owner.
 * Unknown fragments are never intact. The derived frozen layout binds once;
 * a different layout must not relabel any retained physical observation. */
final class MunicipalConduitState {
    static final String POLICY="road_conduits_v1";
    static final int MAX_FRAGMENTS=65536;
    static final String COUNTRY_POLICY="road_conduits_country_v1";
    static final int COUNTRY_ID_SLOTS=32*MAX_FRAGMENTS;
    private final String policy;
    record CountryClaim(String fingerprint,int fragments){
        CountryClaim{if(fingerprint==null||!fingerprint.matches("[a-f0-9]{64}")||fragments<1||fragments>MAX_FRAGMENTS)throw new IllegalArgumentException("Invalid exact country geometry claim");}
    }
    private final NavigableMap<Integer,CountryClaim> countries=new TreeMap<>();
    private final Set<Integer> boundCountries=new HashSet<>();
    Map<Integer,CountryClaim> countryClaims(){return Collections.unmodifiableMap(countries);}
    void restoreCountry(int country,String fingerprint,int fragments){
        if(!countryIndexed()||country<0||country>31||countries.putIfAbsent(country,new CountryClaim(fingerprint,fragments))!=null)
            throw new IllegalArgumentException("Invalid or duplicate saved country geometry");
    }
    boolean bindCountry(int country,String fingerprint,int fragments){
        if(!countryIndexed()||country<0||country>31||boundFragments!=COUNTRY_ID_SLOTS)return false;
        var wanted=new CountryClaim(fingerprint,fragments);var old=countries.get(country);
        if(old!=null&&!old.equals(wanted)||old==null&&!countryObservations(country).isEmpty()
                ||countryObservations(country).keySet().stream().anyMatch(i->i%MAX_FRAGMENTS>=fragments))return false;
        if(old==null)countries.put(country,wanted);boundCountries.add(country);return true;
    }
    String policy(){return policy;}
    boolean countryIndexed(){return COUNTRY_POLICY.equals(policy);}
    private int idSlots(){return countryIndexed()?COUNTRY_ID_SLOTS:MAX_FRAGMENTS;}
    static final long MAX_TANK_LEVELS=(1L<<48)-1;
    private final NavigableMap<String,Long> tanks=new TreeMap<>();
    private String fingerprint;
    private int boundFragments=-1;
    private final NavigableMap<Integer,Integer> observations=new TreeMap<>();
    MunicipalConduitState(){this("",Map.of());}
    MunicipalConduitState(String fingerprint,Map<Integer,Integer> observations){this(POLICY,fingerprint,observations);}
    MunicipalConduitState(String policy,String fingerprint,Map<Integer,Integer> observations){
        if(!POLICY.equals(policy)&&!COUNTRY_POLICY.equals(policy))throw new IllegalArgumentException("Unknown closed municipal continuity policy");
        this.policy=policy;
        if(fingerprint==null||!fingerprint.isEmpty()&&!fingerprint.matches("[a-f0-9]{64}")
                ||observations==null||observations.size()>idSlots()||fingerprint.isEmpty()&&!observations.isEmpty())
            throw new IllegalArgumentException("Invalid physical municipal observation owner");
        this.fingerprint=fingerprint;
        for(var entry:observations.entrySet()){
            check(entry.getKey(),entry.getValue());this.observations.put(entry.getKey(),entry.getValue());
        }
    }
    boolean bind(String expected,int fragments){
        if(expected==null||!expected.matches("[a-f0-9]{64}")||fragments<0||fragments>idSlots())
            throw new IllegalArgumentException("Invalid frozen municipal layout binding");
        if(!fingerprint.isEmpty()&&!fingerprint.equals(expected)||boundFragments>=0&&boundFragments!=fragments
                ||observations.keySet().stream().anyMatch(i->i>=fragments))return false;
        if(fingerprint.isEmpty())fingerprint=expected;
        boundFragments=fragments;
        return true;
    }
    boolean record(int fragment,int mask){
        check(fragment,mask);if(fingerprint.isEmpty()||boundFragments<0||fragment>=boundFragments)throw new IllegalStateException("Physical observations require an exact bound original layout fragment");
        if(countryIndexed()&&(!boundCountries.contains(fragment/MAX_FRAGMENTS)||fragment%MAX_FRAGMENTS>=countries.get(fragment/MAX_FRAGMENTS).fragments()))
            throw new IllegalStateException("Country observations require their exact derived geometry");
        var before=observations.put(fragment,mask);return before==null||before!=mask;
    }
    boolean forget(int fragment){if(fragment<0||fragment>=idSlots())throw new IllegalArgumentException("Invalid municipal fragment");return observations.remove(fragment)!=null;}
    int reading(int fragment){
        if(boundFragments<0||fragment<0||fragment>=boundFragments)return -1;
        if(countryIndexed()&&(!boundCountries.contains(fragment/MAX_FRAGMENTS)||fragment%MAX_FRAGMENTS>=countries.get(fragment/MAX_FRAGMENTS).fragments()))return -1;
        return observations.getOrDefault(fragment,-1);
    }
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
    boolean forgetAll(){if(observations.isEmpty())return false;observations.clear();return true;}
    Map<Integer,Integer> countryObservations(int country){
        if(!countryIndexed()||country<0||country>31)throw new IllegalArgumentException("Invalid country continuity view");
        return Collections.unmodifiableMap(observations.subMap(country*MAX_FRAGMENTS,true,(country+1)*MAX_FRAGMENTS,false));
    }
    private void check(Integer fragment,Integer mask){
        if(fragment==null||fragment<0||fragment>=idSlots()||mask==null||mask<0||mask>3)
            throw new IllegalArgumentException("Invalid bounded municipal continuity observation");
    }
}
