function verifyBoatFullNativeWrapper(I,H){
 const checks=[];const ok=(n,v)=>{if(!v)throw Error(n);checks.push(n);};
 for(const[k,pin]of Object.entries({base:"84b0c23d80a6663a253d389ebda7ca4f2ba0026d",source:"93635ba30d961f527a207efb49cea989734869b6",derivation:"8191f59ef12789954783cd7358b2846fd7d77264",base_response:"a5bc20e3ee0fd897429a04d5f8393ec3f8356c30",helper:"0765d76ab64dfa0c869bab118c5cde9c100f6b4b",build:"51cb07182a024ed56f8449ed9229aa0b5984a21e"})){
  ok(k+":complete_readback",I[k]?.full_readback===true);
  ok(k+":all_identity_fields",H.blob(I[k].content)===pin&&JSON.stringify(H.identity(I[k].content))===JSON.stringify(I[k].identity));
 }
 const base=I.base.content,source=I.source.content,d=JSON.parse(I.derivation.content),api=JSON.parse(I.base_response.content).structuredContent;
 ok("exact_current_workflow_file",api.sha===I.base.identity.git_blob&&api.content===base&&api.display_url.includes("e210d901071405b682af9888d9efe6c5acc4f430")&&api.display_url.endsWith("/.github/workflows/modern-world.yml"));
 ok("unselected_disabled_plan",d.ready===false&&d.selected===false&&d.edits.length===6&&d.sequential_utf16_indices===true);
 let s=base;for(const[i,e]of d.edits.entries()){ok("forward:"+i,s.slice(e.index,e.index+e.old.length)===e.old);s=s.slice(0,e.index)+e.new+s.slice(e.index+e.old.length);}
 ok("complete_forward",s===source);
 for(const[i,e]of d.edits.slice().reverse().entries()){ok("inverse:"+i,s.slice(e.index,e.index+e.new.length)===e.new);s=s.slice(0,e.index)+e.old+s.slice(e.index+e.new.length);}
 ok("complete_inverse",s===base);
 const originalJob=base.slice(base.indexOf("  native-modern:\n"),base.indexOf("  rendered-journeys:\n"));
 let candidateJob=source.slice(source.indexOf("  native-modern:\n"));
 for(const x of ["    if: false\n","          ref: ${{ github.sha }}\n"]){ok("unique_added_job_scalar:"+x.trim(),candidateJob.indexOf(x)>=0&&candidateJob.indexOf(x)===candidateJob.lastIndexOf(x));candidateJob=candidateJob.replace(x,"");}
 ok("entire_original_native_job_exact",candidateJob===originalJob);
 const steps=s=>(s.match(/^      - (?:uses|name):.*$/gm)||[]);
 ok("all_ten_original_steps_order",JSON.stringify(steps(candidateJob))===JSON.stringify(steps(originalJob))&&steps(candidateJob).length===10);
 const cmds=s=>(s.match(/^        run: \.\/gradlew .*$/gm)||[]);
 ok("all_four_original_Gradle_commands",JSON.stringify(cmds(candidateJob))===JSON.stringify(cmds(originalJob))&&cmds(candidateJob).length===4);
 const uses=s=>(s.match(/^      - uses: .+$/gm)||[]);
 ok("all_four_action_pins_exact",JSON.stringify(uses(candidateJob))===JSON.stringify(uses(originalJob))&&uses(candidateJob).length===4);
 ok("original_timeout35",candidateJob.includes("timeout-minutes: 35\n"));
 ok("original_runner_and_native_flags",candidateJob.includes("runs-on: ubuntu-latest\n")&&candidateJob.includes("-PfullPackRuntime=true -PcityRuntime=true -PtransportRuntime=true :test :runGameTestServer"));
 ok("original_absence_and_isolation_profiles",candidateJob.includes("-PwithoutSociety=true :runGameTestServer")&&candidateJob.match(/:verifyGameTestRuntimeIsolation/g)?.length===2);
 ok("no_new_filter_or_property",!source.includes("-PgameTestFilter=")&&JSON.stringify(cmds(candidateJob))===JSON.stringify(cmds(originalJob)));
 ok("original_always_collection_upload",candidateJob.match(/if: always\(\)/g)?.length===2);
 ok("original_artifact_exact",candidateJob.includes("name: huntersgates-modern-native-${{ github.sha }}")&&candidateJob.includes("path: addon/build/modern-native-evidence/")&&candidateJob.includes("retention-days: 14"));
 ok("only_one_job",source.slice(source.indexOf("jobs:\n")).match(/^  [a-zA-Z][a-zA-Z0-9_-]*:\n/gm)?.length===1);
 ok("exact_push_branch",source.includes("on:\n  push:\n    branches:\n      - diagnostic/phase6-boat-return-observation-20261206\n"));
 ok("no_extra_trigger",!/^  (?:workflow_call|workflow_dispatch|schedule|pull_request):/m.test(source));
 ok("isolated_noncancelling_concurrency",source.includes("group: phase6-boat-return-observation-${{ github.ref }}")&&source.includes("cancel-in-progress: false"));
 ok("explicit_current_source_checkout",source.includes("          ref: ${{ github.sha }}\n"));
 ok("permissions_unchanged",source.includes("permissions:\n  contents: read\n"));
 ok("sidecar_parent_directory_uploaded",I.helper.content.includes('cwd.getParent().resolve("modern-native-evidence")')&&I.helper.content.includes('profile+"-boat-return-observation.json"')&&candidateJob.includes("path: addon/build/modern-native-evidence/"));
 ok("both_actual_build_profile_names",I.build.content.includes("(withoutSociety ? 'gametest-without-society' : 'gametest-world')")&&I.helper.content.includes('case "gametest-world" -> "full";')&&I.helper.content.includes('case "gametest-without-society" -> "without-society";'));
 const syntax=JSON.parse(I.syntax_result.output.trim());
 ok("YAML_parse_only_receipt",I.syntax_result.exit_code===0&&syntax.syntax_only===true&&syntax.git_blob===I.source.identity.git_blob&&syntax.bytes===I.source.identity.size_bytes&&JSON.stringify(syntax.jobs)==='["native-modern"]'&&syntax.if==="false"&&syntax.steps===10&&syntax.timeout==="35");
 return{schema:1,status:"PASS_DISABLED_FULL_NATIVE_MODERN_WRAPPER_SOURCE_ONLY",checks:checks.length,check_names:checks,source:I.source.identity,baseline:I.base.identity,derivation:I.derivation.identity,original_job_identity:H.identity(originalJob),original_steps:steps(originalJob),original_Gradle_commands:cmds(originalJob),sidecar_writer:I.helper.identity,ready:false,selected:false,runtime_invoked:false};
}
