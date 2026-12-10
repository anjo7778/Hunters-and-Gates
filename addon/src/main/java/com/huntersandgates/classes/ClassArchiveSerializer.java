package com.huntersandgates.classes;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.attachment.IAttachmentSerializer;

/** Preserve exact NBT types, including integer slot lists, across saves and death copies. */
public final class ClassArchiveSerializer implements IAttachmentSerializer<CompoundTag, CompoundTag> {
    @Override
    public CompoundTag read(IAttachmentHolder holder, CompoundTag tag, HolderLookup.Provider provider) {
        return tag.copy();
    }

    @Override
    public CompoundTag write(CompoundTag value, HolderLookup.Provider provider) {
        return value.copy();
    }
}
