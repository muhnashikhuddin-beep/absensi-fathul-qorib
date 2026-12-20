const fs=require('fs'),vm=require('vm'),assert=require('node:assert/strict')
const src=fs.readFileSync(__dirname+'/../assets/admin.html','utf8')
function part(a,b){const start=src.indexOf(a),end=src.indexOf(b,start);assert(start>0&&end>start);return src.slice(start,end)}
const c={str:String}
vm.runInNewContext(part('function fxNorm(','\n')+ '\n'+part('function fxLabel(','\n')+'\n'+part('function fqDormant(','function fxSkipInactive(')+part('function fqDeep(','function fqSummary(')+part('var people241','async function fqArchive241('),c)
const month=()=>({master:[],files:[0,1].map(()=>[{rows:[{pin:'7',nama:'TEST',days:['A']}]}]),adjust:{}})
const a={months:{a:month(),b:month(),c:month(),d:month()},current:'a'}
assert(c.fqDormant(a).has('7'))
for(const change of [b=>b.months.b.files[1][0].rows[0].days.push('P'),b=>b.months.d.master.push({pin:'7'}),b=>b.fixLog=[{from:'7'}],b=>b.months.b.adjust['7']={iw:1},b=>delete b.months.c,b=>b.months.a.files[0][0].rows[0].nama='Other']){
 const b=structuredClone(a);change(b);assert(!c.fqDormant(b).has('7'))
}
const b=structuredClone(a);b.months.a.adjust['7']={iw:2}
assert.equal(c.fqDelta241(a,b).months.a[7].iw,2)
assert.equal(c.fqDelta241(b,a).months.a[7],null)
b.months.b.master.push({pin:'8'});assert.equal(c.fqDelta241(a,b),null)
c.people241={'7:test':'one','7:other':'two'}
assert.equal(c.fqId241({pin:'9',identityPin:'7',identityName:'Te.st',nama:'Te St'}),'one')
assert.equal(c.fqId241({pin:'7',nama:'Other'}),'two')
console.log('PIN dorman, perubahan per baris dan ID lintas bulan lulus')
