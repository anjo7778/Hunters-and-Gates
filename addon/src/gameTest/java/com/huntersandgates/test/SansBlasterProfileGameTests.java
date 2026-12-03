package com.huntersandgates.test;

import com.huntersandgates.entity.*;
import com.huntersandgates.families.sans.SansBlasterProfiles;
import com.huntersandgates.families.sans.SansBlasterProfiles.Profile;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Paid survival casts through the real transformed native registry and damage reductions. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class SansBlasterProfileGameTests {
    private static TestHunters prepare(GameTestHelper h){
        var f=FormationGameTests.prepare(h,PowerMastery.MASTER);f.state().Level=81;f.state().prevLevel=81;
        PowerProfiles.ensureAwakening(f.player);PowerProfiles.ensureAwakening(f.player);
        f.state().MP=HunterMana.maximum(f.player);net.solocraft.util.CooldownManager.set(f.player,"mana_refresh",12000);
        f.player.getFoodData().setFoodLevel(10);f.player.getFoodData().setSaturation(0);return f;
    }
    private static PowerConstructEntity single(GameTestHelper h,TestHunters f){
        var sources=h.getLevel().getEntitiesOfClass(PowerConstructEntity.class,f.player.getBoundingBox().inflate(12),e->e.ownedBy(f.player)&&e.kind()==PowerConstructEntity.BLASTER);
        h.assertTrue(sources.size()==1,"Exactly one native paid blaster source, found "+sources.size());return sources.getFirst();
    }
    private static int nativePrice(TestHunters f,String id,double multiplier){return (int)Math.ceil(HunterMana.cost(f.player,PowerAbilities.byId(id).cost())*multiplier-1e-9);}
    private static void close(TestHunters f,LivingEntity target){PowerCombat.clear(f.player);target.discard();f.close();}

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void profileQuoteRevalidatesActualNativeEntitlementBetweenCalls(GameTestHelper h){
        try(var f=prepare(h);var other=prepare(h)){
            String id="sans_twin_blasters";
            h.assertTrue(SansBlasterProfiles.extended(f.player,true)
                    &&SansBlasterProfiles.mix(f.player,id,List.of(Profile.PHANTOM,Profile.TITAN)),
                    "A native Master captures two distinct earned extended profiles");
            var quote=SansBlasterProfiles.snapshot(f.player,PowerCatalog.get().abilities().get(id));
            long tick=h.getLevel().getGameTime();
            h.assertTrue(quote.eligible(f.player)&&quote.range(f.player,0)==128&&quote.range(f.player,1)==256,
                    "The captured Phantom and Titan retain their distinct native Master ranges");
            h.assertTrue(!quote.eligible(null)&&!quote.eligible(other.player),"The immutable quote still belongs only to its original actor");
            f.state().Level=80;f.state().prevLevel=80;
            h.assertTrue(SansBlasterProfiles.available(f.player,Profile.PHANTOM)&&!SansBlasterProfiles.available(f.player,Profile.TITAN)
                    &&!quote.eligible(f.player)&&quote.maximumRange(f.player)==0,
                    "The next invocation observes revoked native Titan eligibility and exposes no range");
            f.state().Level=81;f.state().prevLevel=81;
            h.assertTrue(h.getLevel().getGameTime()==tick&&quote.eligible(f.player)&&quote.range(f.player,1)==256,
                    "Restoring native entitlement in the same server tick revalidates the unchanged quote afresh");
        }h.succeed();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void profileNativeAdmissionRetainsMixedQuoteAcrossPreferenceChanges(GameTestHelper h){
        try(var f=prepare(h)){
            var target=FormationGameTests.enemy(h);String id="sans_twin_blasters";
            try{
                h.assertTrue(SansBlasterProfiles.mix(f.player,id,List.of(Profile.PHANTOM,Profile.TITAN)),"Both earned variants form an exact two-node quote");
                int price=nativePrice(f,id,(.70+2.75)/2);double before=HunterMana.current(f.player);
                var receipts=new ArrayList<NativeCastCommits.Receipt>();int[] joined={0};
                Consumer<EntityJoinLevelEvent> change=event->{if(event.getEntity() instanceof PowerFormationEntity source&&source.ownedBy(f.player)){
                    joined[0]++;h.assertTrue(!source.renderAdmitted(),"A pending geometry allocation has no admitted presentation");
                    source.tick();h.assertTrue(source.visualAge()==0&&target.getHealth()==target.getMaxHealth(),"An early native entity tick cannot spend the pending quote or emit damage");
                    SansBlasterProfiles.clearMix(f.player,id);SansBlasterProfiles.preferred(f.player,Profile.STANDARD);
                }};
                NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class,change);
                try(var watch=NativeCastCommits.observe(f.player,80,receipts::add).orElseThrow()){
                    HunterAbilityRegistry.cast(f.player,PowerAbilities.byId(id).name());
                }finally{NeoForge.EVENT_BUS.unregister(change);}
                var source=FormationGameTests.only(h,f.player);
                h.assertTrue(joined[0]==1&&receipts.size()==1&&receipts.getFirst().paidAmount()==price&&HunterMana.current(f.player)==before-price
                        &&AbilityCooldowns.isOnCooldown(f.player,"huntersgates",id),"One mean-weighted native debit and one native root cooldown");
                h.assertTrue(source.renderAdmitted()&&source.visualProfile(0)==Profile.PHANTOM.ordinal()&&source.visualProfile(1)==Profile.TITAN.ordinal()
                        &&source.visualCharge(0)==13&&source.visualCharge(1)==35,"The admitted immutable composition survives a preference mutation during allocation");
                for(int i=0;i<12;i++)source.tick();h.assertTrue(target.getHealth()==target.getMaxHealth(),"The short profile still honors its entire charge");
                source.tick();source.tick();h.assertTrue(target.getHealth()<target.getMaxHealth()&&source.firingNodes()==1,"Only the already charged Phantom can fire before the Titan is ready");
            }finally{target.discard();PowerCombat.clear(f.player);}
        }h.succeed();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void profileCanceledOrUnaffordableNativeAllocationHasNoEffectsOrCooldown(GameTestHelper h){
        try(var f=prepare(h)){
            String id="gaster_blaster";h.assertTrue(SansBlasterProfiles.preferred(f.player,Profile.TITAN),"Actual level81 Master owns Titan");
            f.state().MP=0;HunterAbilityRegistry.cast(f.player,PowerAbilities.byId(id).name());
            h.assertTrue(PowerCombat.activeConstructs(f.player)==0&&!AbilityCooldowns.isOnCooldown(f.player,"huntersgates",id),"Unaffordable selected profile cannot allocate or start recovery");
            f.state().MP=HunterMana.maximum(f.player);double before=HunterMana.current(f.player);int[] joined={0};
            Consumer<EntityJoinLevelEvent> cancel=event->{if(event.getEntity() instanceof PowerConstructEntity source&&source.ownedBy(f.player)){
                joined[0]++;h.assertTrue(!source.renderAdmitted(),"Before native payment the source remains dormant");source.tick();event.setCanceled(true);
            }};
            NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class,cancel);
            try{HunterAbilityRegistry.cast(f.player,PowerAbilities.byId(id).name());}finally{NeoForge.EVENT_BUS.unregister(cancel);}
            h.assertTrue(joined[0]==1&&HunterMana.current(f.player)==before&&!AbilityCooldowns.isOnCooldown(f.player,"huntersgates",id)
                    &&PowerCombat.activeConstructs(f.player)==0,"Canceled world allocation creates no quote debit, cooldown, or retained source");
            h.assertTrue(!SansBlasterProfiles.preferred(f.player,Profile.JUDGMENT),"Legacy mastery and level cannot fake native true Authority");
        }h.succeed();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void profileTitanUsesRealDelayedRayAndNativeArmorReductionModifier(GameTestHelper h){
        try(var f=prepare(h)){
            var target=FormationGameTests.enemy(h);String id="gaster_blaster";
            target.getAttribute(Attributes.ARMOR).setBaseValue(20);target.getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(0);
            var observed=new ArrayList<LivingDamageEvent.Post>();Consumer<LivingDamageEvent.Post> record=event->{if(event.getEntity()==target&&event.getSource().getEntity()==f.player)observed.add(event);};
            NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class,record);
            try{
                h.assertTrue(SansBlasterProfiles.preferred(f.player,Profile.TITAN),"Titan entitlement exists");double before=HunterMana.current(f.player);int price=nativePrice(f,id,2.75);
                HunterAbilityRegistry.cast(f.player,PowerAbilities.byId(id).name());var source=single(h,f);
                h.assertTrue(source.visualChargeTicks()==42&&source.blasterWidth()==1.5&&HunterMana.current(f.player)==before-price,"Titan owns its exact charge, width and once-paid native multiplier");
                for(int i=0;i<41;i++)source.tick();h.assertTrue(observed.isEmpty()&&target.getHealth()==target.getMaxHealth(),"Heavy shot has no early damage");
                source.tick();h.assertTrue(observed.size()==1,"Actual authoritative ray creates one native damage sequence");
                var event=observed.getFirst();float original=event.getOriginalDamage();
                double ordinaryArmor=original-CombatRules.getDamageAfterAbsorb(target,original,event.getSource(),target.getArmorValue(),0);
                h.assertTrue(ordinaryArmor>0&&Math.abs(event.getReduction(DamageContainer.Reduction.ARMOR)-ordinaryArmor*.8)<.005,
                        "Titan bypasses exactly20% of the armor reduction the native hit would otherwise receive; reduction="+event.getReduction(DamageContainer.Reduction.ARMOR));
                h.assertTrue(Math.abs(original-PowerEngine.damage(f.player,12)*2.2)<.01&&event.getNewDamage()>0,"One same-caster damage budget is scaled2.2 once before native protections");
                PowerCombat.clear(f.player);h.assertTrue(source.isRemoved(),"Source revocation retires the delayed profile");
            }finally{NeoForge.EVENT_BUS.unregister(record);target.discard();PowerCombat.clear(f.player);}
        }h.succeed();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=120)
    public static void profileMixedFormationNeverMultipliesItsFiniteBudgetBySkullCount(GameTestHelper h){
        var f=prepare(h);var target=FormationGameTests.enemy(h);String id="sans_twin_blasters";
        var observed=new ArrayList<LivingDamageEvent.Post>();Consumer<LivingDamageEvent.Post> record=event->{if(event.getEntity()==target&&event.getSource().getEntity()==f.player)observed.add(event);};
        NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class,record);
        try{
            h.assertTrue(SansBlasterProfiles.mix(f.player,id,List.of(Profile.PHANTOM,Profile.TITAN)),"Two different earned nodes are quoted");
            HunterAbilityRegistry.cast(f.player,PowerAbilities.byId(id).name());var source=FormationGameTests.only(h,f.player);
            double baseline=PowerEngine.damage(f.player,8);h.runAfterDelay(57,()->{
                try{
                    double submitted=observed.stream().mapToDouble(LivingDamageEvent.Post::getOriginalDamage).sum();
                    h.assertTrue(observed.size()>=2&&submitted>baseline*.325&&submitted<=baseline*2*((.65+2.2)/2)+.02,
                            "Actual separated Phantom/Titan windows share at most two weighted source exposures; hits="+observed.size()+", submitted="+submitted+", base="+baseline);
                    h.assertTrue(source.isRemoved(),"The longest quoted node still has a finite end");
                    NeoForge.EVENT_BUS.unregister(record);close(f,target);h.succeed();
                }catch(RuntimeException|Error error){NeoForge.EVENT_BUS.unregister(record);close(f,target);throw error;}
            });
        }catch(RuntimeException|Error error){NeoForge.EVENT_BUS.unregister(record);close(f,target);throw error;}
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=200)
    public static void profileExtendedTitanUsesItsOwnLoadedOwnerEnvelope(GameTestHelper h){
        var f=prepare(h);
        var added=new ArrayList<net.minecraft.world.level.ChunkPos>();
        var target=EntityType.HUSK.create(h.getLevel());
        Runnable cleanup=new Runnable(){
            private boolean closed;
            @Override public void run(){
                if(closed)return;closed=true;
                try{for(var chunk:added)h.getLevel().setChunkForced(chunk.x,chunk.z,false);}
                finally{close(f,target);}
            }
        };
        h.testInfo.addListener(new GameTestListener(){
            @Override public void testStructureLoaded(GameTestInfo test){}
            @Override public void testPassed(GameTestInfo test,GameTestRunner runner){cleanup.run();}
            @Override public void testFailed(GameTestInfo test,GameTestRunner runner){cleanup.run();}
            @Override public void testAddedForRerun(GameTestInfo oldTest,GameTestInfo newTest,GameTestRunner runner){cleanup.run();}
        });
        try{
            // Only fixture preparation loads this high empty corridor. Native entity ticking
            // requires FULL chunks within radius2, not merely each forced centre chunk.
            Vec3 origin=f.player.position().add(0,100,0);f.player.setPos(origin);f.player.setYRot(0);f.player.setXRot(0);
            int x=BlockPos.containing(origin).getX()>>4,startZ=BlockPos.containing(origin).getZ()>>4;
            var corridor=new ArrayList<net.minecraft.world.level.ChunkPos>();
            for(int z=startZ-1;z<=startZ+17;z++){
                var chunk=new net.minecraft.world.level.ChunkPos(x,z);corridor.add(chunk);
                if(h.getLevel().setChunkForced(x,z,true))added.add(chunk);
            }
            // Complete exactly the native dependency rectangle synchronously; then let
            // actual server ticks admit entities. Production acquisition still loads none.
            for(int supportX=x-2;supportX<=x+2;supportX++)
                for(int supportZ=startZ-3;supportZ<=startZ+19;supportZ++)h.getLevel().getChunk(supportX,supportZ);
            target.setPos(origin.add(0,0,200));target.setNoAi(true);target.setNoGravity(true);target.setPersistenceRequired();
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);target.setHealth(1000);h.getLevel().addFreshEntity(target);
            h.startSequence().thenWaitUntil(()->{
                long ready=corridor.stream().filter(chunk->h.getLevel().areEntitiesLoaded(chunk.toLong())
                        &&h.getLevel().isPositionEntityTicking(new BlockPos(chunk.getMinBlockX()+8,BlockPos.containing(origin).getY(),chunk.getMinBlockZ()+8))).count();
                h.assertTrue(ready==corridor.size(),"The finite native fixture corridor is fully loaded and actually entity-ticking before any cast; ready="+ready+"/"+corridor.size());
            }).thenExecute(()->{
                try{
                h.assertTrue(SansBlasterProfiles.extended(f.player,true),"Owned Sans opts into the earned extended profile");
                String id="gaster_blaster";HunterAbilityRegistry.cast(f.player,PowerAbilities.byId(id).name());var standard=single(h,f);
                for(int i=0;i<24;i++)standard.tick();h.assertTrue(target.getHealth()==1000&&standard.beamLength()<=128.01,"Master Standard cannot borrow Titan's200-block acquisition");
                PowerCombat.clear(f.player);AbilityCooldowns.clear(f.player,"huntersgates",id);f.state().MP=HunterMana.maximum(f.player);
                h.assertTrue(SansBlasterProfiles.preferred(f.player,Profile.TITAN),"Earned Titan extends its own ray to256");
                int loaded=h.getLevel().getChunkSource().getLoadedChunksCount();HunterAbilityRegistry.cast(f.player,PowerAbilities.byId(id).name());var titan=single(h,f);
                for(int i=0;i<42;i++)titan.tick();h.assertTrue(target.getHealth()<1000&&titan.beamLength()>200&&titan.beamLength()<=256.01,
                        "Loaded ticking observed distant target is hit only by its admitted Titan range; hp="+target.getHealth()+", length="+titan.beamLength()+", age="+titan.visualAge()+", distance="+f.player.distanceTo(target)+", observed="+SansBlasterProfiles.observed(f.player,target,256)+", player="+f.player.position()+", target="+target.position()+", removed="+titan.isRemoved());
                h.assertTrue(h.getLevel().getChunkSource().getLoadedChunksCount()==loaded,"Actual production acquisition and ray clipping acquire no additional chunks");
                h.succeed();
                }finally{cleanup.run();}
            });
        }catch(RuntimeException|Error error){cleanup.run();throw error;}
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void profilePreferencesMigrateAndSurviveRealNativePlayerClone(GameTestHelper h){
        try(var f=prepare(h);var clone=TestHunters.awakened(h)){
            var old=new net.minecraft.nbt.CompoundTag();old.putString("preferred","titan");old.putBoolean("extended",true);
            var mixes=new net.minecraft.nbt.CompoundTag();mixes.putString("sans_twin_blasters","phantom,titan");old.put("mixes",mixes);
            f.player.getPersistentData().put("huntersgates_sans_blasters_v1",old);
            var quote=SansBlasterProfiles.snapshot(f.player,PowerCatalog.get().abilities().get("sans_twin_blasters"));
            h.assertTrue(quote.profile(0)==Profile.PHANTOM&&quote.profile(1)==Profile.TITAN&&quote.extended()
                    &&!f.player.getPersistentData().contains("huntersgates_sans_blasters_v1"),"Old stored preferences migrate once without changing an admitted composition");
            clone.player.restoreFrom(f.player,false);
            var saved=clone.player.getPersistentData().getCompound("PlayerPersisted").getCompound("huntersgates_sans_blasters_v1");
            h.assertTrue(saved.getString("preferred").equals("titan")&&saved.getBoolean("extended")&&saved.getCompound("mixes").getString("sans_twin_blasters").equals("phantom,titan"),
                    "The actual native respawn copy retains preferred variant, mixes and extended setting");
        }h.succeed();
    }
}
