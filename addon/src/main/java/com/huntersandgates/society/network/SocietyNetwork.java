package com.huntersandgates.society.network;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.society.SocietyPortal;
import com.huntersandgates.society.network.SocietyView.*;
import io.netty.handler.codec.DecoderException;
import java.util.ArrayList;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** The authenticated connection supplies the actor; requests cannot impersonate a hunter. */
public final class SocietyNetwork {
    private static volatile Consumer<Reply> clientReceiver = ignored -> {};
    private static final Map<ServerPlayer, Budget> BUDGETS = new WeakHashMap<>();
    private SocietyNetwork() {}
    public static void setClientReceiver(Consumer<Reply> receiver) { clientReceiver = receiver == null ? ignored -> {} : receiver; }

    public static void register(RegisterPayloadHandlersEvent event) {
        // Row presentation fields are a wire change. Require matching client/server protocol.
        var registrar = event.registrar("16");
        registrar.playToServer(Request.TYPE, Request.CODEC, (payload, context) -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            var budget = BUDGETS.computeIfAbsent(player, ignored -> new Budget());
            if (!budget.take(payload.requestId())) return;
            context.reply(new Reply(payload.requestId(), SocietyPortal.handle(player, payload)));
        });
        registrar.playToClient(Reply.TYPE, Reply.CODEC, (payload, context) -> clientReceiver.accept(payload));
    }

    private static final class Budget {
        private long lastRequest = -1;
        private long updated = System.nanoTime();
        private double tokens = 12;
        boolean take(long request) {
            long now = System.nanoTime();
            tokens = Math.min(12, tokens + Math.max(0, now - updated) / 250_000_000.0);
            updated = now;
            if (request <= lastRequest || tokens < 1) return false;
            lastRequest = request;
            tokens--;
            return true;
        }
    }

    public record Request(long requestId, long revision, Page page, int offset,
                          String verb, String target, String value) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID, "society_request"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = new StreamCodec<>() {
            public Request decode(RegistryFriendlyByteBuf b) {
                return new Request(nonnegative(b.readVarLong()), nonnegative(b.readVarLong()), SocietyNetwork.page(b),
                        bounded(b.readVarInt(), 0, 1_000_000), b.readUtf(40), b.readUtf(80), b.readUtf(128));
            }
            public void encode(RegistryFriendlyByteBuf b, Request r) {
                b.writeVarLong(r.requestId()); b.writeVarLong(r.revision()); b.writeByte(r.page().ordinal());
                b.writeVarInt(r.offset()); b.writeUtf(r.verb(), 40); b.writeUtf(r.target(), 80); b.writeUtf(r.value(), 128);
            }
        };
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record Reply(long requestId, Snapshot snapshot) implements CustomPacketPayload {
        public static final Type<Reply> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID, "society_reply"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Reply> CODEC = new StreamCodec<>() {
            public Reply decode(RegistryFriendlyByteBuf b) {
                long request = nonnegative(b.readVarLong()); Page page = SocietyNetwork.page(b);
                int offset = bounded(b.readVarInt(), 0, 1_000_000), total = bounded(b.readVarInt(), 0, 1_000_000);
                long revision = nonnegative(b.readVarLong()), cycle = nonnegative(b.readVarLong());
                boolean healthy = b.readBoolean(), edit = b.readBoolean();
                String status = b.readUtf(40), message = b.readUtf(512);
                int count = bounded(b.readVarInt(), 0, SocietyView.PAGE_SIZE);
                var rows = new ArrayList<Row>(count);
                for (int i = 0; i < count; i++) {
                    String id = b.readUtf(80), title = b.readUtf(192);
                    int lineCount = bounded(b.readVarInt(), 0, 5); var lines = new ArrayList<String>(lineCount);
                    for (int j = 0; j < lineCount; j++) lines.add(b.readUtf(256));
                    int actionCount = bounded(b.readVarInt(), 0, 4); var actions = new ArrayList<Action>(actionCount);
                    for (int j = 0; j < actionCount; j++) actions.add(new Action(b.readUtf(40), b.readUtf(40), b.readUtf(256)));
                    rows.add(new Row(id, title, lines, actions, readCard(b)));
                }
                return new Reply(request, new Snapshot(page, offset, total, revision, cycle, healthy, edit, status, message, rows));
            }
            public void encode(RegistryFriendlyByteBuf b, Reply r) {
                Snapshot s = r.snapshot(); b.writeVarLong(r.requestId()); b.writeByte(s.page().ordinal());
                b.writeVarInt(s.offset()); b.writeVarInt(s.total()); b.writeVarLong(s.revision()); b.writeVarLong(s.cycle());
                b.writeBoolean(s.healthy()); b.writeBoolean(s.canEdit()); b.writeUtf(s.status(), 40); b.writeUtf(s.message(), 512);
                b.writeVarInt(s.rows().size());
                for (Row row : s.rows()) {
                    b.writeUtf(row.id(), 80); b.writeUtf(row.title(), 192); b.writeVarInt(row.lines().size());
                    for (String line : row.lines()) b.writeUtf(line, 256);
                    b.writeVarInt(row.actions().size());
                    for (Action action : row.actions()) {
                        b.writeUtf(action.verb(), 40); b.writeUtf(action.label(), 40); b.writeUtf(action.valueHint(), 256);
                    }
                    writeCard(b,row.card());
                }
            }
        };
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    private static Card readCard(RegistryFriendlyByteBuf b) {
        try {
            return switch (b.readUnsignedByte()) {
                case 0 -> new Plain();
                case 1 -> readItem(b);
                case 2 -> new WorkProgress(b.readVarInt(),b.readVarInt());
                case 3 -> new QuotePreview(b.readVarLong(),b.readVarInt(),readOptionalItem(b),readOptionalItem(b),b.readBoolean());
                case 4 -> new Provider(b.readUtf(128));
                case 5 -> new Dossier(b.readUtf(16),b.readBoolean(),b.readUtf(128),b.readUtf(32),b.readUtf(80),
                        b.readVarLong(),b.readVarLong(),b.readVarLong(),b.readBoolean()?b.readUUID():null,
                        b.readBoolean()?readEvolution(b):null);
                case 6 -> readCrisis(b);
                case 7 -> readBracket(b);
                case 8 -> readGuild(b);
                case 9 -> readAcademy(b);
                case 10 -> new NewsArticle(ArticleKind.values()[bounded(b.readUnsignedByte(),0,ArticleKind.values().length-1)],
                        b.readUtf(48),b.readUtf(128),b.readVarLong(),b.readBoolean(),b.readBoolean(),b.readUtf(256));
                case 11 -> readOperations(b);
                case 12 -> new ServiceContract(ServiceKind.values()[bounded(b.readUnsignedByte(),0,ServiceKind.values().length-1)],
                        ServiceStatus.values()[bounded(b.readUnsignedByte(),0,ServiceStatus.values().length-1)],
                        nonnegative(b.readVarLong()),nonnegative(b.readVarLong()));
                case 13 -> {
                    int country=bounded(b.readByte(),-1,63);boolean enrolled=b.readBoolean();
                    int progress=bounded(b.readUnsignedByte(),0,5);long started=b.readLong();
                    int count=bounded(b.readUnsignedByte(),0,3);
                    var certificates=new ArrayList<AcademicCertificate>();
                    for(int i=0;i<count;i++)certificates.add(new AcademicCertificate(bounded(b.readUnsignedByte(),0,63),nonnegative(b.readVarLong())));
                    yield new PlayerAcademy(country,enrolled,progress,started,certificates);
                }
                default -> throw new DecoderException("Unknown society card");
            };
        } catch(IllegalArgumentException invalid){throw new DecoderException("Invalid society card",invalid);}
    }
    private static EvolutionInspection readEvolution(RegistryFriendlyByteBuf b) {
        String level=b.readUtf(192),xp=b.readUtf(192),earned=b.readUtf(192),efficiency=b.readUtf(192);
        String innate=b.readUtf(192),combat=b.readUtf(192);boolean active=b.readBoolean();
        var disciplines=b.readBoolean()?new DisciplineInspection(b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readBoolean()):null;
        return new EvolutionInspection(level,xp,earned,efficiency,innate,combat,active,disciplines);
    }
    private static void writeCard(RegistryFriendlyByteBuf b,Card card){
        switch(card){
            case Plain plain -> b.writeByte(0);
            case ItemPreview item -> {b.writeByte(1);writeItem(b,item);}
            case WorkProgress work -> {b.writeByte(2);b.writeVarInt(work.completed());b.writeVarInt(work.required());}
            case QuotePreview quote -> {
                b.writeByte(3);b.writeVarLong(quote.gold());b.writeVarInt(quote.days());
                writeOptionalItem(b,quote.subject());writeOptionalItem(b,quote.offhand());b.writeBoolean(quote.recipeOutput());
            }
            case Provider provider -> {b.writeByte(4);b.writeUtf(provider.profession(),128);}
            case Dossier dossier -> {
                b.writeByte(5);b.writeUtf(dossier.rank(),16);b.writeBoolean(dossier.registered());b.writeUtf(dossier.country(),128);
                b.writeUtf(dossier.license(),32);b.writeUtf(dossier.title(),80);
                b.writeVarLong(dossier.raids());b.writeVarLong(dossier.rescues());b.writeVarLong(dossier.discoveries());
                b.writeBoolean(dossier.presenceEntityId()!=null);
                if(dossier.presenceEntityId()!=null)b.writeUUID(dossier.presenceEntityId());
                var evolution=dossier.evolution();b.writeBoolean(evolution!=null);
                if(evolution!=null){
                    b.writeUtf(evolution.level(),192);b.writeUtf(evolution.xp(),192);b.writeUtf(evolution.earnedLevels(),192);
                    b.writeUtf(evolution.efficiency(),192);b.writeUtf(evolution.innateStrength(),192);
                    b.writeUtf(evolution.combatStrength(),192);b.writeBoolean(evolution.growthActive());
                    var disciplines=evolution.disciplines();b.writeBoolean(disciplines!=null);
                    if(disciplines!=null){
                        b.writeVarInt(disciplines.physicalPermille());b.writeVarInt(disciplines.weaponTechniquePermille());
                        b.writeVarInt(disciplines.arcanePermille());b.writeVarInt(disciplines.healingPermille());b.writeBoolean(disciplines.active());
                    }
                }
            }
            case Bracket bracket -> {
                b.writeByte(7);b.writeByte(bracket.status().ordinal());b.writeUtf(bracket.cap(),16);b.writeByte(bracket.capacity());
                b.writeVarInt(bracket.entrants().size());for(String name:bracket.entrants())b.writeUtf(name,64);
                b.writeVarInt(bracket.bouts().size());
                for(var bout:bracket.bouts()){
                    b.writeByte(bout.round());b.writeByte(bout.slot());b.writeUtf(bout.first(),64);b.writeUtf(bout.second(),64);
                    b.writeByte(bout.winner());b.writeByte(bout.result().ordinal());b.writeBoolean(bout.contested());
                }
                b.writeUtf(bracket.champion(),64);
            }
            case GuildPanel guild -> {
                b.writeByte(8);b.writeUtf(guild.leader(),160);b.writeUtf(guild.politics(),256);b.writeBoolean(guild.owner());b.writeLong(guild.treasury());
                b.writeVarInt(guild.members().size());
                for(var member:guild.members()){b.writeUtf(member.name(),80);b.writeUtf(member.rank(),16);b.writeUtf(member.grade(),32);b.writeUtf(member.managementTarget(),36);}
                b.writeVarInt(guild.offices().size());
                for(var office:guild.offices()){
                    b.writeByte(office.country());b.writeUtf(office.name(),128);b.writeBoolean(office.funded());
                    b.writeUtf(office.lastRecruitment(),256);b.writeBoolean(office.mayClose());
                }
                var admin=guild.administration();b.writeBoolean(admin!=null);
                if(admin!=null){
                    b.writeByte(admin.home());b.writeUtf(admin.homeName(),128);b.writeVarInt(admin.roster());b.writeInt(admin.target());
                    b.writeVarInt(admin.teams());b.writeVarInt(admin.available());b.writeVarInt(admin.recovering());b.writeVarInt(admin.committed());
                    b.writeVarLong(admin.dailySalary());b.writeVarLong(admin.officeUpkeep());b.writeByte(admin.regions().size());
                    for(var region:admin.regions()){
                        b.writeByte(region.country());b.writeUtf(region.name(),128);b.writeUtf(region.relation(),32);
                        b.writeBoolean(region.travel());b.writeBoolean(region.emergency());b.writeBoolean(region.office());b.writeBoolean(region.mayOpen());
                    }
                }
            }
            case AcademyPanel academy -> {
                b.writeByte(9);b.writeByte(academy.country());b.writeUtf(academy.region(),128);b.writeVarInt(academy.students());
                b.writeVarInt(academy.completedLessons());b.writeBoolean(academy.canAssign());b.writeVarInt(academy.instructors().size());
                for(var instructor:academy.instructors()){
                    b.writeUtf(instructor.name(),80);b.writeUtf(instructor.specialty(),32);b.writeUtf(instructor.assignmentTarget(),36);
                }
            }
            case NewsArticle article -> {
                b.writeByte(10);b.writeByte(article.kind().ordinal());b.writeUtf(article.topic(),48);b.writeUtf(article.country(),128);
                b.writeVarLong(article.day());b.writeBoolean(article.anonymous());b.writeBoolean(article.verified());b.writeUtf(article.body(),256);
            }
            case IncidentOperationsView operations -> {b.writeByte(11);writeOperations(b,operations);}
            case PlayerAcademy academy -> {
                b.writeByte(13);b.writeByte(academy.country());b.writeBoolean(academy.enrolled());
                b.writeByte(academy.progress());b.writeLong(academy.started());b.writeByte(academy.certificates().size());
                for(var certificate:academy.certificates()){b.writeByte(certificate.country());b.writeVarLong(certificate.awarded());}
            }
            case ServiceContract contract -> {
                b.writeByte(12);b.writeByte(contract.kind().ordinal());b.writeByte(contract.status().ordinal());
                b.writeVarLong(contract.endsCycle());b.writeVarLong(contract.unusedRetainer());
            }
            case Crisis crisis -> {
                b.writeByte(6);b.writeByte(crisis.phase().ordinal());b.writeByte(crisis.severity());
                b.writeInt(crisis.originX());b.writeInt(crisis.originZ());b.writeVarInt(crisis.witnessedAreas());
                b.writeVarInt(crisis.confirmedLosses());b.writeVarInt(crisis.deployedHunters());b.writeVarLong(crisis.reportedDay());
                b.writeVarInt(crisis.markers().size());
                for(var marker:crisis.markers()){b.writeInt(marker.x());b.writeInt(marker.z());}
            }
        }
    }
    private static IncidentOperationsView readOperations(RegistryFriendlyByteBuf b){
        long tick=nonnegative(b.readVarLong());int x=b.readInt(),z=b.readInt(),focus=b.readVarInt(),focusCount=b.readVarInt(),roster=b.readInt();
        var status=IncidentOperationsView.Dispatch.values()[bounded(b.readUnsignedByte(),0,IncidentOperationsView.Dispatch.values().length-1)];
        boolean mayRequest=b.readBoolean();int added=b.readVarInt();
        int count=bounded(b.readVarInt(),0,IncidentOperationsView.MAX_TERRAIN);
        var terrain=new ArrayList<IncidentOperationsView.Terrain>(count);
        for(int i=0;i<count;i++)terrain.add(new IncidentOperationsView.Terrain(b.readVarInt(),b.readInt(),
                IncidentOperationsView.Surface.values()[bounded(b.readUnsignedByte(),0,IncidentOperationsView.Surface.values().length-1)]));
        int tracked=bounded(b.readVarInt(),0,IncidentOperationsView.MAX_RESPONDERS);
        var responders=new ArrayList<IncidentOperationsView.Responder>(tracked);
        for(int i=0;i<tracked;i++)responders.add(new IncidentOperationsView.Responder(b.readInt(),b.readInt()));
        int choices=bounded(b.readVarInt(),0,IncidentOperationsView.MAX_CANDIDATES);
        var candidates=new ArrayList<IncidentOperationsView.Candidate>(choices);
        for(int i=0;i<choices;i++)candidates.add(new IncidentOperationsView.Candidate(b.readUUID(),b.readUtf(80),b.readUtf(16)));
        return new IncidentOperationsView(tick,x,z,focus,focusCount,roster,terrain,responders,status,mayRequest,added,candidates,
                bounded(b.readVarInt(),0,IncidentOperationsView.MAX_RESPONDERS),bounded(b.readVarInt(),0,IncidentOperationsView.MAX_RESPONDERS));
    }
    private static void writeOperations(RegistryFriendlyByteBuf b,IncidentOperationsView v){
        b.writeVarLong(v.sampledTick());b.writeInt(v.centerX());b.writeInt(v.centerZ());b.writeVarInt(v.focus());b.writeVarInt(v.focusCount());b.writeInt(v.activeRoster());
        b.writeByte(v.status().ordinal());b.writeBoolean(v.mayRequest());b.writeVarInt(v.added());
        b.writeVarInt(v.terrain().size());
        for(var sample:v.terrain()){b.writeVarInt(sample.index());b.writeInt(sample.height());b.writeByte(sample.surface().ordinal());}
        b.writeVarInt(v.responders().size());
        for(var responder:v.responders()){b.writeInt(responder.x());b.writeInt(responder.z());}
        b.writeVarInt(v.candidates().size());
        for(var candidate:v.candidates()){b.writeUUID(candidate.id());b.writeUtf(candidate.name(),80);b.writeUtf(candidate.rank(),16);}
        b.writeVarInt(v.recallable());b.writeVarInt(v.withdrawn());
    }
    private static Bracket readBracket(RegistryFriendlyByteBuf b){
        var status=BracketStatus.values()[bounded(b.readUnsignedByte(),0,BracketStatus.values().length-1)];
        String cap=b.readUtf(16);int capacity=bounded(b.readUnsignedByte(),2,32);
        int entries=bounded(b.readVarInt(),0,capacity);var names=new ArrayList<String>(entries);
        for(int i=0;i<entries;i++)names.add(b.readUtf(64));
        int count=bounded(b.readVarInt(),0,31);var bouts=new ArrayList<BracketBout>(count);
        for(int i=0;i<count;i++)bouts.add(new BracketBout(b.readUnsignedByte(),b.readUnsignedByte(),b.readUtf(64),b.readUtf(64),
                b.readUnsignedByte(),BoutResult.values()[bounded(b.readUnsignedByte(),0,BoutResult.values().length-1)],b.readBoolean()));
        return new Bracket(status,cap,capacity,names,bouts,b.readUtf(64));
    }
    private static GuildPanel readGuild(RegistryFriendlyByteBuf b){
        String leader=b.readUtf(160),politics=b.readUtf(256);boolean owner=b.readBoolean();long treasury=b.readLong();
        int count=bounded(b.readVarInt(),0,50);var members=new ArrayList<GuildMember>(count);
        for(int i=0;i<count;i++)members.add(new GuildMember(b.readUtf(80),b.readUtf(16),b.readUtf(32),b.readUtf(36)));
        int officesCount=bounded(b.readVarInt(),0,3);var offices=new ArrayList<GuildOffice>(officesCount);
        for(int i=0;i<officesCount;i++)offices.add(new GuildOffice(b.readUnsignedByte(),b.readUtf(128),b.readBoolean(),b.readUtf(256),b.readBoolean()));
        GuildAdministration admin=null;
        if(b.readBoolean()){
            int home=bounded(b.readByte(),-1,31);String name=b.readUtf(128);
            int roster=bounded(b.readVarInt(),0,50),target=bounded(b.readInt(),-1,50),teams=bounded(b.readVarInt(),0,10000);
            int available=bounded(b.readVarInt(),0,50),recovering=bounded(b.readVarInt(),0,50),committed=bounded(b.readVarInt(),0,50);
            long salary=nonnegative(b.readVarLong()),upkeep=nonnegative(b.readVarLong());
            int regionCount=bounded(b.readUnsignedByte(),0,31);var regions=new ArrayList<GuildRegion>(regionCount);
            for(int i=0;i<regionCount;i++)regions.add(new GuildRegion(bounded(b.readUnsignedByte(),0,31),b.readUtf(128),b.readUtf(32),
                    b.readBoolean(),b.readBoolean(),b.readBoolean(),b.readBoolean()));
            admin=new GuildAdministration(home,name,roster,target,teams,available,recovering,committed,salary,upkeep,regions);
        }
        return new GuildPanel(leader,politics,owner,treasury,members,offices,admin);
    }
    private static AcademyPanel readAcademy(RegistryFriendlyByteBuf b){
        int country=bounded(b.readUnsignedByte(),0,63);String region=b.readUtf(128);
        int students=bounded(b.readVarInt(),0,16_384),lessons=bounded(b.readVarInt(),0,Integer.MAX_VALUE);
        boolean owner=b.readBoolean();int count=bounded(b.readVarInt(),0,32);
        var instructors=new ArrayList<AcademyInstructor>(count);
        for(int i=0;i<count;i++)instructors.add(new AcademyInstructor(b.readUtf(80),b.readUtf(32),b.readUtf(36)));
        return new AcademyPanel(country,region,students,lessons,owner,instructors);
    }
    private static Crisis readCrisis(RegistryFriendlyByteBuf b){
        var phase=CrisisPhase.values()[bounded(b.readUnsignedByte(),0,CrisisPhase.values().length-1)];
        int severity=b.readUnsignedByte(),x=b.readInt(),z=b.readInt(),areas=b.readVarInt(),losses=b.readVarInt(),hunters=b.readVarInt();
        long day=b.readVarLong();int count=bounded(b.readVarInt(),0,com.huntersandgates.society.network.SocietyView.MAX_WITNESSED_MARKERS);
        var markers=new ArrayList<WitnessRegion>(count);
        for(int i=0;i<count;i++)markers.add(new WitnessRegion(b.readInt(),b.readInt()));
        return new Crisis(phase,severity,x,z,areas,losses,hunters,day,markers);
    }
    private static ItemPreview readItem(RegistryFriendlyByteBuf b){
        var basic=new ItemPreview(b.readUtf(192),b.readVarInt(),b.readVarInt(),b.readVarInt());
        return new ItemPreview(basic.itemId(),basic.count(),basic.damage(),basic.maxDamage(),readMetadata(b));
    }
    private static void writeItem(RegistryFriendlyByteBuf b,ItemPreview item){
        b.writeUtf(item.itemId(),192);b.writeVarInt(item.count());b.writeVarInt(item.damage());b.writeVarInt(item.maxDamage());
        writeMetadata(b,item.metadata());
    }
    private static ItemMetadata readMetadata(RegistryFriendlyByteBuf b){
        var rarity=ItemMetadata.Rarity.values()[bounded(b.readUnsignedByte(),0,ItemMetadata.Rarity.values().length-1)];
        if(rarity==ItemMetadata.Rarity.UNAVAILABLE)return ItemMetadata.UNAVAILABLE;
        boolean limited=b.readBoolean();
        var enchantments=readEnchantmentLines(b);var stored=readEnchantmentLines(b);
        int count=bounded(b.readVarInt(),0,ItemMetadata.MAX_MODIFIERS);
        var modifiers=new ArrayList<ItemMetadata.Modifier>(count);
        for(int i=0;i<count;i++){
            String attribute=b.readUtf(ItemMetadata.MAX_ID),slot=b.readUtf(24);
            var op=ItemMetadata.Operation.values()[bounded(b.readUnsignedByte(),0,ItemMetadata.Operation.values().length-1)];
            modifiers.add(new ItemMetadata.Modifier(attribute,slot,op,b.readDouble()));
        }
        return new ItemMetadata(rarity,enchantments,stored,modifiers,limited);
    }
    private static java.util.List<String> readEnchantmentLines(RegistryFriendlyByteBuf b){
        int count=bounded(b.readVarInt(),0,ItemMetadata.MAX_ENCHANTMENTS);
        var lines=new ArrayList<String>(count);
        for(int i=0;i<count;i++)lines.add(b.readUtf(ItemMetadata.MAX_LINE));
        return lines;
    }
    private static void writeMetadata(RegistryFriendlyByteBuf b,ItemMetadata metadata){
        b.writeByte(metadata.rarity().ordinal());
        if(!metadata.available())return;
        b.writeBoolean(metadata.limited());
        for(var lines:java.util.List.of(metadata.enchantments(),metadata.storedEnchantments())){
            b.writeVarInt(lines.size());
            for(String line:lines)b.writeUtf(line,ItemMetadata.MAX_LINE);
        }
        b.writeVarInt(metadata.modifiers().size());
        for(var modifier:metadata.modifiers()){
            b.writeUtf(modifier.attribute(),ItemMetadata.MAX_ID);b.writeUtf(modifier.slot(),24);
            b.writeByte(modifier.operation().ordinal());b.writeDouble(modifier.amount());
        }
    }
    private static ItemPreview readOptionalItem(RegistryFriendlyByteBuf b){return b.readBoolean()?readItem(b):null;}
    private static void writeOptionalItem(RegistryFriendlyByteBuf b,ItemPreview item){
        b.writeBoolean(item!=null);if(item!=null)writeItem(b,item);
    }

    private static long nonnegative(long value) { if (value < 0) throw new DecoderException("Negative society value"); return value; }
    private static int bounded(int value, int min, int max) {
        if (value < min || value > max) throw new DecoderException("Society value out of range"); return value;
    }
    private static Page page(RegistryFriendlyByteBuf b) { return Page.values()[bounded(b.readUnsignedByte(), 0, Page.values().length - 1)]; }
}
