package com.huntersandgates.policy;

import com.huntersandgates.monarch.MonarchEncounters;
import com.huntersandgates.platform.PowerCatalog;
import com.mojang.logging.LogUtils;
import java.util.HashSet;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;

/** One overworld policy and ownership index for all dimensions and offline characters. */
public final class PowerPolicySavedData extends SavedData {
    public static final String NAME = "huntersgates_world_powers";
    static final int SCHEMA = 1;
    private PowerPolicy policy;
    private int sharedProgressionVersion;
    private int sansRangedVersion;
    private java.util.UUID judgmentCandidate;
    private CompoundTag originalFields;
    private final java.util.Map<PowerHolder,CompoundTag> originalHolderFields = new java.util.HashMap<>();
    private final PowerOwnership ownership = new PowerOwnership();
    private long revision;
    private boolean legacyUniqueBlocked;
    private CompoundTag quarantined;
    private boolean unreadableFile;
    private AuthorityLedger authority = AuthorityLedger.empty();
    private static final String INDEPENDENT="independent_monarch_evidence_v1";
    private final java.util.Map<String,MonarchEncounters> encounters=new java.util.TreeMap<>();
    private static String pathKey(java.util.UUID owner,String path){return owner+"/"+path;}
    private void readEncounters(CompoundTag saved){
        if(!saved.contains(INDEPENDENT))return;
        require(saved,INDEPENDENT,Tag.TAG_COMPOUND);
        var rows=saved.getCompound(INDEPENDENT);
        if(sharedProgressionVersion!=1||rows.isEmpty()||rows.size()>PowerOwnership.MAX_HOLDERS)
            throw new IllegalArgumentException("Invalid independent records");
        var registrations=new HashSet<java.util.UUID>();
        for(var name:rows.getAllKeys()){
            var row=MonarchEncounters.load(rows.getCompound(name));
            if(!pathKey(row.owner(),row.monarch()).equals(name)||!registrations.add(row.registration()))
                throw new IllegalArgumentException("Foreign or duplicate independent registration");
            encounters.put(name,row);
        }
    }
    MonarchEncounters encounters(java.util.UUID owner,String id){
        return healthy()&&sharedProgressionVersion==1?encounters.get(pathKey(owner,id)):null;
    }
    boolean roomForPath(java.util.UUID owner,String id){
        return healthy()&&sharedProgressionVersion==1&&revision<Long.MAX_VALUE
                &&(encounters.size()<PowerOwnership.MAX_HOLDERS||encounters(owner,id)!=null);
    }
    void registerPath(java.util.UUID owner,String id){
        if(!roomForPath(owner,id))throw new IllegalStateException("Independent record is not writable");
        if(encounters(owner,id)!=null)return; // A re-selection never resets earned or spent history.
        writable();
        var row=new MonarchEncounters(owner,id,java.util.UUID.randomUUID(),java.util.List.of(),java.util.List.of(),java.util.List.of());
        encounters.put(pathKey(owner,id),row);setDirty();
    }
    void recordEncounter(java.util.UUID owner,String id,MonarchEncounters.Event event,java.util.UUID source){
        var before=encounters(owner,id);
        if(before==null||revision==Long.MAX_VALUE)return;
        var after=before.record(event,source);
        if(before==after)return;
        writable();encounters.put(pathKey(owner,id),after);setDirty();
    }
    private boolean authorityPresent;

    public PowerPolicySavedData(PowerPolicy policy, boolean legacyUniqueBlocked) {
        this.policy = policy;
        this.legacyUniqueBlocked = legacyUniqueBlocked;
        setDirty();
    }

    /** Only the authenticated absent-file, new Alpha 2 world path may create this metadata. */
    static PowerPolicySavedData newAlpha2Policy(PowerPolicy policy) {
        var data = new PowerPolicySavedData(policy, false);
        data.sharedProgressionVersion = com.huntersandgates.progression.SharedProgressionWorldPolicy.VERSION;
        data.sansRangedVersion = com.huntersandgates.families.sans.ranged.RangedWorldVersion.VERSION;
        return data;
    }

    /** Called only after the native storage lookup found no existing checkpoint.
     * A confirmed creation choice wins even when it explicitly selects legacy
     * rules. Authenticated fresh Alpha 2 defaults alone select the revised mode. */
    static PowerPolicySavedData newWorldPolicy(boolean fresh,boolean authenticatedAlpha2,
                                               java.util.Optional<PowerPolicy> creation) {
        boolean alpha2=fresh&&authenticatedAlpha2;
        var defaults=PowerPolicy.defaults();
        var initial=fresh&&creation.isPresent()?PowerPolicyServer.validate(creation.orElseThrow())
                :alpha2?defaults.withMonarchs(com.huntersandgates.monarch.MonarchRules.recommended()):defaults;
        return alpha2?newAlpha2Policy(initial):new PowerPolicySavedData(initial,!fresh);
    }

