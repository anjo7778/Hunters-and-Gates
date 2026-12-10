"""Verify original native input API comparisons; not construction, travel or performance acceptance."""
from pathlib import Path
import argparse
import json
import math
import re
import xml.etree.ElementTree as ET

EXPECTED={
    'nativeroadpairmatchesoriginaltellusbridgeandcachesthecoordinate',
    'nativeroadpairspreparedconcurrentlymatcheveryoriginalserialcolumn',
    'nativeroadpairsourcealsopreservesoriginalcitysurvey',
    'nativeroadpairpreservesactualconstructionwrappersurvey',
}

def verify(xml, report, source, projection):
    xml,report=Path(xml),Path(report)
    if projection not in ('legacy','mercator') or re.fullmatch('[0-9a-f]{40}',source) is None:
        raise ValueError('Missing exact native source/projection selection')
    if xml.stat().st_size>2_000_000 or report.stat().st_size>32_768:
        raise ValueError('Oversized directed native evidence')
    cases=list(ET.parse(xml).getroot().iter('testcase'))
    if len(cases)!=4 or {case.get('name') for case in cases}!=EXPECTED or any(case.find(tag) is not None for case in cases for tag in ('failure','error','skipped')):
        raise ValueError('Missing, duplicate, failed or skipped original native input cases')
    data=json.loads(report.read_text(encoding='utf-8'))
    if type(data.get('schema')) is not int or data['schema']!=1 or data.get('scope')!='native_input_comparison_only' or data.get('source')!=source:
        raise ValueError('Missing or stale source-bound native input observation')
    if data.get('projection')!=projection or data.get('requested_projection')!=projection or data.get('native_tellus')!='0.8.4' or data.get('native_cityworld')!='7.3.1+hg.civilization.2':
        raise ValueError('Wrong actual native projection or pinned implementation')
    scale=data.get('world_scale')
    if type(scale) not in (int,float) or not math.isfinite(scale) or not 0<scale<=100000:
        raise ValueError('Invalid actual native scale')
    if not isinstance(data.get('serial_survey'),str) or re.fullmatch('[0-9a-f]{64}',data['serial_survey']) is None or data.get('prepared_survey')!=data['serial_survey']:
        raise ValueError('Prepared native city decisions differ from the original serial survey')
    counts=[data.get(key) for key in ('serial_requests','prepared_requests','serial_coordinates','prepared_coordinates','serial_columns','prepared_columns')]
    if any(type(value) is not int or not 9<=value<=25 for value in counts) or len(set(counts))!=1:
        raise ValueError('Speculative, missing or duplicate native coordinate reads')
    if any(type(data.get(key)) is not int or data[key]!=0 for key in ('serial_base_calls','prepared_base_calls')):
        raise ValueError('Native column pairing used duplicate individual height reads')
    if type(data.get('loaded_before')) is not int or not 0<=data['loaded_before']<=1_000_000 or type(data.get('loaded_after')) is not int or data['loaded_after']!=data['loaded_before']:
        raise ValueError('Detached native inputs changed loaded world chunks')
    wrapper=report.with_name('native-terrain-wrapper-result.json')
    if not 0<wrapper.stat().st_size<=32_768:
        raise ValueError('Missing or oversized actual construction-wrapper observation')
    actual=json.loads(wrapper.read_text(encoding='utf-8'))
    if (type(actual.get('schema')) is not int or actual['schema']!=1
            or actual.get('scope')!='actual_construction_wrapper_input_comparison_only'
            or actual.get('source')!=source or actual.get('projection')!=projection):
        raise ValueError('Wrong source, projection or actual wrapper scope')
    digest=actual.get('original_survey')
    if not isinstance(digest,str) or re.fullmatch('[0-9a-f]{64}',digest) is None or actual.get('paired_survey')!=digest:
        raise ValueError('Pairing changed the original construction-wrapper city decisions')
    values=[actual.get(key) for key in ('original_requests','paired_requests','original_coordinates','paired_coordinates','paired_columns')]
    if any(type(value) is not int or not 9<=value<=25 for value in values) or len(set(values))!=1:
        raise ValueError('Actual wrapper comparison changed or duplicated its finite coordinates')
    if (type(actual.get('original_wrapper_calls')) is not int or actual['original_wrapper_calls']!=2*values[0]
            or type(actual.get('paired_base_calls')) is not int or actual['paired_base_calls']!=0):
        raise ValueError('Original wrapper was bypassed or paired inputs repeated the two original reads')
    if (type(actual.get('loaded_before')) is not int or not 0<=actual['loaded_before']<=1_000_000
            or type(actual.get('loaded_after')) is not int or actual['loaded_after']!=actual['loaded_before']):
        raise ValueError('Actual wrapper comparison loaded or generated chunks')
    return data

if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('xml',type=Path);p.add_argument('report',type=Path);p.add_argument('--source',required=True);p.add_argument('--projection',choices=['legacy','mercator'],required=True);a=p.parse_args()
    verify(a.xml,a.report,a.source,a.projection)
    print('Verified four source-bound original native input cases in '+a.projection+'; full construction/startup acceptance remains separate')
