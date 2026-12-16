package com.huntersandgates.citylife;

import java.util.*;

/** One server generation, one visit per poll, no substitute for an unavailable site. */
final class DistrictStartupPass implements AutoCloseable {
    interface Owner {
        boolean current();
        boolean published();
        boolean visit(String site);
        void bind();
        boolean open(String office);
        void release();
    }

    private final Owner owner;
    private final ArrayDeque<String> sites, offices;
    private boolean bound, closed;

    DistrictStartupPass(Owner owner, Collection<String> sites, Collection<String> offices) {
        this.owner=Objects.requireNonNull(owner);
        this.sites=order(sites);
        this.offices=order(offices);
    }

    private static ArrayDeque<String> order(Collection<String> ids) {
        if (ids.isEmpty() || ids.size()>256 || new HashSet<>(ids).size()!=ids.size())
            throw new IllegalArgumentException("Expected distinct, bounded survey sites and Association offices");
        return new ArrayDeque<>(new TreeSet<>(ids));
    }

    private void requireCurrent() {
        if (closed || !owner.current()) throw new IllegalStateException("Discard stale district installation");
    }

    void poll() {
        if (closed) return;
        try {
            requireCurrent();
            if (!bound) {
                if (!owner.published()) return;
                requireCurrent();
                if (!sites.isEmpty()) {
                    var site=sites.removeFirst();
                    if (!owner.visit(site)) sites.addLast(site);
                    requireCurrent();
                    return;
                }
                owner.bind();
                requireCurrent();
                bound=true;
                return;
            }
            if (!offices.isEmpty()) {
                var office=offices.removeFirst();
                if (!owner.open(office)) offices.addLast(office);
                requireCurrent();
            }
        } catch (RuntimeException rejected) {
            close();
            throw rejected;
        }
    }

    @Override public void close() {
        if (closed) return;
        closed=true;
        sites.clear();
        offices.clear();
        owner.release();
    }
}