    /** Only the absent-file creation path binds a candidate. A matching
     * selection authorizes evaluation, never a job, mastery or a reward. */
    static PowerPolicySavedData newWorldPolicy(boolean fresh, boolean authenticatedAlpha2,
            java.util.Optional<PowerPolicy> creation, java.util.UUID owner, String dedicatedPlayer) {
        var data = newWorldPolicy(fresh, authenticatedAlpha2, creation);
        if (!fresh || !authenticatedAlpha2) return data;
        if (owner == null && creation.isEmpty() && !dedicatedPlayer.isBlank()) {
            var player = java.util.UUID.fromString(dedicatedPlayer);
            if (!player.toString().equalsIgnoreCase(dedicatedPlayer))
                throw new IllegalArgumentException("Expected a canonical Judgment player UUID");
            var base = data.policy;
            data.policy = PowerPolicyServer.validate(new PowerPolicy(base.families(), base.playerPools(),
                    base.npcPools(), base.npcMastery(), new PowerPolicy.PlayerStart(
                    PowerPolicy.StartMode.FAMILY, PowerPolicy.Rarity.RESTRICTED, "sans"), base.monarchs()));
            owner = player;
        }
        var start = data.policy.playerStart();
        if (start.mode() == PowerPolicy.StartMode.FAMILY && "sans".equals(start.familyId()))
            data.judgmentCandidate = owner;
        return data;
    }

    boolean judgmentSelected(PowerHolder holder) {
        return healthy() && judgmentWorld() && !holder.npc() && holder.id().equals(judgmentCandidate);
    }

    public PowerPolicy policy() { return policy; }
    public int sharedProgressionVersion() { return sharedProgressionVersion; }
    /** Metadata only; every actor still needs completed native custody and migration. */
    public int sansRangedVersion() { return sansRangedVersion; }
    public long revision() { return revision; }
    public boolean healthy() { return quarantined == null && !unreadableFile; }
    public boolean legacyUniqueBlocked() { return legacyUniqueBlocked; }
    PowerOwnership ownership() { return ownership; }
    public AuthorityLedger authority() { return authority; }

    /** Trusted world-owner CAS only. The server facade owns native durability and physical transaction recovery. */
    boolean changeAuthority(long expectedWorldRevision, AuthorityLedger expected, AuthorityLedger next) {
        writable();
        if (expectedWorldRevision != revision || expected != authority) return false;
        if (next == expected) return false;
        if (next == null || expected.revision() == Long.MAX_VALUE || next.revision() != expected.revision() + 1)
            throw new IllegalArgumentException("Authority mutation must advance its exact current ledger once");
        if (!expected.preservesLastJudgmentHistory(next))
            throw new IllegalArgumentException("Generic Authority mutation cannot publish encounter inheritance");
        authority = next; authorityPresent = true; changed(); return true;
    }

    /** The opaque private encounter capability is the input; no proposed ledger
     * or caller-created certificate is accepted by this separate native path. */
    boolean changeLastJudgment(long expectedWorldRevision, AuthorityLedger expected,
            com.huntersandgates.families.sans.ranged.RangedLastJudgmentTrial.NativeChange change) {
        writable();
        if (expectedWorldRevision != revision || expected != authority || change == null
                || !change.authenticates(change.server(), expected)) return false;
        var next = expected.advanceLastJudgment(change);
        authority = next; authorityPresent = true; changed(); return true;
    }
    boolean changeJudgmentCompletion(long expectedWorldRevision, AuthorityLedger expected,
            com.huntersandgates.families.sans.ranged.RangedCompletionAchievements.NativeChange change) {
        writable();
        if (expectedWorldRevision != revision || expected != authority || change == null
                || !change.authenticates(change.server(), expected)) return false;
        authority = expected.advanceJudgmentCompletion(change); authorityPresent = true; changed(); return true;
    }
    boolean changeJudgmentAscension(long expectedWorldRevision, AuthorityLedger expected,
            com.huntersandgates.families.sans.ranged.RangedAscensionTrials.NativeChange change) {
        writable();
        if (expectedWorldRevision != revision || expected != authority || change == null
                || !change.authenticates(change.server(), expected)) return false;
        authority = expected.advanceJudgmentAscension(change); authorityPresent = true; changed(); return true;
    }

