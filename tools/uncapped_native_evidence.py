"""Require every current progression native fixture in each original runtime profile.
This verifies report coverage, not natural progression, rendered play or game balance.
"""
from pathlib import Path
import re
import xml.etree.ElementTree as ET

SOURCES = ('NativeUncappedLevelBatchGameTests', 'NativeUncappedStatChannelGameTests',
           'NativeCheckedManaGameTests', 'NativeUncappedIntegrationGameTests', 'NativeUncappedAdoptionGameTests', 'NativeUncappedEquipmentGameTests')
MARKER = Path('addon/src/main/java/com/huntersandgates/progression/NativeLevelBatchPlan.java')
COMMENTS = re.compile(r'"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'|//[^\n]*|/\*.*?\*/', re.S)
METHODS = re.compile(r'@GameTest\s*\([^)]*\)\s*public\s+static\s+void\s+([A-Za-z_$][\w$]*)\s*\(')

def expected_methods(root):
    result = []
    for name in SOURCES:
        path = Path(root)/'addon/src/gameTest/java/com/huntersandgates/test'/(name+'.java')
        source = path.read_text(encoding='utf-8')
        source = COMMENTS.sub(lambda m: '' if m.group().startswith(('//','/*')) else m.group(),source)
        found = [name.lower() for name in METHODS.findall(source)]
        if not found or len(found) != len(re.findall(r'@GameTest\b',source)):
            raise ValueError('Missing or unsupported annotated native progression fixtures: '+path.name)
        result += found
    if len(set(result)) != len(result):
        raise ValueError('Duplicate progression native test identities')
    return sorted(result)

def profile(expected, path):
    try:
        path = Path(path)
        if path.is_symlink() or path.stat().st_size > 16*1024*1024:
            raise ValueError('Linked or oversized native report')
        document = ET.parse(path).getroot()
        cases = {}
        for case in document.iter('testcase'):
            name = case.get('name','').lower()
            if name in expected:
                passed = case.get('classname','').startswith('huntersgates:') and case.get('status','run') in {'run','pass','passed'}
                passed &= all(case.find(tag) is None for tag in ['failure','error','skipped'])
                cases.setdefault(name,[]).append(passed)
        missing = [name for name in expected if name not in cases]
        duplicate = [name for name in expected if len(cases.get(name,[]))>1]
        failed = [name for name in expected if any(not x for x in cases.get(name,[]))]
        return {'status':'fail' if missing or duplicate or failed else 'pass',
                'expected':len(expected),'passed':sum(cases.get(name)==[True] for name in expected),
                'methods':expected,'missing':missing,'duplicate':duplicate,'nonpassing':failed}
    except (OSError,ValueError,ET.ParseError) as error:
        return {'status':'fail','error':str(error),'expected':len(expected),'passed':0}

def verify(root, full, without_society):
    if not (Path(root)/MARKER).is_file():
        return None
    try:
        methods = expected_methods(root)
    except (OSError,ValueError) as error:
        return {'schema':1,'status':'fail','error':str(error)}
    profiles = {'full':profile(methods,full),'without_optional_society':profile(methods,without_society)}
    return {'schema':1,'status':'pass' if all(p['status']=='pass' for p in profiles.values()) else 'fail',
            'scope':'controlled native components; no natural journey or rendered acceptance',
            'profiles':profiles}
