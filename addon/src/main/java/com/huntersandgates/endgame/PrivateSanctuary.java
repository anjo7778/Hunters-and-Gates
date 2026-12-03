package com.huntersandgates.endgame;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.integration.NativeActionCastGate;
import com.huntersandgates.citylife.TrainingService;
import com.huntersandgates.platform.PowerOperations;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Private native-dimension residence with bounded practice; no gate escape,
 * progression rewards or world-resource generation. */
public final class PrivateSanctuary {
    public static final int UNLOCK_LEVEL=200;
    public static final ResourceKey<Level> DIMENSION=ResourceKey.create(Registries.DIMENSION,
        ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"system_sanctuary"));
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS=
        DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES,HuntersGates.ID);
    public static final Supplier<AttachmentType<CompoundTag>> RETURN=ATTACHMENTS.register("sanctuary_return",
        ()->AttachmentType.builder(() -> new CompoundTag()).serialize(CompoundTag.CODEC).copyOnDeath().build());
    private static final Map<MinecraftServer,Long> NEXT_PREPARE=new WeakHashMap<>();
    private static final ThreadLocal<ServerPlayer> TRAVEL=new ThreadLocal<>();
    private PrivateSanctuary(){}
    public static boolean isSanctuary(Level level){return level!=null&&level.dimension().equals(DIMENSION);}
    public record ReturnPoint(UUID owner,int plot,double x,double y,double z,float yaw,float pitch){
        public ReturnPoint{
            Objects.requireNonNull(owner);
            if(plot<0||plot>=SanctuaryLedger.MAX_PLOTS||!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z)
                ||Math.abs(x)>29_999_984||Math.abs(z)>29_999_984||y<-2048||y>2047
                ||!Float.isFinite(yaw)||!Float.isFinite(pitch))throw new IllegalArgumentException("Invalid sanctuary checkpoint");
        }
        public CompoundTag save(){
            var tag=new CompoundTag();tag.putInt("schema",1);tag.putUUID("owner",owner);tag.putInt("plot",plot);
            tag.putDouble("x",x);tag.putDouble("y",y);tag.putDouble("z",z);
            tag.putFloat("yaw",yaw);tag.putFloat("pitch",pitch);return tag;
        }
        public static Optional<ReturnPoint> load(CompoundTag tag,UUID owner){
            try{
                if(tag==null||owner==null||!tag.contains("schema",Tag.TAG_INT)||tag.getInt("schema")!=1
                    ||!tag.hasUUID("owner")||!owner.equals(tag.getUUID("owner"))||!tag.contains("plot",Tag.TAG_INT)
                    ||!tag.contains("x",Tag.TAG_DOUBLE)||!tag.contains("y",Tag.TAG_DOUBLE)||!tag.contains("z",Tag.TAG_DOUBLE)
                    ||!tag.contains("yaw",Tag.TAG_FLOAT)||!tag.contains("pitch",Tag.TAG_FLOAT))return Optional.empty();
                return Optional.of(new ReturnPoint(owner,tag.getInt("plot"),tag.getDouble("x"),tag.getDouble("y"),
                    tag.getDouble("z"),tag.getFloat("yaw"),tag.getFloat("pitch")));
            }catch(RuntimeException invalid){return Optional.empty();}
        }
    }
    private static Optional<ReturnPoint> checkpoint(ServerPlayer player){
        return player.hasData(RETURN)?ReturnPoint.load(player.getData(RETURN),player.getUUID()):Optional.empty();
    }
    private static Optional<SanctuaryLedger.Plot> authorizedPlot(ServerPlayer player){
        if(!PrivateSystemArchive.eligible(player)||NativeHunterAccess.level(player)<UNLOCK_LEVEL)return Optional.empty();
        var saved=checkpoint(player).orElse(null);
        if(saved==null)return Optional.empty();
        return SanctuaryLedger.get(player.getServer()).plot(player.getUUID()).filter(p->p.index()==saved.plot());
    }
    /** Owner-only physical facilities must additionally verify current loaded signature and presence. */
    static Optional<SanctuaryLedger.Plot> facilitiesPlot(ServerPlayer p){
        if(p==null||!isSanctuary(p.level()))return Optional.empty();
        return authorizedPlot(p).filter(plot->plot.contains(p.getX(),p.getY(),p.getZ())
            &&SanctuaryLayout.signatureMatches(p.serverLevel(),plot));
    }
    private static boolean outsideDanger(ServerPlayer p){
        var tag=p.getPersistentData();
        return p.serverLevel().dimension().equals(Level.OVERWORLD)&&!NativeHunterAccess.isInDungeon(p)
            &&!tag.hasUUID("hs_active_gate")&&!tag.getBoolean("hs_gate_entry_pending")
            &&tag.getString("slr_dungeon_instance").isBlank()
            &&(!ModList.get().isLoaded("hunter_society")||!TrainingService.active(p))
            &&!p.isPassenger()&&!p.isVehicle()&&p.onGround()
            &&!p.isInWater()&&!p.isOnFire()&&p.getLastDamageSource()==null
            &&p.getActiveEffects().stream().noneMatch(e->!e.getEffect().value().isBeneficial())
            &&!PowerOperations.phasing(p)&&!PowerOperations.suppressed(p)&&NativeActionCastGate.reason(p)==null;
    }
    private static boolean safe(ServerLevel level,ServerPlayer player,Vec3 feet){
        BlockPos pos=BlockPos.containing(feet);
        if(level.isOutsideBuildHeight(pos)||level.isOutsideBuildHeight(pos.above())
            ||!level.getWorldBorder().isWithinBounds(pos)
            ||!level.hasChunkAt(pos)||!level.hasChunkAt(pos.below())
            ||!level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),Direction.UP)
            ||!level.getFluidState(pos).isEmpty()||!level.getFluidState(pos.above()).isEmpty())return false;
        var floor=level.getBlockState(pos.below());
        if(floor.is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK)||floor.is(net.minecraft.world.level.block.Blocks.CACTUS)
            ||floor.is(net.minecraft.world.level.block.Blocks.CAMPFIRE)||floor.is(net.minecraft.world.level.block.Blocks.SOUL_CAMPFIRE)
            ||floor.is(net.minecraft.world.level.block.Blocks.POWDER_SNOW))return false;
        return level.noCollision(player,new AABB(feet.x-.3,feet.y,feet.z-.3,feet.x+.3,feet.y+1.8,feet.z+.3));
    }
    private static boolean move(ServerPlayer player,ServerLevel level,Vec3 feet,float yaw,float pitch){
        if(TRAVEL.get()!=null||!safe(level,player,feet))return false;
        player.closeContainer();
        TRAVEL.set(player);
        try{
            player.teleportTo(level,feet.x,feet.y,feet.z,yaw,pitch);
            if(player.serverLevel()!=level||player.position().distanceToSqr(feet)>1)return false;
            player.fallDistance=0;player.setDeltaMovement(Vec3.ZERO);return true;
        }finally{TRAVEL.remove();}
    }
    /** Explicit player command is the only allocator. Entry is never a native gate escape. */
    public static boolean enter(ServerPlayer player){
        if(!PrivateSystemArchive.eligible(player)||NativeHunterAccess.level(player)<UNLOCK_LEVEL
            ||!outsideDanger(player)||!safe(player.serverLevel(),player,player.position()))return false;
        var server=player.getServer();var level=server.getLevel(DIMENSION);
        if(level==null)return false;
        long now=server.overworld().getGameTime();
        if(now<NEXT_PREPARE.getOrDefault(server,Long.MIN_VALUE))return false;
        NEXT_PREPARE.put(server,now+20);
        // An unreadable/foreign checkpoint is never replaced.
        if(player.hasData(RETURN)&&!player.getData(RETURN).isEmpty()&&checkpoint(player).isEmpty())return false;
        var ledger=SanctuaryLedger.get(server);
        var plot=ledger.allocate(player.getUUID()).orElse(null);
        if(plot==null||!SanctuaryLayout.prepare(level,plot))return false;
        Vec3 destination=Vec3.atBottomCenterOf(SanctuaryLayout.landing(plot));
        if(!safe(level,player,destination))return false;
        var origin=new ReturnPoint(player.getUUID(),plot.index(),player.getX(),player.getY(),player.getZ(),player.getYRot(),player.getXRot());
        player.setData(RETURN,origin.save()); // Retain the return before the native dimension move.
        if(!move(player,level,destination,0,0))return false;
        player.sendSystemMessage(Component.literal("[System] Your sanctuary. Use /huntersystem sanctuary return to leave."));
        return true;
    }
    private static Optional<Vec3> nearbySafe(ServerLevel level,ServerPlayer player,Vec3 origin){
        if(safe(level,player,origin))return Optional.of(origin);
        var base=BlockPos.containing(origin);
        for(int radius=1;radius<=4;radius++)for(int dx=-radius;dx<=radius;dx++)for(int dz=-radius;dz<=radius;dz++){
            if(Math.max(Math.abs(dx),Math.abs(dz))!=radius)continue;
            for(int dy:new int[]{0,1,-1,2,-2}){
                var candidate=Vec3.atBottomCenterOf(base.offset(dx,dy,dz));
                if(safe(level,player,candidate))return Optional.of(candidate);
            }
        }
        return Optional.empty();
    }
    /** Return is not gated by System eligibility: lost access must not trap an owner.
     * Explicit travel may load the original known chunk; no background chunk tickets. */
    public static boolean leave(ServerPlayer player){
        if(player==null||player.getServer()==null||!player.getServer().isSameThread()||!player.isAlive()
            ||!isSanctuary(player.level()))return false;
        var overworld=player.getServer().overworld();
        var point=checkpoint(player).orElse(null);
        if(point==null)return emergencyExit(player);
        Vec3 origin=new Vec3(point.x(),point.y(),point.z());
        var base=BlockPos.containing(origin);
        if(!overworld.getWorldBorder().isWithinBounds(base)||overworld.isOutsideBuildHeight(base))return emergencyExit(player);
        overworld.getChunk(base.getX()>>4,base.getZ()>>4);
        var destination=nearbySafe(overworld,player,origin).orElse(null);
        if(destination==null){
            player.sendSystemMessage(Component.literal("[System] Original return area is obstructed. Use sanctuary emergency_return if it cannot be recovered."));
            return false;
        }
        if(!move(player,overworld,destination,point.yaw(),point.pitch()))return false;
        player.removeData(RETURN);return true;
    }
    /** If the original destination truly is unavailable, native overworld spawn is the
     * recovery destination; never an arbitrary selected coordinate or native gate bypass. */
    public static boolean emergencyExit(ServerPlayer player){
        if(player==null||player.getServer()==null||!player.getServer().isSameThread()
            ||!player.isAlive()||!isSanctuary(player.level()))return false;
        var overworld=player.getServer().overworld();
        var point=checkpoint(player).orElse(null);
        if(point!=null){
            var pos=BlockPos.containing(point.x(),point.y(),point.z());
            if(overworld.getWorldBorder().isWithinBounds(pos)&&!overworld.isOutsideBuildHeight(pos)){
                overworld.getChunk(pos.getX()>>4,pos.getZ()>>4);
                if(nearbySafe(overworld,player,new Vec3(point.x(),point.y(),point.z())).isPresent())return leave(player);
            }
        }
        var spawn=overworld.getSharedSpawnPos();
        overworld.getChunk(spawn.getX()>>4,spawn.getZ()>>4);
        var destination=nearbySafe(overworld,player,Vec3.atBottomCenterOf(spawn)).orElse(null);
        if(destination==null||!move(player,overworld,destination,0,0))return false;
        // Preserve malformed data for operator recovery rather than replacing it.
        if(point!=null)player.removeData(RETURN);
        return true;
    }
    static LiteralArgumentBuilder<CommandSourceStack> commands(){
        return Commands.literal("sanctuary")
            .executes(c->{var p=c.getSource().getPlayerOrException();p.sendSystemMessage(Component.literal(
                "[System] Sanctuary unlock: native System and level "+UNLOCK_LEVEL+". /huntersystem sanctuary enter | return | emergency_return"));return 1;})
            .then(Commands.literal("enter").executes(c->{var p=c.getSource().getPlayerOrException();if(enter(p))return 1;
                p.sendSystemMessage(Component.literal("[System] Sanctuary entry denied. Require native level, System access, safe Overworld location and available plot."));return 0;}))
            .then(Commands.literal("return").executes(c->leave(c.getSource().getPlayerOrException())?1:0))
            .then(Commands.literal("emergency_return").executes(c->emergencyExit(c.getSource().getPlayerOrException())?1:0))
            .then(SanctuaryFacilities.commands());
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void travel(EntityTravelToDimensionEvent event){
        if(!isSanctuary(event.getEntity().level())&&!event.getDimension().equals(DIMENSION))return;
        if(event.getEntity()!=TRAVEL.get())event.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void join(EntityJoinLevelEvent event){
        if(isSanctuary(event.getLevel())&&event.getLevel() instanceof ServerLevel
                &&!(event.getEntity() instanceof ServerPlayer)&&!(event.getEntity() instanceof ItemEntity)
                &&!SanctuaryFacilities.admittingDisplay(event.getEntity())
                &&!SanctuaryCombatPractice.admitting(event.getEntity()))event.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void blockBreak(BlockEvent.BreakEvent event){
        if(event.getLevel() instanceof ServerLevel level&&isSanctuary(level))event.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void blockPlace(BlockEvent.EntityPlaceEvent event){
        if(event.getLevel() instanceof ServerLevel level&&isSanctuary(level))event.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void interact(PlayerInteractEvent.RightClickBlock event){
        if(event.getEntity() instanceof ServerPlayer p&&isSanctuary(p.level())){
            event.setCanceled(true);
            if(event.getHand()==net.minecraft.world.InteractionHand.MAIN_HAND)SanctuaryFacilities.interact(p,event.getPos());
        }
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void use(PlayerInteractEvent.RightClickItem event){
        if(event.getEntity() instanceof ServerPlayer p&&isSanctuary(p.level())
                &&!event.getItemStack().has(net.minecraft.core.component.DataComponents.FOOD))event.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void explosion(ExplosionEvent.Detonate event){
        if(event.getLevel() instanceof ServerLevel level&&isSanctuary(level)){
            event.getAffectedBlocks().clear();event.getAffectedEntities().clear();
        }
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void incoming(LivingIncomingDamageEvent event){
        if(isSanctuary(event.getEntity().level())&&event.getSource().getEntity()!=null
                &&!SanctuaryCombatPractice.allowsMelee(event.getEntity(),event.getSource()))event.setCanceled(true);
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event){
        if(!(event.getEntity() instanceof ServerPlayer player)||!isSanctuary(player.level())||TRAVEL.get()==player)return;
        var plot=authorizedPlot(player).orElse(null);
        if(plot==null){
            SanctuaryFacilities.close(player);
            if(Math.floorMod((long)player.tickCount+player.getId(),40)==0)emergencyExit(player);
            return;
        }
        // Native reconnect can expose the owner before all four marker chunks.
        // Keep every facility closed until the complete signature is available;
        // loaded wrong markers still reject at the existing recovery poll.
        var signature=SanctuaryLayout.signature(player.serverLevel(),plot);
        if(signature!=SanctuaryLayout.Signature.MATCH){
            SanctuaryFacilities.close(player);
            if(signature==SanctuaryLayout.Signature.MISMATCH
                    &&Math.floorMod((long)player.tickCount+player.getId(),40)==0){
                emergencyExit(player);return;
            }
        }
        if(!plot.contains(player.getX(),player.getY(),player.getZ())){
            SanctuaryFacilities.close(player);
            var destination=Vec3.atBottomCenterOf(SanctuaryLayout.landing(plot));
            if(safe(player.serverLevel(),player,destination)){
                player.connection.teleport(destination.x,destination.y,destination.z,0,0);
                player.fallDistance=0;player.setDeltaMovement(Vec3.ZERO);
            }else if(Math.floorMod((long)player.tickCount+player.getId(),40)==0)emergencyExit(player);
        }else if(signature==SanctuaryLayout.Signature.MATCH)SanctuaryFacilities.tick(player,plot);
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){NEXT_PREPARE.remove(event.getServer());}
}
