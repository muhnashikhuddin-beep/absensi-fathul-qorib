const fs=require('fs'),vm=require('vm'),assert=require('node:assert/strict');
const html=fs.readFileSync(__dirname+'/../assets/admin.html','utf8');
function part(a,b){let i=html.indexOf(a),j=html.indexOf(b,i);assert(i>=0&&j>i);return html.slice(i,j)}
const state={settings:{takzir:['G']},months:{}};
const ctx={state,str:v=>String(v??'').trim(),int:v=>Number(v||0),fqLast:a=>a.at(-1)};
vm.runInNewContext(part('function sourceDate(','const fxAdjCache=')+part('function indexFiles(','function stat('),ctx)
function check(active,finger,loc='9',extra={},off=[]){
 const master=[{pin:'1',nama:'SANTRI SATU',lokal:loc},{pin:'2',nama:'SANTRI DUA',lokal:'5'}];
 const file={headers:Array.from({length:29},(_,i)=>String(i+1)),rows:master.map((s,i)=>({...s,days:Array(29).fill('P',0,i?29:finger)}))};
 const m={days:29,master,month:5,holidays:off,files:[[file],[file]],adjust:{1:{manual:true,active,hadir:active,...extra}}};
 state.months={m};
 const before=JSON.stringify(m),r=ctx.calcMonthRaw(m)[0];assert.equal(JSON.stringify(m),before);return r
}
let r=check(10,20);assert.equal(r.n.active,29);assert.equal(r.mix.removed.join(','),'20');assert.equal(r.hadir,29)
r=check(12,20);assert.equal(r.mix.removed.join(','),'18,19,20')
r=check(15,12);assert.equal(r.n.G,2);assert.equal(r.hadir,27)
r=check(10,19,'5',{manual9:true,izin9:true,iw:1});assert.equal(r.hadir,28);assert.equal(r.n.G,0)
r=check(10,19,'5');assert.equal(r.n.active,10)
r=check(10,19,'9',{},[25]);assert.equal(r.n.active,28)
r=check(10,0);assert.equal(r.n.active,10)
r=check(15,12,'5',{manual9:true,izin9:false,iw:1});assert.equal(r.n.G,1)
let n={active:2,H:2,T:0,B:0,G:0};ctx.fqCombine(n,['T','B','L','G','H'],4,1);assert.deepEqual(n,{active:4,H:2,T:1,B:1,G:0})
console.log('Gabungan dua arah, hari libur, izin, batas dan data asli OK')
r=check(29,1,'5',{manual9:true,izin9:true,iw:1,ghoib:1,hadir:28})
assert.equal(r.hadir,27);assert.equal(r.n.G,1);assert.equal(r.izin,1)
