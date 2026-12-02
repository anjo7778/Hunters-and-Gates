package com.huntersandgates.families.sans;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Bounded decoder for the server-captured native snapshot, never a network input. */
public final class OsteoforgeStateCodec {
    private static final int MAX_SNAPSHOT=65536,MAX_KEYS=64,MAX_KEY_BYTES=8192;
    private OsteoforgeStateCodec(){}
    public record Key(String id,byte[] bytes){
        public Key{if(!validId(id)||bytes==null||bytes.length>MAX_KEY_BYTES)throw new IllegalArgumentException("Invalid native data key");bytes=bytes.clone();}
        @Override public byte[] bytes(){return bytes.clone();}
    }
    public record Slot(String skill,float resource,float maximum,int stack,int duration,int replacementCooldown,
                       boolean activated,List<Key> keys){
        public Slot{keys=List.copyOf(keys);}
        public boolean idle(){return !activated&&duration==0;}
    }
    public record State(String item,Optional<Slot> innate,Optional<Slot> passive){
        public boolean idle(){return innate.isPresent()&&innate.get().idle()&&passive.map(Slot::idle).orElse(true);}
    }
    public static Optional<State> decode(byte[] bytes,String expectedItem){
        if(bytes==null||bytes.length==0||bytes.length>MAX_SNAPSHOT||!validId(expectedItem))return Optional.empty();
        try(var in=new DataInputStream(new ByteArrayInputStream(bytes))){
            if(in.readInt()!=1||!expectedItem.equals(in.readUTF()))return Optional.empty();
            var innate=slot(in);var passive=slot(in);
            if(innate.isEmpty()||in.read()!=-1)return Optional.empty();
            return Optional.of(new State(expectedItem,innate,passive));
        }catch(IOException|IllegalArgumentException malformed){return Optional.empty();}
    }
    /** Re-encode a server-projected native state using the captured canonical wire format. */
    static Optional<byte[]> encode(State state){
        if(state==null||!validId(state.item()))return Optional.empty();
        try{
            var bytes=new java.io.ByteArrayOutputStream();
            try(var out=new java.io.DataOutputStream(bytes)){
                out.writeInt(1);out.writeUTF(state.item());write(out,state.innate());write(out,state.passive());
            }
            var encoded=bytes.toByteArray();
            return decode(encoded,state.item()).isPresent()?Optional.of(encoded):Optional.empty();
        }catch(IOException|RuntimeException invalid){return Optional.empty();}
    }
    private static void write(java.io.DataOutputStream out,Optional<Slot> value)throws IOException{
        out.writeBoolean(value.isPresent());if(value.isEmpty())return;
        var slot=value.get();out.writeUTF(slot.skill());out.writeFloat(slot.resource());out.writeFloat(slot.maximum());
        out.writeInt(slot.stack());out.writeInt(slot.duration());out.writeInt(slot.replacementCooldown());out.writeBoolean(slot.activated());
        if(slot.keys().size()>MAX_KEYS)throw new IOException("Native key count");
        out.writeInt(slot.keys().size());
        for(var key:slot.keys()){byte[] bytes=key.bytes();out.writeUTF(key.id());out.writeInt(bytes.length);out.write(bytes);}
    }
    private static Optional<Slot> slot(DataInputStream in)throws IOException{
        int present=in.readUnsignedByte();
        if(present==0)return Optional.empty();
        if(present!=1)throw new IOException("Invalid native slot presence");
        String skill=in.readUTF();float resource=in.readFloat(),maximum=in.readFloat();
        int stack=in.readInt(),duration=in.readInt(),cooldown=in.readInt(),activated=in.readUnsignedByte(),count=in.readInt();
        if(!validId(skill)||!skill.startsWith("wom:")||!Float.isFinite(resource)||!Float.isFinite(maximum)
                ||resource<0||maximum<0||stack<0||duration<0||cooldown<0||activated>1||count<0||count>MAX_KEYS)
            throw new IOException("Invalid native slot state");
        var keys=new ArrayList<Key>(count);String previous="";
        for(int i=0;i<count;i++){
            String name=in.readUTF();int length=in.readInt();
            if(!validId(name)||name.compareTo(previous)<=0||length<0||length>MAX_KEY_BYTES||length>in.available())
                throw new IOException("Invalid native key order or length");
            byte[] data=in.readNBytes(length);if(data.length!=length)throw new IOException("Truncated native key");
            keys.add(new Key(name,data));previous=name;
        }
        return Optional.of(new Slot(skill,resource,maximum,stack,duration,cooldown,activated==1,keys));
    }
    private static boolean validId(String id){return id!=null&&id.length()<=128&&id.matches("[a-z0-9_.-]+:[a-z0-9_/.-]+");}
}
