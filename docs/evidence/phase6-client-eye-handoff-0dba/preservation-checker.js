(function proveEyeHandoff(inputs,H){
  const {base,candidate,patch,client,verifier}=inputs;
  const expected={
    base:"27ee88c359c17b696304139044d57633a568b1cd",
    candidate:"0116a784d3a0c4c74d2ac1681a4e3412a3799b88",
    patch:"146e86fa33324409279b51871b3692231c9de981",
    client:"164ce79c57eb9e94587b02b5ca4f3699e1a3c391",
    verifier:"0b9aab9d68e4367d657715aa98258a7c897e14fc"
  };
  function need(v,m){if(!v)throw Error(m);}
  for(const k of Object.keys(expected))need(H.blob(inputs[k])===expected[k],"identity:"+k);
  const path="addon/src/clientTest/java/com/huntersandgates/families/sans/clienttest/SansEyeClientProbe.java";
  const pl=patch.split("\n");need(pl.pop()==="","patch-final-newline");
  need(pl[0]==="diff --git a/"+path+" b/"+path,"diff-path");
  need(pl[1]==="index "+expected.base+".."+expected.candidate+" 100644","index");
  need(pl[2]==="--- a/"+path&&pl[3]==="+++ b/"+path,"patch-path");
  const m=/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@$/.exec(pl[4]);need(m,"hunk");
  need(pl.slice(5).every(l=>" +-".includes(l[0])&&l.length>0),"hunk-lines");
  const old=pl.slice(5).filter(l=>l[0]!=="+").map(l=>l.slice(1));
  const neo=pl.slice(5).filter(l=>l[0]!=="-").map(l=>l.slice(1));
  need(old.length===Number(m[2])&&neo.length===Number(m[4]),"hunk-counts");
  const bl=base.split("\n"),cl=candidate.split("\n"),oa=Number(m[1])-1,na=Number(m[3])-1;
  need(bl.slice(oa,oa+old.length).join("\n")===old.join("\n"),"old-context");
  need(cl.slice(na,na+neo.length).join("\n")===neo.join("\n"),"new-context");
  const forward=[...bl.slice(0,oa),...neo,...bl.slice(oa+old.length)].join("\n");
  const reverse=[...cl.slice(0,na),...old,...cl.slice(na+neo.length)].join("\n");
  need(forward===candidate&&reverse===base,"full-forward-reverse");
  const oldWait='        host.await("decoded Eye settings synchronize "+expected.encode(),()->matches(expected,nativeCombat));\n';
  const newWait='        host.await("decoded Eye settings synchronize "+expected.encode(),()->matches(expected,nativeCombat)\n'
    +'                &&(mode!=SansEyeSettings.Mode.COMBAT_ONLY||!nativeCombat||currentSteadyDrawReady()));\n';
  const hs=candidate.indexOf("    /** Prepare from actual submitted geometry before the next window;");
  const he=candidate.indexOf("    private void beginWindow(",hs);
  need(hs>=0&&he>hs,"helper-boundary");
  const helper=candidate.slice(hs,he);
  need(candidate.split(newWait).length===2&&base.split(oldWait).length===2,"one-wait");
  need(candidate.replace(newWait,oldWait).replace(helper,"")===base,"only-two-substitutions");
  function span(s,a,b){const x=s.indexOf(a),y=s.indexOf(b,x+a.length);need(x>=0&&y>x,"span");return s.slice(x,y);}
  const protectedSpans=[
    ["window", "    private static final class Window {", "    public static void plan("],
    ["passive-observation-and-scenarios", "    public static void plan(", "    private void select("],
    ["window-capture-ready-diagnostics-save-restore-cleanup", "    private void beginWindow(", "\n}"]
  ].map(([name,a,b])=>{const x=span(base,a,b),y=span(candidate,a,b);need(x===y,"protected:"+name);return{name,...H.identity(x)};});
  const originalMatches=span(base,"    private boolean matches(","    private void beginWindow(");
  const candidateMatches=span(candidate,"    private boolean matches(","    /** Prepare from actual submitted geometry");
  need(originalMatches===candidateMatches,"matches-unchanged");
  need((base.match(/select\(host,SansEyeSettings\.Mode\.COMBAT_ONLY,SansEyeSettings\.Side\.LEFT,true\);/g)||[]).length===1,"one-existing-on-call");
  need(!helper.includes("window")||helper.split("\n").filter(l=>!l.includes("/**")).every(l=>!l.includes("window")),"no-window-access");
  need(!/(?:setData|setDown|sendCommand|new Window|serverAction|serverAwait|host\.|mc\.|setPos|teleport|System\.)/.test(helper),"helper-has-no-acting-or-wait-calls");
  need(client.includes("System.nanoTime() - stepStart > 120_000_000_000L"),"original-deadline");
  need(verifier.includes('MIN_STEADY = .749999')&&verifier.includes('continuous glow window was reset or omitted earlier frame observations.'),"canonical-acceptance");
  return{
    schema:1,kind:"pure_v8_exact_source_preservation_proof",
    identities:Object.fromEntries(Object.keys(expected).map(k=>[k,H.identity(inputs[k])])),
    path,mode:"100644",hunks:1,forward_exact:true,reverse_exact:true,
    only_changed_operations:["extend existing decoded-settings boolean for COMBAT_ONLY and nativeCombat=true","add held-value currentSteadyDrawReady helper"],
    protected_spans:protectedSpans,matches:H.identity(originalMatches),
    single_existing_trigger_call:"select(host,SansEyeSettings.Mode.COMBAT_ONLY,SansEyeSettings.Side.LEFT,true)",
    original_wait_deadline_ns:"120000000000",
    new_wait_steps:0,new_window_resets:0,production_changes:0,acceptance_changes:0,
    scope:"Exact source/diff reconstruction and protected-byte checks only; no Java compilation, Mixin application, native execution or efficacy claim."
  };
})