package com.huntersandgates.food;

import com.google.gson.JsonParser;
import com.huntersandgates.food.economy.FoodEconomy;
import com.huntersandgates.food.world.FoodDistrictPlan;
import com.huntersandgates.integration.SaveCheckpointGuard;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;

/**
 * One authoritative world ledger. Malformed/future data is preserved and quarantined, never reseeded.
 * Schema 1 writes its economy JSON as bounded UTF-8 bytes; earlier short StringTags remain readable
 * and become ByteArrayTags on the next normal save. NBT strings cannot hold a complete district.
 */
public final class FoodSavedData extends SavedData {
    public static final String NAME="huntersgates_food_economy";
    public static final int SCHEMA=1;
    public static final int ORIGINAL_LAYOUT=1,PERIMETER_LOGISTICS_LAYOUT=2;
    private static final int MAX_ECONOMY_BYTES=4_000_000;
    public static final class District {
        public final String id,dimension,fingerprint;
        public final BlockPos origin;
        public final int layout;
        public int nextBlock;
        public boolean commissioned;
        private FoodDistrictPlan plan;
        public District(String id,String dimension,BlockPos origin) {
            this(id,dimension,origin,ORIGINAL_LAYOUT);
        }
        public District(String id,String dimension,BlockPos origin,int layout) {
            if(layout!=ORIGINAL_LAYOUT&&layout!=PERIMETER_LOGISTICS_LAYOUT)throw new IllegalArgumentException("Unsupported food district layout");
            this.id=id;this.dimension=dimension;this.origin=origin.immutable();
            this.layout=layout;this.plan=createPlan(id,origin,layout);this.fingerprint=plan.fingerprint();
        }
        public FoodDistrictPlan plan(){if(plan==null)plan=createPlan(id,origin,layout);return plan;}
    }
    private boolean automaticCitySupply,citySupplyActivated;
    FoodSettings settings=FoodSettings.defaults();
    FoodEconomy economy=new FoodEconomy();
    final List<District> districts=new ArrayList<>();
    final Set<UUID> materialized=new HashSet<>();
    final Set<String> livestockFounded=new HashSet<>();
    final Set<UUID> nativeHunters=new HashSet<>();
    final Map<String,Map<Long,String>> cropAssignments=new HashMap<>();
    private final Set<String> suspendedSites=new HashSet<>();
    private CompoundTag quarantine;
    private boolean unreadableFile;
    String notice="";
    public FoodSavedData(){}
    public FoodSettings settings(){return settings;}
    public FoodEconomy economy(){return economy;}
    /** Saved world policy. Older worlds retain explicit enrollment until the owner opts in. */
    public boolean automaticCitySupply(){return healthy()&&automaticCitySupply;}
    /** Once enabled, delivery remains available for irreversible finite bindings. */
    public boolean citySupplyActivated(){return healthy()&&citySupplyActivated;}
    public void automaticCitySupply(boolean enabled){
        if(!healthy())throw new IllegalStateException("Food data quarantined");
        if(automaticCitySupply!=enabled||enabled&&!citySupplyActivated){
            automaticCitySupply=enabled;citySupplyActivated|=enabled;setDirty();
        }
    }
    /** These food identities retain native Hunter bodies and must not acquire villagers. */
    public boolean hasNativeHunter(UUID id){return nativeHunters.contains(id);}
    public List<District> districts(){return List.copyOf(districts);}
    public boolean healthy(){return quarantine==null&&!unreadableFile;}
    /** Failed native reads and recovery-only saves cannot authorize a fresh stock or payment ledger. */
    public static FoodSavedData readExisting(DimensionDataStorage storage,Path dataDirectory){
        Objects.requireNonNull(storage);Objects.requireNonNull(dataDirectory);
        var factory=new SavedData.Factory<FoodSavedData>(FoodSavedData::unreadableFile,FoodSavedData::load,null);
        var saved=storage.get(factory,NAME);
        if(saved==null&&SaveCheckpointGuard.mayHaveCheckpoint(dataDirectory,NAME)){
            saved=unreadableFile();storage.set(NAME,saved);
        }
        return saved;
    }
    /** Independent primary-file evidence for an exact source manifest.
     * Missing, recovery-only, malformed or future data is UNAVAILABLE.
     * This method neither obtains the live FoodRuntime owner nor saves it. */
    public static com.huntersandgates.food.economy.CitySupplyRecovery.Source primaryCitySupplyEvidence(
            Path dataDirectory,HolderLookup.Provider registries,FoodEconomy.CitySupplyManifest manifest){
        var unavailable=com.huntersandgates.food.economy.CitySupplyRecovery.Source.UNAVAILABLE;
        if(dataDirectory==null||registries==null||manifest==null)return unavailable;
        return readPrimary(dataDirectory,registries).map(saved->saved.economy.citySupplyEvidence(manifest)).orElse(unavailable);
    }
    /** Detached native primary, never obtained from the live SavedData cache. */
    public static java.util.Optional<FoodSavedData> readPrimary(Path dataDirectory,HolderLookup.Provider registries){
        if(dataDirectory==null||registries==null)return java.util.Optional.empty();
        var primary=com.huntersandgates.integration.PrimarySavedDataCheckpoint.read(
                dataDirectory.resolve(NAME+".dat"),32L*1024*1024);
        if(primary.isEmpty())return java.util.Optional.empty();
        var saved=load(primary.get(),registries);
        return saved.healthy()?java.util.Optional.of(saved):java.util.Optional.empty();
    }
    public static FoodSavedData unreadableFile(){
        var data=new FoodSavedData();data.unreadableFile=true;
        data.notice="Food economy paused: saved data could not be read; original records preserved.";
        data.setDirty(false);return data;
    }
    /** Native damage observations survive unloading and restart until an actual loaded repair is observed. */
    public void observeSiteReadiness(String businessId,boolean ready){
        if(!healthy()||economy.business(businessId)==null)throw new IllegalStateException("Cannot observe an unknown or quarantined food site");
        boolean changed=ready?suspendedSites.remove(businessId):suspendedSites.add(businessId);
        if(changed)setDirty();
    }
    public boolean offscreenWorkAllowed(String businessId){return healthy()&&economy.business(businessId)!=null&&!suspendedSites.contains(businessId);}
    public Set<String> suspendedSites(){return Set.copyOf(suspendedSites);}
    public void settings(FoodSettings value){if(!healthy())throw new IllegalStateException("Food data quarantined");settings=value;setDirty();}
    public static FoodDistrictPlan createPlan(String id,BlockPos origin){
        return createPlan(id,origin,ORIGINAL_LAYOUT);
    }
    public static FoodDistrictPlan createPlan(String id,BlockPos origin,int layout){
        if(layout!=ORIGINAL_LAYOUT&&layout!=PERIMETER_LOGISTICS_LAYOUT)throw new IllegalArgumentException("Unsupported food district layout");
        var specs=new ArrayList<FoodDistrictPlan.BusinessSpec>();
        for(var kind:FoodEconomy.BusinessKind.values())
            specs.add(new FoodDistrictPlan.BusinessSpec(FoodEconomy.businessId(id,kind),kind.name(),label(kind.name())));
        if(layout==PERIMETER_LOGISTICS_LAYOUT){
            // Actual source docks face the district's outer service lane.
            // Keep all nineteen businesses and their stable identities; the
            // historical interior-source layout remains exact for old saves.
            var priority=List.of("WAREHOUSE","AGRICULTURAL_CENTER");
            specs.sort(java.util.Comparator.comparingInt(s->{int index=priority.indexOf(s.kind());return index<0?priority.size():index;}));
        }
        return FoodDistrictPlan.plan(origin,specs);
    }
    static String label(String id){String text=id.toLowerCase(java.util.Locale.ROOT).replace('_',' ');return Character.toUpperCase(text.charAt(0))+text.substring(1);}
    public static FoodSavedData load(CompoundTag tag,HolderLookup.Provider registries){
        var data=new FoodSavedData();
        try{
            if(!tag.contains("schema",Tag.TAG_INT)||tag.getInt("schema")!=SCHEMA
                    ||!tag.contains("enabled",Tag.TAG_BYTE)||!tag.contains("hunger",Tag.TAG_STRING))
                throw new IllegalArgumentException("Unknown or invalid food save schema");
            data.settings=new FoodSettings(tag.getBoolean("enabled"),FoodSettings.Hunger.parse(tag.getString("hunger")));
            if(tag.contains("automatic_city_supply")){
                if(!tag.contains("automatic_city_supply",Tag.TAG_BYTE)
                        ||tag.getByte("automatic_city_supply")<0||tag.getByte("automatic_city_supply")>1)
                    throw new IllegalArgumentException("Invalid automatic city supply policy");
                data.automaticCitySupply=tag.getBoolean("automatic_city_supply");
            }
            if(tag.contains("city_supply_activated")){
                if(!tag.contains("city_supply_activated",Tag.TAG_BYTE)
                        ||tag.getByte("city_supply_activated")<0||tag.getByte("city_supply_activated")>1)
                    throw new IllegalArgumentException("Invalid city supply delivery policy");
                data.citySupplyActivated=tag.getBoolean("city_supply_activated");
            }
            if(data.automaticCitySupply&&!data.citySupplyActivated)throw new IllegalArgumentException("Automatic supply requires delivery authority");
            data.economy=FoodEconomy.fromJson(JsonParser.parseString(readEconomy(tag)).getAsJsonObject());
            requireList(tag,"districts",Tag.TAG_COMPOUND);
            ListTag districts=tag.getList("districts",Tag.TAG_COMPOUND);
            if(districts.size()>6)throw new IllegalArgumentException("Too many food districts");
            Set<String> identities=new HashSet<>();
            for(Tag raw:districts){
                CompoundTag row=(CompoundTag)raw;
                if(!row.getString("id").matches("[a-z0-9_]{1,32}")||!identities.add(row.getString("id")))throw new IllegalArgumentException("Invalid district id");
                if(row.contains("layout")&&!row.contains("layout",Tag.TAG_INT))throw new IllegalArgumentException("Invalid food layout record");
                int layout=row.contains("layout")?row.getInt("layout"):ORIGINAL_LAYOUT;
                var d=new District(row.getString("id"),row.getString("dimension"),BlockPos.of(row.getLong("origin")),layout);
                if(!d.fingerprint.equals(row.getString("fingerprint")))throw new IllegalArgumentException("Food structure definition changed");
                d.nextBlock=row.getInt("cursor");d.commissioned=row.getBoolean("commissioned");
                if(d.nextBlock<0||d.nextBlock>d.plan().placements().size()||d.commissioned&&d.nextBlock!=d.plan().placements().size())
                    throw new IllegalArgumentException("Invalid construction progress");
                data.districts.add(d);
            }
            readIds(tag,"materialized",data.materialized);readIds(tag,"native_hunters",data.nativeHunters);
            requireList(tag,"livestock_founded",Tag.TAG_STRING);
            var founded=tag.getList("livestock_founded",Tag.TAG_STRING);
            if(founded.size()>128)throw new IllegalArgumentException("Invalid animal holdings");
            for(Tag value:founded)data.livestockFounded.add(value.getAsString());
            requireList(tag,"suspended_sites",Tag.TAG_STRING);
            var suspended=tag.getList("suspended_sites",Tag.TAG_STRING);
            if(suspended.size()>FoodEconomy.MAX_BUSINESSES)throw new IllegalArgumentException("Too many suspended food sites");
            for(Tag value:suspended){String business=value.getAsString();
                if(data.economy.business(business)==null||!data.suspendedSites.add(business))
                    throw new IllegalArgumentException("Invalid suspended food site owner");}
            requireList(tag,"crop_assignments",Tag.TAG_COMPOUND);
            var crops=tag.getList("crop_assignments",Tag.TAG_COMPOUND);
            if(crops.size()>192)throw new IllegalArgumentException("Too many assigned crop plots");
            for(Tag raw:crops){var row=(CompoundTag)raw;String business=row.getString("business"),recipe=row.getString("recipe");
                if(data.economy.business(business)==null||!(recipe.startsWith("huntersgates:native_crop/")
                        ||recipe.equals(com.huntersandgates.food.compat.CoffeeCropProduction.ID)))throw new IllegalArgumentException("Unknown crop owner");
                if(data.cropAssignments.computeIfAbsent(business,ignored->new HashMap<>()).put(row.getLong("plot"),recipe)!=null)
                    throw new IllegalArgumentException("Duplicate assigned crop plot");}
            data.setDirty(false);
        }catch(RuntimeException invalid){
            data.quarantine=tag.copy();data.notice="Food economy paused: saved data could not be read; original records preserved.";
            data.setDirty(false);
            com.mojang.logging.LogUtils.getLogger().error("Hunters & Gates food data quarantined: {}",invalid.getMessage());
        }
        return data;
    }
    private static void readIds(CompoundTag tag,String key,Set<UUID> result){
        requireList(tag,key,Tag.TAG_STRING);
        var rows=tag.getList(key,Tag.TAG_STRING);if(rows.size()>FoodEconomy.MAX_CITIZENS)throw new IllegalArgumentException("Too many food actors");
        for(Tag row:rows)if(!result.add(UUID.fromString(row.getAsString())))throw new IllegalArgumentException("Duplicate food actor");
    }
    private static void requireList(CompoundTag tag,String key,int element){
        if(!(tag.get(key) instanceof ListTag list)||!list.isEmpty()&&list.getElementType()!=element)
            throw new IllegalArgumentException("Invalid food list: "+key);
    }
    private static String readEconomy(CompoundTag tag){
        Tag stored=tag.get("economy");
        if(stored instanceof ByteArrayTag binary){
            byte[] bytes=binary.getAsByteArray();
            if(bytes.length==0||bytes.length>MAX_ECONOMY_BYTES)throw new IllegalArgumentException("Invalid food ledger byte length");
            try{return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();}
            catch(CharacterCodingException invalid){throw new IllegalArgumentException("Invalid food ledger UTF-8",invalid);}
        }
        if(stored instanceof StringTag legacy){
            String text=legacy.getAsString();int length=0;
            // NBT's original DataOutput.writeUTF encoding counts UTF-16 code units,
            // represents NUL with two bytes, and uses three bytes per surrogate.
            for(int i=0;i<text.length();i++){
                char value=text.charAt(i);length+=value>=1&&value<=127?1:value<=2047?2:3;
                if(length>65_535)throw new IllegalArgumentException("Oversized legacy food ledger string");
            }
            if(length==0)throw new IllegalArgumentException("Empty legacy food ledger string");
            return text;
        }
        throw new IllegalArgumentException("Missing or invalid food ledger encoding");
    }
    private byte[] encodeEconomy(){
        try{
            ByteBuffer encoded=StandardCharsets.UTF_8.newEncoder().onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT).encode(CharBuffer.wrap(economy.toJson().toString()));
            if(encoded.remaining()==0||encoded.remaining()>MAX_ECONOMY_BYTES)throw new IllegalStateException("Food ledger exceeds bounded save size");
            byte[] bytes=new byte[encoded.remaining()];encoded.get(bytes);return bytes;
        }catch(CharacterCodingException invalid){throw new IllegalStateException("Food ledger cannot be encoded as valid UTF-8",invalid);}
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider registries){
        if(quarantine!=null)return quarantine.copy();
        if(!healthy())throw new IllegalStateException("Cannot overwrite unreadable food economy");
        tag.putInt("schema",SCHEMA);tag.putBoolean("enabled",settings.enabled());tag.putString("hunger",settings.hunger().name());
        if(automaticCitySupply)tag.putBoolean("automatic_city_supply",true);else tag.remove("automatic_city_supply");
        if(citySupplyActivated)tag.putBoolean("city_supply_activated",true);else tag.remove("city_supply_activated");
        tag.putByteArray("economy",encodeEconomy());
        var ds=new ListTag();
        for(var d:districts){var row=new CompoundTag();row.putString("id",d.id);row.putString("dimension",d.dimension);
            row.putLong("origin",d.origin.asLong());row.putString("fingerprint",d.fingerprint);row.putInt("cursor",d.nextBlock);row.putBoolean("commissioned",d.commissioned);
            if(d.layout!=ORIGINAL_LAYOUT)row.putInt("layout",d.layout);ds.add(row);}
        tag.put("districts",ds);writeIds(tag,"materialized",materialized);writeIds(tag,"native_hunters",nativeHunters);
        var founded=new ListTag();livestockFounded.stream().sorted().forEach(id->founded.add(StringTag.valueOf(id)));tag.put("livestock_founded",founded);
        var suspended=new ListTag();suspendedSites.stream().sorted().forEach(id->suspended.add(StringTag.valueOf(id)));tag.put("suspended_sites",suspended);
        var crops=new ListTag();cropAssignments.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(owner->
            owner.getValue().entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry->{var row=new CompoundTag();
                row.putString("business",owner.getKey());row.putLong("plot",entry.getKey());row.putString("recipe",entry.getValue());crops.add(row);}));
        tag.put("crop_assignments",crops);
        return tag;
    }
    private static void writeIds(CompoundTag tag,String key,Set<UUID> ids){var rows=new ListTag();ids.stream().sorted().forEach(id->rows.add(StringTag.valueOf(id.toString())));tag.put(key,rows);}
}
