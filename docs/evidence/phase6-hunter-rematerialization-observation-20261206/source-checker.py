from pathlib import Path
import collections, hashlib, json, re, xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parent
checks = []
def check(label, value):
    if not value:
        raise AssertionError(label)
    checks.append(label)
def identity(value):
    data = value if isinstance(value, bytes) else value.encode('utf-8')
    return {'size_bytes': len(data), 'sha256': hashlib.sha256(data).hexdigest(),
            'git_blob': hashlib.sha1(b'blob '+str(len(data)).encode()+b'\0'+data).hexdigest()}
def read(name):
    return (ROOT/name).read_text(encoding='utf-8')
def compact_tokens(text):
    return re.findall(r'"(?:\\.|[^"\\])*"|\w+|[^\s]', text)
def split_args(text):
    parts=[]; start=0; depth=0; quoted=False; escaped=False
    for i,c in enumerate(text):
        if quoted:
            if escaped: escaped=False
            elif c=='\\': escaped=True
            elif c=='"': quoted=False
        elif c=='"': quoted=True
        elif c=='(': depth+=1
        elif c==')': depth-=1
        elif c==',' and depth==0:
            parts.append(text[start:i].strip());start=i+1
    return parts+[text[start:].strip()]
def erase_taps(text):
    for method,index in [('test',2),('wallet',1)]:
        marker='RematerializationObservation.'+method+'('
        while marker in text:
            start=text.index(marker); inner=start+len(marker); depth=1; end=inner
            while depth:
                if text[end]=='(': depth+=1
                elif text[end]==')': depth-=1
                end+=1
            args=split_args(text[inner:end-1])
            check('transparent_'+method+'_'+str(start),args[0]=='rematerializationObservation' and len(args)==index+1)
            text=text[:start]+args[index]+text[end:]
    return text
def apply_patch(source, patch, reverse=False):
    lines=source.splitlines(True); out=[]; cursor=0; rows=patch.splitlines(True); i=2
    while i<len(rows):
        header=re.fullmatch(r'@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@.*\n',rows[i])
        check('unified_header_'+str(i)+'_'+str(reverse),header is not None)
        start=int(header.group(3 if reverse else 1))-1
        out.extend(lines[cursor:start]);cursor=start;i+=1
        while i<len(rows) and not rows[i].startswith('@@ '):
            sign,text=rows[i][0],rows[i][1:]
            if reverse: sign={'-':'+','+':'-',' ':' '}[sign]
            if sign in (' ','-'):
                check('unified_context_'+str(i)+'_'+str(reverse),cursor<len(lines) and lines[cursor]==text);cursor+=1
            if sign in (' ','+'):out.append(text)
            i+=1
    out.extend(lines[cursor:]);return ''.join(out)

inputs=json.loads(read('inputs.json'))
before=read('Fixture.before.java');after=read('NativeTransportHunterCityTravelGameTests.java')
edits=json.loads(read('edits.json'));patch=read('change.patch')
for name,source in [('baseline',before),('candidate',after),('derivation',read('edits.json')),('analysis',read('analysis.json')),
                    ('literals',read('literal-binding.json')),('source_reads',read('source-reads.json')),
                    ('modern_workflow',read('workflow.yml')),('build',read('build.gradle'))]:
    check('identity_'+name,identity(source)==inputs[name])
check('exact_two_spans',len(edits['edits'])==2)
current=before
for i,edit in enumerate(edits['edits']):
    at=edit['at'];old=edit['before'];new=edit['after']
    check('span_forward_'+str(i),current[at:at+len(old)]==old)
    current=current[:at]+new+current[at+len(old):]
check('complete_forward',current==after)
for i,edit in reversed(list(enumerate(edits['edits']))):
    at=edit['at'];old=edit['before'];new=edit['after']
    check('span_inverse_'+str(i),current[at:at+len(new)]==new)
    current=current[:at]+old+current[at+len(new):]
check('complete_inverse',current==before)
check('unified_forward',apply_patch(before,patch)==after)
check('unified_inverse',apply_patch(after,patch,True)==before)
old_guard=edits['edits'][0]['before'];new_guard=edits['edits'][0]['after']
old_expr=old_guard.split('helper.assertTrue(',1)[1].rsplit(',\n',1)[0]
new_expr=new_guard.split('boolean rematerializationValid=',1)[1].split(';',1)[0]
check('original_lazy_expression_tokens',compact_tokens(erase_taps(new_expr))==compact_tokens(old_expr))
check('five_original_lazy_terms',old_expr.count('&&')==new_expr.count('&&')==4)
check('original_assertion_message',re.findall(r'"(?:\\.|[^"\\])*"',old_guard)==re.findall(r'"(?:\\.|[^"\\])*"',new_guard))
check('assertion_result_exact','helper.assertTrue(rematerializationValid,RematerializationObservation.message(rematerializationObservation,rematerializationValid,' in new_guard)
check('capture_after_original_lookup',after.index('HunterEntity rematerialized=(HunterEntity)level.getEntity(viewId);')<after.index('var rematerializationObservation='))
for call in sorted(set(re.findall(r'\b(?:helper|level|HunterPresenceManager|HunterCityTravel|TransportHunterBridge|SocietyServices|GateEntryManager|profile|fixture|bus|original|rematerialized)\.[A-Za-z_$][\w$]*\s*\(',before))):
    check('original_call_count_'+call,before.count(call)==after.count(call))
