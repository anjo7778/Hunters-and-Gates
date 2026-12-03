package com.huntersandgates.society.raid;

import java.io.*;
import java.util.*;

/** Pending living-body continuity within one native raid session; no injury/death or outcome authority. */
public final class RaidHelperHealthHandoff {
    public static final int MAX_HELPERS=50, MAX_BYTES=56+40*MAX_HELPERS;
    private static final int VERSION=1;
    public record Session(UUID owner,UUID gate,long started,long entered){
        public Session{
            Objects.requireNonNull(owner);Objects.requireNonNull(gate);
            if(started<0||entered<started)throw invalid();
        }
    }
    public record Health(UUID profile,UUID body,float health,float maxHealth){
        public Health{
            Objects.requireNonNull(profile);Objects.requireNonNull(body);
            if(!valid(health,maxHealth))throw invalid();
        }
        /** Never increase actual health, preserve absolute HP and proportion, never manufacture a death. */
        public float cap(float current,float maximum){
            if(!valid(current,maximum))return current;
            float capped=(float)Math.min(current,Math.min(health,(double)health*maximum/maxHealth));
            return capped>0&&Float.isFinite(capped)?capped:current;
        }
    }
    private final Session session;
    private final TreeMap<UUID,Health> pending=new TreeMap<>();
    public RaidHelperHealthHandoff(Session session){this.session=Objects.requireNonNull(session);}
    public Session session(){return session;}
    public List<Health> pending(){return List.copyOf(pending.values());}
    public Health get(UUID profile){return pending.get(profile);}
    public boolean empty(){return pending.isEmpty();}
    /** Do not overwrite an unconsumed observation with a fresh or duplicate body. */
    public boolean remember(Health h){
        if(h==null||pending.size()>=MAX_HELPERS||pending.containsKey(h.profile())
                ||pending.values().stream().anyMatch(old->old.body().equals(h.body())))return false;
        pending.put(h.profile(),h);return true;
    }
    public boolean consume(Health h){return h!=null&&pending.remove(h.profile(),h);}
    public byte[] save(){
        try(var bytes=new ByteArrayOutputStream();var out=new DataOutputStream(bytes)){
            out.writeInt(VERSION);id(out,session.owner());id(out,session.gate());
            out.writeLong(session.started());out.writeLong(session.entered());out.writeInt(pending.size());
            for(var h:pending.values()){
                id(out,h.profile());id(out,h.body());out.writeFloat(h.health());out.writeFloat(h.maxHealth());
            }
            out.flush();return bytes.toByteArray();
        }catch(IOException impossible){throw new UncheckedIOException(impossible);}
    }
    public static RaidHelperHealthHandoff load(byte[] bytes){
        if(bytes==null||bytes.length<56||bytes.length>MAX_BYTES)throw invalid();
        try(var in=new DataInputStream(new ByteArrayInputStream(bytes))){
            if(in.readInt()!=VERSION)throw invalid();
            var result=new RaidHelperHealthHandoff(new Session(id(in),id(in),in.readLong(),in.readLong()));
            int size=in.readInt();if(size<0||size>MAX_HELPERS||in.available()!=40*size)throw invalid();
            for(int i=0;i<size;i++)if(!result.remember(new Health(id(in),id(in),in.readFloat(),in.readFloat())))throw invalid();
            if(!Arrays.equals(bytes,result.save()))throw invalid();
            return result;
        }catch(IOException malformed){throw invalid();}
    }
    private static boolean valid(float health,float max){return Float.isFinite(health)&&Float.isFinite(max)&&health>0&&health<=max;}
    private static void id(DataOutputStream out,UUID value)throws IOException{out.writeLong(value.getMostSignificantBits());out.writeLong(value.getLeastSignificantBits());}
    private static UUID id(DataInputStream in)throws IOException{return new UUID(in.readLong(),in.readLong());}
    private static IllegalArgumentException invalid(){return new IllegalArgumentException("Invalid native raid helper health handoff");}
}
