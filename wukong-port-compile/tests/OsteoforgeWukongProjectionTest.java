package com.huntersandgates.families.sans;

import java.nio.ByteBuffer;
import java.util.*;
import com.huntersandgates.families.sans.OsteoforgeWukongState.*;

public final class OsteoforgeWukongProjectionTest {
    private static final UUID OWNER=UUID.fromString("01234567-89ab-cdef-0123-456789abcdef");
    private static final OsteoforgeWukongProjection.Rules RULES=new OsteoforgeWukongProjection.Rules(1.2F,4,20);
    private static final String BASE="B:key_pressing I:charged4_timer I:red_timer I:last_stack I:stars_consumed B:is_in_special_attack B:is_special_success B:is_charging B:add_beans I:can_second_timer";
    private static final String DERIVE="I:repeating_derive_timer I:derive_timer B:can_first_derive B:can_second_derive I:can_first_timer B:can_jump_heavy B:play_sound B:protect_next_fall F:damage_reduce";
    private static final Map<Stance,String> FIXTURE=Map.of(
            Stance.SMASH,BASE+" "+DERIVE+" I:stance",
            Stance.PILLAR,BASE+" "+DERIVE+" B:pillar_feng_yu_zhuan B:pillar_jianghaifan I:pillar_jianghaifan_timer I:pillar_fashu_timer B:pillar_fashu_stack",
            Stance.THRUST,BASE+" B:is_attack_key_down B:is_repeating_derive I:repeating_derive_timer B:thrust_key_pressing I:thrust_charged4_timer I:thrust_last_stack B:thrust_is_charging I:thrust_derive_timer I:thrust_derive_timer_two B:thrust_step_back B:thrust_second_back B:thrust_can_first_derive B:thrust_can_second_derive B:thrust_play_sound B:thrust_juesick_back B:thrust_meters_back B:thrust_protect_next_fall I:thrust_fashu_timer B:thrust_fashu_stack I:thrust_retreat_timer",
            Stance.GREATSAGE,BASE+" B:can_second_derive I:can_first_timer B:play_sound B:protect_next_fall F:damage_reduce I:greatsage_one_timer I:greatsage_two_timer I:greatsage_three_timer I:greatsage_four_timer I:greatsage_charged4_timer I:greatsage_red_timer I:greatsage_stars_consumed I:greatsage_number B:greatsage_pillar");
    private static int checks;
    private static void check(boolean b){if(!b)throw new AssertionError("check "+(++checks));checks++;}
    private static Key integer(String k,int v){return new Key("wukong:"+k,ByteBuffer.allocate(4).putInt(v).array());}
    private static Key bool(String k,boolean v){return new Key("wukong:"+k,new byte[]{(byte)(v?1:0)});}
    private static int integer(Slot s,String k){return ByteBuffer.wrap(s.key("wukong:"+k).orElseThrow().data()).getInt();}
    private static boolean bool(Slot s,String k){return s.key("wukong:"+k).orElseThrow().data()[0]!=0;}
    private static Slot slot(String skill,String schema,int stack,float resource,Map<String,Key> edits){
        List<Key> keys=new ArrayList<>();
        for(String v:schema.split(" ")){if(v.isEmpty())continue;String k=v.substring(2);keys.add(edits.getOrDefault(k,switch(v.charAt(0)){
            case 'B' -> bool(k,false); case 'I' -> integer(k,0); default -> new Key("wukong:"+k,ByteBuffer.allocate(4).putFloat(-1).array());}));}
        keys.sort(Comparator.comparing(Key::id));return new Slot(skill,resource,120,stack,0,20,false,keys);
    }
    private static State fixture(Stance stance,int stack,float resource,int timer,int dodgeTimer){
        Map<String,Key> keys=new HashMap<>();
        String decay=stance.decayKey().substring(7);keys.put(decay,integer(decay,timer));
        keys.put("red_timer",integer("red_timer",9));
        if(stance==Stance.SMASH||stance==Stance.PILLAR){keys.put("derive_timer",integer("derive_timer",10));keys.put("can_first_derive",bool("can_first_derive",true));}
        if(stance==Stance.PILLAR)keys.put("pillar_jianghaifan_timer",integer("pillar_jianghaifan_timer",12));
        if(stance==Stance.THRUST){keys.put("thrust_retreat_timer",integer("thrust_retreat_timer",15));keys.put("repeating_derive_timer",integer("repeating_derive_timer",18));keys.put("can_second_timer",integer("can_second_timer",20));}
        if(stance==Stance.GREATSAGE){keys.put("can_first_timer",integer("can_first_timer",11));keys.put("can_second_timer",integer("can_second_timer",21));}
        return new State(OWNER,100,stance,"epicfight:roll",slot(stance.style(),"",0,0,Map.of()),
                slot(stance.innate(),FIXTURE.get(stance),stack,resource,keys),
                slot("wukong:staff_spin","B:playing_staff_spin B:magicarts_cfda",0,0,Map.of()),
                slot("wukong:dodge","I:count I:direction I:reset_timer B:dodge_played",0,0,Map.of("count",integer("count",2),"direction",integer("direction",3),"reset_timer",integer("reset_timer",dodgeTimer))));
    }
    private static State at(State s,long now){return OsteoforgeWukongProjection.project(s,now,RULES).orElseThrow();}
    private static State replace(State s,Slot innate){return new State(s.owner(),s.capturedTick(),s.stance(),s.previousDodge(),s.style(),innate,s.passive(),s.dodge());}
    private static Slot edit(Slot s,Key k){var keys=new TreeMap<String,Key>();s.keys().forEach(v->keys.put(v.id(),v));keys.put(k.id(),k);return new Slot(s.skill(),s.resource(),s.maximum(),s.stack(),s.duration(),s.replacementCooldown(),s.activated(),List.copyOf(keys.values()));}
    public static void main(String[] args){
        float decay=RULES.chargingSpeed()/5F;
        for(Stance stance:Stance.values()){
            String dk=stance.decayKey().substring(7);State original=fixture(stance,4,120,3,3);
            check(at(original,100).equals(original));check(OsteoforgeWukongProjection.project(original,99,RULES).isEmpty());
            var pre=at(original,102);check(pre.innate().stack()==4);check(integer(pre.innate(),dk)==1);check(integer(pre.dodge(),"count")==0);check(integer(pre.dodge(),"reset_timer")==1);
            var crossing=at(original,103);check(crossing.innate().stack()==3);check(crossing.innate().resource()==120-decay);check(integer(crossing.innate(),dk)==0);
            var after=at(original,104);check(after.innate().resource()==(120-decay)-decay);check(integer(after.innate(),"red_timer")==5);check(after.innate().replacementCooldown()==16);
            var late=at(original,100_000_000_000L);check(late.innate().stack()==3);check(late.innate().resource()<=decay+0.1F);check(late.innate().resource()>0);check(late.dodge().replacementCooldown()==0);check(late.previousDodge().equals(original.previousDodge()));
            if(stance==Stance.SMASH){check(integer(late.innate(),"derive_timer")==0);check(!bool(late.innate(),"can_first_derive"));}
            if(stance==Stance.PILLAR)check(integer(late.innate(),"pillar_jianghaifan_timer")==0);
            if(stance==Stance.THRUST)check(integer(late.innate(),"thrust_retreat_timer")==0);
            if(stance==Stance.GREATSAGE)check(integer(late.innate(),"can_first_timer")==0);
            check(OsteoforgeWukongProjection.project(replace(original,edit(original.innate(),bool("is_charging",true))),101,RULES).isEmpty());
            check(OsteoforgeWukongProjection.project(replace(original,edit(original.innate(),integer("unknown",0))),101,RULES).isEmpty());
            check(OsteoforgeWukongProjection.project(replace(original,edit(original.innate(),bool(dk,false))),101,RULES).isEmpty());
            // A real Great Sage charged release consumes its Focus and leaves
            // this unused native bit true. Its value survives custody exactly;
            // the corresponding live immunity in other stances remains denied.
            State released=fixture(stance,0,1,0,0);
            String protection=stance==Stance.THRUST?"thrust_protect_next_fall":"protect_next_fall";
            released=replace(released,edit(released.innate(),bool(protection,true)));
            if(stance==Stance.GREATSAGE){
                check(at(released,100).equals(released));
                for(long time:new long[]{101,140,100_000_000_000L}){
                    var projected=at(released,time);
                    check(bool(projected.innate(),protection));
                    check(projected.innate().stack()==0&&projected.innate().resource()==1);
                }
                check(OsteoforgeWukongProjection.project(replace(released,
                        edit(released.innate(),bool("greatsage_pillar",true))),100,RULES).isEmpty());
            }else{
                check(OsteoforgeWukongProjection.project(released,100,RULES).isEmpty());
                check(OsteoforgeWukongProjection.project(released,140,RULES).isEmpty());
            }
            for(int focus=0;focus<=4;focus++)for(int timer:new int[]{0,1,2,3,300})for(int end:new int[]{1,2,4,11,299,301,700}){
                State s=fixture(stance,focus,focus==0?40:focus==1?61:focus==2?85:120,timer,100);
                State once=at(s,100+end);State step=s;
                for(int tick=1;tick<=end;tick++)step=at(step,100+tick);
                check(once.equals(step));check(once.stance()==stance);check(once.innate().stack()<=4);
            }
        }
        System.out.println("Wukong projection checks: "+checks);
    }
}