for literal in ['timeoutTicks=500','if(++ticks[0]>=480)','}catch(RuntimeException|Error failure){finished[0]=true;cleanup.run();throw failure;}',
                'profile.marketGold=1_000','profile.marketGold==980']:
    check('original_literal_'+literal,before.count(literal)==after.count(literal) if literal!='profile.marketGold==980' else before.count(literal)==2 and after.count(literal)==1)
helper=edits['edits'][1]['after']
check('holder_primitives_only',re.findall(r'private (int|long|boolean) [^;]+;',helper)==['int','long','boolean'])
check('no_native_query_in_helper',not any(token in helper for token in ['level.','profile.marketGold','getEntity(','getVehicle(','profileFor(','getUUID(','getGameTime(','currentTimeMillis(','nanoTime(']))
check('int_identity_overload','private static int wallet(RematerializationObservation observation,int original)' in helper and 'rememberWallet(observation,original);return original;' in helper)
check('long_identity_overload','private static long wallet(RematerializationObservation observation,long original)' in helper)
check('normal_false_only','if(valid)return original;' in helper and helper.count('return original;')==6)
check('one_attempt_latch','if(observation!=null){if(observation.emitted)return original;observation.emitted=true;}' in helper)
check('observer_throwables_contained',helper.count('catch(Throwable ignored)')==7)
check('no_io_retry',helper.count('Files.writeString(')==1 and helper.count('System.out.println(')==1)
check('create_new_only','StandardOpenOption.CREATE_NEW,java.nio.file.StandardOpenOption.WRITE' in helper and 'TRUNCATE_EXISTING' not in helper)
check('full_profile','case "gametest-world" -> "full";' in helper)
check('without_profile','case "gametest-without-society" -> "without-society";' in helper)
check('unknown_profile_skips_file','default -> null;' in helper and 'if(profile!=null)' in helper)
check('profile_parent_directory','cwd.getParent().resolve("modern-native-evidence")' in helper)
check('modern_upload_unchanged','path: addon/build/modern-native-evidence/' in read('workflow.yml'))
check('game_directory_binding',"(withoutSociety ? 'gametest-without-society' : 'gametest-world')" in read('build.gradle') and 'gameDirectory = layout.buildDirectory.dir(gameTestDirectoryName).get().asFile' in read('build.gradle'))
check('hard_output_guards','length>2048||widest>512' in helper and 'complete_component_bound' in helper)

# Interpret only the fixed Java string concatenation that produces the packet.
builder=helper.split('String pretty=',1)[1].split(';',1)[0]
terms=re.split(r'\+(?=(?:[^"\\]*(?:\\.[^"\\]*)*"[^"\\]*(?:\\.[^"\\]*)*")*[^"\\]*$)',builder)
# The source contains only literals and six exact scalar expression tokens here.
allowed={'state','evaluated','passed','walletObserved','wallet','(observation!=null&&observation.observerError)'}
parts=[]
for term in terms:
    term=term.strip()
    if term.startswith('"'):parts.append(('literal',json.loads(term)))
    else:
        check('builder_scalar_'+term,term in allowed);parts.append(('value',term))
def render(state,evaluated,passed,wallet_observed,wallet,error):
    values={'state':state,'evaluated':'null' if evaluated is None else json.dumps(str(evaluated)),
            'passed':'null' if passed is None else json.dumps(str(passed)),
            'walletObserved':str(wallet_observed).lower(),'wallet':json.dumps(str(wallet)) if wallet_observed else 'null',
            '(observation!=null&&observation.observerError)':str(error).lower()}
    return ''.join(value if kind=='literal' else values[value] for kind,value in parts)
cases=[]
def model(name,args):
    pretty=render(*args);decoded=json.loads(pretty);compact=pretty.replace('\n','')
    widest=max(map(len,pretty.split('\n')))
    check('ascii_'+name,pretty.isascii())
    check('roundtrip_'+name,json.loads(compact)==decoded)
    check('bound_'+name,len(pretty.encode())<=2048 and widest<=512)
    if args[3]:check('decimal_wallet_'+name,decoded['wallet_value']==str(args[4]))
    cases.append({'name':name,'identity':identity(pretty),'pretty_line_max':widest,'compact_bytes':len(compact.encode()),
                  'complete_log_line_bytes':len(('HG_NATIVE_HUNTER_REMATERIALIZATION '+compact+'\n').encode()),'raw':pretty})
