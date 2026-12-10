package com.huntersandgates.classes;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.attachment.IAttachmentSerializer;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Set;

/** Preserve exact tag types through the native world's outer dynamic-NBT codec.
 * A direct copied compound survives entity load/clone but numeric lists may still
 * become arrays in the outer saved-world pipeline. Binary NBT prevents that
 * normalization; original unwrapped saves remain readable without rewriting.
 */
public final class ClassArchiveSerializer implements IAttachmentSerializer<CompoundTag, CompoundTag> {
    private static final String FORMAT="huntersgates_exact_nbt";
    private static final String DATA="payload",HASH="sha256";
    private static final Set<String> FIELDS=Set.of(FORMAT,DATA,HASH);
    private static final int MAX_READ_BYTES=16*1024*1024;

    @Override
    public CompoundTag read(IAttachmentHolder holder, CompoundTag tag, HolderLookup.Provider provider) {
        if(tag.getAllKeys().equals(FIELDS)&&tag.contains(FORMAT,Tag.TAG_INT)&&tag.getInt(FORMAT)==1
                &&tag.contains(DATA,Tag.TAG_BYTE_ARRAY)&&tag.contains(HASH,Tag.TAG_STRING)){
            byte[] bytes=tag.getByteArray(DATA);
            if(bytes.length<=MAX_READ_BYTES&&hash(bytes).equals(tag.getString(HASH))){
                try(var input=new DataInputStream(new ByteArrayInputStream(bytes))){
                    var decoded=NbtIo.read(input,NbtAccounter.create(MAX_READ_BYTES));
                    if(decoded!=null&&input.available()==0)return decoded;
                }catch(IOException|RuntimeException unreadable){
                    // Keep malformed/future data intact. Its domain reader must
                    // refuse it rather than allowing NeoForge to drop the tag.
                }
            }
        }
        return tag.copy();
    }

    @Override
    public CompoundTag write(CompoundTag value, HolderLookup.Provider provider) {
        try(var bytes=new ByteArrayOutputStream();var output=new DataOutputStream(bytes)){
            NbtIo.write(value,output);output.flush();
            byte[] payload=bytes.toByteArray();
            var encoded=new CompoundTag();encoded.putInt(FORMAT,1);
            encoded.putByteArray(DATA,payload);encoded.putString(HASH,hash(payload));
            return encoded;
        }catch(IOException impossible){throw new IllegalStateException("Cannot preserve the original NBT archive",impossible);}
    }

    private static String hash(byte[] bytes){
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));}
        catch(NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
    }
}
