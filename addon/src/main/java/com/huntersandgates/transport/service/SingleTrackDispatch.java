package com.huntersandgates.transport.service;

import java.util.*;

/** Admission for generated tracks without passing loops. Native observations,
 * rather than a second travel clock, decide when a component is unoccupied. */
public final class SingleTrackDispatch {
    public static final String POLICY = "native_single_track_train_ferry_departure_v1";
    public static final int MAX_SECTIONS = 131_072, MAX_OBSERVED_TRAINS = 4096;
    public record Node(long x,long y,long z) implements Comparable<Node> {
        public int compareTo(Node other){int n=Long.compare(x,other.x);if(n==0)n=Long.compare(y,other.y);return n==0?Long.compare(z,other.z):n;}
    }
    public record Section(String id,Node first,Node second) {}
    public record Train(long id,long siding,boolean onRoute,boolean ready) {}
    private static final class Turn { Long previousSiding,claimedVehicle;long claimedAt=Long.MIN_VALUE; }
    private final Map<String,Integer> components;
    private final Map<Integer,Turn> turns=new HashMap<>();

    public SingleTrackDispatch(List<Section> sections){
        if(sections.size()>MAX_SECTIONS)throw new IllegalArgumentException("Single-track section bound exceeded");
        Map<Node,Node> parent=new HashMap<>();Set<String> identities=new HashSet<>();
        for(var section:sections){
            if(section.id()==null||section.id().isBlank()||section.first()==null||section.second()==null
                    ||section.first().equals(section.second())||!identities.add(section.id()))
                throw new IllegalArgumentException("Invalid single-track section");
            parent.putIfAbsent(section.first(),section.first());parent.putIfAbsent(section.second(),section.second());
            Node a=root(parent,section.first()),b=root(parent,section.second());
            if(a.compareTo(b)<0)parent.put(b,a);else if(!a.equals(b))parent.put(a,b);
        }
        Map<Node,Integer> ids=new TreeMap<>();for(Node node:parent.keySet())ids.putIfAbsent(root(parent,node),0);
        int next=0;for(var entry:ids.entrySet())entry.setValue(next++);
        Map<String,Integer> result=new HashMap<>();for(var section:sections)result.put(section.id(),ids.get(root(parent,section.first())));
        components=Map.copyOf(result);
    }
    private static Node root(Map<Node,Node> parent,Node node){
        Node root=node;while(!parent.get(root).equals(root))root=parent.get(root);
        while(!node.equals(root)){Node next=parent.get(node);parent.put(node,root);node=next;}return root;
    }
    public int component(String section){return components.getOrDefault(section,-1);}

    /** The caller supplies a bounded snapshot of the actual native fleet. */
    public boolean admit(int component,long siding,long vehicle,long nativeMillis,List<Train> trains){
        if(component<0||trains.size()>MAX_OBSERVED_TRAINS)return false;
        Turn turn=turns.computeIfAbsent(component,ignored->new Turn());
        if(turn.claimedAt==nativeMillis&&turn.claimedVehicle!=null&&turn.claimedVehicle!=vehicle)return false;
        boolean candidate=false;SortedSet<Long> ready=new TreeSet<>();
        for(var train:trains){
            if(train.onRoute())return false;
            if(train.ready()){ready.add(train.siding());if(train.id()==vehicle&&train.siding()==siding)candidate=true;}
        }
        if(!candidate||ready.isEmpty())return false;
        // This call is an actual native timetable opportunity. Before any
        // successful departure, do not hold an empty component for an idle
        // lower-ID siding whose scheduled departure may be minutes away.
        long next=turn.previousSiding==null?siding:ready.stream().filter(id->id>turn.previousSiding).findFirst().orElse(ready.first());
        if(next!=siding)return false;
        turn.claimedAt=nativeMillis;turn.claimedVehicle=vehicle;return true;
    }
    /** Advance fairness only after the original native startUp actually starts. */
    public void started(int component,long siding,long vehicle,long nativeMillis){
        Turn turn=turns.get(component);
        if(turn!=null&&turn.claimedAt==nativeMillis&&turn.claimedVehicle!=null&&turn.claimedVehicle==vehicle)turn.previousSiding=siding;
    }
}
