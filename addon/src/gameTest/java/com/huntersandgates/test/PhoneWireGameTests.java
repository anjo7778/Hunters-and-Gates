package com.huntersandgates.test;

import com.huntersandgates.phone.*;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** This protocol test intentionally does not require the optional Hunter Society dependency. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class PhoneWireGameTests {
    @GameTest(template="empty",timeoutTicks=40)
    public static void completePhoneProjectionRoundTripsWithNoOptionalLinkage(GameTestHelper helper){
        UUID token=UUID.randomUUID();
        var snapshot=new PhoneNetwork.Open(
                new PhoneFeed.Snapshot(true,List.of(new PhoneFeed.Report("Public event","Verified report",0,2,true))),
                new PhoneInbox.View(true,false,List.of(new PhoneInbox.Contact("Known Hunter","Conversation")),
                        List.of(new PhoneInbox.Message("Service","Commission","READY",2))),
                new PhonePublic.Snapshot(true,true,List.of(new PhonePublic.Rank("International","RESCUES",1,"Hunter",4,"Hunter","Actual recorded rescue")),
                        List.of(new PhonePublic.Crisis("Breach","BREACH","Region",2,"Keep clear")),
                        List.of(new PhonePublic.TrendStatus("International",true,"Disclosed achievement momentum.","Completed Society cycles 0–29 vs 30–59."),
                                new PhonePublic.TrendStatus("Region",false,"Relevant facts are pending archival.","Completed Society cycles 0–29 vs 30–59."))),
                new PhoneBank.View(true,100,20,1,List.of(new PhoneBank.Payment(20,"Refund")),token,"Native wallet"),
                new PhoneMarket.View(true,3,List.of(new PhoneMarket.Row("Sword","minecraft:iron_sword",1,3,250,"AUCTION",20,0,20,20,3,false,false,PhoneMarket.Action.BID_MINIMUM),
                        new PhoneMarket.Row("Bread","minecraft:bread",12,0,0,"LOCAL SHOP",0,0,0,0,0,false,false,PhoneMarket.Action.BUY_SHOP,
                                new PhoneMarket.Shop("Local grocery",4,12)),
                        new PhoneMarket.Row("Fixed sword","minecraft:diamond_sword",1,47,1561,"FIXED_PRICE",175,0,0,0,5,false,false,PhoneMarket.Action.BUY_FIXED_PRICE,null,
                                List.of("Grade: UNGRADED · Rarity: UNCLASSIFIED · Type: UNCLASSIFIED","Durability: 1514/1561","Enchantments: 1"))),token,"Native market"),
                new PhoneMap.View(true,List.of(new PhoneMap.Site(0,0,"Region","Capital",10,-20,true))),
                new PhoneEstate.View(true,1,List.of(new PhoneEstate.Row("House","1 Way","Region",10,20,12000,60,false,false,-1,true,true)),token,"Native property"),
                new PhoneCredentials.View(true,1,List.of(new PhoneCredentials.Row(PhoneCredentials.Kind.HUNTER_LICENSE,"Hunter license","Rank B",true)),token,"Current identity"),
                new PhoneSafety.View(true,List.of(new PhoneSafety.Row(PhoneSafety.Kind.VEHICLE,"Car","Stored",PhoneSafety.Action.LOCK),
                        new PhoneSafety.Row(PhoneSafety.Kind.AMBULANCE,"Ambulance","12 gold to hospital",PhoneSafety.Action.REQUEST_AMBULANCE),
                        new PhoneSafety.Row(PhoneSafety.Kind.AMBULANCE,"Dispatch","24 gold round trip",PhoneSafety.Action.DISPATCH_AMBULANCE),
                        new PhoneSafety.Row(PhoneSafety.Kind.AMBULANCE,"On-scene care","40 gold",PhoneSafety.Action.TREAT_ON_SCENE),
                        new PhoneSafety.Row(PhoneSafety.Kind.AMBULANCE,"Stretcher","No extra fee",PhoneSafety.Action.ASSIST_BOARDING),
                        new PhoneSafety.Row(PhoneSafety.Kind.PROPERTY_ACCESS,"Grant guest","Owner-only permission",PhoneSafety.Action.GRANT_PROPERTY_GUEST)),token,"Safety"),
                new PhoneTravel.View(true,List.of(new PhoneTravel.Row("Bus","Registered route",10,20,40,PhoneTravel.Action.BOOK),
                        new PhoneTravel.Row("City car","1200 gold",1200,-1,-1,PhoneTravel.Action.BUY_VEHICLE),
                        new PhoneTravel.Row("Rental","60 gold",60,-1,-1,PhoneTravel.Action.RENT_VEHICLE),
                        new PhoneTravel.Row("Collect","Stored here",0,-1,-1,PhoneTravel.Action.COLLECT_VEHICLE),
                        new PhoneTravel.Row("Transfer","Taxi then metro",12,20,40,PhoneTravel.Action.BOOK_TRANSFER),
                        new PhoneTravel.Row("Charter","Empty aircraft",500,-1,-1,PhoneTravel.Action.BOOK_CHARTER),
                        new PhoneTravel.Row("Aircraft","12800 gold",12800,-1,-1,PhoneTravel.Action.BUY_AIRCRAFT),
                        new PhoneTravel.Row("Guest","Matching ticket required",0,-1,-1,PhoneTravel.Action.INVITE_CHARTER_GUEST)),token,"Native travel"),
                new PhoneFinance.View(true,true,100,40,List.of(new PhoneFinance.Row(PhoneFinance.Action.DEPOSIT,"Deposit","Reserve native gold",1,100)),token,"Native banking",
                        new PhoneCurrency.View(PhoneCurrency.Status.READ_ONLY,List.of(new PhoneCurrency.Holding("lightmanscurrency:coin/main",111)),false)),
                new PhoneChat.View(true,List.of(new PhoneChat.Contact("Known Hunter","Met in person")),
                        List.of(new PhoneChat.Message("Known Hunter",PhoneChat.Topic.GREETING,PhoneChat.Status.ANSWERED,"Hello",100),
                                new PhoneChat.Message("Known Hunter",PhoneChat.Topic.APPOINTMENT,PhoneChat.Status.SCHEDULED,"Local meeting accepted",200),
                                new PhoneChat.Message("Guild leader",PhoneChat.Topic.GUILD_INVITATION,PhoneChat.Status.INVITED,"Interview invitation",300)),token,"Messages"),
                new PhonePreferences.View(true,new PhonePreferences.Settings(true,PhonePreferences.GATES),token,"Preferences"));
        var wire=new RegistryFriendlyByteBuf(Unpooled.buffer(),helper.getLevel().registryAccess());
        try{
            PhoneNetwork.Open.CODEC.encode(wire,snapshot);
            helper.assertTrue(snapshot.equals(PhoneNetwork.Open.CODEC.decode(wire))&&wire.readableBytes()==0,
                    "Every public and owner-only app projection round-trips including all transaction choices");
        }finally{wire.release();}
        var absent=new PhoneNetwork.Open(PhoneFeed.unavailable(),PhoneInbox.unavailable(false));
        wire=new RegistryFriendlyByteBuf(Unpooled.buffer(),helper.getLevel().registryAccess());
        try{
            PhoneNetwork.Open.CODEC.encode(wire,absent);
            helper.assertTrue(absent.equals(PhoneNetwork.Open.CODEC.decode(wire))&&wire.readableBytes()==0,
                    "The no-Society projection preserves unavailable records without loading native services");
        }finally{wire.release();}
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void oversizedAndUnknownPhoneActionsAreRejectedAtDecode(GameTestHelper helper){
        for(int bad:new int[]{-1,PhoneSafety.MAX_ROWS,Integer.MAX_VALUE}){
            var wire=new RegistryFriendlyByteBuf(Unpooled.buffer(),helper.getLevel().registryAccess());
            try{
                wire.writeUUID(UUID.randomUUID());wire.writeVarInt(bad);wire.writeByte(PhoneSafety.Action.LOCK.ordinal());
                boolean rejected=false;try{PhoneNetwork.SafetyRequest.CODEC.decode(wire);}catch(DecoderException expected){rejected=true;}
                helper.assertTrue(rejected,"Out-of-range row index must fail decode");
            }finally{wire.release();}
        }
        for(int bad:new int[]{PhoneSafety.Action.NONE.ordinal(),255}){
            var wire=new RegistryFriendlyByteBuf(Unpooled.buffer(),helper.getLevel().registryAccess());
            try{
                wire.writeUUID(UUID.randomUUID());wire.writeVarInt(0);wire.writeByte(bad);
                boolean rejected=false;try{PhoneNetwork.SafetyRequest.CODEC.decode(wire);}catch(DecoderException expected){rejected=true;}
                helper.assertTrue(rejected,"Unknown or non-action opcode must fail decode");
            }finally{wire.release();}
        }
        var wire=new RegistryFriendlyByteBuf(Unpooled.buffer(),helper.getLevel().registryAccess());
        try{
            wire.writeBoolean(true);wire.writeVarInt(PhoneFeed.MAX_REPORTS+1);
            boolean rejected=false;try{PhoneNetwork.Open.CODEC.decode(wire);}catch(DecoderException expected){rejected=true;}
            helper.assertTrue(rejected,"Oversized public feed rejected before allocating or decoding records");
        }finally{wire.release();}
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void oversizedRisingComparisonStatusFailsBeforeRecordAllocation(GameTestHelper helper){
        for(int count:new int[]{-1,PhonePublic.MAX_TRENDS+1,Integer.MAX_VALUE}){
            var wire=new RegistryFriendlyByteBuf(Unpooled.buffer(),helper.getLevel().registryAccess());
            try{
                wire.writeBoolean(false);wire.writeVarInt(0); // public feed
                wire.writeBoolean(false);wire.writeBoolean(false);wire.writeVarInt(0);wire.writeVarInt(0); // inbox
                wire.writeBoolean(true);wire.writeVarInt(0); // public ranks
                wire.writeBoolean(false);wire.writeVarInt(0); // crises
                wire.writeVarInt(count);
                boolean rejected=false;try{PhoneNetwork.Open.CODEC.decode(wire);}catch(DecoderException expected){rejected=true;}
                helper.assertTrue(rejected,"A malformed rising-status count is rejected before allocation or later phone payload parsing");
            }finally{wire.release();}
        }
        helper.succeed();
    }
}
