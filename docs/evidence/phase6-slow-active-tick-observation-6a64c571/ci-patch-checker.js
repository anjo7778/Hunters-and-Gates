(function verifyPatch(base, candidate, patch, path) {
  const parts = patch.split(/(?=^diff --git )/m).filter(s => s.startsWith("diff --git "));
  const target = parts.find(s => s.split("\n",1)[0] === "diff --git a/" + path + " b/" + path);
  if (!target) throw new Error("Missing exact patch path " + path);
  const lines = target.split("\n"), hunks = [];
  let i = 1;
  while (i < lines.length) {
    const m = /^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@(?:.*)$/.exec(lines[i]);
    if (!m) { i++; continue; }
    const h = { oldStart:Number(m[1]),oldCount:m[2]===undefined?1:Number(m[2]),newStart:Number(m[3]),newCount:m[4]===undefined?1:Number(m[4]),rows:[] };
    i++;
    let oldCount=0,newCount=0;
    while (i < lines.length && !lines[i].startsWith("@@ ")) {
      const row = lines[i++];
      if (row === "" && i === lines.length) break;
      if (![" ","+","-"].includes(row[0])) throw new Error("Unsupported patch row " + row);
      h.rows.push(row);
      if (row[0] !== "+") oldCount++;
      if (row[0] !== "-") newCount++;
    }
    if(oldCount!==h.oldCount||newCount!==h.newCount) throw new Error("Hunk count mismatch");
    hunks.push(h);
  }
  if (!hunks.length) throw new Error("No hunks");
  function apply(input, reverse) {
    if(input && !input.endsWith("\n")) throw new Error("Unsupported missing final newline");
    const original = input ? input.slice(0,-1).split("\n") : [];
    const out=[]; let cursor=0;
    for(const h of hunks) {
      const start=reverse?h.newStart:h.oldStart, count=reverse?h.newCount:h.oldCount;
      const index=start===0&&count===0?0:start-1;
      if(index<cursor||index>original.length) throw new Error("Hunk position");
      out.push(...original.slice(cursor,index)); cursor=index;
      for(const row of h.rows) {
        const op=reverse?(row[0]==="+"?"-":row[0]==="-"?"+":" "):row[0], value=row.slice(1);
        if(op!=="+") {
          if(original[cursor]!==value) throw new Error("Exact old-line mismatch "+(cursor+1));
          cursor++;
        }
        if(op!=="-")out.push(value);
      }
    }
    out.push(...original.slice(cursor));
    return out.length?out.join("\n")+"\n":"";
  }
  if(apply(base,false)!==candidate) throw new Error("Forward byte mismatch");
  if(apply(candidate,true)!==base) throw new Error("Reverse byte mismatch");
  return { path, hunks:hunks.length, forward_exact:true, reverse_exact:true,
           additions:hunks.reduce((n,h)=>n+h.rows.filter(s=>s[0]==="+").length,0),
           deletions:hunks.reduce((n,h)=>n+h.rows.filter(s=>s[0]==="-").length,0) };
})
