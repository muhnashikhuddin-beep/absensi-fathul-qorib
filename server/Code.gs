// Laporan Absensi Fathul Qorib - Google Apps Script
// v3.2: single read-only viewer deployment; offline publisher key required for writes.
const TAB = 'Publikasi';
const COLS = 40;
const CHUNK = 30000;

// Publisher setup patch: visible in the editor, restricted to the bound spreadsheet admin.
// getActiveSpreadsheet is unavailable in deployed web apps. Do not expose keys to clients.
function setup() {
  const ss = SpreadsheetApp.getActiveSpreadsheet();
  const active = String(Session.getActiveUser().getEmail() || '').trim().toLowerCase();
  const effective = String(Session.getEffectiveUser().getEmail() || '').trim().toLowerCase();
  if (!ss || !active || active !== effective) {
    throw new Error('Jalankan setup dari editor Apps Script pada Spreadsheet admin, bukan dari web pengurus.');
  }
  const lock = LockService.getScriptLock();
  lock.waitLock(30000);
  try {
    const p = PropertiesService.getScriptProperties();
    const admin = p.getProperty('ADMIN_EMAIL');
    const savedId = p.getProperty('SHEET_ID');
    if (admin && admin.toLowerCase() !== active) throw new Error('Hanya admin yang terdaftar dapat menjalankan setup.');
    if (savedId && savedId !== ss.getId()) throw new Error('Spreadsheet tidak sesuai dengan database yang sudah terdaftar.');
    const key = p.getProperty('PUBLISHER_KEY');
    if (key && !/^[0-9a-f]{64}$/.test(key)) throw new Error('PUBLISHER_KEY lama tidak valid. Periksa properti skrip; kunci lama tidak diubah otomatis.');
    setup_();
  } finally {
    lock.releaseLock();
  }
}

// Run once from the Apps Script editor while signed in as the owner.
// The trailing underscore prevents this function from being called by the web app.
function setup_() {
  const ss = SpreadsheetApp.getActiveSpreadsheet();
  const email = String(Session.getEffectiveUser().getEmail()).toLowerCase();
  if (!ss || !email) throw new Error('Buka Apps Script dari Spreadsheet milik admin.');
  const p = PropertiesService.getScriptProperties();
  const old = p.getProperty('ADMIN_EMAIL');
  if (old && old !== email) throw new Error('Admin sudah ditetapkan.');
  let sheet = ss.getSheetByName(TAB);
  if (!sheet) sheet = ss.insertSheet(TAB);
  if (sheet.getMaxColumns() < COLS) sheet.insertColumnsAfter(sheet.getMaxColumns(), COLS-sheet.getMaxColumns());
  if (sheet.getLastRow() === 0) {
    sheet.getRange(1,1,1,COLS).setValues([['Kunci','Metadata','Terbit',...Array.from({length:COLS-3},(_,i)=>'Data '+(i+1))]]);
    sheet.setFrozenRows(1);
  } else if (sheet.getRange(1,1).getValue() !== 'Kunci') {
    throw new Error('Tab Publikasi sudah dipakai untuk data lain. Gunakan spreadsheet baru.');
  }
  p.setProperties({SHEET_ID:ss.getId(), ADMIN_EMAIL:email});
  if(!p.getProperty('PUBLISHER_KEY')) p.setProperty('PUBLISHER_KEY',Utilities.getUuid().replace(/-/g,'')+Utilities.getUuid().replace(/-/g,''));
  console.log('Setup berhasil. Salin PUBLISHER_KEY dari Setelan proyek > Properti skrip ke HTML admin offline.');
}
function sameKey_(a,b) {
  if(typeof a!=='string'||typeof b!=='string'||a.length!==64||b.length!==64)return false;
  let diff=0;for(let i=0;i<64;i++)diff|=a.charCodeAt(i)^b.charCodeAt(i);return diff===0;
}
function session_() {
  const props=PropertiesService.getScriptProperties();
  const id=props.getProperty('SHEET_ID');
  if(!id)throw new Error('Admin harus menjalankan setup dari editor Apps Script terlebih dahulu.');
  const sheet=SpreadsheetApp.openById(id).getSheetByName(TAB);
  if(!sheet)throw new Error('Tab Publikasi belum dibuat.');
  return {sheet};
}
// Visibility is governed by the deployment's Google access settings.
// No query parameter grants admin privileges.
function doGet(e) {
  const q = (e && e.parameter) || {};
  if (q.fq==='login'||q.state)return fqLogin_(q);
  if (q.fq === '2') {
    let response;
    try {
      const a = JSON.parse(q.args || '[]');
      if (!Array.isArray(a)) throw Error('Argumen tidak valid.');
      let data;
      switch (q.method) {
        case 'getBootstrap':
          data = getBootstrap(String(a[0] || ''), a[1] === true, String(a[2] || ''), String(a[3] || ''));
          break;
        case 'getReport':
          data = getReport(String(a[0] || ''), String(a[1] || ''));
          break;
        case 'getProfile':
          if (!/^[a-f0-9]{32}$/.test(a[0])) throw Error('Profil tidak valid.');
          data = getProfile(a[0], String(a[1] || ''));
          break;
        default: throw Error('Metode tidak tersedia.');
      }
      response = {ok:true, data:data};
    } catch (err) {
      response = {ok:false, error:String(err).includes('FQ_REV_CHANGED') ?
        'FQ_REV_CHANGED' : 'Data belum tersedia. Periksa publikasi laporan.'};
    }
    return ContentService.createTextOutput(JSON.stringify(response)).setMimeType(ContentService.MimeType.JSON);
  }
  if (q.check === 'apk') {
    let ready = false;
    try { session_(); ready = true; } catch (err) {}
    return ContentService.createTextOutput(JSON.stringify({app:'fathul-qorib',viewer:ready})).setMimeType(ContentService.MimeType.JSON);
  }
  return HtmlService.createHtmlOutputFromFile('Index').addMetaTag('viewport','width=device-width, initial-scale=1').setTitle('Laporan Absensi Fathul Qorib');
}
// Fathul Qorib 3.1. Only published, read-only reports are shared via ScriptCache.
// Values are already gzip + base64 in the existing spreadsheet. No schema change.
const FQ_REV_ = 'FQ31_REVISION';
const FQ_PART_ = 76000;
const FQ_TTL_ = 10800;
const FQ_START_COUNT_ = 18;
const FQ_START_SIZE_ = 1400000;

