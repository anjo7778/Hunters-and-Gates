function verifyPatch(patch, baseline, candidate) {
  const pl = patch.split('\n'); const files = []; let at = 0;
  while (at < pl.length) {
    if (!pl[at]) { at++; continue; }
    const d = /^diff --git a\/(.+) b\/(.+)$/.exec(pl[at++]);
    if (!d || d[1] !== d[2]) throw Error('Unexpected diff header');
    const f = {path:d[1],hunks:[]};
    while (at < pl.length && !pl[at].startsWith('@@ ') && !pl[at].startsWith('diff --git ')) at++;
    while (at < pl.length && pl[at].startsWith('@@ ')) {
      const h = /^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@/.exec(pl[at++]);
      if (!h) throw Error('Bad hunk header');
      const v = {oldStart:+h[1],oldCount:h[2]===undefined?1:+h[2],newStart:+h[3],newCount:h[4]===undefined?1:+h[4],rows:[]};
      while (at < pl.length && !pl[at].startsWith('@@ ') && !pl[at].startsWith('diff --git ')) {
        const row=pl[at++]; if(row==='' && at===pl.length) break;
        if (![' ','+','-'].includes(row[0])) throw Error('Unexpected patch row');
        v.rows.push(row);
      }
      if(v.rows.filter(x=>x[0]!=='+').length!==v.oldCount || v.rows.filter(x=>x[0]!=='-').length!==v.newCount) throw Error('Hunk count mismatch');
      f.hunks.push(v);
    }
    if(!f.hunks.length) throw Error('Empty file patch');
    files.push(f);
  }
  function apply(source,f,reverse) {
    if(source!==''&&!source.endsWith('\n')) throw Error('This strict proof requires the actual LF-terminated inputs');
    const src=source===''?[]:source.slice(0,-1).split('\n'); const out=[];let cursor=0;
    for(const h of f.hunks) {
      const start=reverse?h.newStart:h.oldStart, count=reverse?h.newCount:h.oldCount;
      const offset=count===0?start:start-1;
      if(offset<cursor||offset>src.length) throw Error('Bad exact source offset');
      out.push(...src.slice(cursor,offset));cursor=offset;
      for(const row of h.rows) {
        const p=reverse?(row[0]==='+'?'-':row[0]==='-'?'+':row[0]):row[0],value=row.slice(1);
        if(p!=='+' && src[cursor++]!==value)throw Error('Context/removal mismatch: '+f.path);
        if(p!=='-')out.push(value);
      }
    }
    out.push(...src.slice(cursor));
    return out.length?out.join('\n')+'\n':'';
  }
  if(new Set(files.map(x=>x.path)).size!==files.length)throw Error('Duplicate patch file');
  return files.map(f=>{
    if(typeof baseline[f.path]!=='string'||typeof candidate[f.path]!=='string')throw Error('Missing actual source');
    const forward=apply(baseline[f.path],f,false),reverse=apply(candidate[f.path],f,true);
    if(forward!==candidate[f.path]||reverse!==baseline[f.path])throw Error('Whole-file reversal mismatch: '+f.path);
    return {path:f.path,hunks:f.hunks.length,forward_exact:true,reverse_exact:true};
  });
}
