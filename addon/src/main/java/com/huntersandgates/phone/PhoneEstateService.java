package com.huntersandgates.phone;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.commerce.CommerceState;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;

/** Phase 4 remains the owner of actual ready facilities, deeds, keycards, payments and leases. */
final class PhoneEstateService {
    private static final Map<ServerPlayer,PhoneEstate.Lease> LEASES=new WeakHashMap<>();
    private PhoneEstateService(){}
    static void invalidate(ServerPlayer player){LEASES.remove(player);}
    private static CityLifeState readyState(ServerPlayer player){
        var level=player.server.overworld();
        if(!ModernWorldServer.enabled(level))return null;
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(plan==null)return null;
        var state=CityLifeService.state(player.server);
        return state!=null&&plan.fingerprint().equals(state.infrastructureFingerprint())?state:null;
    }
    static PhoneEstate.View open(ServerPlayer viewer){
        CountryServer.requireThread(viewer.getServer());invalidate(viewer);
        return snapshot(viewer,true,"Completed registered properties only. Choose 1–30 rental days. Owned buildings can be sold to the native estate service.");
    }
    private static PhoneEstate.View snapshot(ServerPlayer viewer,boolean authorize,String message){
        var state=readyState(viewer);
        if(state==null)return PhoneEstate.unavailable("Modern property registry unavailable in this world.");
        long cycle=CityLifeService.cycle(viewer.server);
        var offers=new ArrayList<PhoneEstate.Offer>();
        for(var property:state.properties()){
            var row=project(viewer,property,cycle);
            if(row!=null)offers.add(row);
        }
        offers.sort(Comparator.<PhoneEstate.Offer>comparingInt(o->o.row().owned()||o.row().rented()?0:1)
                .thenComparingDouble(o->Math.hypot(o.row().x()-viewer.getX(),o.row().z()-viewer.getZ()))
                .thenComparing(PhoneEstate.Offer::id));
        var visible=List.copyOf(offers.subList(0,Math.min(offers.size(),PhoneEstate.MAX_ROWS)));
        UUID token=null;
        if(authorize&&visible.stream().anyMatch(o->o.row().buy()||o.row().rent()||o.row().resale()>0)){
            token=UUID.randomUUID();
            LEASES.put(viewer,new PhoneEstate.Lease(viewer.getUUID(),token,viewer.server.overworld().getGameTime(),visible));
        }
        return new PhoneEstate.View(true,offers.size(),visible.stream().map(PhoneEstate.Offer::row).toList(),
                token,PhoneInbox.clean(message,PhoneEstate.MAX_MESSAGE));
    }
    private static PhoneEstate.Offer project(ServerPlayer viewer,CityLifeState.Property p,long cycle){
        var level=viewer.server.overworld();
        var facility=InfrastructureServer.facility(level,p.id()).orElse(null);
        if(facility==null||!InfrastructureServer.isReady(level,p.id())||!facility.kind().name().equals(p.kind())
                ||facility.countryId()!=p.country()||facility.cityId()!=p.city())return null;
        boolean own=p.mayManage(viewer.getUUID()), rented=viewer.getUUID().equals(p.renter())&&p.rentalUntil()>cycle;
        boolean publicVacant=p.owner().kind()==CityLifeState.OwnerKind.PUBLIC&&(p.renter()==null||p.rentalUntil()<=cycle);
        boolean buy=publicVacant&&p.listed()&&p.price()>0, rent=publicVacant&&p.nightlyRent()>0
                &&p.nightlyRent()<=PhoneEstate.MAX_MONEY/PhoneEstate.MAX_RENT_DAYS;
        long resale=own&&(p.renter()==null||p.rentalUntil()<=cycle)?p.price()*4/5:0;
        if(!own&&!rented&&!buy&&!rent)return null;
        String region="Country #"+p.country()+" / City #"+p.city();
        var countries=CountryServer.data(viewer.server);
        if(countries.healthy()&&p.country()<countries.state().countries().size()){
            var country=countries.state().country(p.country());
            if(p.city()<country.cities().size())region=country.name()+" / "+country.cities().get(p.city()).name();
        }
        var entrance=facility.entrance();
        return new PhoneEstate.Offer(p.id(),p.version(),new PhoneEstate.Row(facility.kind().label(),p.address(),
                PhoneInbox.clean(region,PhoneEstate.MAX_TEXT),entrance.getX(),entrance.getZ(),
                buy?p.price():0,rent?p.nightlyRent():0,own,rented,rented?p.rentalUntil():-1,buy,rent,resale));
    }
    static PhoneNetwork.EstateReply act(ServerPlayer viewer,PhoneNetwork.EstateRequest request){
        CountryServer.requireThread(viewer.getServer());
        var lease=LEASES.get(viewer);
        if(lease==null||!lease.token().equals(request.token()))
            return new PhoneNetwork.EstateReply(request.token(),PhoneEstate.unavailable("Listing expired or already used. Reopen the phone."),
                    PhoneBank.unavailable("Reopen the phone to refresh your native wallet."));
        invalidate(viewer);
        if(!viewer.isAlive()||viewer.isRemoved()||viewer.isSpectator()
                ||!(SmartphoneItem.ownedBy(viewer.getMainHandItem(),viewer)||SmartphoneItem.ownedBy(viewer.getOffhandItem(),viewer)))
            return new PhoneNetwork.EstateReply(request.token(),PhoneEstate.unavailable("Hold your own phone and return to active play."),
                    PhoneBank.unavailable("Reopen the phone to refresh your wallet."));
        var state=readyState(viewer);
        if(state==null)return new PhoneNetwork.EstateReply(request.token(),PhoneEstate.unavailable("Property registry unavailable."),
                PhoneBank.unavailable("Reopen the phone to refresh your wallet."));
        var expected=request.index()>=0&&request.index()<lease.offers().size()?lease.offers().get(request.index()):null;
        var property=expected==null?null:state.property(expected.id());
        var current=property==null?null:project(viewer,property,CityLifeService.cycle(viewer.server));
        String message;
        if(!PhoneEstate.validDuration(request.action(),request.days())||!lease.permits(viewer.getUUID(),request.token(),viewer.server.overworld().getGameTime(),request.index(),request.action(),current))
            message="Listing changed or quote expired. Reopen the phone to review.";
        else{
            var result=switch(request.action()){
                case BUY->CityLifeService.purchase(viewer,expected.id(),expected.version());
                case RENT_WEEK,RENT_CUSTOM->CityLifeService.rent(viewer,expected.id(),request.days(),expected.version());
                case SELL->CityLifeService.sell(viewer,expected.id(),expected.version());
            };
            message=result.message();
        }
        PhoneBankSessions.invalidate(viewer);PhoneMarketService.invalidate(viewer);
        var services=SocietyServices.state(viewer.server);
        var bank=services==null?PhoneBank.unavailable("Native payment records unavailable."):
                PhoneBank.view(PhoneBank.quote(viewer.getUUID(),PlayerGuildFunds.balance(viewer),
                        services.commerce().payments().stream().filter(p->p.owner.equals(CommerceState.Owner.player(viewer.getUUID())))
                                .map(p->new PhoneBank.Receipt(viewer.getUUID(),p.id,p.amount,p.reason)).toList()),null,
                        "Reopen the phone before collecting proceeds.");
        return new PhoneNetwork.EstateReply(request.token(),snapshot(viewer,false,message),bank);
    }
}
