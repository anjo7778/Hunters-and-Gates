package com.huntersandgates.test;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.families.sans.gametest.SansAuthorityQualificationFixture;
import com.huntersandgates.families.sans.gametest.mixin.JudgmentStoreTestAccess;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.AuthorityTransactions;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerCombat;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

/** Native admission rejects plausible but unclaimed endgame state. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class SansAuthorityAdmissionGameTests {
    @GameTest(template="formation_arena",batch="sans_authority_admission",setupTicks=4,timeoutTicks=40)
    public static void copiedCertificatesAndLegacySkillCannotGrantAuthorityOrSpendNativeResources(GameTestHelper h) {
        try (var f=FormationGameTests.prepare(h,PowerMastery.TRANSCENDENT)) {
            var target=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(8,2,18));target.setNoGravity(true);
            try {
                SansAuthorityQualificationFixture.transcendentWithPendingFragment(f.player);
                for(int x=1;x<31;x++)for(int z=1;z<31;z++)h.setBlock(new BlockPos(x,1,z),Blocks.STONE);
                f.player.setNoGravity(false);f.player.setOnGround(true);f.player.doTick();
                var patch=EpicFightCapabilities.getServerPlayerPatch(f.player);patch.toEpicFightMode(false);patch.setModelYRot(0,true);
                patch.setStamina(patch.getMaxStamina());
                h.assertTrue(NativeHunterAccess.isValidTarget(f.player,target)&&SansBlasterProfiles.aimed(f.player,64)==target,
                        "Rejection has a real permitted aimed hostile and an idle native combat owner");
                var legacy=PowerCatalog.get().abilities().get("sans_authority");
                if(!NativeHunterAccess.hasLearned(f.player,legacy.name()))NativeHunterAccess.learn(f.player,legacy.name());
                h.assertTrue(NativeHunterAccess.hasLearned(f.player,legacy.name()),"The preserved legacy Authority skill really exists in native learned skills");
                // This deliberately untrusted certificate copy has no accompanying
                // fragment custody, attunement or trial claim in the world ledger.
                f.player.setData(JudgmentStoreTestAccess.state().get(),new JudgmentTrialProgress(f.player.getUUID(),15,null,null,0).encode());
                h.assertTrue(!SansQualification.trueAuthority(f.player)&&!SansQualification.godQualified(f.player)
                        &&AuthorityTransactions.attuned(f.player).isEmpty(),"Copied certificate bits and a learned legacy skill cannot manufacture ledger claims");
                f.state().Mana=HunterMana.maximum(f.player);f.state().MP=f.state().Mana;
                double before=HunterMana.current(f.player);
                for(String id:List.of("sans_absolute_dominion","sans_final_judgment","sans_infinite_corridor","sans_gaster_armageddon")) {
                    var ability=PowerCatalog.get().abilities().get(id);
                    if(!NativeHunterAccess.hasLearned(f.player,ability.name()))NativeHunterAccess.learn(f.player,ability.name());
                    h.assertTrue(NativeHunterAccess.hasLearned(f.player,ability.name()),"The rejection must survive an already learned native root: "+id);
                    h.assertTrue(!SansRoadmapRules.eligible(f.player,ability),"The actual new qualification gate rejects the learned root: "+id);
                    HunterAbilityRegistry.cast(f.player,ability.name());
                    h.assertTrue(HunterMana.current(f.player)==before&&!AbilityCooldowns.isOnCooldown(f.player,"huntersgates",id),
                            "Unclaimed root admission changes no native resource or cooldown: "+id);
                }
                h.assertTrue(!SansCorridorController.select(f.player,0,true)
                        &&h.getLevel().getEntitiesOfClass(SansGasterController.class,f.player.getBoundingBox().inflate(48),s->s.ownedBy(f.player)).isEmpty()
                        &&h.getLevel().getEntitiesOfClass(SansSpatialFieldController.class,f.player.getBoundingBox().inflate(48),s->s.ownedBy(f.player)).isEmpty()
                        &&h.getLevel().getEntitiesOfClass(SansCorridorController.class,f.player.getBoundingBox().inflate(48),s->s.ownedBy(f.player)).isEmpty(),
                        "Rejected admission creates no endgame source or portal endpoint");
                h.assertTrue(NativeHunterAccess.hasLearned(f.player,legacy.name()),"Rejecting new qualification preserves the legacy learned skill");
            } finally {
                PowerCombat.clear(f.player);SansCorridorController.clearSelection(f.player);
                SansAuthorityQualificationFixture.releaseNativeClaim(f.player);
                target.discard();
            }
        }
        h.succeed();
    }

    @GameTest(template="formation_arena",batch="sans_authority_admission",setupTicks=4,timeoutTicks=40)
    public static void forgedAndUndeliveredFragmentInstancesCannotAttuneOrConsume(GameTestHelper h) {
        try (var f=FormationGameTests.prepare(h,PowerMastery.TRANSCENDENT)) {
            try {
                SansAuthorityQualificationFixture.transcendentWithPendingFragment(f.player);
                var reward=AuthorityTransactions.reward(f.player).orElseThrow();
                for(UUID instance:List.of(UUID.randomUUID(),reward.instance())) {
                    var stack=new ItemStack(SansAuthorityProgression.FRAGMENT.get());
                    var tag=new CompoundTag();tag.putUUID("huntersgates_judgment_fragment",instance);
                    stack.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));
                    f.player.setItemInHand(InteractionHand.MAIN_HAND,stack);
                    h.assertTrue(SansAuthorityProgression.instance(stack).filter(instance::equals).isPresent(),
                            "Forged fixture has the actual item type and a plausible immutable instance token");
                    SansAuthorityProgression.attune(f.player,stack);
                    h.assertTrue(stack.getCount()==1&&!SansAuthorityProgression.hasAttunement(f.player)
                            &&!SansQualification.trueAuthority(f.player),"An unrecorded or not-yet-delivered token cannot consume or grant attunement");
                }
                var after=AuthorityTransactions.reward(f.player).orElseThrow();
                h.assertTrue(after.equals(reward)&&!after.delivered()&&after.available(),
                        "Rejected physical copies cannot mutate or consume the genuine pending reward");
            } finally {
                SansAuthorityQualificationFixture.releaseNativeClaim(f.player);
            }
        }
        h.succeed();
    }
}
