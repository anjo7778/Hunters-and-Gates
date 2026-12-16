package com.huntersandgates.society.commerce;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/** Stable NPC leadership and paid regional offices; native guilds and treasuries remain authoritative. */
public final class OrganizationsState {
    public static final int MAX_GUILDS=512;
    public static final int MAX_BRANCHES=3;
    public static final int MAX_OWNED_OFFERS=256;

    public static final class Organization {
        public final UUID guildId;
        UUID observedOwner;
        UUID leader;
        UUID challenger;
        long lastCycle=-1;
        long leaderSince=-1;
        long lastChallenge=-1;
        long resolveChallenge=-1;
        String outcome="Native leadership";
        GuildFiscalRecovery fiscal=GuildFiscalRecovery.initial();
        private GuildRaidMandate raidMandate;
        private UUID manualRaidRevision;
        final LinkedHashMap<Integer,Branch> branches=new LinkedHashMap<>();
        Organization(UUID guildId){this.guildId=Objects.requireNonNull(guildId);}
        public UUID leaderId(){return leader;}
        public UUID challengerId(){return challenger;}
        public long lastCycle(){return lastCycle;}
        public String outcome(){return outcome;}
        public GuildFiscalRecovery fiscal(){return fiscal;}
        public GuildRaidMandate raidMandate(){return raidMandate;}

        /** Null only for an untouched or legacy manual policy. A revocation invalidates old grant requests. */
        public UUID raidPolicyRevision() {
            return raidMandate == null ? manualRaidRevision : raidMandate.id();
        }

        boolean replaceRaidMandate(UUID expected, GuildRaidMandate next) {
            if (!Objects.equals(expected, raidPolicyRevision())) return false;
            if (next == null) {
                if (raidMandate == null) return false;
                revokeRaidMandate();
            } else {
                if (!guildId.equals(next.guild()) || !next.owner().equals(observedOwner)
                        || next.id().equals(expected)) return false;
                raidMandate = next;
                manualRaidRevision = null;
            }
            return true;
        }

        /** A mandate belongs to one owner's vice master, never to a successor's new office.
         * Only a confirmed death identifies a deceased deputy. Missing profiles are inconclusive. */
        boolean reconcileRaidMandate(UUID currentOwner, UUID deceased) {
            if (raidMandate == null) return false;
            if (raidMandate.owner().equals(currentOwner) && !raidMandate.deputy().equals(leader)
                    && !raidMandate.deputy().equals(deceased)) return false;
            revokeRaidMandate();
            return true;
        }

        /** A confirmed demotion or new term ends the old grant, including on a same-day retry. */
        boolean reconcileRaidOffice(UUID member, boolean viceMaster, long joined, long promoted, long cycle) {
            if (raidMandate == null || !raidMandate.deputy().equals(member)) return false;
            long issued = raidMandate.issued();
            if (cycle < issued || joined > cycle || promoted > cycle) return false;
            if (viceMaster && joined <= issued && promoted <= issued) return false;
            revokeRaidMandate();
            return true;
        }

        void revokeRaidMandate() {
            raidMandate = null;
            manualRaidRevision = UUID.randomUUID();
        }
        public List<Branch> branches(){return List.copyOf(branches.values());}
    }
    public static final class Branch {
        public final int country;
        public final long openedCycle;
        long lastWorkCycle;
        long lastOfferCycle=-1;
        int candidateCursor;
        UUID offer;
        boolean funded=true;
        String outcome="Office opened";
        Branch(int country,long cycle){
            if(country<0||country>31||cycle<0)throw new IllegalArgumentException("Invalid regional office");
            this.country=country;this.openedCycle=cycle;this.lastWorkCycle=cycle;
        }
        public long lastWorkCycle(){return lastWorkCycle;}
        public UUID offerId(){return offer;}
        public boolean funded(){return funded;}
        public String outcome(){return outcome;}
    }

    final LinkedHashMap<UUID,Organization> organizations=new LinkedHashMap<>();
    final ArrayList<UUID> pending=new ArrayList<>();
    final ArrayList<UUID> ownedOffers=new ArrayList<>();
    long pendingCycle=-1;
    int cursor;
    // The prefix holds deferred guilds, the suffix is the remainder of the daily pass.
    // Finish that pass before retrying. A later cycle rebuilds the queue without back-billing.
    UUID nextGuild(long cycle) {
        if (cursor < pending.size()) return pending.get(cursor);
        return cycle == pendingCycle && !pending.isEmpty() ? pending.getFirst() : null;
    }

