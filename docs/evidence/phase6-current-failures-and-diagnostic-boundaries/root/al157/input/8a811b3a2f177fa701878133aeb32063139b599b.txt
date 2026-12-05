package com.huntersandgates.families.spirit_arsenal.gametest;

import com.google.gson.GsonBuilder;
import com.mojang.logging.LogUtils;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;

/** Exact-body passive history. No event, tick, damage, lookup, or cleanup is replayed. */
public final class ArsenalPlayerLifecycleObservation {
    private static final boolean ENABLED=Boolean.getBoolean("huntersgates.arsenalPlayerLifecycleObservation");
    private static final int MAX_BYTES=32*1024, MAX_LINE=512, MAX_TEXT=128, MAX_CONTEXT=48;
    private static final int MAX_CALLS=64, MAX_BOUNDARIES=80000, MAX_CAST_ENTRIES=128, MAX_FRAMES=16;
    private static final Object LOCK=new Object();
    private static final ThreadLocal<Call> DEATH=new ThreadLocal<>(), REMOVAL=new ThreadLocal<>();
    /** Nested calls carry no actor/source references and cannot borrow the outer capture. */
    private static final Object MASKED=new Object();
    private static volatile Scope active;
    private static long armErrors, overlappingArms;

    private ArsenalPlayerLifecycleObservation() {}

    private static final class Scope {
        GameTestHelper helper;
        GameTestInfo test;
        ServerPlayer actor;
        ServerLevel level;
        Thread owner;
        boolean closed, counterOverflow;
        long sequence, errors, wrongThread, wrongWorld;
        long boundaries, boundaryOmitted, castEntries, castEntriesOmitted;
        long deathEntries, deathCaptured, deathOmitted, deathNormal, deathAbrupt, deathNested;
        long removalEntries, removalCaptured, removalOmitted, removalNormal, removalAbrupt, removalNested;
        long tickEntry, tickReturn, doTickEntry, doTickReturn;
        int outcomes;
        String phase="armed", ability="none";
        Map<String,Object> identity, initial, firstUnwell, latestCast, terminal;
        Map<String,Object> firstDeath, firstUncanceled, firstDeadReturn, firstAbruptDeath, latestDeath;
        Map<String,Object> firstRemoval, latestRemoval;
        List<String> deathStack=List.of(), removalStack=List.of();
        boolean deathStackAttempted, deathStackAvailable, deathStackMore;
        boolean removalStackAttempted, removalStackAvailable, removalStackMore;
        int deathStackTruncated, removalStackTruncated;
        Scope(GameTestHelper h,ServerPlayer p){
            helper=h;test=h.testInfo;actor=p;level=h.getLevel();owner=Thread.currentThread();
        }
    }

    private static final class Call {
        Scope scope;
        DamageSource source;
        Map<String,Object> row;
        Entity.RemovalReason prior;
        List<String> stack;
        boolean stackMore, stackAvailable, nestingOverflow;
        int stackTruncated, nested;
        Call(Scope s){scope=s;}
    }

    public static Object arm(GameTestHelper helper,ServerPlayer actor){
        if(!ENABLED)return null;
        Scope s=null;
        try{
            synchronized(LOCK){
                if(active!=null){if(overlappingArms<Long.MAX_VALUE)overlappingArms++;return null;}
                if(helper==null||actor==null||actor.level()!=helper.getLevel())return null;
                s=new Scope(helper,actor);
                var identity=new LinkedHashMap<String,Object>();
                identity.put("uuid",actor.getUUID().toString());identity.put("entity_id",actor.getId());
                identity.put("class",text(actor.getClass().getName()));
                identity.put("dimension",text(s.level.dimension().location().toString()));
                s.identity=identity;
                active=s;
                s.initial=snapshot(s);
                if(unwell(s.initial))s.firstUnwell=s.initial;
                return s;
            }
        }catch(Throwable unavailable){
            synchronized(LOCK){
                if(armErrors<Long.MAX_VALUE)armErrors++;
                if(active==s)active=null;
                if(s!=null)release(s);
            }
            return null;
        }
    }

