package com.huntersandgates.families.nen.gametest;
import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.test.FamilyTestFixture;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NenGyoGameTests {
    private static final String ID="nen_gyo_strike";
    private static FamilyTestFixture prepare(GameTestHelper h){
        var f=FamilyTestFixture.formationArena(h,PowerMastery.INTERMEDIATE);
        PowerProfiles.assignForTest(f.player,PowerFamily.fromId("nen").orElseThrow());
        var old=PowerProgression.get(f.player).orElseThrow();var progress=old.families().get("nen");
        var next=old.progress("nen",progress.preserveLegacy(PowerMastery.INTERMEDIATE,progress.legacyAbilities()));
        if(!next.equals(old)&&!PowerProgression.updatePlayer(f.player,old.revision(),next))throw new AssertionError("Cannot seed component fixture");
        PowerProfiles.ensureAwakening(f.player);f.state().MP=HunterMana.maximum(f.player);
        net.solocraft.util.CooldownManager.set(f.player,"mana_refresh",12000);return f;
    }
    private static long slashes(FamilyTestFixture f){return f.player.serverLevel().getEntitiesOfClass(PowerEffectEntity.class,
            f.player.getBoundingBox().inflate(8),e->e.ownedBy(f.player)&&e.sourceAbility().equals(ID)&&e.style()==PowerEffectEntity.SLASH).size();}
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void realNativeMeleeConsumesOneAuraWithoutReplacingWeaponCombat(GameTestHelper h){
        try(var f=prepare(h)){
            var target=FamilyTestFixture.enemy(h);target.setPos(f.player.position().add(0,0,2));
            double before=HunterMana.current(f.player);HunterAbilityRegistry.cast(f.player,PowerAbilities.byId(ID).name());
            double paid=HunterMana.current(f.player);float health=target.getHealth();
            h.assertTrue(paid<before&&PowerOperations.has(f.player,PowerCatalog.Operator.COUNTER),"One real native payment prepares the finite next-hit aura");
            f.player.attack(target);
            h.assertTrue(target.getHealth()<health&&!PowerOperations.has(f.player,PowerCatalog.Operator.COUNTER)&&slashes(f)==1,
                    "An actual native melee event consumes the aura and creates one canonical contact effect");
            target.invulnerableTime=0;float after=target.getHealth();f.player.attack(target);
            h.assertTrue(target.getHealth()<after&&slashes(f)==1&&HunterMana.current(f.player)==paid,
                    "A later ordinary hit remains native combat and cannot repeat the paid aura effect");
            target.discard();PowerCombat.clear(f.player);
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=140)
    public static void unusedAuraExpiresWithoutDamageRefundOrAutomaticAttack(GameTestHelper h){
        var f=prepare(h);var target=FamilyTestFixture.enemy(h);float health=target.getHealth();
        HunterAbilityRegistry.cast(f.player,PowerAbilities.byId(ID).name());double paid=HunterMana.current(f.player);
        h.runAfterDelay(90,()->{
            try{
                h.assertTrue(!PowerOperations.has(f.player,PowerCatalog.Operator.COUNTER)&&target.getHealth()==health
                        &&slashes(f)==0&&HunterMana.current(f.player)==paid,"Idle preparation expires without automatic damage, free energy or a fabricated hit");
                PowerCombat.clear(f.player);target.discard();f.close();h.succeed();
            }catch(Throwable error){PowerCombat.clear(f.player);target.discard();f.close();throw error;}
        });
    }
}
