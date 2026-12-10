package com.huntersandgates.monarch;

import com.huntersandgates.society.NativeMonarchState.Waypoint;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class MonarchRouteStateTest {
    private static final UUID OWNER = UUID.fromString("d9d2cf41-3973-4856-8851-58eb83db804a");
    private static Waypoint point(int slot, double x) {
        return new Waypoint(slot, "minecraft:overworld", x, 64, -8.5, 100 + slot);
    }

    @Test void fourOwnedLocationsRoundTripWithoutSharingMutableInput() {
        var supplied = new ArrayList<>(List.of(point(0, 1.5), point(1, 9.5),
                new Waypoint(2, "minecraft:the_nether", 2.5, 70, 3.5, 150), point(3, 30.5)));
        var state = new MonarchRouteState(OWNER, 2, 17, supplied);
        supplied.clear();
        var encoded = state.encode();
        assertEquals(state, MonarchRouteState.decode(encoded));
        encoded.putInt("selected", 0);
        assertEquals(2, state.selected());
        assertEquals(4, state.waypoints().size());
        assertThrows(UnsupportedOperationException.class, () -> state.waypoints().clear());
    }

    @Test void selectingAndReplacingOneSlotPreservesEveryOtherOwnedEndpoint() {
        var original = MonarchRouteState.empty(OWNER).place(point(0, 1)).place(point(3, 20));
        assertSame(original, original.select(0));
        var selected = original.select(3);
        var replaced = selected.place(point(3, 24));
        assertEquals(OWNER, replaced.owner());
        assertEquals(3, replaced.selected());
        assertEquals(original.revision() + 2, replaced.revision());
        assertEquals(List.of(point(0, 1), point(3, 24)), replaced.waypoints());
        assertEquals(List.of(point(0, 1), point(3, 20)), original.waypoints());
    }

    @Test void unsupportedOrMalformedNbtIsRejectedWithoutRewritingIt() {
        var valid = MonarchRouteState.empty(OWNER).place(point(0, 1)).encode();
        var mutations = new ArrayList<CompoundTag>();
        var future = valid.copy(); future.putInt("schema", 2); mutations.add(future);
        var wrongRevision = valid.copy(); wrongRevision.putInt("revision", 1); mutations.add(wrongRevision);
        var missingOwner = valid.copy(); missingOwner.remove("owner"); mutations.add(missingOwner);
        var foreignList = valid.copy(); var strings = new ListTag(); strings.add(StringTag.valueOf("not a waypoint"));
        foreignList.put("waypoints", strings); mutations.add(foreignList);
        var wrongCoordinate = valid.copy(); wrongCoordinate.getList("waypoints", 10).getCompound(0).putInt("x", 1);
        mutations.add(wrongCoordinate);
        var nonFinite = valid.copy(); nonFinite.getList("waypoints", 10).getCompound(0).putDouble("x", Double.NaN);
        mutations.add(nonFinite);
        for (var malformed : mutations) {
            var exactBefore = malformed.copy();
            assertThrows(IllegalArgumentException.class, () -> MonarchRouteState.decode(malformed));
            assertEquals(exactBefore, malformed);
        }
    }

    @Test void duplicateSlotsInvalidOwnersAndUnboundedListsNeverBecomeUsableState() {
        assertThrows(IllegalArgumentException.class, () -> new MonarchRouteState(new UUID(0, 0), 0, 0, List.of()));
        assertThrows(IllegalArgumentException.class, () -> new MonarchRouteState(OWNER, 4, 0, List.of()));
        assertThrows(IllegalArgumentException.class, () -> new MonarchRouteState(OWNER, 0, -1, List.of()));
        assertThrows(IllegalArgumentException.class, () -> new MonarchRouteState(OWNER, 0, 0, List.of(point(0, 1), point(0, 2))));
        var tag = MonarchRouteState.empty(OWNER).place(point(0, 1)).encode();
        var list = tag.getList("waypoints", 10); list.add(list.getCompound(0).copy());
        assertThrows(IllegalArgumentException.class, () -> MonarchRouteState.decode(tag));
        while (list.size() < 5) list.add(list.getCompound(0).copy());
        assertThrows(IllegalArgumentException.class, () -> MonarchRouteState.decode(tag));
    }

    @Test void exhaustedRevisionPreservesReadableLocationsWithoutOverflow() {
        var state = new MonarchRouteState(OWNER, 0, Long.MAX_VALUE, List.of(point(0, 1)));
        assertEquals(state, MonarchRouteState.decode(state.encode()));
        assertSame(state, state.select(0));
        assertThrows(IllegalStateException.class, () -> state.select(1));
        assertThrows(IllegalStateException.class, () -> state.place(point(0, 2)));
        assertEquals(List.of(point(0, 1)), state.waypoints());
        assertEquals(Long.MAX_VALUE, state.revision());
    }
}