    /** Only the original fixture callback supplies phase/outcome context. */
    public static void boundary(Object token,String phase,String ability,int outcomes){
        if(!ENABLED||!(token instanceof Scope s))return;
        try{
            synchronized(LOCK){
                if(!valid(s))return;
                s.phase=context(phase);if(ability!=null)s.ability=context(ability);s.outcomes=outcomes;
                s.boundaries=increment(s,s.boundaries);
                if("tick_entry".equals(phase))s.tickEntry=increment(s,s.tickEntry);
                if("tick_return_doTick_entry".equals(phase)){
                    s.tickReturn=increment(s,s.tickReturn);s.doTickEntry=increment(s,s.doTickEntry);
                }
                if("doTick_return".equals(phase))s.doTickReturn=increment(s,s.doTickReturn);
                if(s.boundaries>MAX_BOUNDARIES){s.boundaryOmitted=increment(s,s.boundaryOmitted);return;}
                if(s.firstUnwell==null&&(!s.actor.isAlive()||s.actor.isRemoved())){
                    s.firstUnwell=snapshot(s);
                }
                if("cast_entry".equals(phase)){
                    s.castEntries=increment(s,s.castEntries);
                    if(s.castEntries<=MAX_CAST_ENTRIES)s.latestCast=snapshot(s);
                    else s.castEntriesOmitted=increment(s,s.castEntriesOmitted);
                }
            }
        }catch(Throwable unavailable){error(s);}
    }

    public static Object beginDeath(ServerPlayer receiver,DamageSource source){
        if(!ENABLED)return null;
        Call call=null;
        try{
            Call outer=DEATH.get();
            if(outer!=null){mask(outer,true);return MASKED;}
            synchronized(LOCK){
                Scope s=active;if(!matches(s,receiver))return null;
                s.deathEntries=increment(s,s.deathEntries);
                if(s.deathEntries>MAX_CALLS){s.deathOmitted=increment(s,s.deathOmitted);return null;}
                call=new Call(s);call.source=source;DEATH.set(call);
                s.deathCaptured=increment(s,s.deathCaptured);
                var row=baseRow(s,"server_player_die",s.deathEntries);
                row.put("before",snapshot(s));row.put("source",sourceFacts(s,source));
                row.put("normal_return",null);row.put("completion","entered");
                row.put("after",null);row.put("event_call_entries",0L);
                row.put("event_normal_returns",0L);row.put("event_abrupt",0L);
                row.put("event_canceled_returns",0L);row.put("event_uncanceled_returns",0L);
                row.put("first_event_canceled_return",null);row.put("last_event_canceled_return",null);
                row.put("source_reference_bound",true);
                call.row=row;
                if(s.firstDeath==null)s.firstDeath=row;
                s.latestDeath=row;
                if(!s.deathStackAttempted){
                    s.deathStackAttempted=true;captureStack(call);
                    s.deathStack=call.stack==null?List.of():call.stack;
                    s.deathStackAvailable=call.stackAvailable;s.deathStackMore=call.stackMore;
                    s.deathStackTruncated=call.stackTruncated;call.stack=null;
                }
                return call;
            }
        }catch(Throwable unavailable){
            if(call!=null){error(call.scope);clear(call,DEATH);}
            else error(active);
            return null;
        }
    }

    public static Object beginDeathEvent(net.minecraft.world.entity.LivingEntity receiver,DamageSource source){
        if(!ENABLED)return null;
        try{
            Call call=DEATH.get();
            if(call==null||call.nested!=0||call.nestingOverflow||call.source!=source)return null;
            synchronized(LOCK){
                Scope s=call.scope;
                if(!matches(s,receiver)||call.row==null)return null;
                plus(s,call.row,"event_call_entries");
                return call;
            }
        }catch(Throwable unavailable){error(active);return null;}
    }

