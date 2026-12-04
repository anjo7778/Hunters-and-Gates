package com.huntersandgates.test;

import com.huntersandgates.endgame.PrivateSanctuary;
import com.huntersandgates.endgame.PrivateSystemVault;
import com.huntersandgates.endgame.SanctuaryCombatPractice;
import com.huntersandgates.endgame.SanctuaryFacilities;
import com.huntersandgates.endgame.SanctuaryLedger;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Synchronous bounded recovery controls on the real secondary level and real
 * player-list respawn path. The native clock is advanced only to satisfy the
 * existing travel cooldown; this is not natural tick or crash-recovery proof. */
final class SanctuaryRecoveryControls {
    private SanctuaryRecoveryControls(){}
    static void run(GameTestHelper h,TestHunters fixture,ServerLevel sanctuary,SanctuaryLedger.Plot plot,
            BlockPos origin,Map<UUID,ServerPlayer> byId,java.util.List<ServerPlayer> players)throws Exception{
        var p=fixture.player;var home=h.getLevel();var server=home.getServer();
        var oldSpawn=home.getSharedSpawnPos();float oldAngle=home.getSharedSpawnAngle();long time=home.getGameTime();
        var cooldownField=PrivateSanctuary.class.getDeclaredField("NEXT_PREPARE");cooldownField.setAccessible(true);
        @SuppressWarnings("unchecked")
        var cooldowns=(Map<net.minecraft.server.MinecraftServer,Long>)cooldownField.get(null);
        var priorCooldown=cooldowns.get(server);
        var changed=new LinkedHashMap<BlockPos,BlockState>();ServerPlayer respawned=null;
        var emergency=origin.offset(16,0,0);
        try{
            safeStance(home,origin,changed);safeStance(home,origin.offset(2,0,0),changed);
            safeStance(home,emergency,changed);home.setDefaultSpawnPos(emergency,0);
            fixture.state().Player=true;fixture.state().Level=PrivateSanctuary.UNLOCK_LEVEL;
            stance(p,origin);advance(server,time+80);
            h.assertTrue(PrivateSanctuary.enter(p),"Blocked-return fixture enters through the real owned travel path");
            acknowledgeTravel(h,p);
            var original=PrivateSanctuary.ReturnPoint.load(p.getData(PrivateSanctuary.RETURN),p.getUUID()).orElseThrow();
            set(home,origin,Blocks.STONE.defaultBlockState(),changed);
            h.assertTrue(PrivateSanctuary.leave(p)&&p.serverLevel()==home&&!p.hasData(PrivateSanctuary.RETURN)
                &&p.position().distanceToSqr(new Vec3(original.x(),original.y(),original.z()))>.1
                &&p.position().distanceToSqr(new Vec3(original.x(),original.y(),original.z()))<=36
                &&home.noCollision(p,p.getBoundingBox()),
                "Obstructed original feet use a real bounded nearby safe return, never the blocked cell");
            acknowledgeTravel(h,p);

            set(home,origin,Blocks.AIR.defaultBlockState(),changed);stance(p,origin);advance(server,time+120);
            h.assertTrue(PrivateSanctuary.enter(p),"Fully obstructed return fixture enters natively");
            acknowledgeTravel(h,p);
            var checkpoint=p.getData(PrivateSanctuary.RETURN).copy();
            // Fill every candidate body volume in the production four-block,
            // five-height search, preserving each original block for cleanup.
            for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++)for(int y=-2;y<=3;y++)
                set(home,origin.offset(x,y,z),Blocks.STONE.defaultBlockState(),changed);
            h.assertTrue(!PrivateSanctuary.leave(p)&&p.serverLevel()==sanctuary
                &&p.getData(PrivateSanctuary.RETURN).equals(checkpoint),
                "A fully obstructed return refuses to move or consume the exact original checkpoint");
            h.assertTrue(PrivateSanctuary.emergencyExit(p)&&p.serverLevel()==home
                &&p.position().distanceToSqr(Vec3.atBottomCenterOf(emergency))<1&&!p.hasData(PrivateSanctuary.RETURN),
                "Explicit native emergency return reaches the real safe shared spawn and consumes a valid checkpoint");
            acknowledgeTravel(h,p);
            restore(home,changed);safeStance(home,origin,changed);safeStance(home,emergency,changed);

            stance(p,origin);advance(server,time+160);
            h.assertTrue(PrivateSanctuary.enter(p),"Corrupt-return fixture enters with valid owner authority first");
            acknowledgeTravel(h,p);
            var corrupt=p.getData(PrivateSanctuary.RETURN).copy();corrupt.putDouble("x",Double.NaN);
            p.setData(PrivateSanctuary.RETURN,corrupt.copy());
            h.assertTrue(PrivateSanctuary.leave(p)&&p.serverLevel()==home
                &&p.position().distanceToSqr(Vec3.atBottomCenterOf(emergency))<1
                &&p.getData(PrivateSanctuary.RETURN).equals(corrupt),
                "An unreadable checkpoint recovers to native spawn while preserving its exact corrupt bytes");
            acknowledgeTravel(h,p);
            stance(p,origin);advance(server,time+200);
            h.assertTrue(!PrivateSanctuary.enter(p)&&p.serverLevel()==home
                &&p.getData(PrivateSanctuary.RETURN).equals(corrupt),
                "An unreadable saved checkpoint cannot be overwritten by new entry or allocate another residence");
            p.removeData(PrivateSanctuary.RETURN); // Retire only this deliberate corrupt fixture.

            advance(server,time+240);
            h.assertTrue(PrivateSanctuary.enter(p),"Actual death and native respawn fixture enters the same owned plot");
            acknowledgeTravel(h,p);
            checkpoint=p.getData(PrivateSanctuary.RETURN).copy();
            p.setPos(plot.x()-9.5,64,plot.z()-5.5);
            h.assertTrue(SanctuaryFacilities.refreshGallery(p),"Actual owner display bodies exist before native death");
            var room=new AABB(plot.x()-12,60,plot.z()-12,plot.x()+13,70,plot.z()+13);
            var displays=sanctuary.getEntitiesOfClass(net.minecraft.world.entity.Display.TextDisplay.class,room,
                e->e.getPersistentData().hasUUID("huntersgates:sanctuary_display_owner")
                    &&p.getUUID().equals(e.getPersistentData().getUUID("huntersgates:sanctuary_display_owner")));
            h.assertTrue(displays.size()==3&&!SanctuaryCombatPractice.active(p),"Recovery controls do not bypass the nonlethal sparring lease");
            var originalStack=new ItemStack(Items.IRON_SWORD);originalStack.setDamageValue(37);
            originalStack.set(DataComponents.CUSTOM_NAME,Component.literal("Original vault death control"));
            var serial=new CompoundTag();serial.putUUID("original",UUID.randomUUID());
            originalStack.set(DataComponents.CUSTOM_DATA,CustomData.of(serial));
            int source=p.getInventory().getFreeSlot();h.assertTrue(source>=0,"Actual empty custody fixture slot");
            p.getInventory().setItem(source,originalStack.copy());
            h.assertTrue(PrivateSystemVault.open(p)&&p.containerMenu instanceof ChestMenu,"Native vault opens before actual death");
            var menu=(ChestMenu)p.containerMenu;int menuSlot=PrivateSystemVault.EXPANDED_SLOTS+(source<9?27+source:source-9);
            h.assertTrue(!menu.quickMoveStack(p,menuSlot).isEmpty()&&p.getInventory().getItem(source).isEmpty()
                &&ItemStack.matches(menu.getSlot(0).getItem(),originalStack),"Actual native transfer stores the exact original outside the carried inventory");
            p.closeContainer();var vault=p.getData(PrivateSystemVault.DATA).copy();
            p.setRespawnPosition(Level.OVERWORLD,emergency,0,true,false);p.invulnerableTime=0;
            h.assertTrue(p.hurt(sanctuary.damageSources().genericKill(),1_000_000)&&!p.isAlive(),
                "Unattributed native lethal damage outside practice reaches an actual player death");
            respawned=server.getPlayerList().respawn(p,false,Entity.RemovalReason.KILLED);
            respawned.connection.player=respawned;
            acknowledgeTravel(h,respawned);
            h.assertTrue(respawned!=p&&respawned.getUUID().equals(p.getUUID())&&respawned.isAlive()
                &&respawned.serverLevel()==home&&respawned.position().distanceToSqr(Vec3.atBottomCenterOf(emergency))<1
                &&byId.get(p.getUUID())==respawned&&displays.stream().allMatch(Entity::isRemoved)
                &&!SanctuaryCombatPractice.active(p)&&!SanctuaryCombatPractice.active(respawned),
                "Real PlayerList respawn replaces the dead owner at native spawn and retires transient facility objects");
            h.assertTrue(respawned.hasData(PrivateSystemVault.DATA)&&respawned.getData(PrivateSystemVault.DATA).equals(vault)
                &&respawned.hasData(PrivateSanctuary.RETURN)&&respawned.getData(PrivateSanctuary.RETURN).equals(checkpoint),
                "Actual copy-on-death preserves the original private vault and exact owner return checkpoint");
            h.assertTrue(PrivateSystemVault.open(respawned)&&respawned.containerMenu instanceof ChestMenu
                &&ItemStack.matches(respawned.containerMenu.getSlot(0).getItem(),originalStack),
                "The respawned native owner opens the same original worn stack without a duplicate or replacement");
            var after=(ChestMenu)respawned.containerMenu;
            h.assertTrue(!after.quickMoveStack(respawned,0).isEmpty()&&after.getSlot(0).getItem().isEmpty()
                &&respawned.getInventory().items.stream().filter(s->ItemStack.matches(s,originalStack)).mapToInt(ItemStack::getCount).sum()==1,
                "Native post-death withdrawal returns precisely one unchanged original");
            respawned.closeContainer();
        }finally{
            if(respawned!=null){
                SanctuaryFacilities.close(respawned);respawned.closeContainer();
                byId.remove(respawned.getUUID(),respawned);players.remove(respawned);respawned.discard();
            }
            SanctuaryFacilities.close(p);restore(home,changed);home.setDefaultSpawnPos(oldSpawn,oldAngle);advance(server,time);
            if(priorCooldown==null)cooldowns.remove(server);else cooldowns.put(server,priorCooldown);
        }
    }
    static void acknowledgeTravel(GameTestHelper h,ServerPlayer player)throws ReflectiveOperationException{
        // EmbeddedChannel transports do not run a LocalPlayer. Complete the
        // same native packet handshake an actual client performs, using the
        // connection's exact issued ID; do not clear dimension immunity itself.
        var pending=net.minecraft.server.network.ServerGamePacketListenerImpl.class.getDeclaredField("awaitingTeleport");
        pending.setAccessible(true);
        player.connection.handleAcceptTeleportPacket(new net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket(pending.getInt(player.connection)));
        h.assertTrue(!player.isChangingDimension(),"Actual matching native teleport acknowledgement releases dimension-transition immunity");
    }
    private static void advance(net.minecraft.server.MinecraftServer server,long time){server.getWorldData().overworldData().setGameTime(time);}
    private static void stance(ServerPlayer p,BlockPos feet){p.setPos(feet.getX()+.5,feet.getY(),feet.getZ()+.5);p.setDeltaMovement(Vec3.ZERO);p.setOnGround(true);}
    private static void safeStance(ServerLevel level,BlockPos feet,Map<BlockPos,BlockState> changed){
        set(level,feet.below(),Blocks.STONE.defaultBlockState(),changed);
        set(level,feet,Blocks.AIR.defaultBlockState(),changed);set(level,feet.above(),Blocks.AIR.defaultBlockState(),changed);
    }
    private static void set(ServerLevel level,BlockPos pos,BlockState state,Map<BlockPos,BlockState> changed){
        changed.putIfAbsent(pos.immutable(),level.getBlockState(pos));level.setBlock(pos,state,3);
    }
    private static void restore(ServerLevel level,Map<BlockPos,BlockState> changed){
        changed.forEach((pos,state)->level.setBlock(pos,state,3));changed.clear();
    }
}
