package com.huntersandgates.food;

import com.huntersandgates.food.economy.FoodCatalog;
import com.huntersandgates.food.economy.FoodEconomy;
import com.huntersandgates.food.world.FoodDistrictBuilder;
import com.huntersandgates.food.world.FoodDistrictPlan;
import com.huntersandgates.food.world.FoodProductionSites;
import com.huntersandgates.integration.PrimarySavedDataCheckpoint;
import com.huntersandgates.mixin.NativeEntitySectionsAccessor;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.AbstractFish;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.Cod;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.Salmon;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.common.IOUtilities;

/** Prospective native stock ownership in the original Food SavedData.
 * Retirement precedes output; an interrupted write may lose work, never
 * authorize a replacement body or infer a completed job from an absent cow. */
public final class FoodLivestockCustody {
    public static final int MAX_MEMBERS=32,MAX_SITES=12;
    public static final String STOCK_KEY="huntersgates_food_livestock",SITE_KEY="huntersgates_food_site";
    private static final Set<String> LAND=Set.of("minecraft:cow","minecraft:chicken","minecraft:pig");
    private static final Set<String> WATER=Set.of("minecraft:cod","minecraft:salmon");
    private static final Map<FoodSavedData,Set<String>> HELD=new WeakHashMap<>();
    private record Birth(String site,FoodCatalog.Recipe recipe,long readyAt,Set<UUID> identities){}
    private static final Map<FoodSavedData,List<Birth>> BIRTHS=new WeakHashMap<>();
    private FoodLivestockCustody(){}

    public record Roster(String dimension,String kind,Map<UUID,String> members){
        public Roster{
            if(dimension==null||dimension.length()>256||!dimension.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")
                    ||!("LIVESTOCK".equals(kind)||"FISHERY".equals(kind))||members==null||members.size()>MAX_MEMBERS)
                throw new IllegalArgumentException("Invalid native livestock roster");
            Set<String> species=kind.equals("LIVESTOCK")?LAND:WATER;
            for(var member:members.entrySet())if(member.getKey()==null||!species.contains(member.getValue()))
                throw new IllegalArgumentException("Invalid native livestock identity");
            members=Map.copyOf(members);
        }
        public boolean owns(String dimension,UUID id,String species){
            return this.dimension.equals(dimension)&&species!=null&&species.equals(members.get(id));
        }
    }

    static Map<String,Roster> readRosters(ListTag rows){
        if(rows==null||rows.size()>MAX_SITES||!rows.isEmpty()&&rows.getElementType()!=Tag.TAG_COMPOUND)
            throw new IllegalArgumentException("Invalid livestock ownership list");
        var result=new LinkedHashMap<String,Roster>();var identities=new HashSet<UUID>();
        for(Tag raw:rows){
            var row=(CompoundTag)raw;
            if(!row.getAllKeys().equals(Set.of("site","dimension","kind","members"))
                    ||!row.contains("site",Tag.TAG_STRING)||!row.contains("dimension",Tag.TAG_STRING)
                    ||!row.contains("kind",Tag.TAG_STRING)||!(row.get("members") instanceof ListTag members)
                    ||!members.isEmpty()&&members.getElementType()!=Tag.TAG_COMPOUND||members.size()>MAX_MEMBERS)
                throw new IllegalArgumentException("Invalid livestock ownership row");
            String site=row.getString("site");
            if(site.isBlank()||site.length()>100)throw new IllegalArgumentException("Invalid livestock site");
            var owned=new LinkedHashMap<UUID,String>();
            for(Tag value:members){var member=(CompoundTag)value;
                if(!member.getAllKeys().equals(Set.of("uuid","species"))||!member.hasUUID("uuid")||!member.contains("species",Tag.TAG_STRING))
                    throw new IllegalArgumentException("Invalid native animal record");
                UUID id=member.getUUID("uuid");
                if(!identities.add(id)||owned.put(id,member.getString("species"))!=null)
                    throw new IllegalArgumentException("Duplicate native animal owner");
            }
            if(result.put(site,new Roster(row.getString("dimension"),row.getString("kind"),owned))!=null)
                throw new IllegalArgumentException("Duplicate livestock site");
        }
        return Map.copyOf(result);
    }

