package com.huntersandgates.phone;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.currency.WorldCredits;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Shared read-only storefront quotes for Banking and Market. The native
 * city shop owns inventory, funds, sales and item delivery. */
public final class PhoneShopService {
    public static final int MAX_OFFERS=12;
    private static final Set<String> SHOP_KINDS=Set.of("SHOP","SUPERMARKET","RESTAURANT");
    public record Quote(UUID actor,String facility,long version,String address,CityLifeService.ShopOffer stock,int maximum){}
    private record Context(CityLifeState city,InfrastructurePlan plan){}
    private PhoneShopService(){}
    private static Context context(ServerPlayer p){
        CountryServer.requireThread(p.server);
        if(!p.isAlive()||p.isRemoved()||p.isSpectator()||!WorldCredits.available(p)||p.serverLevel()!=p.server.overworld()
                ||!ModernWorldServer.enabled(p.serverLevel())||!PhoneCredentialService.carriesBankCard(p)
                ||!p.serverLevel().hasChunkAt(p.blockPosition()))return null;
        var city=CityLifeService.state(p.server);
        var plan=InfrastructureServer.planFor(p.serverLevel()).orElse(null);
        return city==null||plan==null||!plan.fingerprint().equals(city.infrastructureFingerprint())?null:new Context(city,plan);
    }
    private static boolean admitted(ServerPlayer p,Context c,InfrastructurePlan.Facility f){
        if(f==null||!SHOP_KINDS.contains(f.kind().name())||!InfrastructureServer.isReady(p.serverLevel(),f.id())
                ||!p.serverLevel().hasChunkAt(f.terminal()))return false;
        var property=c.city().property(f.id());
        return property!=null&&property.kind().equals(f.kind().name())
                &&(property.owner().kind()==CityLifeState.OwnerKind.PUBLIC||property.owner().kind()==CityLifeState.OwnerKind.CIVILIAN)
                &&property.mayEnter(p.getUUID(),CityLifeService.cycle(p.server))
                &&(f.usableBounds().contains(p.position())||p.distanceToSqr(Vec3.atCenterOf(f.terminal()))<=16*16);
    }
    private static Quote quote(ServerPlayer p,Context c,String facility,String offer,long wallet){
        var f=c.plan().facility(facility).orElse(null);
        if(wallet<1||wallet>PhoneFinance.MAX_WALLET||!admitted(p,c,f))return null;
        var stock=CityLifeService.shopOffers(p.server,facility).stream().filter(s->s.id().equals(offer)).findFirst().orElse(null);
        if(stock==null||stock.price()<1||stock.price()>PhoneMarket.MAX_PRICE||stock.available()<1||stock.available()>64)return null;
        int max=(int)Math.min(Math.min(16,stock.available()),wallet/stock.price());
        if(max<1)return null;
        return new Quote(p.getUUID(),facility,c.city().property(facility).version(),
                PhoneInbox.clean(f.address(),PhoneMarket.MAX_TITLE),stock,max);
    }
    public static List<Quote> offers(ServerPlayer p){
        var c=context(p);if(c==null)return List.of();
        long wallet=WorldCredits.balance(p);
        if(wallet<1)return List.of();
        var nearby=c.city().businesses().stream().map(b->c.plan().facility(b.facility()).orElse(null))
                .filter(f->admitted(p,c,f))
                .sorted(Comparator.comparingDouble((InfrastructurePlan.Facility f)->p.distanceToSqr(Vec3.atCenterOf(f.terminal())))
                        .thenComparing(InfrastructurePlan.Facility::id)).limit(3).toList();
        var result=new ArrayList<Quote>();
        for(var f:nearby)for(var s:CityLifeService.shopOffers(p.server,f.id()).stream()
                .sorted(Comparator.comparing(CityLifeService.ShopOffer::id)).toList()){
            var current=quote(p,c,f.id(),s.id(),wallet);
            if(current!=null)result.add(current);
            if(result.size()>=MAX_OFFERS)return List.copyOf(result);
        }
        return List.copyOf(result);
    }
    public static CityLifeState.Outcome purchase(ServerPlayer p,Quote expected,long count){
        var c=context(p);
        if(c==null||expected==null||!p.getUUID().equals(expected.actor())||p.server.getPlayerList().getPlayer(p.getUUID())!=p
                ||count<1||count>expected.maximum()
                ||!expected.equals(quote(p,c,expected.facility(),expected.stock().id(),WorldCredits.balance(p))))
            return new CityLifeState.Outcome(false,"Shop stock, price, card, location or property authorization changed. Reopen your phone.",null);
        return CityLifeService.buyGoods(p,expected.facility(),expected.stock().id(),(int)count);
    }
}
