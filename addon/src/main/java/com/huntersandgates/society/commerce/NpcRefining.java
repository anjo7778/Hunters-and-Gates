package com.huntersandgates.society.commerce;

import com.huntersandgates.equipment.GateDepositPlan;
import com.huntersandgates.equipment.NativeRefiningCommission;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.Arrays;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import static com.huntersandgates.society.commerce.CommerceState.*;

/** Autonomous specialist refining consumes two actual owned lots on the existing finite society scheduler. */
final class NpcRefining {
    private static GateDepositPlan.Metal metal(ItemStack raw){
        if(raw==null||raw.isEmpty()||raw.getCount()<1||raw.getCount()>raw.getMaxStackSize())return null;
        String id=BuiltInRegistries.ITEM.getKey(raw.getItem()).toString();
        return Arrays.stream(GateDepositPlan.Metal.values()).filter(m->m.rawId().equals(id)).findFirst().orElse(null);
    }
    /** The actual reviewed smelting fuel, not an arbitrary foreign market item. */
    static boolean plainFuel(ItemStack item){
        return item!=null&&!item.isEmpty()&&item.is(Items.COAL)&&item.getCount()<=item.getMaxStackSize()
            &&ItemStack.matches(item.copyWithCount(1),new ItemStack(Items.COAL));
    }
    static boolean isInput(ItemStack item){return item!=null&&!item.isEmpty()&&(metal(item)!=null||plainFuel(item));}
    /** Only reviewed plain raw metal may cross recovered-material custody.
     * Never admit a monster drop, arbitrary tag item, processed product or fuel. */
    static boolean isRecoveredRaw(ItemStack item){
        return metal(item)!=null&&item.getCount()<=64
            &&ItemStack.matches(item,new ItemStack(item.getItem(),item.getCount()));
    }
    static boolean wantsRecoveredRaw(MinecraftServer server,HunterSocietySavedData data,CommerceState state,
                                     SocietyHunterProfile profile,ItemStack offered){
        return profile!=null&&isRecoveredRaw(offered)&&wantsPurchase(server,data,state,profile,offered);
    }
    private static ItemStack decode(MinecraftServer server,Lot lot){return ItemStack.parseOptional(server.registryAccess(),lot.stack);}
    private static CompoundTag encode(MinecraftServer server,ItemStack stack){return stack.isEmpty()?new CompoundTag():(CompoundTag)stack.save(server.registryAccess());}
    static boolean working(CommerceState state,UUID hunter){
        var owner=Owner.hunter(hunter);
        return state.lots.values().stream().anyMatch(l->l.owner.equals(owner)&&l.refining!=null);
    }
    private static boolean specialist(MinecraftServer server,SocietyHunterProfile profile){
        return CommerceService.canWork(server,profile)&&CommerceService.canRepair(server,profile);
    }
    private static boolean available(Lot lot,Owner owner,int region){
        return lot.status==LotStatus.STORED&&lot.owner.equals(owner)&&!lot.uniqueAegis&&!lot.equipped&&lot.accessorySlot.isEmpty()
            &&lot.armorSlot.isEmpty()&&lot.armorViewEntity==null&&lot.bidder==null
            &&(lot.stockCountry<0||lot.stockCountry==region)
            &&!lot.dutyArmament&&lot.dungeonMaterialSource==null&&lot.pressShop.isEmpty();
    }
    private static boolean qualifiedRaw(MinecraftServer server,SocietyHunterProfile profile,ItemStack stack){
        var metal=metal(stack);
        if(metal==null)return false;
        return NativeRefiningCommission.preview(server.overworld(),NativeRefiningCommission.recipeId(metal),stack.copyWithCount(1))
            .filter(result->profile.professionalReputation>=result.getRarity().ordinal()*15).isPresent();
    }
    private static Lot input(MinecraftServer server,CommerceState state,Owner owner,int region,SocietyHunterProfile profile,boolean raw){
        for(var lot:state.lots.values()){
            if(!available(lot,owner,region))continue;
            var stack=decode(server,lot);
            if(raw?qualifiedRaw(server,profile,stack):plainFuel(stack))return lot;
        }
        return null;
    }
    static boolean wantsPurchase(MinecraftServer server,HunterSocietySavedData data,CommerceState state,
                                 SocietyHunterProfile profile,ItemStack offered){
        if(!specialist(server,profile)||(working(state,profile.hunterId)||WorkshopReservations.working(state,profile.hunterId))||CommerceService.activeOrders(state,profile.hunterId)>0)return false;
        var owner=Owner.hunter(profile.hunterId);int region=RegionalFreightService.residence(server,owner);
        if(region<0)return false;
        var raw=input(server,state,owner,region,profile,true);
        var fuel=input(server,state,owner,region,profile,false);
        // A valid, qualified native recipe is required before any autonomous bid.
        // An unusable reserve does not justify buying fuel or block usable stock.
        if(plainFuel(offered))return raw!=null&&fuel==null;
        return raw==null&&qualifiedRaw(server,profile,offered);
    }
    static boolean retainOrStart(MinecraftServer server,HunterSocietySavedData data,CommerceState state,
                                 SocietyHunterProfile profile,Lot lot,ItemStack item,long cycle){
        if(!isInput(item)||!CommerceService.canRepair(server,profile))return false;
        int region=RegionalFreightService.residence(server,lot.owner);
        if(region<0||!available(lot,lot.owner,region))return false;
        var raw=input(server,state,lot.owner,region,profile,true);
        var fuel=input(server,state,lot.owner,region,profile,false);
        if(lot!=raw&&lot!=fuel)return false;
        if(raw==null||fuel==null||!specialist(server,profile)||(working(state,profile.hunterId)||WorkshopReservations.working(state,profile.hunterId))
                ||CommerceService.activeOrders(state,profile.hunterId)>0)return true;
        var original=decode(server,raw);var coal=decode(server,fuel);
        var metal=metal(original);if(metal==null)return false;
        var recipe=NativeRefiningCommission.recipeId(metal);
        var result=NativeRefiningCommission.refine(server.overworld(),recipe,original.copyWithCount(1),coal).orElse(null);
        if(result==null||profile.professionalReputation<result.getRarity().ordinal()*15)return false;
        if(original.getCount()>1&&coal.getCount()>1&&state.lots.size()>=MAX_LOTS
                &&mergeTarget(server,state,raw,fuel,result,region)==null)return true;
        var quote=NativeIndustrialContext.quote(server,data,state,profile,recipe,result);
        if(quote.key()==null||!state.canReserveProduction(quote.key()))return true;
        int required=Math.min(30,CommerceRules.workDays(profile.professionalReputation,result.getRarity().ordinal())+quote.terms().extraDays());
        raw.stockCountry=region;fuel.stockCountry=region;
        raw.status=LotStatus.REFINING;fuel.status=LotStatus.REFINING;
        raw.refining=new RefiningJob(fuel.id,quote.key(),required,0);fuel.refiningFor=raw.id;
        raw.lastActionCycle=cycle;fuel.lastActionCycle=cycle;
        state.changed();data.setDirty();return true;
    }
    /** A real compatible ingot lot may receive another unit without inventing capacity. */
    private static Lot mergeTarget(MinecraftServer server,CommerceState state,Lot raw,Lot fuel,ItemStack result,int region){
        for(var candidate:state.lots.values()){
            if(candidate==raw||candidate==fuel||!available(candidate,raw.owner,region)
                    ||candidate.stockCountry!=region||candidate.refining!=null||candidate.refiningFor!=null)continue;
            var stored=decode(server,candidate);
            if(!stored.isEmpty()&&stored.getCount()<stored.getMaxStackSize()
                    &&ItemStack.matches(stored.copyWithCount(1),result))return candidate;
        }
        return null;
    }
    private static void unlock(Lot raw,Lot fuel,long cycle){
        raw.refining=null;raw.status=LotStatus.STORED;raw.lastActionCycle=cycle;
        fuel.refiningFor=null;fuel.status=LotStatus.STORED;fuel.lastActionCycle=cycle;
    }
    static void advance(MinecraftServer server,HunterSocietySavedData data,CommerceState state,Lot raw,long cycle){
        var job=raw.refining;
        if(job==null||raw.status!=LotStatus.REFINING||cycle<=raw.lastActionCycle)return;
        var fuel=state.lots.get(job.fuel());
        if(fuel==null||fuel.status!=LotStatus.REFINING||!raw.id.equals(fuel.refiningFor)
                ||!raw.owner.equals(fuel.owner)||raw.stockCountry!=fuel.stockCountry)return;
        var profile=data.getHunterProfile(raw.owner.id());if(profile==null)return;
        if(profile.status==HunterLifeStatus.DEAD||profile.status==HunterLifeStatus.RETIRED||!CommerceService.canRepair(server,profile)){
            unlock(raw,fuel,cycle);state.changed();data.setDirty();return;
        }
        if(!specialist(server,profile)||!NativeIndustrialContext.sameWorkshopRegion(server,profile,job.production()))return;
        var original=decode(server,raw);var coal=decode(server,fuel);
        var result=NativeRefiningCommission.refine(server.overworld(),ResourceLocation.parse(job.production().recipe()),original.copyWithCount(1),coal).orElse(null);
        if(result==null||!BuiltInRegistries.ITEM.getKey(result.getItem()).toString().equals(job.production().item()))return;
        if(job.completed()+1<job.required()){
            raw.refining=new RefiningJob(job.fuel(),job.production(),job.required(),job.completed()+1);
            raw.lastActionCycle=cycle;state.changed();data.setDirty();return;
        }
        // Prepare exact encoded outputs before committing. The original lot can
        // be reused only if its entire original input was actually consumed.
        original.shrink(1);coal.shrink(1);
        String title=result.getHoverName().getString();
        title=title.substring(0,Math.min(160,title.length()));
        Lot output=original.isEmpty()?raw:coal.isEmpty()?fuel:mergeTarget(server,state,raw,fuel,result,raw.stockCountry);
        Lot created=null;ItemStack merged=result;
        if(output==null){
            if(state.lots.size()>=MAX_LOTS)return; // Hold original inputs until a real slot becomes free.
            UUID id;
            do{id=UUID.randomUUID();}while(state.lots.containsKey(id));
            created=new Lot(id,raw.owner,encode(server,result),title,cycle);
            created.stockCountry=raw.stockCountry;created.lastActionCycle=cycle;
        }else if(output!=raw&&output!=fuel){
            merged=decode(server,output);merged.grow(1);
        }
        var product=encode(server,merged);var remainingRaw=encode(server,original);var remainingFuel=encode(server,coal);
        if(!state.recordProduction(job.production(),cycle))return;
        unlock(raw,fuel,cycle);
        raw.stack=remainingRaw;if(original.isEmpty())raw.status=LotStatus.CLAIMED;
        fuel.stack=remainingFuel;if(coal.isEmpty())fuel.status=LotStatus.CLAIMED;
        if(created!=null)state.lots.put(created.id,created);
        else{
            output.stack=product;output.title=title;output.status=LotStatus.STORED;
            output.ownedSinceCycle=Math.max(output.ownedSinceCycle,cycle);output.lastActionCycle=cycle;
        }
        state.changed();data.setDirty();
        var services=com.huntersandgates.society.SocietyServices.state(server);
        if(services!=null)services.life().recordProfessionalWork(profile.hunterId,cycle);
        profile.professionalReputation=Math.min(100,profile.professionalReputation+1);
        profile.addCareerEvent("Refined "+title+" from owned raw material and fuel.");
    }
    private NpcRefining(){}
}
