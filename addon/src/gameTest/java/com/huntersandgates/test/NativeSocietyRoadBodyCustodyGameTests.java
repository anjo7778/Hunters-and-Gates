package com.huntersandgates.test;

import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.MunicipalRoadMaterial;
import com.huntersandgates.citylife.MunicipalRoadTool;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.Tag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Declared finite native body serialization component. Uses the actual
 * saveAsPassenger boundary and compressed disk NBT. This is neither a
 * naturally equipped worker nor an ordinary world/process restart proof. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyRoadBodyCustodyGameTests {
    @GameTest(template="empty",timeoutTicks=100,batch="huntersgates_native_road_body_serialization")
    public static void originalRoadWorkerBodyUsesNativeSerializationForItsActualEquipmentAndInventory(GameTestHelper h)throws Exception{
        var level=h.getLevel();var body=EntityType.VILLAGER.create(level);
        body.setPos(h.absoluteVec(net.minecraft.world.phys.Vec3.ZERO).add(2,1,2));
        h.assertTrue(level.addFreshEntity(body),"One declared native fixture body exists before assigning view metadata");
        try{
            body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
            h.assertTrue(!body.saveAsPassenger(new CompoundTag()),"An ordinary transient city view retains its original native serialization policy");
            var job=UUID.randomUUID();var owner=new MunicipalRoadMaterial.Owner(job,"a".repeat(64));
            var tool=new ItemStack(Items.IRON_PICKAXE);tool.setDamageValue(23);
            var lease=new MunicipalRoadTool.Lease(owner.infrastructure(),"f/1/0/workshop/0",3,UUID.randomUUID(),Float.floatToRawIntBits(.085F));
            MunicipalRoadTool.mark(tool,lease);body.setItemInHand(InteractionHand.MAIN_HAND,tool);
            var actual=new ItemStack(Items.COBBLESTONE,2);MunicipalRoadMaterial.mark(actual,owner);
            h.assertTrue(MunicipalRoadMaterial.put(body.getInventory(),actual,owner)&&actual.isEmpty(),"The declared finite recovered fixture stack resides only in native inventory");
            body.getPersistentData().putUUID(CityLifeService.ROAD_WORK_BODY,job);
            var nativeTag=new CompoundTag();
            h.assertTrue(body.saveAsPassenger(nativeTag)&&nativeTag.hasUUID("UUID")&&nativeTag.getUUID("UUID").equals(body.getUUID()),
                    "The actual native serialization boundary retains the original marked carrier UUID");
            var folder=Path.of("road-custody-evidence");Files.createDirectories(folder);
            var path=folder.resolve("original-native-road-worker.nbt");NbtIo.writeCompressed(nativeTag,path);
            var reread=NbtIo.readCompressed(path,NbtAccounter.unlimitedHeap());
            var held=ItemStack.parseOptional(level.registryAccess(),reread.getList("HandItems",Tag.TAG_COMPOUND).getCompound(0));
            h.assertTrue(held.getDamageValue()==23&&MunicipalRoadTool.ownership(held).filter(lease::equals).isPresent(),
                    "The original worn equipped tool and exact lease survive the native compressed disk bytes");
            int count=0;var inventory=reread.getList("Inventory",Tag.TAG_COMPOUND);
            for(int index=0;index<inventory.size();index++){
                var stack=ItemStack.parseOptional(level.registryAccess(),inventory.getCompound(index));
                if(MunicipalRoadMaterial.ownership(stack).filter(owner::equals).isPresent())count+=stack.getCount();
            }
            h.assertTrue(count==2&&body.getMainHandItem()==tool&&MunicipalRoadMaterial.count(body.getInventory(),owner,Items.COBBLESTONE)==2,
                    "Read-only disk verification neither consumes nor duplicates the real native carrier contents");
        }finally{body.discard();}
        h.succeed();
    }
}
