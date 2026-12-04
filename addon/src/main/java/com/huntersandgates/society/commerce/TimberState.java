package com.huntersandgates.society.commerce;

import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.nbt.*;

/** Finite owner-authorized original cells, saved with their resulting commerce lots.
 * This records permissions and retirement, never a second resource inventory. */
public final class TimberState {
    public static final int MAX_JOBS=4096, MAX_LOGS=4;
    public record Cell(int x,int y,int z) {
        public Cell {
            if(Math.abs((long)x)>29_999_984||Math.abs((long)z)>29_999_984||y< -2048||y>2048)
                throw new IllegalArgumentException("Invalid timber cell");
        }
    }
    public static final class Job {
        private final UUID id,worker,grantor;
        private final int country;
        private final long cycle;
        private final List<Cell> original;
        private final Set<Cell> remaining;
        private Job(UUID id,UUID worker,UUID grantor,int country,long cycle,List<Cell> original,Set<Cell> remaining){
            this.id=Objects.requireNonNull(id);this.worker=Objects.requireNonNull(worker);
            this.grantor=Objects.requireNonNull(grantor);
            if(country<0||country>31||cycle<0||original.size()<2||original.size()>MAX_LOGS)
                throw new IllegalArgumentException("Invalid timber job");
            Cell root=original.getFirst();
            for(int i=0;i<original.size();i++)
                if(!original.get(i).equals(new Cell(root.x(),root.y()+i,root.z())))
                    throw new IllegalArgumentException("Timber permission must be one bounded upright trunk");
            if(!new HashSet<>(original).containsAll(remaining))throw new IllegalArgumentException("Unknown timber cell");
            this.country=country;this.cycle=cycle;this.original=List.copyOf(original);
            this.remaining=new LinkedHashSet<>();
            for(Cell cell:original)if(remaining.contains(cell))this.remaining.add(cell);
        }
        public UUID id(){return id;} public UUID worker(){return worker;} public UUID grantor(){return grantor;}
        public int country(){return country;} public long cycle(){return cycle;}
        public List<Cell> original(){return original;} public Set<Cell> remaining(){return Set.copyOf(remaining);}
        public Cell next(){return remaining.isEmpty()?null:remaining.iterator().next();}
        public boolean active(){return !remaining.isEmpty();}
        public UUID lotId(Cell cell){
            if(!original.contains(cell))throw new IllegalArgumentException("Unknown timber source");
            return UUID.nameUUIDFromBytes(("huntersgates:timber:"+id+":"+cell.x()+":"+cell.y()+":"+cell.z())
                    .getBytes(StandardCharsets.UTF_8));
        }
    }
    private final Map<UUID,Job> jobs=new LinkedHashMap<>();
    private final Map<UUID,Job> workers=new HashMap<>();
    private final Map<Cell,Job> cells=new HashMap<>();
    public int size(){return jobs.size();}
    public Job job(UUID id){return jobs.get(id);}
    public Job forWorker(UUID worker){return workers.get(worker);}
    public boolean available(Cell cell){return !cells.containsKey(cell);}
    public Job commission(UUID id,UUID worker,UUID grantor,int country,long cycle,List<Cell> original){
        Job job=new Job(id,worker,grantor,country,cycle,original,new LinkedHashSet<>(original));
        if(jobs.size()>=MAX_JOBS||jobs.containsKey(id)||workers.containsKey(worker)
                ||original.stream().anyMatch(cells::containsKey))return null;
        add(job);return job;
    }
    private void add(Job job){
        if(jobs.putIfAbsent(job.id,job)!=null)throw new IllegalArgumentException("Duplicate timber job");
        if(job.active()&&workers.putIfAbsent(job.worker,job)!=null)throw new IllegalArgumentException("Duplicate active timber worker");
        for(Cell cell:job.remaining)if(cells.putIfAbsent(cell,job)!=null)
            throw new IllegalArgumentException("Overlapping timber permissions");
    }
    /** Retire before block mutation. Identical replacement blocks never revive this job. */
    public boolean retire(Cell cell){
        Job job=cells.remove(cell);if(job==null)return false;
        job.remaining.remove(cell);
        if(!job.active())workers.remove(job.worker,job);
        return true;
    }
    public boolean cancel(UUID id){
        Job job=jobs.get(id);if(job==null||!job.active())return false;
        for(Cell cell:List.copyOf(job.remaining))retire(cell);
        return true;
    }
    public CompoundTag toTag(){
        var root=new CompoundTag();root.putInt("schema",1);var rows=new ListTag();
        for(Job job:jobs.values()){
            var row=new CompoundTag();row.putUUID("id",job.id);row.putUUID("worker",job.worker);
            row.putUUID("grantor",job.grantor);row.putInt("country",job.country);row.putLong("cycle",job.cycle);
            var original=new ListTag();
            for(Cell cell:job.original){
                var tag=new CompoundTag();tag.putInt("x",cell.x());tag.putInt("y",cell.y());tag.putInt("z",cell.z());
                tag.putBoolean("remaining",job.remaining.contains(cell));original.add(tag);
            }
            row.put("cells",original);rows.add(row);
        }
        root.put("jobs",rows);return root;
    }
    /** The native enclosing carrier quarantines corrupt or future state. */
    public static TimberState fromTag(CompoundTag root){
        if(!root.contains("schema",Tag.TAG_INT)||root.getInt("schema")!=1
                ||!(root.get("jobs") instanceof ListTag rows)||rows.size()>MAX_JOBS
                ||!rows.isEmpty()&&rows.getElementType()!=Tag.TAG_COMPOUND)
            throw new IllegalArgumentException("Invalid timber ledger");
        var result=new TimberState();
        for(Tag element:rows){
            var row=(CompoundTag)element;
            if(!row.hasUUID("id")||!row.hasUUID("worker")||!row.hasUUID("grantor")
                    ||!row.contains("country",Tag.TAG_INT)||!row.contains("cycle",Tag.TAG_LONG)
                    ||!(row.get("cells") instanceof ListTag logs)||logs.size()<2||logs.size()>MAX_LOGS
                    ||logs.getElementType()!=Tag.TAG_COMPOUND)throw new IllegalArgumentException("Invalid timber receipt");
            var original=new ArrayList<Cell>();var remaining=new HashSet<Cell>();
            for(Tag value:logs){
                var tag=(CompoundTag)value;
                if(!tag.contains("x",Tag.TAG_INT)||!tag.contains("y",Tag.TAG_INT)||!tag.contains("z",Tag.TAG_INT)
                        ||!tag.contains("remaining",Tag.TAG_BYTE)||tag.getByte("remaining")<0||tag.getByte("remaining")>1)
                    throw new IllegalArgumentException("Invalid timber cell");
                var cell=new Cell(tag.getInt("x"),tag.getInt("y"),tag.getInt("z"));original.add(cell);
                if(tag.getBoolean("remaining"))remaining.add(cell);
            }
            result.add(new Job(row.getUUID("id"),row.getUUID("worker"),row.getUUID("grantor"),
                    row.getInt("country"),row.getLong("cycle"),original,remaining));
        }
        return result;
    }
}
