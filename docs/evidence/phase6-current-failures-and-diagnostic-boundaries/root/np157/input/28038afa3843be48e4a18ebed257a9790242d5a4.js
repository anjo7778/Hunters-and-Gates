(function(){
const H=/* Pure-V8 reader-log parser. No I/O, network, filesystem, JVM or native execution. */
(function () {
"use strict";
function utf8(s){const a=[];for(const ch of s){let c=ch.codePointAt(0);if(c>=0xD800&&c<=0xDFFF)c=0xFFFD;if(c<128)a.push(c);else if(c<2048)a.push(192|(c>>6),128|(c&63));else if(c<65536)a.push(224|(c>>12),128|((c>>6)&63),128|(c&63));else a.push(240|(c>>18),128|((c>>12)&63),128|((c>>6)&63),128|(c&63));}return a;}
function padded(a){const b=Array.from(a),n=b.length;b.push(128);while(b.length%64!==56)b.push(0);const hi=Math.floor(n/536870912),lo=(n*8)>>>0;for(let s=24;s>=0;s-=8)b.push((hi>>>s)&255);for(let s=24;s>=0;s-=8)b.push((lo>>>s)&255);return b;}
function hex(h){return h.map(x=>(x>>>0).toString(16).padStart(8,"0")).join("");}
function sha1(a){const b=padded(a),h=[0x67452301,0xefcdab89,0x98badcfe,0x10325476,0xc3d2e1f0];const rol=(x,n)=>(x<<n)|(x>>>(32-n));for(let p=0;p<b.length;p+=64){const w=[];for(let i=0;i<16;i++)w[i]=(b[p+i*4]<<24)|(b[p+i*4+1]<<16)|(b[p+i*4+2]<<8)|b[p+i*4+3];for(let i=16;i<80;i++)w[i]=rol(w[i-3]^w[i-8]^w[i-14]^w[i-16],1);let[a0,b0,c,d,e]=h;for(let i=0;i<80;i++){let f,k;if(i<20){f=(b0&c)|(~b0&d);k=0x5a827999;}else if(i<40){f=b0^c^d;k=0x6ed9eba1;}else if(i<60){f=(b0&c)|(b0&d)|(c&d);k=0x8f1bbcdc;}else{f=b0^c^d;k=0xca62c1d6;}const t=(rol(a0,5)+f+e+k+w[i])|0;e=d;d=c;c=rol(b0,30);b0=a0;a0=t;}[a0,b0,c,d,e].forEach((v,i)=>h[i]=(h[i]+v)|0);}return hex(h);}
function sha256(a){const b=padded(a),h=[0x6a09e667,0xbb67ae85,0x3c6ef372,0xa54ff53a,0x510e527f,0x9b05688c,0x1f83d9ab,0x5be0cd19],k=[0x428a2f98,0x71374491,0xb5c0fbcf,0xe9b5dba5,0x3956c25b,0x59f111f1,0x923f82a4,0xab1c5ed5,0xd807aa98,0x12835b01,0x243185be,0x550c7dc3,0x72be5d74,0x80deb1fe,0x9bdc06a7,0xc19bf174,0xe49b69c1,0xefbe4786,0x0fc19dc6,0x240ca1cc,0x2de92c6f,0x4a7484aa,0x5cb0a9dc,0x76f988da,0x983e5152,0xa831c66d,0xb00327c8,0xbf597fc7,0xc6e00bf3,0xd5a79147,0x06ca6351,0x14292967,0x27b70a85,0x2e1b2138,0x4d2c6dfc,0x53380d13,0x650a7354,0x766a0abb,0x81c2c92e,0x92722c85,0xa2bfe8a1,0xa81a664b,0xc24b8b70,0xc76c51a3,0xd192e819,0xd6990624,0xf40e3585,0x106aa070,0x19a4c116,0x1e376c08,0x2748774c,0x34b0bcb5,0x391c0cb3,0x4ed8aa4a,0x5b9cca4f,0x682e6ff3,0x748f82ee,0x78a5636f,0x84c87814,0x8cc70208,0x90befffa,0xa4506ceb,0xbef9a3f7,0xc67178f2],rr=(x,n)=>(x>>>n)|(x<<(32-n));for(let p=0;p<b.length;p+=64){const w=[];for(let i=0;i<16;i++)w[i]=(b[p+i*4]<<24)|(b[p+i*4+1]<<16)|(b[p+i*4+2]<<8)|b[p+i*4+3];for(let i=16;i<64;i++){const x=w[i-15],y=w[i-2];w[i]=((rr(x,7)^rr(x,18)^(x>>>3))+w[i-16]+(rr(y,17)^rr(y,19)^(y>>>10))+w[i-7])|0;}let[a0,b0,c,d,e,f,g,hh]=h;for(let i=0;i<64;i++){const t1=(hh+(rr(e,6)^rr(e,11)^rr(e,25))+((e&f)^(~e&g))+k[i]+w[i])|0,t2=((rr(a0,2)^rr(a0,13)^rr(a0,22))+((a0&b0)^(a0&c)^(b0&c)))|0;hh=g;g=f;f=e;e=(d+t1)|0;d=c;c=b0;b0=a0;a0=(t1+t2)|0;}[a0,b0,c,d,e,f,g,hh].forEach((v,i)=>h[i]=(h[i]+v)|0);}return hex(h);}
function identity(s){const b=utf8(s);return {size_bytes:b.length,sha256:sha256(b),git_blob:sha1([...utf8("blob "+b.length+"\0"),...b])};}
return {utf8,sha1,sha256,identity};
})();
const makeGitHelpers=(function makeGitHelpers(H){
 const object=(type,bytes)=>H.sha1([...H.utf8(type+" "+bytes.length+"\0"),...bytes]);
 const blob=text=>object("blob",H.utf8(text));
 function treeInfo(leaves){
  const root=new Map(),seen=new Set(),directories={};
  for(const e of leaves){
   if(!e.path||e.path.startsWith("/")||e.path.includes("\0")||seen.has(e.path)||!(/^[0-9a-f]{40}$/).test(e.sha))throw Error("Invalid Git leaf");
   seen.add(e.path);const parts=e.path.split("/");if(parts.some(p=>!p||p==="."||p===".."))throw Error("Invalid Git path");
   let node=root;
   for(let i=0;i<parts.length-1;i++){if(!node.has(parts[i]))node.set(parts[i],{type:"tree",children:new Map()});const v=node.get(parts[i]);if(v.type!=="tree")throw Error("Git path conflict");node=v.children;}
   const name=parts[parts.length-1];if(node.has(name))throw Error("Git path conflict");node.set(name,e);
  }
  const compare=(a,b)=>{const x=H.utf8(a[0]+(a[1].type==="tree"?"/":"")),y=H.utf8(b[0]+(b[1].type==="tree"?"/":""));for(let i=0;i<Math.min(x.length,y.length);i++)if(x[i]!==y[i])return x[i]-y[i];return x.length-y.length;};
  function visit(node,path){
   const bytes=[];
   for(const[name,v]of [...node.entries()].sort(compare)){
    const sub=path?path+"/"+name:name,isTree=v.type==="tree",sha=isTree?visit(v.children,sub):v.sha,mode=isTree?"40000":v.mode;
    if(!isTree&&!["100644","100755","120000","160000"].includes(mode))throw Error("Unsupported Git mode");
    bytes.push(...H.utf8(mode+" "+name+"\0"));for(let i=0;i<40;i+=2)bytes.push(parseInt(sha.slice(i,i+2),16));
   }
   const sha=object("tree",bytes);directories[path]=sha;return sha;
  }
  const hash=visit(root,"");return{root:hash,directories};
 }
 return {utf8:H.utf8,sha1:H.sha1,sha256:H.sha256,blob,object,tree:leaves=>treeInfo(leaves).root,treeInfo};
});
return Object.assign(makeGitHelpers(H),{identity:H.identity});
})()