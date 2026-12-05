package com.huntersandgates.society.commerce;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import static com.huntersandgates.society.commerce.CommerceState.*;

/** Versioned custody of an existing original lot; no copied stack or alternate item index. */
public final class NpcSystemInventoryRules {
    public static final int CAPACITY = 9;
    public record Custody(UUID acquisition, long storedAt) {
        public Custody {
            Objects.requireNonNull(acquisition);
            if (storedAt < 0) throw new IllegalArgumentException("Invalid NPC System storage clock");
        }
    }
    private NpcSystemInventoryRules() {}
    static boolean unencumbered(Lot lot) {
        return lot != null && lot.owner.kind() == Kind.HUNTER && !lot.stack.isEmpty()
                && !lot.equipped && lot.armorSlot.isEmpty() && lot.armorViewEntity == null
                && lot.accessorySlot.isEmpty() && lot.accessorySelectedAt == -1
                && lot.bidder == null && lot.bid == 0 && !lot.regionalBid && lot.freight == null
                && lot.refining == null && lot.refiningFor == null && lot.workshopFor == null
                && !lot.dutyArmament && lot.dungeonMaterialSource == null && !lot.materialProcessed
                && !lot.uniqueAegis && lot.uniqueLastPaid == 0 && lot.pressShop.isEmpty()
                && lot.stockCountry >= 0 && lot.stockCountry <= 31;
    }
    static void validate(Iterable<Lot> lots) {
        Map<Owner, Integer> counts = new HashMap<>();
        for (var lot : lots) {
            if ((lot.status == LotStatus.SYSTEM_STORED) != (lot.systemInventory != null))
                throw new IllegalArgumentException("Conflicting NPC System custody status");
            if (lot.status == LotStatus.SYSTEM_STORED && (!unencumbered(lot)
                    || counts.merge(lot.owner, 1, Integer::sum) > CAPACITY))
                throw new IllegalArgumentException("Invalid or over-capacity NPC System original lots");
        }
    }
    static CompoundTag write(Custody custody) {
        var tag = new CompoundTag(); tag.putInt("schema", 1);
        tag.putString("acquisition", custody.acquisition().toString()); tag.putLong("stored_at", custody.storedAt()); return tag;
    }
    static Custody read(CompoundTag tag) {
        if (!tag.getAllKeys().equals(Set.of("schema", "acquisition", "stored_at"))
                || !tag.contains("schema", Tag.TAG_INT) || tag.getInt("schema") != 1
                || !tag.contains("acquisition", Tag.TAG_STRING) || !tag.contains("stored_at", Tag.TAG_LONG))
            throw new IllegalArgumentException("Unknown or malformed NPC System item custody");
        String text = tag.getString("acquisition"); UUID id = UUID.fromString(text);
        if (!id.toString().equals(text)) throw new IllegalArgumentException("Noncanonical NPC System item identity");
        return new Custody(id, tag.getLong("stored_at"));
    }
}
