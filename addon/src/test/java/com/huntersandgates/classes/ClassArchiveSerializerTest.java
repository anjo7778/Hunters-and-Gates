package com.huntersandgates.classes;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.Path;
import java.util.stream.Stream;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.resources.RegistryOps;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ClassArchiveSerializerTest {
    private final ClassArchiveSerializer serializer=new ClassArchiveSerializer();

    private static CompoundTag original(){
        var tag=new CompoundTag();tag.putInt("schema",77);
        var slots=new ListTag();slots.add(IntTag.valueOf(2));slots.add(IntTag.valueOf(7));tag.put("slots",slots);
        var unknown=new CompoundTag();unknown.putLongArray("future_array",new long[]{1,2,3});
        var numbers=new ListTag();numbers.add(LongTag.valueOf(5));numbers.add(LongTag.valueOf(8));unknown.put("future_list",numbers);
        tag.put("unknown",unknown);return tag;
    }

    private static CompoundTag outerCodec(CompoundTag tag){
        var ops=RegistryOps.create(NbtOps.INSTANCE,HolderLookup.Provider.create(Stream.empty()));
        return CompoundTag.CODEC.parse(ops,CompoundTag.CODEC.encodeStart(ops,tag).getOrThrow()).getOrThrow();
    }

    @Test void exactTypesSurviveOuterRegistryCodecAndNativeCompressedStorage(@TempDir Path directory)throws Exception{
        var original=original();
        assertNotEquals(original,outerCodec(original),"This fixture reproduces actual numeric-list normalization");
        var encoded=serializer.write(original,null);var transformed=outerCodec(encoded);
        var path=directory.resolve("player.dat");NbtIo.writeCompressed(transformed,path);
        var loaded=NbtIo.readCompressed(path,NbtAccounter.create(16*1024*1024));
        var decoded=serializer.read(null,loaded,null);
        assertEquals(original,decoded);assertInstanceOf(ListTag.class,decoded.get("slots"));
        assertInstanceOf(ListTag.class,decoded.getCompound("unknown").get("future_list"));
        assertInstanceOf(LongArrayTag.class,decoded.getCompound("unknown").get("future_array"));
        assertEquals(original,serializer.read(null,outerCodec(serializer.write(decoded,null)),null));
    }

    @Test void originalUnwrappedSavesAndUnknownSchemasArePreservedWithoutAliasing(){
        var original=original();var decoded=serializer.read(null,original,null);
        assertEquals(original,decoded);assertNotSame(original,decoded);
        decoded.putInt("schema",1);assertEquals(77,original.getInt("schema"));
        assertEquals(original,serializer.read(null,serializer.write(original,null),null));
    }

    @Test void malformedOrFutureBinaryEnvelopesAreRetainedExactly()throws Exception{
        for(int kind=0;kind<5;kind++){
            var encoded=serializer.write(original(),null);
            switch(kind){
                case 0 -> encoded.putInt("huntersgates_exact_nbt",2);
                case 1 -> encoded.putString("sha256","invalid");
                case 2 -> encoded.putByteArray("payload",new byte[]{1,2,3});
                case 3 -> encoded.putString("future_field","do not erase");
                case 4 -> {
                    byte[] invalid={1,2,3};encoded.putByteArray("payload",invalid);
                    encoded.putString("sha256",java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(invalid)));
                }
            }
            var decoded=serializer.read(null,encoded,null);
            assertEquals(encoded,decoded);assertNotSame(encoded,decoded);
            assertEquals(encoded,serializer.read(null,serializer.write(decoded,null),null));
        }
    }
}
