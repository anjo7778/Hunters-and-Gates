package com.huntersandgates.test;

import com.huntersandgates.classes.HunterClassAccess;
import com.huntersandgates.families.earth.FaultField;
import com.huntersandgates.families.fire.PowerFieldEntity;
import com.huntersandgates.families.gate_of_babylon.TreasuryController;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.network.SololevelingModVariables;

/** Disposable real ordinary Mage with an explicit old Transcendent record.
 * No retired ability is granted; tests assert refusal and separately exercise
 * actual class mechanics. It supplies no runtime receipt or progression claim. */
public final class RetiredClassFieldFixture implements AutoCloseable {
    public final GameTestHelper h;
    public final FamilyTestFixture nativeFixture;
    public final ServerPlayer player;
    private final String family;
    private final CompoundTag archive;
    private final List<LivingEntity> bodies=new ArrayList<>();
    private final Map<BlockPos,BlockState> blocks=new LinkedHashMap<>();
    private boolean closed;
    private final List<FamilyTestFixture> others=new ArrayList<>();
    public RetiredClassFieldFixture(GameTestHelper h,String family){
        this.h=h;this.family=family;nativeFixture=FamilyTestFixture.formationArena(h,PowerMastery.BEGINNER);player=nativeFixture.player;
        archive=PowerPortfolioNbt.write(PowerPortfolio.EMPTY.acquire(family).progress(family,FamilyProgress.BEGINNER.preserveLegacy(PowerMastery.TRANSCENDENT,Set.of())));
        try{
            h.assertTrue(net.solocraft.api.hunter.HunterClassRegistry.assign(player,net.solocraft.api.hunter.HunterClassRegistry.COMBAT_MAGE),"Actual ordinary native Mage fixture");
            state().Level=1;state().prevLevel=1;state().Intelligence=100;
            player.setData(PowerProfiles.FAMILY,"1:"+family);player.setData(PowerProfiles.PROGRESSION,archive.copy());
            PowerProfiles.ensureAwakening(player);state().MP=HunterMana.maximum(player);
            net.solocraft.util.CooldownManager.set(player,"mana_refresh",12000);preserved();
        }catch(RuntimeException|Error failure){close();throw failure;}
    }
    public SololevelingModVariables.PlayerVariables state(){return nativeFixture.state();}
    public void preserved(){h.assertTrue(archive.equals(player.getData(PowerProfiles.PROGRESSION))
                    &&player.getData(PowerProfiles.FAMILY).equals("1:"+family)&&PowerProgression.get(player).map(record->!record.owns(family)).orElse(true),
            "Actual native class mechanics preserve both complete historical attachments without independent research ownership");}
    public void deny(String id){
        h.assertTrue(!HunterClassAccess.permits(player,id),"This assertion is only for a retired or off-class entry, never a retained positive mechanic");
        var ability=PowerAbilities.byId(id);NativeHunterAccess.learn(player,ability.name());
        try{
            var before=state().serializeNBT(player.registryAccess()).copy();int runtime=PowerRuntime.activeCount(player),constructs=PowerCombat.activeConstructs(player);
            var hp=bodies.stream().map(LivingEntity::getHealth).toList();
            HunterAbilityRegistry.cast(player,ability.name());
            h.assertTrue(state().serializeNBT(player.registryAccess()).equals(before)&&runtime==PowerRuntime.activeCount(player)
                            &&constructs==PowerCombat.activeConstructs(player)&&!AbilityCooldowns.isOnCooldown(player,"huntersgates",id)
                            &&hp.equals(bodies.stream().map(LivingEntity::getHealth).toList()),"Copied old Transcendent entry cannot charge, create a source or damage the actual bodies: "+id);
            h.assertTrue(h.getLevel().getEntitiesOfClass(FaultField.class,player.getBoundingBox().inflate(64),field->field.ownedBy(player)).isEmpty()
                            &&h.getLevel().getEntitiesOfClass(PowerFieldEntity.class,player.getBoundingBox().inflate(64),field->field.ownedBy(player)).isEmpty()
                            &&h.getLevel().getEntitiesOfClass(TreasuryController.class,player.getBoundingBox().inflate(64),field->field.ownedBy(player)).isEmpty(),
                    "No retired fault, fire cell or treasury allocation enters the real world");preserved();
        }finally{NativeHunterAccess.forget(player,ability.name());}
    }
    public void cast(String id){
        h.assertTrue(HunterClassAccess.permits(player,id)&&NativeHunterAccess.hasLearned(player,PowerAbilities.byId(id).name()),"Actual current native class owns and learns its positive control");
        double before=HunterMana.current(player);HunterAbilityRegistry.cast(player,PowerAbilities.byId(id).name());
        h.assertTrue(HunterMana.current(player)==before-HunterMana.cost(player,PowerAbilities.byId(id).cost())
                        &&AbilityCooldowns.isOnCooldown(player,"huntersgates",id),"Genuine native class action pays once and starts its real cooldown: "+id);preserved();
    }
    public FamilyTestFixture own(FamilyTestFixture fixture){others.add(fixture);return fixture;}
    public <T extends LivingEntity>T track(T body){java.util.Objects.requireNonNull(body,"Actual native test entity must exist");bodies.add(body);return body;}
    public LivingEntity enemy(double distance){var target=track(FamilyTestFixture.enemy(h));target.setPos(player.position().add(0,0,distance));return target;}
    public void block(BlockPos local,Block block){var absolute=h.absolutePos(local);blocks.putIfAbsent(absolute,h.getLevel().getBlockState(absolute));h.getLevel().setBlockAndUpdate(absolute,block.defaultBlockState());}
    public void after(int ticks,Runnable action){h.runAfterDelay(ticks,()->{if(closed)return;try{action.run();}catch(RuntimeException|Error failure){try{close();}catch(RuntimeException|Error cleanup){failure.addSuppressed(cleanup);}throw failure;}});}
    @Override public void close(){if(closed)return;closed=true;try{PowerCombat.clear(player);bodies.forEach(LivingEntity::discard);blocks.forEach((pos,state)->h.getLevel().setBlockAndUpdate(pos,state));}finally{try{for(var other:others)other.close();}finally{nativeFixture.close();}}}
}
