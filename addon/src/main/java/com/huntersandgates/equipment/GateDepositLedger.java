package com.huntersandgates.equipment;

import java.nio.file.Files;
import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;

/** Global one-attempt receipts. Retired/cleared instances never become eligible again. */
public final class GateDepositLedger extends SavedData {
    public static final String NAME="huntersgates_gate_deposits";
    public static final int MAX_RECEIPTS=65536;
    public enum Claim { RESERVED, ALREADY_RESERVED, FULL, UNAVAILABLE }
    public record Receipt(String dimension,int nativeThreat,int plannedBlocks) {
        public Receipt {
            if(dimension==null||dimension.length()>160||ResourceLocation.tryParse(dimension)==null
                ||dimension.equals("minecraft:overworld")||dimension.equals("minecraft:the_nether")
                ||dimension.equals("minecraft:the_end")
                ||plannedBlocks<1||plannedBlocks!=GateDepositPlan.count(nativeThreat))
                throw new IllegalArgumentException("Invalid deposit receipt");
        }
    }
    private final Map<UUID,Receipt> receipts=new HashMap<>();
    // A positive placement witness is immutable historical evidence, not a
    // mining licence. Legacy and interrupted allocations deliberately have none.
    private final Map<UUID,List<GateDepositPlan.Placement>> confirmed=new HashMap<>();
    private final Set<UUID> pendingConfirmation=new HashSet<>();
    private CompoundTag quarantined;
    private boolean unreadableFile;
    public boolean healthy(){return quarantined==null&&!unreadableFile;}
    public int size(){return receipts.size();}
    public boolean contains(UUID instance){return receipts.containsKey(instance);}
    public Optional<Receipt> receipt(UUID instance){return Optional.ofNullable(receipts.get(instance));}
    public Claim reserve(UUID instance,Receipt receipt){
        Objects.requireNonNull(instance);Objects.requireNonNull(receipt);
        if(!healthy())return Claim.UNAVAILABLE;
        if(receipts.containsKey(instance))return Claim.ALREADY_RESERVED;
        if(receipts.size()>=MAX_RECEIPTS)return Claim.FULL;
        receipts.put(instance,receipt);
        pendingConfirmation.add(instance);
        setDirty();
        return Claim.RESERVED;
    }

    public Optional<List<GateDepositPlan.Placement>> confirmedPlacements(UUID instance){
        return healthy()?Optional.ofNullable(confirmed.get(instance)):Optional.empty();
    }
    private static List<GateDepositPlan.Placement> validated(Receipt receipt,List<GateDepositPlan.Placement> placements){
        if(receipt==null||placements==null||placements.size()>receipt.plannedBlocks())
            throw new IllegalArgumentException("Invalid confirmed deposit size");
        var quota=new EnumMap<GateDepositPlan.Metal,Integer>(GateDepositPlan.Metal.class);
        for(var q:GateDepositPlan.quotas(receipt.nativeThreat()))quota.put(q.metal(),q.count());
        var unique=new TreeMap<GateDepositPlan.Cell,GateDepositPlan.Placement>();
        for(var placement:placements){
            if(placement==null)throw new IllegalArgumentException("Missing placement");
            var cell=placement.cell();
            if(Math.abs((long)cell.x())>30_000_000L||Math.abs((long)cell.z())>30_000_000L
                    ||cell.y()<-2048||cell.y()>2047||quota.getOrDefault(placement.metal(),0)<1
                    ||unique.putIfAbsent(cell,placement)!=null)
                throw new IllegalArgumentException("Invalid confirmed deposit cell");
            quota.compute(placement.metal(),(ignored,left)->left-1);
        }
        return List.copyOf(unique.values());
    }
    /** Only the native generator's immediate post-write callback may finish
     * a new reservation. No retry, retroactive inference, or refill on load. */
    boolean confirmPlaced(UUID instance,Receipt expected,List<GateDepositPlan.Placement> actual){
        if(!healthy()||instance==null||expected==null||!expected.equals(receipts.get(instance))
                ||confirmed.containsKey(instance)||!pendingConfirmation.remove(instance))return false;
        final List<GateDepositPlan.Placement> cells;
        try{cells=validated(expected,actual);}catch(IllegalArgumentException invalid){return false;}
        confirmed.put(instance,cells);setDirty();return true;
    }

