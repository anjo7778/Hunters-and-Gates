package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.ui.CityTerminalAccess;
import com.huntersandgates.citylife.CityLifeState.Position;
import com.huntersandgates.citylife.CounterReceipts.Result;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.equipment.EquipmentMarketValue;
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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.phys.Vec3;

/** Staffed consignment counter. Native Hunter marketplace lots remain the only stock;
 * no second inventory, shop wallet, restocking mint or identity is created. */
public final class CityEquipmentCounter {
    public static final int MAX_ROWS=16;
    public record Row(String title,String item,int quantity,int damage,int maxDamage,long totalPrice){}
    public record View(boolean open,List<Row> rows,UUID token,String message){
        public View{rows=List.copyOf(rows);}
    }
    private record Counter(SocietyServicesState services,InfrastructurePlan.Facility facility,long version,UUID worker){}
    private record Offer(UUID id,CommerceState.Owner seller,long opened,long ends,int stockCountry,CompoundTag exact,Row row){}
    private record Lease(UUID token,UUID actor,String facility,String fingerprint,long version,UUID worker,
                         long issued,List<Offer> offers,Binding binding){}
    // The original property object expires on reload. Only the journal survives.
    private record Binding(UUID installation,UUID request,CityLifeState.Property property,Position clicked){}
    private static final Map<ServerPlayer,Lease> LEASES=new WeakHashMap<>();
    private CityEquipmentCounter(){}

    /** Both consignment and specialist requests use the original workshop forecourt lectern.
     * The specialist's identity and permission checks remain with the institution and portal. */
    public static boolean atWorkshop(ServerPlayer player,InfrastructurePlan plan,
                                     InfrastructurePlan.Facility facility,CityLifeState city){
        CountryServer.requireThread(player.server);
        return facility.kind()==FacilityKind.WORKSHOP && CityTerminalAccess.atServiceLectern(player,facility)
                && WorkshopCounterPolicy.available(city,plan.fingerprint(),facility.id(),facility.countryId(),facility.cityId())
                && city.property(facility.id()).mayEnter(player.getUUID(),CityLifeService.cycle(player.server));
    }

    private static Counter counter(ServerPlayer player,String id,ImportedWorkshop desk,Position clicked,UUID quotedWorker){
        CountryServer.requireThread(player.server);
        // Recheck after quote creation too, in case this ID became reserved in the interim.
        if(desk==null ? com.huntersandgates.city.ui.ImportedDeskRouting.reserved(player,id)
                : !com.huntersandgates.city.ui.ImportedDeskRouting.active(player,desk))return null;
        var services=SocietyServices.state(player.server);
        var plan=InfrastructureServer.planFor(player.serverLevel()).orElse(null);
        if(services==null||plan==null)return null;
        var facility=plan.facility(id).orElse(null);
        if(facility==null||!atWorkshop(player,plan,facility,services.cityLife()))return null;
        var city=services.cityLife();var property=city.property(id);
        if(desk!=null&&(!facility.address().equals(property.address())||!desk.matches(player,clicked,plan,facility)))return null;
        UUID employee=worker(player.serverLevel(),facility,city,desk!=null,player,quotedWorker);
        return employee==null?null:new Counter(services,facility,property.version(),employee);
    }

    static boolean staffedApproach(ServerLevel level,InfrastructurePlan plan,
                                    InfrastructurePlan.Facility facility,CityLifeState city){
        return WorkshopCounterPolicy.available(city,plan.fingerprint(),facility.id(),facility.countryId(),facility.cityId())
                &&worker(level,facility,city,true,null,null)!=null;
    }

