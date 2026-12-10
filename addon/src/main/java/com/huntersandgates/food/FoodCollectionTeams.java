package com.huntersandgates.food;

import com.huntersandgates.food.economy.FoodEconomy;
import com.huntersandgates.food.world.FoodDistrictPlan;
import com.huntersandgates.food.world.FoodWorldActors;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/** Bounded native collection: actual inspected drops -> owned pantry -> physically visited funded kitchen. */
public final class FoodCollectionTeams {
    private static final String CUT="huntersgates:edible_monster_cut";
    private static final int SEARCH_RADIUS=24,MAX_CARGO=16;
    private static final Set<FoodEconomy.BusinessKind> BUYERS=Set.of(FoodEconomy.BusinessKind.FOOD_FACTORY,
            FoodEconomy.BusinessKind.STEAKHOUSE,FoodEconomy.BusinessKind.HUNTER_CAFETERIA,FoodEconomy.BusinessKind.GUILD_CAFETERIA);
    private static final Map<FoodSavedData,State> STATES=new WeakHashMap<>();
    private static final class State { int cursor; final Map<UUID,Task> tasks=new HashMap<>(); final Set<UUID> paused=new java.util.HashSet<>(); }
    private record Task(UUID drop,String buyer,long started) {}
    private FoodCollectionTeams(){}

    public static boolean busy(FoodSavedData saved,UUID id){
        var citizen=saved.economy.citizen(id);
        if(citizen==null||!citizen.available()||citizen.kind()==FoodEconomy.CitizenKind.PLAYER)return false;
        State state=STATES.get(saved);
        return (state==null||!state.paused.contains(id))&&(citizen.pantry().getOrDefault(CUT,0)>0||state!=null&&state.tasks.containsKey(id));
    }
    public static void clear(FoodSavedData saved){STATES.remove(saved);}

    /** Actual collector death releases its finite carried cargo; repeated notifications cannot duplicate it. */
    public static void died(MinecraftServer server,FoodSavedData saved,LivingEntity entity){
        if(!server.isSameThread())throw new IllegalStateException("Collection death must run on the server thread");
        if(!saved.healthy()||entity.isAlive()||!(entity.level() instanceof ServerLevel level))return;
        UUID id=FoodWorldActors.isFoodActor(entity)?entity.getUUID():ModList.get().isLoaded("hunter_society")?FoodSociety.foodIdentity(server,entity):null;
        if(id==null)return;var citizen=saved.economy.citizen(id);
        if(citizen==null||citizen.kind()==FoodEconomy.CitizenKind.PLAYER)return;
        int cargo=citizen.pantry().getOrDefault(CUT,0);
        while(cargo>0){
            int count=Math.min(cargo,64);
            var drop=new ItemEntity(level,entity.getX(),entity.getY()+.3,entity.getZ(),new ItemStack(FoodItems.EDIBLE_MONSTER_CUT.get(),count));
            drop.setDefaultPickUpDelay();
            if(!level.addFreshEntity(drop))break;
            if(!saved.economy.takeFromPantry(id,CUT,count)){drop.discard();throw new IllegalStateException("Collection cargo changed during death settlement");}
            cargo-=count;saved.setDirty();
        }
        State state=STATES.get(saved);if(state!=null){state.tasks.remove(id);state.paused.add(id);}
    }

