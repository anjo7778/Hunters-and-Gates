package com.huntersandgates.client;

import com.huntersandgates.currency.client.CurrencyClientLabels;

import com.huntersandgates.phone.PhoneNetwork;
import com.huntersandgates.client.settings.CivicTypography;
import com.huntersandgates.client.settings.PhoneCivicTheme;
import com.huntersandgates.phone.PhoneBank;
import com.huntersandgates.phone.PhoneMarket;
import com.huntersandgates.phone.PhoneEstate;
import com.huntersandgates.phone.PhoneCredentials;
import com.huntersandgates.phone.PhoneSafety;
import com.huntersandgates.phone.PhoneTravel;
import com.huntersandgates.phone.PhoneFinance;
import com.huntersandgates.phone.PhoneChat;
import com.huntersandgates.phone.PhonePreferences;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Phone-specific navigation, including independently scrollable public and private record views. */
public final class PhoneScreen extends Screen {
    private enum Tab { NEWS, INBOX, CONTACTS, RANKINGS, ALERTS, BANK, MARKET, MAP, ESTATE, IDENTITY, SAFETY, TRAVEL }
    private record Line(FormattedCharSequence value, int color) {}
    private final PhoneNetwork.Open view;
    private PhoneBank.View bank;
    private PhoneFinance.View finance;
    private PhoneChat.View chat;
    private PhonePreferences.View preferences;
    private PhoneMarket.View market;
    private PhoneMarket.Category marketCategory=PhoneMarket.Category.ALL;
    private String marketQuery="";
    private List<Integer> marketMatches=List.of();
    private PhoneEstate.View estate;
    private PhoneCredentials.View credentials;
    private PhoneSafety.View safety;
    private PhoneTravel.View travel;
    private boolean travelPending;
    private boolean safetyPending;
    private boolean credentialPending;
    private boolean estatePending;
    private boolean marketPending;
    private boolean collecting;
    private Tab tab = Tab.INBOX;
    private int page, scroll;
    private Button previous, next, up, down, collect, marketAction, marketBrowse, mapOpen, roadGps, buyProperty, rentProperty, issueCredential, safetyAction, travelAction, payments, messages, settings, historyOpen, hunterContacts;
    private int left, top, frameWidth, frameHeight;
    private PhoneCivicLayout layout;
    private final Button[] navigation=new Button[PhoneCivicLayout.TABS];
    private List<Line> lines = List.of();
    PhoneScreen(PhoneNetwork.Open view) { super(Component.literal("Smartphone")); this.view = view; this.bank = view.bank(); this.market = view.market(); this.estate=view.estate(); this.credentials=view.credentials(); this.safety=view.safety(); this.travel=view.travel(); this.finance=view.finance(); this.chat=view.chat(); this.preferences=view.preferences(); if(view.safety().available()&&!view.inbox().available()&&!view.feed().available()&&!view.map().available())tab=Tab.SAFETY; }
    public String activePage(){return tab.name();}
    @Override protected void init() {
        up=null;down=null;
        font=CivicTypography.body();
        layout=new PhoneCivicLayout(width,height,font.lineHeight);
        frameWidth=layout.width;frameHeight=layout.height;left=layout.left;top=layout.top;
        java.util.Arrays.fill(navigation,null);
        if(!layout.ready){
            if(frameWidth>=40&&frameHeight>=32)control("Close",ignored->onClose(),8,frameHeight-25,frameWidth-16,18,false);
            return;
        }
        for(var value:Tab.values()){
            if (value == Tab.TRAVEL && com.huntersandgates.release.Alpha1Profile.reducedRuntime()) continue;
            int index=value.ordinal();
            navigation[index]=control(switch(value){
                case NEWS->"News";case INBOX->"Inbox";case CONTACTS->"People";case RANKINGS->"Ranks";
                case ALERTS->"Alerts";case BANK->"Bank";case MARKET->"Market";case MAP->"Map";
                case ESTATE->"Homes";case IDENTITY->"ID";case SAFETY->"Safety";case TRAVEL->"Travel";
            },ignored->{tab=value;page=0;scroll=0;update();},layout.navX(index),layout.navY(index),
                    layout.navWidth(),PhoneCivicLayout.BUTTON_HEIGHT,true);
        }
        previous=control("Previous",ignored->{page--;scroll=0;update();},layout.footerX(0),layout.footerY(),layout.footerWidth(),18,false);
        next=control("Next",ignored->{page++;scroll=0;update();},layout.footerX(1),layout.footerY(),layout.footerWidth(),18,false);
        control("Close",ignored->onClose(),layout.footerX(2),layout.footerY(),layout.footerWidth(),18,false);
        up=addRenderableWidget(PhoneCivicTheme.scrollButton(true,ignored->move(-1),left+layout.scrollX,top+layout.bodyTop+3));
        down=addRenderableWidget(PhoneCivicTheme.scrollButton(false,ignored->move(1),left+layout.scrollX,top+layout.bodyTop+21));
        up.setTooltip(net.minecraft.client.gui.components.Tooltip.create(up.getMessage()));
        down.setTooltip(net.minecraft.client.gui.components.Tooltip.create(down.getMessage()));
        collect=control("Collect proceeds",ignored->collect(),layout.pairedActionX(0),layout.actionY(),layout.pairedActionWidth(),18,false);
        payments=control("Payments",ignored->{
            if(!busy()){
                var current=finance;
                if(bank.available()&&current.available()&&bank.wallet()!=current.wallet())current=current.expired();
                minecraft.setScreen(new PhoneFinanceScreen(this,current));
            }
        },layout.pairedActionX(1),layout.actionY(),layout.pairedActionWidth(),18,false);
        messages=control("Messages",ignored->{
            if(!busy())minecraft.setScreen(new PhoneChatScreen(this,chat));
        },layout.actionX(),layout.actionY(),layout.actionWidth(),18,false);
        hunterContacts=control("Hunter contacts",ignored->{
            if(!busy()&&tab==Tab.CONTACTS)com.huntersandgates.client.integration.HunterLifePhoneLink.open();
        },layout.pairedActionX(1),layout.actionY(),layout.pairedActionWidth(),18,false);
        settings=control("Preferences",ignored->{
            if(!busy())minecraft.setScreen(new PhonePreferencesScreen(this,preferences));
        },layout.actionX(),layout.actionY(),layout.actionWidth(),18,false);
        marketBrowse=control("Search / filter",ignored->{
            if(!busy()&&tab==Tab.MARKET)
                minecraft.setScreen(new PhoneMarketBrowseScreen(this,marketCategory,marketQuery));
        },layout.pairedActionX(0),layout.actionY(),layout.pairedActionWidth(),18,false);
        marketAction=control("Auction action",ignored->actMarket(),layout.pairedActionX(1),layout.actionY(),layout.pairedActionWidth(),18,false);
        mapOpen=control("Open map",ignored->{
            if(!busy()&&!view.map().sites().isEmpty())
                minecraft.setScreen(new PhoneMapScreen(this,view.map(),page));
        },layout.pairedActionX(0),layout.actionY(),layout.pairedActionWidth(),18,false);
        roadGps=control("Local GPS",ignored->{
            int route=travel.directionsIndex();
            if(tab!=Tab.MAP || busy() || route<0 || com.huntersandgates.release.Alpha1Profile.reducedRuntime())return;
            tab=Tab.TRAVEL;
            page=route;
            scroll=0;
            update();
        },layout.pairedActionX(1),layout.actionY(),layout.pairedActionWidth(),18,false);
        buyProperty=control("Buy",ignored->{
            if(count()>0)actEstate(estate.rows().get(page).owned()?PhoneEstate.Action.SELL:PhoneEstate.Action.BUY);
        },layout.pairedActionX(0),layout.actionY(),layout.pairedActionWidth(),18,false);
        rentProperty=control("Rent",ignored->actEstate(PhoneEstate.Action.RENT_CUSTOM),
                layout.pairedActionX(1),layout.actionY(),layout.pairedActionWidth(),18,false);
        issueCredential=control("Issue copy",ignored->issueCredential(),layout.actionX(),layout.actionY(),layout.actionWidth(),18,false);
        safetyAction=control("Safety action",ignored->actSafety(),layout.actionX(),layout.actionY(),layout.actionWidth(),18,false);
        travelAction=control("Travel action",ignored->actTravel(),layout.actionX(),layout.actionY(),layout.actionWidth(),18,false);
        historyOpen=control("World History",ignored->{
            if(tab==Tab.NEWS&&!busy())HistoryArchiveClient.openFrom(this);
        },layout.actionX(),layout.actionY(),layout.actionWidth(),18,false);
        update();
    }
    private Button control(String label,Button.OnPress press,int x,int y,int w,int h,boolean tabControl){
        var button=addRenderableWidget(PhoneCivicTheme.button(label,press,left+x,top+y,w,h,tabControl));
        button.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(label)));
        return button;
    }
    private void actTravel(){
        if(travelPending||safetyPending||credentialPending||estatePending||marketPending||collecting||travel.token()==null
                ||tab!=Tab.TRAVEL||count()==0)return;
        var action=travel.rows().get(page).action();
        if(action==PhoneTravel.Action.NONE)return;
        if(action.requiresConfirmation()){
            var row=travel.rows().get(page);
            minecraft.setScreen(new PhoneTransactionScreen(this,action.scheduledBooking()?"Confirm travel fare":action==PhoneTravel.Action.BOOK_CHARTER?"Confirm private aircraft charter":action.guestAction()?"Confirm charter guest":action.aircraftAction()?"Confirm aircraft transaction":"Confirm vehicle transaction",
                    List.of(),v->row.title()+" · "+(action.scheduledBooking()
                            ?row.fare()+CurrencyClientLabels.text(" Credits · Departure ")+row.departure()+" · estimated arrival "+row.arrival()+" game seconds. ":"")
                            +row.detail(),v->sendTravel(action)));
        }else sendTravel(action);
    }
    private void sendTravel(PhoneTravel.Action action){
        if(busy()||travel.token()==null||tab!=Tab.TRAVEL||count()==0||travel.rows().get(page).action()!=action)return;
        travelPending=true;update();
        PacketDistributor.sendToServer(new PhoneNetwork.TravelRequest(travel.token(),page,action));
    }
    void receiveTravel(PhoneNetwork.TravelReply reply){
        if(!travelPending||travel.token()==null||!travel.token().equals(reply.token()))return;
        travelPending=false;travel=reply.travel();bank=reply.bank();scroll=0;update();
    }
    private void actSafety(){
        if(travelPending||safetyPending||credentialPending||estatePending||marketPending||collecting||safety.token()==null
                ||tab!=Tab.SAFETY||count()==0)return;
        var action=safety.rows().get(page).action();
        if(action==PhoneSafety.Action.NONE)return;
        if(action==PhoneSafety.Action.RECOVER||action==PhoneSafety.Action.REQUEST_MEDIC||action==PhoneSafety.Action.REQUEST_HUNTER
                ||action==PhoneSafety.Action.REQUEST_AMBULANCE||action==PhoneSafety.Action.DISPATCH_AMBULANCE
                ||action==PhoneSafety.Action.TREAT_ON_SCENE||action==PhoneSafety.Action.ASSIST_BOARDING||action.propertyGuest()){
            var row=safety.rows().get(page);
            minecraft.setScreen(new PhoneTransactionScreen(this,action.propertyGuest()?"Confirm property guest permission":action==PhoneSafety.Action.RECOVER?"Confirm roadside recovery":action==PhoneSafety.Action.REQUEST_HUNTER?"Confirm Hunter SOS":action==PhoneSafety.Action.ASSIST_BOARDING?"Confirm assisted boarding":action==PhoneSafety.Action.TREAT_ON_SCENE?"Confirm on-scene medical care":action==PhoneSafety.Action.DISPATCH_AMBULANCE?"Confirm ambulance dispatch":action==PhoneSafety.Action.REQUEST_AMBULANCE?"Confirm ambulance fare":"Confirm local medical request",List.of(),
                    v->row.title()+" · "+row.detail(),v->sendSafety(action)));
        }else sendSafety(action);
    }
    private void sendSafety(PhoneSafety.Action action){
        if(busy()||safety.token()==null||tab!=Tab.SAFETY||count()==0||safety.rows().get(page).action()!=action)return;
        safetyPending=true;update();
        PacketDistributor.sendToServer(new PhoneNetwork.SafetyRequest(safety.token(),page,action));
    }
    void receiveSafety(PhoneNetwork.SafetyReply reply){
        if(!safetyPending||safety.token()==null||!safety.token().equals(reply.token()))return;
        safetyPending=false;safety=reply.safety();if(reply.bank().available())bank=reply.bank();scroll=0;update();
    }
    private void issueCredential(){
        if(travelPending||safetyPending||credentialPending||estatePending||collecting||marketPending||credentials.token()==null||tab!=Tab.IDENTITY
                ||count()==0||!credentials.rows().get(page).issueable())return;
        credentialPending=true;update();
        PacketDistributor.sendToServer(new PhoneNetwork.CredentialRequest(credentials.token(),page));
    }
    void receiveCredential(PhoneNetwork.CredentialReply reply){
        if(!credentialPending||credentials.token()==null||!credentials.token().equals(reply.token()))return;
        credentialPending=false;credentials=reply.credentials();scroll=0;update();
    }
    void financeUpdated(PhoneFinance.View next,PhoneBank.View updatedBank){finance=next;bank=updatedBank;}
    void chatUpdated(PhoneChat.View next){chat=next;}
    void preferencesUpdated(PhonePreferences.View next){preferences=next;}
    private boolean busy(){return travelPending||safetyPending||credentialPending||estatePending||marketPending||collecting;}
    private void actEstate(PhoneEstate.Action action){
        if(busy()||estate.token()==null||tab!=Tab.ESTATE||count()==0||!estate.rows().get(page).permits(action))return;
        var property=estate.rows().get(page);
        if(action==PhoneEstate.Action.RENT_CUSTOM){
            minecraft.setScreen(new PhoneTransactionScreen(this,"Rent "+property.kind(),List.of(
                    new PhoneTransactionScreen.Field("Society days (1–30)",1,PhoneEstate.MAX_RENT_DAYS,PhoneEstate.RENT_DAYS)),
                    v->"Total "+property.cost(action,(int)v[0])+CurrencyClientLabels.text(" Credits for ")+v[0]+" days.",
                    v->sendEstate(action,(int)v[0])));
        }else{
            String review=action==PhoneEstate.Action.SELL
                    ?"Receive "+property.resale()+CurrencyClientLabels.text(" Credits. The deed and ALL remaining contents transfer to the public estate service.")
                    :"Pay "+property.purchase()+CurrencyClientLabels.text(" Credits for ")+property.address()+". Native ownership is rechecked.";
            minecraft.setScreen(new PhoneTransactionScreen(this,action==PhoneEstate.Action.SELL?"Confirm property resale":"Confirm property purchase",
                    List.of(),v->review,v->sendEstate(action,0)));
        }
    }
    private void sendEstate(PhoneEstate.Action action,int days){
        if(busy()||estate.token()==null||tab!=Tab.ESTATE||count()==0||!estate.rows().get(page).permits(action))return;
        estatePending=true;update();PacketDistributor.sendToServer(new PhoneNetwork.EstateRequest(estate.token(),page,action,days));
    }
    void receiveEstate(PhoneNetwork.EstateReply reply){
        if(!estatePending||estate.token()==null||!estate.token().equals(reply.token()))return;
        estatePending=false;estate=reply.estate();bank=reply.bank();
        market=new PhoneMarket.View(market.available(),market.total(),market.rows(),null,"Reopen the phone after the property transaction.");
        scroll=0;update();
    }
    private void actMarket() {
        if(busy()||market.token()==null||tab!=Tab.MARKET||count()==0)return;
        int originalIndex=marketMatches.get(page); UUID token=market.token();
        var row=market.rows().get(originalIndex);var action=row.action();
        if(action==PhoneMarket.Action.NONE)return;
        if(action==PhoneMarket.Action.BID_MINIMUM){
            minecraft.setScreen(new PhoneTransactionScreen(this,"Bid on "+row.title(),List.of(
                    new PhoneTransactionScreen.Field(CurrencyClientLabels.text("Bid Credits (min ")+row.nextBid()+")",row.nextBid(),PhoneMarket.MAX_PRICE,row.nextBid())),
                    v->"Escrow bid: "+v[0]+CurrencyClientLabels.text(" Credits. Native wallet debit: ")+PhoneMarket.bidDebit(row,v[0])+CurrencyClientLabels.text(" Credits."),
                    v->sendMarket(originalIndex,token,PhoneMarket.Action.BID_CUSTOM,v[0],0)));
        }else if(action==PhoneMarket.Action.BUY_SHOP){
            var shop=row.shop();
            minecraft.setScreen(new PhoneTransactionScreen(this,"Buy "+row.title(),List.of(
                    new PhoneTransactionScreen.Field("Quantity",1,shop.maximum(),1)),
                    v->shop.address()+" · "+v[0]+" item(s) for "+shop.cost(v[0])+CurrencyClientLabels.text(" Credits. Actual stock and bank card rechecked."),
                    v->sendMarket(originalIndex,token,action,v[0],0)));
        }else if(action==PhoneMarket.Action.OPEN_AUCTION||action==PhoneMarket.Action.OPEN_FIXED_PRICE){
            boolean fixed=action==PhoneMarket.Action.OPEN_FIXED_PRICE;
            minecraft.setScreen(new PhoneTransactionScreen(this,(fixed?"Fixed price · ":"Auction · ")+row.title()+" ×"+row.quantity(),List.of(
                    new PhoneTransactionScreen.Field(fixed?CurrencyClientLabels.text("Total asking price (Credits)"):CurrencyClientLabels.text("Reserve price (Credits)"),1,PhoneMarket.MAX_PRICE,100),
                    new PhoneTransactionScreen.Field("Society days (1–7)",1,7,2)),
                    v->"List the entire held stack "+(fixed?"at a fixed total of ":"with reserve ")+v[0]+CurrencyClientLabels.text(" Credits for ")+v[1]+" days. Original item moves to native escrow.",
                    v->sendMarket(originalIndex,token,action,v[0],(int)v[1])));
        }else if(action==PhoneMarket.Action.BUY_FIXED_PRICE||action==PhoneMarket.Action.CANCEL_FIXED_PRICE){
            boolean buy=action==PhoneMarket.Action.BUY_FIXED_PRICE;
            minecraft.setScreen(new PhoneTransactionScreen(this,buy?"Confirm fixed-price purchase":"Cancel fixed-price listing",List.of(),
                    v->row.title()+" ×"+row.quantity()+" · "+(buy?"Pay "+row.reserve()+CurrencyClientLabels.text(" Credits for the entire original stack. Claim it from Market."):"Return the original stack to your claimable warehouse; no fee."),
                    v->sendMarket(originalIndex,token,action,0,0)));
        }else sendMarket(originalIndex,token,action,0,0);
    }
    private void sendMarket(int originalIndex,UUID token,PhoneMarket.Action action,long amount,int days){
        if(busy()||token==null||!token.equals(market.token())||tab!=Tab.MARKET||count()==0
                ||marketMatches.get(page)!=originalIndex)return;
        marketPending=true;update();
        PacketDistributor.sendToServer(new PhoneNetwork.MarketRequest(token,originalIndex,action,amount,days));
    }
    void marketFilter(PhoneMarket.Category category,String query){
        if(busy()||tab!=Tab.MARKET)return;
        marketCategory=category;marketQuery=query;page=scroll=0;update();
    }
    void receiveMarket(PhoneNetwork.MarketReply reply) {
        if (!marketPending || market.token() == null || !market.token().equals(reply.token())) return;
        marketPending = false; market = reply.market(); bank = reply.bank(); scroll = 0; update();
    }
    private void collect() {
        if (travelPending || safetyPending || credentialPending || estatePending || collecting || marketPending || bank.token() == null || tab != Tab.BANK) return;
        collecting = true;
        update();
        PacketDistributor.sendToServer(new PhoneNetwork.Collect(bank.token()));
    }
    void receiveBank(PhoneNetwork.BankReply reply) {
        if (!collecting || bank.token() == null || !bank.token().equals(reply.token())) return;
        collecting = false; bank = reply.bank(); scroll = 0; update();
    }
    private int count() {
        return switch (tab) {
            case NEWS -> view.feed().reports().size();
            case INBOX -> view.inbox().messages().size();
            case CONTACTS -> view.inbox().contacts().size();
            case RANKINGS -> view.publicView().ranks().size();
            case ALERTS -> view.publicView().crises().size();
            case BANK -> bank.available() ? 1 : 0;
            case MARKET -> marketMatches.size();
            case MAP -> view.map().sites().size();
            case ESTATE -> estate.rows().size();
            case IDENTITY -> credentials.rows().size();
            case SAFETY -> safety.rows().size();
            case TRAVEL -> travel.rows().size();
        };
    }
    private int capacity(){return layout==null?0:layout.capacity;}
    private void move(int amount) {
        if(layout==null||!layout.ready)return;
        scroll = Math.max(0, Math.min(scroll + amount, Math.max(0, lines.size() - capacity())));
        up.active = scroll > 0; down.active = scroll + capacity() < lines.size();
    }
    private void update() {
        if(up==null)return;
        marketMatches=PhoneMarket.matchingRows(market,marketCategory,marketQuery);
        page = Math.max(0, Math.min(page, count() - 1));
        if(layout==null||!layout.ready)return;
        for(int i=0;i<navigation.length;i++)PhoneCivicTheme.selected(navigation[i],i==tab.ordinal());
        previous.active = page > 0; next.active = page + 1 < count();
        collect.visible = tab == Tab.BANK; collect.active = collect.visible && !collecting && !marketPending && !estatePending && !credentialPending && !safetyPending && !travelPending && bank.token() != null;
        payments.visible=tab==Tab.BANK;payments.active=payments.visible&&!busy();
        messages.visible=tab==Tab.CONTACTS||tab==Tab.INBOX;messages.active=messages.visible&&!busy();
        hunterContacts.visible=tab==Tab.CONTACTS&&com.huntersandgates.client.integration.HunterLifePhoneLink.available();
        hunterContacts.active=hunterContacts.visible&&!busy();
        messages.setX(left+(hunterContacts.visible?layout.pairedActionX(0):layout.actionX()));
        messages.setWidth(hunterContacts.visible?layout.pairedActionWidth():layout.actionWidth());
        settings.visible=tab==Tab.ALERTS&&preferences.available();settings.active=settings.visible&&!busy();
        historyOpen.visible = tab == Tab.NEWS;
        historyOpen.active = historyOpen.visible && !busy();
        mapOpen.visible = tab == Tab.MAP;
        roadGps.visible=mapOpen.visible && !com.huntersandgates.release.Alpha1Profile.reducedRuntime()
                && travel.directionsIndex()>=0;
        roadGps.active=roadGps.visible && !busy();
        mapOpen.setX(left+(roadGps.visible?layout.pairedActionX(0):layout.actionX()));
        mapOpen.setWidth(roadGps.visible?layout.pairedActionWidth():layout.actionWidth());
        mapOpen.active = mapOpen.visible && count() > 0 && !collecting && !marketPending && !estatePending && !credentialPending && !safetyPending && !travelPending;
        marketAction.visible = tab == Tab.MARKET;
        marketBrowse.visible=marketAction.visible;
        marketBrowse.active=marketBrowse.visible&&!busy()&&market.available();
        var offered = marketAction.visible && count() > 0 ? market.rows().get(marketMatches.get(page)).action() : PhoneMarket.Action.NONE;
        marketAction.setMessage(Component.literal(switch (offered) {
            case BID_MINIMUM,BID_CUSTOM -> "Place bid"; case OPEN_AUCTION -> "Create auction";
            case OPEN_FIXED_PRICE -> "List fixed price";case BUY_FIXED_PRICE -> "Review purchase";case CANCEL_FIXED_PRICE -> "Cancel listing";
            case CANCEL -> "Cancel auction"; case CLAIM -> "Claim item"; case BUY_SHOP -> "Review purchase"; case NONE -> "No action";
        }));
        marketAction.setTooltip(net.minecraft.client.gui.components.Tooltip.create(marketAction.getMessage()));
        marketAction.active = marketAction.visible && !marketPending && !collecting && !estatePending && !credentialPending && !safetyPending && !travelPending && market.token() != null && offered != PhoneMarket.Action.NONE;
        buyProperty.visible=rentProperty.visible=tab==Tab.ESTATE;
        var property=tab==Tab.ESTATE&&count()>0?estate.rows().get(page):null;
        boolean ready=property!=null&&estate.token()!=null&&!estatePending&&!collecting&&!marketPending&&!credentialPending&&!safetyPending&&!travelPending;
        buyProperty.active=ready&&(property.buy()||property.resale()>0);rentProperty.active=ready&&property.rent();
        buyProperty.setMessage(Component.literal(property!=null&&property.resale()>0?"Sell "+property.resale()+"g":property!=null&&property.buy()?"Buy "+property.purchase()+"g":"Buy"));
        rentProperty.setMessage(Component.literal(property!=null&&property.rent()?"Rent "+property.nightly()+"g/day":"Rent"));
        issueCredential.visible=tab==Tab.IDENTITY;
        issueCredential.active=issueCredential.visible&&count()>0&&credentials.rows().get(page).issueable()
                &&credentials.token()!=null&&!credentialPending&&!estatePending&&!collecting&&!marketPending&&!safetyPending&&!travelPending;
        safetyAction.visible=tab==Tab.SAFETY;
        var safetyOffer=safetyAction.visible&&count()>0?safety.rows().get(page).action():PhoneSafety.Action.NONE;
        safetyAction.setMessage(Component.literal(switch(safetyOffer){
            case REPORT_FIRE->"Report fire";case LOCK->"Lock vehicle";case UNLOCK->"Unlock vehicle";case RECOVER->"Review recovery";case OPEN_TERMINAL->"Open terminal";case REQUEST_MEDIC->"Request medic";case CANCEL_MEDIC,CANCEL_HUNTER->"Cancel SOS";case REQUEST_HUNTER->"Hunter SOS";case REQUEST_AMBULANCE->"Review ambulance";case DISPATCH_AMBULANCE->"Dispatch ambulance";case TREAT_ON_SCENE->"Review treatment";case ASSIST_BOARDING->"Use stretcher";case GRANT_PROPERTY_GUEST->"Grant access";case REVOKE_PROPERTY_GUEST->"Revoke access";case NONE->"No action";
        }));
        safetyAction.active=safetyAction.visible&&safetyOffer!=PhoneSafety.Action.NONE&&safety.token()!=null
                &&!safetyPending&&!travelPending&&!credentialPending&&!estatePending&&!marketPending&&!collecting;
        travelAction.visible=tab==Tab.TRAVEL;
        var travelOffer=travelAction.visible&&count()>0?travel.rows().get(page).action():PhoneTravel.Action.NONE;
        travelAction.setMessage(Component.literal(switch(travelOffer){
            case BOOK->"Book ticket";case BOOK_TRANSFER->"Review transfer";case BOOK_CHARTER->"Review charter";
            case BOARD->"Board";case CANCEL->"Cancel ticket";
            case NAVIGATE->"Start GPS";case STOP_NAVIGATION->"Stop GPS";case NONE->"No action";
            case BUY_VEHICLE,BUY_USED_VEHICLE->"Review purchase";case SELL_VEHICLE->"Review sale";
            case RENT_VEHICLE->"Review rental";case COLLECT_VEHICLE->"Collect vehicle";case STORE_VEHICLE->"Store vehicle";
            case RETURN_RENTAL->"Return rental";case REPAIR_VEHICLE->"Review repair";
            case BUY_AIRCRAFT->"Review aircraft";case COLLECT_AIRCRAFT->"Collect aircraft";
            case STORE_AIRCRAFT->"Store aircraft";case REPAIR_AIRCRAFT->"Review repair";
            case INVITE_CHARTER_GUEST->"Invite guest";case REVOKE_CHARTER_GUEST->"Revoke guest";
        }));
        travelAction.active=travelAction.visible&&travelOffer!=PhoneTravel.Action.NONE&&travel.token()!=null
                &&!travelPending&&!safetyPending&&!credentialPending&&!estatePending&&!marketPending&&!collecting;
        for(var action:new Button[]{marketAction,buyProperty,rentProperty,safetyAction,travelAction})
            action.setTooltip(net.minecraft.client.gui.components.Tooltip.create(action.getMessage()));
        var content = new ArrayList<Line>();
        add(content, switch (tab) {
            case NEWS -> "PUBLIC NEWS"; case INBOX -> "MESSAGE INBOX"; case CONTACTS -> "KNOWN CONTACTS";
            case RANKINGS -> "PUBLIC ACHIEVEMENTS"; case ALERTS -> "REPORTED GATE CRISES"; case BANK -> "NATIVE WALLET"; case MARKET -> "MARKET & LOCAL SHOPS"; case MAP -> "REGIONAL DIRECTORY"; case ESTATE -> "PROPERTY LISTINGS"; case IDENTITY -> "IDENTITY & ACCESS"; case SAFETY -> "EMERGENCY & VEHICLE SECURITY"; case TRAVEL -> "NATIVE TRAVEL";
        }, 0xff77d9e9);
        boolean available = switch (tab) {
            case NEWS -> view.feed().available();
            case INBOX, CONTACTS -> view.inbox().available();
            case RANKINGS -> view.publicView().ranksAvailable();
            case ALERTS -> view.publicView().crisesAvailable();
            case BANK -> bank.available();
            case MARKET -> market.available();
            case MAP -> view.map().available();
            case ESTATE -> estate.available();
            case IDENTITY -> credentials.available();
            case SAFETY -> safety.available();
            case TRAVEL -> travel.available();
        };
        if (!available) add(content, tab == Tab.BANK ? bank.message() : tab == Tab.MARKET ? market.message() : tab == Tab.ESTATE ? estate.message() : tab == Tab.IDENTITY ? credentials.message() : tab == Tab.SAFETY ? safety.message() : tab == Tab.TRAVEL ? travel.message() : "Records unavailable. No hidden world information is inferred.", 0xffafbed0);
        else if (count() == 0) add(content, switch (tab) {
            case NEWS -> "No public reports recorded yet.";
            case INBOX -> "Recorded services, Association notices and guild updates will appear here.";
            case CONTACTS -> "Meet a registered Hunter or use their services to establish a contact.";
            case RANKINGS -> "No recorded public achievements yet.";
            case ALERTS -> "No known crisis reports. This does not mean the world is safe.";
            case BANK -> "No available wallet records.";
            case MARKET -> market.message() + " No matching listings in this preview. Change search/filter to browse again.";
            case MAP -> "No saved regional sites.";
            case ESTATE -> estate.message()+" No ready available or owned properties.";
            case IDENTITY -> credentials.message();
            case SAFETY -> safety.message()+" No matching ready services or authorized vehicles.";
            case TRAVEL -> travel.message()+" No ready departures, vehicle offers or personal tickets here.";
        }, 0xffafbed0);
        else switch (tab) {
            case NEWS -> {
                var r = view.feed().reports().get(page);
                add(content, r.title(), 0xffe5f1ff);
                add(content, "Country #" + r.country() + " · society day " + r.cycle(), 0xffa8bdd5);
                add(content, r.verified() ? "VERIFIED REPORT" : "UNVERIFIED REPORT", r.verified() ? 0xff91dbb8 : 0xffffca85);
                add(content, r.detail(), 0xffd2deed);
            }
            case INBOX -> {
                var m = view.inbox().messages().get(page);
                add(content, m.sender(), 0xffe5f1ff);
                add(content, m.status() + " · society day " + m.cycle(), 0xff91dbb8);
                add(content, m.title(), 0xffd2deed);
            }
            case CONTACTS -> {
                var c = view.inbox().contacts().get(page);
                add(content, c.name(), 0xffe5f1ff);
                add(content, "Known from: " + c.service(), 0xffa8bdd5);
            }
            case RANKINGS -> {
                var r = view.publicView().ranks().get(page);
                add(content, r.scope() + " · " + r.category(), 0xffa8bdd5);
                add(content, "#" + r.place() + "  " + r.name(), 0xffe5f1ff);
                add(content, "Recorded score: " + r.score() + " · " + r.title(), 0xff91dbb8);
                add(content, r.evidence(), 0xffd2deed);
            }
            case ALERTS -> {
                var c = view.publicView().crises().get(page);
                add(content, c.name(), 0xffe5f1ff);
                add(content, c.phase() + " · " + c.region(), 0xffffca85);
                add(content, "World day " + c.day() + " · known report", 0xffa8bdd5);
                add(content, c.advisory(), 0xffd2deed);
            }
            case BANK -> {
                add(content, "Available: " + bank.wallet() + CurrencyClientLabels.text(" Credits"), 0xff91dbb8);
                if(finance.available())add(content,finance.savingsAvailable()?"Reserved savings: "+finance.savings()+CurrencyClientLabels.text(" Credits"):"Savings record unavailable",0xffa8bdd5);
                add(content, "Pending proceeds: " + bank.pending() + CurrencyClientLabels.text(" Credits (") + bank.count() + ")", 0xffffca85);
                add(content, collecting ? "Collecting through native economy..." : bank.message(), 0xffafbed0);
                for (var payment : bank.payments()) add(content, payment.amount() + CurrencyClientLabels.text(" Credits · ") + payment.reason(), 0xffd2deed);
                if (bank.count() > bank.payments().size())
                    add(content, "Showing " + bank.payments().size() + " of " + bank.count() + " payable records.", 0xffafbed0);
            }
            case MARKET -> {
                var r = market.rows().get(marketMatches.get(page));
                add(content,marketCategory.label()+" · "+(page+1)+" / "+count()+" matches",0xffa8bdd5);
                if(!marketQuery.isBlank())add(content,"Search: "+marketQuery,0xffa8bdd5);
                add(content, r.title() + " ×" + r.quantity(), 0xffe5f1ff);
                add(content, r.item(), 0xffa8bdd5);
                add(content, r.status() + (r.owned() ? " · Your item" : r.leading() ? " · Leading bidder" : ""), 0xff77d9e9);
                if(r.details().isEmpty()&&r.maxDamage()>0)add(content,"Durability "+(r.maxDamage()-r.damage())+"/"+r.maxDamage(),0xffa8bdd5);
                for(String detail:r.details())add(content,detail,0xffa8bdd5);
                if(r.action()==PhoneMarket.Action.BUY_SHOP){
                    add(content,r.shop().address(),0xffa8bdd5);
                    add(content,r.shop().unitPrice()+CurrencyClientLabels.text(" Credits each · ")+r.quantity()+" in stock",0xffffca85);
                    add(content,"Purchase up to "+r.shop().maximum()+" with your native bank card. Collect here.",0xffd2deed);
                }else if(r.action()==PhoneMarket.Action.OPEN_AUCTION||r.action()==PhoneMarket.Action.OPEN_FIXED_PRICE){
                    add(content,r.action()==PhoneMarket.Action.OPEN_FIXED_PRICE
                            ?"Main-hand item. Set total asking price and 1–7 society day duration."
                            :"Main-hand item. Set reserve price and 1–7 society day duration.",0xffffca85);
                }else if(r.status().startsWith("FIXED_PRICE")){
                    add(content,"Fixed total price "+r.reserve()+CurrencyClientLabels.text(" Credits · entire stack"),0xffffca85);
                    add(content,"Ends society day "+r.endsCycle()+" · original item in native escrow.",0xffa8bdd5);
                }else if(r.action()==PhoneMarket.Action.CLAIM){
                    add(content,"Claim your exact original item from the warehouse.",0xffd2deed);
                }else{
                    add(content,"Reserve "+r.reserve()+" · funded bid "+r.bid()+CurrencyClientLabels.text(" Credits"),0xffd2deed);
                    if(r.nextBid()>0)add(content,"Minimum bid "+r.nextBid()+" · debit "+r.debit()+CurrencyClientLabels.text(" Credits"),0xffffca85);
                    add(content,"Ends society day "+r.endsCycle(),0xffa8bdd5);
                }
                add(content, marketPending ? "Requesting native settlement..." : market.message(), 0xffafbed0);
                add(content,"Filtered from "+market.rows().size()+" displayed of "+market.total()+" native records. Search covers only this preview.",0xffafbed0);
            }
            case MAP -> {
                var site = view.map().sites().get(page);
                add(content, site.name() + (site.capital() ? " · Capital" : ""), 0xffe5f1ff);
                add(content, site.countryName(), 0xff77d9e9);
                add(content, "Overworld X " + site.x() + " · Z " + site.z(), 0xffa8bdd5);
                add(content, "Saved city site; physical development is not confirmed.", 0xffd2deed);
                add(content, "Open map for a straight-line bearing to this city.", 0xffafbed0);
                if(roadGps.visible)add(content,"Local GPS shows routes from your current terminal. Review the destination in Travel.",0xffafbed0);
                else if(!com.huntersandgates.release.Alpha1Profile.reducedRuntime())
                    add(content,"Reopen near a terminal for road routes and available guild receptions.",0xffafbed0);
            }
            case ESTATE -> {
                var r=estate.rows().get(page);
                add(content,r.kind()+" · "+r.address(),0xffe5f1ff);
                add(content,r.region()+" · X "+r.x()+" / Z "+r.z(),0xffa8bdd5);
                if(r.rented()){
                    long left=estate.daysLeft(page);
                    add(content,"Prepaid until day "+r.until()+" · "+left+(left==1?" day left":" days left"),0xff91dbb8);
                    if(r.nightly()>0)add(content,"Current rate "+r.nightly()+CurrencyClientLabels.text(" Credits/day"),0xffffca85);
                    add(content,"As of society day "+estate.cycle()+" · reopen to refresh",0xffafbed0);
                }else add(content,r.owned()?"Your deed":"Ready and available",0xff91dbb8);
                if(r.buy())add(content,"Purchase: "+r.purchase()+CurrencyClientLabels.text(" Credits"),0xffffca85);
                if(r.rent())add(content,"Rent: "+r.nightly()+CurrencyClientLabels.text(" Credits/day · choose 1–30 days"),0xffffca85);
                if(r.resale()>0)add(content,"Resale: "+r.resale()+CurrencyClientLabels.text(" Credits · remaining contents transfer with the deed"),0xffffca85);
                add(content,estatePending?"Submitting native property transaction...":estate.message(),0xffafbed0);
                if(estate.total()>estate.rows().size())add(content,"Showing "+estate.rows().size()+" of "+estate.total()+" records.",0xffafbed0);
            }
            case IDENTITY -> {
                var r=credentials.rows().get(page);
                add(content,r.kind().label(),0xff77d9e9);add(content,r.title(),0xffe5f1ff);
                add(content,r.detail(),0xffd2deed);
                add(content,r.issueable()?"Physical copy available":"Record only / native issuance",0xff91dbb8);
                add(content,credentialPending?"Checking current native entitlement...":credentials.message(),0xffafbed0);
                if(credentials.total()>credentials.rows().size())add(content,"Showing "+credentials.rows().size()+" of "+credentials.total()+" records.",0xffafbed0);
            }
            case SAFETY -> {
                var r=safety.rows().get(page);
                add(content,r.kind().name().replace('_',' '),0xff77d9e9);add(content,r.title(),0xffe5f1ff);
                add(content,r.detail(),0xffd2deed);
                add(content,safetyPending?"Checking native safety record...":safety.message(),0xffafbed0);
            }
            case TRAVEL -> {
                var r=travel.rows().get(page);add(content,r.title(),0xffe5f1ff);add(content,r.detail(),0xffd2deed);
                if(r.action().scheduledBooking()){
                    add(content,"Fare "+r.fare()+CurrencyClientLabels.text(" Credits"),0xffffca85);
                    add(content,"Departs "+r.departure()+" · arrival "+r.arrival()+" game seconds",0xffa8bdd5);
                }
                add(content,travelPending?"Checking native travel service...":travel.message(),0xffafbed0);
            }
        }
        lines = List.copyOf(content); move(0);
    }
    private void add(List<Line> out, String text, int color) {
        for(var line:font.split(Component.literal(text),layout.textWidth))out.add(new Line(line,color));
    }
    @Override public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if(layout!=null&&layout.ready&&mouseX>=left+layout.bodyX&&mouseX<left+frameWidth-8
                &&mouseY>=top+layout.bodyTop&&mouseY<top+layout.bodyBottom&&scrollY!=0){
            move(scrollY > 0 ? -1 : 1); return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }
    @Override public void renderBackground(GuiGraphics g,int mouseX,int mouseY,float delta){
        PhoneCivicTheme.background(g,width,height);
        PhoneCivicTheme.panel(g,left,top,frameWidth,frameHeight);
        PhoneCivicTheme.section(g,font,"H&G / SMARTPHONE",left,top,frameWidth);
        if(layout==null||!layout.ready){
            if(frameHeight>=54)PhoneCivicTheme.text(g,font,"Increase window size or lower GUI scale.",left+8,top+25,frameWidth-16,0xffb0c0d0);
            return;
        }
        PhoneCivicTheme.reading(g,left+layout.bodyX,top+layout.bodyTop,layout.bodyWidth,layout.bodyBottom-layout.bodyTop);
        int y=top+layout.bodyTop+4;
        for(int i=scroll;i<Math.min(lines.size(),scroll+capacity());i++){
            var line=lines.get(i);g.drawString(font,line.value(),left+layout.textX,y,line.color(),false);y+=layout.pitch;
        }
        // Paired actions occupy the full action row; their record position is in the reading panel.
        if(tab!=Tab.BANK&&tab!=Tab.MARKET&&tab!=Tab.ESTATE){
            boolean hasAction=tab==Tab.NEWS||tab==Tab.INBOX||tab==Tab.CONTACTS||tab==Tab.ALERTS
                    ||tab==Tab.MAP||tab==Tab.IDENTITY||tab==Tab.SAFETY||tab==Tab.TRAVEL;
            int statusWidth=hasAction?layout.actionX()-layout.bodyX-6:layout.bodyWidth;
            String status=count()>0?(page+1)+" / "+count():"No records";
            if(!hasAction)status+=" · Service alerts "+(preferences.available()&&preferences.settings().master()?"ON":"OFF")+" · Sneak + use";
            PhoneCivicTheme.text(g,font,status,left+layout.bodyX,top+layout.actionY()+5,statusWidth,0xffb0c0d0);
        }
    }
    public boolean civicLayoutReady(){return layout!=null&&layout.ready;}
    public boolean civicDesktopLayout(){return civicLayoutReady()&&layout.wide;}
    public int visibleLineCapacity(){return capacity();}
    public boolean selectedTabHighlighted(){
        if(!civicLayoutReady())return false;
        for(int i=0;i<navigation.length;i++)if(PhoneCivicTheme.selected(navigation[i])!=(i==tab.ordinal()))return false;
        return true;
    }
    /** Read-only view of the server-supplied records, also used by the client acceptance harness. */
    public PhoneNetwork.Open initialSnapshot() { return view; }
    public String activeTab() { return tab.name(); }
    @Override public boolean isPauseScreen() { return false; }
}
