"""Synthetic negative controls for accounting; not native performance evidence."""
from copy import deepcopy
from pathlib import Path
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import verify_modern_costs as cost


def synthetic_histogram(values):
    buckets = [0] * 64
    for value in values:
        buckets[value.bit_length()] += 1
    result = {"count": len(values), "sum_nanos": sum(values), "min_nanos": min(values, default=0),
              "max_nanos": max(values, default=0), "mean_nanos": sum(values) / len(values) if values else 0,
              "buckets": buckets}
    for percentile in (50, 95, 99):
        rank = max(1, (len(values) * percentile + 99) // 100)
        observed = sorted(values)[rank - 1] if values else 0
        result[f"p{percentile}_upper_nanos"] = cost.upper(observed.bit_length()) if values else 0
    return result


def synthetic_metrics(first, last):
    return {"first_game_tick": first, "last_game_tick": last,
            "server_ticks": synthetic_histogram([1000, 2000, 3000]),
            "transport_passes": synthetic_histogram([100, 300]),
            "transport_work_lists": 2, "transport_nonempty_work_lists": 1, "transport_returned_work_items": 3,
            "transport_max_work_items": 3, "transport_max_requested_budget": 8, "transport_budget_violations": 0,
            "resource_samples": 1, "loaded_chunk_holders_high_water": 50,
            "visible_entities_high_water": 7, "levels_high_water": 3, "resource_observation_nanos": 100,
            "sampled_jvm_heap_used_high_water_bytes": 128 * 1024 * 1024,
            "sampled_jvm_heap_committed_high_water_bytes": 256 * 1024 * 1024}


def synthetic_runtime_cost():
    windows = {name: synthetic_metrics(index * 3, index * 3 + 2) for index, name in enumerate(cost.WINDOWS)}
    total = deepcopy(windows["setup"])
    total.update(first_game_tick=0, last_game_tick=8,
                 server_ticks=synthetic_histogram([1000, 2000, 3000] * 3),
                 transport_passes=synthetic_histogram([100, 300] * 3))
    for field in cost.SUM_FIELDS:
        total[field] = sum(window[field] for window in windows.values())
    return {"schema": 1, "clock": "System.nanoTime", "observer": "native_head_return_v1",
            "dropped_sessions": 0, "unbalanced_contexts": 0, "active_ticks": 0,
            "active_transport_passes": 0, "observer_errors": 0,
            "environment": {"available_processors": 2, "heap_max_bytes": 1536 * 1024 * 1024,
                            "java_version": "21.0.13", "vm_name": "Test VM", "os_name": "Linux", "os_arch": "amd64",
                            "jvm_limits": ["-Xmx1536m", "-XX:ActiveProcessorCount=2"]},
            "limits": {"max_sessions": 4, "windows": 3, "histogram_buckets": 64, "resource_interval_ticks": 20},
            "sessions": [{"index": 1, "first_game_tick": 0, "last_game_tick": 5, "tick_samples": 6},
                         {"index": 2, "first_game_tick": 6, "last_game_tick": 8, "tick_samples": 3}],
            "totals": total, "windows": windows}


class ModernCostEvidenceTests(unittest.TestCase):
    def test_synthetic_accounting_contract_has_no_machine_speed_threshold(self):
        facts = cost.validate(synthetic_runtime_cost())
        self.assertEqual(facts["server_ticks"], 9)
        self.assertEqual(facts["returned_work_items"], 9)
        slow = synthetic_runtime_cost()
        for window in slow["windows"].values():
            window["server_ticks"] = synthetic_histogram([1_000_000_000, 2_000_000_000, 3_000_000_000])
        slow["totals"]["server_ticks"] = synthetic_histogram([1_000_000_000, 2_000_000_000, 3_000_000_000] * 3)
        cost.validate(slow)  # Correct timing can describe a slow run; it is not an FPS promise.

    def test_missing_empty_unfinished_or_failed_observation_is_rejected(self):
        changes = [lambda r: r.pop("windows"), lambda r: r.update(observer="manual_counter"),
                   lambda r: r.update(active_ticks=1), lambda r: r.update(active_transport_passes=1),
                   lambda r: r.update(observer_errors=1), lambda r: r.update(dropped_sessions=1),
                   lambda r: r.update(unbalanced_contexts=1),
                   lambda r: r["windows"]["journeys"].update(server_ticks=synthetic_histogram([])),
                   lambda r: r["windows"]["reopen"].update(resource_samples=0),
                   lambda r: r["totals"].update(transport_nonempty_work_lists=0, transport_returned_work_items=0)]
        for change in changes:
            with self.subTest(change=change):
                data = synthetic_runtime_cost(); change(data)
                with self.assertRaises(ValueError): cost.validate(data)

    def test_histogram_cannot_claim_false_count_sum_extrema_or_percentiles(self):
        changes = [lambda h: h.update(count=1), lambda h: h.update(sum_nanos=1),
                   lambda h: h.update(min_nanos=0), lambda h: h.update(max_nanos=300000),
                   lambda h: h.update(mean_nanos=float("nan")), lambda h: h.update(mean_nanos=float("inf")),
                   lambda h: h.update(p95_upper_nanos=2), lambda h: h["buckets"].__setitem__(0, 1),
                   lambda h: h.update(buckets=h["buckets"][:-1]), lambda h: h.update(sum_nanos=cost.LONG_MAX)]
        for change in changes:
            with self.subTest(change=change):
                value = synthetic_histogram([1000, 2000, 3000]); change(value)
                with self.assertRaises(ValueError): cost.histogram(value, "negative fixture")

    def test_real_work_budget_and_window_totals_cannot_be_invented(self):
        changes = [lambda r: r["totals"].update(transport_returned_work_items=10),
                   lambda r: r["totals"].update(transport_max_work_items=33),
                   lambda r: r["totals"].update(transport_budget_violations=1),
                   lambda r: r["totals"].update(loaded_chunk_holders_high_water=51),
                   lambda r: r["totals"].update(sampled_jvm_heap_used_high_water_bytes=1),
                   lambda r: r["windows"]["setup"].update(sampled_jvm_heap_used_high_water_bytes=0),
                   lambda r: r["windows"]["setup"].update(sampled_jvm_heap_committed_high_water_bytes=1),
                   lambda r: r["windows"]["reopen"].update(sampled_jvm_heap_committed_high_water_bytes=2**60),
                   lambda r: r["totals"].update(resource_observation_nanos=1),
                   lambda r: r["totals"].update(transport_work_lists=100),
                   lambda r: r["windows"]["setup"].update(transport_returned_work_items=0),
                   lambda r: r["sessions"][1].update(tick_samples=2),
                   lambda r: r["sessions"][1].update(index=1)]
        for change in changes:
            with self.subTest(change=change):
                data = synthetic_runtime_cost(); change(data)
                with self.assertRaises(ValueError): cost.validate(data)

    def test_observer_scope_and_runtime_limits_are_bounded(self):
        changes = [lambda r: r["environment"].update(available_processors=0),
                   lambda r: r["environment"].update(heap_max_bytes=True),
                   lambda r: r["environment"].update(jvm_limits=["-Dunrelated.private.setting=hidden"]),
                   lambda r: r["limits"].update(histogram_buckets=1_000_000),
                   lambda r: r["windows"].update(unbounded_extra_window=deepcopy(r["windows"]["setup"]))]
        for change in changes:
            with self.subTest(change=change):
                data = synthetic_runtime_cost(); change(data)
                with self.assertRaises(ValueError): cost.validate(data)


if __name__ == "__main__":
    unittest.main()
