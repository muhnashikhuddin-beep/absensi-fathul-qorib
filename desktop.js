const deskUrl='__HOME__';
let deskToken='',deskDb,deskRemember=false;
async function deskInit(){
 if(navigator.locks)await new Promise((yes,no)=>navigator.locks.request('fq-admin-desktop-v22',{ifAvailable:true},lock=>{
  if(!lock){no(Error('Tutup tab admin lain sebelum membuka halaman ini.'));return}
  yes();return new Promise(()=>{});
 }).catch(no));
 deskDb=await new Promise((yes,no)=>{
  const req=indexedDB.open('fq-admin-22',1);
  req.onupgradeneeded=()=>req.result.createObjectStore('local');
  req.onsuccess=()=>yes(req.result);req.onerror=()=>no(req.error);
 });
 const rec=await new Promise((yes,no)=>{
  const r=deskDb.transaction('local').objectStore('local').get(deskUrl);
  r.onsuccess=()=>yes(r.result);r.onerror=()=>no(r.error)
 });
 deskToken=rec?.token||'';deskRemember=!!deskToken;return rec?.data;
}
function deskWrite(data){
 return new Promise((yes,no)=>{
  const tx=deskDb.transaction('local','readwrite'),s=tx.objectStore('local');
  if(data)s.put({token:deskRemember?deskToken:'',data},deskUrl);else s.delete(deskUrl);
  tx.oncomplete=()=>yes(true);tx.onabort=()=>no(tx.error);
 });
}
async function deskRequest(op,payload='',token=deskToken){
 if(payload.length>14000000)throw Error('Data terlalu besar · simpan backup');
 const ctl=new AbortController(),timer=setTimeout(()=>ctl.abort(),110000);
 try{
  const body=new URLSearchParams({action:'fq-admin-2',op,token,rev:revision||'',[op==='login'?'codeFq':'payload']:payload});
  const response=await fetch(deskUrl,{method:'POST',body,credentials:'omit',referrerPolicy:'no-referrer',signal:ctl.signal});
  const r=await response.json();
  if(!r.ok)throw Object.assign(Error(r.error||'Periksa deployment Apps Script'),{expired:r.expired,server:true});
  return r;
 }catch(e){if(e.server)throw e;throw Error('Pusat tidak merespons. Periksa internet dan deployment Apps Script.')}
 finally{clearTimeout(timer)}
}
function deskLogin(){
 if($('dlg').open)return;
 modal('<h2>Hubungkan komputer</h2><p>Gunakan akun admin yang sama dengan di HP. Data kerja disimpan di browser ini. Gunakan profil pribadi.</p><p><a href="'+deskUrl+'?fq=login" target="_blank" rel="noopener noreferrer">1. Masuk dengan Google ↗</a></p><label>2. Tempel kode sekali pakai<input id="pairFQ" autocomplete="off" maxlength="16"></label><label><input type="checkbox" id="rememberFQ"> Ingat sesi di komputer pribadi ini</label><p id="deskMessage"></p><div class="row"><button class="primary" id="pairButton">Hubungkan</button><button onclick="closeModal()">Kerja offline</button></div>');
 $('pairButton').onclick=async()=>{
  const code=$('pairFQ').value.trim().toLowerCase();
  if(!/^[a-f0-9]{16}$/.test(code))return $('deskMessage').textContent='Masukkan 16 karakter.';
  $('pairButton').disabled=true;
  try{
   const r=await deskRequest('login',code,'');
   if(!r.account||!r.token)throw Error('Perbarui server admin');
   if(accountFQ&&accountFQ!==r.account){await deskRequest('logout','',r.token);throw Error('Masuk dengan akun pemilik draf ini.')}
   deskToken=r.token;accountFQ=r.account;role=r.role;deskRemember=$('rememberFQ').checked;
   await cacheFQ();closeModal();$('who').textContent=role;await syncCloud();
  }catch(e){$('deskMessage').textContent=e.message;$('pairButton').disabled=false}
 }
}
if(!mobileFQ)window.FQAdmin={
 save(name,content){
  const a=document.createElement('a');a.href=URL.createObjectURL(new Blob([content],{type:'application/octet-stream'}));a.download=name;a.click();setTimeout(()=>URL.revokeObjectURL(a.href),60000);
 },
 async leave(){
  if(!readyFQ||directBusy||editingFQ()||dirtyFQ)return toast('Selesaikan dan sinkronkan perubahan sebelum keluar.');
  if(!confirm('Keluar dan hapus salinan lokal di browser ini?'))return;
  blockedFQ=true;
  try{if(deskToken)await deskRequest('logout')}catch(e){toast('Sesi server belum dicabut.')}
  await deskWrite(null);location.reload()
 },
 async addAdmin(){
  const email=prompt('Email Google admin baru');
  if(!email||!confirm('Aktifkan akses admin untuk '+email+'?'))return;
  try{await deskRequest('addAdmin',email.trim());toast('Admin ditambahkan')}catch(e){toast(e.message)}
 }
};