    public static GateDepositLedger get(MinecraftServer server){
        if(!server.isSameThread())throw new IllegalStateException("Deposit ledger requires server thread");
        var storage=server.overworld().getDataStorage();
        var factory=new SavedData.Factory<GateDepositLedger>(GateDepositLedger::new,GateDepositLedger::load,null);
        var data=storage.get(factory,NAME);
        if(data!=null)return data;
        // DimensionDataStorage returns null for unreadable compressed NBT. Never replace it.
        var path=server.getWorldPath(LevelResource.ROOT).resolve("data").resolve(NAME+".dat");
        if(!Files.notExists(path)){
            var unavailable=new GateDepositLedger();unavailable.unreadableFile=true;
            return unavailable;
        }
        data=new GateDepositLedger();
        storage.set(NAME,data);
        return data;
    }
    public static GateDepositLedger load(CompoundTag root,HolderLookup.Provider registries){
        try{
            int schema=root.getInt("schema");
            if(!root.contains("schema",Tag.TAG_INT)||(schema!=1&&schema!=2)
                ||!root.contains("receipts",Tag.TAG_LIST))throw new IllegalArgumentException("Unknown deposit schema");
            var list=(ListTag)root.get("receipts");
            if(list.size()>MAX_RECEIPTS||(!list.isEmpty()&&list.getElementType()!=Tag.TAG_COMPOUND))
                throw new IllegalArgumentException("Invalid deposit receipt list");
            var result=new GateDepositLedger();
            for(Tag entry:list){
                var row=(CompoundTag)entry;
                if(!row.hasUUID("instance")||!row.contains("dimension",Tag.TAG_STRING)
                    ||!row.contains("threat",Tag.TAG_INT)||!row.contains("blocks",Tag.TAG_INT))
                    throw new IllegalArgumentException("Invalid deposit receipt fields");
                var receipt=new Receipt(row.getString("dimension"),row.getInt("threat"),row.getInt("blocks"));
                UUID instance=row.getUUID("instance");
                if(result.receipts.putIfAbsent(instance,receipt)!=null)
                    throw new IllegalArgumentException("Duplicate gate receipt");
                if(row.contains("confirmed_cells")){
                    if(schema!=2||!(row.get("confirmed_cells") instanceof ListTag cells)
                            ||cells.size()>receipt.plannedBlocks()
                            ||!cells.isEmpty()&&cells.getElementType()!=Tag.TAG_COMPOUND)
                        throw new IllegalArgumentException("Invalid confirmed cell list");
                    var placements=new ArrayList<GateDepositPlan.Placement>(cells.size());
                    for(var element:cells){
                        var cell=(CompoundTag)element;
                        if(!cell.contains("x",Tag.TAG_INT)||!cell.contains("y",Tag.TAG_INT)
                                ||!cell.contains("z",Tag.TAG_INT)||!cell.contains("metal",Tag.TAG_STRING))
                            throw new IllegalArgumentException("Invalid confirmed cell fields");
                        var metal=GateDepositPlan.Metal.valueOf(cell.getString("metal"));
                        placements.add(new GateDepositPlan.Placement(
                            new GateDepositPlan.Cell(cell.getInt("x"),cell.getInt("y"),cell.getInt("z")),metal));
                    }
                    result.confirmed.put(instance,validated(receipt,placements));
                }
            }
            return result;
        }catch(RuntimeException invalid){
            var result=new GateDepositLedger();
            result.quarantined=root.copy();
            return result;
        }
    }
    @Override public CompoundTag save(CompoundTag root,HolderLookup.Provider registries){
        if(quarantined!=null)return quarantined.copy();
        if(unreadableFile)throw new IllegalStateException("Unreadable deposit ledger must not be overwritten");
        root.putInt("schema",2);
        var list=new ListTag();
        receipts.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry->{
            var row=new CompoundTag();var r=entry.getValue();
            row.putUUID("instance",entry.getKey());row.putString("dimension",r.dimension());
            row.putInt("threat",r.nativeThreat());row.putInt("blocks",r.plannedBlocks());
            var actual=confirmed.get(entry.getKey());
            if(actual!=null){
                var cells=new ListTag();
                for(var placement:actual){
                    var cell=placement.cell();var tag=new CompoundTag();
                    tag.putInt("x",cell.x());tag.putInt("y",cell.y());tag.putInt("z",cell.z());
                    tag.putString("metal",placement.metal().name());cells.add(tag);
                }
                row.put("confirmed_cells",cells);
            }
            list.add(row);
        });
        root.put("receipts",list);
        return root;
    }
}
