package com.huntersandgates.worldgen.provider;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Collection;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

/** Canonical native material/theme/library identity; includes empty pools and exact resource bytes. */
public final class CityMaterialIdentity {
    private CityMaterialIdentity(){}
    public static String digest(Map<String,? extends Collection<String>> pools,Map<String,String> resources){
        if(pools.size()>16384||resources.size()>8192)throw new IllegalArgumentException("City material policy exceeds its bounds");
        try{
            var sha=MessageDigest.getInstance("SHA-256");
            feed(sha,"hg-city-material-policy-1");
            for(var entry:new TreeMap<>(pools).entrySet()){
                feed(sha,"pool");feed(sha,entry.getKey());
                var sorted=new TreeSet<>(entry.getValue());
                if(sorted.size()>16384)throw new IllegalArgumentException("City palette exceeds its bounds");
                feed(sha,Integer.toString(sorted.size()));for(String value:sorted)feed(sha,value);
            }
            for(var entry:new TreeMap<>(resources).entrySet()){
                feed(sha,"resource");feed(sha,entry.getKey());feed(sha,entry.getValue());
            }
            return HexFormat.of().formatHex(sha.digest());
        }catch(java.security.NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
    }
    private static void feed(MessageDigest digest,String value){
        if(value==null||value.length()>1_048_576)throw new IllegalArgumentException("Invalid city material input");
        byte[] bytes=value.getBytes(StandardCharsets.UTF_8);
        digest.update(java.nio.ByteBuffer.allocate(4).putInt(bytes.length).array());digest.update(bytes);
    }
}