    boolean finishGuild(boolean deferred) {
        if (cursor < pending.size()) {
            if (deferred) cursor++;
            else pending.remove(cursor);
        } else if (!deferred) {
            pending.removeFirst();
            cursor--;
        } else {
            if (pending.size() == 1) return false;
            pending.add(pending.removeFirst());
        }
        return true;
    }

    public Organization organization(UUID guildId){return organizations.get(guildId);}
    public List<Organization> organizations(){return List.copyOf(organizations.values());}

    /** Resolve an NPC identity for current civic and economic decisions. Never elect a successor on read. */
    static UUID currentLeader(Organization org, UUID owner, String name, Map<UUID,String> living) {
        if (owner == null) return null;
        if (org != null) {
            if (!owner.equals(org.observedOwner)) return null;
            if (org.leader != null || org.lastCycle >= 0)
                return org.leader != null && living.containsKey(org.leader) ? org.leader : null;
        }
        // Before reconciliation, a native founding name must identify exactly one living member.
        if (name == null || name.isBlank()) return null;
        UUID founding = null;
        for (var member : living.entrySet()) {
            if (!name.equals(member.getValue())) continue;
            if (founding != null) return null;
            founding = member.getKey();
        }
        return founding;
    }

    CompoundTag toTag(){
        CompoundTag root=new CompoundTag();root.putInt("schema",1);root.putLong("pending_cycle",pendingCycle);root.putInt("cursor",cursor);
        root.put("pending",ids(pending));root.put("owned_offers",ids(ownedOffers));ListTag rows=new ListTag();
        for(Organization organization:organizations.values()){
            CompoundTag row=new CompoundTag();row.putUUID("guild",organization.guildId);optional(row,"owner",organization.observedOwner);
            optional(row,"leader",organization.leader);optional(row,"challenger",organization.challenger);
            row.putLong("last_cycle",organization.lastCycle);row.putLong("leader_since",organization.leaderSince);
            row.putLong("last_challenge",organization.lastChallenge);row.putLong("resolve",organization.resolveChallenge);row.putString("outcome",organization.outcome);
            CompoundTag fiscal=new CompoundTag();fiscal.putString("stage",organization.fiscal.stage().name());
            fiscal.putLong("observed",organization.fiscal.observedCycle());
            fiscal.putInt("shortfall",organization.fiscal.shortfallDays());fiscal.putInt("recovery",organization.fiscal.recoveryDays());
            row.put("fiscal_recovery",fiscal);
            if (organization.raidMandate != null) row.put("raid_mandate", organization.raidMandate.save());
            else optional(row, "manual_raid_revision", organization.manualRaidRevision);
            ListTag branches=new ListTag();for(Branch branch:organization.branches.values()){
                CompoundTag tag=new CompoundTag();tag.putInt("country",branch.country);tag.putLong("opened",branch.openedCycle);
                tag.putLong("last_work",branch.lastWorkCycle);tag.putLong("last_offer",branch.lastOfferCycle);tag.putInt("candidate_cursor",branch.candidateCursor);
                optional(tag,"offer",branch.offer);tag.putBoolean("funded",branch.funded);tag.putString("outcome",branch.outcome);branches.add(tag);
            }row.put("branches",branches);rows.add(row);
        }root.put("organizations",rows);return root;
    }
    static OrganizationsState fromTag(CompoundTag root){
        if(!root.contains("schema",Tag.TAG_INT)||root.getInt("schema")!=1)throw new IllegalArgumentException("Unknown organization schema");
        OrganizationsState state=new OrganizationsState();state.pendingCycle=number(root,"pending_cycle",-1);
        readIds(root,"pending",MAX_GUILDS,state.pending);readIds(root,"owned_offers",MAX_OWNED_OFFERS,state.ownedOffers);
        state.cursor=integer(root,"cursor",0,state.pending.size());
        for(Tag value:list(root,"organizations",MAX_GUILDS)){
            CompoundTag row=(CompoundTag)value;Organization org=new Organization(id(row,"guild"));org.observedOwner=optional(row,"owner");
            org.leader=optional(row,"leader");org.challenger=optional(row,"challenger");org.lastCycle=number(row,"last_cycle",-1);
            org.leaderSince=number(row,"leader_since",-1);org.lastChallenge=number(row,"last_challenge",-1);org.resolveChallenge=number(row,"resolve",-1);
            org.outcome=string(row,"outcome");
            org.manualRaidRevision = optional(row, "manual_raid_revision");
            if (org.manualRaidRevision != null && row.contains("raid_mandate"))
                throw new IllegalArgumentException("Conflicting raid instructions");
            if (row.contains("raid_mandate"))
                org.raidMandate = GuildRaidMandate.load(row.getCompound("raid_mandate"), org.guildId, org.observedOwner);
            if(row.contains("fiscal_recovery")){
                if(!(row.get("fiscal_recovery") instanceof CompoundTag fiscal)
                        ||!fiscal.getAllKeys().equals(java.util.Set.of("stage","observed","shortfall","recovery")))
                    throw new IllegalArgumentException("Invalid guild recovery record");
                org.fiscal=new GuildFiscalRecovery(GuildFiscalRecovery.Stage.valueOf(string(fiscal,"stage")),
                        number(fiscal,"observed",-1),integer(fiscal,"shortfall",0,GuildFiscalRecovery.CONFIRM_DAYS),
                        integer(fiscal,"recovery",0,GuildFiscalRecovery.CONFIRM_DAYS-1));
                if(org.fiscal.observedCycle()>org.lastCycle)throw new IllegalArgumentException("Guild recovery predates reconciliation");
            }
            if((org.challenger==null)!=(org.resolveChallenge==-1)||Objects.equals(org.challenger,org.leader)&&org.challenger!=null)
                throw new IllegalArgumentException("Invalid leadership dispute");
            for(Tag entry:list(row,"branches",MAX_BRANCHES)){
                CompoundTag tag=(CompoundTag)entry;Branch branch=new Branch(integer(tag,"country",0,31),number(tag,"opened",0));
                branch.lastWorkCycle=number(tag,"last_work",branch.openedCycle);branch.lastOfferCycle=number(tag,"last_offer",-1);
                branch.candidateCursor=integer(tag,"candidate_cursor",0,CommerceState.MAX_ACTORS);branch.offer=optional(tag,"offer");
                if(!tag.contains("funded",Tag.TAG_BYTE)||(tag.getByte("funded")!=0&&tag.getByte("funded")!=1))throw new IllegalArgumentException("Invalid office funding flag");
                branch.funded=tag.getBoolean("funded");branch.outcome=string(tag,"outcome");
                if(branch.offer!=null&&!state.ownedOffers.contains(branch.offer))throw new IllegalArgumentException("Office references an unowned offer");
                if(org.branches.putIfAbsent(branch.country,branch)!=null)throw new IllegalArgumentException("Duplicate regional office");
            }
            if(state.organizations.putIfAbsent(org.guildId,org)!=null)throw new IllegalArgumentException("Duplicate guild organization");
        }return state;
    }
    private static void optional(CompoundTag tag,String key,UUID id){if(id!=null)tag.putUUID(key,id);}
    private static UUID optional(CompoundTag tag,String key){return tag.contains(key)?id(tag,key):null;}
    private static UUID id(CompoundTag tag,String key){if(!tag.hasUUID(key))throw new IllegalArgumentException("Invalid organization identity");return tag.getUUID(key);}
    private static long number(CompoundTag tag,String key,long minimum){if(!tag.contains(key,Tag.TAG_LONG)||tag.getLong(key)<minimum)throw new IllegalArgumentException("Invalid organization cycle");return tag.getLong(key);}
    private static int integer(CompoundTag tag,String key,int min,int max){if(!tag.contains(key,Tag.TAG_INT)||tag.getInt(key)<min||tag.getInt(key)>max)throw new IllegalArgumentException("Invalid organization count");return tag.getInt(key);}
    private static String string(CompoundTag tag,String key){if(!tag.contains(key,Tag.TAG_STRING)||tag.getString(key).length()>160)throw new IllegalArgumentException("Invalid organization text");return tag.getString(key);}
    private static ListTag list(CompoundTag tag,String key,int max){if(!(tag.get(key)instanceof ListTag values)||values.size()>max||!values.isEmpty()&&values.getElementType()!=Tag.TAG_COMPOUND)throw new IllegalArgumentException("Invalid organization records");return values;}
    private static ListTag ids(List<UUID> ids){ListTag values=new ListTag();for(UUID id:ids){CompoundTag tag=new CompoundTag();tag.putUUID("id",id);values.add(tag);}return values;}
    private static void readIds(CompoundTag tag,String key,int max,List<UUID> target){for(Tag value:list(tag,key,max)){UUID id=id((CompoundTag)value,"id");if(target.contains(id))throw new IllegalArgumentException("Duplicate organization queue identity");target.add(id);}}
}
