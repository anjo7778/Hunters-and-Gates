package com.huntersandgates.policy.network;

import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.policy.PowerPolicy.*;
import com.huntersandgates.monarch.MonarchRules;
import io.netty.handler.codec.DecoderException;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.network.FriendlyByteBuf;

/** Compact structural codec; the server separately validates policy semantics. */
public final class PowerPolicyWire {
    public static final int MAX_FAMILIES = 256;
    private PowerPolicyWire() {}

    public static void write(FriendlyByteBuf buffer, PowerPolicy policy) {
        if (policy.families().size() > MAX_FAMILIES) throw new IllegalArgumentException("Too many family rules");
        buffer.writeVarInt(policy.families().size());
        policy.families().entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> {
            buffer.writeUtf(entry.getKey(), 80);
            FamilyRule rule = entry.getValue();
            buffer.writeByte(rule.availability().ordinal());
            buffer.writeByte(rule.rarity().ordinal());
            buffer.writeVarInt(rule.playerWeight());
            buffer.writeVarInt(rule.npcWeight());
            buffer.writeByte((rule.npcOptIn() ? 1 : 0) | (rule.reservePlayer() ? 2 : 0) | (rule.npcMastery() != null ? 4 : 0));
            if (rule.npcMastery() != null) writeMastery(buffer, rule.npcMastery());
        });
        writePools(buffer, policy.playerPools());
        writePools(buffer, policy.npcPools());
        writeMastery(buffer, policy.npcMastery());
        buffer.writeByte(policy.playerStart().mode().ordinal());
        // Rarity is unused in RANDOM/FAMILY mode but remains an explicit valid enum on the wire.
        buffer.writeByte(policy.playerStart().rarity().ordinal());
        buffer.writeUtf(policy.playerStart().familyId(), 80);
        buffer.writeByte(policy.monarchs().mode().ordinal());
        buffer.writeBoolean(policy.monarchs().exceptionalAwakenings());
        buffer.writeVarInt(policy.monarchs().candidateChancePerMillion());
    }

    public static PowerPolicy read(FriendlyByteBuf buffer) {
        int count = boundedCount(buffer);
        Map<String, FamilyRule> families = new LinkedHashMap<>();
        for (int i = 0; i < count; i++) {
            String id = buffer.readUtf(80);
            if (!id.matches("[a-z][a-z0-9_]{0,79}")) throw new DecoderException("Invalid family identifier");
            Availability availability = value(buffer, Availability.values());
            Rarity rarity = value(buffer, Rarity.values());
            int playerWeight = nonnegative(buffer.readVarInt());
            int npcWeight = nonnegative(buffer.readVarInt());
            int flags = buffer.readUnsignedByte();
            if ((flags & ~7) != 0) throw new DecoderException("Unknown family flags");
            MasteryRule mastery = (flags & 4) == 0 ? null : readMastery(buffer);
            if (families.put(id, new FamilyRule(availability, rarity, playerWeight, npcWeight,
                    (flags & 1) != 0, (flags & 2) != 0, mastery)) != null) {
                throw new DecoderException("Duplicate family rule");
            }
        }
        Map<Rarity, Integer> playerPools = readPools(buffer);
        Map<Rarity, Integer> npcPools = readPools(buffer);
        MasteryRule mastery = readMastery(buffer);
        StartMode mode = value(buffer, StartMode.values());
        Rarity rarity = value(buffer, Rarity.values());
        String family = buffer.readUtf(80);
        if (!family.isEmpty() && !family.matches("[a-z][a-z0-9_]{0,79}")) throw new DecoderException("Invalid starting family");
        var monarchMode = value(buffer, MonarchRules.Mode.values());
        int exceptional = buffer.readUnsignedByte();
        if (exceptional > 1) throw new DecoderException("Invalid exceptional awakening flag");
        int chance = buffer.readVarInt();
        if (chance < 0 || chance > 1_000_000) throw new DecoderException("Invalid Monarch candidate chance");
        return new PowerPolicy(families, playerPools, npcPools, mastery, new PlayerStart(mode, rarity, family),
                new MonarchRules(monarchMode, exceptional == 1, chance));
    }

    public static int boundedCount(FriendlyByteBuf buffer) {
        int count = buffer.readVarInt();
        if (count < 0 || count > MAX_FAMILIES) throw new DecoderException("Too many family records");
        return count;
    }

    private static void writePools(FriendlyByteBuf buffer, Map<Rarity, Integer> pools) {
        for (Rarity rarity : Rarity.values()) buffer.writeVarInt(pools.getOrDefault(rarity, 0));
    }

    private static Map<Rarity, Integer> readPools(FriendlyByteBuf buffer) {
        Map<Rarity, Integer> pools = new EnumMap<>(Rarity.class);
        for (Rarity rarity : Rarity.values()) pools.put(rarity, nonnegative(buffer.readVarInt()));
        return pools;
    }

    private static void writeMastery(FriendlyByteBuf buffer, MasteryRule mastery) {
        buffer.writeByte(mastery.mode().ordinal());
        buffer.writeByte(mastery.cap().ordinal());
    }

    private static MasteryRule readMastery(FriendlyByteBuf buffer) {
        return new MasteryRule(value(buffer, MasteryMode.values()), value(buffer, PowerMastery.values()));
    }

    private static int nonnegative(int value) {
        if (value < 0) throw new DecoderException("Negative policy weight");
        return value;
    }

    private static <T> T value(FriendlyByteBuf buffer, T[] values) {
        int index = buffer.readUnsignedByte();
        if (index >= values.length) throw new DecoderException("Unknown policy enum value");
        return values[index];
    }
}
