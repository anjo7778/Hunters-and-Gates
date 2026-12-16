package com.huntersandgates.society.civic;

import com.huntersandgates.society.civic.CivicState.Topic;
import java.util.List;
import java.util.UUID;

/** Public fields of a native operation. Never transfer money, assign members or disclose private notes. */
record GuildOperationReport(UUID id, UUID guild, UUID gate, int threat, long cycle,
                            String type, String outcome, String publicName) {
    boolean publish(CivicState civic, int country, long observedCycle, List<GuildOperationReport> history) {
        // Keep the committed cycle for late notifications. A future row cannot consume a receipt yet.
        if (id == null || guild == null || cycle < 0 || cycle > observedCycle) return false;
        // The callback is a notification. Only the matching native operation can supply its result.
        // A rescue and a failed raid may share the same gate and cycle, so use the operation ID.
        boolean recorded = false;
        for (var row : history) {
            if (!id.equals(row.id())) continue;
            if (!equals(row)) return false;
            recorded = true;
        }
        if (!recorded) return false;
        Topic topic;
        if ("EMERGENCY".equals(type) && "SUCCESS".equals(outcome)) topic = Topic.RESCUE;
        else if ("SUCCESS".equals(outcome)) topic = Topic.RAID_SUCCESS;
        else if ("FAILURE".equals(outcome) || "FAILED".equals(outcome)) topic = Topic.RAID_FAILURE;
        else return false;
        return civic.publishOrganization(id, topic, guild, publicName, country, cycle,
                topic == Topic.RESCUE ? "Completed a recorded emergency response."
                        : topic == Topic.RAID_SUCCESS ? "Reported a successful operation." : "Reported an unsuccessful operation.");
    }
}
