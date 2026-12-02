package com.huntersandgates.immersion;

import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.civic.CivicState.Department;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;

/** Called only by the already optional native Society presentation bridge. */
public final class AssociationRolePresentation {
    private AssociationRolePresentation() {}

    public static String publicLabel(MinecraftServer server, UUID id) {
        if (server == null || id == null || !server.isSameThread()) return "";
        var data = HunterSocietySavedData.get(server.overworld());
        if (!((Object) data instanceof SocietyServicesCarrier carrier)
                || carrier.hg$getQuarantinedServices() != null
                || carrier.hg$getServices() == null) return "";
        var services = carrier.hg$getServices();
        var person = services.life().person(id);
        var registration = services.civic().registration(id);
        if (person != null && person.active() && !person.dead()
                && registration != null && !registration.concealed()
                && registration.status() == com.huntersandgates.society.civic.CivicState.LicenseStatus.ACTIVE) {
            String profession = ImmersionCareers.publicLabel(person.career());
            if (!profession.isEmpty()) return profession;
        }
        return label(services.civic().publicStaffDepartment(id));
    }

    public static String label(Department department) {
        if (department == null) return "";
        return switch (department) {
            case REGISTRATION -> "Association Registrar";
            case EVALUATION -> "Association Evaluator";
            case RESEARCH -> "Association Researcher";
            case GATES -> "Association Gate Inspector";
            case INVESTIGATIONS -> "Association Investigator";
            case EMERGENCY_RESPONSE -> "Association Responder";
            case MEDICAL -> "Association Medic";
            case TRAINING -> "Association Instructor";
            case INTELLIGENCE -> "Association Staff";
        };
    }
}
