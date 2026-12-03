// Original neutral icon artwork. No external dependencies or borrowed images.
const fs=require("node:fs"),path=require("node:path");
const icons=[["UNKNOWN",[["e",16,16,12,12,2],["p",[[11,10],[13,8],[18,8],[21,11],[21,14],[16,18],[16,20]],2.3],["d",16,24,1.4]]],["BONE_BARRAGE",[["p",[[6,24],[24,6]],3],["e",5,24,3,2.7,2],["e",8,27,2.5,2.5,2],["e",24,5,2.7,2.7,2],["e",27,8,2.4,2.4,2],["p",[[5,9],[11,9],[11,15]],1.5]]],["SHORTCUT",[["e",16,16,11.5,13,2],["p",[[3,16],[13,16],[10,12]],2],["p",[[13,16],[10,20]],2],["p",[[19,16],[29,16],[26,12]],2],["p",[[29,16],[26,20]],2],["e",16,16,5.5,10,1.4]]],["GASTER_BLASTER",[["p",[[5,12],[5,8],[10,5],[22,5],[27,8],[27,12],[24,19],[21,22],[11,22],[8,19],[5,12]],2.1],["p",[[8,11],[14,13],[12,16]],2.6],["p",[[24,11],[18,13],[20,16]],2.6],["p",[[12,19],[14,17],[18,17],[20,19]],1.5],["p",[[11,24],[13,27],[19,27],[21,24]],1.9],["p",[[16,22],[16,29]],2]]],["LIGHTNING_MANTLE",[["p",[[16,3],[27,7],[26,18],[23,24],[16,29],[9,24],[6,18],[5,7],[16,3]],2],["p",[[17,7],[10,17],[16,17],[13,24],[23,13],[17,13]],2.4]]],["ARC_LIGHTNING",[["p",[[2,22],[9,14],[13,19],[19,7],[24,10],[30,4]],2.8],["p",[[19,7],[16,3]],1.7],["p",[[13,19],[17,27],[24,24]],1.7]]],["SPIRIT_ARSENAL",[["p",[[6,25],[6,9],[9,4],[12,9],[12,25]],1.5],["p",[[4,24],[14,24]],1.8],["p",[[16,27],[16,9],[19,3],[22,9],[22,27]],1.8],["p",[[14,25],[24,25]],1.8],["p",[[26,20],[26,7],[28,4],[30,7],[30,20]],1.4]]],["KINETIC_RELEASE",[["e",13,16,4,4,2.4],["e",13,16,8,8,1.8],["p",[[20,7],[28,16],[20,25]],2.6],["p",[[13,16],[29,16]],2.5],["p",[[25,12],[29,16],[25,20]],2.5]]],["SANS",[["p",[[6,17],[4,13],[5,8],[11,4],[21,4],[27,8],[28,13],[26,17],[22,22],[22,27],[10,27],[10,22],[6,17]],2],["d",10.5,12,2.7],["d",21.5,12,2.7],["p",[[14,18],[16,15],[18,18]],1.8],["p",[[12,23],[20,23]],1.6],["p",[[16,22],[16,26]],1.4]]],["ELEMENTAL",[["p",[[17,3],[18,10],[24,13],[26,20],[22,27],[16,29],[9,27],[6,22],[8,15],[12,19],[11,11],[17,3]],2.3],["p",[[16,15],[19,21],[17,25],[13,25],[12,21],[16,15]],1.4]]],["PHYSICAL",[["p",[[6,21],[6,14],[8,11],[11,11],[11,7],[14,6],[17,8],[17,6],[20,7],[22,10],[24,10],[26,13],[25,20],[22,26],[11,26],[6,21]],2.2],["p",[[11,13],[22,13]],1.4],["p",[[10,18],[20,18],[23,15]],1.6]]],["ENERGY",[["e",16,16,5,5,2],["e",16,16,10,10,1.5],["p",[[16,2],[16,6]],2],["p",[[16,26],[16,30]],2],["p",[[2,16],[6,16]],2],["p",[[26,16],[30,16]],2],["d",16,16,1.8]]],["SPATIAL",[["e",16,16,7,12,2],["e",16,16,13,5,1.8],["d",16,16,2],["p",[[5,7],[27,25]],1.1]]],["SUPERNATURAL",[["p",[[2,16],[8,10],[16,7],[24,10],[30,16],[24,22],[16,25],[8,22],[2,16]],2],["e",16,16,4.5,5,1.8],["d",16,16,1.4],["p",[[16,2],[16,5]],1.8],["p",[[16,27],[16,30]],1.8]]],["WEAPONS_AND_SUMMONS",[["p",[[7,24],[24,7],[27,4],[25,11],[11,26]],2],["p",[[5,19],[13,27]],2],["p",[[8,25],[4,29]],2],["p",[[8,4],[24,20],[27,25],[24,26],[20,23],[4,7],[4,4],[8,4]],1.6],["p",[[18,26],[27,17]],1.8]]],["TRANSFORMATIONS",[["p",[[16,4],[13,11],[5,7],[7,16],[3,19],[11,24],[16,29],[21,24],[29,19],[25,16],[27,7],[19,11],[16,4]],2],["p",[[11,17],[16,20],[21,17]],2],["d",16,13,1.5]]],["SUPPORT",[["p",[[16,3],[27,7],[26,18],[22,24],[16,29],[10,24],[6,18],[5,7],[16,3]],2],["p",[[16,9],[16,22]],3],["p",[[10,15.5],[22,15.5]],3]]],["GATE",[["e",16,16,10,13,2.4],["e",16,16,6.2,10.5,1.4],["p",[[16,7],[19,11],[16,15],[13,19],[16,25]],1.8]]],["OMEGA",[["p",[[9,25],[4,25],[4,21],[10,21],[10,19],[6,15],[6,10],[9,5],[16,3],[23,5],[26,10],[26,15],[22,19],[22,21],[28,21],[28,25],[23,25]],2.4]]],["WARNING",[["p",[[16,3],[30,27],[2,27],[16,3]],2.4],["p",[[16,11],[16,19]],2.8],["d",16,23,1.5]]],["CLOSED",[["e",16,16,12,12,2.3],["p",[[8,24],[24,8]],2.7]]],["WEAPON",[["p",[[7,24],[24,7],[27,4],[25,11],[11,26]],2],["p",[[5,19],[13,27]],2],["p",[[8,25],[4,29]],2]]],["ARMOR",[["p",[[10,4],[13,8],[19,8],[22,4],[29,10],[26,18],[22,16],[22,28],[10,28],[10,16],[6,18],[3,10],[10,4]],2],["p",[[11,13],[16,17],[21,13]],1.4]]],["ACCESSORY",[["p",[[10,3],[22,3],[26,9],[16,16],[6,9],[10,3]],2],["e",16,21,8,9,2],["p",[[10,9],[22,9]],1.4]]],["RARITY",[["p",[[16,2],[28,16],[16,30],[4,16],[16,2]],2.2],["p",[[16,8],[23,16],[16,24],[9,16],[16,8]],1.5]]]];
function lineDist(x,y,a,b){let dx=b[0]-a[0],dy=b[1]-a[1],t=Math.max(0,Math.min(1,((x-a[0])*dx+(y-a[1])*dy)/(dx*dx+dy*dy||1)));return Math.hypot(x-a[0]-t*dx,y-a[1]-t*dy)}
function hit(x,y,s){if(s[0]==="p"){for(let i=1;i<s[1].length;i++)if(lineDist(x,y,s[1][i-1],s[1][i])<=s[2]/2)return true;return false}if(s[0]==="e"){let [_,cx,cy,rx,ry,w]=s;return Math.abs(Math.hypot((x-cx)/rx,(y-cy)/ry)-1)*Math.min(rx,ry)<=w/2}return Math.hypot(x-s[1],y-s[2])<=s[3]}
function be(n){return [(n>>>24)&255,(n>>>16)&255,(n>>>8)&255,n&255]}
function crc32(a){let c=0xffffffff;for(let b of a){c^=b;for(let i=0;i<8;i++)c=(c>>>1)^((c&1)?0xedb88320:0)}return(c^0xffffffff)>>>0}
function chunk(type,data){let t=Array.from(type,x=>x.charCodeAt(0));return [...be(data.length),...t,...data,...be(crc32([...t,...data]))]}
function makeAtlas(icons){let size=160,raw=[];for(let y=0;y<size;y++){raw.push(0);for(let x=0;x<size;x++){let idx=Math.floor(y/32)*5+Math.floor(x/32),xx=x%32,yy=y%32,shapes=icons[idx][1],count=0;for(let dy of [.125,.375,.625,.875])for(let dx of [.125,.375,.625,.875])if(shapes.some(s=>hit(xx+dx,yy+dy,s)))count++;raw.push(255,255,255,Math.round(255*count/16))}}let a=1,b=0;for(let v of raw){a=(a+v)%65521;b=(b+a)%65521}let z=[0x78,0x01];for(let off=0;off<raw.length;off+=65535){let n=Math.min(65535,raw.length-off),m=(~n)&65535;z.push(off+n===raw.length?1:0,n&255,n>>>8,m&255,m>>>8,...raw.slice(off,off+n))}z.push(...be((b<<16)|a));return [137,80,78,71,13,10,26,10,...chunk("IHDR",[...be(size),...be(size),8,6,0,0,0]),...chunk("IDAT",z),...chunk("IEND",[])];}
function makeSkillTexture(shapes){
 let size=32,raw=[];
 for(let y=0;y<size;y++){raw.push(0);for(let x=0;x<size;x++){
  let count=0;for(let dy of [.125,.375,.625,.875])for(let dx of [.125,.375,.625,.875])if(shapes.some(s=>hit(x+dx,y+dy,s)))count++;
  raw.push(255,255,255,Math.round(255*count/16));
 }}
 let a=1,b=0;for(let v of raw){a=(a+v)%65521;b=(b+a)%65521}let n=raw.length,m=(~n)&65535;
 let z=[0x78,0x01,1,n&255,n>>>8,m&255,m>>>8,...raw,...be((b<<16)|a)];
 return [137,80,78,71,13,10,26,10,...chunk("IHDR",[...be(size),...be(size),8,6,0,0,0]),...chunk("IDAT",z),...chunk("IEND",[])];
}
const bytes=Buffer.from(makeAtlas(icons));
const relative="assets/huntersgates/textures/appearance/ui/icons.png";
const root=path.resolve(__dirname,"..");
const targets=[path.join(__dirname,"resourcepack",relative),path.join(root,"addon/src/main/resources",relative)];
const exportsByPath=new Map([[relative,bytes]]);
for(const [name,shapes] of icons.slice(1,8)){
 exportsByPath.set("assets/huntersgates/textures/appearance/skills/"+name.toLowerCase()+".png",
  Buffer.from(makeSkillTexture(shapes)));
}
const roots=[path.join(__dirname,"resourcepack"),path.join(root,"addon/src/main/resources")];
const args=process.argv.slice(2);
if(args.length===1&&args[0]==="--write"){
 for(const [relative,data] of exportsByPath)for(const base of roots){
  const file=path.join(base,relative);
  fs.mkdirSync(path.dirname(file),{recursive:true});fs.writeFileSync(file,data);
 }
}
else if(args.length===1&&args[0]==="--check"){
 for(const [relative,data] of exportsByPath)for(const base of roots){
  const file=path.join(base,relative);
  if(!fs.readFileSync(file).equals(data))throw Error("Icon texture differs from original vector source: "+file);
 }
 // The individual texture crops must represent exactly the original atlas cells.
 const rawAtlas=require("node:zlib").inflateSync(bytes.subarray(41,bytes.length-16));
 // PNG IDAT data starts at byte 41 and is followed by its CRC and IEND.
 if(rawAtlas.length!==160*(160*4+1))throw Error("Unexpected atlas raster");
 for(let i=1;i<=7;i++){
  const raster=require("node:zlib").inflateSync(exportsByPath.get("assets/huntersgates/textures/appearance/skills/"+icons[i][0].toLowerCase()+".png").subarray(41,-16));
  for(let y=0;y<32;y++){
   const start=(Math.floor(i/5)*32+y)*641+1+(i%5)*128;
   if(!raster.subarray(y*129+1,(y+1)*129).equals(rawAtlas.subarray(start,start+128)))throw Error("Skill icon differs from atlas cell: "+icons[i][0]);
  }
 }
 const java=fs.readFileSync(path.join(root,"addon/src/main/java/com/huntersandgates/appearance/PowerIconCatalog.java"),"utf8");
 const names=java.split("public enum Icon {")[1].split(";")[0].match(/[A-Z][A-Z_]+/g);
 if(JSON.stringify(names)!==JSON.stringify(icons.map(i=>i[0])))throw Error("Icon atlas layout drift");
 console.log("Validated original 25-cell icon atlas, seven standalone skill textures and Java mapping.");
}else if(args.length===2&&args[0]==="--preview"){
 const data="data:image/png;base64,"+bytes.toString("base64");
 const cards=icons.map(([name],i)=>'<article><div class="icon" style="background-position:-'+(i%5*64)+'px -'+(Math.floor(i/5)*64)+'px"></div><strong>'+name.toLowerCase().replaceAll("_"," ")+'</strong></article>').join("");
 const html='<!doctype html><html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width"><title>Hunters &amp; Gates icon atlas</title><style>body{font:15px system-ui;background:#101722;color:#e7edf7;margin:32px auto;max-width:900px;padding:0 16px}main{display:grid;grid-template-columns:repeat(auto-fit,minmax(130px,1fr));gap:12px}article{border:1px solid #394a61;background:#182231;border-radius:8px;padding:16px;text-align:center}.icon{width:64px;height:64px;background-image:url('+data+');background-size:320px 320px;margin:0 auto 12px;image-rendering:pixelated}strong{text-transform:capitalize}</style><h1>System artwork</h1><p>Actual original icon atlas. Seven current skill icons, family/category symbols and status marks. Artwork does not unlock abilities.</p><main>'+cards+'</main></html>\n';
 fs.mkdirSync(path.dirname(path.resolve(args[1])),{recursive:true});fs.writeFileSync(args[1],html);
}else throw Error("Use --check, --write or --preview <file>");
