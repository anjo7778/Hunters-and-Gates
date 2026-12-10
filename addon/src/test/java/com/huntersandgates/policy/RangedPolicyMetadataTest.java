package com.huntersandgates.policy;

import com.huntersandgates.families.sans.ranged.RangedWorldVersion;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Controlled typed native NBT component checks, not offline world adoption,
 * actor custody, live mode activation, earned Authority or runtime acceptance. */
class RangedPolicyMetadataTest {
    private static final PowerHolder OWNER=PowerHolder.player(UUID.fromString("4180e213-6ac6-42ea-8fb8-0752adf81f17"));
    private static CompoundTag legacy(){
        var owner=new PowerPolicySavedData(PowerPolicy.defaults(),true);
        assertTrue(owner.observe(OWNER,"sans"));
        var tag=owner.save(new CompoundTag(),null);
        tag.putLong("revision",7);
        return tag;
    }
    private static CompoundTag ranged(){
        var tag=legacy();tag.putInt("schema",2);tag.putInt("shared_progression_version",1);
        tag.putInt(RangedWorldVersion.KEY,1);return tag;
    }
    private static void rejectsUnchanged(CompoundTag tag){
        var original=tag.copy();var loaded=PowerPolicySavedData.load(tag,null);
        assertFalse(loaded.healthy());assertEquals(0,loaded.sansRangedVersion());
        assertEquals(original,loaded.save(new CompoundTag(),null));assertEquals(original,tag);
    }
    @Test void freshAndLegacyDefaultsNeverAdoptAnotherMode(){
        var initial=new PowerPolicySavedData(PowerPolicy.defaults(),false);
        var tag=initial.save(new CompoundTag(),null);
        assertEquals(1,tag.getInt("schema"));assertEquals(0,initial.sharedProgressionVersion());
        assertEquals(0,initial.sansRangedVersion());assertFalse(tag.contains(RangedWorldVersion.KEY));
        var loaded=PowerPolicySavedData.load(legacy(),null);
        assertTrue(loaded.healthy());assertEquals(0,loaded.sansRangedVersion());
        assertTrue(loaded.ownership().families(OWNER).contains("sans"));
    }
    @Test void onlyCompleteRangedAndSharedMetadataRoundTripsUnderTheSameOwner(){
        var original=ranged();var loaded=PowerPolicySavedData.load(original,null);
        assertTrue(loaded.healthy());assertEquals(1,loaded.sharedProgressionVersion());
        assertEquals(1,loaded.sansRangedVersion());assertEquals(7,loaded.revision());
        var saved=loaded.save(new CompoundTag(),null);
        assertEquals(2,saved.getInt("schema"));assertEquals(1,saved.getInt(RangedWorldVersion.KEY));
        assertEquals(original.get("holdings"),saved.get("holdings"));
        assertEquals(original.getString("policy_json"),saved.getString("policy_json"));
    }
    @Test void unrelatedRootAndPerHolderTypedFieldsAreNotLostOnSave(){
        var original=ranged();original.putByteArray("unrelated_extension",new byte[]{4,7,2});
        var extra=new CompoundTag();extra.putLong("unchanged_counter",5_000_000_001L);
        original.put("unrelated_nested",extra);
        ((ListTag)original.get("holdings")).getCompound(0).putString("unrelated_holder_extension","keep-exact");
        var loaded=PowerPolicySavedData.load(original,null);assertTrue(loaded.healthy());
        var saved=loaded.save(new CompoundTag(),null);
        assertArrayEquals(original.getByteArray("unrelated_extension"),saved.getByteArray("unrelated_extension"));
        assertEquals(extra,saved.getCompound("unrelated_nested"));
        assertEquals("keep-exact",saved.getList("holdings",10).getCompound(0).getString("unrelated_holder_extension"));
        saved.getCompound("unrelated_nested").putLong("unchanged_counter",0);
        assertEquals(extra,loaded.save(new CompoundTag(),null).getCompound("unrelated_nested"));
    }
    @Test void futureVersionAndFutureSchemaRemainQuarantinedExactly(){
        var futureVersion=ranged();futureVersion.putInt(RangedWorldVersion.KEY,2);rejectsUnchanged(futureVersion);
        var futureSchema=ranged();futureSchema.putInt("schema",3);rejectsUnchanged(futureSchema);
    }
    @Test void incompleteDependencyAndLegacySchemaCannotActivateRangedMode(){
        var missing=ranged();missing.remove("shared_progression_version");rejectsUnchanged(missing);
        var sharedZero=ranged();sharedZero.putInt("shared_progression_version",0);rejectsUnchanged(sharedZero);
        var oldSchema=ranged();oldSchema.putInt("schema",1);rejectsUnchanged(oldSchema);
        var missingRanged=ranged();missingRanged.remove(RangedWorldVersion.KEY);rejectsUnchanged(missingRanged);
    }
    @Test void malformedTypesAndNativeOwnershipStillQuarantineTheWholeOriginal(){
        var mistyped=ranged();mistyped.putString(RangedWorldVersion.KEY,"1");rejectsUnchanged(mistyped);
        var owner=ranged();owner.getList("holdings",10).getCompound(0).putString("holder","unknown-owner-kind");
        rejectsUnchanged(owner);
    }
}
