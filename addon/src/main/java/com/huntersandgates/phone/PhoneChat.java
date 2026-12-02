package com.huntersandgates.phone;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

/** Private message history; follow-ups reference real native encounters and grant no relationship or contract. */
public final class PhoneChat {
    public static final int MAX_CONTACTS=24,MAX_HISTORY=48,MAX_VISIBLE=24,MAX_NAME=80,MAX_TEXT=240,MAX_PENDING=8;
    static final long DELAY=200,EXPIRY=24_000,GLOBAL_COOLDOWN=200,CONTACT_COOLDOWN=1200,LEASE_TICKS=1200;
    private static final Gson GSON=new Gson();
    public enum Topic{
        GREETING("Say hello"),AVAILABILITY("Ask to meet"),SERVICES("Ask about services"),RECRUITMENT("Ask about recruitment"),FOLLOW_UP("Follow-up from Hunter"),APPOINTMENT("Request meeting"),CANCEL_APPOINTMENT("Cancel meeting");
        private final String label;
        Topic(String label){this.label=label;}
        public String label(){return label;}
        public boolean outgoing(){return this!=FOLLOW_UP;}
    }
    public enum Status{PENDING,ANSWERED,UNAVAILABLE,EXPIRED,SCHEDULED,COMPLETED,CANCELLED}
    public record Contact(String name,String connection){
        public Contact{text(name,MAX_NAME,false);text(connection,MAX_NAME,false);}
    }
    public record Message(String name,Topic topic,Status status,String reply,long sentTick){
        public Message{
            text(name,MAX_NAME,false);Objects.requireNonNull(topic);Objects.requireNonNull(status);
            text(reply,MAX_TEXT,true);
            if(topic==Topic.CANCEL_APPOINTMENT||sentTick<0||status==Status.PENDING&&!reply.isEmpty()||status!=Status.PENDING&&reply.isBlank()
                    ||(status==Status.SCHEDULED||status==Status.COMPLETED||status==Status.CANCELLED)&&topic!=Topic.APPOINTMENT)
                throw new IllegalArgumentException("Invalid message projection");
        }
    }
    public record View(boolean available,List<Contact> contacts,List<Message> messages,UUID token,String notice){
        public View{
            contacts=List.copyOf(contacts);messages=List.copyOf(messages);text(notice,MAX_TEXT,false);
            if(contacts.size()>MAX_CONTACTS||messages.size()>MAX_VISIBLE
                    ||!available&&(!contacts.isEmpty()||!messages.isEmpty()||token!=null)||token!=null&&contacts.isEmpty())
                throw new IllegalArgumentException("Invalid chat view");
        }
    }
    static final long MEETING_WINDOW=6000;
    record Appointment(long accepted,long deadline,long conversationCycle){
        Appointment{
            if(accepted<0||deadline<accepted||deadline-accepted!=MEETING_WINDOW||conversationCycle<0)
                throw new IllegalArgumentException("Invalid meeting window");
        }
    }
    record Entry(UUID id,UUID peer,Topic topic,long sent,Status status,String reply,Appointment appointment){
        Entry(UUID id,UUID peer,Topic topic,long sent,Status status,String reply){
            this(id,peer,topic,sent,status,reply,null);
        }
        boolean active(){return status==Status.PENDING||status==Status.SCHEDULED;}
        Entry{
            Objects.requireNonNull(id);Objects.requireNonNull(peer);Objects.requireNonNull(topic);Objects.requireNonNull(status);
            text(reply,MAX_TEXT,true);
            if(topic==Topic.CANCEL_APPOINTMENT||sent<0||topic==Topic.FOLLOW_UP&&status!=Status.ANSWERED||status==Status.PENDING&&!reply.isEmpty()||status!=Status.PENDING&&reply.isBlank()
                    ||(status==Status.SCHEDULED)!=(appointment!=null)
                    ||(status==Status.SCHEDULED||status==Status.COMPLETED||status==Status.CANCELLED)&&topic!=Topic.APPOINTMENT
                    ||appointment!=null&&appointment.accepted()<sent)
                throw new IllegalArgumentException("Invalid stored message");
        }
    }
    static final int MAX_FOLLOWUPS=64;
    record State(int schema,UUID owner,List<Entry> entries,Map<UUID,Long> followups,long lastIncomingCycle){
        // Older schema-1 player histories have no incoming checkpoint. Preserve
        // the original history and treat the missing fields as an empty ledger.
        State(int schema,UUID owner,List<Entry> entries){this(schema,owner,entries,Map.of(),0);}
        State{
            Objects.requireNonNull(owner);entries=List.copyOf(entries);
            followups=followups==null?Map.of():Map.copyOf(followups);
            if(lastIncomingCycle<0||followups.size()>MAX_FOLLOWUPS
                    ||followups.containsKey(owner)||followups.values().stream().anyMatch(v->v<0||v>=lastIncomingCycle))
                throw new IllegalArgumentException("Invalid incoming checkpoint");
            if(schema!=1||entries.size()>MAX_HISTORY||entries.stream().map(Entry::id).distinct().count()!=entries.size()
                    ||entries.stream().anyMatch(e->e.peer().equals(owner))
                    ||entries.stream().filter(Entry::active).count()>MAX_PENDING
                    ||entries.stream().filter(Entry::active).map(Entry::peer).distinct().count()
                    !=entries.stream().filter(Entry::active).count())
                throw new IllegalArgumentException("Invalid message history");
        }
    }
    record Answer(Status status,String reply,Appointment appointment){
        Answer(Status status,String reply){this(status,reply,null);}
        Answer{
            Objects.requireNonNull(status);text(reply,MAX_TEXT,false);
            if(status==Status.PENDING||(status==Status.SCHEDULED)!=(appointment!=null))
                throw new IllegalArgumentException("Invalid message answer");
        }
    }
    static Answer meetingAccepted(long now,long priorConversation){
        if(now<0||now>Long.MAX_VALUE-MEETING_WINDOW||priorConversation<0)
            throw new IllegalArgumentException("Invalid meeting time");
        return new Answer(Status.SCHEDULED,"Meet in person within five active game minutes. Native duties retain priority.",
                new Appointment(now,now+MEETING_WINDOW,priorConversation));
    }
    /** Only a successful native in-person conversation may complete a meeting. */
    static Optional<State> completeAppointment(State state,UUID peer,long now,long conversationCycle){
        if(peer==null||now<0||conversationCycle<0)return Optional.empty();
        var next=new ArrayList<Entry>(state.entries().size());boolean changed=false;
        for(var e:state.entries()){
            var a=e.appointment();
            if(e.peer().equals(peer)&&a!=null&&now>=a.accepted()&&now<a.deadline()
                    &&conversationCycle>a.conversationCycle()){
                next.add(new Entry(e.id(),e.peer(),e.topic(),e.sent(),Status.COMPLETED,"Completed through an actual in-person conversation."));
                changed=true;
            }else next.add(e);
        }
        return changed?Optional.of(new State(1,state.owner(),next,state.followups(),state.lastIncomingCycle())):Optional.empty();
    }
    /** Cancellation affects only the requesting player's actual active meeting. */
    static Optional<State> cancelAppointment(State state,UUID peer){
        if(peer==null)return Optional.empty();
        var next=new ArrayList<Entry>(state.entries().size());boolean changed=false;
        for(var e:state.entries()){
            if(e.peer().equals(peer)&&e.topic()==Topic.APPOINTMENT&&e.active()){
                next.add(new Entry(e.id(),e.peer(),e.topic(),e.sent(),Status.CANCELLED,"Meeting cancelled by you."));
                changed=true;
            }else next.add(e);
        }
        return changed?Optional.of(new State(1,state.owner(),next,state.followups(),state.lastIncomingCycle())):Optional.empty();
    }
    record Update(State state,int answered){}
    private PhoneChat(){}
    private static void text(String value,int max,boolean empty){
        if(value==null||value.length()>max||!empty&&value.isBlank())throw new IllegalArgumentException("Invalid message text");
    }
    public static View unavailable(String notice){return new View(false,List.of(),List.of(),null,PhoneInbox.clean(notice,MAX_TEXT));}
    static State empty(UUID owner){return new State(1,owner,List.of());}
    static Optional<State> read(UUID owner,String encoded){
        if(encoded==null||encoded.isEmpty())return Optional.of(empty(owner));
        if(encoded.length()>64_000)return Optional.empty();
        try{var state=GSON.fromJson(encoded,State.class);return state!=null&&owner.equals(state.owner())?Optional.of(state):Optional.empty();}
        catch(RuntimeException invalid){return Optional.empty();}
    }
    static String encode(State state){
        String value=GSON.toJson(state);
        if(value.length()>64_000)throw new IllegalArgumentException("Message history too large");
        return value;
    }
    static Optional<State> send(State state,UUID peer,Topic topic,long now,UUID id){
        if(now<0||peer==null||topic==null||!topic.outgoing()||topic==Topic.CANCEL_APPOINTMENT||state.owner().equals(peer)||id==null
                ||state.entries().stream().anyMatch(e->e.id().equals(id))
                ||state.entries().stream().filter(Entry::active).count()>=MAX_PENDING)return Optional.empty();
        for(var e:state.entries()){
            if(!e.topic().outgoing())continue;
            if(now<e.sent()||now-e.sent()<GLOBAL_COOLDOWN
                    ||peer.equals(e.peer())&&(e.active()||now-e.sent()<CONTACT_COOLDOWN))return Optional.empty();
        }
        var next=new ArrayList<>(state.entries());
        if(next.size()==MAX_HISTORY){
            var oldest=next.stream().filter(e->!e.active())
                    .min(Comparator.comparingLong(Entry::sent).thenComparing(Entry::id)).orElse(null);
            if(oldest==null)return Optional.empty();next.remove(oldest);
        }
        next.add(new Entry(id,peer,topic,now,Status.PENDING,""));
        return Optional.of(new State(1,state.owner(),next,state.followups(),state.lastIncomingCycle()));
    }
    /** At most one social follow-up per society day, tied to a fresh
     * native conversation checkpoint. The checkpoint survives history pruning. */
    static Optional<State> incoming(State state,UUID peer,long conversationCycle,long currentCycle,long now,UUID id){
        if(peer==null||peer.equals(state.owner())||id==null||now<0||conversationCycle<0
                ||currentCycle<=conversationCycle||currentCycle-conversationCycle>3
                ||currentCycle<=state.lastIncomingCycle()||state.entries().stream().anyMatch(e->e.id().equals(id))
                ||conversationCycle<=state.followups().getOrDefault(peer,-1L)
                ||!state.followups().containsKey(peer)&&state.followups().size()>=MAX_FOLLOWUPS)return Optional.empty();
        // A queued reply from the same Hunter is already a more relevant interaction.
        if(state.entries().stream().anyMatch(e->peer.equals(e.peer())&&(e.active()
                ||now<e.sent()||now-e.sent()<CONTACT_COOLDOWN)))return Optional.empty();
        var next=new ArrayList<>(state.entries());
        if(next.size()==MAX_HISTORY){
            var oldest=next.stream().filter(e->!e.active())
                    .min(Comparator.comparingLong(Entry::sent).thenComparing(Entry::id)).orElse(null);
            if(oldest==null)return Optional.empty();next.remove(oldest);
        }
        next.add(new Entry(id,peer,Topic.FOLLOW_UP,now,Status.ANSWERED,
                "It was good talking with you. If our schedules allow, we can catch up again in person."));
        var checkpoints=new LinkedHashMap<>(state.followups());checkpoints.put(peer,conversationCycle);
        return Optional.of(new State(1,state.owner(),next,checkpoints,currentCycle));
    }
    static Update advance(State state,long now,Function<Entry,Answer> resolver){
        var next=new ArrayList<Entry>();int answered=0;
        for(var e:state.entries()){
            Answer answer;
            if(e.status()==Status.SCHEDULED){
                var a=e.appointment();
                if(now<a.accepted())answer=new Answer(Status.CANCELLED,"Meeting clock changed; arrange another meeting.");
                else if(now>=a.deadline())answer=new Answer(Status.EXPIRED,"The meeting window ended without a confirmed conversation.");
                else answer=resolver.apply(e);
                // Scheduled meetings may end here, but completion is exclusively a native conversation hook.
                if(answer!=null&&answer.status()!=Status.CANCELLED&&answer.status()!=Status.UNAVAILABLE&&answer.status()!=Status.EXPIRED)
                    throw new IllegalArgumentException("Invalid scheduled meeting transition");
            }else{
                if(e.status()!=Status.PENDING||now<e.sent()||now-e.sent()<DELAY){next.add(e);continue;}
                answer=now-e.sent()>=EXPIRY?new Answer(Status.EXPIRED,"No reply before the request expired."):resolver.apply(e);
            }
            if(answer==null){next.add(e);continue;}
            next.add(new Entry(e.id(),e.peer(),e.topic(),e.sent(),answer.status(),answer.reply(),answer.appointment()));answered++;
        }
        return new Update(new State(1,state.owner(),next,state.followups(),state.lastIncomingCycle()),answered);
    }
}
