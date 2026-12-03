package com.huntersandgates.society.raid;

import java.io.*;
import java.util.*;

/** A frozen, reviewed native technique used only in the local encounter forecast. */
public record ForecastTechnique(String id,Kind kind,int cost,int cooldown,int reach,long readyAt,int recovery) {
    public ForecastTechnique(String id,Kind kind,int cost,int cooldown,int reach,long readyAt){
        this(id,kind,cost,cooldown,reach,readyAt,0);
    }
    public enum Kind {
        ATTACK, PROTECTION, SELF_HEAL, ALLY_HEAL;
        public boolean heals(){return this==SELF_HEAL||this==ALLY_HEAL;}
    }
    public static final int MAX_TECHNIQUES=3;
    public ForecastTechnique {
        Objects.requireNonNull(kind);
        if(id==null||!id.matches("[a-z][a-z0-9_]{0,79}")||cost<2||cost>100
                ||cooldown<1||cooldown>72000||reach<0||reach>100||readyAt<0
                ||(kind.heals()?(recovery<1||recovery>16||reach!=0):recovery!=0))
            throw new IllegalArgumentException("Invalid forecast technique");
    }
    public record Loadout(List<ForecastTechnique> skills,int delay,long readyAt) {
        public static final Loadout EMPTY=new Loadout(List.of(),0,0);
        public Loadout {
            skills=List.copyOf(skills);
            if(skills.size()>MAX_TECHNIQUES||readyAt<0||(skills.isEmpty()?(delay!=0||readyAt!=0):delay<1||delay>1200))
                throw new IllegalArgumentException("Invalid forecast loadout");
            var kinds=EnumSet.noneOf(Kind.class);String previous=null;boolean recovery=false;
            for(var skill:skills){
                if(!kinds.add(skill.kind())||skill.kind().heals()&&recovery||previous!=null&&previous.compareTo(skill.id())>=0)
                    throw new IllegalArgumentException("Duplicate or unsorted forecast technique");
                previous=skill.id();recovery|=skill.kind().heals();
            }
        }
        public static Loadout of(List<ForecastTechnique> skills,int delay){
            if(skills.isEmpty())return EMPTY;
            return new Loadout(skills.stream().sorted(Comparator.comparing(ForecastTechnique::id)).toList(),delay,0);
        }
        public ForecastTechnique choose(Kind kind,int fatigue,long now){
            if(fatigue<0||fatigue>100||now<0||now==Long.MAX_VALUE||now<readyAt)return null;
            for(var skill:skills)if(skill.kind()==kind&&now>=skill.readyAt()&&skill.cost()<=100-fatigue)return skill;
            return null;
        }
        public Loadout used(ForecastTechnique skill,int fatigue,long now){
            if(skill==null||!skill.equals(choose(skill.kind(),fatigue,now)))
                throw new IllegalArgumentException("Forecast technique not ready");
            return new Loadout(skills.stream().map(s->s.equals(skill)?new ForecastTechnique(s.id(),s.kind(),s.cost(),
                    s.cooldown(),s.reach(),add(now,s.cooldown()),s.recovery()):s).toList(),delay,add(now,delay));
        }
        private static long add(long now,int duration){return now>Long.MAX_VALUE-duration?Long.MAX_VALUE:now+duration;}
    }
    static void write(DataOutputStream out,Loadout value,int version)throws IOException{
        out.writeByte(value.skills().size());out.writeShort(value.delay());out.writeLong(value.readyAt());
        for(var skill:value.skills()){
            out.writeUTF(skill.id());out.writeByte(skill.kind().ordinal());out.writeByte(skill.cost());
            out.writeInt(skill.cooldown());out.writeByte(skill.reach());out.writeLong(skill.readyAt());
            if(version>=3)out.writeByte(skill.recovery());
        }
    }
    static Loadout read(DataInputStream in,int version)throws IOException{
        int count=in.readUnsignedByte(),delay=in.readUnsignedShort();long ready=in.readLong();
        if(count>(version>=3?MAX_TECHNIQUES:2))throw new IllegalArgumentException("Too many forecast techniques");
        var skills=new ArrayList<ForecastTechnique>();
        for(int i=0;i<count;i++){
            String id=in.readUTF();int kind=in.readUnsignedByte();
            if(kind>=(version>=3?Kind.values().length:2))throw new IllegalArgumentException("Unknown forecast technique kind");
            skills.add(new ForecastTechnique(id,Kind.values()[kind],in.readUnsignedByte(),in.readInt(),in.readUnsignedByte(),in.readLong(),version>=3?in.readUnsignedByte():0));
        }
        return new Loadout(skills,delay,ready);
    }
}