    boolean changeMonarchJourney(long expectedWorldRevision, AuthorityLedger expected,
            com.huntersandgates.monarch.MonarchAuthorityTrials.NativeChange change) {
        writable();
        if (expectedWorldRevision != revision || expected != authority || change == null
                || !change.authenticates(change.server(),expected)) return false;
        authority = expected.advanceMonarchJourney(change); authorityPresent = true; changed(); return true;
    }

    void changePolicy(PowerPolicy next) {
        writable();
        policy = next;
        changed();
    }
    void reconcileCatalog() {
        if (!healthy()) return;
        var merged = policy.withCatalogDefaults(PowerCatalog.get());
        if (!merged.equals(policy)) changePolicy(merged);
    }
    boolean observe(PowerHolder holder, String family) {
        if (ownership.families(holder).contains(family)) return false;
        writable();
        if (!ownership.observe(holder, family)) return false;
        changed(); return true;
    }
    // The initial evaluation and each distinct encounter live on the original
    // holder. Neither a player attachment nor a trial payout creates a receipt.
    java.util.UUID judgmentReceipt(PowerHolder holder) {
        var row = originalHolderFields.get(holder);
        return healthy() && !holder.npc() && judgmentWorld() && row != null
                && ownership.families(holder).contains("sans") && row.hasUUID("judgment_initial")
                ? row.getUUID("judgment_initial") : null;
    }
    private boolean judgmentWorld() {
        return sansRangedVersion == com.huntersandgates.families.sans.ranged.RangedWorldVersion.VERSION
                && sharedProgressionVersion == com.huntersandgates.progression.SharedProgressionWorldPolicy.VERSION;
    }
    boolean canRegisterJudgment(PowerHolder holder) {
        return judgmentSelected(holder) && !legacyUniqueBlocked && revision<Long.MAX_VALUE
                && !ownership.hasHolder(holder) && !originalHolderFields.containsKey(holder)
                && ownership.uniqueAvailable(holder, "sans");
    }
    boolean recordJudgment(PowerHolder holder, java.util.UUID receipt) {
        if (!validAssociation(holder.id(),receipt) || !canRegisterJudgment(holder)) return false;
        writable();
        var row = new CompoundTag();
        row.putUUID("judgment_initial", receipt);
        if (!ownership.observe(holder, "sans")) return false;
        originalHolderFields.put(holder, row);
        changed();
        return true;
    }
    CompoundTag judgmentHistory(PowerHolder holder) {
        return judgmentReceipt(holder) == null ? new CompoundTag()
                : originalHolderFields.get(holder).getCompound("judgment_history").copy();
    }
    static int judgmentLimit(String kind) {
        return switch (kind) {
            case "gates" -> 210;
            case "apex" -> 70;
            case "karma", "elite" -> 64;
            case "mastery_1", "mastery_2", "mastery_3", "mastery_4", "mastery_5" -> 1;
            default -> 0;
        };
    }
    boolean witnessJudgment(PowerHolder holder, java.util.UUID receipt, String kind, java.util.UUID source) {
        if (receipt == null || !receipt.equals(judgmentReceipt(holder)) || kind == null || source == null) return false;
        var row = originalHolderFields.get(holder);
        var history = row.getCompound("judgment_history");
        var entries = history.getCompound(kind);
        String key = source.toString();
        if (entries.size() >= judgmentLimit(kind) || entries.contains(key)
                || !distinctSource(history,holder.id(),receipt,kind,source)) return false;
        writable();
        entries.putUUID(key, receipt);
        history.put(kind, entries);
        row.put("judgment_history", history);
        // Encounter evidence is outside policy editing and XP settlement.
        setDirty();
        return true;
    }
    private static boolean validAssociation(java.util.UUID owner,java.util.UUID receipt) {
        return owner!=null && receipt!=null && !owner.equals(receipt)
                && !owner.equals(new java.util.UUID(0,0)) && !receipt.equals(new java.util.UUID(0,0));
    }
    // Mastery uses event IDs and Gates use their own encounter IDs. Only a
    // karma mark and one lethal outcome may describe the same original mob.
    private static boolean distinctSource(CompoundTag history,java.util.UUID owner,java.util.UUID receipt,
                                          String kind,java.util.UUID source) {
        if(source.equals(owner)||source.equals(receipt)||source.equals(new java.util.UUID(0,0)))return false;
        String key=source.toString();
        for(String other:history.getAllKeys()){
            if(kind.equals(other)||!history.getCompound(other).contains(key))continue;
            if(kind.equals("karma")&&(other.equals("elite")||other.equals("apex")))continue;
            if(other.equals("karma")&&(kind.equals("elite")||kind.equals("apex")))continue;
            return false;
        }
        return true;
    }
    static boolean validJudgmentHistory(java.util.UUID owner,java.util.UUID receipt,CompoundTag history) {
        if(!validAssociation(owner,receipt)||history==null||history.size()>9)return false;
        for(String kind:history.getAllKeys()){
            if(!history.contains(kind,Tag.TAG_COMPOUND)||judgmentLimit(kind)==0)return false;
            var entries=history.getCompound(kind);
            if(entries.size()>judgmentLimit(kind))return false;
            for(String key:entries.getAllKeys()){
                if(key.length()!=36||!entries.hasUUID(key)||!receipt.equals(entries.getUUID(key)))return false;
                try {
                    var source=java.util.UUID.fromString(key);
                    if(!key.equals(source.toString())||!distinctSource(history,owner,receipt,kind,source))return false;
                } catch(IllegalArgumentException invalid){return false;}
            }
        }
        return true;
    }
    private void validateJudgment(PowerHolder holder, CompoundTag row) {
        if (!row.contains("judgment_initial") && !row.contains("judgment_history")) return;
        var receipt = judgmentReceipt(holder);
        if (!validAssociation(holder.id(),receipt) || judgmentCandidate != null && !judgmentSelected(holder))
            throw new IllegalArgumentException("Unbound Judgment receipt");
        if (!row.contains("judgment_history")) return;
        require(row,"judgment_history",Tag.TAG_COMPOUND);
        var history = row.getCompound("judgment_history");
        if(!validJudgmentHistory(holder.id(),receipt,history))
            throw new IllegalArgumentException("Invalid or conflicting Judgment evidence");
    }

