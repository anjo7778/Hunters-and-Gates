package com.huntersandgates.society.commerce;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.TrainingService;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.tournament.TournamentService;
import com.huntersandgates.tournament.TournamentSuppression;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.EventHooks;
import net.solocraft.entity.HunterEntity;
import static com.huntersandgates.society.commerce.CommerceState.*;

/** Explicit finite timber permissions; actual native walking and timed chopping.
 * Never discovers/claims arbitrary woodland, creates a body/tool, loads a chunk,
 * replaces a native goal, or manufactures a resource from a saved stock count. */
public final class TimberService {
    private static final String OWNED_VIEW="huntersgates:commerce_owned_view";
    private static final int RANGE=12, CHOP_TICKS=40, WALK_TICKS=200;
    private static final Map<HunterEntity,Work> ACTIVE=new WeakHashMap<>();
    private static final Map<HunterEntity,Long> RETRY=new WeakHashMap<>();
    private record Work(UUID job,TimberState.Cell cell,UUID tool,ItemStack original,Path path,long deadline,long strikeAt){}
    public record Result(boolean ok,String message,UUID job){}
    private TimberService(){}
    private static BlockPos pos(TimberState.Cell cell){return new BlockPos(cell.x(),cell.y(),cell.z());}
    private static TimberState.Cell cell(BlockPos pos){return new TimberState.Cell(pos.getX(),pos.getY(),pos.getZ());}
    private static ItemStack decode(MinecraftServer server,Lot lot){return ItemStack.parseOptional(server.registryAccess(),lot.stack);}

