package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.citylife.ImportedPremises.Survey;
import net.minecraft.server.level.ServerLevel;

/** Installed Association registration desk, backed by the original civic office. */
public final class ImportedAssociation extends ImportedInstitution {
    ImportedAssociation(ServerLevel level, ImportedPremises index, Survey survey, String importedId,
                        String facility, PremisesProof proof, String approvedDigest) {
        super(level,index,survey,importedId,facility,proof,approvedDigest,FacilityKind.ASSOCIATION);
    }
}
