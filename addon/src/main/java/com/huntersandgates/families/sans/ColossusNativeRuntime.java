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
    private boolean closed,advancing;

    private ColossusNativeRuntime(ServerPlayer owner,ServerLevel level){
        this.owner=owner;this.level=level;this.session=PowerCombat.castSession(owner);
    }
    static Optional<ColossusNativeRuntime> open(ServerPlayer owner,LeasedFamilyController source,int earnedLimit){
        if(owner==null||!(owner.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
                ||!paidSource(owner,level,source))return Optional.empty();
        var runtime=new ColossusNativeRuntime(owner,level);
        return runtime.admit(source,earnedLimit)?Optional.of(runtime):Optional.empty();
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
    boolean admit(LeasedFamilyController source,int earnedLimit){
        if(advancing||!validOwner()||!paidSource(owner,level,source))return false;
        UUID id=source.getUUID();
        if(sources.containsKey(id)||!combat.admitPaid(id,earnedLimit,level.getGameTime()))return false;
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
                    &&HunterMana.spend(owner,amount);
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
        }finally{advancing=false;}
    }
    boolean command(UUID id,ColossusCombatController.Command command){
        return !advancing&&validSource(id)&&combat.command(id,command,level.getGameTime());
    }
    Optional<ColossusCombatController.Ticket> begin(UUID id,ColossusCombatController.Attack attack,boolean manual){
        return !advancing&&validSource(id)?combat.begin(id,attack,manual,level.getGameTime(),mana):Optional.empty();
    }
    boolean resolve(ColossusCombatController.Ticket ticket,boolean geometryAndTargetValid){
        if(advancing||ticket==null||!validSource(ticket.body))return false;
        return combat.resolve(ticket,level.getGameTime(),geometryAndTargetValid,mana)&&validSource(ticket.body);
    }
    boolean dismiss(UUID id){return thread()&&!advancing&&retire(id);}
    /** Called by the source's cleanup, without recursively discarding the same source. */
    void forget(UUID id){if(thread()){sources.remove(id);combat.dismiss(id);}}
    private boolean retire(UUID id){
        var source=sources.remove(id);
        combat.dismiss(id);
        if(source==null)return false;
        if(!source.isRemoved()&&source.ownedBy(owner))source.discard();
        return true;
    }
    void close(){
        if(!thread()||closed)return;
        closed=true;
        for(UUID id:List.copyOf(sources.keySet()))retire(id);
    }
}