    /** Calls existing world-owner authority, then records only physically inspected original logs. */
    public static Result commission(ServerPlayer owner,HunterEntity worker,BlockPos root){
        if(owner==null||worker==null||root==null||!owner.server.isSameThread()||!CountryServer.canEdit(owner)
                ||!owner.isAlive()||owner.isSpectator()||owner.serverLevel()!=owner.server.overworld()
                ||worker.level()!=owner.level()||owner.distanceToSqr(Vec3.atCenterOf(root))>16*16)
            return new Result(false,"The world's owner must stand near the tree and its actual material collector.",null);
        var level=owner.serverLevel();var data=SocietyServices.nativeData(owner.server);
        var services=SocietyServices.state(owner.server);var profile=eligible(worker);
        if(services==null||profile==null||!worker.getNavigation().isDone())
            return new Result(false,"Use an available native material collector beside the loaded tree.",null);
        var countries=CountryServer.data(owner.server);int country=RegionalFreightService.residence(owner.server,Owner.hunter(profile.hunterId));
        if(country<0||countries.state().countryAt(root.getX(),root.getZ())!=country
                ||worker.distanceToSqr(Vec3.atBottomCenterOf(root))>RANGE*RANGE||!loaded(level,root,3)
                ||!clearOfInfrastructure(level,root)||!level.getBlockState(root.below()).is(net.minecraft.tags.BlockTags.DIRT))
            return new Result(false,"The loaded oak trunk must stand outside reserved facilities in the collector's home country.",null);
        var cells=new ArrayList<TimberState.Cell>();
        for(int i=0;i<=TimberState.MAX_LOGS;i++){
            var p=root.above(i);
            if(!level.getBlockState(p).equals(Blocks.OAK_LOG.defaultBlockState()))break;
            if(i==TimberState.MAX_LOGS||!safeCell(level,p))
                return new Result(false,"Choose a clear upright oak trunk of two to four original logs.",null);
            cells.add(cell(p));
        }
        if(cells.size()<2||!naturalCanopy(level,root.above(cells.size())))
            return new Result(false,"A supported oak trunk with a nonpersistent oak canopy is required.",null);
        // No branches or neighboring construction are silently included in the grant.
        for(var c:cells)for(Direction direction:Direction.Plane.HORIZONTAL)
            if(level.getBlockState(pos(c).relative(direction)).is(net.minecraft.tags.BlockTags.LOGS))
                return new Result(false,"Branching or joined timber requires a separate supported site.",null);
        var state=services.commerce();
        if(state.timber().size()>=TimberState.MAX_JOBS||state.timber().forWorker(profile.hunterId)!=null
                ||cells.stream().anyMatch(c->!state.timber().available(c)))
            return new Result(false,"This collector or original tree is already commissioned, or the finite timber ledger is full. No axe was bought.",null);
        var tool=CommerceService.prepareTimberAxe(worker);
        if(!tool.ok())return new Result(false,tool.message(),null);
        if(!current(owner.server,data,state)||!CountryServer.canEdit(owner)||!owner.isAlive()||owner.isSpectator()
                ||owner.serverLevel()!=level||owner.distanceToSqr(Vec3.atCenterOf(root))>16*16
                ||eligible(worker)!=profile||!worker.getNavigation().isDone()
                ||worker.distanceToSqr(Vec3.atBottomCenterOf(root))>RANGE*RANGE
                ||RegionalFreightService.residence(owner.server,Owner.hunter(profile.hunterId))!=country
                ||ownedAxe(worker,state,profile)==null
                ||cells.stream().anyMatch(c->!safeCell(level,pos(c))||!level.getBlockState(pos(c)).equals(Blocks.OAK_LOG.defaultBlockState())))
            return new Result(false,"The timber permission changed during preparation. Any purchased original axe remains owned by the collector; no timber was granted.",null);
        var job=state.timber().commission(UUID.randomUUID(),profile.hunterId,owner.getUUID(),country,data.getSimulationCycle(),cells);
        if(job==null)return new Result(false,"This collector or original tree is already commissioned, or the finite timber ledger is full.",null);
        state.changed();data.setDirty();
        return new Result(true,"Commissioned "+cells.size()+" original oak logs. "+tool.message()+" The collector will walk, chop and offer the actual wood.",job.id());
    }
    public static Result cancel(ServerPlayer owner,UUID id){
        if(owner==null||!owner.server.isSameThread()||!CountryServer.canEdit(owner))return new Result(false,"Only the world's owner can revoke a timber commission.",id);
        var services=SocietyServices.state(owner.server);
        if(services==null||!services.commerce().timber().cancel(id))return new Result(false,"No active timber permission was found.",id);
        services.commerce().changed();SocietyServices.nativeData(owner.server).setDirty();
        return new Result(true,"Revoked the remaining original timber permission. Completed wood remains with its real owner.",id);
    }
    private static boolean loaded(ServerLevel level,BlockPos at,int radius){
        for(int x=(at.getX()-radius)>>4;x<=(at.getX()+radius)>>4;x++)
            for(int z=(at.getZ()-radius)>>4;z<=(at.getZ()+radius)>>4;z++)
                if(level.getChunkSource().getChunkNow(x,z)==null)return false;
        return true;
    }
    private static boolean naturalCanopy(ServerLevel level,BlockPos top){
        int leaves=0;
        for(BlockPos p:BlockPos.betweenClosed(top.offset(-2,-1,-2),top.offset(2,1,2))){
            var b=level.getBlockState(p);
            if(b.is(Blocks.OAK_LEAVES)&&!b.getValue(LeavesBlock.PERSISTENT))leaves++;
        }
        return leaves>=5;
    }
    private static boolean clearOfInfrastructure(ServerLevel level,BlockPos p){
        var plan=InfrastructureServer.planFor(level).orElse(null);var services=SocietyServices.state(level.getServer());
        // Unknown planning/ownership cannot authorize terrain alterations.
        if(plan==null||services==null||!plan.fingerprint().equals(services.cityLife().infrastructureFingerprint()))return false;
        // Use the existing spatial index, including the margin's neighboring chunks.
        for(int x=(p.getX()-3)>>4;x<=(p.getX()+3)>>4;x++)for(int z=(p.getZ()-3)>>4;z<=(p.getZ()+3)>>4;z++)
            for(var f:plan.atChunk(x,z))if(p.getX()>=f.footprint().minX()-3&&p.getX()<=f.footprint().maxX()+3
                    &&p.getZ()>=f.footprint().minZ()-3&&p.getZ()<=f.footprint().maxZ()+3)return false;
        var roads=com.huntersandgates.transport.roads.RoadConstructionServer.planFor(level).orElse(null);
        if(roads==null&&com.huntersandgates.transport.RoadNetworkServer.planFor(level).isPresent())return false;
        if(roads!=null)for(int x=p.getX()-3;x<=p.getX()+3;x++)for(int z=p.getZ()-3;z<=p.getZ()+3;z++)
            if(roads.surface(x,z).isPresent())return false;
        // Resolve the rail owner only when its optional native runtime exists.
        // Facility and road protections above apply in every runtime profile.
        if(ModList.get().isLoaded("mtr")
                &&com.huntersandgates.transport.service.RailInfrastructureServer.reservesChunk(level,p.getX()>>4,p.getZ()>>4))return false;
        return !com.huntersandgates.citylife.NativeCampProtection.protectedProperty(level,p);
    }
    private static boolean safeCell(ServerLevel level,BlockPos p){
        return loaded(level,p,1)&&level.getWorldBorder().isWithinBounds(p)
                &&clearOfInfrastructure(level,p)&&!TournamentService.protectedBlock(level,p)
                &&!TrainingService.blocksAt(level,p)&&level.getBlockEntity(p)==null;
    }
    static SocietyHunterProfile eligible(HunterEntity body){
        if(body==null||!(body.level() instanceof ServerLevel level)||level!=level.getServer().overworld()
                ||!level.getServer().isSameThread()||!body.isAlive()||body.isRemoved()||body.isNoAi()
                ||body.getTarget()!=null||!body.onGround()||body.isPassenger()||body.isOnFire()||body.isInWater()
                ||body.getLastDamageSource()!=null||!HunterPresenceManager.isSocietyCombatant(body)
                ||TournamentService.protectedEntity(body)||TournamentSuppression.limited(body)
                ||PowerOperations.suppressed(body)||PowerOperations.phasing(body))return null;
        var data=SocietyServices.nativeData(level.getServer());var services=SocietyServices.state(level.getServer());
        var profile=HunterPresenceManager.profileFor(data,body);
        if(services==null||profile==null||profile.canonical||profile.hunterId==null
                ||data.getHunterProfile(profile.hunterId)!=profile||!body.getUUID().equals(profile.presenceEntityId)
                ||level.getEntity(body.getUUID())!=body||!CommerceService.canWork(level.getServer(),profile)
                ||profile.hasIndependentWorldActivity()||profile.hasActivePublicContractReservation(level.getGameTime())
                ||CommerceService.securityReserved(profile.hunterId))return null;
        var person=services.life().person(profile.hunterId);var countries=CountryServer.data(level.getServer());
        var citizen=countries.healthy()?countries.state().citizen(profile.hunterId):null;
        if(person==null||!person.active()||person.dead()||person.career()!=LifeState.Career.MATERIAL_COLLECTOR
                ||citizen==null||person.country()!=citizen.residence()
                ||countries.state().countryAt(body.getX(),body.getZ())!=citizen.residence())return null;
        var journey=services.cityLife().hunterJourney(profile.hunterId);
        return journey==null||journey.terminal()?profile:null;
    }
    private static Lot ownedAxe(HunterEntity body,CommerceState state,SocietyHunterProfile profile){
        if(!body.getPersistentData().hasUUID(OWNED_VIEW))return null;
        var lot=state.lot(body.getPersistentData().getUUID(OWNED_VIEW));
        if(lot==null||!lot.owner.equals(Owner.hunter(profile.hunterId))||lot.status!=LotStatus.STORED||!lot.equipped
                ||lot.uniqueAegis||lot.dutyArmament||lot.dungeonMaterialSource!=null||lot.materialProcessed
                ||!lot.pressShop.isEmpty()||!lot.armorSlot.isEmpty()||lot.armorViewEntity!=null||!lot.accessorySlot.isEmpty()
                ||lot.bidder!=null||lot.bid!=0||lot.regionalBid||lot.freight!=null
                ||lot.refining!=null||lot.refiningFor!=null||lot.workshopFor!=null)return null;
        var original=decode(body.level().getServer(),lot);
        return original.getCount()==1&&original.is(ItemTags.AXES)&&original.isDamageableItem()
                &&original.getDamageValue()<original.getMaxDamage()-1&&ItemStack.matches(original,body.getMainHandItem())
                &&body.getOffhandItem().isEmpty()?lot:null;
    }
    /** The native sheath leaves the one genuine equipped lot in authoritative
     * storage. It is drawable only into an empty, unmarked hand and through
     * the existing original-equipment adapter; no default item is constructed. */
    private static Lot storedAxe(HunterEntity body,CommerceState state,SocietyHunterProfile profile){
        if(!body.getMainHandItem().isEmpty()||!body.getOffhandItem().isEmpty()||body.getPersistentData().hasUUID(OWNED_VIEW))return null;
        Lot result=null;
        for(Lot lot:state.lots.values()){
            if(!lot.owner.equals(Owner.hunter(profile.hunterId))||!lot.equipped||lot.status!=LotStatus.STORED
                    ||!lot.armorSlot.isEmpty()||lot.armorViewEntity!=null||!lot.accessorySlot.isEmpty())continue;
            if(result!=null||lot.uniqueAegis||lot.dutyArmament||lot.dungeonMaterialSource!=null||lot.materialProcessed
                    ||!lot.pressShop.isEmpty()||lot.bidder!=null||lot.bid!=0||lot.regionalBid||lot.freight!=null
                    ||lot.refining!=null||lot.refiningFor!=null||lot.workshopFor!=null)return null;
            ItemStack original=decode(body.level().getServer(),lot);
            if(original.getCount()!=1||!original.is(ItemTags.AXES)||!original.isDamageableItem()
                    ||original.getDamageValue()>=original.getMaxDamage()-1
                    ||!net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(original.getItem()).toString().equals(profile.mainWeaponId))return null;
            result=lot;
        }
        return result;
    }
    /** Only the ordinary idle sheath yields to a current legitimate tool task.
     * Direct native clearHands, concealment, combat replacement and death are
     * untouched. Any interrupted identity, permission, tool or route releases it. */
    public static boolean retainAxeDuringWork(HunterEntity body){
        Work work=ACTIVE.get(body);if(work==null)return false;
        var profile=eligible(body);if(profile==null)return false;
        var level=(ServerLevel)body.level();var state=SocietyServices.state(level.getServer()).commerce();
        var job=state.timber().forWorker(profile.hunterId);var tool=ownedAxe(body,state,profile);
        if(job==null||!job.id().equals(work.job())||!work.cell().equals(job.next())||tool==null
                ||!work.tool().equals(tool.id)||!ItemStack.matches(work.original(),body.getMainHandItem())
                ||!capacity(state,job,work.cell())||!safeCell(level,pos(work.cell()))
                ||!level.getBlockState(pos(work.cell())).equals(Blocks.OAK_LOG.defaultBlockState()))return false;
        return work.path()!=null?level.getGameTime()<=work.deadline()&&body.getNavigation().getPath()==work.path()
                :level.getGameTime()<=work.strikeAt()&&body.getNavigation().isDone()&&inReach(body,pos(work.cell()));
    }
    private static boolean inReach(HunterEntity body,BlockPos at){
        Vec3 eye=body.getEyePosition(),target=Vec3.atCenterOf(at);
        if(eye.distanceToSqr(target)>3.5*3.5)return false;
        var hit=body.level().clip(new ClipContext(eye,target,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,body));
        return hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(at);
    }
    private static boolean validPath(ServerLevel level,Path path,BlockPos root){
        if(path==null||!path.canReach()||path.getNodeCount()<1||path.getNodeCount()>32)return false;
        for(int i=0;i<path.getNodeCount();i++){
            var node=path.getNode(i);var p=new BlockPos(node.x,node.y,node.z);
            if(p.distSqr(root)>RANGE*RANGE||!safeCell(level,p))return false;
        }
        return true;
    }
    private static Path approach(HunterEntity body,BlockPos target,BlockPos root){
        var level=(ServerLevel)body.level();BlockPos best=null;double closest=Double.MAX_VALUE;
        for(Direction direction:Direction.Plane.HORIZONTAL){
            BlockPos stand=root.relative(direction);
            if(!safeCell(level,stand)||!level.getBlockState(stand).isAir()||!level.getBlockState(stand.above()).isAir()
                    ||!level.getBlockState(stand.below()).isFaceSturdy(level,stand.below(),Direction.UP))continue;
            double distance=body.position().distanceToSqr(Vec3.atBottomCenterOf(stand));
            if(distance<closest){best=stand;closest=distance;}
        }
        if(best==null)return null;
        Path path=body.getNavigation().createPath(best,0);
        if(!validPath(level,path,root))return null;
        if(!body.getNavigation().moveTo(path,.8)||body.getNavigation().getPath()!=path){
            if(body.getNavigation().getPath()==path)body.getNavigation().stop();return null;
        }
        return path;
    }
    public static boolean ownsActivity(HunterEntity body){return ACTIVE.containsKey(body);}
    public static void stop(HunterEntity body){
        Work work=ACTIVE.remove(body);
        if(work!=null&&work.path()!=null&&body.getNavigation().getPath()==work.path())body.getNavigation().stop();
        if(body.level() instanceof ServerLevel level)RETRY.put(body,level.getGameTime()+100);
    }
    public static void stopped(MinecraftServer server){
        for(HunterEntity body:List.copyOf(ACTIVE.keySet()))if(body.level().getServer()==server)stop(body);
        RETRY.keySet().removeIf(body->body.level().getServer()==server);
    }
    /** Normal native entity ticks own elapsed movement and chopping. No caller can settle early. */
    public static void tick(HunterEntity body){
        Work work=ACTIVE.get(body);
        if(work==null&&body.tickCount%20!=0)return;
        var profile=eligible(body);
        if(profile==null){if(work!=null)stop(body);return;}
        var level=(ServerLevel)body.level();var server=level.getServer();var data=SocietyServices.nativeData(server);
        var state=SocietyServices.state(server).commerce();long now=level.getGameTime();
        var job=state.timber().forWorker(profile.hunterId);
        if(job==null||job.country()!=RegionalFreightService.residence(server,Owner.hunter(profile.hunterId))){
            if(work!=null)stop(body);return;
        }
        var next=job.next();BlockPos target=pos(next),root=pos(job.original().getFirst());
        if(!safeCell(level,target)||!level.getBlockState(target).equals(Blocks.OAK_LOG.defaultBlockState())
                ||body.distanceToSqr(Vec3.atBottomCenterOf(root))>RANGE*RANGE){if(work!=null)stop(body);return;}
        var tool=ownedAxe(body,state,profile);
        if(work==null){
            if(now<RETRY.getOrDefault(body,0L)||!body.getNavigation().isDone()||!capacity(state,job,next))return;
            if(tool==null){
                var stored=storedAxe(body,state,profile);
                if(stored==null||!CommerceService.equipOwned(body,EquipmentSlot.MAINHAND,profile.mainWeaponId))return;
                tool=ownedAxe(body,state,profile);if(tool==null)return;
            }
            Path path=inReach(body,target)?null:approach(body,target,root);
            if(path==null&&!inReach(body,target)){RETRY.put(body,now+100);return;}
            ACTIVE.put(body,new Work(job.id(),next,tool.id,body.getMainHandItem().copy(),path,now+WALK_TICKS,path==null?now+CHOP_TICKS:-1));return;
        }
        if(tool==null||!work.job().equals(job.id())||!work.cell().equals(next)||!work.tool().equals(tool.id)
                ||!ItemStack.matches(work.original(),body.getMainHandItem())||!capacity(state,job,next)){
            stop(body);return;
        }
        if(work.path()!=null){
            if(now>work.deadline()||body.getNavigation().getPath()!=work.path()||!validPath(level,work.path(),root)){stop(body);return;}
            if(!inReach(body,target)){if(body.getNavigation().isDone())stop(body);return;}
            body.getNavigation().stop();work=new Work(work.job(),work.cell(),work.tool(),work.original(),null,work.deadline(),now+CHOP_TICKS);ACTIVE.put(body,work);
        }
        if(!body.getNavigation().isDone()||!inReach(body,target)){stop(body);return;}
        Vec3 look=Vec3.atCenterOf(target);body.getLookControl().setLookAt(look.x,look.y,look.z,30,30);
        if((work.strikeAt()-now)%10==0)body.swing(InteractionHand.MAIN_HAND);
        if(now<work.strikeAt())return;
        // External native hooks may dispatch another entity tick. Release this
        // matured work and start its retry guard before invoking any callback.
        stop(body);settle(body,data,state,profile,job,next,work.original());
    }
    private static boolean capacity(CommerceState state,TimberState.Job job,TimberState.Cell next){
        var owner=Owner.hunter(job.worker());
        return state.lots.size()<MAX_LOTS&&!state.lots.containsKey(job.lotId(next))
                &&state.lots.values().stream().filter(l->l.owner.equals(owner)&&(l.status==LotStatus.AUCTION||l.status==LotStatus.FIXED_PRICE)).count()<8;
    }
    private static boolean current(MinecraftServer server,HunterSocietySavedData data,CommerceState state){
        if(SocietyServices.nativeData(server)!=data)return false;
        var carrier=(SocietyServicesCarrier)(Object)data;
        return carrier.hg$getQuarantinedServices()==null&&carrier.hg$getServices()!=null
                &&carrier.hg$getServices().commerce()==state;
    }
    private static boolean settle(HunterEntity body,HunterSocietySavedData data,CommerceState state,
                                  SocietyHunterProfile profile,TimberState.Job job,TimberState.Cell next,ItemStack tool){
        var level=(ServerLevel)body.level();var server=level.getServer();var p=pos(next);var block=level.getBlockState(p);
        var originalAxe=ownedAxe(body,state,profile);
        if(originalAxe==null||!current(server,data,state)||!ItemStack.matches(tool,body.getMainHandItem()))return false;
        if(!EventHooks.canEntityGrief(level,body)||!EventHooks.onEntityDestroyBlock(body,p,block))return false;
        // Hooks may change permissions, native identity, inventory or the cell; recheck after them.
        if(!current(server,data,state)||eligible(body)!=profile||ownedAxe(body,state,profile)!=originalAxe||state.timber().forWorker(profile.hunterId)!=job
                ||!next.equals(job.next())||!safeCell(level,p)||!inReach(body,p)||!capacity(state,job,next)
                ||!block.equals(Blocks.OAK_LOG.defaultBlockState())||!block.equals(level.getBlockState(p))
                ||!ItemStack.matches(tool,body.getMainHandItem()))return false;
        var drops=Block.getDrops(block,level,p,null,body,tool);
        if(drops.size()!=1||!ItemStack.matches(drops.getFirst(),new ItemStack(Items.OAK_LOG)))return false;
        if(!current(server,data,state)||eligible(body)!=profile||ownedAxe(body,state,profile)!=originalAxe||state.timber().forWorker(profile.hunterId)!=job
                ||!next.equals(job.next())||!safeCell(level,p)||!inReach(body,p)||!capacity(state,job,next)
                ||!block.equals(level.getBlockState(p))||!ItemStack.matches(tool,body.getMainHandItem()))return false;
        var encoded=(CompoundTag)drops.getFirst().save(server.registryAccess());
        var lot=new Lot(job.lotId(next),Owner.hunter(profile.hunterId),encoded,"Oak Log",data.getSimulationCycle());
        lot.stockCountry=job.country();lot.lastActionCycle=data.getSimulationCycle();
        // Both receipt and original item share one Society save. Retire before native world mutation.
        if(!state.timber().retire(next))return false;
        state.changed();data.setDirty();
        boolean removed=level.destroyBlock(p,false,body);
        if(!current(server,data,state)){
            // An older save installed by a native callback did not observe the
            // earlier mutation. Retire this known changed original in the
            // current existing authority too, without crediting either ledger.
            originalChanged(level,p);return false;
        }
        if(!removed||!level.getBlockState(p).isAir())return false;
        // Native neighbor/game-event callbacks can replace an authority or
        // occupy a slot. Never write into a detached warehouse or exceed its cap.
        if(!current(server,data,state)||state.timber().job(job.id())!=job||job.remaining().contains(next)
                ||!capacity(state,job,next))return false;
        state.lots.put(lot.id,lot);state.changed();data.setDirty();
        // A native callback may replace/remove the hand after block removal.
        // Never charge a different item for this already completed operation.
        if(ownedAxe(body,state,profile)==originalAxe&&ItemStack.matches(tool,body.getMainHandItem())){
            body.getMainHandItem().hurtAndBreak(1,body,EquipmentSlot.MAINHAND);
            CommerceService.captureOwnedEquipment(body,false);
        }
        if(!current(server,data,state)){originalChanged(level,p);return false;}
        CommerceService.openHunterFixedPrice(server,data,state,profile.hunterId,lot.id);
        if(!job.active()&&current(server,data,state))SocietyServices.state(server).life().recordProfessionalWork(profile.hunterId,data.getSimulationCycle());
        return true;
    }
    /** Called before any native loaded-chunk mutation, including player replacement/pistons. */
    public static void originalChanged(ServerLevel level,BlockPos p){
        if(level!=level.getServer().overworld()||!level.getServer().isSameThread()
                ||Math.abs((long)p.getX())>29_999_984||Math.abs((long)p.getZ())>29_999_984||p.getY()< -2048||p.getY()>2048)return;
        var data=SocietyServices.nativeData(level.getServer());var carrier=(SocietyServicesCarrier)(Object)data;
        var services=carrier.hg$getQuarantinedServices()==null?carrier.hg$getServices():null;
        if(services!=null&&services.commerce().timber().retire(cell(p))){
            services.commerce().changed();data.setDirty();
        }
    }
}
