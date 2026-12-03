package com.huntersandgates.families.sans;

import java.io.*;
import java.util.*;

/** Separate, server-owned Wukong state envelope. Never accept this format from a client. */
public final class OsteoforgeWukongState {
    private static final int MAGIC=0x574b5331, MAX_BYTES=65536, MAX_KEYS=64, MAX_KEY_BYTES=8192;
    public static final String ITEM="wukong:jingubang", EMPTY_DODGE="wukong:empty_dodge_slot";
    private OsteoforgeWukongState(){}

    public enum Stance {
        SMASH, PILLAR, THRUST, GREATSAGE;
        public String style(){return "wukong:"+name().toLowerCase(Locale.ROOT)+"_style";}
        public String innate(){return "wukong:"+name().toLowerCase(Locale.ROOT)+"_heavy_attack";}
        public String decayKey(){return this==THRUST?"wukong:thrust_charged4_timer":"wukong:charged4_timer";}
    }
    public record Key(String id, byte[] data) {
        public Key {
            if(!nativeId(id)||data==null||data.length==0||data.length>MAX_KEY_BYTES)throw invalid();
            data=data.clone();
        }
        @Override public byte[] data(){return data.clone();}
        @Override public boolean equals(Object other){return other instanceof Key k&&id.equals(k.id)&&Arrays.equals(data,k.data);}
        @Override public int hashCode(){return 31*id.hashCode()+Arrays.hashCode(data);}
    }
    public record Slot(String skill,float resource,float maximum,int stack,int duration,int replacementCooldown,
                       boolean activated,List<Key> keys) {
        public Slot {
            if(!nativeId(skill)||!Float.isFinite(resource)||!Float.isFinite(maximum)||resource<0||maximum<0
                    ||resource>maximum||stack<0||duration<0||replacementCooldown<0||keys==null||keys.size()>MAX_KEYS)throw invalid();
            keys=List.copyOf(keys);
            String previous="";
            for(Key key:keys){if(key.id().compareTo(previous)<=0)throw invalid();previous=key.id();}
        }
        public Optional<Key> key(String id){return keys.stream().filter(k->k.id().equals(id)).findFirst();}
        public boolean idle(){return !activated&&duration==0;}
    }
    public record State(UUID owner,long capturedTick,Stance stance,String previousDodge,
                        Slot style,Slot innate,Slot passive,Slot dodge) {
        public State {
            if(owner==null||owner.equals(new UUID(0,0))||capturedTick<0||stance==null||!validId(previousDodge)
                    ||previousDodge.equals("wukong:dodge")||style==null||innate==null||passive==null||dodge==null
                    ||!style.skill().equals(stance.style())||!innate.skill().equals(stance.innate())
                    ||!passive.skill().equals("wukong:staff_spin")||!dodge.skill().equals("wukong:dodge")
                    ||innate.stack()>4)throw invalid();
        }
        /** Do not freeze active damage immunity, held inputs or pending animation state across a morph. */
        public boolean idle(){
            if(!style.idle()||!innate.idle()||!passive.idle()||!dodge.idle())return false;
            if(!off(innate,"key_pressing")||!off(innate,"is_charging")||!off(innate,"is_in_special_attack")
                    ||!off(innate,"add_beans")||!off(passive,"playing_staff_spin")||!off(passive,"magicarts_cfda"))return false;
            if(stance==Stance.THRUST&&(!off(innate,"thrust_key_pressing")||!off(innate,"thrust_is_charging")
                    ||!off(innate,"is_attack_key_down")||!off(innate,"thrust_step_back")||!off(innate,"thrust_fashu_stack")))return false;
            if(stance==Stance.PILLAR&&!off(innate,"pillar_fashu_stack"))return false;
            if(stance!=Stance.THRUST){
                var reduction=innate.key("wukong:damage_reduce");
                if(reduction.isEmpty()||reduction.get().data.length!=4)return false;
                float value=java.nio.ByteBuffer.wrap(reduction.get().data).getFloat();
                if(!Float.isFinite(value)||value>0)return false;
            }
            return true;
        }
    }
    private static boolean off(Slot slot,String id){
        return slot.key("wukong:"+id).map(k->k.data.length==1&&k.data[0]==0).orElse(false);
    }
    private static boolean validId(String id){return id!=null&&id.length()<=128&&id.matches("[a-z0-9_.-]+:[a-z0-9_/.-]+");}
    private static boolean nativeId(String id){return validId(id)&&id.startsWith("wukong:");}
    private static IllegalArgumentException invalid(){return new IllegalArgumentException("Invalid Wukong custody state");}
    public static Optional<byte[]> encode(State state){
        if(state==null)return Optional.empty();
        try(var bytes=new ByteArrayOutputStream();var out=new DataOutputStream(bytes)){
            out.writeInt(MAGIC);out.writeUTF(ITEM);out.writeLong(state.owner().getMostSignificantBits());
            out.writeLong(state.owner().getLeastSignificantBits());out.writeLong(state.capturedTick());
            out.writeByte(state.stance().ordinal());out.writeUTF(state.previousDodge());
            write(out,state.style());write(out,state.innate());write(out,state.passive());write(out,state.dodge());
            if(bytes.size()>MAX_BYTES)return Optional.empty();
            return Optional.of(bytes.toByteArray());
        }catch(IOException|RuntimeException e){return Optional.empty();}
    }
    public static Optional<State> decode(byte[] bytes,UUID expectedOwner){
        if(bytes==null||bytes.length==0||bytes.length>MAX_BYTES||expectedOwner==null)return Optional.empty();
        try(var in=new DataInputStream(new ByteArrayInputStream(bytes))){
            if(in.readInt()!=MAGIC||!ITEM.equals(in.readUTF()))return Optional.empty();
            UUID owner=new UUID(in.readLong(),in.readLong());if(!owner.equals(expectedOwner))return Optional.empty();
            long tick=in.readLong();int stance=in.readUnsignedByte();if(stance>=Stance.values().length)return Optional.empty();
            String previous=in.readUTF();
            State state=new State(owner,tick,Stance.values()[stance],previous,read(in),read(in),read(in),read(in));
            return in.read()==-1?Optional.of(state):Optional.empty();
        }catch(IOException|RuntimeException e){return Optional.empty();}
    }
    private static void write(DataOutputStream out,Slot slot)throws IOException{
        out.writeUTF(slot.skill());out.writeFloat(slot.resource());out.writeFloat(slot.maximum());out.writeInt(slot.stack());
        out.writeInt(slot.duration());out.writeInt(slot.replacementCooldown());out.writeBoolean(slot.activated());
        out.writeInt(slot.keys().size());
        for(Key key:slot.keys()){out.writeUTF(key.id());out.writeInt(key.data.length);out.write(key.data);if(out.size()>MAX_BYTES)throw new IOException("State size");}
    }
    private static Slot read(DataInputStream in)throws IOException{
        String skill=in.readUTF();float resource=in.readFloat(),maximum=in.readFloat();
        int stack=in.readInt(),duration=in.readInt(),cooldown=in.readInt(),active=in.readUnsignedByte(),n=in.readInt();
        if(active>1||n<0||n>MAX_KEYS)throw new IOException("Slot bounds");
        List<Key> keys=new ArrayList<>(n);
        for(int i=0;i<n;i++){
            String id=in.readUTF();int length=in.readInt();
            if(length<1||length>MAX_KEY_BYTES||length>in.available())throw new IOException("Key bounds");
            keys.add(new Key(id,in.readNBytes(length)));
        }
        return new Slot(skill,resource,maximum,stack,duration,cooldown,active==1,keys);
    }
}
