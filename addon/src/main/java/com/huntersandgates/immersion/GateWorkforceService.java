package com.huntersandgates.immersion;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.civic.CivicService;
import com.huntersandgates.society.gate.GateAccessService;
import com.huntersandgates.society.commerce.CommerceService;
import com.nexshey.huntersociety.data.GateMiningOperation;
import com.nexshey.huntersociety.economy.GuildTreasuryManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import com.huntersandgates.society.life.LifeState;
import com.nexshey.huntersociety.compat.DungeonExpansionCompatibility;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.gate.GateEntryManager;
import com.nexshey.huntersociety.gate.GateOperationsManager;
import com.nexshey.huntersociety.guild.GuildStorageManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.solocraft.entity.HunterEntity;
import net.solocraft.guild.GuildData;
import net.solocraft.guild.GuildGateHelper;
import net.solocraft.guild.GuildSavedData;

/**
 * Nearby workforce interactions, not another mining or inventory owner.
 * The caller must first establish the available public native worker/body.
 * All material movement stays with the existing native guild operation.
 */
public final class GateWorkforceService {
    private GateWorkforceService() {}

    private record Context(GuildData guild, GuildSavedData guilds, GateScannerService.Measurement gate) {}

    /** Uses the pinned native mining ledger and guild warehouse; never creates
     * an extraction event, changes the native crew, or runs another mining tick. */
    static void collectAutonomous(MinecraftServer server,HunterSocietySavedData data,SocietyServicesState services,
                                  SocietyHunterProfile profile,HunterEntity body,int country,long cycle){
        if(server==null||!server.isSameThread()||data==null||profile==null||body==null
                ||profile.canonical||cycle<0||cycle!=data.getSimulationCycle()
                ||!services.life().canRecordProfessionalWork(profile.hunterId,cycle)
                ||ProfessionDutyService.publicDuty(services,profile.hunterId)!=ProfessionDutyService.Duty.PORTER
                ||profile.slrGuildId==null||CommerceService.securityReserved(profile.hunterId)
                ||!CivicService.authorizeHunter(server,profile))return;
        var journey=services.cityLife().hunterJourney(profile.hunterId);
        if(journey!=null&&!journey.terminal())return;
        var guilds=GuildSavedData.get(server.overworld());
        var guild=guilds.getGuild(profile.slrGuildId);
        if(!autonomousGuild(server,data,guild)||guild.hunters.stream().noneMatch(h->h!=null&&profile.hunterId.equals(h.id)))return;
        var countries=CountryServer.data(server);
        if(!countries.healthy()||!java.util.Objects.equals(countries.state().guildCountry(guild.id),country))return;
        var measurement=GateScannerService.forInspector(body,countries.state(),country);
        if(measurement==null)return;
        var gate=measurement.gate();
        if(!GateAccessService.autonomousAccess(server,gate)||GateEntryManager.isOccupied(gate)
                ||GuildGateHelper.isGateInteracted(gate)||gate.getPersistentData().getBoolean("hs_gate_entry_pending"))return;
        GateMiningOperation operation=data.getGateMiningOperation(gate.getUUID());
        if(operation==null||!guild.id.equals(operation.guildId)||operation.stored<=0
                ||operation.gateRank!=measurement.threat()||!GateOperationsManager.isOwnedBy(gate,guild))return;
        // The body, live native guild, claim and warehouse are all revalidated
        // on the owning server thread. The native operation remains the source.
        int moved=transferStored(server,data,guild,operation);
        if(moved>0){
            if(!services.life().recordProfessionalWork(profile.hunterId,cycle))
                throw new IllegalStateException("Native porter work receipt changed during collection");
            data.setDirty();
        }
    }

    private static boolean autonomousGuild(MinecraftServer server,HunterSocietySavedData data,GuildData guild){
        return guild!=null&&data.getProfile(guild.id)!=null&&!GuildTreasuryManager.isPlayerOwned(guild.id,data)
                &&(guild.ownerUUID==null||data.getPlayerProfile(guild.ownerUUID)==null
                    &&server.getPlayerList().getPlayer(guild.ownerUUID)==null);
    }

    /** One bounded stack from previously extracted native crystals. The native
     * storage count is measured before and after, rather than guessing the
     * meaning of the upstream insert return value. */
    private static int transferStored(MinecraftServer server,HunterSocietySavedData data,GuildData guild,GateMiningOperation operation){
        if(!server.isSameThread()||!autonomousGuild(server,data,guild)||operation==null
                ||data.getGateMiningOperation(operation.gateId)!=operation||!guild.id.equals(operation.guildId)
                ||operation.stored<=0)return 0;
        var crystal=GuildStorageManager.crystalForRank(operation.gateRank);
        if(crystal==Items.AIR)return 0;
        ItemStack stack=new ItemStack(crystal);
        int count=Math.min(operation.stored,Math.min(64,stack.getMaxStackSize()));
        if(count<=0)return 0;
        stack.setCount(count);
        int rank=GuildStorageManager.crystalRank(stack);
        if(rank<1)return 0;
        int before=GuildStorageManager.countCrystals(server,guild,rank);
        if(before<0||before>Integer.MAX_VALUE-count)return 0;
        GuildStorageManager.insert(server,guild,stack);
        int after=GuildStorageManager.countCrystals(server,guild,rank);
        long accepted=(long)after-before;
        if(accepted<0||accepted>count)throw new IllegalStateException("Unexpected native crystal storage delta");
        if(accepted>0){
            operation.stored-=(int)accepted;
            data.setDirty();
            GuildSavedData.get(server.overworld()).markDirty();
        }
        return (int)accepted;
    }

