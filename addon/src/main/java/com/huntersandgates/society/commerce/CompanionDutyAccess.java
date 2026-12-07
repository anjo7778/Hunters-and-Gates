package com.huntersandgates.society.commerce;

import com.huntersandgates.society.SocietyServices;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;

/** Read-only arbitration of existing paid work; companion requests never release these owners. */
public final class CompanionDutyAccess {
    private CompanionDutyAccess() {}
    public static boolean committed(MinecraftServer server, UUID hunter) {
        var services = SocietyServices.state(server);
        if (services == null || hunter == null) return false;
        var state = services.commerce();
        return state.orders.values().stream().anyMatch(order -> hunter.equals(order.specialist)
                    && order.status == CommerceState.OrderStatus.WORKING)
                || state.contracts.values().stream().anyMatch(contract -> hunter.equals(contract.specialist)
                    && contract.kind == CommerceState.ContractKind.SECURITY && contract.status == CommerceState.ContractStatus.ACTIVE)
                || WorkshopReservations.working(state, hunter) || NpcRefining.working(state, hunter);
    }
}
