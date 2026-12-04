package com.huntersandgates.history;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.country.CountryModel.Relation;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.life.LifeService;
import com.mojang.logging.LogUtils;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.*;
import net.minecraft.server.MinecraftServer;
import net.solocraft.guild.GuildSavedData;

/** Native source adapters: guild politics never controls raid resolution or national diplomacy. */
public final class NativeGuildPolitics {
    public record PublicRelation(String first, String second, String relation, long cycle, boolean operational) {}
    private record Context(WorldChronicle history, CountryState countries,
                           com.huntersandgates.society.SocietyServicesState services) {}
    private record Scope(GuildPolitics.Pair pair, boolean mayAlly) {}
    private NativeGuildPolitics() {}

    private static Context context(MinecraftServer server, HunterSocietySavedData data) {
        CountryServer.requireThread(server);
        var snapshot = ((ChronicleCarrier)(Object)data).hg$getChronicleSnapshot();
        if (snapshot.status() != ChronicleStorage.Status.CONFIGURED) return null;
        var nativeServices = (SocietyServicesCarrier)(Object)data;
        if (nativeServices.hg$getQuarantinedServices() != null || nativeServices.hg$getServices() == null) return null;
        var countries = CountryServer.data(server);
        if (!countries.healthy() || countries.state().seed() != snapshot.chronicle().seed()) return null;
        return new Context(snapshot.chronicle(), countries.state(), nativeServices.hg$getServices());
    }

    private static boolean activeNpcGuild(MinecraftServer server, HunterSocietySavedData data, Context ctx, UUID id) {
        if (id == null || data.getProfile(id) == null) return false;
        var guild = GuildSavedData.get(server.overworld()).getGuild(id);
        var org = ctx.services().commerce().organizations().organization(id);
        if (guild == null || org == null || org.leaderId() == null) return false;
        // Actual native guild ownership and a currently serving NPC leader must agree.
        if (com.nexshey.huntersociety.economy.GuildTreasuryManager.isPlayerOwned(id, data) ||
                (guild.ownerUUID != null && (data.getPlayerProfile(guild.ownerUUID) != null ||
                        server.getPlayerList().getPlayer(guild.ownerUUID) != null))) return false;
        var leader = data.getHunterProfile(org.leaderId());
        return leader != null && leader.status == HunterLifeStatus.ACTIVE && !leader.retirementRequested &&
                id.equals(leader.slrGuildId) && guild.hunters.stream().anyMatch(h -> org.leaderId().equals(h.id));
    }

    private static Scope scope(MinecraftServer server, HunterSocietySavedData data, Context ctx, UUID a, UUID b) {
        if (a == null || b == null || a.equals(b) || !activeNpcGuild(server,data,ctx,a) ||
                !activeNpcGuild(server,data,ctx,b)) return null;
        Integer first = ctx.countries().guildCountry(a), second = ctx.countries().guildCountry(b);
        if (first == null || second == null || first < 0 || second < 0 ||
                first >= ctx.countries().config().countryCount() || second >= ctx.countries().config().countryCount()) return null;
        int anchor = a.compareTo(b) < 0 ? first : second;
        UUID region = CivicChronicleSource.countryRegion(ctx.countries().seed(), anchor);
        if (!ctx.history().containsRegion(region)) return null;
        boolean lawful = first.equals(second) || (ctx.countries().relation(first, second) != Relation.CLOSED &&
                ctx.countries().allowsCrossing(first,second,false) && ctx.countries().allowsCrossing(second,first,false));
        return new Scope(new GuildPolitics.Pair(region,a,b), lawful);
    }

    private static void signal(MinecraftServer server, HunterSocietySavedData data, Context ctx, UUID a, UUID b,
                               long cycle, GuildPolitics.Signal signal) {
        if (cycle < ctx.history().startCycle() || cycle > data.getSimulationCycle()) return;
        var scope = scope(server,data,ctx,a,b);
        if (scope == null) return;
        var update = GuildPolitics.observe(ctx.history(), scope.pair(), cycle, signal, scope.mayAlly());
        if (update.changed()) data.setDirty();
        if (update.full() || update.conflict()) {
            ctx.history().noteCaptureFailure(scope.pair().first(),cycle);
            data.setDirty();
        }
    }

    private static boolean disclosed(Context ctx, SocietyHunterProfile p) {
        if (p == null || p.slrGuildId == null || p.status != HunterLifeStatus.ACTIVE) return false;
        var registered = ctx.services().civic().registration(p.hunterId);
        return registered != null && !registered.concealed() && registered.status() == CivicState.LicenseStatus.ACTIVE;
    }

