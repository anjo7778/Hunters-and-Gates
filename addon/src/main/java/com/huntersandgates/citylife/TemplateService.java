package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import net.minecraft.world.level.block.state.BlockState;
import com.huntersandgates.citylife.CityLifeState.Position;
import com.huntersandgates.citylife.TemplateCommission.Order;
import com.huntersandgates.citylife.TemplateCommission.Site;
import com.huntersandgates.citylife.TemplatePlot.Bounds;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.evolution.time.LivingTimeServer;
import com.huntersandgates.society.SocietyServices;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Per-save integration. Supply only the active server review registry and
 * transaction owner. No plot, price, clock or approval comes from a packet. */
public final class TemplateService {
    private final MinecraftServer server;
    private final TemplateOrders orders;
    private final Site site;

    public TemplateService(MinecraftServer server, TemplateOrders.Proof proof, Site site) {
        CountryServer.requireThread(server);
        this.server = server;
        this.orders = new TemplateOrders(CityLifeService.state(server), () -> CityLifeService.state(server),
                () -> SocietyServices.changed(server), proof);
        this.site = java.util.Objects.requireNonNull(site);
    }

    public boolean retireCancelled(UUID project) {
        CountryServer.requireThread(server);
        return orders.retire(project);
    }

    /** The approval binds the entire reserved facility, approach and reviewed
     * baseline. Use the same facility with ModernFacilityTemplates.block. */
    public static TemplatePlot describe(InfrastructurePlan.Facility home, Bounds vacant,
                                        String infrastructure, String approval) {
        if (!InfrastructurePlan.TEMPLATE_POLICY.equals(home.templateId()))
            throw new IllegalArgumentException("Unknown home template");
        var box = home.footprint();
        var building = new Bounds(new Position(box.minX(),home.minimumY(),box.minZ()),
                new Position(box.maxX(),home.maximumY(),box.maxZ()));
        var entry = home.entrance();
        var outside = entry.relative(home.facing());
        return new TemplatePlot(home.id(),home.address(),home.countryId(),home.cityId(),infrastructure,
                approval,home.kind(),home.templateId(),vacant,building,
                new Position(entry.getX(),entry.getY(),entry.getZ()),
                new Position(outside.getX(),outside.getY(),outside.getZ()));
    }

    @FunctionalInterface
    public interface Layout {
        BlockState block(int x, int y, int z);
    }

    /** For the placement owner inside Site.place only. Refuse a substituted
     * reservation before generating anything. Null outside the write envelope. */
    public static Layout layout(Order claim, InfrastructurePlan.Facility home) {
        var plot = claim.plot();
        if (claim.phase() != TemplateCommission.Phase.PLACING
                || !plot.equals(describe(home,plot.plot(),plot.infrastructure(),plot.approval())))
            throw new IllegalArgumentException("Template does not match the placement claim");
        return (x,y,z) -> ModernFacilityTemplates.block(home,x,y,z);
    }

    private boolean present(ServerPlayer player) {
        CountryServer.requireThread(server);
        return player.server == server && server.getPlayerList().getPlayer(player.getUUID()) == player
                && player.isAlive() && !player.isRemoved() && !player.isSpectator();
    }

    public Optional<Order> quote(ServerPlayer player, String deed) {
        if (!present(player)) return Optional.empty();
        return TemplateCommission.quote(orders,site,CityLifeService.state(server),
                LivingTimeServer.clocks(server).calendar().orElse(null),player.getUUID(),deed);
    }

    public void confirm(ServerPlayer player, UUID project) {
        if (!present(player)) return;
        var city = CityLifeService.state(server);
        TemplateCommission.confirm(orders,site,city,LivingTimeServer.clocks(server).calendar().orElse(null),
                project,player.getUUID(),claim -> {
                    long price = claim.terms().gold();
                    int country = claim.plot().country();
                    if (city.publicBalance(country) > CityLifeState.MAX_MONEY-price
                            || city.externalInflow() > CityLifeState.MAX_MONEY-price
                            || !PlayerGuildFunds.spend(player,price)) return false;
                    if (!city.creditPublic(country,price)) throw new IllegalStateException("Unsettled construction debit");
                    SocietyServices.changed(server);
                    return true;
                });
    }

    public void cancel(ServerPlayer player, UUID project) {
        if (!present(player)) return;
        var city = CityLifeService.state(server);
        if (city == null) return;
        TemplateCommission.cancel(orders,project,player.getUUID(),claim -> {
            long price = claim.terms().gold();
            int country = claim.plot().country();
            if (city.publicBalance(country) < price || city.externalOutflow() > CityLifeState.MAX_MONEY-price
                    || PlayerGuildFunds.balance(player) > CityLifeState.MAX_MONEY-price
                    || !PlayerGuildFunds.add(player,price)) return false;
            if (!city.spendPublic(country,price)) throw new IllegalStateException("Unsettled construction refund");
            SocietyServices.changed(server);
            return true;
        });
    }

    /** Server-only. Use the demand owner's persistent request ID across retries.
     * The returned phase distinguishes scheduled projects from unresolved claims. */
    public Optional<Order> commission(UUID request, String deed) {
        CountryServer.requireThread(server);
        return TemplateCommission.commission(orders,site,CityLifeService.state(server),
                LivingTimeServer.clocks(server).calendar().orElse(null),request,deed,
                () -> SocietyServices.changed(server));
    }

    public void cancelMunicipal(UUID project) {
        CountryServer.requireThread(server);
        TemplateCommission.cancelMunicipal(orders,CityLifeService.state(server),project,
                () -> SocietyServices.changed(server));
    }

    public void advance(UUID project, boolean retryPaused) {
        CountryServer.requireThread(server);
        TemplateCommission.advance(orders,site,CityLifeService.state(server),
                LivingTimeServer.clocks(server).calendar().orElse(null),project,retryPaused);
    }

    public void recover(UUID project) {
        CountryServer.requireThread(server);
        TemplateCommission.recover(orders,project);
    }
}
