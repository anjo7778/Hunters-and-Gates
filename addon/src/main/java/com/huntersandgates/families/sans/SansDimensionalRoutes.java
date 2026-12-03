package com.huntersandgates.families.sans;

import com.huntersandgates.integration.EpicFightGuardBridge;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.mixin.SansShadowExchangeAccess;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.power.PowerCombat;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.solocraft.util.CooldownManager;
import net.solocraft.util.ShadowExchangeManager;

/** Native-owned discovered routes only. No location, job, shadow or native entitlement is created here. */
public final class SansDimensionalRoutes {
    public static final String ID="sans_dimensional_shortcut";
    private record Choice(int slot,String identity){}
    static final class Plan {
        private final UUID owner;private final Choice choice;private final CompoundTag anchor;
        private final ServerLevel origin,destination;private final BlockPos landing;
        private Plan(ServerPlayer owner,Choice choice,CompoundTag anchor,ServerLevel destination,BlockPos landing){
            this.owner=owner.getUUID();this.choice=choice;this.anchor=anchor.copy();this.origin=owner.serverLevel();
            this.destination=destination;this.landing=landing.immutable();
        }
    }
    private static final Map<ServerPlayer,Choice> CHOICES=new WeakHashMap<>();
    private static final Map<ServerPlayer,Long> PRESSURE=new WeakHashMap<>();
    private SansDimensionalRoutes(){}
    private static long now(ServerPlayer owner){return owner.server.getTickCount();}
    public static boolean nativeAuthorized(ServerPlayer owner){return owner!=null&&!owner.level().isClientSide&&SansShadowExchangeAccess.authorized(owner);}
    public static String unavailableReason(ServerPlayer owner){
        if(!nativeAuthorized(owner))return "Dimensional Shortcut requires an existing native Shadow Exchange route and its native Shadow Monarch permission. Soul Warden does not grant that permission.";
        if(SansShadowExchangeAccess.restricted(owner)||owner.level().dimension().equals(JudgmentHall.DIMENSION))return "Native route travel is unavailable in this dimension.";
        if(!CHOICES.containsKey(owner))return "Choose your discovered native anchor with /huntersans waypoint list and /huntersans waypoint select <1-7>.";
        if(!quiet(owner))return "Dimensional Shortcut requires ten seconds without hostile pressure.";
        if(CooldownManager.isOnCooldown(owner,"shadow_exchange"))return "Native Shadow Exchange is on cooldown.";
        return "The selected native anchor must remain loaded, safe and authorized throughout the stationary channel.";
    }
    public static List<String> list(ServerPlayer owner){
        if(!nativeAuthorized(owner))return List.of(unavailableReason(owner));
        var out=new ArrayList<String>();
        for(int slot=1;slot<=7;slot++){
            String display=ShadowExchangeManager.anchorDisplay(owner,slot);
            if(!display.isEmpty())out.add(slot+": "+display);
        }
        return out.isEmpty()?List.of("No discovered native Shadow Exchange anchor."):List.copyOf(out);
    }
    public static boolean select(ServerPlayer owner,int slot){
        if(!nativeAuthorized(owner)||slot<1||slot>7||!ShadowExchangeManager.hasAnchor(owner,slot))return false;
        var anchor=SansShadowExchangeAccess.anchor(owner,slot);if(anchor==null||anchor.getString("id").isBlank())return false;
        CHOICES.put(owner,new Choice(slot,anchor.getString("id")));
        // Begin observing a newly selected route immediately, including a
        // player who has not reached the next periodic pressure sample yet.
        quiet(owner);return true;
    }
    private static boolean restrictedTarget(ServerLevel level){
        String path=level.dimension().location().getPath();
        return level.dimension().equals(JudgmentHall.DIMENSION)||path.contains("dungeon")||path.contains("castle");
    }
    private static boolean ownerReady(ServerPlayer owner){
        return owner!=null&&owner.server.isSameThread()&&owner.isAlive()&&!owner.isRemoved()&&!owner.isSpectator()
                &&nativeAuthorized(owner)&&!owner.isPassenger()&&!owner.isVehicle()&&!owner.isSleeping()&&!owner.isUsingItem()
                &&!SansShadowExchangeAccess.restricted(owner)&&!owner.level().dimension().equals(JudgmentHall.DIMENSION)
                &&!PowerOperations.externalMotionBlocked(owner)&&!EpicFightGuardBridge.isActionLocked(owner)
                &&!com.huntersandgates.integration.ParCoolTraversalBridge.isActionLocked(owner)
                &&!CooldownManager.isOnCooldown(owner,"shadow_exchange")&&quiet(owner);
    }
    private static boolean loadedSearch(ServerLevel destination,BlockPos anchor){
        if(restrictedTarget(destination)||!destination.getWorldBorder().isWithinBounds(anchor)
                ||anchor.getY()<=destination.getMinBuildHeight()+1||anchor.getY()>=destination.getMaxBuildHeight()-2)return false;
        // The native search covers this exact finite neighbourhood. Check every
        // participating chunk before invoking its otherwise loading helper.
        for(int x=Math.floorDiv(anchor.getX()-4,16);x<=Math.floorDiv(anchor.getX()+4,16);x++)
            for(int z=Math.floorDiv(anchor.getZ()-4,16);z<=Math.floorDiv(anchor.getZ()+4,16);z++)
                if(!destination.hasChunk(x,z))return false;
        return true;
    }
    private static BlockPos landing(ServerPlayer owner,ServerLevel destination,CompoundTag anchor){
        var point=new BlockPos(anchor.getInt("x"),anchor.getInt("y"),anchor.getInt("z"));
        if(!loadedSearch(destination,point))return null;
        var found=SansShadowExchangeAccess.landing(destination,point);if(found==null||!destination.getWorldBorder().isWithinBounds(found))return null;
        var at=Vec3.atBottomCenterOf(found);var body=owner.getBoundingBox().move(at.subtract(owner.position()));
        return PowerCombat.isLoadedAndUnobstructed(destination,owner,body)&&!destination.containsAnyLiquid(body)
                &&destination.getEntitiesOfClass(LivingEntity.class,body,living->living!=owner&&living.isAlive()).isEmpty()?found:null;
    }
    static Plan plan(ServerPlayer owner){
        if(!ownerReady(owner))return null;var choice=CHOICES.get(owner);if(choice==null)return null;
        var anchor=SansShadowExchangeAccess.anchor(owner,choice.slot());
        if(anchor==null||!choice.identity().equals(anchor.getString("id")))return null;
        var destination=SansShadowExchangeAccess.target(owner,anchor);if(destination==null)return null;
        var point=landing(owner,destination,anchor);return point==null?null:new Plan(owner,choice,anchor,destination,point);
    }
    static boolean valid(ServerPlayer owner,Plan plan){
        if(plan==null||!ownerReady(owner)||!plan.owner.equals(owner.getUUID())||owner.serverLevel()!=plan.origin
                ||!Objects.equals(CHOICES.get(owner),plan.choice))return false;
        var current=SansShadowExchangeAccess.anchor(owner,plan.choice.slot());
        return current!=null&&plan.anchor.equals(current)&&SansShadowExchangeAccess.target(owner,current)==plan.destination
                &&plan.landing.equals(landing(owner,plan.destination,current));
    }
    static boolean complete(ServerPlayer owner,Plan plan,SansDimensionalShortcut source){
        if(source==null||source.controllerAge()<60||!source.ownedBy(owner)||!source.fundedActive()||!source.leaseValid()
                ||!source.ownsPlan(plan)||!valid(owner,plan))return false;
        // Preserve the native clock and native one-use anchor semantics. The
        // called owner rechecks the current vessel and exact anchor identity.
        CooldownManager.set(owner,"shadow_exchange",80);
        SansShadowExchangeAccess.complete(owner,plan.choice.slot(),plan.choice.identity());
        boolean moved=owner.serverLevel()==plan.destination&&owner.position().distanceToSqr(Vec3.atBottomCenterOf(plan.landing))<.01;
        if(moved)CHOICES.remove(owner,plan.choice);
        return moved;
    }
    private static boolean quiet(ServerPlayer owner){
        long now=now(owner);PRESSURE.putIfAbsent(owner,now);
        if(!PowerTargets.hostiles(owner,24,1).isEmpty())PRESSURE.put(owner,now);
        long last=PRESSURE.get(owner);return now>=last&&now-last>=200;
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event){
        if(!(event.getEntity() instanceof ServerPlayer owner)||!SansPassiveRules.awakened(owner))return;
        if(owner.server.getTickCount()%10==0)quiet(owner);
    }
    @SubscribeEvent public static void pressure(LivingIncomingDamageEvent event){
        if(event.isCanceled()||event.getAmount()<=0)return;
        if(event.getEntity() instanceof ServerPlayer owner&&SansPassiveRules.awakened(owner))PRESSURE.put(owner,now(owner));
        if(event.getSource().getEntity() instanceof ServerPlayer owner&&SansPassiveRules.awakened(owner)
                &&NativeHunterAccess.isValidTarget(owner,event.getEntity()))PRESSURE.put(owner,now(owner));
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event){
        if(event.getEntity() instanceof ServerPlayer owner){CHOICES.remove(owner);PRESSURE.remove(owner);}
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){CHOICES.clear();PRESSURE.clear();}
}
