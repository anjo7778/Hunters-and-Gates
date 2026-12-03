package com.huntersandgates.test;

import com.huntersandgates.policy.*;
import java.util.*;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.*;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class SansAuthorityPersistenceGameTests {
    private SansAuthorityPersistenceGameTests() {}
    @GameTest(template="empty",timeoutTicks=40)
    public static void oldWorldMigrationPreservesPolicyAndHasNoInventedAuthority(GameTestHelper h) {
        var old = new PowerPolicySavedData(PowerPolicy.defaults(), true).save(new CompoundTag(), h.getLevel().registryAccess());
        old.putInt("schema",1); old.remove("authority_fragments"); old.remove("authority_quests");
        var loaded = PowerPolicySavedData.load(old, h.getLevel().registryAccess());
        var next = loaded.save(new CompoundTag(), h.getLevel().registryAccess());
        h.assertTrue(loaded.healthy() && loaded.isDirty() && next.getInt("schema")==2
                && next.getLong("revision")==old.getLong("revision") && next.getString("policy_json").equals(old.getString("policy_json"))
                && next.get("holdings").equals(old.get("holdings")) && next.getList("authority_fragments",Tag.TAG_STRING).isEmpty(),
                "Old settings/claims survive migration; no level, old skill or schema migration creates Authority");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void nativeNbtRetainsConsumedFragmentAndClaimsAndQuarantinesDamage(GameTestHelper h) {
        var holder=PowerHolder.player(UUID.randomUUID()); var instance=UUID.randomUUID();
        var ledger=new AuthorityLedger();ledger.issue(holder,UUID.randomUUID(),instance);ledger.delivered(holder,instance);
        ledger.attune(holder,instance,UUID.randomUUID());ledger.claim(holder,UUID.randomUUID(),false);
        var tag=new PowerPolicySavedData(PowerPolicy.defaults(),false).save(new CompoundTag(),h.getLevel().registryAccess());
        var rows=new ListTag(); ledger.fragmentRows().forEach(s->rows.add(StringTag.valueOf(s)));tag.put("authority_fragments",rows);
        var restored=PowerPolicySavedData.load(tag,h.getLevel().registryAccess());
        h.assertTrue(restored.healthy()&&restored.save(new CompoundTag(),h.getLevel().registryAccess()).equals(tag),
                "Native NBT round trip retains exact spent instance and immutable claim receipts");
        var damaged=tag.copy();damaged.getList("authority_fragments",Tag.TAG_STRING).add(StringTag.valueOf(ledger.fragmentRows().getFirst()));
        var quarantine=PowerPolicySavedData.load(damaged,h.getLevel().registryAccess());
        h.assertTrue(!quarantine.healthy()&&!quarantine.isDirty()
                &&quarantine.save(new CompoundTag(),h.getLevel().registryAccess()).equals(damaged),
                "Duplicate fragment receipts quarantine the original rather than resetting or granting again");
        h.succeed();
    }
}