    // Directions check staff at the desk. Only a physical visit can check sight and range
    // to the visitor, and only the original employee can fulfill a selected quote.
    private static UUID worker(ServerLevel level,InfrastructurePlan.Facility facility,CityLifeState city,
                               boolean imported,ServerPlayer visitor,UUID quotedWorker){
        String id=facility.id();
        for(UUID employee:WorkshopCounterPolicy.candidates(city.business(id),quotedWorker)){
            if(!WorkshopCounterPolicy.onDuty(city,id,employee))continue;
            var body=CityLifeService.transitBody(level,employee);
            if(body==null||body.isPassenger()||!level.hasChunkAt(body.blockPosition()))continue;
            if(imported&&(body.distanceToSqr(Vec3.atCenterOf(facility.terminal()))>4*4
                    ||visitor!=null&&!body.hasLineOfSight(visitor)))continue;
            if((facility.usableBounds().contains(body.position())||body.distanceToSqr(Vec3.atCenterOf(facility.entrance()))<=4*4)
                    &&(visitor==null||body.distanceToSqr(visitor)<=16*16))return employee;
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
        // A seller move cannot relocate frozen stock. Keep legacy unlocated lots on the existing path.
        if(lot.stockCountry>=0&&lot.stockCountry!=counter.facility().countryId())return null;
        // Preserve physical production custody at display, selection and final settlement.
        var city=counter.services().cityLife();
        var office=counter.facility();
        var deed=city.property(office.id());
        if(deed==null||deed.owner()==null||deed.version()!=counter.version()
                ||!lot.stockedAt(office.countryId(),city.infrastructureFingerprint(),office.id(),
                        deed.owner().id(),counter.version()))return null;
        ItemStack stack;
        try{stack=ItemStack.parseOptional(player.server.registryAccess(),lot.stack);}
        catch(RuntimeException invalid){return null;}
        if(stack.isEmpty()||!CommerceService.listingEligible(stack,true))return null;
        // Fixed-price markets also admit fuel, raw materials and workshop components.
        var profile=EquipmentMarketValue.profile(stack).orElse(null);
        if(profile!=null){
            if(!WorkshopCounterPolicy.finishedGear(profile.kind()))return null;
        }else if(!(stack.getItem() instanceof ArmorItem || stack.getItem() instanceof ShieldItem
                || stack.getItem() instanceof DiggerItem || CommerceService.recognizedMarketWeapon(stack)))return null;
        // Match fixed-price checkout before a lot takes a row. The seller sets the price.
        if(CommerceService.marketValue(stack,data)<=0)return null;
        var item=BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        if(item.isBlank()||item.length()>256||stack.getDamageValue()<0||stack.getDamageValue()>stack.getMaxDamage())return null;
        var row=new Row(lot.title,item,stack.getCount(),stack.getDamageValue(),stack.getMaxDamage(),lot.reserve);
        return new Offer(lot.id,lot.owner,lot.openedCycle,lot.endsCycle,lot.stockCountry,lot.stack.copy(),row);
    }

    public static View open(ServerPlayer player,String id){
        return open(player,id,null,null);
    }

    static View open(ServerPlayer player,ImportedWorkshop desk,Position clicked){
        return open(player,desk.facility(),desk,clicked);
    }

    private static View open(ServerPlayer player,String id,ImportedWorkshop desk,Position clicked){
        CountryServer.requireThread(player.server);LEASES.remove(player);
        var counter=counter(player,id,desk,clicked,null);
        if(counter==null)return new View(false,List.of(),null,"Visit the lectern at an open workshop with an on-duty employee.");
        var data=SocietyServices.nativeData(player.server);
        var offers=new ArrayList<Offer>();
        for(var lot:counter.services().commerce().lots().stream()
                .filter(l->l.owner.kind()==CommerceState.Kind.HUNTER&&l.status==CommerceState.LotStatus.FIXED_PRICE)
                .sorted(Comparator.comparingLong((CommerceState.Lot l)->l.endsCycle).thenComparing(l->l.id)).toList()){
            var current=offer(player,counter,data,lot);
            if(current!=null)offers.add(current);
            if(offers.size()>=MAX_ROWS)break;
        }
        if(offers.isEmpty())return new View(true,List.of(),null,"No eligible Hunter consignments at this counter. No stock is generated.");
        UUID token=UUID.randomUUID();
        LEASES.put(player,new Lease(token,player.getUUID(),id,counter.services().cityLife().infrastructureFingerprint(),
                counter.version(),counter.worker(),player.server.overworld().getGameTime(),List.copyOf(offers),
                desk==null?null:new Binding(desk.installation(),UUID.randomUUID(),counter.services().cityLife().property(id),clicked)));
        return new View(true,offers.stream().map(Offer::row).toList(),token,"Hunter consignments · Up to 16 listings. Item locations aren't shown. Claim purchases through the Market warehouse.");
    }

    public static CommerceService.Result purchase(ServerPlayer player,UUID token,int index){
        CountryServer.requireThread(player.server);
        var lease=LEASES.get(player);
        if(lease==null||lease.binding()!=null||!lease.token().equals(token))return denied("Counter quote expired or already used.");
        LEASES.remove(player);
        var checked=verify(player,null,null,lease,index);
        if(checked==null)return denied("Workshop access or consignment changed. Reopen the counter. No charge.");
        return checked.buy(player);
    }

    /** Only the selected server-side row can issue a receipt. The display token
     * alone never authorizes payment at an imported desk. */
    static Optional<CounterReceipts.Entry> select(ServerPlayer player,ImportedWorkshop desk,Position clicked,
                                                 UUID token,int row,CounterReceipts.Journal journal){
        CountryServer.requireThread(player.server);
        var lease=LEASES.get(player);
        if(lease==null||lease.binding()==null||!lease.token().equals(token))return Optional.empty();
        var checked=verify(player,desk,clicked,lease,row);
        if(checked==null){
            LEASES.remove(player);
            return Optional.empty();
        }
        return CounterReceipts.issue(journal,checked.terms(lease,row),lease.binding().request());
    }

    private record Checked(Offer expected,CommerceState ledger,HunterSocietySavedData data){
        CommerceService.Result buy(ServerPlayer player){
            return CommerceService.buyFixedPrice(player,data,ledger,expected.id(),expected.row().totalPrice());
        }

        CounterReceipts.Offer terms(Lease lease,int row){
            var item=expected.row();
            var equipment=new CounterReceipts.Equipment(expected.id(),expected.seller().id(),lease.worker(),
                    lease.binding().installation(),row,item.item(),item.quantity(),item.damage(),item.maxDamage());
            return new CounterReceipts.Offer(lease.actor(),lease.fingerprint(),lease.facility(),lease.binding().clicked(),
                    lease.version(),data.getSimulationCycle(),CounterReceipts.Product.EQUIPMENT,
                    item.totalPrice(),0,0,0,0,equipment);
        }
    }

    private static Checked verify(ServerPlayer player,ImportedWorkshop desk,Position clicked,Lease lease,int row){
        var binding=lease.binding();
        long now=player.server.overworld().getGameTime();
        if((desk==null)!=(binding==null))return null;
        if(binding!=null&&(!desk.installation().equals(binding.installation())||!binding.clicked().equals(clicked)))return null;
        if(!player.getUUID().equals(lease.actor())||!WorkshopCounterPolicy.currentQuote(lease.issued(),now)
                ||row<0||row>=lease.offers().size())return null;
        var current=counter(player,lease.facility(),desk,clicked,lease.worker());
        if(current==null||binding!=null&&binding.property()!=current.services().cityLife().property(lease.facility())
                ||!lease.fingerprint().equals(current.services().cityLife().infrastructureFingerprint())
                ||current.version()!=lease.version()||!current.worker().equals(lease.worker()))return null;
        var expected=lease.offers().get(row);
        var data=SocietyServices.nativeData(player.server);
        var ledger=current.services().commerce();
        if(data.getSimulationCycle()<0||!expected.equals(offer(player,current,data,ledger.lot(expected.id()))))return null;
        return new Checked(expected,ledger,data);
    }

    /** The market owns the debit, seller payable and warehouse transfer. A
     * partial or ambiguous result is never retried as an independent purchase. */
    static Result settle(ServerPlayer player,ImportedWorkshop desk,UUID request,CounterReceipts.Offer terms){
        CountryServer.requireThread(player.server);
        var lease=LEASES.get(player);
        if(lease==null||lease.binding()==null||!lease.binding().request().equals(request))return Result.DECLINED;
        LEASES.remove(player);
        int row=terms.equipment().row();
        var checked=verify(player,desk,terms.counter(),lease,row);
        if(checked==null||!terms.equals(checked.terms(lease,row)))return Result.DECLINED;
        var expected=checked.expected();
        var result=checked.buy(player);
        if(!result.ok())return Result.DECLINED;
        var lot=checked.ledger().lot(expected.id());
        if(!expected.id().equals(result.id())||lot==null||!lot.owner.equals(CommerceState.Owner.player(terms.actor()))
                ||!expected.exact().equals(lot.stack)
                ||lot.status!=CommerceState.LotStatus.STORED&&lot.status!=CommerceState.LotStatus.IN_TRANSIT)
            return Result.PENDING;
        return Result.COMPLETED;
    }

    private static CommerceService.Result denied(String message){return new CommerceService.Result(false,message,null);}
}
