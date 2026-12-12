package com.huntersandgates.families.sans;

import com.huntersandgates.HuntersGates;
import com.mojang.serialization.Codec;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Journal the real return location before any cross-dimension teleport. */
final class JudgmentReturnStore {
    private static final DeferredRegister<AttachmentType<?>> TYPES=DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES,HuntersGates.ID);
    private static final Supplier<AttachmentType<CompoundTag>> RETURN=TYPES.register("sans_judgment_return",
            ()->AttachmentType.builder(()->new CompoundTag()).serialize(CompoundTag.CODEC).copyOnDeath().build());
    private JudgmentReturnStore(){}
    static void register(IEventBus bus){TYPES.register(bus);}
    static boolean journal(ServerPlayer p){
        if(p.hasData(RETURN)||p.level().dimension().equals(JudgmentHall.DIMENSION)||p.isPassenger())return false;
        var tag=new CompoundTag();tag.putUUID("owner",p.getUUID());tag.putString("dimension",p.level().dimension().location().toString());
        tag.putDouble("x",p.getX());tag.putDouble("y",p.getY());tag.putDouble("z",p.getZ());
        tag.putFloat("yaw",p.getYRot());tag.putFloat("pitch",p.getXRot());p.setData(RETURN,tag);return true;
    }
    static boolean pending(ServerPlayer p){return p.hasData(RETURN);}
    /** Read the complete existing record without creating a missing attachment
     * or exposing its mutable owner. No migration or recovery is performed. */
    static java.util.Optional<CompoundTag> rangedSnapshot(ServerPlayer p){
        if(p==null||p.getServer()==null||!p.getServer().isSameThread())
            throw new IllegalStateException("Native return journal reads require the owning server thread");
        return p.hasData(RETURN)?java.util.Optional.of(p.getData(RETURN).copy()):java.util.Optional.empty();
    }
    static boolean recover(ServerPlayer p){
        if(p==null||p.getServer()==null||!p.getServer().isSameThread()||!p.isAlive())return false;
        // The existing login/logout/respawn/tick paths also reach this owner.
        // Preserve unknown/foreign journals in adopted or quarantined worlds
        // before the legacy outside-hall branch could remove the attachment.
        if(p.hasData(RETURN)&&RangedLegacyHallCustody.protectUnknownRecords(p)
                &&!RangedLegacyHallCustody.validRecord(p,p.getData(RETURN)))return false;
        if(!p.level().dimension().equals(JudgmentHall.DIMENSION)){
            // A native death/respawn or other legitimate exit stays where it put the player.
            p.removeData(RETURN);return true;
        }
        ServerLevel destination=null;Vec3 location=null;float yaw=p.getYRot(),pitch=p.getXRot();
        if(p.hasData(RETURN)){
            var tag=p.getData(RETURN);
            try{
                var dim=ResourceKey.create(Registries.DIMENSION,ResourceLocation.parse(tag.getString("dimension")));
                if(tag.hasUUID("owner")&&tag.getUUID("owner").equals(p.getUUID())&&!dim.equals(JudgmentHall.DIMENSION)){
                    destination=p.getServer().getLevel(dim);
                    var saved=new Vec3(tag.getDouble("x"),tag.getDouble("y"),tag.getDouble("z"));
                    if(destination!=null&&safe(destination,p,saved)){location=saved;yaw=tag.getFloat("yaw");pitch=tag.getFloat("pitch");}
                }
            }catch(RuntimeException invalid){location=null;}
        }
        if(location==null){
            destination=p.getServer().overworld();var spawn=destination.getSharedSpawnPos();
            for(int y=0;y<=8&&location==null;y++)for(int dx=-2;dx<=2&&location==null;dx++)for(int dz=-2;dz<=2&&location==null;dz++){
                var pos=new Vec3(spawn.getX()+dx+.5,spawn.getY()+y,spawn.getZ()+dz+.5);
                if(safe(destination,p,pos))location=pos;
            }
        }
        if(location==null)return false; // retain the journal and retry, never teleport into solid terrain
        if(!Float.isFinite(yaw))yaw=0;if(!Float.isFinite(pitch))pitch=0;
        p.stopRiding();p.teleportTo(destination,location.x,location.y,location.z,yaw,pitch);
        if(p.level()==destination){p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;p.removeData(RETURN);return true;}
        return false;
    }
    private static boolean safe(ServerLevel level,ServerPlayer p,Vec3 at){
        if(!Double.isFinite(at.lengthSqr())||Math.abs(at.x)>29_999_000||Math.abs(at.z)>29_999_000
                ||at.y<level.getMinBuildHeight()+1||at.y>level.getMaxBuildHeight()-3)return false;
        var feet=BlockPos.containing(at);if(!level.getWorldBorder().isWithinBounds(feet))return false;
        level.getChunkAt(feet);
        var box=p.getBoundingBox().move(at.subtract(p.position()));
        return level.noCollision(p,box)&&!level.containsAnyLiquid(box)
                &&level.getBlockState(feet.below()).isFaceSturdy(level,feet.below(),Direction.UP);
    }
}