    private static Context localOperation(ServerPlayer viewer, HunterSocietySavedData data,
                                          SocietyHunterProfile profile, HunterEntity body, int country) {
        if (profile == null || profile.slrGuildId == null) return null;
        var server = viewer.getServer();
        var guilds = GuildSavedData.get(server.overworld());
        var guild = guilds.getGuild(profile.slrGuildId);
        var viewerGuild = guilds.getGuildForPlayer(viewer.getUUID());
        // Real membership in both native owners is required. Entry permission,
        // rank, world ownership and a career alone are not mining authority.
        if (guild == null || viewerGuild == null || !guild.id.equals(viewerGuild.id)
                || !guild.canOperate(viewer.getUUID())
                || guild.hunters.stream().noneMatch(h -> h != null && profile.hunterId.equals(h.id)))
            return null;
        var countries = CountryServer.data(server);
        if (!countries.healthy()) return null;
        var measurement = GateScannerService.forInspector(body, countries.state(), country);
        if (measurement == null || viewer.distanceToSqr(measurement.gate()) > 16 * 16
                || !viewer.hasLineOfSight(measurement.gate())) return null;
        var gate = measurement.gate();
        var operation = data.getGateMiningOperation(gate.getUUID());
        if (operation == null || !guild.id.equals(operation.guildId)
                || !GateOperationsManager.isOwnedBy(gate, guild)) return null;
        return new Context(guild,guilds,measurement);
    }

    static ProfessionDutyService.Result interact(ServerPlayer viewer, HunterSocietySavedData data,
                                                 SocietyServicesState services, SocietyHunterProfile profile,
                                                 HunterEntity body, int country, boolean collect) {
        var person = services.life().person(profile.hunterId);
        if (person == null || !person.active() || person.dead()) return no("This worker is unavailable.");
        var career = person.career();
        if (!isResourceCareer(career) || collect && career != LifeState.Career.PORTER)
            return no("This profession cannot perform that resource service.");
        var context = localOperation(viewer,data,profile,body,country);
        if (context == null) return no("Meet your own guild's available resource worker at a nearby Gate with a current native mining claim. The guild's operating authority is required.");
        var gate = context.gate().gate();
        int rank = context.gate().threat();
        var crystal = GuildStorageManager.crystalForRank(rank);
        if (crystal == Items.AIR) return no("The native crystal type could not be verified.");
        boolean occupied = GateEntryManager.isOccupied(gate)
                || GuildGateHelper.isGateInteracted(gate)
                || gate.getPersistentData().getBoolean("hs_gate_entry_pending");

        if (collect) {
            // No invented porter inventory, item copies or reward. The authenticated
            // guild operator invokes the exact existing native crystal collection action.
            // Do not invoke even that action while a raid is active/pending.
            if (occupied) return no("The Gate has an active or pending raid. Resource collection is deferred.");
            var before = data.getGateMiningOperation(gate.getUUID());
            if (before == null || !context.guild().id.equals(before.guildId))
                return no("The current mining operation is no longer available.");
            var snapshot = before.save().copy();
            GateOperationsManager.collectCrystals(viewer,context.guild(),gate.getUUID().toString(),context.guilds());
            var after = data.getGateMiningOperation(gate.getUUID());
            boolean changed = after != null && context.guild().id.equals(after.guildId)
                    && !snapshot.equals(after.save());
            return new ProfessionDutyService.Result(changed, changed
                    ? "The native collection request changed the Gate operation. Check the native guild storage for the result."
                    : "Native collection was requested, but no Gate operation change was observed. No extra materials were created.");
        }

        String role = ImmersionCareers.publicLabel(career);
        String nativeCrystal = crystal.getDescription().getString();
        // Base table values are estimates, never the current remaining stock.
        var current = data.getGateMiningOperation(gate.getUUID());
        if(current==null||!context.guild().id.equals(current.guildId))return no("The native claim is no longer available.");
        String message = role + " · native guild claim verified. "
                + (occupied ? "An active or pending raid prevents new collection here. " : "No active or pending raid was observed. ")
                + "Native Gate crystal: " + nativeCrystal + ". "
                + "Remaining reserve: "+current.reserve+"; extracted stock awaiting collection: "+current.stored+". ";
        if (career == LifeState.Career.MATERIAL_COLLECTOR)
            message += "Monster drops require actual secured encounters; this mining claim does not create essence stones.";
        else if (career == LifeState.Career.GATE_MINER)
            message += "Native base reserve: " + GateOperationsManager.reserveForRank(rank)
                    + " (not remaining stock). Extraction and operating costs stay in the native mining system.";
        else
            message += "An authorized operator may request native crystal collection through this porter.";
        return new ProfessionDutyService.Result(true,message);
    }

    static boolean isResourceCareer(LifeState.Career career) {
        return career == LifeState.Career.GATE_MINER || career == LifeState.Career.MATERIAL_COLLECTOR
                || career == LifeState.Career.PORTER;
    }

    private static ProfessionDutyService.Result no(String message) {
        return new ProfessionDutyService.Result(false,message);
    }
}
