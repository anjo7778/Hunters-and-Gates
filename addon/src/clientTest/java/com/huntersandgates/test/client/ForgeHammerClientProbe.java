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
    private static volatile int actorNetworkId;
    private static volatile UUID completedStrike;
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
        body.setPos(1.5,81,4.5);body.setYRot(90);body.setYHeadRot(90);body.setYBodyRot(90);
        body.setNoAi(true);body.setNoGravity(true);body.setPersistenceRequired();
        var original=new ItemStack(net.minecraft.world.item.Items.IRON_SWORD);
        original.setDamageValue(7);original.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                net.minecraft.network.chat.Component.literal("Original forge display custody"));
        body.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,original);
        require(level.addFreshEntity(body),"Cannot load original native smith body");
        originalHand=body.getMainHandItem().copy();
        actorId=body.getUUID();actorNetworkId=body.getId();completedStrike=null;attempts=0;next=level.getGameTime()+5;active=true;
    }
    public static void watch(){require(actorId!=null,"Missing native smith identity");ForgeHammerRenderer.watch(actorId);}
    public static void stopWatching(){ForgeHammerRenderer.watch(null);}
    /** A missing draw supplies no native lifetime or phase-expiry evidence. */
    public static ForgeHammerRenderer.Frame observedFrame(){
        var frame=ForgeHammerRenderer.currentFrame();
        return frame!=null&&frame.actor().equals(actorId)&&frame.anvil().equals(ANVIL)?frame:null;
    }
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
        var original=mc.level.getEntity(actorNetworkId);
        if(!(original instanceof HunterEntity body)||!body.getUUID().equals(actorId)
                ||!ItemStack.matches(originalHand,body.getMainHandItem())
                ||!(f.attachment().equals("native_humanoid")||f.attachment().equals("epic_fight_tool_joint"))
                ||f.palmOffset()<0||f.palmOffset()>.14)return false;
        var camera=mc.gameRenderer.getMainCamera();
        var delta=Vec3.atCenterOf(ANVIL).subtract(camera.getPosition());
        var look=camera.getLookVector();
        if(delta.length()<2||delta.length()>8||delta.normalize().dot(new Vec3(look.x(),look.y(),look.z()))<.85)return false;
        return switch(name){
            case "phase7_forge_raised" -> f.age()<=2&&f.angle()<=10;
            case "phase7_forge_impact" -> f.age()==ForgeHammerEntity.IMPACT_TICK&&f.angle()>=30;
            case "phase7_forge_recovery" -> f.age()>=7&&f.age()<ForgeHammerEntity.LIFETIME&&f.angle()<10;
            default -> false;
        };
    }
    /** The capture sequence retains this exact rendered witness before framebuffer readback. */
    public static Map<String,Object> frameEvidence(ForgeHammerRenderer.Frame f){
        require(f!=null,"Current forge mesh submission missing");
        return Map.ofEntries(Map.entry("actor_uuid",f.actor().toString()),Map.entry("hammer_uuid",f.hammer().toString()),
                Map.entry("anvil",List.of(f.anvil().getX(),f.anvil().getY(),f.anvil().getZ())),
                Map.entry("age",f.age()),Map.entry("partial",f.partial()),Map.entry("angle",f.angle()),Map.entry("mesh_submitted",true),
                Map.entry("attachment",f.attachment()),Map.entry("joint",f.joint()),Map.entry("palm_offset",f.palmOffset()),
                Map.entry("original_held_item_retained",true));
    }
    /** Called only after all three same-strike images and their exact receipts are published. */
    public static void completeStrike(UUID strike){
        require(active&&strike!=null&&completedStrike==null,"One complete actual forge strike must be published exactly once");
        completedStrike=strike;
    }
    public static void finish(ServerPlayer p){
        var level=p.serverLevel();active=false;
        require(completedStrike!=null,"All three original frames must observe one complete actual strike");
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
                "attempts",attempts,"original_item_retained",true,"fixture_cleaned",true,
                "completed_strike_uuid",completedStrike.toString(),"original_hand_item","minecraft:iron_sword");
    }
    public static Map<String,Object> evidence(){return evidence;}
    private static void require(boolean value,String message){if(!value)throw new IllegalStateException(message);}
}
