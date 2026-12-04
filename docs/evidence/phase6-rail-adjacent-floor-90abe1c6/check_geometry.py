"""Static arithmetic controls; does not compile or execute Java/native code."""
import json
from pathlib import Path


def contains(box, point):
    x, y, z = point
    return box[0] <= x <= box[3] and box[1] - .75 <= y <= box[4] + .75 and box[2] <= z <= box[5]


def candidate_segment(floors, goal, start, end):
    # Direct transcription of reviewed 90abe railFloorSegment arithmetic.
    if start[1] != end[1] or not contains(goal, end):
        return False
    intervals, supported = [], False
    for count, box in enumerate(floors, 1):
        if count > 32:
            return False
        if box[4] != goal[4] or box[0] >= box[3] or box[2] >= box[5]:
            continue
        if not contains(box, ((box[0] + box[3]) / 2, start[1], (box[2] + box[5]) / 2)):
            continue
        supported |= contains(box, start)
        enter, leave = 0., 1.
        for axis, lo, hi in ((0, 0, 3), (2, 2, 5)):
            delta = end[axis] - start[axis]
            if delta == 0:
                if not box[lo] <= start[axis] <= box[hi]:
                    enter, leave = 1., 0.
                    break
            else:
                a, b = (box[lo] - start[axis]) / delta, (box[hi] - start[axis]) / delta
                enter, leave = max(enter, min(a, b)), min(leave, max(a, b))
        if enter <= leave:
            intervals.append((enter, leave))
    if not supported:
        return False
    covered = 0.
    for enter, leave in sorted(intervals):
        if enter > covered:
            return False
        covered = max(covered, leave)
        if covered >= 1:
            return True
    return False


def independent_exact_coverage(floors, goal, start, end):
    # Different oracle: partition by exact rational axis-boundary crossings and
    # test every endpoint and open interval midpoint, rather than merge clips.
    from fractions import Fraction as F
    boxes = [b for b in floors if b[4] == goal[4] and b[0] < b[3] and b[2] < b[5]
             and b[1] - .75 <= start[1] <= b[4] + .75]
    if len(floors) > 32 or start[1] != end[1] or not contains(goal, end):
        return False
    s, t = [F(x) for x in start], [F(x) for x in end]
    cuts = {F(0), F(1)}
    for b in boxes:
        for axis, lo, hi in ((0, 0, 3), (2, 2, 5)):
            delta = t[axis] - s[axis]
            if delta:
                for edge in (b[lo], b[hi]):
                    ratio = (F(edge) - s[axis]) / delta
                    if 0 <= ratio <= 1:
                        cuts.add(ratio)
    cuts = sorted(cuts)
    probes = cuts + [(a + b) / 2 for a, b in zip(cuts, cuts[1:])]
    for ratio in probes:
        point = [a + ratio * (b - a) for a, b in zip(s, t)]
        if not any(F(b[0]) <= point[0] <= F(b[3]) and F(b[2]) <= point[2] <= F(b[5]) for b in boxes):
            return False
    return True


def run():
    main = (-1.125, 1., -1., 1.125, 1., 1.)
    strip = (1.125, 1., -.875, 1.25, 1., .875)
    original = (1.1596342431302924, 1., .6089318835359452)
    half = .6000000238418579 / 2 + 1e-4
    target = (main[3] - half, 1., original[2])
    half_gap = (1.125 + 1e-8, 1., -.875, 1.25, 1., .875)
    cases = [
        ('recorded_strip_to_actual_main_floor', [main, strip], main, original, target, True),
        ('same_floor_ordinary_small_input', [main], main, (0., 1., 0.), (.25, 1., 0.), True),
        ('reverse_direction_touching_seam', [main, strip], strip, (1., 1., 0.), (1.2, 1., 0.), True),
        ('positive_gap_is_not_bridged', [main, half_gap], main, original, target, False),
        ('different_height_strip_is_not_bridge', [main, (1.125, 1.01, -.875, 1.25, 1.01, .875)], main, original, target, False),
        ('missing_start_support', [main], main, original, target, False),
        ('goal_outside_goal_floor', [main, strip], main, original, (1.2, 1., 0.), False),
        ('vertical_step_is_not_flat_segment', [main, strip], main, original, (target[0], 1.01, target[2]), False),
        ('exact_32_box_cap', [main] * 31 + [strip], main, original, target, True),
        ('over_32_box_cap', [main] * 32 + [strip], main, original, target, False),
        ('diagonal_crossing_uncovered_hole', [(0.,1.,0.,.2,1.,1.), (.8,1.,0.,1.,1.,1.)],
            (.8,1.,0.,1.,1.,1.), (.1,1.,.1), (.9,1.,.9), False),
    ]
    results = []
    for name, boxes, goal, start, end, expected in cases:
        actual = candidate_segment(boxes, goal, start, end)
        oracle = independent_exact_coverage(boxes, goal, start, end)
        assert actual == oracle == expected, (name, actual, oracle, expected)
        results.append({'name': name, 'expected': expected, 'arithmetic': actual, 'exact_partition_oracle': oracle})
    assert contains(strip, original) and not contains(main, original)
    assert strip[0] + half >= strip[3] - half
    assert main[0] + half <= target[0] <= main[3] - half
    assert main[2] + half <= target[2] <= main[5] - half
    distance = sum((a - b) ** 2 for a, b in zip(original, target)) ** .5
    assert 0 < distance <= .5
    result = {'schema': 1, 'scope': 'Python arithmetic and exact-rational coverage only; no Java/native execution',
              'source_blob': '90abe1c61bc6486aa0676e028c58e7e11b5a1581',
              'cases': results, 'cases_passed': len(results), 'original_local_point': original,
              'goal_for_recorded_point': target, 'distance': distance,
              'earlier_same_leg_actual_body_width': .6000000238418579,
              'old_containing_floor_has_no_inset_target': True,
              'old_return_branch_or_packet_timer_observed': False}
    output = Path(__file__).with_name('geometry-controls.json')
    output.write_text(json.dumps(result, indent=2) + '\n')
    print(json.dumps({'passed': len(results), 'target': target, 'distance': distance, 'output': str(output)}))


if __name__ == '__main__':
    run()
