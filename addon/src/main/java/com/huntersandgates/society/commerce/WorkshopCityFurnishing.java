package com.huntersandgates.society.commerce;

import com.huntersandgates.equipment.NativeWorkshopIsolation;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.DirectionalPlaceContext;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModList;

/** One-time public infrastructure installation, not personal manufacturing stock.
 * Never repair, replace, restock or claim a private or previously altered bay. */
final class WorkshopCityFurnishing {
    private static final int MAX_SITES=2048;
    private static final String MARKER="huntersgates_city_workshop";
    private static final ResourceLocation ANVIL=ResourceLocation.parse("slrforge:mana_anvil");
    private static final ResourceLocation PYLON=ResourceLocation.parse("slrforge:mana_pylon");
    record Installation(String facility,String infrastructure,BlockPos station,BlockPos pylon,boolean complete){
        Installation{
            if(facility==null||!facility.matches("f/[0-9]{1,2}/[0-9]/workshop/[0-9]{1,2}")
                    ||infrastructure==null||!infrastructure.matches("[a-f0-9]{64}")||station==null||pylon==null
                    ||!station.east().equals(pylon))throw new IllegalArgumentException("Invalid city workshop installation");
            station=station.immutable();pylon=pylon.immutable();
        }
        Installation completed(){return new Installation(facility,infrastructure,station,pylon,true);}
    }
    private static Installation receipt(NpcWorkshopAdmission.Bay bay){
        return new Installation(bay.workplace().facility(),bay.workplace().infrastructure(),bay.station(),bay.pylon(),false);
    }
    private static boolean same(Installation a,Installation b){return a.completed().equals(b.completed());}
    private static String mark(Installation site){return site.infrastructure()+"/"+site.facility();}
    private static boolean physical(ServerLevel level,Installation site){
        var a=WorkshopMachineCustody.anvil(level,site.station());var p=WorkshopMachineCustody.pylon(level,site.pylon());
        return a!=null&&p!=null&&mark(site).equals(a.getPersistentData().getString(MARKER))
            &&mark(site).equals(p.getPersistentData().getString(MARKER));
    }
    private static Set<BlockPos> cells(NpcWorkshopAdmission.Bay bay){
        return Set.of(bay.station(),bay.pylon(),bay.pylon().above(),bay.station().above());
    }
    private static boolean pristine(ServerLevel level,NpcWorkshopAdmission.Bay bay){
        var required=new HashSet<BlockPos>();
        for(var pos:cells(bay)){
            required.add(pos);for(var face:Direction.values())required.add(pos.relative(face));
        }
        required.add(bay.approach());required.add(bay.approach().above());
        for(var pos:required)if(!NpcWorkshopAdmission.CityAccess.proof(level,bay,pos,true)
                ||WorkshopAccess.denies(level,pos,true))return false;
        for(var pos:cells(bay)){
            if(!level.getBlockState(pos).isAir()||!level.getEntities(null,new AABB(pos)).isEmpty())return false;
        }
        for(var pos:List.of(bay.station(),bay.pylon()))
            if(!level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),Direction.UP))return false;
        return true;
    }
    private static boolean place(ServerLevel level,BlockPos pos,ResourceLocation id){
        if(!BuiltInRegistries.ITEM.containsKey(id))return false;
        var item=new ItemStack(BuiltInRegistries.ITEM.get(id));
        if(!(item.getItem() instanceof BlockItem block))return false;
        // Native placement context with no fake player, inventory or free fuel.
        var context=new DirectionalPlaceContext(level,pos,Direction.NORTH,item,Direction.UP);
        return block.place(context).consumesAction()&&level.getBlockState(pos).is(block.getBlock());
    }
    /** Procurement never installs anything or trusts a metadata-only facility. */
    static boolean installed(ServerLevel level,CommerceState state,NpcWorkshopAdmission.Bay bay){
        try{
            var planned=receipt(bay);var site=state.workshopFurnishings.get(planned.facility());
            return site!=null&&site.complete()&&same(site,planned)&&physical(level,site)
                &&NpcWorkshopAdmission.CityAccess.proof(level,bay,site.station(),false)
                &&NpcWorkshopAdmission.CityAccess.proof(level,bay,site.pylon(),false)
                &&NpcWorkshopAdmission.CityAccess.proof(level,bay,site.pylon().above(),false);
        }catch(RuntimeException|LinkageError unavailable){return false;}
    }
    /** No sale across a physical custody boundary, even if the scheduler is disabled. */
    static boolean canTransfer(ServerLevel level,CommerceState state,String facility){
        if(state.workshopJobs.values().stream().anyMatch(j->j.facility().equals(facility))
                ||state.workshopFuel.values().stream().anyMatch(j->j.facility().equals(facility)))return false;
        var site=state.workshopFurnishings.get(facility);
        // With native manufacturing enabled, retain civic authority until the
        // initial city bay has been furnished. Ordinary legacy businesses
        // with no native installation remain tradable when it is disabled.
        if(site==null)return !WorkshopScheduler.enabled()&&state.workshopClosed.isEmpty();
        if(!site.complete()||state.workshopClosed.values().stream().anyMatch(j->
                j.station().equals(site.station())||j.pylon().equals(site.pylon())))return false;
        try{
            if(!physical(level,site)||WorkshopAccess.denies(level,site.station(),true)
                    ||WorkshopAccess.denies(level,site.pylon(),true)
                    ||!NativeWorkshopIsolation.isolated(level,site.station(),site.pylon(),0))return false;
            var station=WorkshopMachineCustody.anvil(level,site.station());
            var raw=station.getClass().getMethod("getItemHandler",Direction.class).invoke(station,(Object)null);
            if(!(raw instanceof WorkshopGuardedInventory handler))return false;
            for(int slot=0;slot<handler.getSlots();slot++)if(!handler.getStackInSlot(slot).isEmpty())return false;
            return true;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return false;}
    }
    /** A receipt prevents automatic reinstallation after destruction or partial failure. */
    static boolean readyOrInstall(ServerLevel level,CommerceState state,NpcWorkshopAdmission.Bay bay){
        if(!ModList.get().isLoaded("slrforge")||level==null||!level.getServer().isSameThread())return false;
        var planned=receipt(bay);var prior=state.workshopFurnishings.get(planned.facility());
        if(prior!=null){
            if(!same(prior,planned)||!physical(level,prior))return false;
            if(prior.complete())return installed(level,state,bay);
            if(!NpcWorkshopAdmission.CityAccess.publicDeed(level,bay))return false;
            var a=WorkshopMachineCustody.anvil(level,prior.station());var p=WorkshopMachineCustody.pylon(level,prior.pylon());
            if(!NativeWorkshopIsolation.isolated(level,prior.station(),prior.pylon(),0)
                    ||!WorkshopSaveCheckpoint.machines(level,a,p))return false;
            state.workshopFurnishings.put(prior.facility(),prior.completed());state.changed();
            return WorkshopSaveCheckpoint.society(level,state);
        }
        if(!NpcWorkshopAdmission.CityAccess.publicDeed(level,bay)
                ||state.workshopFurnishings.size()>=MAX_SITES||!pristine(level,bay))return false;
        // Original civic installation authorization is saved before placement.
        state.workshopFurnishings.put(planned.facility(),planned);state.changed();
        if(!WorkshopSaveCheckpoint.society(level,state))return false;
        try{
            if(!place(level,bay.station(),ANVIL)||!place(level,bay.pylon(),PYLON))return false;
            var a=WorkshopMachineCustody.anvil(level,bay.station());var p=WorkshopMachineCustody.pylon(level,bay.pylon());
            if(a==null||p==null||!NativeWorkshopIsolation.isolated(level,bay.station(),bay.pylon(),0))return false;
            for(var controller:List.of(a,p)){
                controller.getPersistentData().putString(MARKER,mark(planned));controller.setChanged();
            }
            if(!physical(level,planned)||!WorkshopSaveCheckpoint.machines(level,a,p))return false;
            state.workshopFurnishings.put(planned.facility(),planned.completed());state.changed();
            return WorkshopSaveCheckpoint.society(level,state);
        }catch(RuntimeException|LinkageError incompatible){return false;}
    }
    static ListTag save(CommerceState state){
        var list=new ListTag();
        for(var site:state.workshopFurnishings.values()){
            var tag=new CompoundTag();tag.putString("facility",site.facility());tag.putString("infrastructure",site.infrastructure());
            tag.putLong("station",site.station().asLong());tag.putLong("pylon",site.pylon().asLong());
            tag.putBoolean("complete",site.complete());list.add(tag);
        }
        return list;
    }
    static void load(CommerceState state,CompoundTag root){
        if(!root.contains("workshop_furnishings"))return;
        if(!(root.get("workshop_furnishings") instanceof ListTag list)||list.size()>MAX_SITES
                ||!list.isEmpty()&&list.getElementType()!=Tag.TAG_COMPOUND)throw new IllegalArgumentException("Invalid workshop furnishing list");
        var cells=new HashSet<BlockPos>();
        for(var value:list){
            var tag=(CompoundTag)value;
            if(!tag.contains("facility",Tag.TAG_STRING)||!tag.contains("infrastructure",Tag.TAG_STRING)
                    ||!tag.contains("station",Tag.TAG_LONG)||!tag.contains("pylon",Tag.TAG_LONG)
                    ||!tag.contains("complete",Tag.TAG_BYTE)||(tag.getByte("complete")!=0&&tag.getByte("complete")!=1))
                throw new IllegalArgumentException("Invalid workshop furnishing receipt");
            var site=new Installation(tag.getString("facility"),tag.getString("infrastructure"),BlockPos.of(tag.getLong("station")),
                BlockPos.of(tag.getLong("pylon")),tag.getBoolean("complete"));
            if(!cells.add(site.station())||!cells.add(site.pylon())||!cells.add(site.pylon().above())
                    ||state.workshopFurnishings.putIfAbsent(site.facility(),site)!=null)
                throw new IllegalArgumentException("Overlapping workshop furnishing");
        }
    }
    private WorkshopCityFurnishing(){}
}
