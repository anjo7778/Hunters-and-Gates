package com.huntersandgates.monarch;

import com.huntersandgates.equipment.NativeExpansionDepositContext;
import java.lang.reflect.Method;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.fml.ModList;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.dungeon.ProceduralDungeonRank;
import net.solocraft.dungeon.data.DungeonDataManager;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.entity.DatapackGateEntity;

/** The pinned instance stores an effective level, not a rank. Read the actual
 * generated native Gate linked to this original entry; never infer S from a
 * level, dimension or a definition that merely permits an S variant. */
final class MonarchAuthorityGate {
    private MonarchAuthorityGate(){}
    private static final class Expansion {
        static final Method RANK=rank();
        private static Method rank(){
            try{return Class.forName("fr.saruki.slrdungeons.dungeon.access.GateAccessHandler").getMethod("gateRank",Entity.class);}
            catch(ReflectiveOperationException|LinkageError|RuntimeException missing){return null;}
        }
    }
    static boolean ordinaryS(ServerPlayer player,DungeonInstanceSavedData.Instance instance){
        if(player==null||instance==null||!player.server.isSameThread())return false;
        var session=player.getPersistentData();
        if(!session.getBoolean("hs_active_gate_entered")||!session.hasUUID("hs_active_gate"))return false;
        var entity=player.server.overworld().getEntity(session.getUUID("hs_active_gate"));
        if(!(entity instanceof DatapackGateEntity gate)||gate.isRemoved()
                ||!DatapackDungeonGateHandler.isGenerated(gate)
                ||DatapackDungeonGateHandler.rank(gate).orElse(null)!=ProceduralDungeonRank.S
                ||DatapackDungeonGateHandler.binding(gate).filter(instance.dungeonId()::equals).isEmpty()
                ||!instance.id().toString().equals(gate.getPersistentData().getString("slr_datapack_gate_instance"))
                ||!instance.id().toString().equals(session.getString("slr_dungeon_instance"))
                ||DungeonDataManager.snapshot().dungeon(instance.dungeonId())
                    .filter(d->d.allowedRanks().contains(ProceduralDungeonRank.S)).isEmpty()
                ||NativeExpansionDepositContext.pilot(instance.dungeonId()).isPresent())return false;
        if(!ModList.get().isLoaded("slrdungeons"))return true;
        // Expansion carries SS, National and GOD through native S. Its original
        // gate owner resolves the actual content rank and must still report S.
        if(Expansion.RANK==null)return false;
        try{
            var rank=((Optional<?>)Expansion.RANK.invoke(null,gate)).orElse(null);
            return rank instanceof Enum<?> actual&&actual.name().equals("S");
        }catch(ReflectiveOperationException|LinkageError|RuntimeException unavailable){return false;}
    }
}
