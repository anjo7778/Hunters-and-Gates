package com.huntersandgates.transport.service;

import java.util.*;
import java.util.function.Consumer;
import org.mtr.core.data.*;

/** Native dispatch visits intermediate platforms when changing public routes.
 * A geometric junction cannot reverse a train; a platform stop can. */
public final class NativeServiceSequencer {
    private NativeServiceSequencer() {}

    public static List<Long> order(RailInfrastructurePlan plan, RailInfrastructurePlan.Stop depot,
                                   List<RailInfrastructurePlan.Link> services, Map<String, Platform> platforms,
                                   Data data, Consumer<Route> register) {
        String home = home(plan, depot), current = home;
        List<Long> result = new ArrayList<>();
        int sequence = 0;
        for (var service : services) {
            if (!current.equals(service.from())) {
                result.add(connector(plan, depot, current, service.from(), sequence++, platforms, data, register));
            }
            result.add(MtrNativeAdapter.stableId("route/" + service.id()));
            current = service.from(); // Every public service is an A to B and back to A native route.
        }
        if (!current.equals(home)) result.add(connector(plan, depot, current, home, sequence, platforms, data, register));
        if (result.size() > RailInfrastructurePlan.MAX_LINKS * 2 + 1) throw new IllegalArgumentException("Native dispatch exceeds its route bound");
        return List.copyOf(result);
    }

    /** A fleet may only receive public routes in its actual connected passenger component.
     * Rejected rail curves do not imply a hidden connection between country hubs. */
    public static List<RailInfrastructurePlan.Link> reachableServices(RailInfrastructurePlan plan,
            RailInfrastructurePlan.Stop depot,List<RailInfrastructurePlan.Link> candidates){
        if(!depot.depot())throw new IllegalArgumentException("A fleet assignment requires an actual depot");
        var home=homeStop(plan,depot);if(home.isEmpty())return List.of();
        Map<String,SortedSet<String>> graph=passengerGraph(plan,depot.track().getTransportMode());
        Set<String> reached=new HashSet<>();ArrayDeque<String> pending=new ArrayDeque<>();
        reached.add(home.orElseThrow());pending.add(home.orElseThrow());
        while(!pending.isEmpty())for(String next:graph.getOrDefault(pending.remove(),Collections.emptySortedSet()))
            if(reached.add(next))pending.add(next);
        return candidates.stream().filter(link->reached.contains(link.from())&&reached.contains(link.to())).toList();
    }
    private static String home(RailInfrastructurePlan plan,RailInfrastructurePlan.Stop depot){
        return homeStop(plan,depot).orElseThrow(()->new IllegalArgumentException("Rail depot has no native hub connection"));
    }
    private static Optional<String> homeStop(RailInfrastructurePlan plan, RailInfrastructurePlan.Stop depot) {
        if (depot.track().getTransportMode() != TransportMode.TRAIN) {
            return plan.stop(depot.facility().id()).filter(stop->!stop.depot()).map(RailInfrastructurePlan.Stop::id);
        }
        return plan.links().stream().filter(link -> link.from().equals(depot.id()) || link.to().equals(depot.id()))
                .map(link -> link.from().equals(depot.id()) ? link.to() : link.from())
                .filter(id -> plan.stop(id).map(stop -> !stop.depot()).orElse(false))
                .sorted().findFirst();
    }

    private static long connector(RailInfrastructurePlan plan, RailInfrastructurePlan.Stop depot,
                                  String from, String to, int sequence, Map<String, Platform> platforms,
                                  Data data, Consumer<Route> register) {
        List<String> stops = connection(plan, from, to);
        Route route = new Route(MtrNativeAdapter.identity("dispatch/" + depot.id() + "/" + sequence + "/" + from + ">" + to,
                depot.track().getTransportMode()), data);
        route.setName("Fleet repositioning"); route.setHidden(true);
        for (String id : stops) {
            Platform platform = platforms.get(id);
            if (platform == null) throw new IllegalArgumentException("Dispatch platform is missing: " + id);
            route.getRoutePlatforms().add(new RoutePlatformData(platform.getId()));
        }
        register.accept(route);
        return route.getId();
    }

    /** Shortest immutable stop sequence, including every station needed for a native reversal. */
    public static List<String> connection(RailInfrastructurePlan plan, String from, String to) {
        var origin = plan.stop(from).orElseThrow();
        Map<String, SortedSet<String>> graph = passengerGraph(plan,origin.track().getTransportMode());
        Map<String, String> previous = new HashMap<>(); ArrayDeque<String> pending = new ArrayDeque<>();
        previous.put(from, from); pending.add(from);
        while (!pending.isEmpty() && !previous.containsKey(to)) {
            String current = pending.remove();
            for (String next : graph.getOrDefault(current, Collections.emptySortedSet())) {
                if (previous.putIfAbsent(next, current) == null) pending.add(next);
            }
        }
        if (!previous.containsKey(to)) throw new IllegalArgumentException("Native dispatch hubs are disconnected: " + from + " to " + to);
        List<String> result = new ArrayList<>();
        for (String current = to; !current.equals(from); current = previous.get(current)) result.add(current);
        result.add(from); Collections.reverse(result); return List.copyOf(result);
    }
    private static Map<String,SortedSet<String>> passengerGraph(RailInfrastructurePlan plan,TransportMode mode){
        Map<String,SortedSet<String>> graph=new HashMap<>();
        for (var link : plan.links()) {
            var a = plan.stop(link.from()).orElseThrow(); var b = plan.stop(link.to()).orElseThrow();
            if (a.depot() || b.depot() || a.track().getTransportMode() != mode
                    || b.track().getTransportMode() != mode) continue;
            graph.computeIfAbsent(a.id(), ignored -> new TreeSet<>()).add(b.id());
            graph.computeIfAbsent(b.id(), ignored -> new TreeSet<>()).add(a.id());
        }
        return graph;
    }
}
