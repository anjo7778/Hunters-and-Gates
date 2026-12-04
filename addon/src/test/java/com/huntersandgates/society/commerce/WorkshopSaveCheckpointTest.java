package com.huntersandgates.society.commerce;

import com.huntersandgates.society.SocietyServicesStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WorkshopSaveCheckpointTest {
    @Test void exactSocietyFileReadbackRejectsOlderOrMissingCommerce(){
        var state=new CommerceState();var expected=state.toTag();
        var services=new CompoundTag();services.put("commerce",expected.copy());
        var data=new CompoundTag();data.put(SocietyServicesStorage.TAG_KEY,services);
        var disk=new CompoundTag();disk.put("data",data);
        assertTrue(WorkshopSaveCheckpoint.matchesCommerce(disk,expected));
        var older=expected.copy();older.putLong("pending_cycle",17);
        assertFalse(WorkshopSaveCheckpoint.matchesCommerce(disk,older));
        assertFalse(WorkshopSaveCheckpoint.matchesCommerce(data,expected));
        services.remove("commerce");
        assertFalse(WorkshopSaveCheckpoint.matchesCommerce(disk,expected));
    }
    @Test void physicalReadbackRequiresExactControllerAndRejectsDuplicateOrStaleTags(){
        var pos=new BlockPos(12,64,-8);
        var controller=new CompoundTag();controller.putInt("x",pos.getX());
        controller.putInt("y",pos.getY());controller.putInt("z",pos.getZ());
        controller.putString("id","slrforge:mana_anvil");controller.putInt("progress",37);
        var saved=controller.copy();saved.putBoolean("keepPacked",false);
        var list=new ListTag();list.add(saved);
        var chunk=new CompoundTag();chunk.put("block_entities",list);
        assertTrue(WorkshopSaveCheckpoint.matchesController(chunk,pos,controller));
        var changed=controller.copy();changed.putInt("progress",38);
        assertFalse(WorkshopSaveCheckpoint.matchesController(chunk,pos,changed));
        assertFalse(WorkshopSaveCheckpoint.matchesController(chunk,pos.above(),controller));
        list.add(saved.copy());
        assertFalse(WorkshopSaveCheckpoint.matchesController(chunk,pos,controller));
    }
}
