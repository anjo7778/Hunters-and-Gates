package com.huntersandgates.equipment;

import java.nio.file.Files;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;

/**
 * One authoritative Eternal Aegis lineage per world. A copied stack does not
 * create another claim, and every successful activation/transfer rotates its
 * exact bearer token. Losing the item does not make a second mint available.
 */
public final class UniqueAegisLedger extends SavedData {
    public static final String NAME="huntersgates_unique_aegis";
    public record Claim(UUID identity,UUID owner,UUID token,long revision,long readyAt){
        public Claim{
            Objects.requireNonNull(identity);Objects.requireNonNull(owner);Objects.requireNonNull(token);
            if(revision<0||readyAt<0||identity.equals(token))throw new IllegalArgumentException("Invalid unique artifact claim");
        }
    }
    private Claim claim;
    private CompoundTag quarantined;
    private boolean unreadable;
    public boolean healthy(){return quarantined==null&&!unreadable;}
    public Optional<Claim> current(){return healthy()?Optional.ofNullable(claim):Optional.empty();}
    public boolean issued(){return !healthy()||claim!=null;}
    Optional<Claim> issue(UUID owner){
        if(issued()||owner==null)return Optional.empty();
        UUID identity=UUID.randomUUID(),token;
        do{token=UUID.randomUUID();}while(identity.equals(token));
        claim=new Claim(identity,owner,token,0,0);setDirty();return Optional.of(claim);
    }
    Optional<Claim> transition(Claim expected,UUID newOwner,long readyAt){
        if(!healthy()||expected==null||!expected.equals(claim)||newOwner==null
            ||readyAt<expected.readyAt()||expected.revision()==Long.MAX_VALUE)return Optional.empty();
        UUID token;
        do{token=UUID.randomUUID();}while(token.equals(expected.identity())||token.equals(expected.token()));
        claim=new Claim(expected.identity(),newOwner,token,expected.revision()+1,readyAt);
        setDirty();return Optional.of(claim);
    }
    // Only a failed, still-current in-flight server transaction may undo its
    // own reservation. No player command calls these rollback operations.
    boolean rollbackTransition(Claim after,Claim before){
        if(!healthy()||after==null||before==null||!after.equals(claim)
            ||!after.identity().equals(before.identity())||after.revision()!=before.revision()+1)return false;
        claim=before;setDirty();return true;
    }
    boolean rollbackIssue(Claim issued){
        if(!healthy()||issued==null||issued.revision()!=0||!issued.equals(claim))return false;
        claim=null;setDirty();return true;
    }
    public static UniqueAegisLedger get(MinecraftServer server){
        if(server==null||!server.isSameThread())throw new IllegalStateException("Unique artifact ledger requires server thread");
        var storage=server.overworld().getDataStorage();
        var factory=new SavedData.Factory<UniqueAegisLedger>(UniqueAegisLedger::new,UniqueAegisLedger::load,null);
        var data=storage.get(factory,NAME);
        if(data!=null)return data;
        var path=server.getWorldPath(LevelResource.ROOT).resolve("data").resolve(NAME+".dat");
        if(!Files.notExists(path)){
            var blocked=new UniqueAegisLedger();blocked.unreadable=true;return blocked;
        }
        data=new UniqueAegisLedger();storage.set(NAME,data);return data;
    }
    public static UniqueAegisLedger load(CompoundTag root,HolderLookup.Provider registries){
        try{
            if(!root.contains("schema",Tag.TAG_INT)||root.getInt("schema")!=1
                ||!root.contains("issued",Tag.TAG_BYTE))throw new IllegalArgumentException("Unknown unique artifact schema");
            var data=new UniqueAegisLedger();
            if(!root.getBoolean("issued")){
                if(root.contains("claim"))throw new IllegalArgumentException("Inconsistent issuance state");
                return data;
            }
            if(!root.contains("claim",Tag.TAG_COMPOUND))throw new IllegalArgumentException("Missing unique claim");
            var row=root.getCompound("claim");
            if(!row.hasUUID("identity")||!row.hasUUID("owner")||!row.hasUUID("token")
                ||!row.contains("revision",Tag.TAG_LONG)||!row.contains("ready_at",Tag.TAG_LONG))
                throw new IllegalArgumentException("Incomplete unique claim");
            data.claim=new Claim(row.getUUID("identity"),row.getUUID("owner"),row.getUUID("token"),
                row.getLong("revision"),row.getLong("ready_at"));
            return data;
        }catch(RuntimeException invalid){
            var data=new UniqueAegisLedger();data.quarantined=root.copy();return data;
        }
    }
    @Override public CompoundTag save(CompoundTag root,HolderLookup.Provider registries){
        if(quarantined!=null)return quarantined.copy();
        if(unreadable)throw new IllegalStateException("Unreadable unique artifact ledger must not be overwritten");
        root.putInt("schema",1);root.putBoolean("issued",claim!=null);
        if(claim!=null){
            var row=new CompoundTag();row.putUUID("identity",claim.identity());row.putUUID("owner",claim.owner());
            row.putUUID("token",claim.token());row.putLong("revision",claim.revision());row.putLong("ready_at",claim.readyAt());
            root.put("claim",row);
        }else root.remove("claim");
        return root;
    }
}
