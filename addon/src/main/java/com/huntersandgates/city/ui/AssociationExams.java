package com.huntersandgates.city.ui;

import com.huntersandgates.citylife.ImportedAssociation;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.civic.SoloSClearance;
import com.huntersandgates.citylife.ImportedInstitution;
import com.huntersandgates.citylife.CityLifeState.Position;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Server-thread state owned by one loaded installation. No client evidence and no saved offers. */
final class AssociationExams {
    private record Owner(UUID evaluator, SoloExam.Authority source) {}
    private record Visit(ImportedAssociation desk, Owner owner, UUID token, SoloExam exam,
                         BooleanSupplier valid) {}
    private final Map<ImportedAssociation,Owner> staff=new IdentityHashMap<>();
    private final Map<ServerPlayer,Visit> sessions=new IdentityHashMap<>();

    // Only the installed assessment owner may bind here. There is no rank-only fallback.
    void bind(ImportedAssociation desk,UUID evaluator,SoloExam.Authority source) {
        if (evaluator==null || source==null || staff.putIfAbsent(desk,new Owner(evaluator,source))!=null)
            throw new IllegalStateException("Missing or duplicate assessment owner");
    }

    void close(ImportedAssociation desk) {
        staff.remove(desk);
        sessions.entrySet().removeIf(e -> {
            if (e.getValue().desk()!=desk) return false;
            e.getValue().exam().close();
            CityInstitutionService.forgetVisit(e.getKey());
            return true;
        });
    }

    void cancel(ServerPlayer p) {
        var old=sessions.remove(p);
        if (old!=null) {
            old.exam().close();
            CityInstitutionService.forgetVisit(p);
        }
    }

    private static int message(ServerPlayer p,String message) {
        p.sendSystemMessage(Component.literal(message));
        return 0;
    }

    int offer(ServerPlayer p, ImportedDeskVisits<ServerPlayer,ImportedInstitution,Position> visits) {
        if (sessions.containsKey(p)) return message(p,"Cancel the current review first with /huntergates solo cancel.");
        long now=p.serverLevel().getGameTime();
        var click=visits.current(p,now,true);
        if (click==null || !(click.desk() instanceof ImportedAssociation desk) || !staff.containsKey(desk))
            return message(p,"No official combat evaluation is available at this counter.");
        var owner=staff.get(desk);
        var token=CityInstitutionService.offerReevaluation(p,desk,click.position(),owner.evaluator()).orElse(null);
        if (token==null) return message(p,"Reopen the Association counter with the evaluator present.");
        var menu=CityInstitutionService.reviewMenu(p);
        var shown=menu.review();
        var request=new SoloExam.Request(p.getUUID(),owner.evaluator(),shown.body(),desk.installation(),
                desk.facility(),token,now);
        var exam=new SoloExam(request,owner.source(),shown.hunter(),shown.staff());
        BooleanSupplier current=() -> staff.get(desk)==owner && visits.active(desk.facility(),desk)
                && p.isAlive() && !p.isRemoved() && CityInstitutionService.stillHere(p,desk,click.position(),menu,
                        exam.stage()==SoloExam.Stage.OFFERED);
        sessions.put(p,new Visit(desk,owner,token,exam,current));
        p.sendSystemMessage(Component.literal("Optional private combat evaluation for solo S clearance. ")
                .append(Component.literal("[Accept]").withStyle(s -> s.withUnderlined(true).withClickEvent(
                        new ClickEvent(ClickEvent.Action.RUN_COMMAND,"/huntergates solo accept "+token))))
                .append(Component.literal("  [Decline]").withStyle(s -> s.withUnderlined(true).withClickEvent(
                        new ClickEvent(ClickEvent.Action.RUN_COMMAND,"/huntergates solo decline "+token)))));
        return 1;
    }

    int answer(ServerPlayer p, ImportedDeskVisits<ServerPlayer,ImportedInstitution,Position> visits, UUID token,boolean consent) {
        var session=sessions.get(p);
        if (session==null || !session.token().equals(token) || session.exam().stage()!=SoloExam.Stage.OFFERED)
            return message(p,"That offer is no longer valid.");
        boolean accepted=false;
        try {
            var click=visits.take(p,session.desk().facility(),p.serverLevel().getGameTime(),false);
            if (click!=null && click.desk()==session.desk())
                accepted=CityInstitutionService.answerReevaluation(p,session.desk(),click.position(),token,consent,
                        (actor,office,staff,id) -> actor==p && session.desk().facility().equals(office)
                            && session.owner().evaluator().equals(staff) && session.token().equals(id)
                            && session.exam().begin(id,consent,p.serverLevel().getGameTime(),session.valid()));
        } finally {
            if (!accepted && sessions.get(p)==session) cancel(p);
        }
        if (!accepted) return message(p,consent?"Review unavailable. Visit the counter again.":"Review declined.");
        p.sendSystemMessage(Component.literal("Private assessment started. Use /huntergates solo cancel to withdraw."));
        return 1;
    }

    void tick(ServerPlayer p) {
        var s=sessions.get(p);
        if (s==null) return;
        var before=s.exam().stage();
        if (before==SoloExam.Stage.OFFERED && !s.valid().getAsBoolean()) s.exam().close();
        if (before==SoloExam.Stage.EXAMINING) s.exam().observe(p.serverLevel().getGameTime(),s.valid());
        if (sessions.get(p)!=s) return;
        if (s.exam().stage()==SoloExam.Stage.CLOSED) cancel(p);
        else if (before==SoloExam.Stage.EXAMINING && s.exam().stage()==SoloExam.Stage.COMPLETE)
            message(p,"Private result ready. Check /huntergates readiness at the Gate or /huntergates solo cancel to withdraw.");
    }

    SoloSClearance.Reevaluation evidence(ServerPlayer p,CivicState civic) {
        var s=sessions.get(p);
        if (s==null || staff.get(s.desk())!=s.owner() || !p.isAlive() || p.isRemoved()) return null;
        return s.exam().evidence(civic,p.serverLevel().getGameTime());
    }

    void used(ServerPlayer p) {
        var s=sessions.get(p);
        if (s!=null && s.exam().stage()==SoloExam.Stage.COMPLETE) cancel(p);
    }
}
