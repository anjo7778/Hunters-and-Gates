package com.huntersandgates.city.infrastructure;

import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.worldgen.provider.CityGenerationProvider.Retail;
import com.huntersandgates.worldgen.provider.CityProviderBinding;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.world.level.saveddata.SavedData;
import static com.huntersandgates.city.infrastructure.InfrastructureSavedData.*;

/** Bounded append-only physical commissioning receipts. Economic state remains
 * solely in CityLife. PREPARED authorization is saved before creating a business. */
public final class NativeStorefrontSavedData extends SavedData {
    public static final String NAME="huntersgates_native_storefronts";
    public record Entry(NativeStorefrontEndpoint endpoint,UUID commissioner,boolean committed){
        public Entry{Objects.requireNonNull(endpoint);Objects.requireNonNull(commissioner);}
    }
    private final CityProviderBinding binding;
    private final String infrastructure;
    private final LinkedHashMap<String,Entry> entries;
    private final CompoundTag preserved;
    private final boolean unreadable;
    private NativeStorefrontSavedData(CityProviderBinding binding,String infrastructure,List<Entry> entries,CompoundTag preserved,boolean unreadable){
        this.binding=binding;this.infrastructure=infrastructure;this.entries=new LinkedHashMap<>();this.preserved=preserved;this.unreadable=unreadable;
        if(binding!=null){
            if(!binding.provider().equals("huntersgates:cityworld")||!binding.dimension().equals("minecraft:overworld")
                    ||!InfrastructurePlan.digest(infrastructure)||entries.size()>NativeStorefrontEndpoint.MAX_STOREFRONTS)
                throw new IllegalArgumentException("Invalid native storefront source");
            var lots=new HashSet<Long>();
            for(var entry:entries.stream().sorted(Comparator.comparing(e->e.endpoint().facilityId())).toList()){
                var e=entry.endpoint();
                if(!e.providerFingerprint().equals(com.huntersandgates.transport.service.NativeRoadNavigation.providerFingerprint(binding))
                        ||!lots.add(InfrastructurePlan.chunkKey(e.chunkX(),e.chunkZ()))||this.entries.putIfAbsent(e.facilityId(),entry)!=null)
                    throw new IllegalArgumentException("Duplicate or foreign native storefront");
            }
        }
    }
    public static NativeStorefrontSavedData create(CityProviderBinding binding,String infrastructure){
        var value=new NativeStorefrontSavedData(Objects.requireNonNull(binding),infrastructure,List.of(),null,false);value.setDirty();return value;
    }
    public static NativeStorefrontSavedData unreadableFile(){return new NativeStorefrontSavedData(null,"",List.of(),null,true);}
    public boolean healthy(){return binding!=null&&preserved==null&&!unreadable;}
    public CityProviderBinding binding(){requireHealthy();return binding;}
    public String infrastructure(){requireHealthy();return infrastructure;}
    public List<Entry> entries(){requireHealthy();return List.copyOf(entries.values());}
    public Entry entry(String id){requireHealthy();return entries.get(id);}
    public String fingerprint(){
        requireHealthy();var s=new StringBuilder("native_storefront_manifest_v1\n").append(infrastructure).append('\n')
                .append(com.huntersandgates.transport.service.NativeRoadNavigation.providerFingerprint(binding)).append('\n');
        entries.values().stream().sorted(Comparator.comparing(e->e.endpoint().facilityId()))
                .forEach(e->s.append(e.commissioner()).append('\n').append(e.endpoint().canonical()));return InfrastructurePlan.hash(s.toString());
    }
    public void prepare(NativeStorefrontEndpoint endpoint,UUID actor){
        requireHealthy();Objects.requireNonNull(actor);var prior=entries.get(endpoint.facilityId());
        if(prior!=null){if(!prior.endpoint().equals(endpoint))throw new IllegalArgumentException("An existing storefront entrance or classification cannot move");return;}
        if(entries.size()>=NativeStorefrontEndpoint.MAX_STOREFRONTS
                ||entries.values().stream().anyMatch(e->e.endpoint().chunkX()==endpoint.chunkX()&&e.endpoint().chunkZ()==endpoint.chunkZ())
                ||!endpoint.providerFingerprint().equals(com.huntersandgates.transport.service.NativeRoadNavigation.providerFingerprint(binding)))
            throw new IllegalArgumentException("Duplicate, foreign or over-capacity storefront");
        entries.put(endpoint.facilityId(),new Entry(endpoint,actor,false));setDirty();
    }
    public void commit(String id){
        requireHealthy();var e=Objects.requireNonNull(entries.get(id),"No prepared storefront");
        if(!e.committed()){entries.put(id,new Entry(e.endpoint(),e.commissioner(),true));setDirty();}
    }
    /** Recovery copies may be earlier prefixes; they cannot change any identity,
     * actor or committed entry, or belong to a different infrastructure owner. */
    public boolean extendsReceipt(NativeStorefrontSavedData older){
        if(!healthy()||older==null||!older.healthy()||!binding.equals(older.binding)||!infrastructure.equals(older.infrastructure))return false;
        return older.entries.values().stream().allMatch(e->{var n=entries.get(e.endpoint().facilityId());
            return n!=null&&n.endpoint().equals(e.endpoint())&&n.commissioner().equals(e.commissioner())&&(!e.committed()||n.committed());});
    }
    private void requireHealthy(){if(!healthy())throw new IllegalStateException("Native storefront checkpoint is preserved but unavailable");}
    public static NativeStorefrontSavedData load(CompoundTag tag,HolderLookup.Provider provider){
        try{
            exact(tag,"schema","binding","infrastructure","fingerprint","storefronts");
            if(integer(tag,"schema")!=1||!tag.contains("binding",Tag.TAG_COMPOUND))throw new IllegalArgumentException("Unsupported native storefront schema");
            var binding=CityProviderBinding.load(tag.getCompound("binding"));var rows=new ArrayList<Entry>();
            for(var raw:list(tag,"storefronts",NativeStorefrontEndpoint.MAX_STOREFRONTS)){
                var e=(CompoundTag)raw;
                exact(e,"provider","lot","district","chunk_x","chunk_z","hint","country","city","scale","trade","door","outward","facade","inside","connector","commissioner","committed");
                if(!e.contains("door",Tag.TAG_LONG)||!e.contains("inside",Tag.TAG_COMPOUND)||!e.contains("committed",Tag.TAG_BYTE)
                        ||e.getByte("committed")!=0&&e.getByte("committed")!=1)throw new IllegalArgumentException("Invalid native storefront receipt");
                String actor=string(e,"commissioner",36);var id=UUID.fromString(actor);if(!id.toString().equals(actor))throw new IllegalArgumentException("Invalid storefront commissioner");
                var connector=new ArrayList<NativeParkingEndpoint.Column>();for(var c:list(e,"connector",NativeStorefrontEndpoint.MAX_CONNECTOR))connector.add(column((CompoundTag)c));
                var endpoint=new NativeStorefrontEndpoint(string(e,"provider",64),string(e,"lot",256),string(e,"district",128),integer(e,"chunk_x"),integer(e,"chunk_z"),integer(e,"hint"),
                        new SiteKey(integer(e,"country"),integer(e,"city")),new Retail(string(e,"scale",32),string(e,"trade",48)),BlockPos.of(e.getLong("door")),
                        Direction.valueOf(string(e,"outward",8)),string(e,"facade",64),column(e.getCompound("inside")),connector);
                rows.add(new Entry(endpoint,id,e.getBoolean("committed")));
            }
            var result=new NativeStorefrontSavedData(binding,string(tag,"infrastructure",64),rows,null,false);
            if(!result.fingerprint().equals(string(tag,"fingerprint",64)))throw new IllegalArgumentException("Storefront manifest identity changed");
            return result;
        }catch(IllegalArgumentException|IllegalStateException malformed){return new NativeStorefrontSavedData(null,"",List.of(),tag.copy(),false);}
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider provider){
        if(unreadable)throw new IllegalStateException("Unreadable native storefront file cannot be overwritten");
        if(preserved!=null)return preserved.copy();requireHealthy();
        tag.putInt("schema",1);tag.put("binding",binding.save());tag.putString("infrastructure",infrastructure);tag.putString("fingerprint",fingerprint());
        var rows=new ListTag();
        for(var entry:entries.values().stream().sorted(Comparator.comparing(e->e.endpoint().facilityId())).toList()){
            var e=entry.endpoint();var v=new CompoundTag();v.putString("provider",e.providerFingerprint());v.putString("lot",e.lotId());v.putString("district",e.district());
            v.putInt("chunk_x",e.chunkX());v.putInt("chunk_z",e.chunkZ());v.putInt("hint",e.streetHint());v.putInt("country",e.site().countryId());v.putInt("city",e.site().cityId());
            v.putString("scale",e.retail().scale());v.putString("trade",e.retail().trade());v.putLong("door",e.door().asLong());v.putString("outward",e.outward().name());v.putString("facade",e.facadeFingerprint());
            v.put("inside",column(e.inside()));var connector=new ListTag();e.connector().forEach(c->connector.add(column(c)));v.put("connector",connector);
            v.putString("commissioner",entry.commissioner().toString());v.putBoolean("committed",entry.committed());rows.add(v);
        }tag.put("storefronts",rows);return tag;
    }
    private static NativeParkingEndpoint.Column column(CompoundTag t){exact(t,"x","z","surface16","physical");return new NativeParkingEndpoint.Column(integer(t,"x"),integer(t,"z"),integer(t,"surface16"),string(t,"physical",64));}
    private static CompoundTag column(NativeParkingEndpoint.Column c){var t=new CompoundTag();t.putInt("x",c.x());t.putInt("z",c.z());t.putInt("surface16",c.surface16());t.putString("physical",c.physicalFingerprint());return t;}
}
