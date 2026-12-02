package com.huntersandgates.families.sans;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Server-session transaction boundary for original weapon form changes.
 * No inventory writes or funding permission originate here. A native adapter must
 * own exact paid custody, snapshot/restore, elapsed state and synchronization.
 * An incomplete adapter must refuse switching; never emulate a native skill.
 */
public final class OsteoforgeSwitchLedger {
    public enum Form {
        SPEAR, STAFF, ECLIPSE;
        public Form next() { return values()[(ordinal()+1)%values().length]; }
    }
    /** Native staff identity is immutable for an entire paid manifestation.
     * JINGUBANG is a future adapter contract only; production currently uses WOM.
     * This enum alone never resolves an item, loads a mod or authorizes equipment.
     */
    public enum StaffProvider {
        WOM("wom:netherite_staff"), JINGUBANG("wukong:jingubang");
        private final String itemId;
        StaffProvider(String itemId){this.itemId=itemId;}
        public String itemId(){return itemId;}
    }
    public enum Result { SWITCHED, DENIED, STALE, ROLLED_BACK, RETIRE_REQUIRED }
    /** Immutable native-provider payload. Absolute time is recorded at capture. */
    public static final class Snapshot {
        private final Form form;
        private final String provider;
        private final long tick;
        private final byte[] payload;
        public Snapshot(Form form,String provider,long tick,byte[] payload) {
            if(form==null||provider==null||provider.length()>128||!provider.matches("[a-z0-9_.-]+:[a-z0-9_/.-]+")||tick<0||payload==null||payload.length==0||payload.length>65536)
                throw new IllegalArgumentException("Invalid native snapshot");
            this.form=form;this.provider=provider;this.tick=tick;this.payload=payload.clone();
        }
        public Form form(){return form;}
        public String provider(){return provider;}
        public long tick(){return tick;}
        public byte[] payload(){return payload.clone();}
        @Override public boolean equals(Object other){return other instanceof Snapshot value&&form==value.form
                &&provider.equals(value.provider)&&tick==value.tick&&Arrays.equals(payload,value.payload);}
        @Override public int hashCode(){return 31*Objects.hash(form,provider,tick)+Arrays.hashCode(payload);}
    }
    /** A native provider must verify exact owner/session/slot/item and native action window on every use. */
    public interface Port {
        boolean ownsPaidSource(UUID owner,UUID source,long generation,Form active);
        boolean safeToSwitch();
        String provider(Form form);
        Optional<Snapshot> capture(Form active,long now);
        /** First visit uses original native initialization; returning visits must restore the provided state,
         * advancing its elapsed timers to now without free resource gain. Missing support must reject. */
        boolean replaceAndRestore(Form from,Form to,Optional<Snapshot> previous,long now);
        /** A true result verifies equipment, initialized skill state and actual synchronization.
         * Source identity must remain on the same generation until the ledger commits. */
        boolean verify(Form expected,Optional<Snapshot> previous,long now);
        /** Restore the outgoing manifested stack and exact captured native state.
         * Must verify restoration and refuse if the original paid source was revoked. */
        boolean rollback(Form from,Snapshot outgoing,long now);
    }
    private final UUID owner,source;
    private final StaffProvider staffProvider;
    private final EnumMap<Form,Snapshot> dormant=new EnumMap<>(Form.class);
    private Form active;
    private long generation,lastTick;
    private boolean switching,retired;
    private final Thread serverThread=Thread.currentThread();

