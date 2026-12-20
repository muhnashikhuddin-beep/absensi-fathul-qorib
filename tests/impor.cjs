const fs=require('fs'),vm=require('vm'),assert=require('node:assert/strict');
const html=fs.readFileSync(__dirname+'/../assets/admin.html','utf8')
const part=(a,b)=>html.slice(html.indexOf(a),html.indexOf(b,html.indexOf(a)));
const str=x=>String(x??'').trim(),pin=x=>str(x).replace(/^0+(?=\d)/,'');
const r={pin:'8383',nama:'M. SANTRI',lokal:'1'},m={master:[r],files:[[],[]],adjust:{},days:30};
const state={months:{m},fixLog:[]},permDrafts=new Map(),log=[];
const ctx={str,pin,state,month:()=>m,calcMonth:()=>m.master,permDrafts,pendingManual:()=>[],pendingPins:()=>[],fileRows:async f=>f,validatePerm:()=>'',draftKey:p=>p,confirm:t=>{log.push(t);return true},persist:async()=>{},renderView(){},toast:t=>log.push(t),int:Number};
const code=part('function fxNorm(','const fxAdjCache=')+part('const adjFields=','\n')+part('const PERM=','\n')+part('function fxImportRows(', 'async function importManual(')+part('async function importManual(','}catch(e){toast(e.message)}')+'}catch(e){toast(e.message)}}';
vm.runInNewContext(code,ctx);
(async()=>{
const head=['PIN','NAMA','iw','inw','it','ib'],old=['7272','M SANTRI',2,0,0,0];
await ctx.importPerm([head,old]);assert.equal(permDrafts.get('8383')?.iw,2);assert(log[0].includes('7272 → 8383'));permDrafts.clear();
const man=[[...head,'manual','active','hadir','ghoib','blorot','telat'],[...old,1,25,20,5,0,0]];
await ctx.importManual(man);assert.equal(m.adjust['8383']?.hadir,20);assert(!m.adjust['7272']);
await ctx.importPerm([head,old,['8383',...old.slice(1)]]);assert.equal(permDrafts.size,0);
await ctx.importManual([...man,['8383',...man[1].slice(1)]]);assert(log.at(-1).includes('2 ditolak'));
for(const s of [{...r,pin:'7272',nama:'LAIN'},{...r,pin:'19'}]){
 m.master.push(s);await ctx.importPerm([head,old]);assert.equal(permDrafts.size,0);m.master.pop()
}
state.months.old={master:[{...r,pin:'7272',nama:'LAIN'}]};
await ctx.importPerm([head,old]);assert.equal(permDrafts.size,0);
delete state.months.old;
await ctx.importPerm([head,['7272','',2,0,0,0]]);assert.equal(permDrafts.size,0);
await ctx.importPerm([head,['8383',...old.slice(1)]]);assert.equal(permDrafts.size,1);
permDrafts.clear();
m.master=['A','B','A','B'].map((kelas,i)=>({pin:String(41+i),nama:'ABDUL HAMID',kelas,khos:i<2?'NH':'DIS',lokal:'9'}));
const cols=[...head,'KELAS','KHOS'],line=['99','ABDUL HAMID',2,0,0,0,'B','DIS'];
await ctx.importPerm([cols,line]);assert.equal(permDrafts.get('44')?.iw,2);
permDrafts.clear();
await ctx.importPerm([cols,line.slice(0,-1)]);assert.equal(permDrafts.size,0);
await ctx.importManual([[...cols,...man[0].slice(6)],[...line,...man[1].slice(6)]]);assert.equal(m.adjust['44']?.hadir,20);
await ctx.importPerm([cols,['41',...line.slice(1)]]);assert.equal(permDrafts.size,0);
console.log('OK')
})()
