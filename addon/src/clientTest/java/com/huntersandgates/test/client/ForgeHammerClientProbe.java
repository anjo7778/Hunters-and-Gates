package com.huntersandgates.test.client;

import com.huntersandgates.client.ForgeHammerRenderer;
import com.huntersandgates.entity.ForgeHammerEntity;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.solocraft.entity.HunterEntity;
import net.solocraft.init.SololevelingModEntities;

/** Disposable rendered fixture for the actual networked cosmetic visual.
 * Uses the real visual admission boundary and ordinary elapsed ticks, not
 * ForgePresentation's economic admission or production transaction. */
public final class ForgeHammerClientProbe {
    private static final BlockPos ANVIL=new BlockPos(0,81,4);
    private static final int MAX_ATTEMPTS=30;
    private static volatile UUID actorId;
    private static volatile boolean active;
    private static BlockState oldAnvil;
    private static ItemStack originalHand;
    private static int attempts;
    private static long next;
    private static Map<String,Object> evidence=Map.of();
    private ForgeHammerClientProbe(){}
    public static void prepare(ServerPlayer p){
        var level=p.serverLevel();
        require(!active&&level.hasChunkAt(ANVIL)&&level.getBlockEntity(ANVIL)==null
                &&level.getBlockState(ANVIL.below()).isFaceSturdy(level,ANVIL.below(),net.minecraft.core.Direction.UP),
                "Forge visual fixture requires loaded supported empty workstation cell");
        oldAnvil=level.getBlockState(ANVIL);
        level.setBlock(ANVIL,Blocks.ANVIL.defaultBlockState(),3);
        require(level.getBlockState(ANVIL).is(Blocks.ANVIL),"Original workstation block must be installed");
        var body=(HunterEntity)SololevelingModEntities.HUNTER.get().create(level);
        require(body!=null,"Native smith render fixture unavailable");
        body.setPos(2.5,81,4.5);body.setYRot(90);body.setYHeadRot(90);body.setYBodyRot(90);
        body.setNoAi(true);body.setNoGravity(true);body.setPersistenceRequired();
        require(level.addFreshEntity(body),"Cannot load original native smith body");
        originalHand=body.getMainHandItem().copy();
        actorId=body.getUUID();attempts=0;next=level.getGameTime()+5;active=true;
    }
    public static void watch(){require(actorId!=null,"Missing native smith identity");ForgeHammerRenderer.watch(actorId);}
    public static void stopWatching(){ForgeHammerRenderer.watch(null);}
    public static void serverTick(ServerPlayer p){
        if(!active||attempts>=MAX_ATTEMPTS)return;
        var level=p.serverLevel();long now=level.getGameTime();
        if(now<next)return;
        next=now+18;
        if(!(level.getEntity(actorId) instanceof HunterEntity body)||!body.isAlive())return;
        attempts++;
        var visual=ForgeHammerEntity.begin(body,ANVIL,()->active&&level.getEntity(body.getUUID())==body
                &&body.isAlive()&&body.getTarget()==null&&level.hasChunkAt(ANVIL)
                &&level.getBlockState(ANVIL).is(Blocks.ANVIL));
        if(visual!=null)body.swing(net.minecraft.world.InteractionHand.MAIN_HAND,true);
    }
    public static boolean frameReady(Minecraft mc,String name){
        var f=ForgeHammerRenderer.currentFrame();
        if(f==null||!f.actor().equals(actorId)||!f.anvil().equals(ANVIL)||mc.level==null
                ||mc.options.getCameraType()!=CameraType.FIRST_PERSON||!mc.level.getBlockState(ANVIL).is(Blocks.ANVIL))return false;
        var camera=mc.gameRenderer.getMainCamera();
        var delta=Vec3.atCenterOf(ANVIL).subtract(camera.getPosition());
        var look=camera.getLookVector();
        if(delta.length()<2||delta.length()>8||delta.normalize().dot(new Vec3(look.x(),look.y(),look.z()))<.85)return false;
        return switch(name){
            case "phase7_forge_raised" -> f.age()<=2&&f.angle()<=30;
            case "phase7_forge_impact" -> f.age()==ForgeHammerEntity.IMPACT_TICK&&f.angle()>=72;
            case "phase7_forge_recovery" -> f.age()>=7&&f.age()<ForgeHammerEntity.LIFETIME&&f.angle()<45;
            default -> false;
        };
    }
    public static Map<String,Object> frameEvidence(){
        var f=ForgeHammerRenderer.currentFrame();
        require(f!=null,"Current forge mesh submission missing");
        return Map.of("actor_uuid",f.actor().toString(),"hammer_uuid",f.hammer().toString(),
                "anvil",List.of(f.anvil().getX(),f.anvil().getY(),f.anvil().getZ()),
                "age",f.age(),"partial",f.partial(),"angle",f.angle(),"mesh_submitted",true);
    }
    public static void finish(ServerPlayer p){
        var level=p.serverLevel();active=false;
        require(level.getEntity(actorId) instanceof HunterEntity,"Original render actor vanished");
        var body=(HunterEntity)level.getEntity(actorId);
        require(ItemStack.matches(originalHand,body.getMainHandItem())&&level.getBlockState(ANVIL).is(Blocks.ANVIL),
                "Cosmetic strike altered original hand or workstation");
        level.getEntitiesOfClass(ForgeHammerEntity.class,body.getBoundingBox().inflate(8),h->h.ownedBy(body))
                .forEach(ForgeHammerEntity::discard);
        body.discard();level.setBlock(ANVIL,oldAnvil,3);
        require(level.getBlockState(ANVIL).equals(oldAnvil),"Original workstation cell was not restored");
        evidence=Map.of("scope","controlled_native_visual_only","actor_uuid",actorId.toString(),
                "anvil",List.of(ANVIL.getX(),ANVIL.getY(),ANVIL.getZ()),
                "attempts",attempts,"original_item_retained",true,"fixture_cleaned",true);
    }
    public static Map<String,Object> evidence(){return evidence;}
    private static void require(boolean value,String message){if(!value)throw new IllegalStateException(message);}
}
