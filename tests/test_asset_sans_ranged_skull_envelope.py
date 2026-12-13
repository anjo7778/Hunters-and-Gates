"""Actual licensed asset bounds; arithmetic cannot replace native rendered proof."""
from pathlib import Path
import hashlib,itertools,json,math,re,struct,unittest

ROOT=Path(__file__).resolve().parents[1]
ASSETS=ROOT/'addon/src/main/resources/assets/huntersgates'
JAVA=ROOT/'addon/src/main/java/com/huntersandgates'

def vector(value):
    if not isinstance(value,list) or len(value)!=3 or any(type(x) not in (int,float) or not math.isfinite(x) for x in value):
        raise ValueError('Finite native three-vector required')
    return tuple(value)

def vectors(value):
    if isinstance(value,list):return [vector(value)]
    if not isinstance(value,dict) or not value:raise ValueError('Explicit bounded linear keyframes required')
    if 'vector' in value:
        if set(value)!={'vector'}:raise ValueError('Unaudited interpolation or expression')
        return [vector(value['vector'])]
    result=[]
    for key,row in value.items():
        if not math.isfinite(float(key)):raise ValueError('Finite original animation time required')
        result.extend(vectors(row))
    return result

def norm(value):return math.sqrt(sum(x*x for x in value))
def distance(a,b):return norm(tuple(x-y for x,y in zip(a,b)))

def triangle_envelope(geometry,animations):
    bones=geometry['minecraft:geometry'][0]['bones'];by={b['name']:b for b in bones}
    if len(by)!=len(bones):raise ValueError('Duplicate bone')
    positions={name:0.0 for name in by};scales={name:1.0 for name in by}
    for animation in animations['animations'].values():
        for name,channels in animation.get('bones',{}).items():
            if name not in by or not set(channels)<= {'position','rotation','scale'}:raise ValueError('Unaudited animation channel')
            for channel,value in channels.items():
                values=vectors(value)
                if channel=='position':positions[name]=max(positions[name],*(norm(v) for v in values))
                elif channel=='scale':
                    if any(x<0 or x>1 for v in values for x in v):raise ValueError('Unaudited scale amplification')
                    scales[name]=max(scales[name],*(x for v in values for x in v))
    bounds=[]
    for bone in bones:
        vector(bone['pivot'])
        for cube in bone.get('cubes',[]):
            lo=vector(cube['origin']);size=vector(cube['size']);pivot=vector(cube.get('pivot',bone['pivot']));inflate=cube.get('inflate',0)
            if type(inflate) not in (int,float) or not math.isfinite(inflate) or any(x<0 for x in size):raise ValueError('Invalid cube')
            # Triangle inequality covers EVERY cube rotation/order/sign and
            # every continuous interpolated bone rotation, not sampled poses.
            radius=distance(pivot,bone['pivot'])+max(distance(tuple(lo[i]-inflate if bits[i]==0 else lo[i]+size[i]+inflate for i in range(3)),pivot) for bits in itertools.product((0,1),repeat=3))
            current=bone;seen=set()
            while current:
                name=current['name']
                if name in seen:raise ValueError('Cyclic bone hierarchy')
                seen.add(name);parent=current.get('parent')
                if parent is not None and parent not in by:raise ValueError('Missing original parent')
                parent=by.get(parent)
                radius=radius*scales[name]+positions[name]+distance(current['pivot'],parent['pivot'] if parent else (0,0,0))
                current=parent
            # Original model units -> blocks, wrapper muzzle offset, then
            # pinned Gecko non-living proxy's .01-block render translation.
            bounds.append((radius+6.5)/16+.01)
    if not bounds or len(bounds)>1024:raise ValueError('Original bounded nonempty mesh required')
    return max(bounds)

class OriginalSkullEnvelope(unittest.TestCase):
    def test_all_original_animated_meshes_fit_actual_native_skull_clearance(self):
        geo=(ASSETS/'geo/sans/gaster_blaster.geo.json').read_bytes();anim=(ASSETS/'animations/sans/gaster_blaster.animation.json').read_bytes()
        self.assertEqual(hashlib.sha256(geo).hexdigest(),'76c3eaa29d6d1bf806271902d0c3d79341793055c9ce2bc5c7bc9d7a3957b755')
        self.assertEqual(hashlib.sha256(anim).hexdigest(),'3890ed2f3b22b1dffed97d6671b360013dfe6b9ba1f999c4338306a1b003da8e')
        bound=triangle_envelope(json.loads(geo),json.loads(anim))
        source=(JAVA/'families/sans/ranged/RangedBlasterGeometryPlan.java').read_text()
        match=re.search(r'\.495,([.\d]+)f,RangedDevelopmentLimits.STANDARD_CHARGE_TICKS',source);self.assertIsNotNone(match)
        standard=struct.unpack('f',struct.pack('f',float(match[1])))[0]
        match=re.search(r'\.495\*RangedDevelopmentLimits.TITAN_VISUAL_SCALE,([.\d]+)f,RangedDevelopmentLimits.TITAN_CHARGE_TICKS',source);self.assertIsNotNone(match)
        titan=struct.unpack('f',struct.pack('f',float(match[1])))[0]
        self.assertAlmostEqual(titan/standard,2.5,places=6)
        self.assertAlmostEqual(standard,.13,places=6)
        self.assertAlmostEqual(titan,.325,places=6)
        full=re.search(r'this==STANDARD\?([.\d]+)f:([.\d]+)f',source)
        self.assertIsNotNone(full)
        wide,giant=(struct.unpack('f',struct.pack('f',float(x)))[0] for x in full.groups())
        self.assertAlmostEqual(wide,.35,places=6)
        self.assertGreater(wide,titan)
        self.assertAlmostEqual(giant/wide,2.5,places=6)
        self.assertIn('fullSize?1.33*(this==STANDARD?1:RangedDevelopmentLimits.TITAN_VISUAL_SCALE)',source)
        self.assertLess(bound*wide,1.33)
        self.assertLess(bound*giant,1.33*2.5)
        self.assertLess(bound*standard,.495)
        self.assertLess(bound*titan,.495*2.5)
        self.assertGreater(bound*.6,.495)
        self.assertGreater(bound*1.5,.495*2.5)
        # The original .6/1.5 values demonstrably fail this same bound.
        self.assertGreater(bound*.6,.35);self.assertGreater(bound*1.5,.875)

    def test_nonnumeric_or_overshooting_animation_cannot_silently_qualify(self):
        for value in ({'vector':['query.life_time',0,0]},{'0':{'vector':[0,0,0],'lerp_mode':'catmullrom'}},{'nan':{'vector':[0,0,0]}}):
            with self.assertRaises((ValueError,TypeError)):vectors(value)

if __name__=='__main__':unittest.main()