    /** Both members' actual native raid and win counters must advance; bounded distinct guild pairs. */
    public static void sharedSuccess(MinecraftServer server, HunterSocietySavedData data,
            List<SocietyHunterProfile> actual, Map<UUID,LifeService.OutcomeCounters> before, long cycle) {
        try {
            var ctx = context(server,data);
            if (ctx == null) return;
            var guilds = new LinkedHashSet<UUID>();
            for (var p : actual) {
                if (!disclosed(ctx,p)) continue;
                var prior = before.get(p.hunterId);
                if (prior != null && p.raids > prior.raids() && p.wins > prior.wins()) guilds.add(p.slrGuildId);
                if (guilds.size() == 8) break;
            }
            var list = List.copyOf(guilds);
            int count = 0;
            for (int i=0;i<list.size();i++) for (int j=i+1;j<list.size();j++) {
                if (count++ >= 8) return;
                signal(server,data,ctx,list.get(i),list.get(j),cycle,GuildPolitics.Signal.COOPERATION);
            }
        } catch (RuntimeException failure) {
            LogUtils.getLogger().warn("Guild cooperation observation failed; native raid retained", failure);
        }
    }

    /** A committed funded sale between public NPC guild members supplies a cooperation signal. */
    public static void trade(MinecraftServer server, HunterSocietySavedData data, UUID seller, UUID buyer, long cycle) {
        try {
            var ctx = context(server,data); if (ctx == null) return;
            var a = data.getHunterProfile(seller); var b = data.getHunterProfile(buyer);
            if (disclosed(ctx,a) && disclosed(ctx,b)) signal(server,data,ctx,a.slrGuildId,b.slrGuildId,cycle,GuildPolitics.Signal.COOPERATION);
        } catch (RuntimeException failure) {
            LogUtils.getLogger().warn("Guild trade observation failed; settlement retained", failure);
        }
    }

    public static void contest(MinecraftServer server, HunterSocietySavedData data, UUID first, UUID second, long cycle) {
        try {
            var ctx = context(server,data); if (ctx != null)
                signal(server,data,ctx,first,second,cycle,GuildPolitics.Signal.CONTEST);
        } catch (RuntimeException failure) {
            LogUtils.getLogger().warn("Guild competition observation failed; native offer retained", failure);
        }
    }

    public static void challenge(MinecraftServer server, HunterSocietySavedData data, UUID first, UUID second, long cycle) {
        try {
            var ctx = context(server,data); if (ctx == null) return;
            var a = data.getHunterProfile(first); var b = data.getHunterProfile(second);
            if (disclosed(ctx,a) && disclosed(ctx,b)) signal(server,data,ctx,a.slrGuildId,b.slrGuildId,cycle,GuildPolitics.Signal.CONTEST);
        } catch (RuntimeException failure) {
            LogUtils.getLogger().warn("Guild challenge observation failed; native competition retained", failure);
        }
    }

    /** A lawful existing pact influences only autonomous office offers, never player recruitment or emergencies. */
    public static boolean allied(MinecraftServer server, HunterSocietySavedData data, UUID a, UUID b) {
        try {
            var ctx = context(server,data); if (ctx == null) return false;
            var scope = scope(server,data,ctx,a,b);
            return scope != null && scope.mayAlly() && GuildPolitics.current(ctx.history(),scope.pair()) == GuildPolitics.Relation.ALLIED;
        } catch (RuntimeException unavailable) { return false; }
    }

    public static List<PublicRelation> publicRelations(MinecraftServer server) {
        var data = SocietyServices.nativeData(server);
        var ctx = context(server,data); if (ctx == null) return List.of();
        var guilds = GuildSavedData.get(server.overworld());
        var result = new ArrayList<PublicRelation>();
        for (var decision : GuildPolitics.recent(ctx.history(),128)) {
            var a = guilds.getGuild(decision.pair().first()); var b = guilds.getGuild(decision.pair().second());
            if (a == null || b == null) continue;
            var scope = scope(server,data,ctx,a.id,b.id);
            boolean operational = scope != null && scope.pair().equals(decision.pair()) &&
                    (decision.relation() != GuildPolitics.Relation.ALLIED || scope.mayAlly());
            result.add(new PublicRelation(a.name,b.name,decision.relation().name(),decision.cycle(),operational));
            if (result.size() == 32) break;
        }
        return List.copyOf(result);
    }
}
