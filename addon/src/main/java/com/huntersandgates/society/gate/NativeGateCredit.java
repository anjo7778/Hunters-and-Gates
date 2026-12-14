package com.huntersandgates.society.gate;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.entity.DatapackGateEntity;

/** The Society career method receives the raid guild and external-helper flag.
 * Only finishRaid still owns the entered gate UUID at the career callback.
 * This observation has no ability to claim a clear, change rank or grant XP. */
public record NativeGateCredit(UUID gate, boolean red) {
    private static final StackWalker STACK = StackWalker.getInstance();
    private static final String MANAGER = "com.nexshey.huntersociety.gate.GateEntryManager";
    private static final String CAREER = "com.nexshey.huntersociety.ranker.RankerCareerManager";

    public static NativeGateCredit returning(ServerPlayer player, int rank) {
        if (player == null || player.getServer() == null || !player.server.isSameThread()) return null;
        // Ignore independent career updates, even if the actor happens to
        // have an active raid. Require the original caller, not a named tag.
        boolean settling = STACK.walk(stream -> {
            var it = stream.dropWhile(f -> !CAREER.equals(f.getClassName())
                    || !"recordGateClear".equals(f.getMethodName())).limit(2).iterator();
            if (!it.hasNext()) return false;
            it.next();
            if (!it.hasNext()) return false;
            var caller = it.next();
            return MANAGER.equals(caller.getClassName()) && "finishRaid".equals(caller.getMethodName());
        });
        if (!settling) return null;
        UUID id = entered(player.getPersistentData(), rank);
        if (id == null) return null;
        var world = player.server.overworld();
        var entity = world.getEntity(id);
        boolean red = false;
        if (entity instanceof DatapackGateEntity gate && !gate.isRemoved()) {
            var dungeon = DatapackDungeonGateHandler.binding(gate).orElse(null);
            if (dungeon != null && dungeon.getNamespace().equals("slrdungeons"))
                red = expansionRed(world, dungeon, gate.getPersistentData().getString("slr_datapack_gate_instance"));
        }
        return new NativeGateCredit(id, red);
    }

    static UUID entered(CompoundTag session, int rank) {
        if (rank < 1 || rank > 9 || !session.hasUUID("hs_active_gate")
                || !session.contains("hs_active_gate_entered", Tag.TAG_BYTE)
                || !session.getBoolean("hs_active_gate_entered")
                || !session.contains("hs_active_gate_rank", Tag.TAG_INT)
                || session.getInt("hs_active_gate_rank") != rank) return null;
        var id = session.getUUID("hs_active_gate");
        return id.equals(new UUID(0, 0)) ? null : id;
    }

    static boolean matches(String dungeonId, ResourceLocation bound) {
        return "slrdungeons".equals(bound.getNamespace())
                && (bound.getPath().equals(dungeonId) || bound.toString().equals(dungeonId));
    }

    // Only the exact bound definition or a released surprise decision for
    // this instance counts. The per-player last-run flag survives later raids.
    private static boolean expansionRed(ServerLevel world, ResourceLocation bound, String instance) {
        try {
            var index = Class.forName("fr.saruki.slrdungeons.dungeon.definition.ContentIndex");
            var entry = ((Optional<?>) index.getMethod("dungeon", String.class).invoke(null, bound.getPath())).orElse(null);
            if (entry == null || !matches((String) entry.getClass().getMethod("id").invoke(entry), bound)) return false;
            if (Boolean.TRUE.equals(entry.getClass().getMethod("redGate").invoke(entry))) return true;
            if (instance.length() != 36 || !UUID.fromString(instance).toString().equals(instance)) return false;
            // The pinned Expansion keeps its live answers on the overworld.
            // Read just one map entry. Never run the decision or reroll it.
            var answers = Class.forName("fr.saruki.slrdungeons.world.event.SurpriseRedGates$Answers");
            var get = answers.getDeclaredMethod("get", ServerLevel.class);
            var decisions = answers.getDeclaredField("decisions");
            if (!get.trySetAccessible() || !decisions.trySetAccessible()) return false;
            var answer = ((Map<?,?>) decisions.get(get.invoke(null, world))).get(instance);
            if (answer == null) return false;
            var type = answer.getClass();
            var dungeon = type.getDeclaredField("dungeonId");
            var surprise = type.getDeclaredField("surprise");
            var released = type.getDeclaredField("released");
            return dungeon.trySetAccessible() && surprise.trySetAccessible() && released.trySetAccessible()
                    && matches((String) dungeon.get(answer), bound)
                    && surprise.getBoolean(answer) && released.getBoolean(answer);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException unavailable) {
            return false;
        }
    }
}
