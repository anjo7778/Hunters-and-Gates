package com.huntersandgates.test;

import com.google.gson.JsonParser;
import com.huntersandgates.endgame.PrivateSanctuary;
import com.huntersandgates.endgame.SanctuaryLayout;
import com.huntersandgates.endgame.SanctuaryLedger;
import com.huntersandgates.endgame.SanctuaryCombatPractice;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.dimension.LevelStem;
import com.mojang.serialization.JsonOps;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class SystemSanctuaryGameTests {
    @GameTest(template="empty",batch="private_system_sanctuary",timeoutTicks=40)
    public static void sanctuaryDimensionDefinitionPlotIdentityAndReturnCheckpointAreBounded(GameTestHelper helper)throws Exception{
        var server=helper.getLevel().getServer();
        try(var reader=server.getResourceManager().getResource(ResourceLocation.parse(
                "huntersgates:dimension/system_sanctuary.json")).orElseThrow().openAsReader()){
            helper.assertTrue(LevelStem.CODEC.parse(RegistryOps.create(JsonOps.INSTANCE,server.registryAccess()),
                JsonParser.parseReader(reader)).result().isPresent(),"Actual Minecraft dimension codec accepts the shipped sanctuary");
        }
        var ledger=new SanctuaryLedger();var a=UUID.randomUUID();var b=UUID.randomUUID();
        var allocate=SanctuaryLedger.class.getDeclaredMethod("allocate",UUID.class);allocate.setAccessible(true);
        var first=((java.util.Optional<SanctuaryLedger.Plot>)allocate.invoke(ledger,a)).orElseThrow();
        var second=((java.util.Optional<SanctuaryLedger.Plot>)allocate.invoke(ledger,b)).orElseThrow();
        helper.assertTrue(first.index()!=second.index()&&Math.abs(first.x()-second.x())==2048
            &&!first.contains(second.x(),64,second.z()),"Different owners have disjoint distant plot bounds");
        var layout=SanctuaryLayout.plan(first);
        var foreign=SanctuaryLayout.plan(new SanctuaryLedger.Plot(b,first.index()));
        helper.assertTrue(!layout.equals(foreign)&&layout.size()<4000
            &&layout.keySet().stream().map(p->new net.minecraft.world.level.ChunkPos(p)).distinct().count()==4
            &&first.contains(first.x(),64,first.z()+6)
            &&!layout.containsKey(SanctuaryLayout.landing(first)),"Exact owner signature, finite layout and empty protected landing");
        var registries=helper.getLevel().registryAccess();var tag=ledger.save(new CompoundTag(),registries);
        var restored=SanctuaryLedger.load(tag,registries);
        helper.assertTrue(restored.healthy()&&restored.plot(a).orElseThrow().equals(first)
            &&restored.plot(b).orElseThrow().equals(second)
            &&((java.util.Optional<?>)allocate.invoke(restored,a)).orElseThrow().equals(first),
            "Stable owner plots survive native save and cannot reallocate on repeated entry");
        var duplicate=tag.copy();var rows=duplicate.getList("plots",Tag.TAG_COMPOUND);
        rows.getCompound(1).putInt("index",first.index());
        var invalid=SanctuaryLedger.load(duplicate,registries);
        helper.assertTrue(!invalid.healthy()&&duplicate.equals(invalid.save(new CompoundTag(),registries)),
            "Conflicting persisted plot identities quarantine the save");
        var point=new PrivateSanctuary.ReturnPoint(a,first.index(),12.5,80,-21.5,90,0);
        helper.assertTrue(PrivateSanctuary.ReturnPoint.load(point.save(),a).orElseThrow().equals(point)
            &&PrivateSanctuary.ReturnPoint.load(point.save(),b).isEmpty(),"Exact private return checkpoint and foreign denial");
        var malformed=point.save();malformed.putDouble("x",Double.NaN);
        helper.assertTrue(PrivateSanctuary.ReturnPoint.load(malformed,a).isEmpty(),"Invalid coordinates denied");
        try(var player=TestHunters.awakened(helper)){
            player.state().Player=false;player.state().Level=200;
            helper.assertTrue(!PrivateSanctuary.enter(player.player)&&!player.player.hasData(PrivateSanctuary.RETURN),
                "Native locked System cannot allocate or enter");
            player.state().Player=true;player.state().Level=199;
            helper.assertTrue(!PrivateSanctuary.enter(player.player),"Provisional native level unlock is enforced");
            player.state().Level=200;player.state().dungeoning=true;
            helper.assertTrue(!PrivateSanctuary.enter(player.player)&&!player.player.hasData(PrivateSanctuary.RETURN),
                "Native dungeon session cannot be bypassed by sanctuary travel");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="private_system_sanctuary_travel",timeoutTicks=12_000)
    public static void actualNativeSanctuaryEntryProtectsResidenceAndReturnsToOriginalLocation(GameTestHelper helper)throws Exception{
        var home=helper.getLevel();var server=home.getServer();
        net.minecraft.server.level.ServerLevel sanctuary=server.getLevel(PrivateSanctuary.DIMENSION);
        boolean created=sanctuary==null;
        @SuppressWarnings("unchecked")
        var levels=(java.util.Map<net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level>,net.minecraft.server.level.ServerLevel>)
            field(server,net.minecraft.server.MinecraftServer.class,"levels");
        if(created){
            LevelStem stem;
            try(var reader=server.getResourceManager().getResource(ResourceLocation.parse(
                    "huntersgates:dimension/system_sanctuary.json")).orElseThrow().openAsReader()){
                stem=LevelStem.CODEC.parse(RegistryOps.create(JsonOps.INSTANCE,server.registryAccess()),
                    JsonParser.parseReader(reader)).getOrThrow();
            }
            // GameTestServer uses an empty flat-world stem registry. Construct
            // the actual shipped dimension via the native secondary-level API,
            // just as the existing real native red-gate journey does.
            var world=server.getWorldData();
            sanctuary=new net.minecraft.server.level.ServerLevel(server,
                (java.util.concurrent.Executor)field(server,net.minecraft.server.MinecraftServer.class,"executor"),
                (net.minecraft.world.level.storage.LevelStorageSource.LevelStorageAccess)
                    field(server,net.minecraft.server.MinecraftServer.class,"storageSource"),
                new net.minecraft.world.level.storage.DerivedLevelData(world,world.overworldData()),
                PrivateSanctuary.DIMENSION,stem,
                net.minecraft.server.level.progress.LoggerChunkProgressListener.createCompleted(),
                world.isDebugWorld(),net.minecraft.world.level.biome.BiomeManager.obfuscateSeed(world.worldGenOptions().seed()),
                java.util.List.of(),false,home.getRandomSequences());
            levels.put(PrivateSanctuary.DIMENSION,sanctuary);server.markWorldsDirty();
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.level.LevelEvent.Load(sanctuary));
        }
        final var target=sanctuary;
        try(var fixture=TestHunters.awakened(helper)){
            var player=fixture.player;
            fixture.state().Player=true;fixture.state().Level=PrivateSanctuary.UNLOCK_LEVEL;fixture.state().dungeoning=false;
            var origin=helper.absolutePos(new net.minecraft.core.BlockPos(1,1,1));
            var previousFloor=home.getBlockState(origin.below());
            var previousFeet=home.getBlockState(origin);
            var previousHead=home.getBlockState(origin.above());
            var list=server.getPlayerList();
            @SuppressWarnings("unchecked")
            var byId=(java.util.Map<UUID,net.minecraft.server.level.ServerPlayer>)
                field(list,net.minecraft.server.players.PlayerList.class,"playersByUUID");
            @SuppressWarnings("unchecked")
            var players=(java.util.List<net.minecraft.server.level.ServerPlayer>)
                field(list,net.minecraft.server.players.PlayerList.class,"players");
            try{
                home.setBlock(origin.below(),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),3);
                home.setBlock(origin,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),3);
                home.setBlock(origin.above(),net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),3);
                player.setPos(origin.getX()+.5,origin.getY(),origin.getZ()+.5);
                player.setOnGround(true);
                byId.put(player.getUUID(),player);players.add(player);
                home.addNewPlayer(player);
                var before=player.position();
                var inventory=player.getInventory().getItem(0).copy();
                helper.assertTrue(PrivateSanctuary.enter(player)&&player.serverLevel()==target,
                    "Actual native command implementation creates the owned residence and changes dimension");
                SanctuaryRecoveryControls.acknowledgeTravel(helper,player);
                var point=PrivateSanctuary.ReturnPoint.load(player.getData(PrivateSanctuary.RETURN),player.getUUID()).orElseThrow();
                var plot=new SanctuaryLedger.Plot(player.getUUID(),point.plot());
                var landing=SanctuaryLayout.landing(plot);
                helper.assertTrue(plot.contains(player.getX(),player.getY(),player.getZ())
                    &&player.position().distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(landing))<1
                    &&SanctuaryLayout.plan(plot).entrySet().stream().allMatch(e->target.getBlockState(e.getKey()).equals(e.getValue())),
                    "Actual protected blocks and native physical arrival match the owner layout");
                var floor=target.getBlockState(landing.below());
                helper.assertTrue(!target.setBlock(landing.below(),net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),3)
                    &&target.getBlockState(landing.below()).equals(floor),
                    "Runtime chunk guard denies direct world mutation, not only click events");
                var mob=net.minecraft.world.entity.EntityType.ZOMBIE.create(target);
                helper.assertTrue(mob!=null,"Native entity factory");
                mob.setPos(player.getX()+2,player.getY(),player.getZ());
                helper.assertTrue(!target.addFreshEntity(mob),"The actual entity admission event denies mob spawn");
                helper.assertTrue(!PrivateSanctuary.enter(player),"An active sanctuary visit cannot allocate another residence");
                player.setPos(plot.x()-9.5,64,plot.z()-5.5);
                helper.assertTrue(com.huntersandgates.endgame.SanctuaryFacilities.refreshGallery(player),
                    "Actual authorized gallery creates native private achievement text displays");
                var displayArea=new net.minecraft.world.phys.AABB(plot.x()-12,64,plot.z()-10,plot.x()-9,68,plot.z()-2);
                var displays=target.getEntitiesOfClass(net.minecraft.world.entity.Display.TextDisplay.class,displayArea,
                    body->body.getPersistentData().hasUUID("huntersgates:sanctuary_display_owner")
                        &&body.getPersistentData().getUUID("huntersgates:sanctuary_display_owner").equals(player.getUUID()));
                helper.assertTrue(displays.size()==3,"Exactly three physical read-only owner trophy displays exist");
                for(var trophy:displays){
                    var bounds=trophy.getBoundingBoxForCulling();
                    helper.assertTrue(!trophy.noCulling&&!bounds.hasNaN()&&bounds.getXsize()>0&&bounds.getYsize()>0
                        &&bounds.getZsize()>0&&bounds.contains(trophy.position())
                        &&bounds.getCenter().distanceToSqr(trophy.position())<1,
                        "Actual native trophy culling bounds follow the placed body instead of the default world-origin box");
                    var nativeTag=trophy.saveWithoutId(new CompoundTag());
                    var transform=com.mojang.math.Transformation.EXTENDED_CODEC.parse(
                        net.minecraft.nbt.NbtOps.INSTANCE,nativeTag.get("transformation")).getOrThrow();
                    float captionWidth=(nativeTag.getInt("line_width")+2)*.025f*transform.getScale().x;
                    helper.assertTrue(Float.isFinite(captionWidth)&&captionWidth>0&&captionWidth<bounds.getXsize()
                        &&displays.stream().filter(other->other!=trophy)
                            .noneMatch(other->bounds.intersects(other.getBoundingBoxForCulling())),
                        "Native caption scale fits its finite nonoverlapping pedestal bounds");
                }
                var display=net.minecraft.world.entity.EntityType.TEXT_DISPLAY.create(target);
                helper.assertTrue(display!=null,"Native text display factory exists");
                display.setPos(player.getX(),player.getY()+2,player.getZ());
                display.getPersistentData().putUUID("huntersgates:sanctuary_display_owner",player.getUUID());
                helper.assertTrue(!target.addFreshEntity(display),"Copied-looking display is not an admitted private trophy");
                player.setPos(plot.x()+8.5,64,plot.z()-6.5);
                var rawKey=net.minecraft.resources.ResourceLocation.parse("huntersgates:raw_mithril");
                var raw=new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(rawKey),3);
                var priorHand=player.getMainHandItem().copy();
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,raw);
                var lab=com.huntersandgates.endgame.SanctuaryFacilities.labReport(player).orElseThrow();
                helper.assertTrue(lab.stream().anyMatch(line->line.contains("huntersgates:mithril_ingot"))
                    &&net.minecraft.world.item.ItemStack.matches(player.getMainHandItem(),raw)
                    &&com.huntersandgates.endgame.SanctuaryFacilities.atLaboratory(player),
                    "Actual laboratory previews a native recipe without consuming or creating items");
                int research=server.getCommands().getDispatcher().execute(
                    "huntersystem sanctuary facilities lab research",player.createCommandSourceStack());
                helper.assertTrue(research==(net.neoforged.fml.ModList.get().isLoaded("hunter_society")?1:0)
                    &&net.minecraft.world.item.ItemStack.matches(player.getMainHandItem(),raw),
                    "Actual owned laboratory opens paid research only with its optional specialist owner, without consuming a preview sample");
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,priorHand);
                helper.assertTrue(!com.huntersandgates.endgame.SanctuaryFacilities.beginCourse(player),
                    "A player away from the physical start cannot start movement practice");
                player.setPos(plot.x()+3.5,64,plot.z()-1.5);
                helper.assertTrue(!com.huntersandgates.endgame.SanctuaryFacilities.atLaboratory(player)
                    &&server.getCommands().getDispatcher().execute("huntersystem sanctuary facilities lab research",player.createCommandSourceStack())==0,
                    "The laboratory service cannot be opened from the remote training area");
                helper.assertTrue(com.huntersandgates.endgame.SanctuaryFacilities.beginCourse(player),
                    "The owner can start timed native movement practice at the actual training area");
                com.huntersandgates.endgame.SanctuaryFacilities.close(player);
                helper.assertTrue(displays.stream().allMatch(net.minecraft.world.entity.Entity::isRemoved),
                    "Closing private facilities retires their real physical displays");
                SanctuarySignatureControls.run(helper,target,origin);
                combatPractice(helper,fixture,target,plot);
                fixture.state().Player=false;
                helper.assertTrue(PrivateSanctuary.leave(player)&&player.serverLevel()==home
                    &&player.position().distanceToSqr(before)<1&&!player.hasData(PrivateSanctuary.RETURN)
                    &&net.minecraft.world.item.ItemStack.matches(inventory,player.getInventory().getItem(0)),
                    "Loss of System eligibility cannot strand the owner; native return restores the actual prior location and inventory");
                SanctuaryRecoveryControls.acknowledgeTravel(helper,player);
                helper.assertTrue(!PrivateSanctuary.leave(player),"Return is single-use and cannot be replayed outside");
                SanctuaryRecoveryControls.run(helper,fixture,target,plot,origin,byId,players);
            }finally{
                if(player.serverLevel()==target&&player.isAlive())PrivateSanctuary.leave(player);
                byId.remove(player.getUUID(),player);players.remove(player);
                home.setBlock(origin.below(),previousFloor,3);home.setBlock(origin,previousFeet,3);home.setBlock(origin.above(),previousHead,3);
            }
        }finally{
            if(created){
                levels.remove(PrivateSanctuary.DIMENSION,target);server.markWorldsDirty();
                try{net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.level.LevelEvent.Unload(target));}
                finally{target.close();}
            }
        }
        helper.succeed();
    }
    private static void combatPractice(GameTestHelper helper,TestHunters fixture,
            net.minecraft.server.level.ServerLevel level,SanctuaryLedger.Plot plot)throws Exception{
        var player=fixture.player;var server=level.getServer();
        var area=new net.minecraft.world.phys.AABB(plot.x()+2,63,plot.z()-4,plot.x()+11,69,plot.z()+1);
        double xp=fixture.state().Xp,gold=fixture.state().golds,nativeLevel=fixture.state().Level;
        int vanillaXp=player.totalExperience;
        int kills=player.getStats().getValue(net.minecraft.stats.Stats.ENTITY_KILLED,net.minecraft.world.entity.EntityType.HUSK);
        int originalItems=level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,area).size();
        int originalOrbs=level.getEntitiesOfClass(net.minecraft.world.entity.ExperienceOrb.class,area).size();
        player.setPos(plot.x()+4.5,64,plot.z()-1.5);player.setOnGround(true);
        try(var stranger=TestHunters.awakened(helper)){
            helper.assertTrue(SanctuaryCombatPractice.start(player,SanctuaryCombatPractice.Mode.TARGET)
                &&!SanctuaryCombatPractice.start(player,SanctuaryCombatPractice.Mode.SPAR)
                &&!com.huntersandgates.endgame.SanctuaryFacilities.beginCourse(player),
                "One real owner lease excludes concurrent combat and movement practice");
            var target=practiceTarget(level,area);
            helper.assertTrue(target.isNoAi(),"Target practice leaves the real native target passive");
            var clone=net.minecraft.world.entity.EntityType.HUSK.create(level);
            clone.load(target.saveWithoutId(new CompoundTag()));clone.setUUID(UUID.randomUUID());
            helper.assertTrue(!level.addFreshEntity(clone)&&clone.isRemoved(),
                "A serialized target with copied metadata cannot enter or resume a simulation lease");
            float before=target.getHealth();
            helper.assertTrue(!target.hurt(level.damageSources().playerAttack(stranger.player),3)
                &&!target.hurt(level.damageSources().magic(),3)&&target.getHealth()==before,
                "Foreign attackers and unattributed environmental/spell damage cannot touch the leased target");
            float health=player.getHealth();target.doHurtTarget(player);
            helper.assertTrue(player.getHealth()==health&&!player.hasEffect(net.minecraft.world.effect.MobEffects.HUNGER),
                "Passive mode cannot damage the owner or transfer native Husk hunger");
            player.setPos(plot.x()+6.5,64,plot.z()-1.5);
            player.attack(target);
            helper.assertTrue(target.getHealth()<before&&target.isAlive(),
                "The owner's actual native melee attack reaches the target through the real damage pipeline");
            float damage=before-target.getHealth();target.invulnerableTime=0;
            target.hurt(level.damageSources().playerAttack(player),1_000_000);
            var report=SanctuaryCombatPractice.report(player).orElseThrow();
            helper.assertTrue(target.isRemoved()&&!SanctuaryCombatPractice.active(player)
                &&report.reason().equals("Opponent defeated")&&report.hits()==1
                &&Math.abs(report.damage()-damage)<.001,
                "The lethal finishing hit retires the target before death; reports count only observed native health loss");
            helper.assertTrue(fixture.state().Xp==xp&&fixture.state().golds==gold&&fixture.state().Level==nativeLevel
                &&player.totalExperience==vanillaXp
                &&player.getStats().getValue(net.minecraft.stats.Stats.ENTITY_KILLED,net.minecraft.world.entity.EntityType.HUSK)==kills
                &&level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,area).size()==originalItems
                &&level.getEntitiesOfClass(net.minecraft.world.entity.ExperienceOrb.class,area).size()==originalOrbs,
                "Actual practice gives no native XP, gold, levels, vanilla kill/XP credit, dropped items or experience orbs");
            player.setOnGround(true);
            helper.assertTrue(SanctuaryCombatPractice.start(player,SanctuaryCombatPractice.Mode.SPAR),
                "The owner can explicitly request a real native melee sparring opponent");
            var spar=practiceTarget(level,area);
            helper.assertTrue(SanctuaryCombatPractice.ownsPracticeBody(spar)
                    &&com.huntersandgates.monster.intelligence.MonsterIntelligenceAdapters.profile(spar).isEmpty()
                    &&com.huntersandgates.monster.intelligence.MonsterIntelligenceRuntime.lastDecision(spar).isEmpty(),
                "The exact native practice lease excludes a competing persistent monster movement owner");
            var unowned=net.minecraft.world.entity.EntityType.HUSK.create(level);
            helper.assertTrue(unowned!=null,"An independent native control body can be constructed");
            unowned.getPersistentData().putBoolean(SanctuaryCombatPractice.TARGET_TAG,true);
            helper.assertTrue(!SanctuaryCombatPractice.ownsPracticeBody(unowned)
                    &&com.huntersandgates.monster.intelligence.MonsterIntelligenceAdapters.profile(unowned).isPresent(),
                "A forged practice tag cannot claim an actual lease or disable ordinary monster intelligence");
            unowned.discard();
            spar.setTarget(stranger.player);
            helper.assertTrue(!spar.isNoAi()&&spar.getTarget()==player,
                "Sparring retains native melee AI and target changes remain bound to its exact original owner");
            spar.setPos(plot.x()+8,64,plot.z()-1.5);
            // This synchronous fixture has just constructed its ServerPlayer.
            // Its native 60-tick spawn shield rejects hurt() before the event
            // pipeline; explicitly expire that fixture-only shield to exercise
            // an ordinary vulnerable survival owner, without changing damage.
            var spawnShield=net.minecraft.server.level.ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            spawnShield.setAccessible(true);spawnShield.setInt(player,0);
            player.invulnerableTime=0;health=player.getHealth();
            boolean admitted=SanctuaryCombatPractice.allowsMelee(player,level.damageSources().mobAttack(spar));
            boolean hit=spar.doHurtTarget(player);
            helper.assertTrue(player.getHealth()<health&&player.isAlive()
                &&!player.hasEffect(net.minecraft.world.effect.MobEffects.HUNGER),
                "Native sparring attacks deal actual mitigated health damage without leaking the opponent's Hunger status"
                    +" admitted="+admitted+" hit="+hit+" health="+health+"->"+player.getHealth()
                    +" absorption="+player.getAbsorptionAmount()+" alive="+player.isAlive()
                    +" hunger="+player.hasEffect(net.minecraft.world.effect.MobEffects.HUNGER)
                    +" attack="+spar.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)
                    +" armor="+player.getArmorValue()+" difficulty="+level.getDifficulty()
                    +" changingDimension="+player.isChangingDimension()
                    +" invulnerableToMelee="+player.isInvulnerableTo(level.damageSources().mobAttack(spar))
                    +" active="+SanctuaryCombatPractice.active(player));
            float spentHealth=player.getHealth();player.invulnerableTime=0;
            player.hurt(level.damageSources().mobAttack(spar),1_000_000);
            report=SanctuaryCombatPractice.report(player).orElseThrow();
            helper.assertTrue(player.isAlive()&&player.getHealth()==spentHealth&&spar.isRemoved()
                &&!SanctuaryCombatPractice.active(player)&&report.received()>0
                &&report.reason().equals("Safety stop before a lethal hit"),
                "A lethal native counterattack safely ends sparring without death or refunding previously spent health");
            player.setPos(plot.x()+4.5,64,plot.z()-1.5);player.setOnGround(true);
            helper.assertTrue(SanctuaryCombatPractice.start(player,SanctuaryCombatPractice.Mode.TARGET),"Containment fixture starts");
            var escaped=practiceTarget(level,area);escaped.setPos(plot.x()+11.5,64,plot.z()-1.5);
            var tick=new net.neoforged.neoforge.event.tick.EntityTickEvent.Pre(escaped);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(tick);
            helper.assertTrue(tick.isCanceled()&&escaped.isRemoved()&&!SanctuaryCombatPractice.active(player),
                "Crossing the real training floor boundary prevents the next native entity tick and removes the target");
            helper.assertTrue(SanctuaryCombatPractice.start(player,SanctuaryCombatPractice.Mode.TARGET),"Expiry fixture starts");
            var expired=practiceTarget(level,area);long time=server.overworld().getGameTime();
            try{
                // Advance only the native clock for this synchronous deadline
                // control; no background simulation ticks are manufactured.
                server.getWorldData().overworldData().setGameTime(time+SanctuaryCombatPractice.MAX_TICKS);
                SanctuaryCombatPractice.tick(new net.neoforged.neoforge.event.tick.ServerTickEvent.Post(()->true,server));
                helper.assertTrue(expired.isRemoved()&&!SanctuaryCombatPractice.active(player)
                    &&SanctuaryCombatPractice.report(player).orElseThrow().reason().equals("Time limit reached"),
                    "The exact native world-clock deadline expires the lease without requiring a target to tick");
            }finally{server.getWorldData().overworldData().setGameTime(time);}
            trackingRecovery(helper,fixture,level,plot,area);
            helper.assertTrue(SanctuaryCombatPractice.start(player,SanctuaryCombatPractice.Mode.TARGET),"Disconnect fixture starts");
            var interrupted=practiceTarget(level,area);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(
                new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent(player));
            helper.assertTrue(interrupted.isRemoved()&&!SanctuaryCombatPractice.active(player)
                &&SanctuaryCombatPractice.report(player).isEmpty(),"Actual logout event retires the target and private transient report");
        }finally{com.huntersandgates.endgame.SanctuaryFacilities.close(player);}
    }
    private static void trackingRecovery(GameTestHelper helper,TestHunters fixture,
            net.minecraft.server.level.ServerLevel level,SanctuaryLedger.Plot plot,
            net.minecraft.world.phys.AABB area)throws ReflectiveOperationException{
        var player=fixture.player;
        double xp=fixture.state().Xp,gold=fixture.state().golds,nativeLevel=fixture.state().Level;
        int vanillaXp=player.totalExperience;
        int kills=player.getStats().getValue(net.minecraft.stats.Stats.ENTITY_KILLED,net.minecraft.world.entity.EntityType.HUSK);
        int items=level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,area).size();
        int orbs=level.getEntitiesOfClass(net.minecraft.world.entity.ExperienceOrb.class,area).size();
        player.setPos(plot.x()+4.5,64,plot.z()-1.5);player.setOnGround(true);
        helper.assertTrue(SanctuaryCombatPractice.start(player,SanctuaryCombatPractice.Mode.SPAR),
                "Tracking-loss control starts an actual owner-scoped native sparring lease");
        var original=practiceTarget(level,area);
        // Exercise the same native section owner even when optional Society
        // accessors are absent; the recovery regression remains mandatory.
        @SuppressWarnings("unchecked")
        var sections=(net.minecraft.world.level.entity.PersistentEntitySectionManager<net.minecraft.world.entity.Entity>)
            field(level,net.minecraft.server.level.ServerLevel.class,"entityManager");
        var chunk=new net.minecraft.world.level.ChunkPos(original.blockPosition());
        helper.assertTrue(net.minecraft.core.SectionPos.of(original.blockPosition()).equals(net.minecraft.core.SectionPos.of(player.blockPosition()))
                &&level.getEntity(original.getUUID())==original&&level.getEntity(player.getUUID())==player,
                "The exact owner and original practice body share the genuinely tracked native section");
        RuntimeException primary=null;
        try{
            sections.updateChunkStatus(chunk,net.minecraft.world.level.entity.Visibility.HIDDEN);
            helper.assertTrue(!SanctuaryCombatPractice.active(player)&&!original.isRemoved()
                    &&original.isNoAi()&&original.getTarget()==null
                    &&!SanctuaryCombatPractice.allowsMelee(player,level.damageSources().mobAttack(original))
                    &&!SanctuaryCombatPractice.allowsMelee(original,level.damageSources().playerAttack(player)),
                    "Native tracking loss revokes both melee directions immediately without removing a body inside section iteration");
        }catch(RuntimeException failure){primary=failure;throw failure;}
        finally{
            try{sections.updateChunkStatus(chunk,net.minecraft.world.level.entity.Visibility.TICKING);}
            catch(RuntimeException restoration){if(primary!=null)primary.addSuppressed(restoration);else throw restoration;}
        }
        helper.assertTrue(level.getEntity(original.getUUID())==original&&!SanctuaryCombatPractice.active(player)
                &&!SanctuaryCombatPractice.allowsMelee(player,level.damageSources().mobAttack(original)),
                "Actual native re-tracking does not reactivate the retired practice lease");
        // Move only the inert original within the same training area so the next
        // real lease can pass its ordinary physical collision check.
        original.setPos(plot.x()+5.5,64,plot.z()-1.5);player.setOnGround(true);
        helper.assertTrue(SanctuaryCombatPractice.start(player,SanctuaryCombatPractice.Mode.TARGET),
                "A newly requested practice creates its own independent native body and lease");
        var newer=level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,area,
                entity->entity!=original&&entity.getPersistentData().getBoolean(SanctuaryCombatPractice.TARGET_TAG));
        helper.assertTrue(newer.size()==1,"The replacement is a distinct actual body, not restored metadata");
        // Exercise the production post-tick handler after the real native section
        // callbacks return; this synchronous recovery control does not invent elapsed ticks.
        SanctuaryCombatPractice.tick(new net.neoforged.neoforge.event.tick.ServerTickEvent.Post(()->true,level.getServer()));
        helper.assertTrue(original.isRemoved()&&!newer.getFirst().isRemoved()&&!player.isRemoved()
                &&SanctuaryCombatPractice.active(player)
                &&SanctuaryCombatPractice.allowsMelee(newer.getFirst(),level.damageSources().playerAttack(player)),
                "Deferred cleanup retires only the exact old body and preserves the newer owner lease");
        helper.assertTrue(SanctuaryCombatPractice.stop(player)&&newer.getFirst().isRemoved(),
                "The independent lease retains ordinary immediate explicit-stop cleanup");
        helper.assertTrue(fixture.state().Xp==xp&&fixture.state().golds==gold&&fixture.state().Level==nativeLevel
                &&player.totalExperience==vanillaXp
                &&player.getStats().getValue(net.minecraft.stats.Stats.ENTITY_KILLED,net.minecraft.world.entity.EntityType.HUSK)==kills
                &&level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,area).size()==items
                &&level.getEntitiesOfClass(net.minecraft.world.entity.ExperienceOrb.class,area).size()==orbs,
                "Tracking cleanup and replacement create no native progression, currency, kill credit, items or experience");
    }
    private static net.minecraft.world.entity.Mob practiceTarget(net.minecraft.server.level.ServerLevel level,
            net.minecraft.world.phys.AABB area){
        var found=level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,area,
            entity->entity.getPersistentData().getBoolean(SanctuaryCombatPractice.TARGET_TAG));
        if(found.size()!=1)throw new AssertionError("Expected one physically admitted practice target, found "+found.size());
        return found.getFirst();
    }
    private static Object field(Object owner,Class<?> type,String name)throws ReflectiveOperationException{
        var field=type.getDeclaredField(name);field.setAccessible(true);return field.get(owner);
    }
}