    public static void endDeathEvent(Object token,boolean returned,boolean canceled){
        if(!(token instanceof Call call))return;
        try{
            synchronized(LOCK){
                Scope s=call.scope;
                if(DEATH.get()!=call||call.nested!=0||call.nestingOverflow||!valid(s)||call.row==null)return;
                if(returned){
                    plus(s,call.row,"event_normal_returns");
                    plus(s,call.row,canceled?"event_canceled_returns":"event_uncanceled_returns");
                    if(call.row.get("first_event_canceled_return")==null)
                        call.row.put("first_event_canceled_return",canceled);
                    call.row.put("last_event_canceled_return",canceled);
                    if(!canceled&&s.firstUncanceled==null)s.firstUncanceled=call.row;
                }else plus(s,call.row,"event_abrupt");
            }
        }catch(Throwable unavailable){error(call.scope);}
    }

    public static void endDeath(Object token,boolean returned){
        if(token==MASKED){unmask(DEATH);return;}
        if(!(token instanceof Call call))return;
        try{
            synchronized(LOCK){
                Scope s=call.scope;
                if(DEATH.get()!=call||!valid(s)||call.row==null)return;
                call.row.put("normal_return",returned);
                call.row.put("completion",returned?"normal_return":"abrupt");
                if(returned)s.deathNormal=increment(s,s.deathNormal);
                else{
                    s.deathAbrupt=increment(s,s.deathAbrupt);
                    if(s.firstAbruptDeath==null)s.firstAbruptDeath=call.row;
                }
                Map<String,Object> after=snapshot(s);call.row.put("after",after);
                if(returned&&unwell(after)&&s.firstDeadReturn==null)s.firstDeadReturn=call.row;
            }
        }catch(Throwable unavailable){error(call.scope);}
        finally{clear(call,DEATH);}
    }

    public static Object beginRemoval(Entity receiver,Entity.RemovalReason supplied,Entity.RemovalReason prior){
        if(!ENABLED)return null;
        Call call=null;
        try{
            Call outer=REMOVAL.get();
            if(outer!=null){mask(outer,false);return MASKED;}
            synchronized(LOCK){
                Scope s=active;if(!matches(s,receiver))return null;
                s.removalEntries=increment(s,s.removalEntries);
                if(s.removalEntries>MAX_CALLS){s.removalOmitted=increment(s,s.removalOmitted);return null;}
                call=new Call(s);call.prior=prior;REMOVAL.set(call);
                s.removalCaptured=increment(s,s.removalCaptured);
                var row=baseRow(s,"entity_set_removed",s.removalEntries);
                row.put("supplied_reason",reason(supplied));row.put("prior_stored_reason",reason(prior));
                row.put("actual_stored_reason",null);row.put("null_to_nonnull",null);
                row.put("normal_return",null);row.put("completion","entered");
                row.put("before",snapshot(s));row.put("after",null);
                Call death=DEATH.get();
                row.put("within_death_sequence",death!=null&&death.scope==s&&death.nested==0
                        &&!death.nestingOverflow&&death.row!=null?death.row.get("sequence"):null);
                call.row=row;s.latestRemoval=row;
                if(prior==null&&s.firstRemoval==null&&!s.removalStackAttempted)captureStack(call);
                return call;
            }
        }catch(Throwable unavailable){
            if(call!=null){error(call.scope);clear(call,REMOVAL);}
            else error(active);
            return null;
        }
    }

    public static void endRemoval(Object token,Entity.RemovalReason actual,boolean returned){
        if(token==MASKED){unmask(REMOVAL);return;}
        if(!(token instanceof Call call))return;
        try{
            synchronized(LOCK){
                Scope s=call.scope;
                if(REMOVAL.get()!=call||!valid(s)||call.row==null)return;
                call.row.put("actual_stored_reason",reason(actual));
                boolean transition=call.prior==null&&actual!=null;
                call.row.put("null_to_nonnull",transition);call.row.put("normal_return",returned);
                call.row.put("completion",returned?"normal_return":"abrupt");
                if(returned)s.removalNormal=increment(s,s.removalNormal);
                else s.removalAbrupt=increment(s,s.removalAbrupt);
                if(transition&&s.firstRemoval==null){
                    s.firstRemoval=call.row;s.removalStackAttempted=true;
                    s.removalStack=call.stack==null?List.of():call.stack;
                    s.removalStackAvailable=call.stackAvailable;s.removalStackMore=call.stackMore;
                    s.removalStackTruncated=call.stackTruncated;
                }
                call.row.put("after",snapshot(s));
            }
        }catch(Throwable unavailable){error(call.scope);}
        finally{clear(call,REMOVAL);}
    }

