package com.huntersandgates.test;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.power.*;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Real player-list lifecycles and disk state. Prior awakening is a disclosed fixture, not an earned journey. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class SansV2LifecycleGameTests {
    private static TestHunters owner(GameTestHelper h)throws Exception{
        var f=TestHunters.opposing(h);f.observeNativePresences();var p=f.player;SanctuaryRecoveryControls.acknowledgeTravel(h,p);
        var feet=h.absolutePos(new BlockPos(8,2,8));p.setPos(feet.getX()+.5,feet.getY(),feet.getZ()+.5);p.setNoGravity(true);
        f.state().Level=f.state().prevLevel=100;f.state().Intelligence=100;PowerProfiles.assignForTest(p,PowerFamily.SANS);PowerProfiles.ensureAwakening(p);
        f.state().MP=HunterMana.maximum(p);SansV2Loadouts.migrate(p);
        if(!SansV2Loadouts.preset(p,1,true))throw new AssertionError("Real baseline preset save failed");return f;
    }
    private static void cast(GameTestHelper h,ServerPlayer p){
        double before=HunterMana.current(p);var a=PowerCatalog.get().abilities().get("gaster_blaster");
        HunterAbilityRegistry.cast(p,a.name());
        h.assertTrue(HunterMana.current(p)<before&&PowerCombat.activeConstructs(p)>0,"One actual positive native cast is active before the lifecycle boundary");
    }
    @GameTest(template="formation_arena",batch="sans_v2_lifecycle",setupTicks=4,timeoutTicks=80)
    public static void sansV2ActualDeathAndPlayerListRespawnPreserveTheSameLoadout(GameTestHelper h)throws Exception{
        var f=owner(h);ServerPlayer replacement=null;
        try{
            var p=f.player;var saved=p.getData(SansV2Loadouts.DATA).copy();cast(h,p);
            var feet=h.absolutePos(new BlockPos(8,2,8));p.setRespawnPosition(h.getLevel().dimension(),feet,0,true,false);p.invulnerableTime=0;
            h.assertTrue(p.hurt(p.damageSources().genericKill(),1_000_000)&&!p.isAlive(),"Actual native lethal damage reaches death");
            replacement=p.server.getPlayerList().respawn(p,false,Entity.RemovalReason.KILLED);replacement.connection.player=replacement;f.replacedBy(replacement);
            SanctuaryRecoveryControls.acknowledgeTravel(h,replacement);
            h.assertTrue(replacement!=p&&replacement.isAlive()&&replacement.getUUID().equals(p.getUUID())&&replacement.getData(SansV2Loadouts.DATA).equals(saved),"Real copy-on-death preserves every V2 preset and selection on the original UUID");
            h.assertTrue(PowerCombat.activeConstructs(p)==0&&PowerCombat.activeConstructs(replacement)==0&&!SansV2Restoration.active(p),"Death retires old paid sources instead of transferring free attacks or recovery");
            h.succeed();
        }finally{if(replacement!=null){replacement.server.getPlayerList().remove(replacement);replacement.discard();}f.close();}
    }
    @GameTest(template="formation_arena",batch="sans_v2_lifecycle",setupTicks=4,timeoutTicks=80)
    public static void sansV2ActualLogoutAndDiskReconnectPreserveStateWithoutResumingPaidSources(GameTestHelper h)throws Exception{
        var f=owner(h);var p=f.player;var profile=p.getGameProfile();var saved=p.getData(SansV2Loadouts.DATA).copy();
        p.getInventory().setItem(4,new ItemStack(Items.DIAMOND,3));cast(h,p);double paid=HunterMana.current(p);
        f.close();
        h.assertTrue(PowerCombat.activeConstructs(p)==0,"The real native player-list logout closes old sources");
        try(var reopened=TestHunters.reconnect(h,profile)){
            var q=reopened.player;
            h.assertTrue(q!=p&&q.getUUID().equals(p.getUUID())&&q.getData(SansV2Loadouts.DATA).equals(saved),"A new native player/listener loads the same exact V2 attachment from real playerdata");
            h.assertTrue(q.getInventory().getItem(4).is(Items.DIAMOND)&&q.getInventory().getItem(4).getCount()==3&&HunterMana.current(q)==paid,"Logout/reconnect does not duplicate inventory or refund native mana");
            h.assertTrue(PowerCombat.activeConstructs(q)==0&&!SansV2Restoration.active(q),"Reconnect never reactivates a saved paid lease without a new cast");h.succeed();
        }
    }
    /** Run twice with the same disposable world to verify a genuine JVM stop/start. Ordinary fresh runs create a checkpoint. */
    @GameTest(template="formation_arena",batch="sans_v2_restart",setupTicks=4,timeoutTicks=80)
    public static void sansV2RestartCheckpointLoadsTheOriginalNativePlayerAcrossJvmLaunches(GameTestHelper h)throws Exception{
        var world=h.getLevel().getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT);
        var file=world.resolve("sans-v2-restart-checkpoint.nbt");String source=System.getenv("GITHUB_SHA");
        if(java.nio.file.Files.exists(file)){
            var previous=NbtIo.readCompressed(file,NbtAccounter.unlimitedHeap());
            h.assertTrue(source!=null&&source.equals(previous.getString("source")),"The restarted process uses the exact same committed candidate");
            try(var reopened=TestHunters.reconnect(h,new GameProfile(previous.getUUID("owner"),previous.getString("name")))){
                var p=reopened.player;
                h.assertTrue(p.getData(SansV2Loadouts.DATA).equals(previous.getCompound("loadout"))&&HunterMana.current(p)==previous.getDouble("mana"),"A separate server launch reopens exact loadout and original native mana");
                h.assertTrue(p.getInventory().getItem(4).is(Items.DIAMOND)&&p.getInventory().getItem(4).getCount()==3&&PowerCombat.activeConstructs(p)==0,"Actual saved inventory reopens once, with no resumed paid source");
                h.assertTrue(h.getLevel().getGameTime()>previous.getLong("tick"),"The original saved world clock resumes in the second JVM");
                System.getLogger(SansV2LifecycleGameTests.class.getName()).log(System.Logger.Level.INFO,"SANS_V2_RESTART_READ source="+source+" owner="+p.getUUID()+" previous_process="+previous.getLong("process")+" current_process="+ProcessHandle.current().pid());
                h.assertTrue(previous.getLong("process")!=ProcessHandle.current().pid(),"Acceptance must actually cross a JVM boundary");
            }h.succeed();return;
        }
        var f=owner(h);try{
            var p=f.player;p.getInventory().setItem(4,new ItemStack(Items.DIAMOND,3));cast(h,p);
            var receipt=new CompoundTag();receipt.putString("source",source==null?"":source);receipt.putUUID("owner",p.getUUID());receipt.putString("name",p.getGameProfile().getName());
            receipt.put("loadout",p.getData(SansV2Loadouts.DATA).copy());receipt.putDouble("mana",HunterMana.current(p));receipt.putLong("tick",h.getLevel().getGameTime());receipt.putLong("process",ProcessHandle.current().pid());
            f.close();h.assertTrue(PowerCombat.activeConstructs(p)==0,"Normal native logout retires the active source before server shutdown");
            NbtIo.writeCompressed(receipt,file);h.assertTrue(java.nio.file.Files.size(file)>0,"Checkpoint is actually written to the disposable native world");
            System.getLogger(SansV2LifecycleGameTests.class.getName()).log(System.Logger.Level.INFO,"SANS_V2_RESTART_WRITE source="+source+" owner="+p.getUUID()+" process="+ProcessHandle.current().pid());h.succeed();
        }catch(Exception|Error e){f.close();throw e;}
    }
}
