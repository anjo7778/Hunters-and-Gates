package com.huntersandgates.immersion;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.life.LifeState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;

/** Small initial native workshop recipes; the real registry, not a second crafting table, determines output. */
public final class IndustrialMaterialWork {
    private IndustrialMaterialWork(){}
    public static long budget(long wallet){
        if(wallet<=100)return 0;
        return Math.min(500,Math.min(wallet/10,wallet-100));
    }
    public static int batches(int count,int inputSize,int outputCount,int outputLimit){
        if(count<=0||count>64||inputSize<=0||inputSize>9||count%inputSize!=0
                ||outputCount<=0||outputLimit<=0||outputLimit>64)return 0;
        int batches=count/inputSize;
        return (long)batches*outputCount<=outputLimit?batches:0;
    }

    /** Consumes the entire homogeneous input lot or nothing. No custom components are discarded,
     * no remainder item is ignored, and no output is created when a datapack replaces the recipe. */
    public static ItemStack plan(MinecraftServer server,ItemStack raw){
        if(server==null||!server.isSameThread()||raw==null||raw.isEmpty()
                ||!ItemStack.matches(raw,new ItemStack(raw.getItem(),raw.getCount())))return ItemStack.EMPTY;
        String recipeId;Item expected;int side;int expectedCount=1;
        if(raw.is(Items.STRING)){recipeId="white_wool";expected=Items.WHITE_WOOL;side=2;}
        else if(raw.is(Items.SLIME_BALL)){recipeId="slime_block";expected=Items.SLIME_BLOCK;side=3;}
        else if(raw.is(Items.BONE)){recipeId="bone_meal";expected=Items.BONE_MEAL;side=1;expectedCount=3;}
        else if(raw.is(Items.RABBIT_HIDE)){recipeId="leather";expected=Items.LEATHER;side=2;}
        else if(raw.is(Items.PRISMARINE_SHARD)){recipeId="prismarine";expected=Items.PRISMARINE;side=2;}
        else if(raw.is(Items.MAGMA_CREAM)){recipeId="magma_block";expected=Items.MAGMA_BLOCK;side=2;}
        else return ItemStack.EMPTY;
        int size=side*side;
        var holder=server.getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("minecraft",recipeId));
        if(holder.isEmpty()||!(holder.get().value() instanceof CraftingRecipe recipe)||recipe.isSpecial())return ItemStack.EMPTY;
        List<ItemStack> grid=new ArrayList<>(size);
        for(int i=0;i<size;i++)grid.add(raw.copyWithCount(1));
        CraftingInput input=CraftingInput.of(side,side,grid);
        if(!recipe.matches(input,server.overworld()))return ItemStack.EMPTY;
        ItemStack result=recipe.assemble(input,server.registryAccess());
        if(result.isEmpty()||!ItemStack.matches(result,new ItemStack(expected,expectedCount))
                ||recipe.getRemainingItems(input).stream().anyMatch(item->!item.isEmpty()))return ItemStack.EMPTY;
        int count=batches(raw.getCount(),size,result.getCount(),result.getMaxStackSize());
        return count==0?ItemStack.EMPTY:result.copyWithCount(count*result.getCount());
    }

    /** Only a current public engineer actually present at a commissioned workshop can buy or process. */
    public static boolean available(MinecraftServer server,HunterSocietySavedData data,SocietyHunterProfile profile,long cycle){
        if(server==null||!server.isSameThread()||data==null||profile==null||profile.canonical
                ||profile.hunterId==null||cycle!=data.getSimulationCycle()||cycle<0)return false;
        var services=ProfessionDutyService.existingServices(data);
        if(services==null)return false;
        var person=services.life().person(profile.hunterId);
        var registration=services.civic().registration(profile.hunterId);
        if(person==null||person.career()!=LifeState.Career.ENGINEER
                ||registration==null||registration.player()||registration.concealed()
                ||registration.status()!=CivicState.LicenseStatus.ACTIVE
                ||!services.life().canRecordProfessionalWork(profile.hunterId,cycle)
                ||CommerceService.securityReserved(profile.hunterId))return false;
        var body=ProfessionDutyService.availableBody(server,data,profile,registration.country());
        if(body==null||body.isOnFire()||body.isPassenger()||body.getLastDamageSource()!=null)return false;
        var journey=services.cityLife().hunterJourney(profile.hunterId);
        if(journey!=null&&!journey.terminal())return false;
        var level=server.overworld();var plan=InfrastructureServer.planFor(level).orElse(null);
        if(plan==null)return false;
        return plan.facilities().stream().filter(f->f.countryId()==registration.country()
                &&f.kind().name().equals("WORKSHOP")&&f.usableBounds().contains(body.position()))
                .anyMatch(f->{var property=services.cityLife().property(f.id());
                    return property!=null&&property.kind().equals("WORKSHOP")
                            &&property.owner().kind()==CityLifeState.OwnerKind.PUBLIC&&!property.locked()
                            &&InfrastructureServer.isReady(level,f.id());});
    }
}