    boolean replace(PowerHolder holder, String family) {
        if (judgmentReceipt(holder) != null || ownership.soleFamily(holder).filter(family::equals).isPresent()) return false;
        writable();
        if (!ownership.replace(holder, family)) return false;
        changed(); return true;
    }
    boolean transfer(PowerHolder entity, PowerHolder hunter, String family) {
        writable();
        if (!ownership.transfer(entity, hunter, family)) return false;
        changed(); return true;
    }
    boolean markIncompleteOwnership() {
        if (legacyUniqueBlocked) return false;
        // A saturated revision is already read-only; it cannot permit another acquisition.
        if (!healthy() || revision == Long.MAX_VALUE) return false;
        legacyUniqueBlocked = true; changed(); return true;
    }
    private void writable() {
        if (!healthy()) throw new IllegalStateException("Saved world power policy is quarantined");
        if (revision == Long.MAX_VALUE) throw new IllegalStateException("World policy revision is exhausted");
    }
    private void changed() { revision++; setDirty(); }

    public static PowerPolicySavedData load(CompoundTag saved, HolderLookup.Provider registries) {
        try {
            require(saved, "schema", Tag.TAG_INT);
            int ranged = com.huntersandgates.families.sans.ranged.RangedWorldVersion.read(saved);
            require(saved, "revision", Tag.TAG_LONG);
            require(saved, "legacy_unique_blocked", Tag.TAG_BYTE);
            require(saved, "policy_json", Tag.TAG_STRING);
            require(saved, "holdings", Tag.TAG_LIST);
            if (saved.getLong("revision") < 0 || (saved.getByte("legacy_unique_blocked") != 0
                    && saved.getByte("legacy_unique_blocked") != 1)) throw new IllegalArgumentException("Invalid policy metadata");
            var result = new PowerPolicySavedData(PowerPolicyCodec.read(saved.getString("policy_json")), saved.getBoolean("legacy_unique_blocked"));
            result.revision = saved.getLong("revision");
            result.sansRangedVersion = ranged;
            result.originalFields = saved.copy();
            result.sharedProgressionVersion = com.huntersandgates.progression.SharedProgressionAdoption.version(saved);
            result.readEncounters(saved);
            if (saved.contains("judgment_candidate")) {
                if (!result.judgmentWorld() || !saved.hasUUID("judgment_candidate"))
                    throw new IllegalArgumentException("Invalid Judgment candidate");
                result.judgmentCandidate = saved.getUUID("judgment_candidate");
            }
            if (saved.contains(AuthorityLedgerCodec.TAG_KEY)) {
                require(saved, AuthorityLedgerCodec.TAG_KEY, Tag.TAG_COMPOUND);
                result.authority = AuthorityLedgerCodec.read(saved.getCompound(AuthorityLedgerCodec.TAG_KEY));
                if (result.authority.revision() > result.revision) throw new IllegalArgumentException("Authority revision exceeds its world save owner");
                result.authorityPresent = true;
            }
            var entries = (ListTag) saved.get("holdings");
            if (entries.size() > PowerOwnership.MAX_HOLDERS || (!entries.isEmpty() && entries.getElementType() != Tag.TAG_COMPOUND)) {
                throw new IllegalArgumentException("Invalid ownership list");
            }
            var holders = new HashSet<PowerHolder>();
            boolean judgmentRegistered = false;
            for (Tag raw : entries) {
                var entry = (CompoundTag) raw;
                require(entry, "holder", Tag.TAG_STRING); require(entry, "families", Tag.TAG_LIST);
                var holder = PowerHolder.parse(entry.getString("holder"));
                if (!holders.add(holder)) throw new IllegalArgumentException("Duplicate power holder");
                result.originalHolderFields.put(holder,entry.copy());
                var families = (ListTag) entry.get("families");
                if (families.isEmpty() || families.size() > PowerOwnership.MAX_FAMILIES_PER_HOLDER
                        || families.getElementType() != Tag.TAG_STRING) throw new IllegalArgumentException("Invalid holder families");
                for (Tag family : families) {
                    if (!result.ownership.observe(holder, family.getAsString())) throw new IllegalArgumentException("Duplicate saved family");
                }
                result.validateJudgment(holder,entry);
                if (entry.contains("judgment_initial")) {
                    if (judgmentRegistered) throw new IllegalArgumentException("Duplicate initial Judgment registration");
                    judgmentRegistered = true;
                }
            }
            result.setDirty(false);
            // Reconcile while the original tag is available to the quarantine path.
            // A saturated revision or catalog overflow must preserve that original tag.
            result.reconcileCatalog();
            return result;
        } catch (RuntimeException invalid) {
            var result = new PowerPolicySavedData(PowerPolicy.defaults(), true);
            result.quarantined = saved.copy();
            result.setDirty(false);
            LogUtils.getLogger().error("Hunters & Gates preserved unreadable world power data and disabled policy changes/acquisition: {}", invalid.getMessage());
            return result;
        }
    }

