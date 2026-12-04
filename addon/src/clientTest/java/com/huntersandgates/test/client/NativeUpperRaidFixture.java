package com.huntersandgates.test.client;

import com.nexshey.huntersociety.gate.GateEntryManager;
import com.mojang.logging.LogUtils;
import java.lang.reflect.Method;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.entity.DatapackGateEntity;
import net.solocraft.item.HunterIDItem;
import net.solocraft.network.SololevelingModVariables;

/**
 * Test-only high-powered licensed entrant. The actual Hunter Society raid
 * selection and native gate transaction retain all admission checks.
 * No production rank limits, gate rules, bypass tokens or raid NBT are changed.
 */
final class NativeUpperRaidFixture {
    private record Stats(double rank,double prevRank,double level,double prevLevel,String ranking,
            double strength,double vitality,double intelligence,double speed,double perception,double mana,double mp,float health){}
    private final Stats original;
    private boolean restored;
    private NativeUpperRaidFixture(ServerPlayer player){
        var s=vars(player);
        original=new Stats(s.HunterRank,s.prevRank,s.Level,s.prevLevel,s.ranking,s.Strength,s.Vitality,
            s.Intelligence,s.Speed,s.perception,s.Mana,s.MP,player.getHealth());
    }
    private static SololevelingModVariables.PlayerVariables vars(ServerPlayer player){
        return player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow();
    }
    static NativeUpperRaidFixture prepare(ServerPlayer player,Class<?> rankClass,Class<?> compat)throws ReflectiveOperationException{
        check(player.getServer()!=null&&player.getServer().isSameThread()
            &&Boolean.getBoolean("huntersgates.clientSmoke")
            &&"hunters-gates-client-smoke".equals(player.getServer().getWorldData().getLevelName())
            &&ModList.get().isLoaded("hunter_society"),"Native raid fixture is limited to the disposable full-pack client");
        check(!hasRaid(player),"No earlier Society raid session");
        var fixture=new NativeUpperRaidFixture(player);
        try{
            // S is the native licence ceiling; the upper gate is not a new
            // human rank. Use the donor's public licence helper, not a bypass.
            Object sRank=rankClass.getMethod("fromNumeric",int.class).invoke(null,6);
            compat.getMethod("raiseLicence",ServerPlayer.class,rankClass).invoke(null,player,sRank);
            var s=vars(player);
            // Deliberate controlled fixture stats for the actual solo-power
            // threshold, not a balance claim or normal character progression.
            s.Level=Math.max(s.Level,350);s.prevLevel=s.Level;
            s.Strength=Math.max(s.Strength,3000);s.Vitality=Math.max(s.Vitality,3000);
            s.Intelligence=Math.max(s.Intelligence,3000);s.Speed=Math.max(s.Speed,3000);
            s.perception=Math.max(s.perception,3000);
            s.syncPlayerVariables(player);
            check(GateEntryManager.playerRankScore(player)==6,"Actual S licence required for the test entrant");
            return fixture;
        }catch(ReflectiveOperationException|RuntimeException|Error failure){
            fixture.restore(player);throw failure;
        }
    }
    void prompt(ServerPlayer player,DatapackGateEntity gate,int threat,Object rank,Class<?> rankClass)throws ReflectiveOperationException{
        check(!hasRaid(player)&&!DatapackDungeonGateHandler.isGenerated(gate),"Fresh actual native gate and no Society raid");
        var access=Class.forName("fr.saruki.slrdungeons.dungeon.access.RankAccess");
        var refusal=access.getMethod("check",ServerPlayer.class,rankClass,net.minecraft.world.entity.Entity.class)
            .invoke(null,player,rank,gate);
        check(refusal==null,"Native Expansion rank access permits the fixture: "+refusal);
        CompoundTag snapshot=GateEntryManager.buildSnapshot(player,gate,"");
        check(snapshot.getInt("gateRank")==threat&&snapshot.getString("gateKey").equals(gate.getUUID().toString()),
            "Actual Society confirmation addresses the original upper gate");
        check(snapshot.getBoolean("soloAllowed"),
            "Native solo assessment refused: "+snapshot.getString("soloReason")
                +" power="+snapshot.getLong("hunterPower")+" required="+snapshot.getLong("soloPowerRequirement"));
        LogUtils.getLogger().info("HG_PHASE6_UPPER_SOLO_AUTH rank={} nativeRank={} power={} required={} state={}",
            threat,snapshot.getInt("hunterRankScore"),snapshot.getLong("hunterPower"),
            snapshot.getLong("soloPowerRequirement"),snapshot.getString("soloState"));
        // The first interaction opens the real donor confirmation. The public
        // action is exactly the handler used by its client Solo confirmation.
        DatapackDungeonGateHandler.enter(player,gate);
        check(!DatapackDungeonGateHandler.isGenerated(gate)&&!hasRaid(player),
            "Opening the Society prompt must not generate or commit entry");
    }
    void confirm(ServerPlayer player,DatapackGateEntity gate,int threat){
        check(!hasRaid(player)&&!DatapackDungeonGateHandler.isGenerated(gate),"Original native confirmation is still pending");
        GateEntryManager.handleAction(player,gate.getUUID().toString(),"solo");
        check(hasRaid(player)&&player.getPersistentData().getUUID("hs_active_gate").equals(gate.getUUID())
            &&player.getPersistentData().getInt("hs_active_gate_rank")==threat,
            "Native Society accepted the real solo raid action");
    }
    static boolean hasRaid(ServerPlayer player){return player.getPersistentData().hasUUID("hs_active_gate");}
    static boolean confirmed(ServerPlayer player,DatapackGateEntity gate){
        return hasRaid(player)&&player.getPersistentData().getUUID("hs_active_gate").equals(gate.getUUID())
            &&player.getPersistentData().getBoolean("hs_active_gate_entered");
    }
    void restore(ServerPlayer player){
        if(restored)return;restored=true;
        var s=vars(player);var o=original;
        s.HunterRank=o.rank();s.prevRank=o.prevRank();s.Level=o.level();s.prevLevel=o.prevLevel();s.ranking=o.ranking();
        s.Strength=o.strength();s.Vitality=o.vitality();s.Intelligence=o.intelligence();s.Speed=o.speed();s.perception=o.perception();
        s.Mana=o.mana();s.MP=o.mp();s.syncPlayerVariables(player);HunterIDItem.refreshAll(player);
        if(player.isAlive())player.setHealth(Math.min(o.health(),player.getMaxHealth()));
    }
    private static void check(boolean condition,String message){if(!condition)throw new IllegalStateException(message);}
}
