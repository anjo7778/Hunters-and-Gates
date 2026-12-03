package com.huntersandgates.families.sans;

import java.nio.ByteBuffer;
import java.util.*;
import com.huntersandgates.families.sans.OsteoforgeWukongState.*;

/** Pure, fail-closed dormant projection of the pinned native staff's idle state. */
public final class OsteoforgeWukongProjection {
    private static final String PREFIX="wukong:";
    private static final int MAX_STEPS=16384;
    private static final String COMMON="B:key_pressing I:charged4_timer I:red_timer I:last_stack I:stars_consumed B:is_in_special_attack B:is_special_success B:is_charging B:add_beans I:can_second_timer";
    private static final String DERIVE="I:repeating_derive_timer I:derive_timer B:can_first_derive B:can_second_derive I:can_first_timer B:can_jump_heavy B:play_sound B:protect_next_fall F:damage_reduce";
    private static final Map<Stance,String> SCHEMA=Map.of(
            Stance.SMASH,COMMON+" "+DERIVE+" I:stance",
            Stance.PILLAR,COMMON+" "+DERIVE+" B:pillar_feng_yu_zhuan B:pillar_jianghaifan I:pillar_jianghaifan_timer I:pillar_fashu_timer B:pillar_fashu_stack",
            Stance.THRUST,COMMON+" B:is_attack_key_down B:is_repeating_derive I:repeating_derive_timer B:thrust_key_pressing I:thrust_charged4_timer I:thrust_last_stack B:thrust_is_charging I:thrust_derive_timer I:thrust_derive_timer_two B:thrust_step_back B:thrust_second_back B:thrust_can_first_derive B:thrust_can_second_derive B:thrust_play_sound B:thrust_juesick_back B:thrust_meters_back B:thrust_protect_next_fall I:thrust_fashu_timer B:thrust_fashu_stack I:thrust_retreat_timer",
            Stance.GREATSAGE,COMMON+" B:can_second_derive I:can_first_timer B:play_sound B:protect_next_fall F:damage_reduce I:greatsage_one_timer I:greatsage_two_timer I:greatsage_three_timer I:greatsage_four_timer I:greatsage_charged4_timer I:greatsage_red_timer I:greatsage_stars_consumed I:greatsage_number B:greatsage_pillar");
    private OsteoforgeWukongProjection(){}
    /** Values must come from the current verified native provider, not the client. */
    public record Rules(float chargingSpeed,int maxStacks,int replacementLimit) {
        public Rules {
            if(!Float.isFinite(chargingSpeed)||chargingSpeed<=0||maxStacks!=4||replacementLimit<0)throw invalid();
        }
    }
    private static IllegalArgumentException invalid(){return new IllegalArgumentException("Unsupported dormant Wukong state");}
    private static int age(int value,long ticks){return (int)Math.max(0L,value-ticks);}
    private static int cooldown(int value,long ticks,int cap){return ticks==0?value:age(Math.min(Math.max(0,value-1),cap),ticks-1);}
    private static final class Data {
        private final TreeMap<String,Key> keys=new TreeMap<>();
        Data(Slot slot,String schema){
            for(Key k:slot.keys())keys.put(k.id(),k);
            Set<String> expected=new HashSet<>();
            for(String spec:schema.split(" ")){
                if(spec.isEmpty())continue;
                String id=PREFIX+spec.substring(2);expected.add(id);
                Key key=keys.get(id);if(key==null)throw invalid();
                byte[] b=key.data();char type=spec.charAt(0);
                if(type=='B'){if(b.length!=1||(b[0]!=0&&b[0]!=1))throw invalid();}
                else if(type=='I'){if(b.length!=4||ByteBuffer.wrap(b).getInt()<0)throw invalid();}
                else if(type=='F'){if(b.length!=4||!Float.isFinite(ByteBuffer.wrap(b).getFloat()))throw invalid();}
                else throw invalid();
            }
            if(!keys.keySet().equals(expected))throw invalid();
        }
        int i(String k){return ByteBuffer.wrap(required(k).data()).getInt();}
        boolean b(String k){return required(k).data()[0]!=0;}
        void i(String k,int v){required(k);keys.put(PREFIX+k,new Key(PREFIX+k,ByteBuffer.allocate(4).putInt(v).array()));}
        void b(String k,boolean v){required(k);keys.put(PREFIX+k,new Key(PREFIX+k,new byte[]{(byte)(v?1:0)}));}
        Key required(String k){Key key=keys.get(PREFIX+k);if(key==null)throw invalid();return key;}
        void off(String... names){for(String n:names)if(b(n))throw invalid();}
        void zero(String... names){for(String n:names)if(i(n)!=0)throw invalid();}
        void age(long ticks,String... names){for(String n:names)i(n,OsteoforgeWukongProjection.age(i(n),ticks));}
        List<Key> values(){return List.copyOf(keys.values());}
    }
    public static Optional<State> project(State state,long now,Rules rules){
        if(state==null||rules==null||now<state.capturedTick()||!state.idle())return Optional.empty();
        try{
            long ticks=now-state.capturedTick();
            var stance=state.stance();
            var innate=state.innate();
            if(innate.maximum()<1||innate.stack()>rules.maxStacks())throw invalid();
            Data style=new Data(state.style(),"");
            Data passive=new Data(state.passive(),"B:playing_staff_spin B:magicarts_cfda");
            Data dodge=new Data(state.dodge(),"I:count I:direction I:reset_timer B:dodge_played");
            Data focus=new Data(innate,SCHEMA.get(stance));
            // Native callbacks that could cause an attack, apply protection or grant Focus must be idle.
            switch(stance){
                case SMASH -> {focus.off("protect_next_fall");focus.zero("repeating_derive_timer","can_first_timer","can_second_timer");}
                case PILLAR -> {focus.off("protect_next_fall","pillar_feng_yu_zhuan","pillar_jianghaifan");focus.zero("repeating_derive_timer","can_first_timer","can_second_timer","pillar_fashu_timer");}
                case THRUST -> {focus.off("is_repeating_derive","thrust_meters_back","thrust_protect_next_fall","thrust_second_back","thrust_juesick_back");focus.zero("charged4_timer","thrust_derive_timer","thrust_derive_timer_two","thrust_fashu_timer");}
                // The pinned Great Sage release leaves protect_next_fall true,
                // but this innate has no reader or fall-protection callback for
                // that key. Preserve its original bookkeeping byte; the other
                // three stances' live protection flags must still be off.
                case GREATSAGE -> {focus.off("greatsage_pillar");focus.zero("greatsage_one_timer","greatsage_two_timer","greatsage_three_timer","greatsage_four_timer","greatsage_charged4_timer","greatsage_red_timer");}
            }
            if(dodge.i("count")>2||dodge.i("direction")>3||dodge.i("reset_timer")>100)throw invalid();
            if(focus.i("stars_consumed")>4||focus.i("last_stack")>4)throw invalid();
            if(stance==Stance.THRUST&&focus.i("thrust_last_stack")>4)throw invalid();
            if(stance==Stance.GREATSAGE&&focus.i("greatsage_number")>3)throw invalid();
            String decayKey=stance.decayKey().substring(PREFIX.length());
            if(focus.i(decayKey)>300)throw invalid();
            if(ticks==0)return Optional.of(state);
            // Captured only on safe ground; airborne combat opportunities cannot persist while absent.
            if(stance==Stance.SMASH)focus.b("can_jump_heavy",false);
            focus.age(ticks,"red_timer");
            switch(stance){
                case SMASH -> {focus.age(ticks,"derive_timer");if(focus.i("derive_timer")==0){focus.b("can_first_derive",false);focus.b("can_second_derive",false);}}
                case PILLAR -> focus.age(ticks,"derive_timer","pillar_jianghaifan_timer");
                case THRUST -> focus.age(ticks,"thrust_retreat_timer","repeating_derive_timer","can_second_timer");
                case GREATSAGE -> focus.age(ticks,"can_first_timer","can_second_timer");
            }
            int dodgeTimer=dodge.i("reset_timer");
            // Upstream resets COUNT when the decremented timer reaches one (not zero).
            if(dodgeTimer>=2&&ticks>=dodgeTimer-1L)dodge.i("count",0);
            dodge.age(ticks,"reset_timer");
            float resource=innate.resource(),maximum=innate.maximum(),decay=rules.chargingSpeed()/5F;
            if(!Float.isFinite(decay)||decay<=0||decay>=maximum||maximum-decay>=maximum)throw invalid();
            int stack=innate.stack(),timer=focus.i(decayKey),steps=0;
            String lastKey=stance==Stance.THRUST?"thrust_last_stack":"last_stack";
            while(ticks>0){
                if(++steps>MAX_STEPS)throw invalid();
                int last=focus.i(lastKey);
                if(stack>last&&stance!=Stance.GREATSAGE)focus.b(stance==Stance.THRUST?"thrust_play_sound":"play_sound",false);
                focus.i(lastKey,stack);
                int oldStack=stack,oldTimer=timer;float oldResource=resource;
                // Original breakProgress converts already-earned fractional Focus; it never gains resource here.
                double first=stance==Stance.GREATSAGE?maximum*0.3F:maximum*0.3;
                double second=stance==Stance.GREATSAGE?maximum*0.5F:maximum*0.5;
                double third=stance==Stance.GREATSAGE?maximum*0.7F:maximum*0.7;
                if((stack<1&&resource>first)||(stack<2&&resource>second)||(stack<3&&resource>third)){
                    resource=0.1F;stack++;
                }
                if(timer==1&&stack>=4){stack=3;resource=maximum-decay;}
                else if(timer==0&&stack>=3&&resource>(stance==Stance.GREATSAGE?decay+0.1F:decay+0.1))resource-=decay;
                if(timer>0)timer--;
                ticks--;
                // Skip only identical ticks up to the next exact timer boundary; never approximate float subtraction.
                if(oldStack==stack&&Float.floatToIntBits(oldResource)==Float.floatToIntBits(resource)){
                    if(timer==0&&oldTimer==0){ticks=0;}
                    else if(timer>1){long skip=Math.min(ticks,timer-1L);timer-=(int)skip;ticks-=skip;}
                }
            }
            focus.i(decayKey,timer);
            long elapsed=now-state.capturedTick();
            State projected=new State(state.owner(),now,stance,state.previousDodge(),
                    copy(state.style(),style,state.style().resource(),state.style().stack(),elapsed,rules),
                    copy(innate,focus,resource,stack,elapsed,rules),
                    copy(state.passive(),passive,state.passive().resource(),state.passive().stack(),elapsed,rules),
                    copy(state.dodge(),dodge,state.dodge().resource(),state.dodge().stack(),elapsed,rules));
            return projected.idle()?Optional.of(projected):Optional.empty();
        }catch(IllegalArgumentException|ArithmeticException invalid){return Optional.empty();}
    }
    private static Slot copy(Slot original,Data data,float resource,int stack,long ticks,Rules rules){
        return new Slot(original.skill(),resource,original.maximum(),stack,0,cooldown(original.replacementCooldown(),ticks,rules.replacementLimit()),false,data.values());
    }
}