    /** Call after FoodSociety.before and before FoodSociety.after, so native wallet settlements stay atomic. */
    public static int advance(MinecraftServer server,FoodSavedData saved,int budget){
        if(!server.isSameThread())throw new IllegalStateException("Collection work must run on the server thread");
        if(!saved.healthy())return 0;
        State state=STATES.computeIfAbsent(saved,ignored->new State());
        var candidates=saved.economy.citizens().stream().filter(c->c.kind()==FoodEconomy.CitizenKind.HUNTER
                ||c.kind()==FoodEconomy.CitizenKind.GUILD_MEMBER).toList();
        state.tasks.keySet().removeIf(id->{var c=saved.economy.citizen(id);return c==null||!c.available();});
        if(candidates.isEmpty())return 0;
        int processed=0;
        for(int i=0;i<Math.min(Math.clamp(budget,0,4),candidates.size());i++){
            var c=candidates.get(Math.floorMod(state.cursor++,candidates.size()));
            if(!c.available()||c.employer()!=null||c.activity()==FoodEconomy.Activity.DINING||c.hunger()<8){state.tasks.remove(c.id());state.paused.add(c.id());continue;}
            Mob actor=actor(server,saved,c);
            if(actor==null||!actor.isAlive()||actor.getTarget()!=null||actor.getHealth()<actor.getMaxHealth()*.5f){state.tasks.remove(c.id());state.paused.add(c.id());continue;}
            state.paused.remove(c.id());
            ServerLevel level=(ServerLevel)actor.level();
            saved.economy.setCitizenPosition(c.id(),FoodRuntime.position(level,actor.blockPosition()));
            collectOrDeliver(server,saved,state,c,actor,level);processed++;
        }
        return processed;
    }
    private static void collectOrDeliver(MinecraftServer server,FoodSavedData saved,State state,FoodEconomy.CitizenView citizen,Mob actor,ServerLevel level){
        int cargo=citizen.pantry().getOrDefault(CUT,0);
        if(cargo>0){
            FoodEconomy.BusinessView buyer=buyer(saved,level,actor,cargo,state.tasks.get(citizen.id()));
            if(buyer==null){state.tasks.remove(citizen.id());state.paused.add(citizen.id());return;}
            var site=FoodRuntime.site(saved,buyer.id());
            state.tasks.put(citizen.id(),new Task(null,buyer.id(),level.getGameTime()));
            if(!move(server,saved,citizen,actor,level,site.counter(),2))return;
            // A native kitchen must be intact and staffed when its actual account purchases the collected ingredient.
            var gate=new FoodRuntime.NativeGate(server,saved);
            if(!gate.workAllowed(buyer)||buyer.workers().stream().noneMatch(w->w.onDuty()
                    &&(w.role()==FoodEconomy.WorkerRole.CHEF||w.role()==FoodEconomy.WorkerRole.CLERK||w.role()==FoodEconomy.WorkerRole.SERVER)
                    &&gate.canWork(w)))return;
            int count=Math.min(64,cargo);
            var receipt=saved.economy.sell(saved.economy.nextTransactionId(citizen.id()),citizen.id(),buyer.id(),CUT,count);
            if(receipt.success()){
                actor.playSound(net.minecraft.sounds.SoundEvents.ITEM_PICKUP,.35f,1f);
                state.tasks.remove(citizen.id());saved.setDirty();
            }
            return;
        }
        Task task=state.tasks.get(citizen.id());
        if(task==null&&(citizen.activity()==FoodEconomy.Activity.DINING||citizen.activity()==FoodEconomy.Activity.SHOPPING))return;
        ItemEntity drop=task!=null&&task.drop()!=null&&level.getEntity(task.drop()) instanceof ItemEntity item?item:null;
        if(drop==null||!eligible(drop,citizen.id())||drop.distanceToSqr(actor)>SEARCH_RADIUS*SEARCH_RADIUS
                ||task!=null&&level.getGameTime()-task.started()>2400){
            state.tasks.remove(citizen.id());
            drop=level.getEntitiesOfClass(ItemEntity.class,actor.getBoundingBox().inflate(SEARCH_RADIUS),e->eligible(e,citizen.id()))
                    .stream().min(Comparator.comparingDouble(e->e.distanceToSqr(actor))).orElse(null);
            if(drop==null)return;
            state.tasks.put(citizen.id(),new Task(drop.getUUID(),null,level.getGameTime()));
        }
        if(!level.hasChunkAt(drop.blockPosition()))return;
        if(actor.distanceToSqr(drop)>4){
            // This is a local recovery walk. Never teleport a collector or report a pickup from a remote chunk.
            if(FoodWorldActors.isFoodActor(actor))FoodWorldActors.move(level,citizen.id(),drop.blockPosition(),2);
            else actor.getNavigation().moveTo(drop, .7);
            return;
        }
        if(!eligible(drop,citizen.id()))return;
        int count=Math.min(MAX_CARGO,drop.getItem().getCount());
        if(saved.economy.importPantry(citizen.id(),CUT,count)){
            drop.getItem().shrink(count);if(drop.getItem().isEmpty())drop.discard();
            actor.playSound(net.minecraft.sounds.SoundEvents.ITEM_PICKUP,.35f,1f);
            state.tasks.remove(citizen.id());saved.setDirty();
        }
    }
    private static boolean eligible(ItemEntity drop,UUID collector){
        return drop.isAlive()&&!drop.hasPickUpDelay()&&drop.getItem().is(FoodItems.EDIBLE_MONSTER_CUT.get())
                &&(drop.getTarget()==null||drop.getTarget().equals(collector));
    }
    private static FoodEconomy.BusinessView buyer(FoodSavedData saved,ServerLevel level,Mob actor,int cargo,Task task){
        return saved.economy.businesses().stream().filter(b->BUYERS.contains(b.kind())&&b.open()
                &&b.position().dimension().equals(level.dimension().location().toString())&&b.balance()>=12L*Math.min(cargo,64)
                &&b.capacity()-b.stock().values().stream().mapToInt(Integer::intValue).sum()>=Math.min(cargo,64)
                &&FoodRuntime.site(saved,b.id())!=null&&FoodRuntime.anyLoaded(level,FoodRuntime.site(saved,b.id())))
                .min(Comparator.<FoodEconomy.BusinessView>comparingInt(b->task!=null&&b.id().equals(task.buyer())?0:1)
                        .thenComparingDouble(b->actor.distanceToSqr(Vec3.atBottomCenterOf(FoodRuntime.site(saved,b.id()).counter())))).orElse(null);
    }
    private static Mob actor(MinecraftServer server,FoodSavedData saved,FoodEconomy.CitizenView c){
        if(saved.nativeHunters.contains(c.id()))return ModList.get().isLoaded("hunter_society")?FoodSociety.collector(server,c.id()):null;
        ServerLevel level=FoodRuntime.level(server,c.position().dimension());
        return level==null?null:FoodWorldActors.loaded(level,c.id());
    }
    private static boolean move(MinecraftServer server,FoodSavedData saved,FoodEconomy.CitizenView citizen,Mob actor,ServerLevel level,BlockPos target,double radius){
        if(actor.distanceToSqr(Vec3.atBottomCenterOf(target))<=radius*radius){actor.getNavigation().stop();return true;}
        if(saved.nativeHunters.contains(citizen.id()))return FoodSociety.move(server,saved,citizen.id(),target,level)
                &&actor.distanceToSqr(Vec3.atBottomCenterOf(target))<=radius*radius;
        FoodDistrictPlan plan=saved.districts.stream().filter(d->d.commissioned&&d.dimension.equals(level.dimension().location().toString())
                &&d.plan().sites().stream().anyMatch(s->s.contains(target))).map(FoodSavedData.District::plan).findFirst().orElse(null);
        if(plan==null)return false;
        return FoodWorldActors.moveAlongDistrict(level,citizen.id(),plan,target,radius)==FoodWorldActors.Status.ARRIVED;
    }
}
