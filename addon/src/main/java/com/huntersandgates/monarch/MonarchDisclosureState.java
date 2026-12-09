package com.huntersandgates.monarch;

import com.huntersandgates.policy.PowerHolder;
import java.util.*;

/** Disclosure is knowledge, never an Authority grant or a replacement for native identity. */
public record MonarchDisclosureState(Map<Identity, Entry> entries) {
    public static final int MAX_IDENTITIES=100_000, MAX_WITNESSES=512;
    public record Identity(PowerHolder holder,String monarch) {
        public Identity {
            Objects.requireNonNull(holder);
            if(MonarchRoster.byId(monarch).isEmpty())throw new IllegalArgumentException("Unknown Monarch identity");
        }
    }
    public record Entry(boolean revealed,boolean manual,Set<PowerHolder> witnesses) {
        public Entry {
            witnesses=Set.copyOf(witnesses);
            if(witnesses.size()>MAX_WITNESSES)throw new IllegalArgumentException("Too many identity witnesses");
        }
    }
    public MonarchDisclosureState {
        entries=Map.copyOf(entries);
        if(entries.size()>MAX_IDENTITIES)throw new IllegalArgumentException("Too many disclosure records");
    }
    public static MonarchDisclosureState empty(){return new MonarchDisclosureState(Map.of());}
    public Entry entry(Identity identity){return entries.getOrDefault(identity,new Entry(false,false,Set.of()));}
    public boolean knows(Identity identity,PowerHolder observer){
        return observer!=null&&(identity.holder().equals(observer)||entry(identity).witnesses().contains(observer));
    }
    public MonarchDisclosureState choose(Identity identity,boolean revealed,boolean manual){
        var prior=entry(identity);
        if(prior.revealed()==revealed&&prior.manual()==manual)return this;
        var next=new HashMap<>(entries);next.put(identity,new Entry(revealed,manual,prior.witnesses()));
        return new MonarchDisclosureState(next);
    }
    public MonarchDisclosureState witness(Identity identity,PowerHolder observer){
        Objects.requireNonNull(observer);
        var prior=entry(identity);
        if(!prior.revealed()||knows(identity,observer)||prior.witnesses().size()>=MAX_WITNESSES)return this;
        var witnesses=new HashSet<>(prior.witnesses());witnesses.add(observer);
        var next=new HashMap<>(entries);next.put(identity,new Entry(prior.revealed(),prior.manual(),witnesses));
        return new MonarchDisclosureState(next);
    }
}
