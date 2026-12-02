package com.huntersandgates.phone;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

/** Private message history; conversation choices do not grant appointments, relationships or native contracts. */
public final class PhoneChat {
    public static final int MAX_CONTACTS=24,MAX_HISTORY=48,MAX_VISIBLE=24,MAX_NAME=80,MAX_TEXT=240,MAX_PENDING=8;
    static final long DELAY=200,EXPIRY=24_000,GLOBAL_COOLDOWN=200,CONTACT_COOLDOWN=1200,LEASE_TICKS=1200;
    private static final Gson GSON=new Gson();
    public enum Topic{
        GREETING("Say hello"),AVAILABILITY("Ask to meet"),SERVICES("Ask about services"),RECRUITMENT("Ask about recruitment");
        private final String label;
        Topic(String label){this.label=label;}
        public String label(){return label;}
    }
    public enum Status{PENDING,ANSWERED,UNAVAILABLE,EXPIRED}
    public record Contact(String name,String connection){
        public Contact{text(name,MAX_NAME,false);text(connection,MAX_NAME,false);}
    }
    public record Message(String name,Topic topic,Status status,String reply,long sentTick){
        public Message{
            text(name,MAX_NAME,false);Objects.requireNonNull(topic);Objects.requireNonNull(status);
            text(reply,MAX_TEXT,true);
            if(sentTick<0||status==Status.PENDING&&!reply.isEmpty()||status!=Status.PENDING&&reply.isBlank())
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
    record Entry(UUID id,UUID peer,Topic topic,long sent,Status status,String reply){
        Entry{
            Objects.requireNonNull(id);Objects.requireNonNull(peer);Objects.requireNonNull(topic);Objects.requireNonNull(status);
            text(reply,MAX_TEXT,true);
            if(sent<0||status==Status.PENDING&&!reply.isEmpty()||status!=Status.PENDING&&reply.isBlank())
                throw new IllegalArgumentException("Invalid stored message");
        }
    }
    record State(int schema,UUID owner,List<Entry> entries){
        State{
            Objects.requireNonNull(owner);entries=List.copyOf(entries);
            if(schema!=1||entries.size()>MAX_HISTORY||entries.stream().map(Entry::id).distinct().count()!=entries.size()
                    ||entries.stream().anyMatch(e->e.peer().equals(owner))
                    ||entries.stream().filter(e->e.status()==Status.PENDING).count()>MAX_PENDING
                    ||entries.stream().filter(e->e.status()==Status.PENDING).map(Entry::peer).distinct().count()
                    !=entries.stream().filter(e->e.status()==Status.PENDING).count())
                throw new IllegalArgumentException("Invalid message history");
        }
    }
    record Answer(Status status,String reply){
        Answer{
            Objects.requireNonNull(status);text(reply,MAX_TEXT,false);
            if(status==Status.PENDING)throw new IllegalArgumentException("Pending is not an answer");
        }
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
        if(now<0||peer==null||topic==null||state.owner().equals(peer)||id==null
                ||state.entries().stream().anyMatch(e->e.id().equals(id))
                ||state.entries().stream().filter(e->e.status()==Status.PENDING).count()>=MAX_PENDING)return Optional.empty();
        for(var e:state.entries()){
            if(now<e.sent()||now-e.sent()<GLOBAL_COOLDOWN
                    ||peer.equals(e.peer())&&(e.status()==Status.PENDING||now-e.sent()<CONTACT_COOLDOWN))return Optional.empty();
        }
        var next=new ArrayList<>(state.entries());
        if(next.size()==MAX_HISTORY){
            var oldest=next.stream().filter(e->e.status()!=Status.PENDING)
                    .min(Comparator.comparingLong(Entry::sent).thenComparing(Entry::id)).orElse(null);
            if(oldest==null)return Optional.empty();next.remove(oldest);
        }
        next.add(new Entry(id,peer,topic,now,Status.PENDING,""));
        return Optional.of(new State(1,state.owner(),next));
    }
    static Update advance(State state,long now,Function<Entry,Answer> resolver){
        var next=new ArrayList<Entry>();int answered=0;
        for(var e:state.entries()){
            if(e.status()!=Status.PENDING||now<e.sent()||now-e.sent()<DELAY){next.add(e);continue;}
            var answer=now-e.sent()>=EXPIRY?new Answer(Status.EXPIRED,"No reply before the request expired."):resolver.apply(e);
            if(answer==null){next.add(e);continue;}
            next.add(new Entry(e.id(),e.peer(),e.topic(),e.sent(),answer.status(),answer.reply()));answered++;
        }
        return new Update(new State(1,state.owner(),next),answered);
    }
}
