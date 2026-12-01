package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.entity.*;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.power.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.entity.HunterEntity;

/** Every kit is exercised against real native damage, attributes, targeting and persistence. */
@GameTestHolder("huntersgates")
public final class FamilyKitGameTests {
    private static final Map<String,Set<String>> PLAYERS=new LinkedHashMap<>(),NPCS=new LinkedHashMap<>();
    private static final Map<LivingEntity,Float> DAMAGE=new WeakHashMap<>();
    private static final Set<String> NPC_AUTHORITY_DENIED=new LinkedHashSet<>();
    private static boolean listening;
    private FamilyKitGameTests() {}
    @GameTestGenerator public static Collection<TestFunction> kits(){
        if(!listening){NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,LivingIncomingDamageEvent.class,e->DAMAGE.put(e.getEntity(),e.getAmount()));listening=true;}
        List<TestFunction> tests=new ArrayList<>();int index=0;
        for(var family:PowerCatalog.get().enabledFamilies()){
            String batch="family_wave_"+(index++/6),id=family.id();
            tests.add(new TestFunction(batch,"huntersgates:family_player_"+id,"huntersgates:empty",350,0,true,h->new Trial(h,id,false).start()));
            tests.add(new TestFunction(batch,"huntersgates:family_npc_"+id,"huntersgates:empty",350,0,true,h->new Trial(h,id,true).start()));
        }
        return tests;
    }
    private static final class Trial {
        final GameTestHelper h;final String family;final boolean npc;final List<PowerCatalog.Ability> kit;
        TestHunters fixture;LivingEntity actor,target;TestHunters enemy;
        double nativeLevel;String nativeRank,nativeClass;Vec3 start;float beforeHealth,beforeTarget;int beforeRepair;double beforeAttack,beforeSpeed,beforeArmor,beforeScale,beforeAttackSpeed;
        Trial(GameTestHelper h,String family,boolean npc){this.h=h;this.family=family;this.npc=npc;kit=PowerCatalog.get().abilities().values().stream().filter(a->a.family().equals(family)&&(!npc||a.tier().equals("awakening"))).toList();}
        void start(){
            fixture=TestHunters.awakened(h);
            if(npc){
                var type=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("sololeveling:hunter"));
                var hunter=(HunterEntity)type.create(h.getLevel());hunter.setNoAi(true);hunter.setNoGravity(true);hunter.getPersistentData().putString("huntersgates_family_v1",family);hunter.getPersistentData().putDouble("int",10);NpcPowerProfiles.ensure(hunter);actor=hunter;
                place(actor,3.5,1.5);h.getLevel().addFreshEntity(actor);
                h.assertTrue(!PowerEngine.castNpc(hunter,PowerCatalog.get().abilities().get(family+"_authority")),"NPC Authority must fail without granting player progression");NPC_AUTHORITY_DENIED.add(family);
            }else{
                actor=fixture.player;place(actor,3.5,1.5);actor.setNoGravity(true);h.getLevel().addNewPlayer(fixture.player);
                for(int i=0;i<61;i++)fixture.player.tick(); // Real vanilla spawn grace, not an invulnerability bypass.
                fixture.state().Intelligence=100;PowerProfiles.assignForTest(fixture.player,PowerFamily.fromId(family).orElseThrow());
            }
            if(family.equals("copy")||family.equals("ability_theft")){
                var type=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("sololeveling:hunter"));
                var opponent=(HunterEntity)type.create(h.getLevel());opponent.setNoAi(true);opponent.setNoGravity(true);opponent.getPersistentData().putString("huntersgates_family_v1","fire");NpcPowerProfiles.ensure(opponent);target=opponent;
                place(target,3.5,4.5);h.getLevel().addFreshEntity(target);
            }else{target=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(3,2,5));((Mob)target).setNoAi(true);target.setNoGravity(true);}
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);target.setHealth(500);target.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD));
            if(actor instanceof HunterEntity hunter)hunter.setTarget(target);
            h.assertTrue(NativeHunterAccess.isValidTarget(actor,target),family+" fixture must respect native target validation");
            run(0);
        }
        void place(LivingEntity entity,double x,double z){var origin=h.absolutePos(BlockPos.ZERO);entity.setPos(origin.getX()+x,origin.getY()+2,origin.getZ()+z);entity.setYRot(0);entity.setXRot(0);}
        void reset(){
            if(actor instanceof ServerPlayer p){PowerCombat.clear(p);fixture.state().MP=HunterMana.maximum(p);}else PowerRuntime.clear(actor);
            for(var e:h.getLevel().getEntitiesOfClass(PowerConstructEntity.class,actor.getBoundingBox().inflate(40),e->e.ownedBy(actor)))e.discard();
            for(var e:h.getLevel().getEntitiesOfClass(PowerDecoyEntity.class,actor.getBoundingBox().inflate(40),e->e.ownerId().equals(actor.getUUID())))e.discard();
            place(actor,3.5,1.5);place(target,3.5,4.5);actor.setDeltaMovement(Vec3.ZERO);target.setDeltaMovement(Vec3.ZERO);target.setHealth(target.getMaxHealth());target.invulnerableTime=0;actor.invulnerableTime=0;
            actor.removeAllEffects();target.removeAllEffects();actor.setHealth(Math.max(1,actor.getMaxHealth()*.5f));actor.clearFire();target.clearFire();
            var blade=new ItemStack(Items.IRON_SWORD);blade.setDamageValue(100);actor.setItemInHand(InteractionHand.MAIN_HAND,blade);
            if(actor instanceof HunterEntity hunter)hunter.setTarget(target);
        }
        void run(int index){
            if(index>=kit.size()){close();writeEvidence();h.succeed();return;}
            try{
                reset();var ability=kit.get(index);
                if(ability.steps().stream().anyMatch(s->s.integer("cleanse",0)>0))actor.addEffect(new MobEffectInstance(MobEffects.POISON,200),actor);
                if(!npc){
                    fixture.state().Player=ability.tier().equals("authority");fixture.state().Level=ability.tier().equals("authority")?100:1;fixture.state().prevLevel=fixture.state().Level;
                    PowerProfiles.ensureAwakening(fixture.player);fixture.state().Mana=HunterMana.maximum(actor);fixture.state().MP=fixture.state().Mana;
                    net.solocraft.util.CooldownManager.set(fixture.player,"mana_refresh",12000);
                    nativeLevel=fixture.state().Level;nativeRank=NativeHunterAccess.rank(actor);nativeClass=NativeHunterAccess.hunterClass(actor).toString();
                }
                AbilityCooldowns.clear(actor,"huntersgates",ability.id());AbilityCooldowns.clear(actor,"huntersgates","npc_cast_interval");
                if(ability.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.COPY&&s.text("mode","").equals("replay"))){
                    var capture=PowerCatalog.get().abilities().get(family+"_1");PowerEngine.execute(actor,capture);
                }
                if(ability.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.KINETIC_RELEASE)){
                    PowerRuntime.activate(actor,"fixture_kinetic_brace",new PowerCatalog.Step(PowerCatalog.Operator.BARRIER,Map.of("mode",new com.google.gson.JsonPrimitive("kinetic_guard"),"capacity",new com.google.gson.JsonPrimitive(4))));
                    actor.hurt(actor.damageSources().mobAttack(target),6);actor.invulnerableTime=0;
                    h.assertTrue(PowerCombat.kineticEnergy(actor)>0,"Kinetic fixture must absorb an actual reduced hit");
                }
                start=actor.position();beforeHealth=actor.getHealth();beforeTarget=target.getHealth();beforeRepair=actor.getMainHandItem().getDamageValue();
                beforeAttack=value(Attributes.ATTACK_DAMAGE);beforeSpeed=value(Attributes.MOVEMENT_SPEED);beforeArmor=value(Attributes.ARMOR);beforeScale=value(Attributes.SCALE);beforeAttackSpeed=value(Attributes.ATTACK_SPEED);
                double mana=npc?0:HunterMana.current(actor);
                boolean performed;
                if(npc)performed=PowerEngine.castNpc((HunterEntity)actor,ability);
                else{h.assertTrue(NativeHunterAccess.hasLearned(actor,PowerAbilities.byId(ability.id()).name()),"Native skill must be learned before cast: "+ability.id());HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId(ability.id()).name());performed=AbilityCooldowns.isOnCooldown(actor,"huntersgates",ability.id());}
                h.assertTrue(performed,"Real family cast failed: "+ability.id());
                h.assertTrue(AbilityCooldowns.isOnCooldown(actor,"huntersgates",ability.id()),"Native cooldown missing: "+ability.id());
                if(!npc)h.assertTrue(HunterMana.current(actor)<mana,"Native survival mana must be spent exactly through the existing registry: "+ability.id()+"; actionLocked="+com.huntersandgates.integration.EpicFightGuardBridge.isActionLocked(fixture.player)+"; targetRange="+actor.distanceTo(target)+"; targetValid="+NativeHunterAccess.isValidTarget(actor,target)+"; targetInvulnerability="+target.invulnerableTime+"; targetHealth="+target.getHealth());
                trigger(ability);
                h.runAfterDelay(30,()->{try{verify(ability);(npc?NPCS:PLAYERS).computeIfAbsent(family,k->new LinkedHashSet<>()).add(ability.id());run(index+1);}catch(Throwable error){close();throw error;}});
            }catch(Throwable error){close();throw error;}
        }
        double value(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute){var a=actor.getAttribute(attribute);return a==null?0:a.getValue();}
        void trigger(PowerCatalog.Ability ability){
            for(var spec:ability.steps()){
                if(spec.type()==PowerCatalog.Operator.COUNTER){target.invulnerableTime=0;DAMAGE.remove(target);target.hurt(actor.damageSources().mobAttack(actor),4);h.assertTrue(DAMAGE.getOrDefault(target,0f)>4,"Charged counter must augment an actual melee damage event");}
                if(spec.type()==PowerCatalog.Operator.REVIVE){actor.invulnerableTime=0;actor.hurt(actor.damageSources().genericKill(),10000);h.assertTrue(actor.isAlive()&&actor.getHealth()>0,"Rebirth must cancel real lethal damage");}
                if(spec.type()==PowerCatalog.Operator.PHASE){h.assertTrue(actor.noPhysics,"Phase must change actual collision state");actor.move(MoverType.SELF,new Vec3(0,0,1));}
                if(spec.type()==PowerCatalog.Operator.BARRIER||spec.type()==PowerCatalog.Operator.AUTOMATIC_DEFENSE){
                    boolean reduced=false;for(int attempt=0;attempt<16;attempt++){actor.setHealth(actor.getMaxHealth());actor.invulnerableTime=0;DAMAGE.remove(actor);actor.hurt(actor.damageSources().mobAttack(target),8);reduced|=DAMAGE.getOrDefault(actor,8f)<8;}
                    if(!spec.text("mode","").equals("reflect_projectiles")&&!spec.text("mode","").equals("infinity"))h.assertTrue(reduced,"Defense must reduce a real incoming hit: "+ability.id());
                }
                if(spec.type()==PowerCatalog.Operator.COPY&&!spec.text("mode","").equals("replay")){
                    h.assertTrue(PowerOperations.execute(actor,"test_replay",new PowerCatalog.Step(PowerCatalog.Operator.COPY,Map.of("mode",new com.google.gson.JsonPrimitive("replay")))),"Captured technique must actually replay");
                }
            }
        }
        void verify(PowerCatalog.Ability ability){
            boolean evidence=false;
            for(var spec:ability.steps()){
                evidence|=switch(spec.type()){
                    case PROJECTILE,BEAM,FORMATION,CHAIN,KINETIC_RELEASE,AREA_ATTACK -> target.getHealth()<beforeTarget;
                    case DOMAIN -> target.getHealth()<beforeTarget||PowerOperations.suppressed(target)||target.getActiveEffects().size()>0||target instanceof Mob mob&&mob.isNoAi();
                    case BUFF,TRANSFORMATION -> value(Attributes.ATTACK_DAMAGE)!=beforeAttack||value(Attributes.MOVEMENT_SPEED)!=beforeSpeed||value(Attributes.ARMOR)!=beforeArmor||value(Attributes.SCALE)!=beforeScale||value(Attributes.ATTACK_SPEED)!=beforeAttackSpeed;
                    case AURA,HEAL -> actor.getHealth()>beforeHealth||!actor.hasEffect(MobEffects.POISON);
                    case REPAIR -> actor.getMainHandItem().getDamageValue()<beforeRepair;
                    case TELEPORT,DASH,PORTAL,PHASE -> actor.position().distanceToSqr(start)>.1;
                    case ANCHOR -> PowerOperations.activeCount(actor)>0;
                    case SUMMON -> h.getLevel().getEntitiesOfClass(LivingEntity.class,actor.getBoundingBox().inflate(20),t->t.getPersistentData().getString("huntersgates_summoner").equals(actor.getUUID().toString())).size()>0&&target.getHealth()<beforeTarget||spec.text("mode","").equals("healer")&&actor.getHealth()>beforeHealth;
                    case CONTROL,DEBUFF -> target.getHealth()<beforeTarget||!target.getActiveEffects().isEmpty()||PowerOperations.suppressed(target)||target.position().distanceToSqr(h.absoluteVec(new Vec3(3.5,2,4.5)))>.01||target instanceof Mob mob&&mob.isNoAi()||target.getAttribute(Attributes.MOVEMENT_SPEED).getValue()<.001;
                    case DECOY -> h.getLevel().getEntitiesOfClass(PowerDecoyEntity.class,actor.getBoundingBox().inflate(10),e->e.ownerId().equals(actor.getUUID())).size()>0;
                    case COPY -> target.getHealth()<beforeTarget;
                    case BARRIER,AUTOMATIC_DEFENSE -> DAMAGE.getOrDefault(actor,8f)<8||PowerRuntime.activeCount(actor)>0||PowerOperations.activeCount(actor)>0;
                    case COUNTER -> target.getHealth()<beforeTarget;
                    case REVIVE -> actor.isAlive()&&actor.getHealth()>0;
                };
            }
            h.assertTrue(evidence,"No functional gameplay outcome for "+ability.id());
            if(!npc){h.assertTrue(fixture.state().Level==nativeLevel&&NativeHunterAccess.rank(actor).equals(nativeRank)&&NativeHunterAccess.hunterClass(actor).toString().equals(nativeClass),"Power changed native progression: "+ability.id());}
        }
        void close(){if(actor!=null){if(actor instanceof ServerPlayer p)PowerCombat.clear(p);else PowerRuntime.clear(actor);actor.discard();}if(target!=null)target.discard();if(enemy!=null)enemy.close();if(fixture!=null)fixture.close();}
    }
    private static void writeEvidence(){
        try{var result=new LinkedHashMap<String,Object>();result.put("schema",1);result.put("source_commit",System.getenv().getOrDefault("GITHUB_SHA","local"));result.put("catalog_sha256",PowerCatalog.fingerprint());result.put("players",PLAYERS);result.put("npcs",NPCS);result.put("npc_authority_denied",NPC_AUTHORITY_DENIED);Files.writeString(Path.of("family-evidence.json"),new GsonBuilder().setPrettyPrinting().create().toJson(result));}
        catch(java.io.IOException e){throw new IllegalStateException("Cannot write family gameplay evidence",e);}
    }
}
