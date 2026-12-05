package com.huntersandgates.test;

import com.huntersandgates.society.SocietyPortal;
import com.huntersandgates.society.network.SocietyNetwork;
import com.huntersandgates.society.network.SocietyView.*;
import com.huntersandgates.platform.HumanPotential.Rank;
import com.huntersandgates.tournament.TournamentSuppression;
import com.huntersandgates.tournament.network.TournamentNetwork;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Public protocol also loads when the optional Hunter Society dependency is absent. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class SocietyWireGameTests {
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void nativeWorkshopActivationHonorsDefaultsAndOptOut(GameTestHelper helper) {
        String key = "huntersgates.experimentalNativeWorkshops";
        String previous = System.getProperty(key);
        boolean nativeOwners = ModList.get().isLoaded("hunter_society") && ModList.get().isLoaded("slrforge");
        try {
            System.clearProperty(key);
            helper.assertTrue(com.huntersandgates.society.commerce.WorkshopScheduler.enabled() == nativeOwners,
                    "Ordinary workshops default on only with both actual native owners; absent runtimes remain disabled");
            for (String value : List.of("true", "TRUE")) {
                System.setProperty(key, value);
                helper.assertTrue(com.huntersandgates.society.commerce.WorkshopScheduler.enabled() == nativeOwners,
                        "The retained opt-in cannot override either missing native owner");
            }
            for (String value : List.of("false", "FALSE", "", "invalid")) {
                System.setProperty(key, value);
                helper.assertTrue(!com.huntersandgates.society.commerce.WorkshopScheduler.enabled(),
                        "Explicit opt-out and malformed legacy property values remain disabled");
            }
        } finally {
            if (previous == null) System.clearProperty(key); else System.setProperty(key, previous);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void wardrobePropPacketUsesOnlyBoundedCosmeticFields(GameTestHelper helper) {
        var role=com.huntersandgates.immersion.WardrobeLook.Role.ASSOCIATION;
        var uuid=UUID.randomUUID();
        var expected=new com.huntersandgates.immersion.WardrobeNetwork.Update(42,uuid,
                new com.huntersandgates.immersion.WardrobeLook(role,-1,com.huntersandgates.immersion.DutyKit.GATE_SCANNER));
        var b=buffer(helper);
        try {
            com.huntersandgates.immersion.WardrobeNetwork.Update.CODEC.encode(b,expected);
            helper.assertTrue(b.writerIndex()==23&&expected.equals(
                    com.huntersandgates.immersion.WardrobeNetwork.Update.CODEC.decode(b))
                    &&b.readableBytes()==0,"Only bounded role, color, prop and incarnation identity cross the wire");
        } finally {b.release();}
        for(int invalid:new int[]{255,com.huntersandgates.immersion.DutyKit.MINING_TOOL.ordinal()}){
            var malformed=buffer(helper);
            try {
                malformed.writeVarInt(42);malformed.writeUUID(uuid);malformed.writeByte(role.ordinal());
                malformed.writeInt(-1);malformed.writeByte(invalid);
                rejects(helper,()->com.huntersandgates.immersion.WardrobeNetwork.Update.CODEC.decode(malformed),
                        "Unknown or incompatible prop is rejected before client mutation");
            } finally {malformed.release();}
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void tournamentLimitLeaseUsesBoundedClientOnlyCodec(GameTestHelper helper) {
        UUID match = UUID.randomUUID();
        for (Rank cap : Rank.values()) {
            var expected = new TournamentNetwork.Lease(cap, match);
            var b = buffer(helper);
            try {
                TournamentNetwork.Lease.CODEC.encode(b, expected);
                helper.assertTrue(b.writerIndex() == 18 && expected.equals(TournamentNetwork.Lease.CODEC.decode(b))
                                && b.readableBytes() == 0,
                        "Every division limit carries only the public cap and match in a fixed-size packet");
            } finally { b.release(); }
        }
        var b = buffer(helper);
        try {
            var clear = new TournamentNetwork.Lease(null, null);
            TournamentNetwork.Lease.CODEC.encode(b, clear);
            helper.assertTrue(b.writerIndex() == 1 && clear.equals(TournamentNetwork.Lease.CODEC.decode(b))
                            && b.readableBytes() == 0,
                    "Clear notifications cannot retain an old division or match");
        } finally { b.release(); }
        try (var actor = TestHunters.unawakened(helper)) {
            TournamentNetwork.applyClient(actor.player, new TournamentNetwork.Lease(Rank.E, match));
            helper.assertTrue(!TournamentSuppression.limited(actor.player),
                    "Even a direct invocation of the client receiver cannot issue a server suppression lease");
            helper.assertTrue(TournamentSuppression.begin(actor.player, Rank.E, match), "Server can issue the authentic lease");
            try {
                TournamentNetwork.clearClient(actor.player);
                helper.assertTrue(TournamentSuppression.limited(actor.player)
                                && match.equals(TournamentSuppression.matchId(actor.player)),
                        "A client clear notification cannot remove a server-owned limit");
            } finally { TournamentSuppression.end(actor.player); }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void malformedTournamentLimitsFailBeforeClientMutation(GameTestHelper helper) {
        for (int state : new int[] {2, 255}) {
            var b = buffer(helper);
            try {
                b.writeByte(state);
                rejects(helper, () -> TournamentNetwork.Lease.CODEC.decode(b), "Unknown lease states are rejected");
            } finally { b.release(); }
        }
        for (int rank : new int[] {Rank.values().length, 255}) {
            var b = buffer(helper);
            try {
                b.writeByte(1); b.writeByte(rank);
                rejects(helper, () -> TournamentNetwork.Lease.CODEC.decode(b), "Unknown rank values are rejected");
            } finally { b.release(); }
        }
        for (int bytes : new int[] {0, 1, 2, 17}) {
            var b = buffer(helper);
            try {
                if (bytes > 0) b.writeByte(1);
                if (bytes > 1) b.writeByte(Rank.E.ordinal());
                if (bytes > 2) b.writeZero(bytes - 2);
                rejects(helper, () -> TournamentNetwork.Lease.CODEC.decode(b), "Truncated active leases fail decoding");
            } finally { b.release(); }
        }
        boolean rejected = false;
        try { new TournamentNetwork.Lease(Rank.E, null); } catch (IllegalArgumentException expected) { rejected = true; }
        helper.assertTrue(rejected, "An outbound active limit must include its match");
        rejected = false;
        try { new TournamentNetwork.Lease(null, UUID.randomUUID()); } catch (IllegalArgumentException expected) { rejected = true; }
        helper.assertTrue(rejected, "An outbound clear cannot carry an active match");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void tournamentPagePreservesLegacyIdsAndAuthenticatedChoices(GameTestHelper helper) {
        helper.assertTrue(Page.OVERVIEW.ordinal() == 0 && Page.HUNTERS.ordinal() == 1
                        && Page.ACADEMY.ordinal() == 2 && Page.MARKET.ordinal() == 3
                        && Page.SERVICES.ordinal() == 4 && Page.ASSOCIATION.ordinal() == 5
                        && Page.NEWS.ordinal() == 6 && Page.SETTINGS.ordinal() == 7
                        && Page.TOURNAMENTS.ordinal() == 8,
                "Existing page identifiers stay stable when tournaments are appended");
        var expected = new SocietyNetwork.Request(31, 9, Page.TOURNAMENTS, 0,
                "tournament_enter", "00000000-0000-0000-0000-000000000001", "");
        var request = buffer(helper);
        try {
            SocietyNetwork.Request.CODEC.encode(request, expected);
            helper.assertTrue(expected.equals(SocietyNetwork.Request.CODEC.decode(request))
                    && request.readableBytes() == 0, "Tournament choice retains its record and revision without a client-supplied actor");
        } finally { request.release(); }
        var result = new SocietyNetwork.Reply(31, new Snapshot(Page.TOURNAMENTS, 0, 1, 10, 12,
                true, false, "loaded", "Entry rules are checked by the organizer.", List.of(new Row(
                        expected.target(), "National open · E ceiling", List.of("Registration open", "Independent Hunters may enter"),
                        List.of(new Action("tournament_enter", "Enter", "Enforce the published power ceiling."))))));
        var reply = buffer(helper);
        try {
            SocietyNetwork.Reply.CODEC.encode(reply, result);
            helper.assertTrue(result.equals(SocietyNetwork.Reply.CODEC.decode(reply)) && reply.readableBytes() == 0,
                    "Tournament rules and action explanations survive the actual network codec");
        } finally { reply.release(); }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void boundedSocietyPagesPreserveFullActionExplanations(GameTestHelper helper) {
        var rows = new ArrayList<Row>();
        for (int i = 0; i < 20; i++) rows.add(new Row("r" + i, "N".repeat(192),
                List.of("P".repeat(256), "C".repeat(256), "R".repeat(256), "L".repeat(256), "H".repeat(256)),
                List.of(new Action("commission", "Commission item", "E".repeat(256)),
                        new Action("repair", "Repair held item", "Q".repeat(256)),
                        new Action("manager", "Hire manager", "F".repeat(256)),
                        new Action("sponsor", "Request sponsor", "S".repeat(256)))));
        var expected = new SocietyNetwork.Reply(17, new Snapshot(Page.SERVICES, 20, 41, 19, 77,
                true, false, "loaded", "Public records", rows));
        var b = buffer(helper);
        try {
            SocietyNetwork.Reply.CODEC.encode(b, expected);
            helper.assertTrue(b.writerIndex() < 1_048_576, "Maximum public page fits the native clientbound payload limit");
            helper.assertTrue(expected.equals(SocietyNetwork.Reply.CODEC.decode(b)) && b.readableBytes() == 0,
                    "Complete fees, explanations, paging and revision survive the actual wire codec");
        } finally { b.release(); }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void ownerDisciplineInspectionRoundTripsBoundedTypedRates(GameTestHelper helper) {
        String bounded = "9".repeat(192);
        var active = new EvolutionInspection(bounded, bounded, bounded, "1.050", bounded, bounded, true,
                new DisciplineInspection(1, 1_207, 2_000, 10_000, true));
        var paused = new EvolutionInspection(bounded, bounded, bounded, "1.050", bounded, bounded, true,
                new DisciplineInspection(1, 1_207, 2_000, 10_000, false));
        var old = new EvolutionInspection("35", "1 / 10", "0", "1.050", "100", "100", false);
        var variants = List.of(active, paused, old); var rows = new ArrayList<Row>();
        for (int i = 0; i < com.huntersandgates.society.network.SocietyView.PAGE_SIZE; i++) {
            var publicCard = new Dossier("E", true, "Country", "ACTIVE", "Hunter", 4, 2, 1);
            rows.add(new Row("owner" + i, "Hunter", List.of("Public biography"), List.of(), publicCard.withEvolution(variants.get(i % variants.size()))));
        }
        var expected = new SocietyNetwork.Reply(71, new Snapshot(Page.HUNTERS, 0, rows.size(), 1, 2, true, true, "loaded", "", rows));
        var b = buffer(helper);
        try {
            SocietyNetwork.Reply.CODEC.encode(b, expected);
            helper.assertTrue(b.writerIndex() < 1_048_576 && expected.equals(SocietyNetwork.Reply.CODEC.decode(b))
                            && b.readableBytes() == 0 && old.disciplines() == null,
                    "A full bounded actual owner packet preserves four typed rates, independent active/paused state and the older absent-data constructor");
        } finally { b.release(); }
        for (int field = 0; field < 4; field++) for (int invalid : new int[]{0, 10_001}) {
            int[] rates = {1_000, 1_000, 1_000, 1_000}; rates[field] = invalid;
            var malformed = buffer(helper);
            try {
                writeDisciplinePacket(malformed, rates, true, true);
                rejects(helper, () -> SocietyNetwork.Reply.CODEC.decode(malformed),
                        "Every discipline field rejects values outside the original 1..10000 permille range before client rendering");
            } finally { malformed.release(); }
        }
        var inconsistent = buffer(helper);
        try {
            writeDisciplinePacket(inconsistent, new int[]{1_000, 1_000, 1_000, 1_000}, false, true);
            rejects(helper, () -> SocietyNetwork.Reply.CODEC.decode(inconsistent),
                    "An active discipline benefit cannot arrive with paused original growth");
        } finally { inconsistent.release(); }
        helper.succeed();
    }

    /** Malformed-input controls exercise the real decoder with independently written bytes. */
    private static void writeDisciplinePacket(RegistryFriendlyByteBuf b, int[] rates, boolean growthActive, boolean disciplineActive) {
        b.writeVarLong(1); b.writeByte(Page.HUNTERS.ordinal()); b.writeVarInt(0); b.writeVarInt(1);
        b.writeVarLong(0); b.writeVarLong(0); b.writeBoolean(true); b.writeBoolean(true); b.writeUtf("loaded"); b.writeUtf("");
        b.writeVarInt(1); b.writeUtf("row"); b.writeUtf("Hunter"); b.writeVarInt(0); b.writeVarInt(0);
        b.writeByte(5); b.writeUtf("E"); b.writeBoolean(false); b.writeUtf(""); b.writeUtf(""); b.writeUtf("");
        b.writeVarLong(0); b.writeVarLong(0); b.writeVarLong(0); b.writeBoolean(false); b.writeBoolean(true);
        for (int field = 0; field < 6; field++) b.writeUtf("1");
        b.writeBoolean(growthActive); b.writeBoolean(true);
        for (int rate : rates) b.writeVarInt(rate);
        b.writeBoolean(disciplineActive);
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void boundedCommerceCardTypesRoundTrip(GameTestHelper helper) {
        var sword=new ItemPreview("minecraft:diamond_sword",1,87,1561,
                new com.huntersandgates.society.network.ItemMetadata(com.huntersandgates.society.network.ItemMetadata.Rarity.RARE,
                        List.of("Sharpness II"),List.of(),List.of(new com.huntersandgates.society.network.ItemMetadata.Modifier(
                        "minecraft:generic.attack_damage","MAINHAND",com.huntersandgates.society.network.ItemMetadata.Operation.ADD_VALUE,3.25)),true));
        var book=new ItemPreview("minecraft:enchanted_book",1,0,0,
                new com.huntersandgates.society.network.ItemMetadata(com.huntersandgates.society.network.ItemMetadata.Rarity.UNCOMMON,
                        List.of(),List.of("Mending"),List.of(),false));
        var cards=List.<Card>of(new Plain(),sword,new WorkProgress(2,3),
                new QuotePreview(350,7,null,null,false),new QuotePreview(120,1,sword,book,false),
                new QuotePreview(210,3,sword,null,true),new Provider("BLACKSMITH"),
                new ServiceContract(ServiceKind.INSURANCE,ServiceStatus.ACTIVE,31,0),
                new ServiceContract(ServiceKind.SECURITY,ServiceStatus.EXPIRED,30,125),
                new Dossier("B",true,"Country","ACTIVE","Registered Hunter",4,2,1,
                        java.util.UUID.fromString("00000000-0000-0000-0000-000000000123")),
                new Dossier("X",true,"Country","ACTIVE","Registered Hunter",41,2,1)
                        .withEvolution(new EvolutionInspection("1.00000e1000","1 / 2.00000e2000","1.00000e1000",
                                "1.050","9.00000e1003","9.63000e1003",false)),
                new Dossier("E",false,"","","",0,0,0),
                new Crisis(CrisisPhase.DISASTER,4,-1024,256,2,3,4,16,List.of(new WitnessRegion(-4,1),new WitnessRegion(-3,1))),
                new Bracket(BracketStatus.FINISHED,"E",2,List.of("Anonymous Hunter","Anonymous Hunter"),
                        List.of(new BracketBout(0,0,"Anonymous Hunter","Anonymous Hunter",2,BoutResult.KNOCKOUT,true)),"Anonymous Hunter"),
                new GuildPanel("Leader","Recorded politics",false,-1,List.of(new GuildMember("Member","C","")),
                        List.of(new GuildOffice(1,"Region",true,"Recruiting",false))),
                new GuildPanel("Owner","Owner leadership",true,1000000,List.of(new GuildMember("Officer","B","VICE_MASTER","00000000-0000-0000-0000-000000000001")),
                        List.of(new GuildOffice(1,"Region",true,"Recruiting",true)),
                        new GuildAdministration(0,"Home",1,8,1,1,0,0,25,25,
                                List.of(new GuildRegion(1,"Region","ALLIED",true,true,true,false)))),
                new PlayerAcademy(0,true,3,8,List.of(new AcademicCertificate(0,7))),
                new PlayerAcademy(-1,false,0,-1,List.of()),
                new AcademyPanel(0,"Region",2,7,false,List.of(new AcademyInstructor("Teacher","FRONTLINE",""))),
                new AcademyPanel(1,"Region",2,7,true,List.of(new AcademyInstructor("Teacher","MEDIC","00000000-0000-0000-0000-000000000001"))),
                new NewsArticle(ArticleKind.REPORT,"RESCUE","Region",2,true,false,"As published."),
                new NewsArticle(ArticleKind.MEMORIAL,"MEMORIAL","Region",3,false,false,"Recorded achievements."),
                new com.huntersandgates.society.network.IncidentOperationsView(100,8,8,0,2,2,
                        List.of(new com.huntersandgates.society.network.IncidentOperationsView.Terrain(0,63,
                                com.huntersandgates.society.network.IncidentOperationsView.Surface.WATER)),
                        List.of(new com.huntersandgates.society.network.IncidentOperationsView.Responder(9,-3)),
                        com.huntersandgates.society.network.IncidentOperationsView.Dispatch.DISPATCHED,false,1));
        var rows=new ArrayList<Row>();
        for(int i=0;i<cards.size();i++)rows.add(new Row("card"+i,"Record",List.of("Details"),List.of(),cards.get(i)));
        for(int offset=0;offset<rows.size();offset+=com.huntersandgates.society.network.SocietyView.PAGE_SIZE){
            var chunk=rows.subList(offset,Math.min(rows.size(),offset+com.huntersandgates.society.network.SocietyView.PAGE_SIZE));
            var reply=new SocietyNetwork.Reply(8+offset,new Snapshot(Page.SERVICES,offset,rows.size(),0,0,true,false,"loaded","",chunk));
            var b=buffer(helper);
            try {
                SocietyNetwork.Reply.CODEC.encode(b,reply);
                helper.assertTrue(reply.equals(SocietyNetwork.Reply.CODEC.decode(b))&&b.readableBytes()==0,
                        "All presentation variants round-trip in bounded pages without actual item NBT");
            } finally {b.release();}
        }
        var malformed=buffer(helper);
        try {
            malformed.writeVarLong(1);malformed.writeByte(Page.MARKET.ordinal());
            malformed.writeVarInt(0);malformed.writeVarInt(1);malformed.writeVarLong(0);malformed.writeVarLong(0);
            malformed.writeBoolean(true);malformed.writeBoolean(false);malformed.writeUtf("loaded");malformed.writeUtf("");
            malformed.writeVarInt(1);malformed.writeUtf("row");malformed.writeUtf("Item");malformed.writeVarInt(0);malformed.writeVarInt(0);
            malformed.writeByte(1);malformed.writeUtf("minecraft:diamond_sword");malformed.writeVarInt(1);malformed.writeVarInt(100);malformed.writeVarInt(10);
            rejects(helper,()->SocietyNetwork.Reply.CODEC.decode(malformed),"Impossible durability is rejected before client rendering");
        } finally {malformed.release();}
        var oversized=buffer(helper);
        try{
            oversized.writeVarLong(1);oversized.writeByte(Page.MARKET.ordinal());
            oversized.writeVarInt(0);oversized.writeVarInt(1);oversized.writeVarLong(0);oversized.writeVarLong(0);
            oversized.writeBoolean(true);oversized.writeBoolean(false);oversized.writeUtf("loaded");oversized.writeUtf("");
            oversized.writeVarInt(1);oversized.writeUtf("row");oversized.writeUtf("Item");oversized.writeVarInt(0);oversized.writeVarInt(0);
            oversized.writeByte(1);oversized.writeUtf("minecraft:diamond_sword");oversized.writeVarInt(1);oversized.writeVarInt(0);oversized.writeVarInt(1561);
            oversized.writeByte(com.huntersandgates.society.network.ItemMetadata.Rarity.RARE.ordinal());oversized.writeBoolean(false);
            oversized.writeVarInt(com.huntersandgates.society.network.ItemMetadata.MAX_ENCHANTMENTS+1);
            rejects(helper,()->SocietyNetwork.Reply.CODEC.decode(oversized),"Oversized public enchantment metadata is rejected before allocation");
        }finally{oversized.release();}
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void oversizedLiveTerrainIsRejectedBeforeAllocation(GameTestHelper helper){
        var b=buffer(helper);
        try{
            b.writeVarLong(1);b.writeByte(Page.ASSOCIATION.ordinal());b.writeVarInt(0);b.writeVarInt(1);
            b.writeVarLong(0);b.writeVarLong(0);b.writeBoolean(true);b.writeBoolean(true);b.writeUtf("loaded");b.writeUtf("");
            b.writeVarInt(1);b.writeUtf("row");b.writeUtf("Live");b.writeVarInt(0);b.writeVarInt(0);
            b.writeByte(11);b.writeVarLong(0);b.writeInt(8);b.writeInt(8);b.writeVarInt(0);b.writeVarInt(1);b.writeInt(0);
            b.writeByte(com.huntersandgates.society.network.IncidentOperationsView.Dispatch.READY.ordinal());b.writeBoolean(true);b.writeVarInt(0);
            b.writeVarInt(com.huntersandgates.society.network.IncidentOperationsView.MAX_TERRAIN+1);
            rejects(helper,()->SocietyNetwork.Reply.CODEC.decode(b),"Oversized live terrain data must fail before allocation");
        }finally{b.release();}
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void malformedSocietyChoicesFailBeforeServerMutation(GameTestHelper helper) {
        var page = buffer(helper);
        try {
            page.writeVarLong(1); page.writeVarLong(0); page.writeByte(255);
            rejects(helper, () -> SocietyNetwork.Request.CODEC.decode(page), "Unknown pages must fail during decode");
        } finally { page.release(); }
        var negative = buffer(helper);
        try {
            negative.writeVarLong(1); negative.writeVarLong(-1);
            rejects(helper, () -> SocietyNetwork.Request.CODEC.decode(negative), "Negative revisions cannot authorize edits");
        } finally { negative.release(); }
        var huge = buffer(helper);
        try {
            huge.writeVarLong(1); huge.writeVarLong(0); huge.writeByte(0); huge.writeVarInt(1_000_001);
            rejects(helper, () -> SocietyNetwork.Request.CODEC.decode(huge), "Oversized paging is rejected before allocation");
        } finally { huge.release(); }
        var excessive = buffer(helper);
        try {
            excessive.writeVarLong(1); excessive.writeByte(0); excessive.writeVarInt(0); excessive.writeVarInt(21);
            excessive.writeVarLong(0); excessive.writeVarLong(0); excessive.writeBoolean(true); excessive.writeBoolean(false);
            excessive.writeUtf("loaded"); excessive.writeUtf(""); excessive.writeVarInt(21);
            rejects(helper, () -> SocietyNetwork.Reply.CODEC.decode(excessive), "Oversized reply rows are rejected before allocation");
        } finally { excessive.release(); }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void missingNativeSocietyProducesSafeReadOnlyPortal(GameTestHelper helper) {
        if (!ModList.get().isLoaded("hunter_society")) try (var actor = TestHunters.unawakened(helper)) {
            for (Page page : Page.values()) {
                var reply = SocietyPortal.handle(actor.player, new SocietyNetwork.Request(1, 0, page, 0, "read", "", ""));
                helper.assertTrue(!reply.healthy() && !reply.canEdit() && reply.rows().isEmpty()
                        && reply.status().equals("unavailable"), "Every absent-dependency page fails closed without loading native APIs");
            }
        }
        helper.succeed();
    }

    private static RegistryFriendlyByteBuf buffer(GameTestHelper helper) {
        return new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
    }
    private static void rejects(GameTestHelper helper, Runnable action, String reason) {
        boolean rejected = false;
        try { action.run(); } catch (DecoderException expected) { rejected = true; }
        helper.assertTrue(rejected, reason);
    }
}