    public static void close(Object token,String reason){
        if(!(token instanceof Scope s))return;
        finish(s,reason);
    }

    /** Exact original test identity; no new test listener, callback, tick or cleanup action. */
    public static void testFinished(GameTestInfo test){
        if(!ENABLED)return;
        Scope s=active;
        if(s!=null&&s.test==test)finish(s,"original_test_finish");
    }

    private static void finish(Scope s,String why){
        Map<String,Object> output=null;
        try{
            synchronized(LOCK){
                if(active!=s||s.closed)return;
                if(s.owner!=Thread.currentThread()){s.wrongThread=increment(s,s.wrongThread);return;}
                s.closed=true;active=null;
                try{s.terminal=snapshot(s);}catch(Throwable unavailable){s.errors=increment(s,s.errors);}
                markActive(DEATH.get(),s);markActive(REMOVAL.get(),s);
                output=report(s,context(why));
            }
            if(output!=null)emit(output);
        }catch(Throwable unavailable){
            try{LogUtils.getLogger().warn("HG_ARSENAL_PLAYER_LIFECYCLE_UNAVAILABLE {}",text(unavailable.getClass().getName()));}
            catch(Throwable ignored){}
        }finally{
            synchronized(LOCK){
                if(s.closed){
                    Call death=DEATH.get();if(death!=null&&death.scope==s)clear(death,DEATH);
                    Call removal=REMOVAL.get();if(removal!=null&&removal.scope==s)clear(removal,REMOVAL);
                    release(s);
                }
            }
        }
    }

    private static void markActive(Call call,Scope s){
        if(call!=null&&call.scope==s&&call.row!=null&&"entered".equals(call.row.get("completion")))
            call.row.put("completion","active_at_scope_close");
    }

