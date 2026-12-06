from pathlib import Path
from fractions import Fraction as F
import hashlib, json, math

ROOT = Path(__file__).resolve().parent
PINS = {
    'formation_arena.nbt': '81fb312678bac757e7593419905fa0c4538bb135',
    'inspect_template.py': '0379568304953878f3bccadff3634b1ae3d87860',
    'template-decoded.json': '3467b0ff36b4d61b65229ef394abaee9c8e31ea2',
    'template-summary.json': '952432b85fe3cd905c4d86a136f8f8c857cf95d8',
    'canonical-fixture.java': '20d185b9eb119f73d64054209d195798aa3f29c9',
    'full-snapshot.json': 'f54676ab26ffdd3f33374b138eb62170040c78c0',
    'without-snapshot.json': '94c7f08d94eae7b21d35f8ceef7bc8f5d16381fb',
}
checks = {}
def check(group, condition):
    if not condition:
        raise AssertionError(group)
    checks[group] = checks.get(group, 0) + 1
def identity(b):
    return {'size_bytes': len(b), 'sha256': hashlib.sha256(b).hexdigest(),
            'git_blob': hashlib.sha1(b'blob '+str(len(b)).encode()+b'\0'+b).hexdigest()}
inputs = {}
bodies = {}
for name, sha in PINS.items():
    b = (ROOT/name).read_bytes()
    check('input_identity', identity(b)['git_blob'] == sha)
    inputs[name] = identity(b)
    bodies[name] = b
template = json.loads(bodies['template-decoded.json'])
summary = json.loads(bodies['template-summary.json'])
check('decoded_template', summary['compressed_identity'] == inputs['formation_arena.nbt'])
check('decoded_template', summary['full_nbt_consumed'] is True)
check('decoded_template', template['size'] == [32, 16, 32])
check('decoded_template', template['entities'] == [])
check('decoded_template', template['palette'] == [{'Name':'minecraft:stone'}, {'Name':'minecraft:air'}])
check('decoded_template', len(template['blocks']) == 32*16*32)
cells = {}
for row in template['blocks']:
    x, y, z = row['pos']
    check('complete_cell_volume', (x,y,z) not in cells and 0 <= x < 32 and 0 <= y < 16 and 0 <= z < 32)
    check('complete_cell_volume', row['state'] == (0 if y == 0 else 1))
    check('complete_cell_volume', set(row) == {'pos','state'})
    cells[x,y,z] = row['state']
check('decoded_template', len(cells) == 32*16*32)
source = bodies['canonical-fixture.java'].decode('utf-8')
source_literals = [
    '@GameTest(template = "formation_arena", batch = "native_entity_departure", timeoutTicks = 100)\n    public static void nativeTournamentReturnMovesOnlyAfterSectionTraversal(GameTestHelper h)',
    'var start = f.actor.position();',
    'var destination = start.add(start.x - f.chunk.getMinBlockX() < 8 ? 10 : -10, 0, 0);',
    'h.assertTrue(!new ChunkPos(BlockPos.containing(destination)).equals(f.chunk), "Saved native return crosses a real section boundary");',
    'var floor = BlockPos.containing(destination).below();',
    'f.floor = floor; f.oldFloor = f.level.getBlockState(floor); f.level.setBlock(floor, Blocks.STONE.defaultBlockState(), 2);',
    'h.assertTrue(com.huntersandgates.platform.PowerTargets.standable(f.actor, destination),',
    'var point = h.absolutePos(new BlockPos(16, 2, 16)); chunk = new ChunkPos(point);',
    'actor.setPos(chunk.getMinBlockX() + 8.5, point.getY(), chunk.getMinBlockZ() + 8.5);',
    'actor.setNoAi(true); actor.setNoGravity(true);',
    'if (floor != null) level.setBlock(floor, oldFloor, 2);',
]
literal_bindings = []
for text in source_literals:
    check('source_literals', source.count(text) == 1)
    at = source.index(text)
    literal_bindings.append({'start_utf16':at, 'end_utf16':at+len(text),
        'line':source.count('\n',0,at)+1,'text':text})
