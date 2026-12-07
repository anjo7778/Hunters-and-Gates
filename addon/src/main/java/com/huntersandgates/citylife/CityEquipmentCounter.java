package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.commerce.CommerceState;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Staffed consignment counter. Native Hunter marketplace lots remain the only stock;
 * no second inventory, shop wallet, restocking mint or identity is created. */
public final class CityEquipmentCounter {
    public static final int MAX_ROWS=16;
    private static final long LEASE_TICKS=1200;
    public record Row(String title,String item,int quantity,int damage,int maxDamage,long totalPrice){}
    public record View(boolean open,List<Row> rows,List<CommerceService.LotView> pickups,UUID token,String message){
        public View{rows=List.copyOf(rows);pickups=List.copyOf(pickups);}
    }
    private record Counter(SocietyServicesState services,InfrastructurePlan.Facility facility,long version,UUID worker){}
    private record Offer(UUID id,CommerceState.Owner seller,long opened,long ends,CompoundTag exact,Row row){}
    private record Lease(UUID token,UUID actor,String facility,long version,UUID worker,long issued,List<Offer> offers){}
    private static final Map<ServerPlayer,Lease> LEASES=new WeakHashMap<>();
    private CityEquipmentCounter(){}

    private static Counter counter(ServerPlayer player,String id){
        CountryServer.requireThread(player.server);
        if(!player.isAlive()||player.isRemoved()||player.isSpectator()||player.serverLevel()!=player.server.overworld()
                ||!player.serverLevel().hasChunkAt(player.blockPosition()))return null;
        var services=SocietyServices.state(player.server);
        var plan=InfrastructureServer.planFor(player.serverLevel()).orElse(null);
        if(services==null||plan==null||!plan.fingerprint().equals(services.cityLife().infrastructureFingerprint()))return null;
        var city=services.cityLife();var property=city.property(id);var business=city.business(id);
        var facility=plan.facility(id).orElse(null);
        if(facility==null||!facility.kind().name().equals("WORKSHOP")||property==null||!property.kind().equals("WORKSHOP")
                ||property.country()!=facility.countryId()||property.city()!=facility.cityId()||business==null
                ||property.owner().kind()==CityLifeState.OwnerKind.PLAYER
                ||!property.mayEnter(player.getUUID(),CityLifeService.cycle(player.server))
                ||!player.serverLevel().hasChunkAt(facility.terminal())||!CityLifeService.nearService(player,id))return null;
        for(UUID employee:business.employees().stream().sorted().toList()){
            var person=city.civilian(employee);
            if(person==null||person.health()<=0||person.routine()!=CityLifeState.Routine.WORKING
                    ||person.trip()!=null||!id.equals(person.workplace())||!id.equals(person.location()))continue;
            var body=CityLifeService.transitBody(player.serverLevel(),employee);
            if(body==null||body.isPassenger()||!player.serverLevel().hasChunkAt(body.blockPosition()))continue;
            if((facility.usableBounds().contains(body.position())||body.distanceToSqr(Vec3.atCenterOf(facility.entrance()))<=4*4)
                    &&body.distanceToSqr(player)<=16*16)return new Counter(services,facility,property.version(),employee);
        }
        return null;
    }

    private static Offer offer(ServerPlayer player,Counter counter,HunterSocietySavedData data,CommerceState.Lot lot){
        if(lot==null||lot.owner.kind()!=CommerceState.Kind.HUNTER||lot.status!=CommerceState.LotStatus.FIXED_PRICE
                ||lot.equipped||lot.bidder!=null||lot.bid!=0||lot.bids!=0||lot.reserve<1||lot.reserve>CommerceState.MAX_PRICE
                ||data.getSimulationCycle()<lot.openedCycle||data.getSimulationCycle()>=lot.endsCycle)return null;
        var seller=data.getHunterProfile(lot.owner.id());
        var life=counter.services().life().person(lot.owner.id());
        if(seller==null||seller.status!=HunterLifeStatus.ACTIVE||life==null||!life.active()||life.dead()
                ||life.country()!=counter.facility().countryId())return null;
        ItemStack stack;
        try{stack=ItemStack.parseOptional(player.server.registryAccess(),lot.stack);}
        catch(RuntimeException invalid){return null;}
        if(stack.isEmpty()||stack.is(net.minecraft.world.item.Items.IRON_INGOT)||stack.is(net.minecraft.world.item.Items.STICK)
                ||!CommerceService.listingEligible(stack,true))return null;
        var row=new Row(lot.title,BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(),stack.getCount(),
                stack.getDamageValue(),stack.getMaxDamage(),lot.reserve);
        return new Offer(lot.id,lot.owner,lot.openedCycle,lot.endsCycle,lot.stack.copy(),row);
    }

