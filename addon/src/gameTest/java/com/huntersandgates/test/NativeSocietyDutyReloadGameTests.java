package com.huntersandgates.test;

import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.immersion.DutyItemProjection;
import com.huntersandgates.immersion.NativeTaczDuty;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.commerce.DutyArmamentService;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Actual native reload, projectile creation, finite consumption and native-save
 * recovery. Only worker arrival, starting funds and seller stock are fixture inputs.
 * No reload timestamp, magazine, chamber or consumption result is manufactured.
 * Reopens the native save envelope and rejoins a saved body, not a process restart. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyDutyReloadGameTests {
    @GameTest(template="empty",batch="huntersgates_paid_closed_bolt_reload",timeoutTicks=1000)
    public static void paidDutyReloadFiresFiniteStockAndRecoversAfterNativeSave(GameTestHelper helper)throws Exception{
        run(helper,"m1911","45acp",10,true);
    }

    @GameTest(template="empty",batch="huntersgates_paid_manual_action_reload",timeoutTicks=1000)
    public static void paidManualActionDutyUsesNativeBoltAndExhaustsItsStock(GameTestHelper helper)throws Exception{
        run(helper,"m700","30_06",3,false);
    }

    private static void run(GameTestHelper helper,String gun,String ammo,int count,boolean competingBox)throws Exception{
        if(!ModList.get().isLoaded("tacz")){
            helper.assertTrue(!Boolean.getBoolean("huntersgates.requireTacz"),"Explicit trial loads actual TaCZ");
            helper.succeed();return;
        }
        var scenario=new Scenario(helper,gun,ammo,count,competingBox);
        helper.testInfo.addListener(new GameTestListener(){
            public void testStructureLoaded(GameTestInfo info){}
            public void testPassed(GameTestInfo info,GameTestRunner runner){scenario.close();}
            public void testFailed(GameTestInfo info,GameTestRunner runner){scenario.close();}
            public void testAddedForRerun(GameTestInfo old,GameTestInfo next,GameTestRunner runner){scenario.close();}
        });
        helper.onEachTick(()->{
            if(scenario.closed)return;
            try{scenario.tick();}
            catch(Exception|Error error){scenario.close();if(error instanceof Error fatal)throw fatal;throw new RuntimeException(error);}
        });
    }

    private static final class Scenario implements AutoCloseable {
        final GameTestHelper helper;
        final NativeSocietyCityLifeGameTests.Fixture fixture;
        final TestHunters seller;
        final List<ChunkPos> forced=new ArrayList<>();
        final List<Entity> bullets=new ArrayList<>();
        final Consumer<EntityJoinLevelEvent> observeShot;
        final Method magazine,chamber,reloadState,stateType,isReloading;
        final BlockPos origin;
        final int purchased;
        final String gunName;
        final boolean testBox;
        final java.util.UUID gunLotId,supplyLotId;
        final long paidWallet;
        CityLifeState.Civilian worker;
        Villager body;
        Zombie attacker;
        ItemStack box=ItemStack.EMPTY;
        CompoundTag staleBody;
        int ticks,stage,stageTick,shots;
        long nextNativeTick;
        boolean reloadingObserved,midReloadSourceRejected,tradeDisplayChecked,closed;

        Scenario(GameTestHelper helper,String gunName,String ammoName,int count,boolean testBox)throws Exception{
            this.helper=helper;this.gunName=gunName;this.purchased=count;this.testBox=testBox;
            helper.assertTrue(NativeTaczDuty.supplyReady(),"Actual native firearm and supply ABI is available");
            var gunApi=Class.forName("com.tacz.guns.api.item.IGun");
            magazine=gunApi.getMethod("getCurrentAmmoCount",ItemStack.class);
            chamber=gunApi.getMethod("hasBulletInBarrel",ItemStack.class);
            reloadState=Class.forName("com.tacz.guns.api.entity.IGunOperator").getMethod("getSynReloadState");
            stateType=Class.forName("com.tacz.guns.api.entity.ReloadState").getMethod("getStateType");
            isReloading=Class.forName("com.tacz.guns.api.entity.ReloadState$StateType").getMethod("isReloading");
            ItemStack gun=build("GunItemBuilder",gunName,1),stock=build("AmmoItemBuilder",ammoName,count);
            helper.assertTrue(NativeTaczDuty.compatibleSupply(gun,stock)&&rounds(gun)==0,
                    "Pinned definition starts empty and accepts its actual native finite ammunition: "+gunName);
            fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true);
            seller=TestHunters.unawakened(helper);
            observeShot=event->{
                if(!event.getLevel().isClientSide&&event.getEntity() instanceof Projectile projectile
                        &&projectile.getOwner()==body
                        &&BuiltInRegistries.ENTITY_TYPE.getKey(projectile.getType()).getNamespace().equals("tacz")){
                    shots++;bullets.add(projectile);
                }
            };
            try{
                var city=fixture.state;city.density(0);
                worker=city.civilians().stream().filter(p->p.workplace().isEmpty()
                        &&p.job()!=CityLifeState.Job.STUDENT&&p.job()!=CityLifeState.Job.RETIRED).findFirst().orElseThrow();
                for(var person:city.civilians())set(person,"routine",CityLifeState.Routine.SHELTERED);
                helper.assertTrue(city.employ(worker.id(),fixture.police.id())&&city.creditCivilian(worker.id(),1000),
                        "Controlled initial funds belong to an actual public police employee");
                set(worker,"location",fixture.police.id());set(worker,"routine",CityLifeState.Routine.WORKING);
                seller.state().golds=1000;
                long wallet=worker.gold(),sellerWallet=PlayerGuildFunds.balance(seller.player);
                gunLotId=purchase(gun);supplyLotId=purchase(stock);paidWallet=worker.gold();
                helper.assertTrue(paidWallet==wallet-20&&CommerceService.claimProceeds(seller.player,fixture.data,commerce()).ok()
                                &&PlayerGuildFunds.balance(seller.player)==sellerWallet+20,
                        "Existing native wallets pay once for the exact gun and finite supply");
                set(worker,"routine",CityLifeState.Routine.SHELTERED);
                origin=fixture.police.entrance();
                for(int x=-2;x<=6;x++)for(int z=-2;z<=2;z++){
                    fixture.level.setBlock(origin.offset(x,-1,z),Blocks.STONE.defaultBlockState(),3);
                    for(int y=0;y<4;y++)fixture.level.setBlock(origin.offset(x,y,z),Blocks.AIR.defaultBlockState(),3);
                }
                ChunkPos center=new ChunkPos(origin);
                for(int x=center.x-1;x<=center.x+1;x++)for(int z=center.z-1;z<=center.z+1;z++){
                    var chunk=new ChunkPos(x,z);
                    if(!fixture.level.getForcedChunks().contains(chunk.toLong())){
                        fixture.level.setChunkForced(x,z,true);forced.add(chunk);
                    }
                }
                seller.player.setPos(Vec3.atBottomCenterOf(origin.offset(0,0,2)));
                fixture.level.addNewPlayer(seller.player);
                if(testBox){
                    var boxApi=Class.forName("com.tacz.guns.api.item.IAmmoBox");
                    box=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("tacz","ammo_box")));
                    helper.assertTrue(!box.isEmpty()&&boxApi.isInstance(box.getItem()),"Pinned native ammunition box exists");
                    boxApi.getMethod("setAmmoId",ItemStack.class,ResourceLocation.class).invoke(box.getItem(),box,
                            ResourceLocation.fromNamespaceAndPath("tacz",ammoName));
                    boxApi.getMethod("setAmmoCount",ItemStack.class,int.class).invoke(box.getItem(),box,5);
                }
                NeoForge.EVENT_BUS.addListener(observeShot);
            }catch(Exception|Error error){close();throw error;}
        }

        private java.util.UUID purchase(ItemStack original)throws Exception{
            seller.player.setItemSlot(EquipmentSlot.MAINHAND,original.copy());
            var result=CommerceService.openAuction(seller.player,fixture.data,commerce(),10,1);
            helper.assertTrue(result.ok()&&seller.player.getMainHandItem().isEmpty(),"Original stock enters real auction escrow");
            var lot=commerce().lot(result.id());
            DutyArmamentService.procureCivilian(fixture.level.getServer(),worker.id(),fixture.data.getSimulationCycle());
            helper.assertTrue(CommerceState.Owner.civilian(worker.id()).equals(lot.bidder)&&lot.bid==10,
                    "Actual employee bid debits the funded native wallet");
            var settle=CommerceService.class.getDeclaredMethod("settle",MinecraftServer.class,HunterSocietySavedData.class,
                    CommerceState.class,CommerceState.Lot.class,long.class);settle.setAccessible(true);
            settle.invoke(null,fixture.level.getServer(),fixture.data,commerce(),lot,lot.endsCycle);
            helper.assertTrue(CommerceState.Owner.civilian(worker.id()).equals(lot.owner)
                            &&lot.status==CommerceState.LotStatus.STORED
                            &&ItemStack.matches(original,ItemStack.parseOptional(fixture.level.registryAccess(),lot.stack)),
                    "Real settlement transfers the sole original item to the employee");
            return lot.id;
        }

        void tick()throws Exception{
            // GameTestServer otherwise runs unthrottled. TaCZ's native GunTime
            // uses real monotonic time: run this physical scenario at ordinary
            // 20 TPS instead of rewriting its timers or manufacturing progress.
            long wait=nextNativeTick-System.nanoTime();
            if(wait>0)java.util.concurrent.locks.LockSupport.parkNanos(wait);
            nextNativeTick=System.nanoTime()+50_000_000L;
            ticks++;
            helper.assertTrue(ticks<980,"Native duty scenario must finish: gun="+gunName+" stage="+stage
                    +" shots="+shots+" remaining="+remaining()+" bodyTicks="+(body==null?-1:body.tickCount)
                    +" state="+nativeState());
            if(ticks%100==0)com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_DUTY_PROGRESS gun={} stage={} ticks={} shots={} native={}",
                    gunName,stage,ticks,shots,nativeState());
            if(stage==0){
                if(!forced.stream().allMatch(p->fixture.level.areEntitiesLoaded(p.toLong())
                        &&fixture.level.isPositionEntityTicking(new BlockPos(p.getMiddleBlockX(),origin.getY(),p.getMiddleBlockZ()))))return;
                work();fixture.state.density(1);
                var create=CityLifeService.class.getDeclaredMethod("createView",net.minecraft.server.level.ServerLevel.class,
                        CityLifeState.Civilian.class,BlockPos.class,java.util.UUID.class);create.setAccessible(true);
                body=(Villager)create.invoke(null,fixture.level,worker,origin,null);
                helper.assertTrue(body!=null&&!body.isNoAi(),"Native city lifecycle creates a real ticking employee body");
                body.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
                body.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
                if(testBox)body.setItemSlot(EquipmentSlot.HEAD,box);
                attacker=EntityType.ZOMBIE.create(fixture.level);attacker.setNoAi(true);attacker.setInvulnerable(true);
                attacker.setPersistenceRequired();attacker.moveTo(Vec3.atBottomCenterOf(origin.offset(4,0,0)));
                helper.assertTrue(fixture.level.addFreshEntity(attacker),"Ordinary hostile control joins the same native level");
                advance(1);return;
            }
            if(body!=null&&!body.isRemoved()){
                reloadingObserved|=Boolean.TRUE.equals(isReloading.invoke(stateType.invoke(reloadState.invoke(body))));
                helper.assertTrue(!body.isNoAi()&&body.isAlive(),"Employee remains a live AI-enabled native actor");
            }
            helper.assertTrue(remaining()+shots==purchased,"Every purchased unit remains in exact storage, native gun, or one fired projectile: "
                    +gunName+" stage="+stage+" remaining="+remaining()+" shots="+shots);
            helper.assertTrue(commerce().lot(gunLotId).status==CommerceState.LotStatus.STORED
                            &&CommerceState.Owner.civilian(worker.id()).equals(commerce().lot(gunLotId).owner),
                    "Native cosmetic AI must not destroy or transfer the exact owned duty gun: "+nativeState());
            if(stage==1){
                if(!DutyItemProjection.marked(body.getMainHandItem())||!DutyItemProjection.marked(body.getOffhandItem()))return;
                if(!tradeDisplayChecked){
                    var exactGun=body.getMainHandItem().copy();var exactStock=body.getOffhandItem().copy();
                    displayTradeItem(new ItemStack(net.minecraft.world.item.Items.PAPER));clearTradeItem();
                    helper.assertTrue(ItemStack.matches(exactGun,body.getMainHandItem())
                                    &&ItemStack.matches(exactStock,body.getOffhandItem()),
                            "Actual vanilla trade-display and clearing behaviors preserve authorized duty equipment");
                    tradeDisplayChecked=true;
                }
                if(testBox){
                    if(ticks-stageTick<80)return;
                    var boxApi=Class.forName("com.tacz.guns.api.item.IAmmoBox");
                    helper.assertTrue(rounds(body.getMainHandItem())==0&&!reloadingObserved
                                    &&body.getOffhandItem().getCount()==purchased
                                    &&((Number)boxApi.getMethod("getAmmoCount",ItemStack.class).invoke(box.getItem(),box)).intValue()==5,
                            "A second compatible native ammunition box blocks reload without consuming either source");
                    body.setItemSlot(EquipmentSlot.HEAD,ItemStack.EMPTY);
                }
                advance(2);
            }else if(stage==2){
                if(testBox&&!midReloadSourceRejected&&rounds(body.getMainHandItem())==0
                        &&Boolean.TRUE.equals(isReloading.invoke(stateType.invoke(reloadState.invoke(body))))){
                    body.setItemSlot(EquipmentSlot.HEAD,box);advance(21);return;
                }
                if(rounds(body.getMainHandItem())==0||Boolean.TRUE.equals(isReloading.invoke(stateType.invoke(reloadState.invoke(body)))))return;
                helper.assertTrue(reloadingObserved&&shots==0,"Actual native reload transfers finite stock before any shot");
                staleBody=body.saveWithoutId(new CompoundTag());
                attack();advance(3);
            }else if(stage==21){
                if(ticks-stageTick<40)return;
                var boxApi=Class.forName("com.tacz.guns.api.item.IAmmoBox");
                helper.assertTrue(rounds(body.getMainHandItem())==0&&remaining()==purchased
                                &&((Number)boxApi.getMethod("getAmmoCount",ItemStack.class).invoke(box.getItem(),box)).intValue()==5,
                        "A new competing source during native reload cannot feed the gun or consume either inventory source");
                body.setItemSlot(EquipmentSlot.HEAD,ItemStack.EMPTY);midReloadSourceRejected=true;advance(2);
            }else if(stage==3){
                if(shots==0){if((ticks-stageTick)%60==0)attack();return;}
                helper.assertTrue(shots==1,"Capture the first real native shot before the next duty action");
                set(worker,"routine",CityLifeState.Routine.SHELTERED);
                DutyArmamentService.tick(body);
                helper.assertTrue(body.getMainHandItem().isEmpty()&&body.getOffhandItem().isEmpty()
                                &&remaining()==purchased-1,
                        "Leaving duty returns only unused native rounds and the exact gun to authoritative storage");
                displayTradeItem(new ItemStack(net.minecraft.world.item.Items.PAPER));
                helper.assertTrue(body.getMainHandItem().is(net.minecraft.world.item.Items.PAPER),
                        "Off-duty vanilla trade display keeps its original equipment behavior");
                clearTradeItem();helper.assertTrue(body.getMainHandItem().isEmpty(),"Off-duty vanilla display clearing remains native");
                var reopened=(SocietyServicesCarrier)(Object)NativeSocietyCityLifeGameTests.load(
                        fixture.data.save(new CompoundTag(),fixture.level.registryAccess()),fixture.level.registryAccess());
                helper.assertTrue(reopened.hg$getServices()!=null,"Actual native saved-data loader reopens the complete services envelope");
                fixture.carrier.hg$setServices(reopened.hg$getServices());
                worker=SocietyServices.state(fixture.level.getServer()).cityLife().civilian(worker.id());
                helper.assertTrue(remaining()==purchased-1&&worker.gold()==paidWallet,
                        "Native save/load preserves exact paid owner, reduced ammunition and wallet");
                // Suppress ordinary rematerialization only during the deliberate
                // unload/rejoin window, so it cannot publish a newer UUID body
                // before this saved body reaches the real join event.
                SocietyServices.state(fixture.level.getServer()).cityLife().density(0);
                body.discard();advance(4);
            }else if(stage==4){
                if(ticks-stageTick<3||fixture.level.getEntity(worker.id())!=null)return;
                body=EntityType.VILLAGER.create(fixture.level);body.load(staleBody);
                helper.assertTrue(DutyItemProjection.marked(body.getMainHandItem()),"Persisted body contains the deliberately stale projection");
                helper.assertTrue(fixture.level.addFreshEntity(body)&&body.getMainHandItem().isEmpty()&&body.getOffhandItem().isEmpty(),
                        "Real native rejoin strips stale body copies before restoring authoritative items");
                helper.assertTrue(remaining()==purchased-1,"Stale body cannot replenish warehouse ammunition");
                work();SocietyServices.state(fixture.level.getServer()).cityLife().density(1);advance(5);
            }else if(stage==5){
                if((ticks-stageTick)%60==1)attack();
                if(shots==purchased){
                    helper.assertTrue(remaining()==0&&commerce().lot(supplyLotId).status==CommerceState.LotStatus.CLAIMED,
                            "Native firing and reloading consume all paid units and retire the empty supply lot");
                    advance(6);
                }
            }else if(stage==6){
                if((ticks-stageTick)%60==1)attack();
                if(ticks-stageTick<120)return;
                helper.assertTrue(shots==purchased&&remaining()==0,
                        "Continued native duty attempts cannot fire or reload after purchased ammunition is exhausted");
                com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_PAID_DUTY gun={} purchased={} actualProjectiles={} nativeReload=true saveReopen=true staleBodyRejoin=true finiteExhaustion=true ticks={}",
                        gunName,purchased,shots,ticks);
                close();helper.succeed();
            }
        }

        private void advance(int next){stage=next;stageTick=ticks;}
        private void displayTradeItem(ItemStack item)throws Exception{
            var method=net.minecraft.world.entity.ai.behavior.ShowTradesToPlayer.class
                    .getDeclaredMethod("displayAsHeldItem",Villager.class,ItemStack.class);
            method.setAccessible(true);method.invoke(null,body,item);
        }
        private void clearTradeItem()throws Exception{
            var method=net.minecraft.world.entity.ai.behavior.ShowTradesToPlayer.class.getDeclaredMethod("clearHeldItem",Villager.class);
            method.setAccessible(true);method.invoke(null,body);
        }
        private String nativeState()throws Exception{
            if(body==null)return "no_body";
            var operator=Class.forName("com.tacz.guns.api.entity.IGunOperator");
            return "hand="+body.getMainHandItem()+",stock="+body.getOffhandItem()+",reload="+stateType.invoke(reloadState.invoke(body))
                    +",drawCooldown="+operator.getMethod("getSynDrawCoolDown").invoke(body)
                    +",shootCooldown="+operator.getMethod("getSynShootCoolDown").invoke(body)
                    +",bolting="+operator.getMethod("getSynIsBolting").invoke(body)
                    +",routine="+worker.routine()+",location="+worker.location()+",trip="+worker.trip()
                    +",workplaceReady="+com.huntersandgates.city.infrastructure.InfrastructureServer.isReady(fixture.level,fixture.police.id())
                    +",gunLot="+commerce().lot(gunLotId).status+",supplyLot="+commerce().lot(supplyLotId).status
                    +",removed="+body.isRemoved()+",tags="+body.getPersistentData();
        }
        private void work()throws Exception{
            set(worker,"routine",CityLifeState.Routine.WORKING);
            set(worker,"lastRoutineSlot",fixture.level.getGameTime()/6000);
            set(worker,"lastPaidCycle",CityLifeService.cycle(fixture.level.getServer()));
        }
        private void attack(){
            helper.assertTrue(body.hurt(fixture.level.damageSources().mobAttack(attacker),.25f)
                            &&body.getLastHurtByMob()==attacker,
                    "Actual ordinary mob damage establishes the duty actor's native retaliation target");
        }
        private CommerceState commerce(){return SocietyServices.state(fixture.level.getServer()).commerce();}
        private int remaining()throws Exception{
            if(fixture==null||gunLotId==null||supplyLotId==null)return purchased;
            var gun=commerce().lot(gunLotId);var stock=commerce().lot(supplyLotId);
            ItemStack equipment=body!=null&&!body.isRemoved()&&DutyItemProjection.matches(body.getMainHandItem(),gunLotId)
                    ?body.getMainHandItem():ItemStack.parseOptional(fixture.level.registryAccess(),gun.stack);
            ItemStack supply=body!=null&&!body.isRemoved()&&DutyItemProjection.matches(body.getOffhandItem(),supplyLotId)
                    ?body.getOffhandItem():ItemStack.parseOptional(fixture.level.registryAccess(),stock.stack);
            return rounds(equipment)+(supply.isEmpty()?0:supply.getCount());
        }
        private int rounds(ItemStack stack)throws Exception{
            return stack.isEmpty()?0:((Number)magazine.invoke(stack.getItem(),stack)).intValue()
                    +(Boolean.TRUE.equals(chamber.invoke(stack.getItem(),stack))?1:0);
        }
        @Override public void close(){
            if(closed)return;closed=true;
            NeoForge.EVENT_BUS.unregister(observeShot);
            if(body!=null){DutyArmamentService.release(body);body.discard();}
            if(attacker!=null)attacker.discard();
            bullets.forEach(Entity::discard);
            seller.close();fixture.close();
            for(var chunk:forced)fixture.level.setChunkForced(chunk.x,chunk.z,false);
        }
    }

    private static ItemStack build(String type,String id,int count)throws Exception{
        var builder=Class.forName("com.tacz.guns.api.item.builder."+type);Object value=builder.getMethod("create").invoke(null);
        builder.getMethod("setId",ResourceLocation.class).invoke(value,ResourceLocation.fromNamespaceAndPath("tacz",id));
        builder.getMethod("setCount",int.class).invoke(value,count);
        return (ItemStack)builder.getMethod("build").invoke(value);
    }
    private static void set(Object object,String name,Object value)throws Exception{
        var field=object.getClass().getDeclaredField(name);field.setAccessible(true);field.set(object,value);
    }
}
