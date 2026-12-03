package com.huntersandgates.families.sans;
import java.nio.ByteBuffer;
import java.util.*;
import com.huntersandgates.families.sans.OsteoforgeWukongState.*;
public final class OsteoforgeWukongStateTest {
    private static int checks;
    private static void check(boolean value){checks++;if(!value)throw new AssertionError("check "+checks);}
    private static Key bool(String name,boolean v){return new Key("wukong:"+name,new byte[]{(byte)(v?1:0)});}
    private static Key integer(String name,int v){return new Key("wukong:"+name,ByteBuffer.allocate(4).putInt(v).array());}
    private static Slot slot(String id,int focus,List<Key> input){return new Slot(id,focus==0?0:12,100,focus,0,3,false,input.stream().sorted(Comparator.comparing(Key::id)).toList());}
    private static State state(Stance stance,UUID owner,int focus,boolean charging){
        var keys=new ArrayList<Key>();
        for(String key:List.of("key_pressing","is_charging","is_in_special_attack","add_beans"))keys.add(bool(key,charging&&key.equals("is_charging")));
        keys.add(integer(stance.decayKey().substring(7),123));
        if(stance==Stance.THRUST){for(String k:List.of("thrust_key_pressing","thrust_is_charging","is_attack_key_down","thrust_step_back","thrust_fashu_stack"))keys.add(bool(k,false));}
        else keys.add(new Key("wukong:damage_reduce",ByteBuffer.allocate(4).putFloat(-1).array()));
        if(stance==Stance.PILLAR)keys.add(bool("pillar_fashu_stack",false));
        return new State(owner,12345,stance,"epicfight:roll",slot(stance.style(),0,List.of()),slot(stance.innate(),focus,keys),
                slot("wukong:staff_spin",0,List.of(bool("playing_staff_spin",false),bool("magicarts_cfda",false))),
                slot("wukong:dodge",0,List.of(integer("count",2),integer("direction",3),integer("reset_timer",99),bool("dodge_played",true))));
    }
    public static void main(String[] args){
        UUID owner=UUID.fromString("01234567-89ab-cdef-0123-456789abcdef");
        for(Stance stance:Stance.values())for(int focus=0;focus<=4;focus++)for(boolean charging:new boolean[]{false,true}){
            State s=state(stance,owner,focus,charging);check(s.idle()!=charging);
            byte[] b=OsteoforgeWukongState.encode(s).orElseThrow();
            State d=OsteoforgeWukongState.decode(b,owner).orElseThrow();check(s.equals(d));check(Arrays.equals(b,OsteoforgeWukongState.encode(d).orElseThrow()));
            check(OsteoforgeWukongState.decode(b,new UUID(1,1)).isEmpty());
            for(int i=0;i<b.length;i++)check(OsteoforgeWukongState.decode(Arrays.copyOf(b,i),owner).isEmpty());
            check(OsteoforgeWukongState.decode(Arrays.copyOf(b,b.length+1),owner).isEmpty());
            byte[] bad=b.clone();bad[0]^=1;check(OsteoforgeWukongState.decode(bad,owner).isEmpty());
            check(d.innate().key(stance.decayKey()).isPresent());
        }
        byte[] input={0};Key k=new Key("wukong:count",input);input[0]=1;check(k.data()[0]==0);byte[] read=k.data();read[0]=1;check(k.data()[0]==0);
        try{new Key("wom:count",new byte[]{0});throw new AssertionError();}catch(IllegalArgumentException expected){checks++;}
        try{new Slot("wukong:dodge",Float.NaN,100,0,0,0,false,List.of());throw new AssertionError();}catch(IllegalArgumentException expected){checks++;}
        System.out.println("Wukong state codec checks: "+checks);
    }
}