    public static View open(ServerPlayer player,String id){
        CountryServer.requireThread(player.server);LEASES.remove(player);
        var counter=counter(player,id);
        if(counter==null)return new View(false,List.of(),List.of(),null,"Visit a ready workshop with a physically present on-duty employee.");
        var data=SocietyServices.nativeData(player.server);
        var pickups=CommerceService.snapshot(player,data,counter.services().commerce()).lots().stream()
                .filter(CommerceService.LotView::mayClaim).sorted(Comparator.comparing(CommerceService.LotView::id))
                .limit(MAX_ROWS).toList();
        var offers=new ArrayList<Offer>();
        for(var lot:counter.services().commerce().lots().stream()
                .filter(l->l.owner.kind()==CommerceState.Kind.HUNTER&&l.status==CommerceState.LotStatus.FIXED_PRICE)
                .sorted(Comparator.comparingLong((CommerceState.Lot l)->l.endsCycle).thenComparing(l->l.id)).toList()){
            var current=offer(player,counter,data,lot);
            if(current!=null)offers.add(current);
            if(offers.size()>=MAX_ROWS)break;
        }
        if(offers.isEmpty())return new View(true,List.of(),pickups,null,"No local Hunter consignments are currently for sale.");
        UUID token=UUID.randomUUID();
        LEASES.put(player,new Lease(token,player.getUUID(),id,counter.version(),counter.worker(),player.server.overworld().getGameTime(),List.copyOf(offers)));
        return new View(true,offers.stream().map(Offer::row).toList(),pickups,token,"Local Hunter consignments · up to 16 real lots.");
    }

    /** Presentation-only quote identity; purchase retains every live access and one-use check. */
    public static Optional<String> quotedFacility(ServerPlayer player,UUID token){
        CountryServer.requireThread(player.server);var lease=LEASES.get(player);
        return lease!=null&&lease.token().equals(token)&&lease.actor().equals(player.getUUID())
                ?Optional.of(lease.facility()):Optional.empty();
    }

    /** The original personal warehouse is shared across counters; no facility provenance is invented. */
    public static CommerceService.Result collect(ServerPlayer player,String facility,UUID lot){
        CountryServer.requireThread(player.server);var current=counter(player,facility);
        if(current==null)return denied("Visit a ready workshop with a physically present on-duty employee to collect your warehouse items.");
        return CommerceService.claimLot(player,SocietyServices.nativeData(player.server),current.services().commerce(),lot);
    }

    public static CommerceService.Result purchase(ServerPlayer player,UUID token,int index){
        CountryServer.requireThread(player.server);
        var lease=LEASES.get(player);
        if(lease==null||!lease.token().equals(token))return denied("Counter quote expired or already used.");
        LEASES.remove(player);
        long now=player.server.overworld().getGameTime();
        if(!player.getUUID().equals(lease.actor())||now<lease.issued()||now-lease.issued()>LEASE_TICKS
                ||index<0||index>=lease.offers().size())return denied("Reopen the workshop counter for a current quote.");
        var current=counter(player,lease.facility());
        if(current==null||current.version()!=lease.version()||!current.worker().equals(lease.worker()))
            return denied("Workshop access or on-duty employee changed. No charge.");
        var expected=lease.offers().get(index);
        var data=SocietyServices.nativeData(player.server);
        var ledger=current.services().commerce();
        var fresh=offer(player,current,data,ledger.lot(expected.id()));
        if(!expected.equals(fresh))return denied("Original consignment, price or availability changed. No charge.");
        return CommerceService.buyFixedPrice(player,data,ledger,expected.id(),expected.row().totalPrice());
    }
    private static CommerceService.Result denied(String message){return new CommerceService.Result(false,message,null);}
}
