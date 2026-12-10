package com.huntersandgates.transport.roads;

import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.RoadNetworkPlan.*;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import java.util.*;

/** Derived input to the existing road owner. These are requested streets, never observed native completion. */
public final class ProviderStreetLayout {
    public static final String POLICY="hg_requested_cityworld_grid_5_v1";
    private ProviderStreetLayout(){}
    private static void validate(CitySitePlan plan,CityTerrainSurvey.Result survey){
        if(!plan.fingerprint().equals(CitySitePlan.of(survey.seed(),survey.countries()).fingerprint()))throw new IllegalArgumentException("Street requests require the original saved terrain geometry");
    }
    private static int nearest(int chunk,int min,int max){
        int lower=chunk-Math.floorMod(chunk-2,5),upper=lower+5;
        boolean lo=lower>=min&&lower<=max,hi=upper>=min&&upper<=max;
        if(!lo&&!hi)throw new IllegalArgumentException("Approved city has no complete requested road row");
        return lo&&(!hi||chunk-lower<=upper-chunk)?lower:upper;
    }
    private static Anchor anchor(int x,int z){return new Anchor(new Point(x,z),false);}
    public static Map<SiteKey,LocalAnchors> anchors(CitySitePlan plan,CityTerrainSurvey.Result survey){
        validate(plan,survey);var result=new TreeMap<SiteKey,LocalAnchors>();
        for(var site:plan.sites())if(survey.admitted(site.countryId(),site.cityId())){
            int x=nearest(Math.floorDiv(site.centerX(),16),site.minChunkX(),site.maxChunkX())*16+8;
            int z=nearest(Math.floorDiv(site.centerZ(),16),site.minChunkZ(),site.maxChunkZ())*16+8;
            result.put(new SiteKey(site.countryId(),site.cityId()),new LocalAnchors(anchor(x,z),
                    anchor(x,site.minChunkZ()*16),anchor(site.maxChunkX()*16+15,z),
                    anchor(x,site.maxChunkZ()*16+15),anchor(site.minChunkX()*16,z)));
        }
        return Map.copyOf(result);
    }
    public static List<RoadConstructionPlan.LocalStreet> streets(CitySitePlan plan,CityTerrainSurvey.Result survey){
        validate(plan,survey);var result=new ArrayList<RoadConstructionPlan.LocalStreet>();
        for(var site:plan.sites())if(survey.admitted(site.countryId(),site.cityId())){
            var key=new SiteKey(site.countryId(),site.cityId());
            int firstX=site.minChunkX()+Math.floorMod(2-site.minChunkX(),5),firstZ=site.minChunkZ()+Math.floorMod(2-site.minChunkZ(),5);
            for(int x=firstX;x<=site.maxChunkX();x+=5)result.add(new RoadConstructionPlan.LocalStreet(key,
                    new Point(x*16+8,site.minChunkZ()*16),new Point(x*16+8,site.maxChunkZ()*16+15)));
            for(int z=firstZ;z<=site.maxChunkZ();z+=5)result.add(new RoadConstructionPlan.LocalStreet(key,
                    new Point(site.minChunkX()*16,z*16+8),new Point(site.maxChunkX()*16+15,z*16+8)));
            if(result.size()>RoadConstructionPlan.MAX_RAW_SEGMENTS)throw new IllegalArgumentException("Requested local streets exceed original road-owner bounds");
        }
        return List.copyOf(result);
    }
    public static String fingerprint(String providerPolicy,CitySitePlan plan,CityTerrainSurvey.Result survey){
        validate(plan,survey);
        if(providerPolicy==null||!providerPolicy.matches("[a-zA-Z0-9_:/+.-]{1,240}"))throw new IllegalArgumentException("Invalid saved provider policy");
        try{return HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest((POLICY+"\n"+providerPolicy+"\n"+plan.fingerprint()+"\n"+survey.fingerprint()).getBytes(java.nio.charset.StandardCharsets.UTF_8)));}
        catch(java.security.NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
    }
}
