const fs=require('fs'),vm=require('vm'),assert=require('node:assert/strict')
const html=fs.readFileSync(__dirname+'/../assets/admin.html','utf8')
function part(a,b){const i=html.indexOf(a),j=html.indexOf(b,i);assert(i>=0&&j>i);return html.slice(i,j)}
const state={settings:{takzir:['G']},months:{}}
const c={state,str:v=>String(v??'').trim(),int:v=>Number(v||0),fqLast:a=>a.at(-1)}
vm.runInNewContext(part('function sourceDate(','const fxAdjCache=')+part('function indexFiles(','function stat(')+part('function plan242(','function batch242('),c)
const master=['1','2'].map(pin=>({pin,nama:'CONTOH '+pin,lokal:pin}))
const file={headers:Array.from({length:30},(_,i)=>String(i+1)),rows:master.map(s=>({...s,days:Array(30).fill('P').fill('A',0,5).fill('L',5,6).fill('A',29)}))}
let m={master,month:5,year:1448,days:30,holidays:[],routineDays:[6],files:[[file],[file]],adjust:{}}
const rules=c.plan242(m,[7,8,9],['1'],'L','Kegiatan','extra')
assert.equal(m.holidays.length,0);Object.assign(m,rules)
const calc=(p,other={})=>c.calcMonthRaw({...m,...other,adjust:{1:p,2:p}},state)
for(const [iw,g,tol,remaining] of [[3,2,0,0],[5,0,0,0],[7,0,2,0],[8,0,3,0],[9,0,3,1]]){
 const p={iw},[r,b]=calc(p)
 assert.equal(r.n.G,g);assert.equal(r.izinReview.tolerated,tol);assert.equal(r.izinReview.remaining,remaining)
 assert.equal(r.complete,!remaining);assert.equal(b.izinReview.tolerated,0)
 assert.equal(r.hadir+r.izin+r.n.G,r.n.active);assert.equal(p.iw,iw)
}
let r=calc({iw:2,inw:1,iwDates:'1,7',inwDates:'8'})[0]
assert.equal(r.izin,1);assert.equal(r.n.G,4);assert.equal(r.n.inw,0)
for(const dates of ['1,1','6,7','1,31','7','10,11'])assert(!calc({iw:2,iwDates:dates})[0].complete)
assert.equal(calc({iw:6},c.plan242(m,[7,8,9],['1'],'A','','extra'))[0].complete,false)
assert(!calc({iw:9},c.plan242(m,[30],null,'L','','extra'))[0].complete)
assert(!calc({iw:9},c.plan242(m,[6],null,'L','','extra'))[0].complete)
assert(!calc({iw:8},c.plan242(m,[7],['1'],'L','','routine'))[0].complete)
assert.equal(calc({iw:5},c.plan242(m,[7],['1'],'X','','extra'))[0].days[6],'X')
assert(!calc({iw:6},{lockedFQ:{settings:state.settings}})[0].complete)
assert.equal(calc({manual:true,active:20,hadir:15,ghoib:5,iw:7})[0].izin,5)
assert(calc({iw:6},{lockedFQ:{izin242:true,settings:state.settings}})[0].complete)
file.rows[0].days[29]='P'
assert(calc({iw:9},c.plan242(m,[30],null,'L','','extra'))[0].complete)
assert.equal(calc({iw:5})[1].days[29],'X')
console.log('Jadwal lokal, izin asli, batas tanggal 30, tanggal izin dan arsip lulus')