    private static Map<String,Object> report(Scope s,String why){
        var row=new LinkedHashMap<String,Object>();
        row.put("schema",1);row.put("kind","arsenal_player_lifecycle_observation_v1");
        row.put("source_commit",text(System.getenv("GITHUB_SHA")));row.put("enabled",true);
        row.put("close_reason",why);row.put("original_body",s.identity);
        row.put("original_test_timeout_ticks",25000);row.put("original_outcome_delay_ticks",110);
        row.put("original_quiet_delay_ticks",590);row.put("setup_ticks_before_arm",61);
        row.put("pre_arm_history","unobserved; an initially dead or removed body has no earlier cause recorded");
        row.put("state_scope","Separate direct body reads at an observation point; not an atomic snapshot or a native death verdict");
        row.put("event_scope","Actual original CommonHooks return: true means event canceled, false permits continuation; neither alone proves death");
        row.put("removal_scope","Original supplied/prior/actual field reasons; a lifecycle reason is not a damage mechanism");
        row.put("cleanup_scope","Capture closes before original Trial cleanup or at original test finish; observer never invokes fixture cleanup");
        row.put("initial",s.initial);row.put("first_callback_observed_unwell",s.firstUnwell);
        row.put("latest_captured_cast_entry",s.latestCast);row.put("terminal_before_cleanup",s.terminal);
        var counts=new LinkedHashMap<String,Object>();
        counts.put("boundaries",s.boundaries);counts.put("boundary_omitted",s.boundaryOmitted);
        counts.put("cast_entries",s.castEntries);counts.put("cast_entries_omitted",s.castEntriesOmitted);
        counts.put("fixture_tick_entry_boundaries",s.tickEntry);counts.put("fixture_tick_return_boundaries",s.tickReturn);
        counts.put("fixture_doTick_entry_boundaries",s.doTickEntry);counts.put("fixture_doTick_return_boundaries",s.doTickReturn);
        counts.put("death_entries",s.deathEntries);counts.put("death_capture_attempts",s.deathCaptured);
        counts.put("death_capture_omitted",s.deathOmitted);counts.put("death_normal_captured",s.deathNormal);
        counts.put("death_abrupt_captured",s.deathAbrupt);counts.put("nested_death_masked",s.deathNested);
        counts.put("removal_entries",s.removalEntries);counts.put("removal_capture_attempts",s.removalCaptured);
        counts.put("removal_capture_omitted",s.removalOmitted);counts.put("removal_normal_captured",s.removalNormal);
        counts.put("removal_abrupt_captured",s.removalAbrupt);counts.put("nested_removal_masked",s.removalNested);
        counts.put("death_completion_unobserved",Math.max(0,s.deathCaptured-s.deathNormal-s.deathAbrupt));
        counts.put("removal_completion_unobserved",Math.max(0,s.removalCaptured-s.removalNormal-s.removalAbrupt));
        counts.put("wrong_thread",s.wrongThread);counts.put("wrong_world",s.wrongWorld);
        counts.put("observer_errors",s.errors);counts.put("counter_overflow",s.counterOverflow);
        counts.put("process_arm_errors",armErrors);counts.put("process_overlapping_arms",overlappingArms);
        row.put("counts",counts);
        var deaths=new ArrayList<Map<String,Object>>();
        addUnique(deaths,s.firstDeath);addUnique(deaths,s.firstUncanceled);addUnique(deaths,s.firstDeadReturn);
        addUnique(deaths,s.firstAbruptDeath);addUnique(deaths,s.latestDeath);
        var removals=new ArrayList<Map<String,Object>>();addUnique(removals,s.firstRemoval);addUnique(removals,s.latestRemoval);
        row.put("death_records",deaths);row.put("removal_records",removals);
        row.put("death_retained",deaths.size());row.put("death_details_not_retained",Math.max(0,s.deathCaptured-deaths.size()));
        row.put("removal_retained",removals.size());row.put("removal_details_not_retained",Math.max(0,s.removalCaptured-removals.size()));
        row.put("first_death_sequence",sequence(s.firstDeath));row.put("first_uncanceled_event_sequence",sequence(s.firstUncanceled));
        row.put("first_unwell_normal_return_sequence",sequence(s.firstDeadReturn));
        row.put("first_abrupt_death_sequence",sequence(s.firstAbruptDeath));
        row.put("first_actual_removal_sequence",sequence(s.firstRemoval));
        row.put("first_death_stack",s.deathStack);row.put("death_stack_attempted",s.deathStackAttempted);
        row.put("death_stack_available",s.deathStackAvailable);row.put("death_stack_more",s.deathStackMore);
        row.put("death_stack_truncated_frames",s.deathStackTruncated);
        row.put("first_actual_removal_stack",s.removalStack);row.put("removal_stack_attempted",s.removalStackAttempted);
        row.put("removal_stack_available",s.removalStackAvailable);row.put("removal_stack_more",s.removalStackMore);
        row.put("removal_stack_truncated_frames",s.removalStackTruncated);
        row.put("limits",Map.of("utf8_bytes",MAX_BYTES,"line_chars",MAX_LINE,"call_capture_per_kind",MAX_CALLS,
                "boundary_reads",MAX_BOUNDARIES,"cast_entries",MAX_CAST_ENTRIES,"stack_frames",MAX_FRAMES,"text_chars",MAX_TEXT,"context_chars",MAX_CONTEXT));
        row.put("capture_scope","Latest means latest captured within each fixed call/read cap; normal/abrupt counts cover completed observations only");
        row.put("not_observed_scope","Null/empty records are not proof of absence when pre-arm, masked, incomplete, omitted or unavailable");
        return row;
    }

    private static Map<String,Object> baseRow(Scope s,String kind,long ordinal){
        var row=new LinkedHashMap<String,Object>();s.sequence=increment(s,s.sequence);
        row.put("sequence",s.sequence);row.put("kind",kind);row.put("kind_entry",ordinal);
        row.put("phase",s.phase);row.put("last_cast_context",s.ability);row.put("completed_outcomes",s.outcomes);
        return row;
    }