check('source_literals', source.isascii())

# These observed extents are conservative fixed arithmetic inputs, not new entity queries.
half = F('0.300000012')
height = F('1.8')
observed = []
for name in ['full-snapshot.json','without-snapshot.json']:
    s = json.loads(bodies[name])
    start = list(map(F,s['original_start']))
    dest = list(map(F,s['original_destination']))
    box = list(map(F,s['observation']['translated_body']))
    check('observed_body_bounds', dest == [start[0]-10,start[1],start[2]])
    check('observed_body_bounds', start[0] % 16 == F('8.5') and start[2] % 16 == F('8.5'))
    check('observed_body_bounds', box[1] == dest[1])
    check('observed_body_bounds', 0 < box[4]-box[1] <= height)
    check('observed_body_bounds', all(0 < distance <= half for distance in
          [dest[0]-box[0],box[3]-dest[0],dest[2]-box[2],box[5]-dest[2]]))
    observed.append({'input':name,'original_start':s['original_start'],
        'original_destination':s['original_destination'],'translated_body':s['observation']['translated_body']})

def rot(turn,x,z):
    return [(x,z),(-z,x),(-x,-z),(z,-x)][turn]
def decimal(v):
    # Every retained rational terminates in decimal; float is used only to format this proof.
    return format(float(v),'.12f').rstrip('0').rstrip('.')
def voxels(lo,hi):
    return range(math.floor(lo),math.ceil(hi))

rotation_rows = []
scenario_count = 0
old_outside_count = 0
all_x, all_z, all_body_x, all_body_z = [], [], [], []
for turn in range(4):
    positions = [rot(turn,x,z) for x in [0,31] for z in [0,31]]
    min_x = min(x for x,z in positions); min_z = min(z for x,z in positions)
    anchor_x,anchor_z = rot(turn,16,16)
    offset_x,offset_z = anchor_x-min_x,anchor_z-min_z
    check('rotation_footprint', offset_x in [15,16] and offset_z in [15,16])
    normalized = {}
    for (x,y,z),state in cells.items():
        wx,wz=rot(turn,x,z)
        normalized[wx-min_x,y,wz-min_z]=state
    check('rotation_footprint', len(normalized)==32*16*32)
    old_bad_residues=[]
    new_x_values=[]
    for rx in range(16):
        # Translate this model so the already-computed integer anchor has world X=rx.
        # Any other anchor with this residue differs by an integral number of chunks.
        start_x_world=F('8.5')
        start_x_local=F(offset_x)+F('8.5')-rx
        old_x_local=start_x_local-10
        old_inside=0 <= old_x_local-half and old_x_local+half <= 32
        if not old_inside:
            old_bad_residues.append(rx)
        direction=10 if start_x_world < rx else -10
        proposed_x=start_x_local+direction
        new_x_values.append(proposed_x)
        check('all_x_residues', (start_x_world < 8) is False)
        check('all_x_residues', direction == (10 if rx >= 9 else -10))
        check('all_x_residues', math.floor((start_x_world+direction)/16) != 0)
        check('all_x_residues', abs(direction) == 10)
        check('all_x_residues', direction*(rx-start_x_world)>0)
        for rz in range(16):
            scenario_count+=1
            start_z_local=F(offset_z)+F('8.5')-rz
            lo=(proposed_x-half,F(2),start_z_local-half)
            hi=(proposed_x+half,F(2)+height,start_z_local+half)
            check('all_placement_bodies', 0 <= lo[0] < hi[0] <= 32 and 1 <= lo[1] < hi[1] <= 16 and 0 <= lo[2] < hi[2] <= 32)
            for x in voxels(lo[0],hi[0]):
                for y in voxels(lo[1],hi[1]):
                    for z in voxels(lo[2],hi[2]):
                        check('all_body_voxels_authored_air', normalized[x,y,z] == 1)
            floor=(math.floor(proposed_x),1,math.floor(start_z_local))
            check('support_write_stays_owned', normalized[floor] == 1)
            check('fixed_geometry', math.floor(F('8.5')/16)==0 and F(2)==lo[1])
            if not old_inside:
                old_outside_count+=1
            all_x.append(proposed_x);all_z.append(start_z_local)
            all_body_x.extend([lo[0],hi[0]]);all_body_z.extend([lo[2],hi[2]])
    rotation_rows.append({'quarter_turns':turn,'anchor_offset_from_min':[offset_x,offset_z],
        'old_outside_x_residues':old_bad_residues,
        'old_outside_placement_count':len(old_bad_residues)*16,
        'proposed_center_x_range':[decimal(min(new_x_values)),decimal(max(new_x_values))]})
