package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.citylife.CityLifeState.Position;
import com.huntersandgates.citylife.CounterReceipts.Entry;
import com.huntersandgates.citylife.CounterReceipts.Journal;
import com.huntersandgates.citylife.CounterReceipts.Product;
import com.huntersandgates.citylife.CounterReceipts.Result;
import com.huntersandgates.citylife.ImportedPremises.Survey;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** An approved staffed workshop. One native whole-lot sale per quote.
 * Delivery is to the existing Market warehouse, including any regional transit.
 *
 * The transaction owner must fence both actor and lot during a claim, including
 * other market entry points. ALL requires a durable buyer debit, funded seller
 * payable and transfer of the original lot. A later warehouse claim is a separate
 * native operation. Partial effects stay pending for the transaction owner. */
public final class ImportedWorkshop extends ImportedInstitution {
    private final Journal journal;

    ImportedWorkshop(ServerLevel level, ImportedPremises index, Survey survey, String importedId,
                     String facility, PremisesProof proof, String approvedDigest, Journal journal) {
        super(level,index,survey,importedId,facility,proof,approvedDigest,FacilityKind.WORKSHOP);
        this.journal = Objects.requireNonNull(journal);
    }

    /** Pass the original server-observed lectern click throughout this visit. */
    public CityEquipmentCounter.View open(ServerPlayer player, Position clicked) {
        return CityEquipmentCounter.open(player,this,clicked);
    }

    public Optional<Entry> select(ServerPlayer player, Position clicked, UUID token, int row) {
        return CityEquipmentCounter.select(player,this,clicked,token,row,journal);
    }

    public Result confirm(ServerPlayer player, Position clicked, UUID request) {
        if (clicked == null) return Result.REJECTED;
        return run(player,clicked,request,false);
    }

    /** Server only. Never guess whether a debit, seller payable or transfer survived. */
    public Result reconcile(ServerPlayer player, UUID request) {
        return run(player,null,request,true);
    }

    private Result run(ServerPlayer player, Position clicked, UUID request, boolean recovery) {
        if (!present(player)) return Result.REJECTED;
        var city = CityLifeService.state(player.server);
        if (city == null) return Result.REJECTED;
        return CounterReceipts.run(journal,request,player.getUUID(),city.infrastructureFingerprint(),recovery,
                offer -> offer.product() == Product.EQUIPMENT && facility().equals(offer.facility())
                        && offer.counter().equals(survey.counter(site)) && (recovery || offer.counter().equals(clicked)),
                (offer,effects) -> effects == CounterReceipts.Effects.NONE
                        ? CityEquipmentCounter.settle(player,this,request,offer) : Result.PENDING);
    }
}