    static PowerPolicySavedData unreadableFile() {
        var result = new PowerPolicySavedData(PowerPolicy.defaults(), true);
        result.unreadableFile = true;
        result.setDirty(false);
        return result;
    }

    @Override public CompoundTag save(CompoundTag saved, HolderLookup.Provider registries) {
        if (quarantined != null) return quarantined.copy();
        if (unreadableFile) throw new IllegalStateException("Do not overwrite an unreadable policy file");
        // Preserve unrelated typed extensions; each known field is written from its validated owner.
        if (originalFields != null) saved.merge(originalFields.copy());
        if(!encounters.isEmpty()){
            var entries=new CompoundTag();
            encounters.forEach((key,value)->entries.put(key,value.save()));
            saved.put(INDEPENDENT,entries);
        }
        if (judgmentCandidate != null) saved.putUUID("judgment_candidate", judgmentCandidate);
        saved.putInt("schema", sansRangedVersion > 0
                ? com.huntersandgates.families.sans.ranged.RangedWorldVersion.RANGED_POLICY_SCHEMA : SCHEMA);
        if (sansRangedVersion > 0) saved.putInt(
                com.huntersandgates.families.sans.ranged.RangedWorldVersion.KEY, sansRangedVersion);
        if (sharedProgressionVersion > 0) saved.putInt(
                com.huntersandgates.progression.SharedProgressionWorldPolicy.SAVED_VERSION, sharedProgressionVersion);
        saved.putLong("revision", revision);
        saved.putBoolean("legacy_unique_blocked", legacyUniqueBlocked);
        saved.putString("policy_json", PowerPolicyCodec.write(policy));
        var holders = new ListTag();
        ownership.snapshot().entrySet().stream().sorted(java.util.Map.Entry.comparingByKey(java.util.Comparator.comparing(PowerHolder::key))).forEach(entry -> {
            var original = originalHolderFields.get(entry.getKey());
            var value = original == null ? new CompoundTag() : original.copy();
            value.putString("holder", entry.getKey().key());
            var families = new ListTag();
            entry.getValue().stream().sorted().forEach(family -> families.add(StringTag.valueOf(family)));
            value.put("families", families); holders.add(value);
        });
        saved.put("holdings", holders);
        // Existing saves without this extension acquire neither a new tag nor an automatic entitlement.
        if (authorityPresent) saved.put(AuthorityLedgerCodec.TAG_KEY, AuthorityLedgerCodec.write(authority));
        return saved;
    }

    private static void require(CompoundTag tag, String key, int type) {
        if (!tag.contains(key, type)) throw new IllegalArgumentException("Invalid world power field: " + key);
    }
}
