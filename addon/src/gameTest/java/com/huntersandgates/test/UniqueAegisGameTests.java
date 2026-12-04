package com.huntersandgates.test;

import com.huntersandgates.equipment.*;
import com.huntersandgates.test.equipment.AegisGameTestDiscoveryFixture;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class UniqueAegisGameTests {
    @GameTest(template="empty",batch="equipment_unique_artifact",timeoutTicks=80)
    public static void worldUniqueAegisHasOneIdentityAndGuardedPaidTokenTransitions(GameTestHelper helper){
        try(var a=TestHunters.awakened(helper);var b=TestHunters.awakened(helper);var c=TestHunters.awakened(helper)){
            var owner=a.player;var receiver=b.player;var outsider=c.player;
            var ledger=UniqueAegisLedger.get(owner.getServer());
            helper.assertTrue(ledger.healthy()&&!ledger.issued(),"Fresh disposable world unique ledger");
            var frame=ArtifactContent.AEGIS_FRAME.get();
            owner.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(frame));
            receiver.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(frame));
            frame.use(helper.getLevel(),owner,InteractionHand.MAIN_HAND);
            helper.assertTrue(!ledger.discovered()&&owner.getMainHandItem().is(frame),
                "Manufacturing a shell alone never creates an exceptional item");
            owner.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(ArtifactContent.AEGIS_CORE.get()));
            frame.use(helper.getLevel(),owner,InteractionHand.MAIN_HAND);
            helper.assertTrue(!ledger.discovered()&&owner.getMainHandItem().is(frame)
                &&owner.getOffhandItem().is(ArtifactContent.AEGIS_CORE.get()),"Unstamped core does not authenticate");
            // Ordinary attributed deaths, even with copied-looking runtime data,
            // must not establish exceptional provenance or consume the world claim.
            var crystalLedger=ExceptionalCrystalLedger.get(owner.getServer());
            int previousCrystalReceipts=crystalLedger.size();
            var treasureLedger=ExceptionalTreasureLedger.get(owner.getServer());
            int previousTreasureReceipts=treasureLedger.size();
            var ordinary=net.minecraft.world.entity.EntityType.ZOMBIE.create(helper.getLevel());
            helper.assertTrue(ordinary!=null,"Actual ordinary mob fixture");
            var pos=helper.absolutePos(new net.minecraft.core.BlockPos(2,2,2));
            ordinary.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);ordinary.setNoAi(true);
            helper.assertTrue(helper.getLevel().addFreshEntity(ordinary),"Spawn actual ordinary mob through native admission");
            try{
                // The actual native spawn gate can reject a forged dungeon
                // identity at spawn. Exercise the independent death/payout
                // boundary by adding the forged-looking markers after a real
                // ordinary spawn, without creating a native encounter.
                ordinary.getPersistentData().putBoolean(net.solocraft.dungeon.runtime.DungeonMobLevelAdapter.RUNTIME_SPAWN_TAG,true);
                ordinary.getPersistentData().putString(net.solocraft.dungeon.runtime.DungeonMobLevelAdapter.INSTANCE_TAG,java.util.UUID.randomUUID().toString());
                ordinary.getPersistentData().putString(net.solocraft.dungeon.runtime.DungeonMobLevelAdapter.ENCOUNTER_TAG,"fake_boss");
                ordinary.getPersistentData().putString(net.solocraft.dungeon.runtime.DungeonMobLevelAdapter.MARKER_TAG,"fake_marker");
                ordinary.setHealth(.25F);
                ordinary.hurt(helper.getLevel().damageSources().playerAttack(owner),1000F);
                helper.assertTrue(!ordinary.isAlive()&&!ledger.discovered()&&crystalLedger.size()==previousCrystalReceipts&&treasureLedger.size()==previousTreasureReceipts
                    &&helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                        new net.minecraft.world.phys.AABB(pos).inflate(4),e->e.getItem().is(ArtifactContent.AEGIS_CORE.get())
                            ||e.getItem().is(RankedCrystalContent.OMEGA.item().get())||e.getItem().is(RankedCrystalContent.GOD.item().get())
                            ||ExceptionalTreasureRules.table().stream().anyMatch(row->row.id().equals(
                                net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(e.getItem().getItem()).toString()))).isEmpty(),
                    "Ordinary or forged-looking mob death has no authentic core or exceptional crystal payout");
            }finally{ordinary.discard();}
            // The receipt fixture exercises restoration and ownership, not natural God loot.
            var authentic=AegisGameTestDiscoveryFixture.seed(owner);
            var found=ledger.discovery().orElseThrow();
            var foundSaved=ledger.save(new CompoundTag(),helper.getLevel().registryAccess());
            var foundLoaded=UniqueAegisLedger.load(foundSaved,helper.getLevel().registryAccess());
            helper.assertTrue(foundLoaded.discovery().filter(found::equals).isPresent()&&!foundLoaded.issued()
                &&NativeAegisDiscovery.authentic(foundLoaded.discovery().orElseThrow(),owner.getUUID(),authentic)
                &&!NativeAegisDiscovery.authentic(found,receiver.getUUID(),authentic),"Unrestored discovery persists and belongs to original finder");
            npcFirstIssuanceRefusals(helper,owner);
            helper.assertTrue(UniqueAegisLedger.get(owner.getServer())==ledger
                &&ledger.save(new CompoundTag(),helper.getLevel().registryAccess()).equals(foundSaved),
                "Synthetic NPC refusal scope restores the exact preceding player component ledger and discovery unchanged");
            receiver.setItemInHand(InteractionHand.OFF_HAND,authentic.copy());
            frame.use(helper.getLevel(),receiver,InteractionHand.MAIN_HAND);
            helper.assertTrue(!ledger.issued()&&receiver.getMainHandItem().is(frame)
                &&ItemStack.matches(receiver.getOffhandItem(),authentic),"Foreign copied discovered core cannot restore");
            owner.setItemInHand(InteractionHand.OFF_HAND,authentic.copy());
            frame.use(helper.getLevel(),owner,InteractionHand.MAIN_HAND);
            var minted=owner.getMainHandItem().copy();var first=ledger.current().orElseThrow();
            helper.assertTrue(minted.is(ArtifactContent.ETERNAL_AEGIS.get())&&UniqueAegisService.authorized(first,owner.getUUID(),minted)
                &&first.identity().equals(found.identity())&&owner.getOffhandItem().isEmpty(),
                "Actual shell and authentic core consumed to restore exactly the discovered lineage");
            frame.use(helper.getLevel(),receiver,InteractionHand.MAIN_HAND);
            helper.assertTrue(receiver.getMainHandItem().is(frame)&&ledger.current().filter(first::equals).isPresent(),"Second actual precursor cannot mint another");
            outsider.setItemInHand(InteractionHand.MAIN_HAND,minted.copy());
            ArtifactContent.ETERNAL_AEGIS.get().use(helper.getLevel(),outsider,InteractionHand.MAIN_HAND);
            helper.assertTrue(!outsider.hasEffect(MobEffects.ABSORPTION)&&ledger.current().filter(first::equals).isPresent(),"Foreign copied token is inert");
            owner.setItemInHand(InteractionHand.OFF_HAND,minted.copy());
            ArtifactContent.ETERNAL_AEGIS.get().use(helper.getLevel(),owner,InteractionHand.MAIN_HAND);
            var used=ledger.current().orElseThrow();
            var current=owner.getMainHandItem().copy();
            helper.assertTrue(owner.hasEffect(MobEffects.ABSORPTION)&&owner.getAbsorptionAmount()>=8F
                &&used.identity().equals(first.identity())&&used.revision()==first.revision()+1
                &&!used.token().equals(first.token())&&UniqueAegisService.authorized(used,owner.getUUID(),current)
                &&!UniqueAegisService.authorized(used,owner.getUUID(),minted),"Actual unique ward and stale bearer invalidation");
            owner.removeEffect(MobEffects.ABSORPTION);owner.setAbsorptionAmount(0);
            owner.getCooldowns().removeCooldown(ArtifactContent.ETERNAL_AEGIS.get());
            ArtifactContent.ETERNAL_AEGIS.get().use(helper.getLevel(),owner,InteractionHand.OFF_HAND);
            helper.assertTrue(!owner.hasEffect(MobEffects.ABSORPTION)&&ledger.current().filter(used::equals).isPresent(),"Same-owner clone cannot replay");
            receiver.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            helper.assertTrue(!UniqueAegisService.accept(receiver,owner)&&UniqueAegisService.offer(owner,receiver)
                &&!UniqueAegisService.accept(outsider,owner),"Recipient consent required and third party denied");
            helper.assertTrue(UniqueAegisService.accept(receiver,owner)&&owner.getMainHandItem().isEmpty(),"Exact physical handoff succeeds once");
            var transferred=ledger.current().orElseThrow();var received=receiver.getMainHandItem();
            helper.assertTrue(transferred.identity().equals(first.identity())&&transferred.owner().equals(receiver.getUUID())
                &&transferred.revision()==used.revision()+1&&transferred.readyAt()==used.readyAt()
                &&UniqueAegisService.authorized(transferred,receiver.getUUID(),received)
                &&!UniqueAegisService.authorized(transferred,owner.getUUID(),current)
                &&!UniqueAegisService.accept(receiver,owner),"Transfer retains identity and world cooldown, revokes all earlier copies");
            ArtifactContent.ETERNAL_AEGIS.get().use(helper.getLevel(),receiver,InteractionHand.MAIN_HAND);
            helper.assertTrue(!receiver.hasEffect(MobEffects.ABSORPTION),"Recipient cannot reset the world's cooldown");
            var saved=ledger.save(new CompoundTag(),helper.getLevel().registryAccess());
            var loaded=UniqueAegisLedger.load(saved,helper.getLevel().registryAccess());
            var stack=ItemStack.parse(helper.getLevel().registryAccess(),received.save(helper.getLevel().registryAccess())).orElseThrow();
            helper.assertTrue(loaded.issued()&&loaded.current().filter(transferred::equals).isPresent()
                &&UniqueAegisService.authorized(loaded.current().orElseThrow(),receiver.getUUID(),stack),"Real serialized ledger and item agree");
            var legacy=saved.copy();legacy.putInt("schema",1);legacy.remove("discovery");
            var migrated=UniqueAegisLedger.load(legacy,helper.getLevel().registryAccess());
            helper.assertTrue(migrated.healthy()&&migrated.issued()&&migrated.discovery().isEmpty()
                &&migrated.current().filter(transferred::equals).isPresent(),
                "Already-issued legacy relics retain exact ownership without invented history");
            var brokenDiscovery=saved.copy();brokenDiscovery.getCompound("discovery").putUUID("identity",java.util.UUID.randomUUID());
            helper.assertTrue(!UniqueAegisLedger.load(brokenDiscovery,helper.getLevel().registryAccess()).healthy(),
                "Mismatched restored discovery and active claim fail closed");
            var malformed=saved.copy();malformed.remove("claim");
            var blocked=UniqueAegisLedger.load(malformed,helper.getLevel().registryAccess());
            helper.assertTrue(!blocked.healthy()&&blocked.issued()&&blocked.current().isEmpty()
                &&blocked.save(new CompoundTag(),helper.getLevel().registryAccess()).equals(malformed),"Malformed saved ownership fails closed and remains preserved");
            helper.assertTrue(helper.getLevel().getRecipeManager().byKey(ResourceLocation.parse("huntersgates:eternal_aegis")).isEmpty()
                &&helper.getLevel().getRecipeManager().byKey(ResourceLocation.parse("huntersgates:aegis_core")).isEmpty(),
                "Active world-unique item and authentic core have no repeatable recipes");
        }
        helper.succeed();
    }

    /** Service-boundary fault injection, not native NPC admission or God acquisition evidence. */
    private static void npcFirstIssuanceRefusals(GameTestHelper helper,net.minecraft.server.level.ServerPlayer context){
        var finder=java.util.UUID.randomUUID();
        AegisGameTestDiscoveryFixture.withIsolatedNpcReceipt(context,finder,authentic->{
            var ledger=UniqueAegisLedger.get(context.getServer());var discovery=ledger.discovery().orElseThrow();
            var before=ledger.save(new CompoundTag(),helper.getLevel().registryAccess());
            var canonical=net.minecraft.world.entity.EntityType.ZOMBIE.create(helper.getLevel());
            var other=net.minecraft.world.entity.EntityType.ZOMBIE.create(helper.getLevel());
            helper.assertTrue(canonical!=null&&other!=null,"Two actual bodies for the synthetic caller-authorization policy");
            try{
                var position=helper.absolutePos(new net.minecraft.core.BlockPos(2,2,2));
                canonical.setPos(position.getX()+.5,position.getY(),position.getZ()+.5);canonical.setNoAi(true);
                other.setPos(position.getX()+1.5,position.getY(),position.getZ()+.5);other.setNoAi(true);
                helper.assertTrue(helper.getLevel().addFreshEntity(canonical)&&helper.getLevel().addFreshEntity(other),
                    "Both controlled service-test bodies are actually loaded before authorization");
                // The public service delegates native canonicity to its caller.
                // This explicit fixture policy exercises that boundary without
                // inventing Society profiles, raid tags or genuine loot evidence.
                java.util.function.Predicate<net.minecraft.world.entity.LivingEntity> authorized=actor->actor==canonical
                    &&helper.getLevel().getEntity(canonical.getUUID())==canonical;
                var unchanged=new RefusedAwakeningInputs(authentic,false);
                var originalFrame=unchanged.frame().copy();var originalCore=unchanged.core().copy();
                helper.assertTrue(UniqueAegisService.awakenNpc(canonical,finder,unchanged,actor->false)==ArtifactActivation.Result.INELIGIBLE
                    &&UniqueAegisService.awakenNpc(other,finder,unchanged,authorized)==ArtifactActivation.Result.INELIGIBLE
                    &&UniqueAegisService.awakenNpc(context,finder,unchanged,actor->true)==ArtifactActivation.Result.INELIGIBLE
                    &&unchanged.replacements==0&&ItemStack.matches(unchanged.frame(),originalFrame)
                    &&ItemStack.matches(unchanged.core(),originalCore)
                    &&ledger.save(new CompoundTag(),helper.getLevel().registryAccess()).equals(before),
                    "Unauthorized, noncanonical and player actors cannot reserve a claim or consume either synthetic original");
                helper.assertTrue(UniqueAegisService.awakenNpc(canonical,context.getUUID(),unchanged,authorized)==ArtifactActivation.Result.INELIGIBLE
                    &&unchanged.replacements==0&&ItemStack.matches(unchanged.frame(),originalFrame)
                    &&ItemStack.matches(unchanged.core(),originalCore)
                    &&ledger.save(new CompoundTag(),helper.getLevel().registryAccess()).equals(before),
                    "An accepted body cannot substitute another stable owner for the discovered core finder");
                helper.assertTrue(UniqueAegisService.awakenNpc(canonical,finder,unchanged,authorized)==ArtifactActivation.Result.SLOT_CHANGED
                    &&unchanged.replacements==1&&ItemStack.matches(unchanged.frame(),originalFrame)
                    &&ItemStack.matches(unchanged.core(),originalCore)&&!ledger.issued()&&ledger.current().isEmpty()
                    &&ledger.save(new CompoundTag(),helper.getLevel().registryAccess()).equals(before),
                    "Refusing the custody replacement with both originals untouched rolls back only the new claim");

                var partial=new RefusedAwakeningInputs(authentic,true);
                helper.assertTrue(UniqueAegisService.awakenNpc(canonical,finder,partial,authorized)==ArtifactActivation.Result.SLOT_CHANGED,
                    "An injected frame-only write is a failed partial replacement, never a successful awakening");
                var reserved=ledger.current().orElseThrow();
                helper.assertTrue(partial.replacements==1&&partial.frame().is(ArtifactContent.ETERNAL_AEGIS.get())
                    &&ItemStack.matches(partial.core(),originalCore)&&ledger.issued()
                    &&reserved.identity().equals(discovery.identity())&&reserved.owner().equals(finder)&&reserved.revision()==0
                    &&UniqueAegisService.authorized(reserved,finder,partial.frame()),
                    "A partially written original retains the one reserved world identity even though its old core remains");
                var second=new RefusedAwakeningInputs(authentic,true);
                helper.assertTrue(UniqueAegisService.awakenNpc(canonical,finder,second,authorized)==ArtifactActivation.Result.UNAVAILABLE
                    &&second.replacements==0&&ItemStack.matches(second.frame(),originalFrame)
                    &&ItemStack.matches(second.core(),originalCore)&&ledger.current().filter(reserved::equals).isPresent()
                    &&ledger.discovery().filter(discovery::equals).isPresent()
                    &&UniqueAegisService.authorized(reserved,finder,partial.frame()),
                    "The remaining copied core and a second frame cannot mint again after an uncertain partial write");
            }finally{canonical.discard();other.discard();}
        });
    }

    /** Deliberately refuses either before mutation or after only the frame write. */
    private static final class RefusedAwakeningInputs implements UniqueAegisService.AwakeningAccess {
        private ItemStack frame=new ItemStack(ArtifactContent.AEGIS_FRAME.get());
        private final ItemStack core;
        private final boolean partial;
        private int replacements;
        private RefusedAwakeningInputs(ItemStack core,boolean partial){this.core=core.copy();this.partial=partial;}
        public ItemStack frame(){return frame;}
        public ItemStack core(){return core;}
        public boolean replace(ItemStack expectedFrame,ItemStack expectedCore,ItemStack restored){
            if(!ItemStack.matches(frame,expectedFrame)||!ItemStack.matches(core,expectedCore))
                throw new AssertionError("Fault injection must receive the unchanged original inputs");
            replacements++;
            if(partial)frame=restored.copy();
            return false;
        }
    }
}