    private static Map<String,Object> snapshot(Scope s){
        var row=new LinkedHashMap<String,Object>();
        row.put("phase",s.phase);row.put("last_cast_context",s.ability);row.put("completed_outcomes",s.outcomes);
        row.put("game_test_tick",s.helper.getTick());row.put("game_time",s.level.getGameTime());
        row.put("server_tick",s.level.getServer().getTickCount());row.put("nano",Long.toString(System.nanoTime()));
        ServerPlayer p=s.actor;row.put("body_tick",p.tickCount);row.put("health",number(p.getHealth()));
        row.put("alive",p.isAlive());row.put("removed",p.isRemoved());row.put("removal_reason",reason(p.getRemovalReason()));
        row.put("same_level_reference",p.level()==s.level);
        var point=p.position();row.put("position",List.of(number(point.x),number(point.y),number(point.z)));
        return row;
    }

    private static Map<String,Object> sourceFacts(Scope s,DamageSource source){
        if(source==null)return null;
        var row=new LinkedHashMap<String,Object>();
        row.put("class",text(source.getClass().getName()));row.put("message_id",text(source.getMsgId()));
        row.put("direct",causeEntity(s,source.getDirectEntity()));row.put("causing",causeEntity(s,source.getEntity()));
        return row;
    }
    private static Map<String,Object> causeEntity(Scope s,Entity entity){
        if(entity==null)return null;
        var row=new LinkedHashMap<String,Object>();
        row.put("same_original_body",entity==s.actor);row.put("class",text(entity.getClass().getName()));
        row.put("uuid",entity.getUUID().toString());row.put("entity_id",entity.getId());
        return row;
    }
    private static boolean unwell(Map<String,Object> row){
        return row!=null&&(Boolean.FALSE.equals(row.get("alive"))||Boolean.TRUE.equals(row.get("removed")));
    }
    private static Object sequence(Map<String,Object> row){return row==null?null:row.get("sequence");}
    private static void addUnique(List<Map<String,Object>> rows,Map<String,Object> row){
        if(row==null)return;for(var previous:rows)if(previous==row)return;rows.add(row);
    }
    private static boolean valid(Scope s){
        if(s==null||s.closed||active!=s)return false;
        if(s.owner!=Thread.currentThread()){s.wrongThread=increment(s,s.wrongThread);return false;}
        if(s.actor==null||s.actor.level()!=s.level){s.wrongWorld=increment(s,s.wrongWorld);return false;}
        return true;
    }
    private static boolean matches(Scope s,Entity entity){return s!=null&&s.actor==entity&&valid(s);}
    private static long increment(Scope s,long value){
        if(value==Long.MAX_VALUE){s.counterOverflow=true;return value;}return value+1;
    }
    private static void plus(Scope s,Map<String,Object> row,String key){
        row.put(key,increment(s,((Number)row.get(key)).longValue()));
    }
    private static void error(Scope s){
        try{synchronized(LOCK){if(s!=null&&!s.closed)s.errors=increment(s,s.errors);}}
        catch(Throwable ignored){}
    }
    private static void mask(Call call,boolean death){
        try{synchronized(LOCK){
            if(call.nested==Integer.MAX_VALUE)call.nestingOverflow=true;else call.nested++;
            Scope s=call.scope;if(s!=null&&!s.closed){
                if(death)s.deathNested=increment(s,s.deathNested);else s.removalNested=increment(s,s.removalNested);
            }
        }}catch(Throwable ignored){}
    }
    private static void unmask(ThreadLocal<Call> local){
        try{Call call=local.get();if(call!=null&&!call.nestingOverflow&&call.nested>0)call.nested--;}
        catch(Throwable ignored){}
    }
    private static void clear(Call call,ThreadLocal<Call> local){
        try{if(local.get()==call)local.remove();}catch(Throwable ignored){}
        try{call.scope=null;call.source=null;call.row=null;call.prior=null;call.stack=null;}catch(Throwable ignored){}
    }
    private static void release(Scope s){
        s.helper=null;s.test=null;s.actor=null;s.level=null;s.owner=null;
        s.identity=null;s.initial=null;s.firstUnwell=null;s.latestCast=null;s.terminal=null;
        s.firstDeath=null;s.firstUncanceled=null;s.firstDeadReturn=null;s.firstAbruptDeath=null;s.latestDeath=null;
        s.firstRemoval=null;s.latestRemoval=null;s.deathStack=List.of();s.removalStack=List.of();
    }
    private static void captureStack(Call call){
        try{
            var frames=StackWalker.getInstance().walk(stream->stream.skip(1).limit(MAX_FRAMES+1)
                    .map(frame->frame.getClassName()+"."+frame.getMethodName()+":"+frame.getLineNumber()).toList());
            call.stackMore=frames.size()>MAX_FRAMES;var kept=new ArrayList<String>();
            for(int i=0;i<Math.min(MAX_FRAMES,frames.size());i++){
                String frame=frames.get(i);if(frame.length()>MAX_TEXT)call.stackTruncated++;kept.add(text(frame));
            }
            call.stack=List.copyOf(kept);call.stackAvailable=true;
        }catch(Throwable unavailable){error(call.scope);call.stack=List.of();}
    }
    private static String context(String value){String s=String.valueOf(value);return s.length()<=MAX_CONTEXT?s:s.substring(0,MAX_CONTEXT);}
    private static String reason(Entity.RemovalReason reason){return reason==null?null:reason.name();}
    private static Object number(double n){return Double.isFinite(n)?n:Double.toString(n);}
    private static String text(Object value){String s=String.valueOf(value);return s.length()<=MAX_TEXT?s:s.substring(0,MAX_TEXT);}