    /** Only the eventual paid native equipment owner may retain this session. */
    OsteoforgeSwitchLedger(UUID owner,UUID source,Form initial,long tick) {
        this(owner,source,initial,tick,StaffProvider.WOM);
    }
    /** A future, independently verified native adapter may select JinGuBang at admission.
     * Never change providers mid-session, even before first use of a form. */
    OsteoforgeSwitchLedger(UUID owner,UUID source,Form initial,long tick,StaffProvider staffProvider) {
        if(!identity(owner)||!identity(source)||owner.equals(source)||initial==null||tick<0||staffProvider==null)
            throw new IllegalArgumentException("Invalid native switch session");
        this.owner=owner;this.source=source;this.active=initial;this.lastTick=tick;this.generation=1;
        this.staffProvider=staffProvider;
    }
    String expectedProvider(Form form){
        return switch(form){
            case SPEAR -> "wom:agony";
            case STAFF -> staffProvider.itemId();
            case ECLIPSE -> "wom:moonless";
        };
    }
    private boolean providersMatch(Port port){
        for(var form:Form.values())if(!expectedProvider(form).equals(port.provider(form)))return false;
        return true;
    }
    private static boolean identity(UUID id){return id!=null&&(id.getMostSignificantBits()!=0||id.getLeastSignificantBits()!=0);}
    public Form active(){return active;}
    public long generation(){return generation;}
    public boolean retired(){return retired;}
    /** End on logout, death, dimension transition, revocation, or a lost paid source. */
    public void retire(){
        if(Thread.currentThread()!=serverThread)throw new IllegalStateException("Server-thread ownership required");
        retired=true;dormant.clear();
    }
    public Result cycle(UUID requestingOwner,UUID requestingSource,long expectedGeneration,long now,Port port){
        if(Thread.currentThread()!=serverThread||retired||switching||port==null)return Result.DENIED;
        if(!owner.equals(requestingOwner)||!source.equals(requestingSource)||expectedGeneration!=generation)return Result.STALE;
        if(now<lastTick||generation==Long.MAX_VALUE)return Result.DENIED;
        switching=true;
        Snapshot outgoing=null;
        boolean mutationAttempted=false;
        Form from=active,to=active.next();
        try {
            if(!port.ownsPaidSource(owner,source,generation,from)||!port.safeToSwitch()||!providersMatch(port))return Result.DENIED;
            String fromProvider=expectedProvider(from),toProvider=expectedProvider(to);
            var previous=Optional.ofNullable(dormant.get(to));
            // No migration between providers, e.g. a native WoM staff and an unverified Wukong port.
            if(previous.isPresent()&&(!previous.get().provider().equals(toProvider)||previous.get().tick()>now))return Result.DENIED;
            outgoing=port.capture(from,now).orElse(null);
            if(outgoing==null||outgoing.form()!=from||!outgoing.provider().equals(fromProvider)||outgoing.tick()!=now
                    ||retired||!port.ownsPaidSource(owner,source,generation,from)||!port.safeToSwitch()
                    ||!providersMatch(port)||retired)return Result.DENIED;
            // Native replace may fail after partial mutation. Every such path must roll back.
            mutationAttempted=true;
            boolean restored=port.replaceAndRestore(from,to,previous,now);
            if(!restored||retired||!providersMatch(port)||retired||!port.verify(to,previous,now)||retired
                    ||!port.ownsPaidSource(owner,source,generation,to)||!providersMatch(port)||retired)
                return recover(port,from,outgoing,now);
            dormant.put(from,outgoing);dormant.remove(to);
            active=to;generation++;lastTick=now;
            return Result.SWITCHED;
        } catch(RuntimeException failure){
            if(mutationAttempted&&outgoing!=null)return recover(port,from,outgoing,now);
            return Result.DENIED;
        } finally {switching=false;}
    }
    private Result recover(Port port,Form from,Snapshot outgoing,long now){
        try{
            // Revocation during a mutation must retire; don't resurrect a lost source.
            if(!retired&&expectedProvider(from).equals(outgoing.provider())
                    &&expectedProvider(from).equals(port.provider(from))&&!retired
                    &&port.rollback(from,outgoing,now)&&!retired
                    &&port.ownsPaidSource(owner,source,generation,from)
                    &&expectedProvider(from).equals(port.provider(from))&&!retired){
                lastTick=now;
                return Result.ROLLED_BACK;
            }
        }catch(RuntimeException ignored){/* Native custody owner must perform its retirement path. */}
        retire();return Result.RETIRE_REQUIRED;
    }
}
