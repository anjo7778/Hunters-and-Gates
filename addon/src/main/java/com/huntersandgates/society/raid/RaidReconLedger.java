package com.huntersandgates.society.raid;

import java.io.*;
import java.util.*;

/** Bounded first-hand hostile sightings for one confirmed native player raid session. */
public final class RaidReconLedger {
    public static final int MAX_SIGHTINGS=32, MAX_BYTES=16384;
    private static final int VERSION=1;
    public record Session(UUID viewer,UUID gate,long started,long entered,String dimension){
        public Session{
            Objects.requireNonNull(viewer);Objects.requireNonNull(gate);
            if(started<0||entered<started||!key(dimension))throw invalid();
        }
    }
    public record Sighting(UUID entity,String type,long tick,int maxHealth,int armor,int attack,
                           boolean ranged,int nativeThreatPercent){
        public Sighting{
            Objects.requireNonNull(entity);
            if(!key(type)||tick<0||maxHealth<1||maxHealth>1_000_000||armor< -1||armor>100
                    ||attack< -1||attack>1_000_000||nativeThreatPercent<100||nativeThreatPercent>189)throw invalid();
        }
    }
    private final Session session;
    private final TreeMap<UUID,Sighting> sightings=new TreeMap<>();
    private boolean capped;
    public RaidReconLedger(Session session){this.session=Objects.requireNonNull(session);}
    public Session session(){return session;}
    public boolean capped(){return capped;}
    public List<Sighting> sightings(){return List.copyOf(sightings.values());}
    public boolean matches(Session current,long now){
        return session.equals(current)&&now>=session.entered()&&sightings.values().stream().allMatch(s->s.tick()<=now);
    }
    /** Preserve first sighting of an exact hostile body. No double count or inference of later death. */
    public boolean observe(Session current,Sighting s,long now){
        if(s==null||!matches(current,now)||s.tick()!=now||sightings.containsKey(s.entity()))return false;
        if(sightings.size()==MAX_SIGHTINGS){if(capped)return false;capped=true;return true;}
        sightings.put(s.entity(),s);return true;
    }
    public byte[] save(){
        try(var bytes=new ByteArrayOutputStream();var out=new DataOutputStream(bytes)){
            out.writeInt(VERSION);id(out,session.viewer());id(out,session.gate());out.writeLong(session.started());
            out.writeLong(session.entered());out.writeUTF(session.dimension());out.writeBoolean(capped);out.writeByte(sightings.size());
            for(var s:sightings.values()){
                id(out,s.entity());out.writeUTF(s.type());out.writeLong(s.tick());out.writeInt(s.maxHealth());
                out.writeByte(s.armor()+1);out.writeInt(s.attack());out.writeBoolean(s.ranged());out.writeByte(s.nativeThreatPercent());
            }
            out.flush();return bytes.toByteArray();
        }catch(IOException impossible){throw new UncheckedIOException(impossible);}
    }
    public static RaidReconLedger load(byte[] bytes){
        if(bytes==null||bytes.length>MAX_BYTES)throw invalid();
        try(var in=new DataInputStream(new ByteArrayInputStream(bytes))){
            if(in.readInt()!=VERSION)throw invalid();
            var ledger=new RaidReconLedger(new Session(id(in),id(in),in.readLong(),in.readLong(),in.readUTF()));
            int capped=in.readUnsignedByte(),n=in.readUnsignedByte();
            if(capped>1||n>MAX_SIGHTINGS||capped==1&&n!=MAX_SIGHTINGS)throw invalid();
            ledger.capped=capped==1;
            for(int i=0;i<n;i++){
                var entity=id(in);String type=in.readUTF();long tick=in.readLong();int hp=in.readInt();
                int armor=in.readUnsignedByte()-1,attack=in.readInt(),ranged=in.readUnsignedByte(),threat=in.readUnsignedByte();
                if(ranged>1||tick<ledger.session.entered())throw invalid();
                var s=new Sighting(entity,type,tick,hp,armor,attack,ranged==1,threat);
                if(ledger.sightings.putIfAbsent(entity,s)!=null)throw invalid();
            }
            if(in.available()!=0||!Arrays.equals(bytes,ledger.save()))throw invalid();
            return ledger;
        }catch(IOException malformed){throw invalid();}
    }
    private static boolean key(String value){return value!=null&&value.length()<=240&&value.matches("[a-z0-9_.-]+:[a-z0-9_./-]+");}
    private static void id(DataOutputStream out,UUID id)throws IOException{out.writeLong(id.getMostSignificantBits());out.writeLong(id.getLeastSignificantBits());}
    private static UUID id(DataInputStream in)throws IOException{return new UUID(in.readLong(),in.readLong());}
    private static IllegalArgumentException invalid(){return new IllegalArgumentException("Invalid raid reconnaissance record");}
}