    private static void emit(Map<String,Object> row){
        try{
            String json=new GsonBuilder().setPrettyPrinting().serializeNulls().create().toJson(row)+"\n";
            byte[] bytes=json.getBytes(StandardCharsets.UTF_8);boolean tooLong=false;
            for(String line:json.split("\n",-1))if(line.length()>MAX_LINE){tooLong=true;break;}
            if(bytes.length>MAX_BYTES||tooLong){
                var fallback=new LinkedHashMap<String,Object>();
                fallback.put("schema",1);fallback.put("kind","arsenal_player_lifecycle_observation_v1");
                fallback.put("status","unavailable_serialization_bound");fallback.put("actual_utf8_bytes",bytes.length);
                fallback.put("max_utf8_bytes",MAX_BYTES);fallback.put("line_bound_exceeded",tooLong);
                fallback.put("scope","Complete lifecycle history unavailable; no death/removal absence or acceptance claim");
                json=new GsonBuilder().setPrettyPrinting().serializeNulls().create().toJson(fallback)+"\n";
                bytes=json.getBytes(StandardCharsets.UTF_8);
            }
            if(bytes.length>MAX_BYTES)return;
            for(String line:json.split("\n",-1))if(line.length()>MAX_LINE)return;
            try{
                Path cwd=Path.of("").toAbsolutePath().normalize();
                String profile=switch(cwd.getFileName().toString()){
                    case "gametest-world"->"full";case "gametest-without-society"->"without-society";default->null;};
                if(profile!=null){
                    Path output=cwd.getParent().resolve("modern-native-evidence");Files.createDirectories(output);
                    Files.write(output.resolve(profile+"-arsenal-player-lifecycle-observation.json"),bytes);
                }else LogUtils.getLogger().warn("HG_ARSENAL_PLAYER_LIFECYCLE_FILE_UNAVAILABLE unexpected_working_directory");
            }catch(Throwable unavailable){
                try{LogUtils.getLogger().warn("HG_ARSENAL_PLAYER_LIFECYCLE_FILE_UNAVAILABLE {}",text(unavailable.getClass().getName()));}catch(Throwable ignored){}
            }
            LogUtils.getLogger().info("HG_ARSENAL_PLAYER_LIFECYCLE_BEGIN");
            for(String line:json.split("\n"))LogUtils.getLogger().info("{}",line);
            LogUtils.getLogger().info("HG_ARSENAL_PLAYER_LIFECYCLE_END");
        }catch(Throwable unavailable){
            try{LogUtils.getLogger().warn("HG_ARSENAL_PLAYER_LIFECYCLE_UNAVAILABLE {}",text(unavailable.getClass().getName()));}catch(Throwable ignored){}
        }
    }
}
