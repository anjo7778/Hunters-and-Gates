function projectInitialStandabilityOutput(helper, fixture, G) {
  const checks=[]; const ok=(k,v)=>{if(!v)throw Error(k);checks.push(k);};
  ok("helper_pin",G.identity(helper).git_blob==="9bf6133219bdb8044a6c9f190628159d2f5f7402");
  ok("fixture_pin",G.identity(fixture).git_blob==="fb65378beee2e70a28e8936377d95d7a509f30c8");
  const namesRaw=helper.slice(helper.indexOf("private static final String[] NAMES = {"),helper.indexOf("    private static final ThreadLocal"));
  const names=[...namesRaw.matchAll(/"([^"]+)"/g)].map(m=>m[1]);ok("eleven_predicates",names.length===11);
  const limitAt=fixture.indexOf('report.put("limits", List.of('),limitEnd=fixture.indexOf("));",limitAt);
  const limits=[...fixture.slice(limitAt+26,limitEnd).matchAll(/"([^"]+)"/g)].map(m=>m[1]);
  ok("seven_fixed_limit_strings",limits.length===7);
  const observe=(captured,value)=>({captured_normal_return:captured,value:captured?value:null});
  function observation(full,width) {
    return {
      original_call_returned:full,original_call_result:full?false:null,
      standable_entered:full,standable_scope_ended:false,body_helper_entered:full,body_helper_scope_ended:false,
      original_support_setBlock:observe(full,false),translated_body_captured:full,
      translated_body:full?Array(6).fill("9".repeat(width)):null,
      feet_construction_captured_nonnull:false,
      original_predicates:Object.fromEntries(names.map(n=>[n,observe(full,false)])),
      original_body_chunk_returns:full?"2147483647":"0",original_body_missing_chunks:full?"2147483647":"0",
      first_missing_body_chunk:full?["-2147483648","-2147483648"]:null,
      original_view_block_state_decisions:full?"2147483647":"0",
      original_view_unavailable_neighbour_decisions:full?"2147483647":"0",
      counter_saturated:false,observer_error:false
    };
  }
  function report(full,width) {
    return {
      kind:"read_only_tournament_initial_standability_v1",
      scope:"One current fixture invocation; original lazy predicates only; no additional native query",
      source_commit:"f".repeat(40),original_test_timeout_ticks:"100",
      original_start:Array(3).fill("9".repeat(width)),original_destination:Array(3).fill("9".repeat(width)),
      observation:observation(full,width),limits
    };
  }
  function serialize(v) {
    const html = {"<":"\\u003c",">":"\\u003e","&":"\\u0026","=":"\\u003d","'":"\\u0027"};
    return JSON.stringify(v,null,2).replace(/[<>&=']/g,c=>html[c])+"\n";
  }
  function measured(v) { const raw=serialize(v);return{raw,identity:G.identity(raw),max_utf16_line:Math.max(...raw.split(/\r\n|\r|\n/).map(s=>s.length))}; }
  function publish(v) {
    const input=measured(v),longLine=input.max_utf16_line>512;
    if(input.identity.size_bytes>8192||longLine) {
      const output=measured({kind:"read_only_tournament_initial_standability_v1",status:"refused",reason:"payload_bound",
        original_payload_bytes:String(input.identity.size_bytes),line_limit_exceeded:longLine});
      return{state:"refused",input,output};
    }
    return{state:"retained",input,output:input};
  }
  const cases=[
    {label:"complete_conservative_32_character_numeric_width_envelope",model:"Over-approximation, not runtime observations; all eleven predicates retained, six AABB and six original vector scalar strings at32 characters, all counters/int coordinates at full signed widths.",value:report(true,32)},
    {label:"abrupt_or_unentered_partial_capture",model:"An unentered/abrupt scope with every predicate explicitly unobserved; original vectors use the same32-character stress width.",value:report(false,32)},
    {label:"synthetic_byte_refusal_branch",model:"Deliberately wider-than-source scalar stress to verify explicit complete-component refusal; not an actual Java Double representation.",value:report(true,440)},
    {label:"synthetic_line_refusal_branch",model:"One deliberately over-wide numeric string tests the separate line-refusal branch; not a runtime observation.",value:report(true,32)}
  ];
  cases[3].value.original_start[0]="9".repeat(513);
  const outputs=cases.map(c=>({label:c.label,model:c.model,...publish(c.value)}));
  for(const c of outputs) {
    ok(c.label+":all_ascii",/^[\x00-\x7f]*$/.test(c.input.raw));
    ok(c.label+":json_roundtrip",serialize(JSON.parse(c.input.raw))===c.input.raw);
    ok(c.label+":output_within8192",c.output.identity.size_bytes<=8192);
    ok(c.label+":output_line512",c.output.max_utf16_line<=512);
    ok(c.label+":entire_original_model_preserved",c.input.raw===serialize(cases.find(x=>x.label===c.label).value));
  }
  ok("full_model_retained",outputs[0].state==="retained");
  ok("partial_model_retained",outputs[1].state==="retained");
  ok("byte_stress_refused",outputs[2].state==="refused"&&outputs[2].input.identity.size_bytes>8192);
  ok("line_stress_refused",outputs[3].state==="refused"&&outputs[3].input.identity.size_bytes<8192&&outputs[3].input.max_utf16_line>512);
  const finishStart=helper.indexOf("public static Map<String, Object> finish("),finishEnd=helper.indexOf("    private static Map<String, Object> observed(",finishStart);
  const outputKeys=[...helper.slice(finishStart,finishEnd).matchAll(/out\.put\("([^"]+)"/g)].map(m=>m[1]);
  ok("fixed_equals_uses_Gson_HTML_escape",outputs[0].input.raw.includes("Captured\\u003dfalse")&&!outputs[0].input.raw.includes("Captured=false"));
  ok("whole_snapshot_field_order",JSON.stringify(outputKeys)===JSON.stringify(Object.keys(observation(true,32))));
  const fixtureOutput=fixture.slice(fixture.indexOf("private static void publishInitialStandability("),fixture.indexOf("    /** Original normal-return operands only;"));
  const envelopeKeys=[...fixtureOutput.matchAll(/report\.put\("([^"]+)"/g)].map(m=>m[1]);
  ok("whole_envelope_field_order",JSON.stringify(envelopeKeys)===JSON.stringify(Object.keys(report(true,32))));
  ok("only_dynamic_text_commit_is_hex_or_null",fixtureOutput.includes('commit.matches("[0-9a-f]{40}") ? commit : null'));
  ok("number_formatter_preserves_full_Double_string",helper.includes("private static String number(double value) { return Double.toString(value); }"));
  ok("counter_formatter_full_Integer",helper.includes("Integer.toString(trace.chunkReturns)")&&helper.includes("Integer.toString(trace.firstMissingX)"));
  ok("writer_full_payload_bounds",fixtureOutput.includes("if (bytes.length > 8192 || longLine)")&&fixtureOutput.includes("line.length() > 512"));
  ok("writer_refusal_bounds_repeat",fixtureOutput.includes("if (bytes.length > 8192 || json.lines().anyMatch(line -> line.length() > 512)) return;"));
  return {schema:1,status:"PASS_COMPLETE_SOURCE_DERIVED_OUTPUT_PROJECTION",checks:checks.length,check_names:checks,
    source_identities:{helper:G.identity(helper),fixture:G.identity(fixture)},
    numeric_width_scope:"The complete32-character scalar envelope is a conservative output stress model, not fabricated native observations. Runtime byte/line refusal remains authoritative for every actual value.",
    serialization_scope:"All modeled/source-produced value strings are fixed ASCII, validated hexadecimal commit, Integer.toString or Double.toString. Pretty two-space JSON with serializeNulls and default Gson HTML-safe escapes has the modeled field ordering; no Unicode source string is admitted by this new writer.",
    cap_scope:"8192 UTF-8 bytes and512 UTF-16 units per logical JSON line cover the complete JSON payload including its final LF. Logger timestamp/level prefixes are outside this payload cap.",
    outputs};
}

