package com.huntersandgates.families.sans;

import java.util.Optional;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Guarded use of the ORIGINAL legacy return owner. No actor migration,
 * checkpoint archive, backup, new trial certificate or readiness is granted.
 * The future migration owner must durably retain its complete offline backup
 * and original journal/checkpoint archive before calling recover. Staged only. */
public final class RangedLegacyHallCustody {
    public enum Status { NONE,VALID,QUARANTINED }
    public enum Recovery { RECOVERED,PENDING,QUARANTINED,STALE }
    public static final class Snapshot {
        private final ServerPlayer owner;
        private final ServerLevel world;
        private final int tick;
        private final CompoundTag original;
        private final Status status;
        private Snapshot(ServerPlayer owner,CompoundTag original,Status status){
            this.owner=owner;world=owner.serverLevel();tick=owner.server.getTickCount();
            this.original=original==null?null:original.copy();this.status=status;
        }
        public Status status(){return status;}
        /** Full original content for the migration owner's archive. Editing
         * this returned copy cannot edit the native journal or this snapshot. */
        public Optional<CompoundTag> original(){return original==null?Optional.empty():Optional.of(original.copy());}
        public boolean current(){
            if(!validBody(owner)||owner.level()!=world||owner.server.getTickCount()!=tick)return false;
            var live=JudgmentReturnStore.rangedSnapshot(owner).orElse(null);
            return java.util.Objects.equals(original,live);
        }
    }
    private static final Set<String> KEYS=Set.of("owner","dimension","x","y","z","yaw","pitch");
    private RangedLegacyHallCustody(){}
    private static boolean validBody(ServerPlayer owner){
        return owner!=null&&owner.getServer()!=null&&owner.server.isSameThread()&&owner.isAlive()&&!owner.isRemoved()
                &&owner.server.getPlayerList().getPlayer(owner.getUUID())==owner
                &&owner.serverLevel().getEntity(owner.getUUID())==owner;
    }
    public static Snapshot inspect(ServerPlayer owner){
        if(!validBody(owner))throw new IllegalArgumentException("Original live registered native player body required");
        var original=JudgmentReturnStore.rangedSnapshot(owner).orElse(null);
        var status=original==null?(owner.level().dimension().equals(JudgmentHall.DIMENSION)?Status.QUARANTINED:Status.NONE)
                :validRecord(owner,original)?Status.VALID:Status.QUARANTINED;
        return new Snapshot(owner,original,status);
    }
    static boolean protectUnknownRecords(ServerPlayer owner){
        return !com.huntersandgates.policy.PowerPolicyServer.healthy(owner.server)
                ||com.huntersandgates.policy.PowerPolicyServer.sansRangedVersion(owner.server)>0;
    }
    static boolean validRecord(ServerPlayer owner,CompoundTag raw){
        if(!raw.getAllKeys().equals(KEYS)||!raw.hasUUID("owner")||!raw.getUUID("owner").equals(owner.getUUID())
                ||!raw.contains("dimension",Tag.TAG_STRING)||!raw.contains("x",Tag.TAG_DOUBLE)
                ||!raw.contains("y",Tag.TAG_DOUBLE)||!raw.contains("z",Tag.TAG_DOUBLE)
                ||!raw.contains("yaw",Tag.TAG_FLOAT)||!raw.contains("pitch",Tag.TAG_FLOAT))return false;
        var dimension=ResourceLocation.tryParse(raw.getString("dimension"));
        if(dimension==null||!dimension.toString().equals(raw.getString("dimension"))
                ||dimension.equals(JudgmentHall.DIMENSION.location()))return false;
        for(String axis:new String[]{"x","y","z"}){
            double coordinate=raw.getDouble(axis);
            if(!Double.isFinite(coordinate)||Math.abs(coordinate)>30_000_000)return false;
        }
        // Preserve legitimate finite flight/rotation histories. The original
        // native return owner still decides safe terrain/fallback; this reader
        // neither clamps coordinates nor synthesizes a replacement journal.
        return Float.isFinite(raw.getFloat("yaw"))&&Float.isFinite(raw.getFloat("pitch"));
    }
    public static Recovery recover(Snapshot snapshot){
        if(snapshot==null||!snapshot.current())return Recovery.STALE;
        if(snapshot.status==Status.QUARANTINED)return Recovery.QUARANTINED;
        // In particular, never call original leave/recover for an unknown raw
        // record while outside the hall: legacy recovery would clear it.
        JudgmentHall.leave(snapshot.owner,false);
        return !snapshot.owner.level().dimension().equals(JudgmentHall.DIMENSION)
                &&!JudgmentReturnStore.pending(snapshot.owner)?Recovery.RECOVERED:Recovery.PENDING;
    }
}
