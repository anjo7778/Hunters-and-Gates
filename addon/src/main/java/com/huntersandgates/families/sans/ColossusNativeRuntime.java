package com.huntersandgates.families.sans;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.extensions.FamilyModules;
import com.huntersandgates.platform.extensions.LeasedFamilyController;
import com.huntersandgates.power.PowerCombat;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.api.HunterMana;
import java.util.*;

/**
 * Prepared server-side adapter for the future sustained, paid Colossus source.
 * Not registered, not a source of admission authority, and not an independent mana pool.
 * The entity integration must own exactly one instance per cast session, tick it before
 * strikes, preserve it across ordinary dismissal, and close it when that session ends.
 */
final class ColossusNativeRuntime {
    // Internal extension routing key reserved for the eventual reviewed handler, not an ability ID.
    private static final String HANDLER="sans:gaster_colossus";
    private final ServerPlayer owner;
    private final ServerLevel level;
    private final UUID session;
    private final ColossusCombatController combat=new ColossusCombatController();
    private final Map<UUID,LeasedFamilyController> sources=new LinkedHashMap<>();
    private final Set<UUID> optionalRecovery=new LinkedHashSet<>();
    private long optionalTick=-1;
    private int optionalCursor;
    private boolean closed,advancing,recovering;

    private ColossusNativeRuntime(ServerPlayer owner,ServerLevel level){
        this.owner=owner;this.level=level;this.session=PowerCombat.castSession(owner);
    }
    static Optional<ColossusNativeRuntime> open(ServerPlayer owner,LeasedFamilyController source,int earnedLimit,int slot){
        if(owner==null||!(owner.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
                ||!paidSource(owner,level,source))return Optional.empty();
        var runtime=new ColossusNativeRuntime(owner,level);
        return runtime.admit(source,earnedLimit,slot)?Optional.of(runtime):Optional.empty();
    }
    private boolean thread(){return level.getServer().isSameThread();}
    private boolean validOwner(){
        return thread()&&!closed&&owner.level()==level&&owner.isAlive()&&!owner.isRemoved()
                &&!owner.isSpectator()&&PowerCombat.isCurrentSession(owner,session)&&!HunterMana.isFree(owner);
    }
    private static boolean paidSource(ServerPlayer owner,ServerLevel level,LeasedFamilyController source){
        if(source==null||!level.getServer().isSameThread()||owner.level()!=level||!owner.isAlive()
                ||owner.isRemoved()||owner.isSpectator()||HunterMana.isFree(owner)
                ||source.level()!=level||source.isRemoved()||!source.isAddedToLevel()
                ||!source.ownedBy(owner)||!source.fundedActive()||!source.leaseValid()
                ||!"sans".equals(source.sourceFamily()))return false;
        var ability=PowerCatalog.get().abilities().get(source.sourceAbility());
        return ability!=null&&"sans".equals(ability.family())&&FamilyModules.fundedShape(ability)
                &&HANDLER.equals(ability.steps().getFirst().text("handler",""));
    }
    private boolean validSource(UUID id){
        return validOwner()&&id!=null&&paidSource(owner,level,sources.get(id));
    }
    boolean admit(LeasedFamilyController source,int earnedLimit,int slot){
        if(advancing||!validOwner()||!paidSource(owner,level,source))return false;
        UUID id=source.getUUID();
        if(sources.containsKey(id)||!combat.admitPaid(id,earnedLimit,slot,level.getGameTime()))return false;
        sources.put(id,source);return true;
    }
    /** Only actual native mana is queried and debited; there is no shadow balance or free-cast fallback. */
    private final ColossusCombatController.Mana mana=new ColossusCombatController.Mana(){
        private boolean allowed(){
            return validOwner()&&!sources.isEmpty()&&sources.keySet().stream().allMatch(ColossusNativeRuntime.this::validSource);
        }
        public double current(){return allowed()?HunterMana.current(owner):0;}
        public double maximum(){return allowed()?HunterMana.maximum(owner):0;}
        public boolean spend(int amount){
            if(amount<=0||!allowed())return false;
            double current=HunterMana.current(owner),maximum=HunterMana.maximum(owner);
            return Double.isFinite(current)&&Double.isFinite(maximum)&&maximum>0&&current>=amount
                    &&com.huntersandgates.power.NativeManaPayments.spend(owner,amount);
        }
    };
    void advance(int earnedLimit){
        if(!thread()||closed||advancing)return;
        if(!validOwner()){close();return;}
        advancing=true;
        try{
            // Revalidate even on a repeated tick; a revoked source cannot survive until the next debit.
            for(UUID id:List.copyOf(sources.keySet()))if(!validSource(id))retire(id);
            for(UUID id:combat.advance(level.getGameTime(),Set.copyOf(sources.keySet()),earnedLimit,mana))retire(id);
            ColossusSessions.paidUpkeep(owner,this,combat.takePaidUpkeep(),level.getGameTime());
        }finally{advancing=false;}
    }
    boolean command(UUID id,ColossusCombatController.Command command){
        return !advancing&&validSource(id)&&combat.command(id,command,level.getGameTime());
    }
    private boolean beamAllowed(boolean manual){
        return ColossusRecoveryStore.settings(owner).map(s->s.permitsBeam(manual)
                &&ColossusRenewal.debit(mana.current(),mana.maximum(),4,reserve(s,manual),combat.size())>0).orElse(false);
    }
    /** Automation respects both owner settings. A deliberate manual beam retains the reviewed local reserve rule. */
    private int reserve(ColossusRenewal.Settings settings,boolean manual){
        return manual?settings.reserve():Math.max(settings.reserve(),SansAutomaticControls.reserve(owner));
    }
    Optional<ColossusCombatController.Ticket> begin(UUID id,ColossusCombatController.Attack attack,boolean manual){
        return !advancing&&validSource(id)&&(attack!=ColossusCombatController.Attack.GASTER_BEAM||beamAllowed(manual))
                ?combat.begin(id,attack,manual,level.getGameTime(),mana):Optional.empty();
    }
    boolean resolve(ColossusCombatController.Ticket ticket,boolean geometryAndTargetValid){
        if(advancing||ticket==null||!validSource(ticket.body))return false;
        boolean permitted=geometryAndTargetValid&&(ticket.attack!=ColossusCombatController.Attack.GASTER_BEAM||beamAllowed(ticket.manual));
        return combat.resolve(ticket,level.getGameTime(),permitted,mana)&&validSource(ticket.body);
    }
    /** Only the active anchor's repair/rebuild scheduler may call this path. */
    boolean spendRenewal(UUID id,int percent){
        if(advancing||!validSource(id)||(percent!=ColossusRenewal.REPAIR_PERCENT&&percent!=ColossusRenewal.REBUILD_PERCENT))return false;
        var settings=ColossusRecoveryStore.settings(owner);
        if(settings.isEmpty())return false;
        int amount=ColossusRenewal.debit(mana.current(),mana.maximum(),percent,reserve(settings.get(),false),combat.size());
        return amount>0&&mana.spend(amount)&&validSource(id);
    }
    /** A bounded current-tick request, never a durable timer or permission to spend after source loss. */
    void requestOptionalRecovery(UUID id){
        if(advancing||recovering||!validSource(id))return;
        long now=level.getGameTime();
        if(optionalTick!=now){optionalRecovery.clear();optionalTick=now;}
        optionalRecovery.add(id);
    }
    /** Called after all entity actions for this server tick. Mandatory upkeep and admitted strikes run first. */
    void finishOptionalRecovery(){
        if(!thread()||closed||advancing||recovering)return;
        if(!validOwner()||optionalTick!=level.getGameTime()){optionalRecovery.clear();return;}
        var requested=Set.copyOf(optionalRecovery);optionalRecovery.clear();
        var order=List.copyOf(sources.keySet());if(requested.isEmpty()||order.isEmpty())return;
        int start=Math.floorMod(optionalCursor,order.size()),firstAttempt=-1;
        recovering=true;
        try{
            for(int offset=0;offset<order.size();offset++){
                int index=(start+offset)%order.size();UUID id=order.get(index);
                if(!requested.contains(id)||!validSource(id))continue;
                var source=sources.get(id);
                if(source instanceof ColossusLeaseAnchor anchor&&anchor.resolveOptionalRecovery(this,optionalTick)
                        &&firstAttempt<0)firstAttempt=index;
            }
            // Rotate only after a real due repair/reconstruction opportunity.
            // Rotating every tick would starve a second body when its interval is even.
            if(firstAttempt>=0)optionalCursor=(firstAttempt+1)%order.size();
        }finally{recovering=false;}
    }
    boolean dismiss(UUID id){return thread()&&!advancing&&retire(id);}
    /** Called by the source's cleanup, without recursively discarding the same source. */
    void forget(UUID id){if(thread()){sources.remove(id);optionalRecovery.remove(id);combat.dismiss(id);}}
    private boolean retire(UUID id){
        var source=sources.remove(id);
        optionalRecovery.remove(id);
        combat.dismiss(id);
        if(source==null)return false;
        if(!source.isRemoved()&&source.ownedBy(owner))source.discard();
        return true;
    }
    void close(){
        if(!thread()||closed)return;
        closed=true;
        optionalRecovery.clear();
        for(UUID id:List.copyOf(sources.keySet()))retire(id);
    }
}
