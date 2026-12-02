package com.huntersandgates.phone;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.civic.CivicState;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Saved principal, funded recipient escrow and actual native shop settlement. */
public final class PhoneFinanceService {
    private record Offer(String target,String item,PhoneFinance.Row row){}
    private record Lease(UUID actor,UUID token,long tick,long wallet,OptionalLong savings,List<Offer> offers){}
    private static final Map<ServerPlayer,Lease> LEASES=new WeakHashMap<>();
    private PhoneFinanceService(){}
    static void invalidate(ServerPlayer player){LEASES.remove(player);}
    public static PhoneFinance.View open(ServerPlayer player){
        CountryServer.requireThread(player.server);invalidate(player);
        var services=SocietyServices.state(player.server);
        return services==null?PhoneFinance.unavailable("Native banking records unavailable."):snapshot(player,services,true,
                "Savings reserve existing gold without interest. Transfers use native escrow. Shop checkout requires your bank card and a nearby actual shop.");
    }
    private static PhoneFinance.View snapshot(ServerPlayer player,SocietyServicesState services,boolean authorize,String message){
        long wallet=PlayerGuildFunds.balance(player);
        if(wallet<0||wallet>PhoneFinance.MAX_WALLET)return PhoneFinance.unavailable("Native wallet balance is outside the supported settlement range.");
        var saved=PhoneSavingsAccount.read(player);
        var offers=offers(player,services,wallet,saved);
        UUID token=null;
        if(authorize&&!offers.isEmpty()){
            token=UUID.randomUUID();LEASES.put(player,new Lease(player.getUUID(),token,player.server.overworld().getGameTime(),wallet,saved,offers));
        }
        return new PhoneFinance.View(true,saved.isPresent(),wallet,saved.orElse(0),offers.stream().map(Offer::row).toList(),token,
                PhoneInbox.clean(message,PhoneFinance.MAX_DETAIL),PhoneCurrencyService.snapshot(player));
    }
    private static Offer row(String target,String item,PhoneFinance.Action action,String title,String detail,long unit,long maximum){
        return new Offer(target,item,new PhoneFinance.Row(action,PhoneInbox.clean(title,PhoneFinance.MAX_TITLE),
                PhoneInbox.clean(detail,PhoneFinance.MAX_DETAIL),unit,maximum));
    }
    private static List<Offer> offers(ServerPlayer player,SocietyServicesState services,long wallet,OptionalLong saved){
        var result=new ArrayList<Offer>();
        if(saved.isPresent()){
            long principal=saved.getAsLong();
            long deposit=PhoneSavings.depositLimit(wallet,principal),withdraw=PhoneSavings.withdrawLimit(wallet,principal);
            if(deposit>0)result.add(row("savings","",PhoneFinance.Action.DEPOSIT,"Deposit savings","Move available native gold into non-spendable savings.",1,deposit));
            if(withdraw>0)result.add(row("savings","",PhoneFinance.Action.WITHDRAW,"Withdraw savings","Release reserved principal into the same native gold wallet.",1,withdraw));
        }
        if(wallet>0){
            player.server.getPlayerList().getPlayers().stream()
                    .filter(p->!player.getUUID().equals(p.getUUID())&&p.isAlive()&&!p.isRemoved()&&!p.isSpectator())
                    .sorted(Comparator.comparing(ServerPlayer::getUUID)).map(p->recipient(player,services,p,wallet))
                    .filter(Objects::nonNull).limit(12).forEach(result::add);
            // Keep the existing online choices first. Fill remaining recipient rows with
            // verified offline accounts, never hidden civic identities or arbitrary UUIDs.
            long remaining=12-result.stream().filter(o->o.row().action()==PhoneFinance.Action.TRANSFER).count();
            if(remaining>0)services.civic().registrations().stream()
                    .filter(r->r.player()&&!r.concealed()&&r.status()!=CivicState.LicenseStatus.UNREGISTERED
                            &&r.status()!=CivicState.LicenseStatus.DECEASED)
                    .sorted(Comparator.comparing(CivicState.Registration::id))
                    .map(r->offlineRecipient(player,r.id(),wallet)).filter(Objects::nonNull)
                    .limit(remaining).forEach(result::add);
            if(PhoneCredentialService.carriesBankCard(player)&&player.level().dimension().equals(Level.OVERWORLD)
                    &&ModernWorldServer.enabled(player.server.overworld())){
                var plan=InfrastructureServer.planFor(player.server.overworld()).orElse(null);
                if(plan!=null&&plan.fingerprint().equals(services.cityLife().infrastructureFingerprint())){
                    var nearby=services.cityLife().businesses().stream().map(b->plan.facility(b.facility()).orElse(null))
                            .filter(f->f!=null&&nearPublicShop(player,services,f))
                            .sorted(Comparator.comparingDouble((InfrastructurePlan.Facility f)->player.distanceToSqr(Vec3.atCenterOf(f.terminal())))
                                    .thenComparing(InfrastructurePlan.Facility::id)).limit(3).toList();
                    for(var facility:nearby){
                        for(var offer:CityLifeService.shopOffers(player.server,facility.id()).stream().sorted(Comparator.comparing(CityLifeService.ShopOffer::id)).toList()){
                            if(offer.price()<1||offer.available()<1)continue;
                            long max=Math.min(Math.min(16,offer.available()),wallet/offer.price());
                            if(max>0)result.add(row(facility.id(),offer.id(),PhoneFinance.Action.BUY_GOODS,
                                    "Buy "+offer.label(),facility.address()+" · "+offer.price()+" gold each · stock "+offer.available()+" · "+offer.item(),
                                    offer.price(),max));
                        }
                    }
                }
            }
        }
        return List.copyOf(result.subList(0,Math.min(result.size(),PhoneFinance.MAX_ROWS)));
    }
    private static Offer recipient(ServerPlayer player,SocietyServicesState services,ServerPlayer target,long wallet){
        // Only actual online player accounts; do not publish hidden rank, coordinates or citizenship.
        var r=services.civic().registration(target.getUUID());
        if(r!=null&&r.concealed())return null;
        var countries=CountryServer.data(player.server);
        if(!countries.healthy())return null;
        var c=countries.state().citizen(target.getUUID());
        if(c==null||!c.player()||!c.active())return null;
        String detail="Online registered player · same native gold currency · funded recipient escrow.";
        // A public civic registration may already disclose a country, but private residence is not exported.
        if(r!=null&&!r.concealed()&&r.status()!=com.huntersandgates.society.civic.CivicState.LicenseStatus.UNREGISTERED
                &&r.country()<countries.state().countries().size())
            detail="Public registration: "+countries.state().country(r.country()).name()+" · same gold currency; funded recipient escrow.";
        return row(target.getUUID().toString(),"",PhoneFinance.Action.TRANSFER,"Send to "+target.getGameProfile().getName(),detail,1,
                Math.min(wallet,PhoneFinance.MAX_TRANSFER));
    }
    private static Offer offlineRecipient(ServerPlayer player,UUID id,long wallet){
        var r=CommerceService.offlineTransferRecipient(player,id);
        if(r==null)return null;
        var country=CountryServer.data(player.server).state().country(r.country()).name();
        return row(id.toString(),"",PhoneFinance.Action.TRANSFER,"Send to "+r.name(),
                "Offline registered player · "+country+" · funded recipient escrow; collect after login.",
                1,Math.min(wallet,PhoneFinance.MAX_TRANSFER));
    }
    private static boolean nearPublicShop(ServerPlayer player,SocietyServicesState services,InfrastructurePlan.Facility f){
        var p=services.cityLife().property(f.id());
        return p!=null&&p.owner().kind()==CityLifeState.OwnerKind.PUBLIC&&p.mayEnter(player.getUUID(),CityLifeService.cycle(player.server))
                &&InfrastructureServer.isReady(player.serverLevel(),f.id())
                &&(f.usableBounds().contains(player.position())||player.distanceToSqr(Vec3.atCenterOf(f.terminal()))<=16*16);
    }
    public static PhoneNetwork.FinanceReply act(ServerPlayer player,PhoneNetwork.FinanceRequest request){
        CountryServer.requireThread(player.server);
        var lease=LEASES.get(player);
        if(lease==null||!lease.token().equals(request.token()))return denied(request,"Banking quote expired or already used.");
        invalidate(player);
        if(!player.isAlive()||player.isRemoved()||player.isSpectator()
                ||!(SmartphoneItem.ownedBy(player.getMainHandItem(),player)||SmartphoneItem.ownedBy(player.getOffhandItem(),player))
                ||!PhoneFinance.validLease(lease.actor(),player.getUUID(),lease.token(),request.token(),lease.tick(),player.server.overworld().getGameTime())
                ||request.index()<0||request.index()>=lease.offers().size()||!PhoneFinance.validRequest(request.quantity()))
            return denied(request,"Hold your own phone and reopen the expired banking quote.");
        var services=SocietyServices.state(player.server);
        if(services==null)return denied(request,"Native payment records unavailable.");
        long wallet=PlayerGuildFunds.balance(player);var saved=PhoneSavingsAccount.read(player);
        var expected=lease.offers().get(request.index());
        String message;
        if(wallet!=lease.wallet()||!saved.equals(lease.savings())||expected.row().action()!=request.action()
                ||request.quantity()>expected.row().maximum()||!offers(player,services,wallet,saved).contains(expected))
            message="Balance, recipient, stock or price changed. Reopen your phone.";
        else{
            long amount=expected.row().cost(request.quantity());
            message=switch(request.action()){
                case DEPOSIT->PhoneSavingsAccount.move(player,true,amount)?"Deposited "+amount+" native gold.":"Savings deposit refused.";
                case WITHDRAW->PhoneSavingsAccount.move(player,false,amount)?"Withdrew "+amount+" native gold.":"Savings withdrawal refused.";
                case TRANSFER->{
                    UUID target=UUID.fromString(expected.target());
                    var online=player.server.getPlayerList().getPlayer(target);
                    var data=SocietyServices.nativeData(player.server);
                    yield (online==null?CommerceService.queueOfflinePlayerTransfer(player,target,data,services.commerce(),amount)
                            :CommerceService.queuePlayerTransfer(player,online,data,services.commerce(),amount)).message();
                }
                case BUY_GOODS->CityLifeService.buyGoods(player,expected.target(),expected.item(),(int)request.quantity()).message();
            };
        }
        PhoneBankSessions.invalidate(player);
        return new PhoneNetwork.FinanceReply(request.token(),snapshot(player,services,false,message),
                PhoneBankService.refreshed(player,services,"Reopen the phone before collecting proceeds."));
    }
    private static PhoneNetwork.FinanceReply denied(PhoneNetwork.FinanceRequest r,String message){
        return new PhoneNetwork.FinanceReply(r.token(),PhoneFinance.unavailable(message),PhoneBank.unavailable("Reopen your phone to refresh the wallet."));
    }
}
