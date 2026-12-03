package com.huntersandgates.monster;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** A review identity, not an authorization token: only the authenticated server may queue a recall. */
public final class RecallReview {
    private static final byte[] DOMAIN="huntersgates:recall-review:v1".getBytes(StandardCharsets.US_ASCII);
    private RecallReview(){}
    public static String identity(UUID incident,List<UUID> roster){
        Objects.requireNonNull(incident);Objects.requireNonNull(roster);
        if(roster.isEmpty())return "";
        if(roster.size()>EmergencyDispatchQueue.MAX_ROSTER||roster.stream().anyMatch(Objects::isNull)
                ||roster.stream().distinct().count()!=roster.size())throw new IllegalArgumentException("Invalid recall review roster");
        try{
            var digest=MessageDigest.getInstance("SHA-256");digest.update(DOMAIN);
            update(digest,incident);
            digest.update((byte)roster.size());
            for(UUID member:roster.stream().sorted().toList())update(digest,member);
            return HexFormat.of().formatHex(digest.digest());
        }catch(NoSuchAlgorithmException impossible){throw new IllegalStateException(impossible);}
    }
    private static void update(MessageDigest digest,UUID value){
        digest.update(ByteBuffer.allocate(16).putLong(value.getMostSignificantBits()).putLong(value.getLeastSignificantBits()).array());
    }
    public static boolean valid(String identity){
        return identity!=null&&identity.length()==64&&identity.chars().allMatch(c->c>='0'&&c<='9'||c>='a'&&c<='f');
    }
    public static boolean matches(UUID incident,List<UUID> roster,String reviewed){
        return valid(reviewed)&&reviewed.equals(identity(incident,roster));
    }
}
