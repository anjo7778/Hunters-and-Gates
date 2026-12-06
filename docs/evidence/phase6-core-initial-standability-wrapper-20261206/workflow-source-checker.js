function checkInitialStandabilityWrapper(input,G){
 const checks=[];function need(v,m){if(!v)throw Error(m);checks.push(m);}
 function body(name,sha){const r=input[name];need(r&&r.full_readback===true&&G.blob(r.content)===sha&&JSON.stringify(G.identity(r.content))===JSON.stringify(r.identity),name+" complete identity");return r.content;}
 const base=body("baseline","f66285dab3a0d8aa2d68dff32a2492df31d11fdb"),source=body("source","0d3cc06cb6ff149c056af8858648d8bbe1816d5d"),collector=body("collector","ee64ec3c6a74ef88b4b3a2471a8aa8b21e401603"),d=JSON.parse(body("derivation","4c31213d1cd0babb24429d4a73317c06da23b1cb")),build=body("build","51cb07182a024ed56f8449ed9229aa0b5984a21e"),oldCollector=body("original_collector","fdb5b6592d7d8424f95c1ff4ae8089145b3b252a");
 need(d.spans.length===8,"eight indexed spans");
 let f=base;for(const e of d.spans){need(f.slice(e.start_utf16,e.start_utf16+e.before.length)===e.before,"forward "+e.index);f=f.slice(0,e.start_utf16)+e.after+f.slice(e.start_utf16+e.before.length);}need(f===source,"whole forward");
 for(const e of d.spans.slice().reverse()){need(f.slice(e.start_utf16,e.start_utf16+e.after.length)===e.after,"inverse "+e.index);f=f.slice(0,e.start_utf16)+e.before+f.slice(e.start_utf16+e.after.length);}need(f===base,"whole inverse");
 const step="      - name: Retain exact bounded initial standability observations\n        if: always()\n        shell: python {0}\n        run: |\n"+collector.trimEnd().split("\n").map(x=>"          "+x).join("\n")+"\n";
 need(source.includes(step),"complete standalone collector embedding");
 const oldJob=base.slice(base.indexOf("  build-and-test:\n"),base.indexOf("\n  publish-prerelease:\n"));
 const newJob=source.slice(source.indexOf("  build-and-test:\n"));
 const normalized=newJob.replace("    if: false\n","").replace("          ref: ${{ github.sha }}\n","").replace(step,"");
 need(normalized===oldJob+"\n","complete8872-byte original Core job exact plus one final layout LF after three additions removed");
 need(oldJob.length===8872,"original complete Core job length");
 need((oldJob.match(/^      - (?:name|uses):/gm)||[]).length===24&&(newJob.match(/^      - (?:name|uses):/gm)||[]).length===25,"all24 old steps plus one collector");
 const oldCommands=oldJob.split("\n").filter(x=>/run: .*gradlew/.test(x));
 need(JSON.stringify(newJob.split("\n").filter(x=>/run: .*gradlew/.test(x)))===JSON.stringify(oldCommands),"all native and build command strings exact");
 need(oldCommands.length===5,"build/full/God/NPC/without-Society five original Gradle commands");
 need(source.includes("    timeout-minutes: 30\n")&&source.includes("    runs-on: ubuntu-latest\n"),"original runner and30-minute job bound");
 need(source.includes("  push:\n    branches: [diagnostic/phase6-tournament-initial-standability-20261206]\n")&&!source.includes("  pull_request:")&&!source.includes("  workflow_dispatch:")&&!source.includes("  schedule:"),"one exact push trigger only");
 need(source.includes("  group: phase6-initial-standability-${{ github.ref }}\n  cancel-in-progress: false"),"isolated noncancelling concurrency");
 need(source.includes("  build-and-test:\n    if: false\n")&&!source.includes("  publish-prerelease:\n")&&!source.includes("  native-staff:\n"),"disabled sole Core job without publisher or reusable jobs");
 need(source.includes("          ref: ${{ github.sha }}\n")&&source.includes("          persist-credentials: false\n          fetch-depth: 0\n"),"exact explicit push-source checkout and original checkout settings");
 need(source.indexOf("run: python tools/collect_addon_results.py")<source.indexOf(step)&&source.indexOf(step)<source.indexOf("      - name: Package verified"),"new collector after old collector and before unchanged package/upload");
 need(build.includes("(withoutSociety ? 'gametest-without-society' : 'gametest-world')")&&build.includes("gameDirectory = layout.buildDirectory.dir(gameTestDirectoryName).get().asFile"),"current exact full/without-Society native run directories");
 need(build.includes("systemProperty 'huntersgates.gameTestFilter', providers.gradleProperty('gameTestFilter').getOrElse('')")&&!oldCommands.some(x=>x.includes("gameTestFilter")),"unchanged complete namespaced workload no filter narrowing");
 need(oldCollector.includes('for profile in ("full", "without-society"):')&&oldCollector.includes('f"{profile}-tournament-return-failure-observation.json"')&&!oldCollector.includes("initial-standability"),"existing collector preserves later sidecars only and remains unchanged");
 need(collector.includes('for profile in ("full", "without-society"):')&&collector.includes('f"{profile}-tournament-initial-standability-observation.json"'),"only two exact new sidecars");
 need(collector.includes('source_root = Path("addon/build/modern-native-evidence")')&&collector.includes('output = Path("test-results/powers/modern-native-evidence")'),"exact existing writer parent and original uploaded evidence parent");
 need(collector.includes('stream.read(8193)')&&collector.includes('if len(data) > 8192:'),"bounded read and8KiB member cap");
 need(collector.includes('data.decode("utf-8", errors="strict")')&&collector.includes('len(line.encode("utf-16-le")) // 2 > 512 for line in re.split(r"\\r\\n|\\r|\\n", text)'),"strictUTF8 and exact CR/LF512UTF16 line cap");
 need(collector.includes('target.write_bytes(data)')&&collector.includes('target.read_bytes() != data')&&collector.includes('hashlib.sha256(data).hexdigest()'),"unchanged bytes copy readback and SHA256");
 need(collector.includes('p.is_symlink()')&&collector.includes('target.is_symlink()')&&!collector.includes(".glob("),"fixed-path link refusal and no world glob");
 need(collector.includes('"status": "missing"')&&collector.includes('except (OSError, UnicodeError)')&&collector.includes('"missing_profile_does_not_imply_test_execution": True'),"explicit missing/error/omitted states");
 need(collector.includes('"acceptance": False')&&collector.includes('"status": "diagnostic_only_not_acceptance"')&&collector.includes('if len(payload) > 4096'),"bounded diagnostic manifest no acceptance");
 const syntax=JSON.parse(input.syntax.content),observed=JSON.parse(syntax.output.trim());
 need(syntax.exit_code===0&&observed.python_syntax_only===true&&observed.collector_executed===false&&observed.collector_blob===G.blob(collector)&&observed.workflow_blob===G.blob(source),"actual AST and YAML parse receipt exact bodies only");
 need(JSON.stringify(observed.jobs)===JSON.stringify(["build-and-test"])&&observed.readiness==="false"&&observed.steps===25&&JSON.stringify(observed.triggers)===JSON.stringify({push:{branches:["diagnostic/phase6-tournament-initial-standability-20261206"]}}),"parsed disabled single-job topology exact");
 return{schema:1,status:"PASS_DISABLED_INITIAL_STANDABILITY_WORKFLOW_SOURCE_ONLY",checks:checks.length,labels:checks,source:G.identity(source),collector:G.identity(collector),derivation:G.identity(input.derivation.content),syntax_receipt:input.syntax.identity,original_job_bytes:8872,original_steps:24,new_observation_collection_steps:1,ready:false,selected:false,native_or_collector_invocations:0};
}
