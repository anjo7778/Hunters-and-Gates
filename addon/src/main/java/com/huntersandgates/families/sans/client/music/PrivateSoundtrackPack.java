package com.huntersandgates.families.sans.client.music;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.AbstractPackResources;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;
import net.neoforged.neoforge.event.AddPackFindersEvent;

/** Runtime-only client resource provider. Its JSON is generated in memory and
 * the audio supplier opens the user's external file directly. No distributable
 * pack, repository asset, server resource pack or peer transfer is produced. */
public final class PrivateSoundtrackPack {
    public static final String NAMESPACE="huntersgates_private";
    public static final ResourceLocation EVENT=ResourceLocation.fromNamespaceAndPath(NAMESPACE,"judgment_score");
    private static final ResourceLocation SOUNDS=ResourceLocation.fromNamespaceAndPath(NAMESPACE,"sounds.json");
    private static final ResourceLocation AUDIO=ResourceLocation.fromNamespaceAndPath(NAMESPACE,"sounds/private_judgment.ogg");
    private static final byte[] SOUNDS_JSON=("{\"judgment_score\":{\"sounds\":[{\"name\":\""+NAMESPACE+
            ":private_judgment\",\"stream\":true}]}}").getBytes(StandardCharsets.UTF_8);
    private final Supplier<Optional<LocalSoundtrackFile>> source;
    public PrivateSoundtrackPack(Supplier<Optional<LocalSoundtrackFile>> source){this.source=java.util.Objects.requireNonNull(source);}
    public void find(AddPackFindersEvent event){
        if(event.getPackType()!=PackType.CLIENT_RESOURCES)return;
        event.addRepositorySource(output->{
            var info=new PackLocationInfo("huntersgates/local-judgment-score",Component.literal("Local Judgment soundtrack"),PackSource.BUILT_IN,Optional.empty());
            var resources=new Pack.ResourcesSupplier(){
                @Override public PackResources openPrimary(PackLocationInfo location){return new Resources(location,source.get());}
                @Override public PackResources openFull(PackLocationInfo location,Pack.Metadata metadata){return new Resources(location,source.get());}
            };
            var pack=Pack.readMetaAndCreate(info,resources,PackType.CLIENT_RESOURCES,new PackSelectionConfig(true,Pack.Position.TOP,true));
            if(pack!=null)output.accept(pack.hidden());
        });
    }
    private static final class Resources extends AbstractPackResources {
        private final Optional<LocalSoundtrackFile> source;
        Resources(PackLocationInfo location,Optional<LocalSoundtrackFile> source){super(location);this.source=source;}
        private static IoSupplier<InputStream> memory(byte[] bytes){return ()->new ByteArrayInputStream(bytes);}
        @Override public IoSupplier<InputStream> getRootResource(String... names){
            if(names.length!=1||!names[0].equals("pack.mcmeta"))return null;
            int format=SharedConstants.getCurrentVersion().getPackVersion(PackType.CLIENT_RESOURCES);
            return memory(("{\"pack\":{\"pack_format\":"+format+",\"description\":\"Private local soundtrack stream\"}}").getBytes(StandardCharsets.UTF_8));
        }
        @Override public IoSupplier<InputStream> getResource(PackType type,ResourceLocation id){
            if(type!=PackType.CLIENT_RESOURCES||!id.getNamespace().equals(NAMESPACE))return null;
            if(id.equals(SOUNDS))return memory(source.isPresent()?SOUNDS_JSON:"{}".getBytes(StandardCharsets.UTF_8));
            if(id.equals(AUDIO)&&source.isPresent())return source.get()::open;
            return null;
        }
        @Override public void listResources(PackType type,String namespace,String prefix,PackResources.ResourceOutput output){
            if(type!=PackType.CLIENT_RESOURCES||!namespace.equals(NAMESPACE))return;
            for(var id:Set.of(SOUNDS,AUDIO))if(prefix.isEmpty()||id.getPath().equals(prefix)||id.getPath().startsWith(prefix+"/")){
                var resource=getResource(type,id);if(resource!=null)output.accept(id,resource);
            }
        }
        @Override public Set<String> getNamespaces(PackType type){return type==PackType.CLIENT_RESOURCES?Set.of(NAMESPACE):Set.of();}
        @Override public void close(){} // SoundEngine owns and closes each opened stream.
    }
}
