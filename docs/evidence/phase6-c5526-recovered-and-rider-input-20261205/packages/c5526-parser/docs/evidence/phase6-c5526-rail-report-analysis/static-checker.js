function checkRailDecoderSource(inputs,identity){
 "use strict";
 const checks=[];function ok(v,n){if(!v)throw Error("RAIL_DECODER_STATIC:"+n);checks.push(n);}
 function equal(a,b){return JSON.stringify(a)===JSON.stringify(b);}
 const src=inputs.script,S=JSON.parse(inputs.schema),N=JSON.parse(inputs.nativeContract),C=JSON.parse(inputs.controllerContract);
 const names={nativeHelper:"69953c987e45ccec72e859372326875db6fd88bd",nativeParent:"e8b763fb13f8b6d934776aee0b91d63b4056c632",controllerHelper:"2df0418a150d7c4fb1a154fd1a015adc22fca466",transit:"48c24b1671b01ea92fdc3a420f92bc0c83766e48",watchdog:"2463c834d44120840a6cbc40218e873d90739f9b",world:"37dd9dd1db03858a50a639d3e721d33f04b7d922",utility:"7852e040beff662ebf95dbcabb83d4003375c934",nativeContract:"0f8fc98ed63944815d222d3273309040a0e4f43e",controllerContract:"40e57c7103bf2546d225ccb5d12884a9f1a44df5"};
 for(const [key,sha]of Object.entries(names))ok(identity(inputs[key]).git_blob===sha,"exact_input_"+key);
 const a=src.indexOf("const S="),b=src.indexOf(";\nconst MAX_REPORT",a);ok(a>=0&&b>a,"embedded_schema_span");ok(equal(JSON.parse(src.slice(a+8,b)),S),"embedded_schema_exact");
 ok(S.source_commit==="c5526fa75a0f7e34846b0f512a47be13b93b1da6","actual_source_only");
 const strings=t=>[...t.matchAll(/"([^"]*)"/g)].map(m=>m[1]);
 function nativeArray(name){const m=inputs.nativeHelper.match(new RegExp("String\\[\\] "+name+"=\\{([\\s\\S]*?)\\};"));ok(!!m,"native_declaration_"+name);return strings(m[1]);}
 for(const [key,name]of [["kinds","KINDS"],["roles","ROLES"],["operands","OPERANDS"],["common","RECORD_COMMON"]])ok(equal(S.native[key],nativeArray(name)),"exact_native_"+key);
 const m=inputs.nativeHelper.match(/String\[\]\[\] RECORD_COLUMNS=\{([\s\S]*?)\n    \};/);ok(!!m,"native_kind_column_declaration");
 const rows=[...m[1].matchAll(/\{([^{}]*)\}/g)].map(x=>strings(x[1]));ok(rows.length===11,"native_kind_count");
 for(let i=0;i<rows.length;i++){const kind=S.native.kinds[i];ok(equal(rows[i],S.native.columns[kind]),"exact_kind_columns_"+kind);ok(N.kinds[i].record_arity===7+rows[i].length,"contract_arity_"+kind);ok(equal(N.kinds[i].columns,rows[i]),"contract_columns_"+kind);}
 ok(equal(S.native.common,N.common_columns)&&equal(S.native.roles,N.role_order)&&equal(S.native.operands,N.tuple_grammars.operands.ordered_names),"native_contract_arrays");
 const switchStart=inputs.nativeHelper.indexOf("private static int kind(String event)"),switchEnd=inputs.nativeHelper.indexOf("\n    private static Token find",switchStart),switchBody=inputs.nativeHelper.slice(switchStart,switchEnd),eventMap={};
 for(const q of switchBody.matchAll(/case ((?:"[^"]+"(?:,)?)\s*)+->(\d+);/g)){const text=q[0].slice(5,q[0].lastIndexOf("->"));eventMap[S.native.kinds[Number(q[2])]]=strings(text);}
 eventMap.authority_mutation_binding=eventMap.admission;ok(equal(S.native.parent_kind_events,eventMap),"source_exact_parent_kind_joins");
 for(const [key,value]of Object.entries(C.component.columns)){const q=inputs.controllerHelper.match(new RegExp('out\\.put\\("'+key+'",List\\.of\\(([\\s\\S]*?)\\)\\);'));ok(!!q,"controller_source_columns_"+key);ok(equal(strings(q[1]),value)&&equal(S.controller[key],value),"exact_controller_columns_"+key);}
 ok(equal(S.controller.limits,C.component.limits)&&equal(S.controller.fragment_limits,C.component.fragment_limits),"controller_limit_contract");
 for(const token of ["MAX_CONTEXTS=4","MAX_ROWS=6","MAX_CAPTURE=131072","MAX_BYTES=65536","MAX_LINE=512","TEXT_LIMIT=48","MODEL_LIMIT=128","FRAGMENT_UNITS=256","MAX_FRAGMENTS=32"])ok(inputs.controllerHelper.includes(token),"source_limit_"+token);
 ok(S.max_timeline_rows===2*24+4*6+44,"source_derived_timeline_bound");
 ok(src.includes("all.length<=S.max_timeline_rows")&&src.includes("appearances<=44"),"bounded_join_and_copy_counts");
 ok((src.match(/U\.strictJson\(/g)||[]).length===3,"three_strict_parse_sites");
 ok(src.includes("values=U.strictJson(encoded,32768)")&&src.includes('const encoded=fragments.join("")')&&src.includes("values=U.strictJson(encoded,8192)"),"one_parse_per_compact_or_concatenated_row");
 ok(src.includes("report=U.strictJson(input.rawReport,MAX_REPORT)"),"whole_strict_report_parse");
 ok(!src.includes("JSON.parse("),"no_permissive_observation_parse");
 ok(inputs.utility.includes('JSON_UNSAFE_INTEGER')&&inputs.utility.includes('JSON_DUPLICATE_KEY')&&inputs.utility.includes('validUnicode(value)'),"existing_strict_utility_guards");
 ok(src.includes('input.alreadyPreserved===true')&&src.includes('same(identity,input.expectedIdentity)')&&src.indexOf("same(identity,input.expectedIdentity)")<src.indexOf("report=U.strictJson"),"custody_identity_precedes_parse");
 ok(src.includes('report.source_commit===S.source_commit'),"exact_episode_guard");
 ok(src.includes("original_components:")&&src.includes("original_posture_receipts:originalReceipts"),"raw_encoded_values_retained");
 ok(src.includes("parent.observer_snapshot_unavailable===true")&&src.includes('raw.serialization_refused===true')&&src.includes('own(raw,"observer_unavailable")'),"source_refusal_variants");
 ok(src.includes('if(v.local_query_evaluated){integer(v.requested_vehicle')&&!src.includes('v.requested_vehicle==="0"'),"local_zero_argument_not_reclassified");
 ok(src.includes('const nonzero=p.requested_vehicle!=="0"')&&src.includes('p.native_query_evaluated===nonzero'),"posture_original_zero_guard_only");
 ok(src.includes('Repeated local-query facts from this walk callback')&&src.includes('Later independent scalar copy'),"query_copy_not_new_call");
 ok(src.includes("row.step need not equal component.step")&&src.includes("frozen closed=false value"),"published_snapshot_lifetime");
 ok(src.includes('closed=true may retain pending rows'),"native_snapshot_before_cleanup");
 ok(src.includes("Object.keys(p).sort().map(k=>[k,p[k]])")&&src.includes("duplicates++")&&src.includes("invalid_or_unvalidated_appearances"),"copy_duplication_and_validation_separate");
 ok(src.includes('c.role_ids[i]===id')&&src.includes('roles[i]===r.id')&&src.includes("NATIVE_DUPLICATE_RECORD_ID")&&src.includes("CONTROLLER_DUPLICATE_ROW"),"independent_role_id_namespaces");
 ok(src.includes('x.p.selected_model===c.model')&&src.includes('compatible.includes(e.kind)')&&src.includes("metadata_consistent"),"parent_names_and_native_kind_compatible_links");
 ok(src.includes("native_context_ambiguity")&&src.includes("same_complete_published_journey_ticket_leg_candidates")&&src.includes("not available from controller context"),"candidate_join_not_actor_or_admission_proof");
 ok(src.includes("BigInt(x.time_ns)")&&src.includes("clock_range_wrap_ambiguous")&&src.includes("not_native_loss_instruction_time"),"exact_sample_time_only");
 ok(!/\b(?:fetch|XMLHttpRequest|setTimeout|setInterval|WebAssembly|eval)\s*\(/.test(src)&&!/\btools\b|\brequire_escalated\b|\bprocess\b/.test(src),"no_io_or_external_execution");
 ok(!src.includes(".analyze(")&&!src.includes("createC552RailReportAnalysis("+"U)()"),"no_analysis_invocation_in_script");
 new Function("return "+src);ok(true,"factory_syntax_compilation_only");
 return{schema:1,kind:"source_only_c5526_rail_analysis_parser_check",checks:checks.length,passed:checks,script_identity:identity(src),schema_identity:identity(inputs.schema),source_inputs:Object.fromEntries(Object.keys(names).map(k=>[k,identity(inputs[k])])),factory_invoked:false,observations_parsed:0,invented_observations_used:false,scope:"Source identity/structural gates and syntax compilation only. No source execution, native acceptance, actual report or outcome is claimed."};
}