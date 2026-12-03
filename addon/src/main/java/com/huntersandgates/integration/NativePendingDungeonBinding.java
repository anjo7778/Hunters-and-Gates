package com.huntersandgates.integration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.dungeon.ProceduralDungeonRank;
import net.solocraft.entity.DatapackGateEntity;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.util.PlayerEntryGenerationGuard;

/**
 * Keeps an already prepared native binding through the donor's original queued
 * entry callback. Its ten-tick biome poll otherwise clears the same flag during
 * the five-tick wait in the Overworld. This never creates a binding or token.
 */
@EventBusSubscriber(modid="huntersgates")
public final class NativePendingDungeonBinding {
    private static final Map<ServerPlayer,Pending> PENDING=Collections.synchronizedMap(new IdentityHashMap<>());
    private record Pending(DatapackGateEntity gate,ResourceLocation dungeon,ProceduralDungeonRank rank,
                           long token,int started,int deadline,boolean generated,String instance) {}
    private record Entry(ServerPlayer player,Pending pending) {}
    private NativePendingDungeonBinding() {}

    /** The native scheduler passes its original, already authorized participants. */
    public static Scope observe(DatapackGateEntity gate,ResourceLocation dungeon,ProceduralDungeonRank rank,
                                List<ServerPlayer> entrants,Map<UUID,Long> tokens,int nativeDelay) {
        var entries=new ArrayList<Entry>();
        // These are the exact two delays in the hash-pinned native handler.
        // A changed scheduling contract receives no compatibility intervention.
        if(gate==null||dungeon==null||rank==null||entrants==null||tokens==null
                ||(nativeDelay!=0&&nativeDelay!=5)||gate.level().isClientSide())return new Scope(entries);
        var server=gate.getServer();
        if(server==null||!server.isSameThread())return new Scope(entries);
        int now=server.getTickCount();
        for(var player:entrants){
            if(player==null)continue;
            Long token=tokens.get(player.getUUID());
            if(token==null)continue;
            var pending=new Pending(gate,dungeon,rank,token,now,now+nativeDelay+1,
                    DatapackDungeonGateHandler.isGenerated(gate),
                    gate.getPersistentData().getString("slr_datapack_gate_instance"));
            if(current(player,pending)){
                PENDING.put(player,pending);
                entries.add(new Entry(player,pending));
            }
        }
        return new Scope(entries);
    }

    /** False is never changed to true: only the original biome reset may yield. */
    public static boolean preserves(ServerPlayer player) {
        var pending=PENDING.get(player);
        if(pending==null)return false;
        if(current(player,pending))return true;
        remove(player,pending);
        return false;
    }

    private static boolean current(ServerPlayer player,Pending pending) {
        var gate=pending.gate();var server=player.getServer();
        if(server==null||!server.isSameThread()||server!=gate.getServer()
                ||player.isRemoved()||!player.isAlive()||gate.isRemoved()
                ||player.level()!=gate.level()
                ||player.serverLevel().getEntity(player.getUUID())!=player
                ||player.serverLevel().getEntity(gate.getUUID())!=gate)return false;
        int now=server.getTickCount();
        if(now<pending.started()||now>pending.deadline()
                ||!PlayerEntryGenerationGuard.isCurrent(player,pending.token())
                ||!DatapackDungeonGateHandler.binding(gate).filter(pending.dungeon()::equals).isPresent()
                ||!DatapackDungeonGateHandler.rank(gate).filter(r->r==pending.rank()).isPresent()
                ||DatapackDungeonGateHandler.isGenerated(gate)!=pending.generated()
                ||!pending.instance().equals(gate.getPersistentData().getString("slr_datapack_gate_instance"))
                ||(!pending.generated()&&!gate.getPersistentData().getBoolean("slr_datapack_gate_generating")))return false;
        var tag=player.getPersistentData();
        return gate.getStringUUID().equals(tag.getString("dungeon_tag"))
                &&tag.getBoolean("slr_procedural_dungeon")
                &&player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null)
                    .filter(state->state.dungeoning).isPresent();
    }

    /** A completed older callback cannot remove a newer native request. */
    public static final class Scope implements AutoCloseable {
        private final List<Entry> entries;
        private Scope(List<Entry> entries){this.entries=List.copyOf(entries);}
        @Override public void close(){for(var entry:entries)remove(entry.player(),entry.pending());}
    }

    private static void remove(ServerPlayer player,Pending pending){
        synchronized(PENDING){if(PENDING.get(player)==pending)PENDING.remove(player);}
    }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event){clear(event.getServer());}
    private static void clear(MinecraftServer server){
        synchronized(PENDING){PENDING.entrySet().removeIf(entry->entry.getKey().getServer()==server);}
    }
}