function keyOK_(key) {
  return typeof key === 'string' && /^(m-\d{4}-(0[1-9]|1[0-2])|e-(muhad|maly)-\d{4}-[12])$/.test(key);
}
function rows_(sheet) {
  const n=sheet.getLastRow()-1;
  return n>0 ? sheet.getRange(2,1,n,3).getValues() : [];
}
function packText_(s) {
  return Utilities.base64Encode(Utilities.gzip(Utilities.newBlob(s,'application/json','data.json')).getBytes());
}
function unpackText_(s) {
  return Utilities.ungzip(Utilities.newBlob(Utilities.base64Decode(s),'application/x-gzip')).getDataAsString('UTF-8');
}
function readCells_(cells) {
  const packed=cells.slice(3).filter(Boolean).map(x=>String(x).slice(2)).join('');
  if(!packed)throw new Error('Laporan kosong. Mohon terbitkan ulang periode ini.');
  return packed;
}
function catalog_(rows) {
  const entries=[];
  rows.forEach((r,i)=>{
    const key=String(r[0]||'');
    if(!keyOK_(key))return;
    const m=JSON.parse(r[1]);
    if(m.kind!==(key.indexOf('m-')===0?'month':'exam'))throw new Error('Jenis laporan tidak cocok.');
    const meta={key:key,updated:String(r[2]),label:m.label,kind:m.kind,year:m.year,month:m.month||null,type:m.type||null,period:m.period||null};
    if(m.kind==='month')meta.compare=m.compare||{};
    entries.push({row:i+2,meta:meta});
  });
  return entries;
}
function context_() {
  const props=PropertiesService.getScriptProperties();
  const id=props.getProperty('SHEET_ID');
  if(!id)throw new Error('Jalankan setup di Spreadsheet admin terlebih dahulu.');
  const rev=props.getProperty(FQ_REV_)||'';
  return {id:id,rev:rev,prefix:'fq31:'+id+':'+rev+':',reads:0,sheet:null};
}
function newContext_(ctx,rev) {
  return {id:ctx.id,rev:rev,prefix:'fq31:'+ctx.id+':'+rev+':',reads:0,sheet:null};
}
function sourceSheet_(c) {
  if(!c.sheet)c.sheet=SpreadsheetApp.openById(c.id).getSheetByName(TAB);
  if(!c.sheet)throw new Error('Tab Publikasi belum dibuat.');
  return c.sheet;
}
// A missing chunk is a cache miss. Never concatenate a partial packet.
function readCache_(ctx,keys) {
  const result=new Map();
  if(!keys.length)return result;
  try {
    const cache=CacheService.getScriptCache();
    for(let start=0;start<keys.length;start+=32){
      const names=keys.slice(start,start+32).map(k=>ctx.prefix+k);
      const heads=cache.getAll(names),extra=[],plans=[];
      names.forEach((name,i)=>{
        const head=heads[name];
        if(!head)return;
        const colon=head.indexOf(':');
        const size=Number(head.slice(0,colon));
        if(colon<1||!Number.isInteger(size)||size<1||size>16000000)return;
        const n=Math.ceil(size/FQ_PART_);
        const tail=[];
        for(let j=1;j<n;j++)tail.push(name+':'+j);
        extra.push(...tail);
        plans.push({name:keys[start+i],size:size,first:head.slice(colon+1),tail:tail});
      });
      const more={};
      for(let i=0;i<extra.length;i+=32)Object.assign(more,cache.getAll(extra.slice(i,i+32)));
      plans.forEach(plan=>{
        if(plan.tail.some(k=>typeof more[k]!=='string'))return;
        const value=plan.first+plan.tail.map(k=>more[k]).join('');
        if(value.length===plan.size && value.slice(0,4)==='H4sI')result.set(plan.name,value);
      });
    }
  }catch(ignored){ /* CacheService is optional. */ }
  return result;
}
function saveCache_(ctx,items) {
  if(!items.size)return;
  try {
    const cache=CacheService.getScriptCache();
    let group={},length=0;
    const flush=()=>{if(length)cache.putAll(group,FQ_TTL_);group={};length=0};
    items.forEach((data,k)=>{
      if(!data)return;
      const name=ctx.prefix+k;
      for(let i=0,n=0;i<data.length;i+=FQ_PART_,n++){
        const value=(n===0?data.length+':':'')+data.slice(i,i+FQ_PART_);
        if(length+value.length>600000)flush();
        group[name+(n?':'+n:'')]=value;
        length+=value.length;
      }
    });
    flush();
  }catch(ignored){ /* A confirmed write to Sheets remains valid. */ }
}
function cachedCatalog_(c) {
  try{
    const value=readCache_(c,['catalog']).get('catalog');
    if(value){
      const list=JSON.parse(unpackText_(value));
      if(Array.isArray(list) && list.every(x=>x.row>=2&&keyOK_(x.meta.key)))return list;
    }
  }catch(ignored){}
  return null;
}
function orderForStart_(records,req) {
  const byDate=records.map(x=>x.meta).sort((a,b)=>b.key.localeCompare(a.key));
  const all=new Set(byDate.map(m=>m.key)),keys=new Set();
  const pick=k=>{if(all.has(k))keys.add(k)};
  if(typeof req.month==='string'&&req.month.startsWith('m-'))pick(req.month);
  const latest=byDate.find(m=>m.kind==='month');
  if(latest)pick(latest.key);
  pick(req.exam);
  ['muhad','maly'].forEach(t=>{const m=byDate.find(x=>x.kind==='exam'&&x.type===t);if(m)pick(m.key)});
  byDate.forEach(m=>pick(m.key));
  return Array.from(keys).slice(0,FQ_START_COUNT_);
}
function selectedEntries_(list,req) {
  if(req.kind==='index')return [];
  if(req.kind==='profile')return list;
  const byKey=new Map(list.map(e=>[e.meta.key,e]));
  if(req.kind==='report'){
    if(!byKey.has(req.key))throw new Error('Laporan belum dipublikasikan.');
    return [byKey.get(req.key)];
  }
  return orderForStart_(list,req).map(k=>byKey.get(k));
}
function makeSnapshot_(ctx,req,allowRead,force){
  if(!ctx.rev||ctx.rev.charAt(0)==='!')return null;
  if(req.expected && req.expected!==ctx.rev)throw new Error('FQ_REV_CHANGED · Publikasi baru tersedia. Segarkan laporan.');
  let list=force?null:cachedCatalog_(ctx);
  const pending=new Map();
  if(!list){
    if(!allowRead)return null;
    const sheet=sourceSheet_(ctx),n=Math.max(0,sheet.getLastRow()-1);
    const full=n<=FQ_START_COUNT_ && req.kind!=='index';
    const rows=n?sheet.getRange(2,1,n,full?COLS:3).getValues():[];
    if(n)ctx.reads++;
    list=catalog_(rows);
    if(full)list.forEach(e=>{
      const row=rows[e.row-2];
      if(row.slice(3).some(Boolean))pending.set(e.meta.key,readCells_(row));
    });
    pending.set('catalog',packText_(JSON.stringify(list)));
  }
  const wanted=selectedEntries_(list,req);
  const keys=wanted.map(e=>e.meta.key).filter(k=>!pending.has(k));
  const data=force?new Map():readCache_(ctx,keys);
  const missing=wanted.filter(e=>!(data.has(e.meta.key)||pending.has(e.meta.key))).sort((a,b)=>a.row-b.row);
  if(missing.length&&!allowRead)return null;
  // Combine adjacent misses. Avoid reading a huge book in one range.
  for(let i=0;i<missing.length;){
    const first=missing[i].row;
    let end=i+1;
    while(end<missing.length&&missing[end].row<=missing[end-1].row+2&&missing[end].row-first<12)end++;
    const part=sourceSheet_(ctx).getRange(first,1,missing[end-1].row-first+1,COLS).getValues();
    ctx.reads++;
    for(let k=i;k<end;k++){
      const target=missing[k],row=part[target.row-first];
      if(!row||row[0]!==target.meta.key||String(row[2])!==target.meta.updated){
        if(!force)return makeSnapshot_(ctx,req,true,true);
        throw new Error('Laporan berubah. Silakan segarkan.');
      }
      pending.set(target.meta.key,readCells_(row));
    }
    i=end;
  }
  saveCache_(ctx,pending);
  pending.forEach((v,k)=>{if(k!=='catalog')data.set(k,v)});
  return {revision:ctx.rev,entries:list,wanted:wanted,data:data,reads:ctx.reads};
}
function viewerSnapshot_(req){
  let ctx=context_();
  if(req.known && req.known===ctx.rev && ctx.rev.charAt(0)!=='!')return {same:true,revision:ctx.rev};
  const warm=makeSnapshot_(ctx,req,false,false);
  if(warm)return warm;
  // Only a miss and the publisher contend for the lock. Re-check after waiting.
  const lock=LockService.getScriptLock();
  lock.waitLock(25000);
  try{
    ctx=context_();
    if(!ctx.rev||ctx.rev.charAt(0)==='!'){
      const rev=Utilities.getUuid();
      PropertiesService.getScriptProperties().setProperty(FQ_REV_,rev);
      ctx=newContext_(ctx,rev);
    }
    return makeSnapshot_(ctx,req,true,false);
  }finally{lock.releaseLock()}
}
// Public read methods return only the existing publication format, never properties or sheet IDs.
function getBootstrap(month,gzip,known,exam){
  const snap=viewerSnapshot_({kind:'start',month:month,exam:exam,known:known});
  if(snap.same)return snap;
  const reports=snap.entries.map(e=>e.meta),packets=[];
  let size=0;
  for(const entry of snap.wanted){
    const key=entry.meta.key,packed=snap.data.get(key);
    const blob=gzip===true?packed:unpackText_(packed);
    if(packets.length&&size+blob.length>(gzip===true?FQ_START_SIZE_:2200000))break;
    size+=blob.length;
    packets.push({key:key,data:blob});
  }
  return {admin:false,revision:snap.revision,reports:reports,gzip:gzip===true,packets:packets,reads:snap.reads};
}
function getIndex(){
  return {admin:false,reports:viewerSnapshot_({kind:'index'}).entries.map(e=>e.meta)};
}
function getReport(key,expected){
  if(!keyOK_(key))throw new Error('Kunci laporan tidak valid.');
  const s=viewerSnapshot_({kind:'report',key:key,expected:expected});
  return unpackText_(s.data.get(key));
}
function getProfile(sid,expected){
  if(typeof sid!=='string'||!/^[0-9a-f]{32}$/.test(sid))throw new Error('Identitas profil tidak valid.');
  const s=viewerSnapshot_({kind:'profile',expected:expected}),out=[];
  for(const e of s.entries){
    const r=JSON.parse(unpackText_(s.data.get(e.meta.key)));
    const person=r.rows.find(x=>x.sid===sid);
    if(person)out.push({key:r.key,kind:r.kind,label:r.label,year:r.year,month:r.month||null,days:r.days||null,countFrom:r.countFrom||1,excelGap:r.excelGap||0,takzirMin:r.takzirMin||1,type:r.type||null,period:r.period||null,row:person});
  }
  return out;
}
// Optional test in the script editor. No changes to the spreadsheet and no student information in logs.
function adminUji_(){
  const ss=SpreadsheetApp.getActiveSpreadsheet(),props=PropertiesService.getScriptProperties();
  const email=String(Session.getActiveUser().getEmail()||'').toLowerCase();
  if(!ss||ss.getId()!==props.getProperty('SHEET_ID')||!email||email!==props.getProperty('ADMIN_EMAIL'))throw new Error('Jalankan dari editor Spreadsheet admin.');
  return props;
}
// Optional in the editor after the previous deployment has published during a /dev test.
function muatUlangCache(){
  const props=adminUji_(),lock=LockService.getScriptLock();
  lock.waitLock(25000);
  try{
    props.setProperty(FQ_REV_,Utilities.getUuid());
  }finally{lock.releaseLock()}
  const info=getBootstrap('',true,'','');
  console.log('Cache diperbarui dari Spreadsheet · '+info.reports.length+' laporan.');
}
function ujiKecepatan(){
  adminUji_();
  for(let i=1;i<=2;i++){
    const start=Date.now(),r=getBootstrap('',true,'','');
    console.log('Uji '+i+' · '+r.packets.length+' dari '+r.reports.length+' laporan · '+r.reads+' pembacaan rentang · '+(Date.now()-start)+' ms di server');
  }
}
function validate_(r) {
  if(!r||!keyOK_(r.key)||typeof r.label!=='string'||r.label.length>100||!Array.isArray(r.rows)||r.rows.length>10000) throw new Error('Format laporan tidak valid.');
  if(r.kind==='month'&&r.key.startsWith('m-')) {
    if(!Number.isInteger(r.year)||!Number.isInteger(r.month)||r.key!=='m-'+r.year+'-'+String(r.month).padStart(2,'0')||![29,30].includes(r.days)||!r.groups) throw new Error('Data bulan tidak valid.');
    for(const g of ['lokal','kelas','khos']) if(!Array.isArray(r.groups[g])||r.groups[g].length>1000) throw new Error('Rekap kelompok tidak valid.');
  } else if(r.kind==='exam'&&r.key.startsWith('e-')) {
    if(!['muhad','maly'].includes(r.type)||!Number.isInteger(r.year)||![1,2].includes(r.period)||r.key!=='e-'+r.type+'-'+r.year+'-'+r.period) throw new Error('Data ikhtibar tidak valid.');
  } else throw new Error('Jenis laporan tidak valid.');
  // Only calculated results and optional daily status codes. Reject raw master / fingerprint timestamps.
  const allowed=r.kind==='month'?['sid','nama','lokal','kelas','khos','maly','status','active','hadir','H','T','B','G','iw','inw','it','ib','izin','tk','daily']:['sid','nama','lokal','kelas','khos','maly','status','active','h','i','g','hp','ip','gp','done'];
  const ids=new Set();
  for(const row of r.rows) {
    if(!row||typeof row.nama!=='string'||Object.keys(row).some(k=>!allowed.includes(k))||Object.values(row).some(v=>v!==null&&!['string','number'].includes(typeof v)))throw new Error('Laporan memuat kolom yang tidak diizinkan.');
    if(row.daily!==undefined&&(r.kind!=='month'||typeof row.daily!=='string'||row.daily.length!==r.days||!/^[HBTGLX?!]+$/.test(row.daily)))throw new Error('Rincian harian tidak valid.');
    if(row.sid!==undefined){if(typeof row.sid!=='string'||!/^[0-9a-f]{32}$/.test(row.sid)||ids.has(row.sid))throw new Error('Identitas profil tidak valid atau ganda.');ids.add(row.sid);}
  }
  // Reject extra nested payloads. Only known report fields can be stored.
  const top=r.kind==='month'?['key','kind','label','year','month','days','countFrom','excelGap','takzirMin','rows','groups']:['key','kind','label','year','type','period','months','rows'];
  if(Object.keys(r).some(k=>!top.includes(k)))throw new Error('Kolom laporan tambahan tidak diizinkan.');
  if(r.kind==='month'){
    if((r.countFrom!==undefined&&(!Number.isInteger(r.countFrom)||r.countFrom<1||r.countFrom>r.days))||(r.excelGap!==undefined&&![0,1].includes(r.excelGap)))throw Error('Rentang tidak valid');
    if(Object.keys(r.groups).some(g=>!['lokal','kelas','khos'].includes(g)))throw new Error('Kelompok tidak valid.');
    for(const g of ['lokal','kelas','khos'])for(const x of r.groups[g]){
      if(!x||typeof x.k!=='string'||!x.a||Object.keys(x).some(k=>!['k','total','wajib','exempt','complete','pending','a'].includes(k))||Object.values(x.a).some(v=>typeof v!=='number'||!Number.isFinite(v)))throw new Error('Rekap kelompok tidak valid.');
      for(const k of ['total','wajib','exempt','complete','pending'])if(!Number.isFinite(x[k]))throw new Error('Jumlah kelompok tidak valid.');
    }
  }else if(!Array.isArray(r.months)||r.months.length!==5||r.months.some(m=>!m||typeof m.label!=='string'||typeof m.loaded!=='boolean'||Object.keys(m).some(k=>!['label','loaded'].includes(k))))throw new Error('Periode ikhtibar tidak valid.');
}
function prepareReport_(r) {
  validate_(r);
  const json=JSON.stringify(r);
  if(json.length>2000000)throw new Error('Ukuran satu laporan terlalu besar.');
  const blob=Utilities.gzip(Utilities.newBlob(json,'application/json','laporan.json'));
  const packed=Utilities.base64Encode(blob.getBytes());
  const chunks=packed.match(new RegExp('.{1,'+CHUNK+'}','g'))||[];
  if(chunks.length>COLS-3)throw new Error('Laporan melebihi kapasitas penyimpanan.');
  const meta={kind:r.kind,label:r.label,year:r.year,month:r.month||null,type:r.type||null,period:r.period||null};
  if(r.kind==='month')meta.compare=Object.fromEntries(['lokal','kelas','khos'].map(g=>[g,r.groups[g].map(x=>({k:x.k,active:x.a.active,hadir:x.a.hadir,izin:x.a.izin,G:x.a.G}))]));
  const metaJSON=JSON.stringify(meta);if(metaJSON.length>45000)throw new Error('Metadata terlalu besar.');
  const values=[r.key,metaJSON,new Date().toISOString(),...chunks.map(v=>'b:'+v)];
  while(values.length<COLS)values.push('');
  return {key:r.key,label:r.label,values};
}
// Called inside the original, authenticated publisher lock. Keep the same tab and 40 columns.
function writePrepared_(sheet,prepared,onWritten){
  const ctx=context_(),before=rows_(sheet);
  const rowsByKey=new Map(before.map((r,i)=>[String(r[0]),i+2]));
  let next=before.length+2;
  const plan=prepared.map(item=>({row:rowsByKey.get(item.key)||next++,item:item})).sort((a,b)=>a.row-b.row);
  const props=PropertiesService.getScriptProperties(),rev=Utilities.getUuid();
  const after=newContext_(ctx,rev);
  // If execution stops in the middle, the next reader rebuilds from confirmed sheet contents.
  props.setProperty(FQ_REV_,'!'+rev);
  try{
    const cap=sheet.getMaxRows();
    if(next-1>cap)sheet.insertRowsAfter(cap,next-1-cap);
    for(let i=0;i<plan.length;){
      let end=i+1;
      while(end<plan.length&&end-i<12&&plan[end].row===plan[end-1].row+1)end++;
      const batch=plan.slice(i,end);
      sheet.getRange(batch[0].row,1,batch.length,COLS).setValues(batch.map(x=>x.item.values));
      SpreadsheetApp.flush();
      batch.forEach(x=>{
        before[x.row-2]=x.item.values.slice(0,3);
        onWritten(x.item);
      });
      i=end;
    }
    // Warm the newly published packets directly from validated data. Unchanged reports
    // are reused only from the previous complete version, or loaded on demand.
    try{
      const entries=catalog_(before),fresh=new Map();
      prepared.forEach(item=>fresh.set(item.key,readCells_(item.values)));
      if(ctx.rev&&ctx.rev.charAt(0)!=='!'){
        const old=cachedCatalog_(ctx);
        if(old){
          const stamps=new Map(old.map(e=>[e.meta.key,e.meta.updated]));
          const same=entries.filter(e=>!fresh.has(e.meta.key)&&stamps.get(e.meta.key)===e.meta.updated);
          readCache_(ctx,same.map(e=>e.meta.key)).forEach((v,k)=>fresh.set(k,v));
        }
      }
      fresh.set('catalog',packText_(JSON.stringify(entries)));
      saveCache_(after,fresh);
      // A one-month upload may be the first use in days. Prepare any other
      // startup reports while publishing so the first viewer need not wait.
      const start={kind:'start'};
      if(selectedEntries_(entries,start).some(x=>!fresh.has(x.meta.key)) && cachedCatalog_(after)){
        makeSnapshot_(after,start,true,false);
      }
    }catch(ignored){ /* Readers will rebuild from Sheets. */ }
  }finally{
    // A failed batch also invalidates the old version. Never serve a stale success.
    props.setProperty(FQ_REV_,rev);
  }
}
function directPublisher_(key,checkOnly){
  const p=PropertiesService.getScriptProperties();
  const id=p.getProperty('SHEET_ID'),admin=p.getProperty('ADMIN_EMAIL');
  if(!id||!admin||String(Session.getEffectiveUser().getEmail()||'').toLowerCase()!==admin||!sameKey_(key,p.getProperty('PUBLISHER_KEY')))throw new Error('Kunci publikasi tidak valid. Gunakan PUBLISHER_KEY dari properti skrip.');
  if(checkOnly)return;
  const sheet=SpreadsheetApp.openById(id).getSheetByName(TAB);
  if(!sheet)throw new Error('Tab Publikasi belum tersedia.');
  return sheet;
}
function receipt_(ok,count,total,message){
  const safe=String(message||'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
  return HtmlService.createHtmlOutput('<!doctype html><html lang="id"><head><meta name="viewport" content="width=device-width,initial-scale=1"><style>body{font:14px Inter,system-ui,sans-serif;background:#f8f7f4;color:#0f172a;margin:0}header{background:white;color:#182044;padding:18px;font-family:Georgia,serif;font-size:26px;letter-spacing:-.8px;border-bottom:1px solid #e2e8f0}main{max-width:650px;margin:20px auto;padding:16px}section{background:white;border:1px solid #e2e8f0;border-radius:17px;padding:24px;box-shadow:0 3px 12px #0f172a07}h1{font-size:23px;margin:0 0 14px;color:#255741}p{line-height:1.5}small{color:#64748b}</style></head><body><header>Laporan Absensi Fathul Qorib</header><main><section><h1>'+(ok?'Publikasi berhasil':count?'Publikasi belum lengkap':'Publikasi gagal')+'</h1><p><strong>'+count+' dari '+total+' laporan tersimpan.</strong></p><p>'+safe+'</p><small>v3.1 Uji &middot; Kembali ke tab aplikasi offline. Pengurus dapat menekan Segarkan untuk langsung melihat perubahan.</small></section></main></body></html>').addMetaTag('viewport','width=device-width, initial-scale=1').setTitle(ok?'Publikasi berhasil':'Status publikasi');
}
// Direct form POST from the local admin HTML. No CORS or login cookie required
// on the anonymous viewer deployment; authorization uses ONLY the separate writer key.
function doPost(e){
  if(e&&e.parameter&&e.parameter.action==='fq-admin-2')return fqAdmin_(e.parameter);
  let total=0,count=0,authorized=false;
  try {
    const p=e&&e.parameter||{};
    if(p.action!=='publish-v1'||typeof p.publisherKey!=='string'||!/^[0-9a-f]{64}$/.test(p.publisherKey))throw new Error('Permintaan publikasi tidak valid.');
    directPublisher_(p.publisherKey,true);authorized=true;
    if(typeof p.payload!=='string'||p.payload.length>12000000)throw new Error('Data terlalu besar. Publikasikan per bulan.');
    const batch=JSON.parse(p.payload);
    if(!batch||batch.format!=='fathul-qorib-publication-v1'||!Array.isArray(batch.reports)||!batch.reports.length||batch.reports.length>120)throw new Error('Format atau jumlah laporan tidak valid. Publikasikan per bulan.');
    total=batch.reports.length;
    const keys=new Set(),prepared=batch.reports.map(r=>{const item=prepareReport_(r);if(keys.has(item.key))throw new Error('Periode laporan ganda.');keys.add(item.key);return item;});
    const lock=LockService.getScriptLock();lock.waitLock(30000);
    try {const sheet=directPublisher_(p.publisherKey);writePrepared_(sheet,prepared,()=>count++);}finally{lock.releaseLock();}
    return receipt_(true,count,total,'Laporan telah diterbitkan ke Google Spreadsheet.');
  }catch(err){return receipt_(false,count,total,authorized?'Periksa data atau koneksi. '+(count?'Sebagian data sudah terbit; ulangi publikasi bila perlu.':'Belum ada laporan yang terkonfirmasi tersimpan.'):'Akses ditolak atau server belum dikonfigurasi. Periksa URL dan kunci publikasi admin.');}
}

// FQ 2.0. Semua helper admin bersifat privat.
function propsFq_(){return PropertiesService.getScriptProperties()}
function randomFq_(){return (Utilities.getUuid()+Utilities.getUuid()).replace(/-/g,'')}
function hashFq_(value){return Utilities.base64EncodeWebSafe(Utilities.computeDigest(Utilities.DigestAlgorithm.SHA_256,value))}
// Keputusan pencocokan PIN hanya dapat diubah Admin dan Super Admin.
function fqSameFixLog_(db,rev,body){
 let previous=[];
 if(rev){
  const sheet=db.getSheetByName(rev.split('.')[0]);
  const packed=sheet.getRange(1,1,sheet.getLastRow(),1).getValues().map(row=>row[0].slice(2)).join('');
  if(hashFq_(packed)!==rev.split('.')[1])throw Error('Versi pusat tidak cocok');
  previous=JSON.parse(unpackText_(packed)).fixLog||[];
 }
 return JSON.stringify(previous)===JSON.stringify(body.fixLog||[]);
}
function fqRole_(mail){
 const p=propsFq_();
 if(mail && mail===p.getProperty('ADMIN_EMAIL'))return 'Super Admin';
 const list=SpreadsheetApp.openById(p.getProperty('SHEET_ID')).getSheetByName('Admin');
 if(!list||list.getLastRow()<2)return '';
 const row=list.getRange(2,1,list.getLastRow()-1,3).getDisplayValues().find(r=>r[0].trim().toLowerCase()===mail);
 return row&&row[2].trim().toLowerCase()==='aktif'&&['Admin','Operator'].includes(row[1].trim())?row[1].trim():'';
}
function fqPage_(msg){
 return HtmlService.createHtmlOutput('<main style="font:18px system-ui;max-width:460px;margin:12vh auto;padding:24px;color:#164e40"><h2>Absensi Fathul Qorib</h2>'+msg+'</main>').addMetaTag('viewport','width=device-width,initial-scale=1');
}
function fqLogin_(q){
 const p=propsFq_(),cache=CacheService.getScriptCache();
 const client=p.getProperty('FQ_CLIENT_ID'),secret=p.getProperty('FQ_CLIENT_SECRET'),redirect=ScriptApp.getService().getUrl();
 if(!client||!secret)return fqPage_('Login Google belum dikonfigurasi oleh pemilik.');
 try{
  if(q.fq==='login'){
   const state=randomFq_();
   cache.put('oauth:'+state,'1',300);
   const args={client_id:client,response_type:'code',redirect_uri:redirect,scope:'openid email',state,prompt:'select_account'};
   const url='https://accounts.google.com/o/oauth2/v2/auth?'+Object.keys(args).map(k=>k+'='+encodeURIComponent(args[k])).join('&amp;');
   return fqPage_('<a target="_top" href="'+url+'">Pilih akun Google</a><p>Masuk hanya jika Anda membuka halaman ini dari aplikasi sendiri.</p>');
  }
  if(!q.code||!/^[a-f0-9]{64}$/.test(q.state)||!cache.get('oauth:'+q.state))throw Error();
  cache.remove('oauth:'+q.state);
  const result=JSON.parse(UrlFetchApp.fetch('https://oauth2.googleapis.com/token',{method:'post',payload:{
   client_id:client,client_secret:secret,code:q.code,grant_type:'authorization_code',redirect_uri:redirect
  }}).getContentText());
  const user=JSON.parse(UrlFetchApp.fetch('https://openidconnect.googleapis.com/v1/userinfo',{headers:{Authorization:'Bearer '+result.access_token}}).getContentText());
  const email=String(user.email||'').toLowerCase();
  if(!user.email_verified||!email||!user.sub||!fqRole_(email))return fqPage_('Akun ini tidak terdaftar sebagai admin aktif.');
  const key=randomFq_().slice(0,16);
  cache.put('pair:'+hashFq_(key),email,120);
  return fqPage_('Salin kode ini ke aplikasi admin di HP atau komputer.<h2 style="user-select:all;font-family:monospace">'+key+'</h2>Berlaku sekali selama 2 menit. Jangan bagikan kode ini.');
 }catch(e){return fqPage_('Login gagal atau kedaluwarsa. Mulai lagi dari aplikasi.')}
}
function fqJson_(v){return ContentService.createTextOutput(JSON.stringify(v)).setMimeType(ContentService.MimeType.JSON)}
function fqAdmin_(p){
 const cache=CacheService.getScriptCache(), lock=LockService.getScriptLock(), props=propsFq_();
 try{
  if(!lock.tryLock(15000))return fqJson_({error:'Server sibuk, coba lagi.'});
  const op=p.op;
  if(op==='login'){
   if(!/^[a-f0-9]{16}$/.test(p.codeFq))throw Error();
   const key='pair:'+hashFq_(p.codeFq),email=cache.get(key);cache.remove(key);
   const role=email&&fqRole_(email);if(!role)throw Error();
   const token=randomFq_(),now=Date.now(),sessions=props.getProperties();
   for(const k of Object.keys(sessions)){
    if(k.startsWith('FQ_SESSION_')&&!(Number(sessions[k].split('|')[0])>now))props.deleteProperty(k);
   }
   props.setProperty('FQ_SESSION_'+hashFq_(token),(now+30*86400000)+'|'+email);
   return fqJson_({ok:true,token,role,account:hashFq_(email)});
  }
  if(!/^[a-f0-9]{64}$/.test(p.token))throw Error();
  const digest=hashFq_(p.token),key='FQ_SESSION_'+digest,legacy='admin:'+digest;
  if(op==='logout'){props.deleteProperty(key);cache.remove(legacy);return fqJson_({ok:true})}
  const saved=props.getProperty(key),parts=(saved||'').split('|');
  const email=saved?(Number(parts.shift())>Date.now()?parts.join('|'):''):cache.get(legacy);
  const role=email&&fqRole_(email);
  if(!role){
   if(saved)props.deleteProperty(key);
   cache.remove(legacy);
   return fqJson_({expired:true,error:'Sesi berakhir atau akses dicabut. Masuk kembali.'});
  }
  if(op==='addAdmin'){
   if(role!=='Super Admin'||email!==props.getProperty('ADMIN_EMAIL'))
    return fqJson_({error:'Hanya Super Admin yang dapat menambah admin.'});
   const address=String(p.payload||'').trim().toLowerCase();
   if(address.length>254||address.includes('..')||!(/^[a-z0-9][a-z0-9._%+-]{0,63}@[a-z0-9](?:[a-z0-9-]*[a-z0-9])?(?:[.][a-z0-9](?:[a-z0-9-]*[a-z0-9])?)+$/.test(address))||address.includes('.@'))
    return fqJson_({error:'Periksa alamat email akun Google.'});
   if(address===email)return fqJson_({error:'Akun ini sudah menjadi Super Admin.'});
   const admins=SpreadsheetApp.openById(props.getProperty('SHEET_ID')).getSheetByName('Admin');
   if(!admins||admins.getRange(1,1,1,3).getDisplayValues()[0].map(v=>v.trim().toLowerCase()).join('|')!=='email|peran|status')
    return fqJson_({error:'Periksa kolom Email, Peran dan Status pada tab Admin.'});
   const last=admins.getLastRow();
   if(last>1&&admins.getRange(2,1,last-1,1).getDisplayValues().some(row=>row[0].trim().toLowerCase()===address))
    return fqJson_({error:'Email sudah terdaftar. Peran dan status lama tetap dipertahankan.'});
   admins.appendRow([address,'Admin','Aktif']);
   SpreadsheetApp.flush();
   return fqJson_({ok:true,added:true});
  }
  const rev=props.getProperty('FQ_EDIT_REV')||'';
  if(!props.getProperty('FQ_PRIVATE_SHEET'))return fqJson_({error:'Pemilik perlu menjalankan siapkanAdminHP.'});
  if(op==='check')return fqJson_({ok:true,rev,role});
  if(op==='load'&&!rev)return fqJson_({ok:true,rev,state:null,role});
  if(op!=='load'&&op!=='save'&&p.rev!==rev)return fqJson_({error:'Versi pusat berubah. Unduh backup Anda, lalu buka ulang data pusat.'});
  if(op==='publish'){
   if(role==='Operator')return fqJson_({error:'Operator tidak dapat menerbitkan laporan.'});
   const batch=JSON.parse(p.payload);
   if(!rev||batch.format!=='fathul-qorib-publication-v1'||!Array.isArray(batch.reports)||!batch.reports.length||batch.reports.length>120)throw Error();
   const items=batch.reports.map(r=>prepareReport_(r));
   if(new Set(items.map(x=>x.key)).size!==items.length)throw Error();
   writePrepared_(session_().sheet,items,()=>{});
   return fqJson_({ok:true,count:items.length});
  }
  const ss=SpreadsheetApp.openById(props.getProperty('FQ_PRIVATE_SHEET'));
  if(ss.getId()===props.getProperty('SHEET_ID'))throw Error();
  const slot=rev.split('.')[0];
  if(op==='load'){
   const sheet=ss.getSheetByName(slot);
   const chunks=sheet.getRange(1,1,sheet.getLastRow(),1).getValues().map(r=>r[0].slice(2)).join('');
   if(hashFq_(chunks)!==rev.split('.')[1])throw Error();
   return fqJson_({ok:true,rev,state:JSON.parse(unpackText_(chunks)),role});
  }
  if(op!=='save'||!p.payload||p.payload.length>14000000)throw Error();
  const body=JSON.parse(p.payload);
  if(body.version!==1||!Array.isArray(body.master)||!body.months||!body.settings)throw Error();
  if(!body.master.length&&!Object.keys(body.months).length)return fqJson_({error:'Data kosong tidak dapat disimpan.'});
  if(role==='Operator'&&p.rev===rev&&!fqSameFixLog_(ss,rev,body))return fqJson_({error:'Hanya Admin dan Super Admin yang dapat mengubah keputusan Fix Data.'});
  return fqJson_(fqEnqueue_(ss,props,email,p.rev,p.payload));
 }catch(e){return fqJson_({error:'Periksa kode, sesi admin, izin dan konfigurasi database pusat.'})}
 finally{if(lock.hasLock())lock.releaseLock()}
}

// Jalankan sekali dari editor Spreadsheet dengan akun pemilik.
function siapkanAdminHP(){
 const ss=SpreadsheetApp.getActiveSpreadsheet(),p=propsFq_();
 const email=String(Session.getActiveUser().getEmail()||'').toLowerCase();
 if(!ss||!email||email!==p.getProperty('ADMIN_EMAIL')||ss.getId()!==p.getProperty('SHEET_ID')||email!==Session.getEffectiveUser().getEmail().toLowerCase())throw Error('Gunakan akun pemilik dari editor yang terikat ke spreadsheet publikasi.');
 const lock=LockService.getScriptLock();lock.waitLock(10000);
 try{
  if(!ss.getSheetByName('Admin')){
   const list=ss.insertSheet('Admin');
   list.getRange('A1:C1').setValues([['Email','Peran','Status']]);list.setFrozenRows(1);
  }
  if(!p.getProperty('FQ_PRIVATE_SHEET')){
   if(p.getProperty('FQ_EDIT_REV'))throw Error('Pulihkan ID database lama dahulu.');
   const database=SpreadsheetApp.create('FQ - Database kerja admin');
   p.setProperty('FQ_PRIVATE_SHEET',database.getId());
  }
  console.log('Database kerja dan tab Admin siap. Jangan bagikan spreadsheet database.');
 }finally{lock.releaseLock()}
}

// Antrian disimpan hanya di database privat. Semua operasi memakai ScriptLock.
const FQ_COLUMNS_ = ['ID kiriman','Waktu masuk','Admin','Status','Versi asal','Versi hasil','Jumlah bagian','Integritas'];
function fqQueue_(db){
 let q=db.getSheetByName('Antrian');
 if(!q)q=db.insertSheet('Antrian');
 const head=q.getRange(1,1,1,8);
 if(!q.getLastRow()){
  head.setValues([FQ_COLUMNS_]).setBackground('#154d3e').setFontColor('#ffffff').setFontWeight('bold');
  q.setFrozenRows(1);
  q.setColumnWidths(1,8,155);
  q.setColumnWidth(3,225);
  q.getRange('B:B').setNumberFormat('dd/MM/yyyy HH:mm:ss');
 }else if(JSON.stringify(head.getValues()[0])!==JSON.stringify(FQ_COLUMNS_))throw Error('Header Antrian berubah');
 return q;
}
function siapkanAntrian(){
 const p=adminUji_(),lock=LockService.getScriptLock();
 lock.waitLock(15000);
 try{
  const id=p.getProperty('FQ_PRIVATE_SHEET');
  if(!id||id===p.getProperty('SHEET_ID'))throw Error('Periksa database kerja admin.');
  const q=fqQueue_(SpreadsheetApp.openById(id));
  const view=fqMonitor_(p),last=q.getLastRow();
  if(last>1){
   const row=q.getRange(last,1,1,8).getValues()[0];
   if(row[3]==='Menunggu')fqApply_(q.getParent(),q,last,row,p);
   const rows=q.getRange(2,1,last-1,4).getValues().map((r,i)=>fqStatusRow_(i+2,r[1],r[3]));
   if(last>view.getMaxRows())view.insertRowsAfter(view.getMaxRows(),last-view.getMaxRows());
   view.getRange(2,1,rows.length,4).setValues(rows);
  }
  SpreadsheetApp.flush();
 }finally{lock.releaseLock()}
}
function fqQueueBody_(q,n,row){
 const size=row[6];
 if(!Number.isInteger(size)||size<1||size>1000)throw Error('Ukuran kiriman tidak sah');
 const data=q.getRange(n,9,1,size).getValues()[0].map(x=>x.slice(2)).join('');
 if(hashFq_(data)!==row[7])throw Error('Kiriman rusak');
 return data;
}
function fqApply_(db,q,n,row,p){
 const rev=p.getProperty('FQ_EDIT_REV')||'';
 const target=row[5];
 if(rev!==target){
  const currentRole=fqRole_(row[2].slice(2));
  if(row[4]!==rev||!currentRole){
   q.getRange(n,4).setValue('Bentrok');
   SpreadsheetApp.flush();
   return;
  }
  const packed=fqQueueBody_(q,n,row);
  if(currentRole==='Operator'&&!fqSameFixLog_(db,rev,JSON.parse(unpackText_(packed)))){
   q.getRange(n,4).setValue('Bentrok');
   SpreadsheetApp.flush();
   return;
  }
  const slot=rev.split('.')[0]==='FQ_A'?'FQ_B':'FQ_A';
  if(target!==slot+'.'+row[7]+'.'+row[0].slice(2,12))throw Error('Versi tidak sah');
  const sheet=db.getSheetByName(slot)||db.insertSheet(slot);
  const chunks=packed.match(/.{1,30000}/g).map(x=>['x:'+x]);
  sheet.clearContents();
  sheet.getRange(1,1,chunks.length,1).setValues(chunks);
  SpreadsheetApp.flush();
  p.setProperty('FQ_EDIT_REV',target);
 }
 q.getRange(n,4).setValue('Selesai');
 SpreadsheetApp.flush();
 q.getRange(n,9,1,row[6]).clearContent();
 SpreadsheetApp.flush();
}
// Tidak menambah baris baru sebelum kiriman terakhir selesai atau ditandai bentrok.
function fqEnqueue_(db,p,email,base,payload){
 if(typeof base!=='string'||(base&&!/^FQ_[AB]\.[\w=-]{40,50}\.[\w-]{10}$/.test(base)))throw Error();
 const q=fqQueue_(db),last=q.getLastRow();
 if(last>1){
  const prev=q.getRange(last,1,1,8).getValues()[0];
  if(prev[3]==='Menunggu'){
   fqApply_(db,q,last,prev,p);
   fqShowStatus_(q,last,p);
  }
 }
 const id='q:'+hashFq_(JSON.stringify([email,base,hashFq_(payload)]));
 let n=last+1;
 if(last>1){
  const found=q.getRange(2,1,last-1,1).createTextFinder(id).matchEntireCell(true).matchCase(true).findNext();
  if(found)n=found.getRow();
 }
 if(n>last){
  const packed=packText_(payload),digest=hashFq_(packed);
  const chunks=packed.match(/.{1,30000}/g).map(x=>'x:'+x);
  if(chunks.length>1000)throw Error();
  const target=(base.startsWith('FQ_A.')?'FQ_B':'FQ_A')+'.'+digest+'.'+id.slice(2,12);
  const row=[id,new Date(),'@ '+email,'Menunggu',base,target,chunks.length,digest];
  const cols=q.getMaxColumns();
  if(cols<8+chunks.length)q.insertColumnsAfter(cols,8+chunks.length-cols);
  if(n>q.getMaxRows())q.insertRowsAfter(n-1,100);
  q.getRange(n,1,1,8+chunks.length).setValues([row.concat(chunks)]);
  SpreadsheetApp.flush();
  fqApply_(db,q,n,row,p);
 }
 fqShowStatus_(q,n,p);
 const entry=q.getRange(n,4,1,3).getValues()[0];
 if(entry[0]==='Selesai'&&entry[2]===p.getProperty('FQ_EDIT_REV'))return {ok:true,rev:entry[2],queue:n};
 return {error:entry[0]==='Bentrok'?'Antrian #'+n+' bentrok. Kiriman disimpan terpisah. Cadangkan draf dan periksa versi pusat.':'Antrian #'+n+' sudah diproses. Muat ulang versi pusat.'};
}
// Dari editor terikat, isi properti FQ_BARIS_BENTROK dengan nomor baris yang akan diperiksa.
function eksporBentrok(){
 const p=adminUji_(),n=Number(p.getProperty('FQ_BARIS_BENTROK'));
 if(!Number.isInteger(n)||n<2)throw Error('Isi FQ_BARIS_BENTROK.');
 const q=SpreadsheetApp.openById(p.getProperty('FQ_PRIVATE_SHEET')).getSheetByName('Antrian');
 const row=q.getRange(n,1,1,8).getValues()[0];
 if(row[3]!=='Bentrok')throw Error('Pilih baris Bentrok.');
 const data=unpackText_(fqQueueBody_(q,n,row));
 const html=HtmlService.createHtmlOutput('<a download="FQ-Bentrok-'+n+'.json" href="data:application/json;base64,'+Utilities.base64Encode(data,Utilities.Charset.UTF_8)+'">Unduh salinan untuk diperiksa</a>');
 SpreadsheetApp.getUi().showModalDialog(html,'Antrian #'+n);
}

function fqStatusRow_(n,date,status){
 if(!['Menunggu','Bentrok','Selesai'].includes(status))throw Error();
 return [n,Utilities.formatDate(date,'Asia/Jakarta','dd/MM/yyyy HH:mm:ss'),status,
 status==='Bentrok'?'Periksa salinan privat sebelum menggabungkan perubahan':status==='Selesai'?'Tersimpan di pusat':'Menunggu proses'];
}
function fqMonitor_(p){
 const ss=SpreadsheetApp.openById(p.getProperty('SHEET_ID'));
 const h=['No. antrean','Waktu masuk (WIB)','Status','Tindak lanjut'];
 const v=ss.getSheetByName('Antrian')||ss.insertSheet('Antrian');
 const head=v.getRange(1,1,1,4);
 if(!v.getLastRow()){
  head.setValues([h]).setBackground('#154d3e').setFontColor('#ffffff').setFontWeight('bold');
  v.setFrozenRows(1);
  [130,195,130,430].forEach((w,i)=>v.setColumnWidth(i+1,w));
  v.setRowHeight(1,34);
 }else if(JSON.stringify(head.getValues()[0])!==JSON.stringify(h))throw Error('Periksa header Antrian');
 return v;
}

function fqShowStatus_(q,n,p){
 try{
  const view=fqMonitor_(p),row=q.getRange(n,1,1,4).getValues()[0];
  if(n>view.getMaxRows())view.insertRowsAfter(view.getMaxRows(),n-view.getMaxRows());
  view.getRange(n,1,1,4).setValues([fqStatusRow_(n,row[1],row[3])]);
  SpreadsheetApp.flush();
 }catch(e){console.warn('Perbarui tampilan melalui siapkanAntrian.')}
}