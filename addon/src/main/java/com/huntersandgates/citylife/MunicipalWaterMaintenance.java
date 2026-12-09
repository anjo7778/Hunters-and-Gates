package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.MunicipalWaterFixtures;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.society.SocietyServices;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;

/** A refill is explicit work in the existing reconstruction queue. A real
 * bucket supplies the water; observing demand never creates water or an item.
 * The ordinary repair employer, courier, treasury and native worker own it. */
public final class MunicipalWaterMaintenance {
    private MunicipalWaterMaintenance() {}

    static boolean required(InfrastructurePlan.Facility facility, BlockPos pos) {
        return facility != null && (facility.municipalStructuralRepairPilot()||facility.municipalOperatingUtilities())
                && facility.kind() == FacilityKind.GOVERNMENT
                && MunicipalWaterFixtures.cells(facility).stream()
                    .anyMatch(c -> c.block() == Blocks.WATER_CAULDRON && c.position().equals(pos));
    }

    static boolean needsWater(BlockState actual) {
        return actual.is(Blocks.CAULDRON) || actual.is(Blocks.WATER_CAULDRON)
                && actual.getValue(LayeredCauldronBlock.LEVEL) < 3;
    }

    static BlockState filled() {
        return Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3);
    }

    private static boolean writable(ServerLevel level, BlockPos pos) {
        return level.hasChunkAt(pos) && level.getWorldBorder().isWithinBounds(pos)
                && !TrainingService.blocksAt(level, pos)
                && !com.huntersandgates.tournament.TournamentService.protectedBlock(level, pos);
    }

    private static boolean admitted(ServerLevel level, CityLifeState state,
                                    InfrastructurePlan.Facility facility) {
        var property = facility == null ? null : state.property(facility.id());
        return facility != null && (facility.municipalStructuralRepairPilot()||facility.municipalOperatingUtilities())
                && facility.kind() == FacilityKind.GOVERNMENT
                && property != null && property.owner.equals(Owner.publicOwner(facility.countryId()))
                && property.country == facility.countryId() && property.city == facility.cityId()
                && property.kind.equals(facility.kind().name()) && !property.locked && property.renter == null
                && InfrastructureServer.isReady(level, facility.id());
    }

    /** Only authored clean cisterns in an admitted repair or operating cohort enter this
     * bounded queue. Earlier templates keep their two cells; operating sites
     * have five. No chunk is loaded to find demand. */
    static void observe(ServerLevel level, CityLifeState state, InfrastructurePlan plan, long cycle) {
        if (!level.getServer().isSameThread() || !MunicipalPowerService.bound(state, plan)
                || state.repairs.size() >= 256 || cycle < 0) return;
        boolean changed = false;
        var sources=plan.allWaterFacilities().stream().filter(f->f.kind()==FacilityKind.GOVERNMENT).toList();
        if(sources.isEmpty())return;
        int first=(int)Math.floorMod(Math.floorDiv(level.getGameTime(),20)*8,sources.size());
        // Up to forty authored cisterns per ordinary pass; unloaded or late
        // cities cannot trigger a whole-map scan or starve behind the first.
        for(int offset=0;offset<Math.min(8,sources.size());offset++){
            var facility=sources.get((first+offset)%sources.size());
            if (!admitted(level, state, facility)) continue;
            for (var cell : MunicipalWaterFixtures.cells(facility)) {
                var pos = cell.position();
                if (cell.block() != Blocks.WATER_CAULDRON || state.repairs.size() >= 256
                        || !level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)
                        || !needsWater(level.getBlockState(pos)) || level.getBlockEntity(pos) != null) continue;
                var point = new Position(pos.getX(), pos.getY(), pos.getZ());
                boolean pending = state.repairs.values().stream().anyMatch(j -> j.facility.equals(facility.id())
                        && (!j.complete() || j.repairCargo != null && !j.emptyBucketCargo())
                        && j.blocks.subList(Math.min(j.cursor, j.blocks.size() - 1), j.blocks.size()).stream()
                            .anyMatch(b -> b.position().equals(point)));
                if (pending) continue;
                var original = new RepairBlock(point, "minecraft:water_cauldron", Map.of("level", "3"));
                var job = new RepairJob(UUID.randomUUID(), facility.id(), List.of(original), cycle, RepairWork.WATER_REFILL);
                state.repairs.put(job.id, job);
                changed = true;
            }
        }
        if (changed) { state.changed(); SocietyServices.changed(level.getServer()); }
    }

    static MunicipalRepairSupply.Input prepare(ServerLevel level, CityLifeState state,
                                               InfrastructurePlan.Facility facility, BlockPos pos) {
        if (!required(facility, pos) || !admitted(level, state, facility)
                || !writable(level, pos)
                || !needsWater(level.getBlockState(pos)) || level.getBlockEntity(pos) != null) return null;
        var barrel = MunicipalRepairSupply.storage(level, state, facility);
        if (barrel == null) return null;
        for (int slot = 0; slot < barrel.getContainerSize(); slot++) {
            var bucket = barrel.getItem(slot);
            if (bucket.getCount() == 1 && MunicipalRepairSupply.matches(bucket, Items.WATER_BUCKET))
                return new MunicipalRepairSupply.Input(MunicipalRepairSupply.locker(facility), barrel, slot,
                        new MunicipalRepairSupply.Required(Items.WATER_BUCKET, filled()));
        }
        return null;
    }

    /** The actual cauldron is compare-and-written after reserving one bucket.
     * The empty bucket returns to native inventory; failed writes refund the
     * unchanged water bucket, and no economic work is credited. */
    static boolean refill(ServerLevel level, CityLifeState state,
                          InfrastructurePlan.Facility facility, BlockPos pos) {
        var input = prepare(level, state, facility, pos);
        if (input == null) return false;
        var original = level.getBlockState(pos);
        boolean[] attempted={false};
        return MunicipalRepairSupply.exchangeForWrite(level, input, new ItemStack(Items.BUCKET), () -> {
                if(!admitted(level,state,facility)||!writable(level,pos)||!needsWater(original)||!observed(level,pos,original))return false;
                attempted[0]=true;
                return level.setBlock(pos,filled(),3)&&observed(level,pos,filled());
            },()->!attempted[0]||observed(level,pos,original),()->attempted[0]&&observed(level,pos,filled()));
    }

    private static boolean observed(ServerLevel level,BlockPos pos,BlockState state){
        return level.hasChunkAt(pos)&&level.getBlockEntity(pos)==null&&level.getBlockState(pos).equals(state);
    }

    /** Process one explicit refill without entering the air-only block repair
     * path. Replaced/full cisterns cancel work; unpaid cargo remains returnable. */
    static int advance(ServerLevel level, CityLifeState state, RepairJob job, long cycle) {
        if (job.work != RepairWork.WATER_REFILL || job.complete()
                || !level.getServer().isSameThread() || cycle <= job.observedCycle) return 0;
        var plan = InfrastructureServer.planFor(level).orElse(null);
        if (!MunicipalPowerService.bound(state, plan)) return 0;
        var facility = plan.facility(job.facility).orElse(null);
        var property = state.property(job.facility);
        var point = job.blocks.get(job.cursor).position();
        var pos = new BlockPos(point.x(), point.y(), point.z());
        if (!required(facility, pos) || property == null || !property.owner.equals(Owner.publicOwner(facility.countryId()))
                || property.renter != null) {
            finish(level, state, job); return 0;
        }
        if (!admitted(level, state, facility) || !level.hasChunkAt(pos)) return 0;
        if (!level.getWorldBorder().isWithinBounds(pos) || !needsWater(level.getBlockState(pos))
                || level.getBlockEntity(pos) != null) {
            finish(level, state, job); return 0;
        }
        if (!writable(level, pos)) { CityRepairCrew.release(level, state, job); return 0; }
        var company = CityRepairCrew.provider(level, state, job, property);
        if (company == null || state.publicBalance(property.country) < 1 || company.cash >= CityLifeState.MAX_MONEY) {
            CityRepairCrew.release(level, state, job); return 0;
        }
        if (prepare(level, state, facility, pos) == null) {
            if (!CityRepairProcurement.request(level, state, job)) CityRepairCrew.release(level, state, job);
            return 0;
        }
        var worker = CityRepairCrew.readyWorker(level, state, job, property, company);
        if (worker == null || !refill(level, state, facility, pos)) return 0;
        state.publicFunds.put(property.country, state.publicBalance(property.country) - 1);
        company.cash++;
        job.restored++;
        state.payWork(worker.id, cycle);
        // The work payment and full cistern are already real. Only the
        // original public bucket remainder can now create return duty.
        MunicipalBucketReturn.schedule(level,state,job,worker,facility);
        finish(level, state, job);
        MunicipalWaterService.refresh(level, state, plan);
        return 1;
    }

    private static void finish(ServerLevel level, CityLifeState state, RepairJob job) {
        job.cursor = job.blocks.size();
        if(!job.bucketReturnPending())CityRepairCrew.release(level, state, job);
        state.changed();
        SocietyServices.changed(level.getServer());
    }

    static String status(ServerLevel level, CityLifeState state, InfrastructurePlan.Facility facility, BlockPos pos) {
        if (level.hasChunkAt(pos) && !needsWater(level.getBlockState(pos)))
            return "Cistern contents changed; the queued refill will cancel without a work payment.";
        if (level.hasChunkAt(pos) && !writable(level, pos))
            return "Cistern refill paused while its position is protected.";
        var locker = MunicipalRepairSupply.locker(facility);
        return (prepare(level, state, facility, pos) == null ? "Awaiting " : "Available: ")
                + "one actual water bucket for cistern refill; empty bucket retained at "
                + locker.getX() + ", " + locker.getY() + ", " + locker.getZ() + ".";
    }
}
