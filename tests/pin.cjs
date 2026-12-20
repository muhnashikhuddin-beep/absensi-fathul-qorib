const fs=require('fs'),assert=require('node:assert/strict'),vm=require('vm');
const html=fs.readFileSync(__dirname+'/../assets/admin.html','utf8')
function fn(a,b){const start=html.indexOf(a);assert(start>=0);let end=html.indexOf(b,start);assert(end>start);return html.slice(start,end)}
const code=fn('function fxNorm(', 'const fxAdjCache=')+fn('function mergeFinger(', 'function indexFiles(')
const api=vm.runInNewContext('const str=a=>String(a||"").trim();'+code+';({fxPlan,mergeFinger})')
const row=(pin,nama,lokal='6',khos='DIS')=>({pin,nama,lokal,khos,kelas:'6 B',kamar:'DIS 2'})
const a=row('10',"M. SYAFI'I"),b=row('20','M SYAFII','9')
const plan=(master,rows,adjust={},fixLog=[])=>{const m={master,files:[[{rows}],[]],adjust};return api.fxPlan(m,{fixLog,months:{m}})}
const p=plan([b],[a]);assert.equal(p.route.get('10'),'20')
assert.equal(plan([a,b],[a,b]).master.length,1)
assert.equal(plan([a,b],[a,b],{10:{iw:1},20:{manual:true}}).route.size,0)
assert.equal(plan([b],[a,row('30',a.nama)]).route.size,0)
assert.equal(plan([b],[a,row('20','ALI MUCHSIN')]).route.size,0)
assert.equal(plan([b,row('30',b.nama)],[a]).route.size,0)
assert.equal(plan([b],[a],{},[{from:'10',action:'Orang berbeda'}]).route.size,0)
assert.equal(plan([row('20','MUHAMMAD NUR','6')],[row('10','MUHAMMAD NUR')]).route.get('10'),'20')
assert.equal(plan([row('20','MUHAMMAD NUR','9','NH')],[row('10','MUHAMMAD NUR')]).route.size,0)
assert.equal(plan([row('20','MUHAMMAD NUR','6','NH')],[{pin:'10',nama:'MUHAMMAD NUR'}]).route.size,0)
assert.equal(plan([row('20','ALI SYAFII','6','NH')],[row('10',"ALI SYAFI'I")]).route.size,0)
assert.equal(api.mergeFinger('P','P'),'P')
const link={id:'1',from:'10',to:'20',target:'COBA NAMA SATU',names:['COBA NAMA SATU']}
const known=plan([row('20',link.target)],[row('20','coba nama sat')],{},[link]);assert.equal(known.route.get('10'),'20')
assert.equal(plan([row('20',link.target)],[row('20','coba')],{},[link]).alerts.size,1)
console.log('14 pemeriksaan lulus')
const skip=vm.runInNewContext('const str=a=>String(a||"").trim();'+code+';fxSkipInactive')
const out={...a,status:'BOYONG'},off={...b,status:'sakit'},none={...a,lokal:''}
const check=(master,fixLog=[])=>skip({master},{master,fixLog},{route:new Map()},new Map([['50',{names:new Set(['M SYAFII'])}]]))
assert(check([out])('10'))
assert(check([none])('10'))
assert(check([off])('20'))
assert(check([out,off])('50'))
assert(!check([out,b])('50'))
assert(!check([a])('10'))
assert(!check([a])('88'))
assert(check([off],[link])('10'))
assert(!check([b],[link])('10'))
console.log('9 pemeriksaan status lulus')
const pool=[row('41','ABDUL HAMID','5','NH'),row('42','ABDUL HAMID'),{...row('43','ABDUL HAMID'),kelas:'6 A'},{...row('44','ABDUL HAMID','6','NH'),kelas:'6 A'}];
const old=row('99','ABDUL HAMID');
assert.equal(plan(pool,[old]).route.get('99'),'42');
assert.equal(plan([...pool].reverse(),[old]).route.get('99'),'42');
assert.equal(plan(pool,[{...old,kelas:''}]).route.size,0);
assert.equal(plan(pool,[{...old,khos:''}]).route.size,0);
assert.equal(plan([...pool,row('45',old.nama)],[old]).route.size,0);
assert.equal(plan(pool,[{...old,pin:'41'}]).route.size,0);
assert.equal(plan(pool,[{...old,nama:'ABDUL HAMIT'}]).route.get('99'),'42');
assert.equal(plan(pool,[{...old,nama:'ABDUL HAMIT',khos:''}]).route.size,0);
const cur={master:pool,files:[[{rows:[{pin:'99',nama:old.nama}]}],[]],adjust:{}};
assert.equal(api.fxPlan(cur,{months:{cur,prev:{master:[old]}}}).route.get('99'),'42');
assert.equal(plan([row('20','MUHAMMAD NUR','9','NH')],[{pin:'10',nama:'MUHAMMAD NUR'}]).route.get('10'),'20');
assert.equal(plan([row('20','ALI SYAFII','6','NH')],[{pin:'10',nama:"ALI SYAFI'I"}]).route.get('10'),'20');
console.log('11 pemeriksaan tambahan lulus')
const four=vm.runInNewContext('const str=a=>String(a||"").trim();'+code+';fxFour')
const roster=row('77','CONTOH SATU','9','DIS O')
const choose=four([roster],{months:{}},{files:[[],[]]})
assert.equal(choose({...roster,khos:'DIS'}),roster)
for(const fields of [{pin:'78'},{nama:'CONTOH LAIN'},{kelas:'6 C'},{khos:'DH'}])assert.equal(choose({...roster,khos:'DIS',...fields}),null)