    static ListTag writeRosters(Map<String,Roster> rosters){
        if(rosters==null||rosters.size()>MAX_SITES)throw new IllegalArgumentException("Too many native livestock sites");
        var rows=new ListTag();
        rosters.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry->{
            var row=new CompoundTag();var roster=entry.getValue();row.putString("site",entry.getKey());
            row.putString("dimension",roster.dimension());row.putString("kind",roster.kind());var members=new ListTag();
            roster.members().entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(member->{
                var value=new CompoundTag();value.putUUID("uuid",member.getKey());value.putString("species",member.getValue());members.add(value);
            });row.put("members",members);rows.add(row);
        });
        readRosters(rows);return rows;
    }

    /** A join listener may save synchronously before the original birth job completes.
     * Those snapshots must omit newborn authority while retaining that exact pending job. */
    static Map<String,Roster> snapshotRosters(FoodSavedData owner){
        var result=new LinkedHashMap<>(owner.livestockRosters);var births=BIRTHS.get(owner);
        if(births==null)return Map.copyOf(result);
        births.removeIf(birth->owner.economy.productionReservationReadyAt(birth.site(),birth.recipe())!=birth.readyAt());
        for(var birth:births){
            var roster=result.get(birth.site());if(roster==null)throw new IllegalStateException("A pending birth lost its native owner");
            var members=new LinkedHashMap<>(roster.members());birth.identities().forEach(members::remove);
            result.put(birth.site(),new Roster(roster.dimension(),roster.kind(),members));
        }
        if(births.isEmpty())BIRTHS.remove(owner);return Map.copyOf(result);
    }
    static boolean pendingBirth(FoodSavedData owner,String site){
        snapshotRosters(owner);var births=BIRTHS.get(owner);
        return births!=null&&births.stream().anyMatch(birth->birth.site().equals(site));
    }
    static boolean beginBirth(FoodSavedData owner,String site,FoodCatalog.Recipe recipe,java.util.Collection<UUID> identities){
        long ready=owner.economy.productionReservationReadyAt(site,recipe);
        if(ready<0||recipe.populationDelta()<1||identities.size()!=recipe.populationDelta()||identities.size()>MAX_MEMBERS
                ||identities.size()!=new HashSet<>(identities).size()||!owner.hasLivestockRoster(site)||pendingBirth(owner,site))return false;
        BIRTHS.computeIfAbsent(owner,ignored->new ArrayList<>()).add(new Birth(site,recipe,ready,Set.copyOf(identities)));return true;
    }
    private static void rejectedBirth(FoodSavedData owner,String site){
        var births=BIRTHS.get(owner);if(births==null)return;
        births.removeIf(birth->birth.site().equals(site));if(births.isEmpty())BIRTHS.remove(owner);
    }

    static void validateOwners(FoodSavedData owner){
        readRosters(writeRosters(owner.livestockRosters));
        var grants=owner.economy.toJson().getAsJsonArray("districts");
        for(var entry:owner.livestockRosters.entrySet()){
            var district=district(owner,entry.getKey());var business=owner.economy.business(entry.getKey());var roster=entry.getValue();
            if(district==null||district.nextBlock!=district.plan().placements().size()||!owner.livestockFounded.contains(entry.getKey())
                    ||business==null||!business.kind().name().equals(roster.kind())||!district.dimension.equals(roster.dimension())
                    ||grants==null||grants.asList().stream().noneMatch(id->id.getAsString().equals(district.id)))
                throw new IllegalArgumentException("Livestock roster lacks its original district grant");
            var site=district.plan().sites().stream().filter(s->s.id().equals(entry.getKey())).findFirst().orElseThrow();
            if(!business.position().equals(position(roster.dimension(),site.counter())))
                throw new IllegalArgumentException("Livestock owner moved outside its original site");
        }
    }

    private static FoodSavedData.District district(FoodSavedData owner,String site){
        return owner.districts.stream().filter(d->d.plan().sites().stream().anyMatch(s->s.id().equals(site))).findFirst().orElse(null);
    }
    private static FoodEconomy.Position position(String dimension,BlockPos point){
        return new FoodEconomy.Position(dimension,point.getX(),point.getY(),point.getZ());
    }
    private static boolean bound(ServerLevel level,FoodSavedData owner){
        if(level==null||owner==null||!owner.healthy()||!level.getServer().isSameThread()||level.getServer().overworld()==null)return false;
        var server=level.getServer();var directory=server.getWorldPath(LevelResource.ROOT).resolve("data");
        return FoodRuntime.existingData(server)==owner
                &&FoodSavedData.readExisting(server.overworld().getDataStorage(),directory)==owner;
    }
    private static boolean site(ServerLevel level,FoodSavedData owner,FoodDistrictPlan.Site site){
        if(!bound(level,owner)||site==null)return false;
        var district=district(owner,site.id());var business=owner.economy.business(site.id());
        return district!=null&&district.dimension.equals(level.dimension().location().toString())
                &&district.plan().sites().contains(site)&&business!=null&&business.kind().name().equals(site.kind())
                &&business.position().equals(position(district.dimension,site.counter()));
    }
    public static boolean entitiesLoaded(ServerLevel level,FoodDistrictPlan.Site site){
        if(level==null||site==null||!level.getServer().isSameThread()||!FoodDistrictBuilder.fullyLoaded(level,site)
                ||!((Object)level instanceof NativeEntitySectionsAccessor access))return false;
        var bounds=site.bounds().inflate(2);var manager=access.huntersgates$nativeEntitySections();
        int minX=Math.floorDiv((int)Math.floor(bounds.minX),16),maxX=Math.floorDiv((int)Math.ceil(bounds.maxX)-1,16);
        int minZ=Math.floorDiv((int)Math.floor(bounds.minZ),16),maxZ=Math.floorDiv((int)Math.ceil(bounds.maxZ)-1,16);
        if((long)(maxX-minX+1)*(maxZ-minZ+1)>9)return false;
        for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++)
            if(!level.hasChunk(x,z)||!manager.areEntitiesLoaded(ChunkPos.asLong(x,z)))return false;
        return true;
    }
    public static boolean productionAllowed(ServerLevel level,FoodSavedData owner,FoodDistrictPlan.Site site){
        if(!site(level,owner,site)||level.noSave()||!owner.settings.enabled()||!owner.hasLivestockRoster(site.id())
                ||!district(owner,site.id()).commissioned||!entitiesLoaded(level,site)||pendingBirth(owner,site.id()))return false;
        var held=HELD.get(owner);
        if(held!=null&&held.contains(site.id())){
            var saved=FoodSavedData.readPrimary(level.getServer().getWorldPath(LevelResource.ROOT).resolve("data"),level.registryAccess()).orElse(null);
            if(saved==null||!owner.livestockRosters.equals(saved.livestockRosters))return false;
            held.remove(site.id());if(held.isEmpty())HELD.remove(owner);
        }
        return true;
    }
    public static boolean canObserve(ServerLevel level,FoodSavedData owner,FoodDistrictPlan.Site site){
        return site(level,owner,site)&&owner.hasLivestockRoster(site.id())&&entitiesLoaded(level,site);
    }
    public static boolean isStock(Entity entity){
        return entity instanceof Mob&&entity.getPersistentData().getBoolean(STOCK_KEY)&&entity.getPersistentData().contains(SITE_KEY,Tag.TAG_STRING);
    }
    public static boolean owns(FoodSavedData owner,ServerLevel level,String site,Mob animal){
        var roster=owner==null?null:owner.livestockRoster(site);
        return roster!=null&&isStock(animal)&&animal.level()==level&&site.equals(animal.getPersistentData().getString(SITE_KEY))
                &&roster.owns(level.dimension().location().toString(),animal.getUUID(),species(animal));
    }
    private static String species(Entity entity){return BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();}

    /** No block access or chunk requests: native entity joins may precede chunk FULL. */
    public static boolean rejectStaleJoin(Entity entity){
        if(!isStock(entity)||!(entity.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return false;
        var owner=FoodRuntime.existingData(level.getServer());String site=entity.getPersistentData().getString(SITE_KEY);
        return bound(level,owner)&&owner.hasLivestockRoster(site)&&!owns(owner,level,site,(Mob)entity);
    }
    public static void reconcile(ServerLevel level,FoodSavedData owner,FoodDistrictPlan.Site site,List<Mob> observed){
        if(!site(level,owner,site)||observed==null||!owner.hasLivestockRoster(site.id()))return;
        for(Mob animal:observed)if(animal!=null&&animal.level()==level&&isStock(animal)
                &&site.id().equals(animal.getPersistentData().getString(SITE_KEY))
                &&site.bounds().inflate(2).contains(animal.position())&&!owns(owner,level,site.id(),animal))animal.discard();
    }
    /** An unload/discard/cancelled death never authorizes replacement animals. */
    public static void retireKilled(Entity entity){
        if(!isStock(entity)||entity.getRemovalReason()!=Entity.RemovalReason.KILLED
                ||!(entity.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return;
        var owner=FoodRuntime.existingData(level.getServer());String site=entity.getPersistentData().getString(SITE_KEY);
        if(bound(level,owner)&&owns(owner,level,site,(Mob)entity))retire(owner,site,List.of(entity.getUUID()));
    }

    /** Only the original unused bootstrap grant can establish a prospective roster. No legacy census. */
    public static boolean found(ServerLevel level,FoodSavedData owner,FoodDistrictPlan.Site site){
        if(!site(level,owner,site)||level.noSave()||!owner.settings.enabled()||!entitiesLoaded(level,site)
                ||!FoodProductionSites.ready(level,site)||owner.hasLivestockRoster(site.id())||owner.livestockFounded.contains(site.id()))return false;
        var district=district(owner,site.id());var business=owner.economy.business(site.id());
        int expected=site.kind().equals("LIVESTOCK")?8:site.kind().equals("FISHERY")?16:0;
        var grants=owner.economy.toJson().getAsJsonArray("districts");
        if(expected==0||district.commissioned||district.nextBlock!=district.plan().placements().size()
                ||business.population()!=expected||business.activeJobs()!=0||grants==null
                ||grants.asList().stream().noneMatch(id->id.getAsString().equals(district.id))
                ||!FoodProductionSites.observedAnimals(level,site).isEmpty())return false;
        var animals=prepare(level,site,expected,null,List.of());if(animals.size()!=expected)return false;
        var members=new LinkedHashMap<UUID,String>();for(Mob animal:animals)members.put(animal.getUUID(),species(animal));
        if(!unique(owner,animals.stream().map(Entity::getUUID).toList()))return false;
        owner.livestockRosters.put(site.id(),new Roster(district.dimension,site.kind(),members));
        owner.livestockFounded.add(site.id());owner.setDirty();
        return admit(level,owner,site,animals);
    }

    public static boolean breed(ServerLevel level,FoodSavedData owner,FoodDistrictPlan.Site site,FoodCatalog.Recipe recipe,Class<? extends Mob> species){
        if(!productionAllowed(level,owner,site)||recipe.populationDelta()<1||!owner.economy.hasProductionReservation(site.id(),recipe))return false;
        var roster=owner.livestockRoster(site.id());int count=recipe.populationDelta();
        if(roster.members().size()+count>MAX_MEMBERS)return false;
        var animals=prepare(level,site,count,species,FoodProductionSites.animals(level,owner,site));
        if(animals.size()!=count||!unique(owner,animals.stream().map(Entity::getUUID).toList()))return false;
        if(!beginBirth(owner,site.id(),recipe,animals.stream().map(Entity::getUUID).toList()))return false;
        var members=new LinkedHashMap<>(roster.members());for(Mob animal:animals)members.put(animal.getUUID(),species(animal));
        owner.livestockRosters.put(site.id(),new Roster(roster.dimension(),roster.kind(),members));owner.setDirty();
        boolean complete=false;
        try{complete=admit(level,owner,site,animals);return complete;}
        finally{if(!complete)rejectedBirth(owner,site.id());}
    }
    private static boolean unique(FoodSavedData owner,java.util.Collection<UUID> ids){
        return ids.size()==new HashSet<>(ids).size()&&owner.livestockRosters.values().stream().noneMatch(r->r.members().keySet().stream().anyMatch(ids::contains));
    }
    private static List<Mob> prepare(ServerLevel level,FoodDistrictPlan.Site site,int count,Class<? extends Mob> forced,List<Mob> existing){
        if(count<1||count>MAX_MEMBERS||!FoodProductionSites.ready(level,site))return List.of();
        boolean fish=site.kind().equals("FISHERY");if(!fish&&!site.kind().equals("LIVESTOCK"))return List.of();
        long primary=existing.stream().filter(a->fish?a instanceof Cod:a instanceof Cow).count();
        long secondary=existing.stream().filter(a->fish?a instanceof Salmon:a instanceof Chicken).count();
        long tertiary=existing.stream().filter(Pig.class::isInstance).count();var additions=new ArrayList<Mob>();
        for(int i=0;i<count;i++){
            int selected=forced!=null?(forced==Cow.class||forced==Cod.class?0:forced==Pig.class?2:1)
                    :!fish&&tertiary<primary&&tertiary<secondary?2:primary<=secondary?0:1;
            Mob animal=fish?(selected==0?new Cod(EntityType.COD,level):new Salmon(EntityType.SALMON,level))
                    :(selected==0?new Cow(EntityType.COW,level):selected==1?new Chicken(EntityType.CHICKEN,level):new Pig(EntityType.PIG,level));
            if(selected==0)primary++;else if(selected==1)secondary++;else tertiary++;
            BlockPos point=fish?site.floorOrigin().offset(selected==0?4:12,0,9+i%2):site.livestockPens().get(selected);
            animal.setPos(point.getX()+.5,point.getY()+(fish?.15:0),point.getZ()+.5);animal.setPersistenceRequired();
            animal.getPersistentData().putBoolean(STOCK_KEY,true);animal.getPersistentData().putString(SITE_KEY,site.id());
            if(animal instanceof AbstractFish aquatic)aquatic.setFromBucket(true);
            if(!level.noCollision(animal))return List.of();additions.add(animal);
        }
        return List.copyOf(additions);
    }
    private static boolean admit(ServerLevel level,FoodSavedData owner,FoodDistrictPlan.Site site,List<Mob> animals){
        boolean complete=false;
        try{
            for(Mob animal:animals)if(!level.addFreshEntity(animal)||!animal.isAlive()||level.getEntity(animal.getUUID())!=animal)return false;
            complete=true;return true;
        }finally{
            if(!complete){retire(owner,site.id(),animals.stream().map(Entity::getUUID).toList());animals.forEach(Mob::discard);}
        }
    }
    private static void retire(FoodSavedData owner,String site,java.util.Collection<UUID> ids){
        var roster=owner.livestockRoster(site);var members=new LinkedHashMap<>(roster.members());ids.forEach(members::remove);
        owner.livestockRosters.put(site,new Roster(roster.dimension(),roster.kind(),members));owner.setDirty();
    }

    /** Exact original-primary retirement is required before any native discard and output credit. */
    public static boolean harvest(ServerLevel level,FoodSavedData owner,FoodDistrictPlan.Site site,FoodCatalog.Recipe recipe,List<Mob> selected){
        if(!productionAllowed(level,owner,site)||recipe.populationDelta()>=0||selected==null||selected.size()!=-recipe.populationDelta()
                ||selected.size()>MAX_MEMBERS||!owner.economy.hasProductionReservation(site.id(),recipe)
                ||selected.stream().map(Entity::getUUID).distinct().count()!=selected.size()
                ||selected.stream().anyMatch(a->!a.isAlive()||level.getEntity(a.getUUID())!=a||!owns(owner,level,site.id(),a)))return false;
        Path directory=level.getServer().getWorldPath(LevelResource.ROOT).resolve("data"),primary=directory.resolve(FoodSavedData.NAME+".dat");
        if(!Files.isRegularFile(primary,LinkOption.NOFOLLOW_LINKS)||FoodSavedData.readPrimary(directory,level.registryAccess()).isEmpty())return false;
        retire(owner,site.id(),selected.stream().map(Entity::getUUID).toList());
        if(!checkpoint(level,owner,primary)){
            HELD.computeIfAbsent(owner,ignored->new HashSet<>()).add(site.id());return false;
        }
        for(Mob animal:selected){if(!animal.isAlive()||level.getEntity(animal.getUUID())!=animal)return false;animal.discard();}
        return selected.stream().allMatch(Entity::isRemoved);
    }
    private static boolean checkpoint(ServerLevel level,FoodSavedData owner,Path primary){
        boolean complete=false;
        try{
            if(!bound(level,owner)||level.noSave())return false;
            var expected=owner.save(new CompoundTag(),level.registryAccess());owner.setDirty();
            owner.save(primary.toFile(),level.registryAccess());IOUtilities.waitUntilIOWorkerComplete();
            if(owner.isDirty()||!Files.isRegularFile(primary,LinkOption.NOFOLLOW_LINKS))return false;
            try(var channel=FileChannel.open(primary,StandardOpenOption.WRITE,LinkOption.NOFOLLOW_LINKS)){channel.force(true);}
            var stored=PrimarySavedDataCheckpoint.read(primary,32L*1024*1024).orElse(null);
            complete=matchesPrimarySnapshot(expected,stored,owner.save(new CompoundTag(),level.registryAccess()),level.registryAccess())
                    &&bound(level,owner);
            return complete;
        }catch(Exception|LinkageError failure){
            if(failure instanceof InterruptedException)Thread.currentThread().interrupt();return false;
        }finally{if(!complete)owner.setDirty();}
    }
    /** Compare the actual primary bytes' data tag, not a re-encoded economy
     * whose preexisting JSON object-key order may change during decoding. */
    static boolean matchesPrimarySnapshot(CompoundTag expected,CompoundTag stored,CompoundTag live,HolderLookup.Provider registries){
        return expected!=null&&stored!=null&&live!=null&&expected.equals(stored)&&expected.equals(live)
                &&FoodSavedData.load(stored,registries).healthy();
    }
}
