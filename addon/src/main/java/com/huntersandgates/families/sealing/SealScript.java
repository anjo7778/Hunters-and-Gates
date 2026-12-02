package com.huntersandgates.families.sealing;

import java.util.Arrays;

/** Finite authored dependency graph. Repair never replenishes spent expressions. */
public final class SealScript {
    public static final int MAX_NODES = 8;
    private final int[] parents;
    private int active, spent, repairs;

    public SealScript(int[] parents, int repairs) {
        if (parents == null || parents.length < 1 || parents.length > MAX_NODES || repairs < 0 || repairs > 2)
            throw new IllegalArgumentException("Seal graph exceeds authored bounds");
        this.parents = parents.clone();
        for (int i = 0; i < parents.length; i++)
            if (i == 0 ? parents[i] != -1 : parents[i] < 0 || parents[i] >= i)
                throw new IllegalArgumentException("A seal needs an earlier prerequisite and one root");
        this.active = (1 << parents.length) - 1;
        this.repairs = repairs;
    }

    public int size() { return parents.length; }
    public int parent(int node) { check(node); return parents[node]; }
    public int activeMask() { return active; }
    public int spentMask() { return spent; }
    public int repairsRemaining() { return repairs; }
    public boolean active(int node) { check(node); return (active & (1 << node)) != 0; }
    public boolean available(int node) { return active(node) && (spent & (1 << node)) == 0; }
    /** Routers remain prerequisites even when every expression below them is broken. */
    public boolean expression(int node) {
        check(node);
        for (int parent : parents) if (parent == node) return false;
        return true;
    }

    /** Returns only the nodes newly released, including all dependent descendants. */
    public int breakAnchor(int node) {
        check(node);
        int previous = active;
        active &= ~(1 << node);
        for (int i = 1; i < parents.length; i++)
            if ((active & (1 << parents[i])) == 0) active &= ~(1 << i);
        return previous & ~active;
    }

    public boolean spend(int node) {
        if (!available(node) || !expression(node)) return false;
        spent |= 1 << node;
        return true;
    }

    /** A paid reweave restores one leaf/support; it never repairs the root or its descendants automatically. */
    public boolean repair(int node) {
        check(node);
        if (node == 0 || repairs == 0 || active(node) || !active(parents[node])) return false;
        active |= 1 << node;
        repairs--;
        return true;
    }

    private void check(int node) {
        if (node < 0 || node >= parents.length) throw new IllegalArgumentException("Unknown seal node");
    }

    @Override public String toString() {
        return "SealScript" + Arrays.toString(parents) + "/" + active + "/" + spent;
    }
}
