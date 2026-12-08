package com.huntersandgates.food;

import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.food.economy.RegionalLeatherHandoff;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Actual NBT decision controls for retrying first identity enrollment.
 * These do not simulate a native chunk write or certify crash recovery. */
final class NativeRegionalLeatherLockerTest {
    private static final String KEY="hg_regional_leather_release",ENVELOPE="fixture_native_persistent_data";
    private static final String INFRASTRUCTURE="a".repeat(64),DESTINATION="f/0/0/government/0";
    private static final RegionalLeatherHandoff.Locker IDENTITY=new RegionalLeatherHandoff.Locker(
            new UUID(1,2),new CityLifeState.Position(10,65,20),INFRASTRUCTURE,DESTINATION,null);
    private static CompoundTag original(){
        var tag=new CompoundTag();tag.putString("id","minecraft:barrel");
        tag.putInt("x",10);tag.putInt("y",65);tag.putInt("z",20);
        var item=new CompoundTag();item.putByte("Slot",(byte)0);item.putString("id","minecraft:stick");item.putInt("count",7);
        var items=new ListTag();items.add(item);tag.put("Items",items);return tag;
    }
    private static CompoundTag marked(CompoundTag original){
        var live=original.copy();var data=live.getCompound(ENVELOPE).copy();
        var marker=new CompoundTag();marker.putInt("schema",1);marker.putUUID("locker",IDENTITY.identity());
        marker.putString("infrastructure",INFRASTRUCTURE);marker.putString("destination",DESTINATION);marker.putBoolean("pending",false);
        data.put(KEY,marker);live.put(ENVELOPE,data);return live;
    }
    private static boolean retry(CompoundTag live,CompoundTag saved){
        return NativeRegionalLeatherLocker.unchangedBeforeEnrollment(live,saved,ENVELOPE,IDENTITY);
    }
    @Test void failedInitialMarkerSaveCanRetryExactIdentityWithoutChangingEitherSnapshot(){
        var saved=original();var live=marked(saved);var expectedSaved=saved.copy();var expectedLive=live.copy();
        assertTrue(retry(live,saved));assertTrue(retry(live,saved));
        assertEquals(expectedLive,live);assertEquals(expectedSaved,saved);
        assertEquals(IDENTITY.identity(),live.getCompound(ENVELOPE).getCompound(KEY).getUUID("locker"));
    }
    @Test void retryPreservesExistingPersistentDataAndAnExplicitEmptyEnvelope(){
        var saved=original();var existing=new CompoundTag();existing.putString("unrelated_owner","kept");saved.put(ENVELOPE,existing);
        assertTrue(retry(marked(saved),saved));
        var empty=original();empty.put(ENVELOPE,new CompoundTag());assertTrue(retry(marked(empty),empty));
    }
    @Test void changedInventoryLocationOrUnrelatedMetadataCannotAuthorizeEnrollmentRetry(){
        var saved=original();var live=marked(saved);
        var inventory=live.copy();inventory.getList("Items",10).getCompound(0).putInt("count",8);assertFalse(retry(inventory,saved));
        var moved=live.copy();moved.putInt("x",11);assertFalse(retry(moved,saved));
        var foreign=live.copy();foreign.getCompound(ENVELOPE).putString("unrelated_owner","new");assertFalse(retry(foreign,saved));
        var named=live.copy();named.putString("CustomName","different");assertFalse(retry(named,saved));
    }
    @Test void pendingAppliedMalformedAndForeignLiveMarkersRemainBlocked(){
        var saved=original();var live=marked(saved);
        var pending=live.copy();pending.getCompound(ENVELOPE).getCompound(KEY).putBoolean("pending",true);assertFalse(retry(pending,saved));
        var malformed=live.copy();malformed.getCompound(ENVELOPE).getCompound(KEY).remove("schema");assertFalse(retry(malformed,saved));
        var foreign=live.copy();foreign.getCompound(ENVELOPE).getCompound(KEY).putUUID("locker",new UUID(3,4));assertFalse(retry(foreign,saved));
        var applied=live.copy();applied.getCompound(ENVELOPE).getCompound(KEY).put("receipt",new CompoundTag());assertFalse(retry(applied,saved));
        var receipt=new CityLifeState.FoodIntakeReceipt(1,"warehouse",DESTINATION,CityLifeState.Good.REGIONAL_LEATHER,1,1);
        var identity=new RegionalLeatherHandoff.Locker(IDENTITY.identity(),IDENTITY.position(),INFRASTRUCTURE,DESTINATION,receipt);
        assertFalse(NativeRegionalLeatherLocker.unchangedBeforeEnrollment(live,saved,ENVELOPE,identity));
    }
    @Test void anySavedMarkerOrUnreadableEnvelopeMustUseExistingReconciliation(){
        var original=original();var live=marked(original);
        assertFalse(retry(live,live.copy()));
        var pending=live.copy();pending.getCompound(ENVELOPE).getCompound(KEY).putBoolean("pending",true);assertFalse(retry(live,pending));
        var malformed=original.copy();var data=new CompoundTag();data.putString(KEY,"invalid");malformed.put(ENVELOPE,data);assertFalse(retry(live,malformed));
        var wrongType=original.copy();wrongType.putString(ENVELOPE,"invalid");assertFalse(retry(live,wrongType));
        assertFalse(retry(live,null));assertFalse(retry(null,original));assertFalse(retry(original,original));
    }
}
