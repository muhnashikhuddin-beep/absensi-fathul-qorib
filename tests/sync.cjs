const fs=require('fs'), vm=require('vm'), assert=require('node:assert/strict')
const html=fs.readFileSync(__dirname+'/../assets/admin.html','utf8')
function part(a,b){const i=html.indexOf(a),j=html.indexOf(b,i);assert(i>=0&&j>i);return html.slice(i,j)}
const ctx={validState:()=>true,monthName:()=>'',prompt:()=> '2',clone:structuredClone,toast(){},setTimeout(){},render(){}}
vm.runInNewContext(part('function fxActive(','function fxHas(')+part('function fxValid(','function fxAdj(')+part('function fqDeep(','function fqSummary(')+part('function fqMergeHistory(','function fqCheckpoint(')+part('let fqGuards=', 'async function fqToggleLock')+part('const equalFQ=', 'async function cacheFQ('),ctx)
const link=(n,t)=>({id:'event'+n,from:String(n),to:String(t),names:['CONTOH'],target:'CONTOH'})
const b={current:'a',months:{a:{master:[],adjust:{}}},fixLog:[link(1,2)]}
const l=structuredClone(b),r=structuredClone(b)
l.fixLog.push(link(3,4));r.fixLog.push(link(5,6));r.master=['server'];l.master=['phone']
l.months.a.adjust['4']={iw:1};r.months.a.adjust['6']={ib:2}
const out=ctx.mergeFQ(b,l,r,true)
assert.equal(out.fixLog.length,3);assert.equal(out.master[0],'server');assert.equal(Object.keys(out.months.a.adjust).length,2)
assert.equal(ctx.mergeFQ(null,l,r,true).fixLog.length,3)
assert.equal(ctx.fqMergeHistory(b.fixLog,l.fixLog,l.fixLog).length,2)
assert.throws(()=>ctx.fqMergeHistory([],l.fixLog,[link(3,7)]))
assert.throws(()=>ctx.fqMergeHistory([],l.fixLog,[{...link(3,7),id:'other'}]))
const undo={id:'undo1',from:'1',undo:'event1'}
assert.equal(ctx.fxActive({fixLog:ctx.fqMergeHistory(b.fixLog,[undo],r.fixLog)}).length,1)
ctx.state=structuredClone(b);ctx.state.months.a.lockedFQ={at:1};ctx.fqRememberLocks();ctx.state.months.a.adjust['4']={iw:2};assert(ctx.fqGuard());assert(!ctx.state.months.a.adjust['4'])
assert(ctx.fqDeep({a:1,b:2},{b:2,a:1}))
console.log('Riwayat, bentrok, pembatalan, kunci bulan dan koreksi terpisah lulus')
