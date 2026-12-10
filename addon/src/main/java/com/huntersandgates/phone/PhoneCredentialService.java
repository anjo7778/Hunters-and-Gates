package com.huntersandgates.phone;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.currency.WorldCredits;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.WorldCurrencyLabels;
import com.huntersandgates.transport.service.TransportState;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** Reads current native records for every issuance and every inspection. No credential grants an entitlement. */
public final class PhoneCredentialService {
    private static final Map<ServerPlayer,PhoneCredentials.Lease> LEASES=new WeakHashMap<>();
    private PhoneCredentialService(){}
    static void invalidate(ServerPlayer viewer){LEASES.remove(viewer);}
    public static PhoneCredentials.View open(ServerPlayer viewer){
        CountryServer.requireThread(viewer.getServer());invalidate(viewer);
        return snapshot(viewer,true,"Current native records. Physical copies are owner-bound; possession alone grants no access.");
    }
    private static PhoneCredentials.View snapshot(ServerPlayer viewer,boolean authorize,String message){
        var services=SocietyServices.state(viewer.server);
        if(services==null)return PhoneCredentials.unavailable("Native identity and service records unavailable.");
        var evidence=new ArrayList<PhoneCredentials.Evidence>();
        var license=resolve(viewer,services,PhoneCredentials.Kind.HUNTER_LICENSE,"license");
        if(license!=null)evidence.add(license);
        var country=CountryServer.data(viewer.server);
        if(country.healthy()){
            var citizen=country.state().citizen(viewer.getUUID());
            if(citizen!=null){
                var passport=resolve(viewer,services,PhoneCredentials.Kind.PASSPORT,"country/"+citizen.nationality());
                if(passport!=null)evidence.add(passport);
            }
        }
        evidence.add(resolve(viewer,services,PhoneCredentials.Kind.BANK_CARD,"wallet"));
        var city=readyCity(viewer,services);
        if(city!=null)for(var p:city.properties()){
            var e=property(viewer,p);if(e!=null)evidence.add(e);
        }
        if(ModernWorldServer.enabled(viewer.server.overworld()))for(var vehicle:services.transport().vehicles()){
            var e=vehicle(viewer,vehicle);if(e!=null)evidence.add(e);
        }
        evidence.sort(Comparator.comparing((PhoneCredentials.Evidence e)->e.row().kind())
                .thenComparing(e->e.row().title()).thenComparing(PhoneCredentials.Evidence::target));
        var visible=List.copyOf(evidence.subList(0,Math.min(evidence.size(),PhoneCredentials.MAX_ROWS)));
        UUID token=null;
        if(authorize&&visible.stream().anyMatch(e->e.row().issueable())){
            token=UUID.randomUUID();
            LEASES.put(viewer,new PhoneCredentials.Lease(viewer.getUUID(),token,viewer.server.overworld().getGameTime(),visible));
        }
        return new PhoneCredentials.View(true,evidence.size(),visible.stream().map(PhoneCredentials.Evidence::row).toList(),
                token,PhoneInbox.clean(message,PhoneCredentials.MAX_DETAIL));
    }
    private static CityLifeState readyCity(ServerPlayer viewer,SocietyServicesState services){
        var level=viewer.server.overworld();
        var plan=InfrastructureServer.planFor(level).orElse(null);
        var city=services.cityLife();
        return ModernWorldServer.enabled(level)&&plan!=null&&plan.fingerprint().equals(city.infrastructureFingerprint())?city:null;
    }
    private static String text(String value,int max){return PhoneInbox.clean(value,max);}
    private static PhoneCredentials.Evidence row(PhoneCredentials.Kind kind,String target,String title,String detail,boolean issueable){
        return new PhoneCredentials.Evidence(target,new PhoneCredentials.Row(kind,text(title,PhoneCredentials.MAX_LABEL),
                text(detail,PhoneCredentials.MAX_DETAIL),issueable));
    }
    private static PhoneCredentials.Evidence resolve(ServerPlayer viewer,SocietyServicesState services,PhoneCredentials.Kind kind,String target){
        var id=viewer.getUUID();
        return switch(kind){
            case HUNTER_LICENSE -> {
                var r=services.civic().registration(id);
                if(!"license".equals(target)||r==null||!r.player()||r.status().name().equals("UNREGISTERED"))yield null;
                yield row(kind,target,"Hunter license","Registered rank "+r.rank()+" · "+r.status()+" · issuing country #"+r.country(),
                        r.status().name().equals("ACTIVE"));
            }
            case PASSPORT -> {
                var saved=CountryServer.data(viewer.server);
                if(!saved.healthy())yield null;
                var state=saved.state();var c=state.citizen(id);
                if(c==null||!c.player()||!c.active()||!target.equals("country/"+c.nationality())
                        ||c.nationality()>=state.countries().size()||c.residence()>=state.countries().size())yield null;
                yield row(kind,target,"Passport · "+state.country(c.nationality()).name(),
                        "Nationality: "+state.country(c.nationality()).name()+" · Residence: "+state.country(c.residence()).name()
                                +" · Border and transport rules still apply.",true);
            }
            case BANK_CARD -> "wallet".equals(target)?row(kind,target,"Native bank card",
                    WorldCurrencyLabels.forCurrency("Linked to your existing gold wallet. No stored balance or payment authority on the card.",WorldCredits.displaysCredits(viewer)),true):null;
            case PROPERTY_KEYCARD -> {
                var city=readyCity(viewer,services);var p=city==null?null:city.property(target);
                yield p==null?null:property(viewer,p);
            }
            case VEHICLE_KEY -> {
                if(!ModernWorldServer.enabled(viewer.server.overworld()))yield null;
                UUID vehicleId;
                try{vehicleId=UUID.fromString(target);}catch(IllegalArgumentException bad){yield null;}
                var v=services.transport().vehicle(vehicleId);
                yield v==null?null:vehicle(viewer,v);
            }
        };
    }
    private static PhoneCredentials.Evidence property(ServerPlayer viewer,CityLifeState.Property p){
        var level=viewer.server.overworld();
        if(!InfrastructureServer.isReady(level,p.id()))return null;
        var id=viewer.getUUID();long day=CityLifeService.cycle(viewer.server);
        boolean own=p.mayManage(id),rented=id.equals(p.renter())&&day<p.rentalUntil(),guest=p.guests().contains(id);
        if(!PhoneCredentials.explicitPropertyAccess(id,p.owner().id(),p.owner().kind()==CityLifeState.OwnerKind.PLAYER,
                p.renter(),p.rentalUntil(),day,guest))return null;
        return row(PhoneCredentials.Kind.PROPERTY_KEYCARD,p.id(),p.address(),
                (own?"Owner":rented?"Rental access until society day "+p.rentalUntil():"Named guest")
                        +" · Native deed version "+p.version()+". "+(CityLifeService.carriesCurrentKeycard(viewer,p)?"Current keycard carried.":"Request current native keycard."),
                !CityLifeService.carriesCurrentKeycard(viewer,p));
    }
    private static PhoneCredentials.Evidence vehicle(ServerPlayer viewer,TransportState.Vehicle v){
        var id=viewer.getUUID();long day=CityLifeService.cycle(viewer.server);
        boolean personal=v.owner().kind()==TransportState.ActorKind.PLAYER;
        if(!PhoneCredentials.explicitVehicleAccess(id,v.owner().id(),personal,v.renter(),v.rentalUntil(),day,v.keys().contains(id)))return null;
        boolean own=personal&&id.equals(v.owner().id()),rented=id.equals(v.renter())&&day<=v.rentalUntil();
        String role=own?"Owner":rented?"Rental through society day "+v.rentalUntil():"Named driver";
        return row(PhoneCredentials.Kind.VEHICLE_KEY,v.id().toString(),v.model(),
                role+" · "+v.status()+" · "+(v.locked()?"Locked":"Unlocked")+
                        " · Native vehicle permission is checked independently.",
                v.status()!=TransportState.VehicleStatus.WRECKED&&v.status()!=TransportState.VehicleStatus.IMPOUNDED);
    }
    public static PhoneNetwork.CredentialReply issue(ServerPlayer viewer,PhoneNetwork.CredentialRequest request){
        CountryServer.requireThread(viewer.getServer());
        var lease=LEASES.get(viewer);
        if(lease==null||!lease.token().equals(request.token()))
            return new PhoneNetwork.CredentialReply(request.token(),PhoneCredentials.unavailable("Credential quote expired or already used. Reopen the phone."));
        invalidate(viewer);
        if(!viewer.isAlive()||viewer.isSpectator()||viewer.isRemoved()
                ||!(SmartphoneItem.ownedBy(viewer.getMainHandItem(),viewer)||SmartphoneItem.ownedBy(viewer.getOffhandItem(),viewer)))
            return new PhoneNetwork.CredentialReply(request.token(),PhoneCredentials.unavailable("Hold your own phone and return to active play."));
        var services=SocietyServices.state(viewer.server);
        if(services==null)return new PhoneNetwork.CredentialReply(request.token(),PhoneCredentials.unavailable("Native credential records unavailable."));
        var expected=request.index()>=0&&request.index()<lease.evidence().size()?lease.evidence().get(request.index()):null;
        var current=expected==null?null:resolve(viewer,services,expected.row().kind(),expected.target());
        String message;
        if(!lease.permits(viewer.getUUID(),request.token(),viewer.server.overworld().getGameTime(),request.index(),current))
            message="Credential changed or quote expired. Reopen the phone.";
        else{
            var kind=current.row().kind();
            if(kind==PhoneCredentials.Kind.PROPERTY_KEYCARD){
                var city=readyCity(viewer,services);var p=city==null?null:city.property(current.target());
                message=p==null?"Property no longer available.":CityLifeService.replaceKeycard(viewer,p.id(),p.version()).message();
                return new PhoneNetwork.CredentialReply(request.token(),snapshot(viewer,false,message));
            }
            var credential=PhoneItems.credential(kind);
            var inventory=viewer.getInventory();boolean already=false;
            for(int i=0;i<inventory.getContainerSize();i++){
                var stack=inventory.getItem(i);
                if(!stack.is(credential))continue;
                if(kind==PhoneCredentials.Kind.HUNTER_LICENSE
                        &&viewer.getUUID().equals(com.huntersandgates.immersion.HunterLicenseCard.holder(stack))){already=true;break;}
                var tag=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
                if(tag.getInt("credential_schema")==1&&tag.hasUUID("holder")&&viewer.getUUID().equals(tag.getUUID("holder"))
                        &&current.target().equals(tag.getString("credential_target"))){already=true;break;}
            }
            if(already)message="You already carry this credential.";
            else{
                var card=new ItemStack(credential);
                var tag=new CompoundTag();tag.putInt("credential_schema",1);tag.putUUID("holder",viewer.getUUID());
                tag.putString("credential_target",current.target());card.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));
                message=inventory.add(card)?"Issued "+kind.label()+". Right-click it to check current validity.":"No inventory space; no credential issued.";
            }
        }
        return new PhoneNetwork.CredentialReply(request.token(),snapshot(viewer,false,message));
    }
    /** Current physical passport must belong to this active native citizen and current nationality. */
    public static boolean carriesPassport(ServerPlayer viewer){
        CountryServer.requireThread(viewer.server);
        var saved=CountryServer.data(viewer.server);
        if(!saved.healthy())return false;
        var c=saved.state().citizen(viewer.getUUID());
        if(c==null||c.nationality()>=saved.state().countries().size())return false;
        for(int i=0;i<viewer.getInventory().getContainerSize();i++){
            var stack=viewer.getInventory().getItem(i);
            if(!stack.is(PhoneItems.PASSPORT.get()))continue;
            var tag=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
            if(tag.getInt("credential_schema")==1&&tag.hasUUID("holder")
                    &&PhoneCredentials.passportMatches(viewer.getUUID(),tag.getUUID("holder"),c.active(),c.player(),c.nationality(),tag.getString("credential_target")))return true;
        }
        return false;
    }
    /** A card is only a linked identity check; actual native wallet and merchant rules still authorize each debit. */
    static boolean carriesBankCard(ServerPlayer viewer){
        for(int i=0;i<viewer.getInventory().getContainerSize();i++){
            var stack=viewer.getInventory().getItem(i);
            if(!stack.is(PhoneItems.BANK_CARD.get()))continue;
            var tag=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
            if(tag.getInt("credential_schema")==1&&tag.hasUUID("holder")&&viewer.getUUID().equals(tag.getUUID("holder"))
                    &&"wallet".equals(tag.getString("credential_target")))return true;
        }
        return false;
    }
    /** A key's metadata is just a selector. Resolve the actual current native authorization again. */
    static UUID verifiedVehicleKey(ServerPlayer viewer,ItemStack stack){
        CountryServer.requireThread(viewer.server);
        if(!stack.is(PhoneItems.VEHICLE_KEY.get()))return null;
        var tag=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        if(tag.getInt("credential_schema")!=1||!tag.hasUUID("holder")
                ||!viewer.getUUID().equals(tag.getUUID("holder")))return null;
        String target=tag.getString("credential_target");
        if(target.length()!=36)return null;
        UUID id;
        try{id=UUID.fromString(target);}catch(IllegalArgumentException invalid){return null;}
        if(!id.toString().equals(target))return null;
        var services=SocietyServices.state(viewer.server);
        var current=services==null?null:resolve(viewer,services,PhoneCredentials.Kind.VEHICLE_KEY,target);
        return current!=null&&current.row().issueable()?id:null;
    }
    public static String inspect(ServerPlayer viewer,PhoneCredentials.Kind kind,ItemStack stack){
        CountryServer.requireThread(viewer.getServer());
        if(kind==PhoneCredentials.Kind.HUNTER_LICENSE){
            if(!viewer.getUUID().equals(com.huntersandgates.immersion.HunterLicenseCard.holder(stack)))
                return "Invalid, unissued or foreign credential.";
            var nativeState=SocietyServices.state(viewer.server);
            var license=nativeState==null?null:resolve(viewer,nativeState,kind,"license");
            return license!=null&&license.row().issueable()?"Verified: "+license.row().title()+" · "+license.row().detail()
                    :"Credential is no longer current or authorized.";
        }
        var tag=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        if(tag.getInt("credential_schema")!=1||!tag.hasUUID("holder")||!PhoneCredentials.holderMatches(viewer.getUUID(),tag.getUUID("holder")))
            return "Invalid, unissued or foreign credential.";
        String target=tag.getString("credential_target");
        if(target.isBlank()||target.length()>PhoneCredentials.MAX_DETAIL)return "Invalid credential target.";
        var services=SocietyServices.state(viewer.server);
        if(services==null)return "Native credential records unavailable.";
        var current=resolve(viewer,services,kind,target);
        return current!=null&&current.row().issueable()?"Verified: "+current.row().title()+" · "+current.row().detail()
                :"Credential is no longer current or authorized.";
    }
}