check('totals',scenario_count==1024 and old_outside_count==96)
check('totals',(min(all_x),max(all_x))==(F('5.5'),F('25.5')))
check('totals',(min(all_z),max(all_z))==(F('8.5'),F('24.5')))
proof={
 'schema':1,'status':'PASS_CONDITIONAL_ALL_PLACEMENT_GEOMETRY',
 'kind':'source_only_exact_template_and_alignment_theorem',
 'inputs':inputs,'checks':sum(checks.values()),'check_groups':checks,
 'source_literal_bindings':literal_bindings,
 'template':{'size':[32,16,32],'complete_cells':16384,'stone_y0':1024,
             'air_y1_through15':15360,'template_entities':0},
 'placement_contract':[
   'Model only: absolutePos(16,2,16) is the same integer quarter-turn-plus-translation placement used for the template blocks.',
   'All four horizontal quarter turns, arbitrary integer placement translation and all 16x16 independent anchor chunk residues are covered.',
   'No exact GameTestHelper/StructureTemplate transform source or assertion-coordinate mapping was available in this evidence scope.'
 ],
 'formula':{
   'original':'start.x - chunkMinX < 8 ? +10 : -10',
   'original_actual_offset':'8.5, so the condition is always false under the fixture construction',
   'proposed':'start.x < retainedAnchor.getX() ? +10 : -10',
   'retained_anchor':'the existing h.absolutePos(new BlockPos(16,2,16)) result; no second helper or world query',
   'x_footprint_offset':'pX + 8.5 - rx + direction; pX in {15,16}, rx in {0..15}',
   'z_footprint_offset':'pZ + 8.5 - rz; pZ in {15,16}, rz in {0..15}'},
 'scenario_count':scenario_count,'original_outside_footprint_cases':old_outside_count,
 'rotations':rotation_rows,
 'conservative_body':{'half_width':decimal(half),'height':decimal(height),
    'destination_center_x_range':[decimal(min(all_x)),decimal(max(all_x))],
    'destination_center_z_range':[decimal(min(all_z)),decimal(max(all_z))],
    'body_x_range':[decimal(min(all_body_x)),decimal(max(all_body_x))],
    'body_z_range':[decimal(min(all_body_z)),decimal(max(all_body_z))],
    'body_y_range':['2','3.8'],'support_cell_y':'1'},
 'observed_body_inputs':observed,
 'limits':[
   'The theorem establishes containment in authored air under the explicit placement model; it does not identify the actual failure collider.',
   'The XML failure prefix is not used as a structure origin or helper origin.',
   'Template entities are empty, but live block updates, entities, native collision shapes and world state are not measured here.',
   'The original standable guard remains authoritative; no collision, loading, floor, liquid or sturdy check may be removed.',
   'No production source edit, JVM/native execution, new original request, actor, terrain-clearing operation, deadline or bound change occurred.'
 ]}
out=json.dumps(proof,indent=2,ensure_ascii=True)+'\n'
(ROOT/'geometry-proof.json').write_text(out,encoding='utf-8')
print(json.dumps({'status':proof['status'],'checks':proof['checks'],'scenarios':scenario_count,
                  'old_outside':old_outside_count,'proof_identity':identity(out.encode())}))