for bit in [1,2,4,8]:model('normal_first_false_'+str(bit),('captured',bit*2-1,bit-1,False,None,False))
model('normal_wallet_min_false',('captured',31,15,True,-9223372036854775808,False))
model('normal_wallet_max_false',('captured',31,15,True,9223372036854775807,False))
model('observer_unavailable',('unavailable',None,None,False,None,False))
model('observer_partial',('partial',31,15,True,-9223372036854775808,True))
refusal=re.search(r'\n\s+pretty=("(?:\\.|[^"\\])*");',helper).group(1)
refusal=json.loads(refusal)
check('refusal_valid',json.loads(refusal)['state']=='refused' and refusal.isascii() and len(refusal.encode())<=2048 and max(map(len,refusal.split('\n')))<=512)
cases.append({'name':'runtime_refusal','identity':identity(refusal),'pretty_line_max':max(map(len,refusal.split('\n'))),
              'compact_bytes':len(refusal.replace('\n','').encode()),'raw':refusal})
projection={'schema':1,'kind':'hunter_fixed_ascii_output_projection','source':identity(after),
            'bounds':{'whole_pretty_utf8_bytes':2048,'pretty_line_utf16_units':512},'cases':cases,
            'max_modeled_bytes':max(c['identity']['size_bytes'] for c in cases),'max_modeled_line':max(c['pretty_line_max'] for c in cases),
            'qualification':'Fixed ASCII literals and at most two-digit masks plus signed64-bit decimal wallet. The log is compact and has a separate full-line length; no Java or native execution.'}
(ROOT/'projection.json').write_text(json.dumps(projection,indent=2)+'\n')

xml=(ROOT/inputs['original_xml_local']).read_bytes();check('original_xml_identity',identity(xml)==inputs['original_xml'])
tests=ET.fromstring(xml).findall('.//testcase');counts=collections.Counter(t.attrib['name'] for t in tests)
check('xml_1111_entries_1102_names',len(tests)==1111 and len(counts)==1102)
check('xml_one_failure_no_errors_skips',sum(t.find('failure') is not None for t in tests)==1 and not any(t.find('error') is not None or t.find('skipped') is not None for t in tests))
boat=next(t for t in tests if t.attrib['name']=='nativeboatfleetusesactualboatmodeandcompletesitsroute')
hunter=next(t for t in tests if t.attrib['name']=='nativeguildhunterwalksboardsandkeepsidentityacrosscheckpointandfinalapproach')
check('boat_passes',boat.find('failure') is None and boat.attrib['time']=='10.149')
check('hunter_exact_failure',hunter.find('failure') is not None and hunter.attrib['time']=='1.169' and hunter.find('failure').attrib['message'].endswith(json.loads(re.findall(r'"(?:\\.|[^"\\])*"',old_guard)[0])))
literals=json.loads(read('literal-binding.json'))
for i,entry in enumerate(literals['testcases']):
    check('actual_raw_case_'+str(i),xml[entry['byte_start']:entry['byte_end_exclusive']].decode()==entry['raw'] and identity(entry['raw'])==entry['identity'])
analysis=json.loads(read('analysis.json'))
check('analysis_does_not_assign_predicate',analysis['hunter']['evaluated_mask'] is None and analysis['hunter']['individual_results'] is None and analysis['hunter']['original_wallet_value'] is None)
check('analysis_no_repair_claim',not analysis['decision']['behavior_repair_supported'])
proof={'schema':1,'status':'PASS_STATIC_SOURCE_AND_ORIGINAL_EVIDENCE','source':identity(after),'baseline':identity(before),
       'derivation':identity(read('edits.json')),'patch':identity(patch),'inputs':identity(read('inputs.json')),
       'checker':identity(Path(__file__).read_bytes()),'projection':identity(read('projection.json')),
       'checks':len(checks),'passed':checks,
       'limits':['No Java/native execution or installed Society field-descriptor claim. Both integral overloads return their exact input.',
                 'Normal false guard only; original abrupt exceptions preserve cleanup but do not guarantee a packet.',
                 'Capture errors are explicitly partial; absence of a bit is not proof the native operation was never attempted.',
                 'The new emitted packet remains a proposal until root composition and mandatory21 validation.']}
(ROOT/'proof.json').write_text(json.dumps(proof,indent=2)+'\n')
print(json.dumps({'checks':len(checks),'projection_cases':len(cases),'max_bytes':projection['max_modeled_bytes'],'max_pretty_line':projection['max_modeled_line'],'proof':identity(read('proof.json'))}))
