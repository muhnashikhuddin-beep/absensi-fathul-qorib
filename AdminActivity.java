package id.alanwar.fathulqorib.absensi;
import android.app.*;
import android.security.keystore.*;
import android.util.AtomicFile;
import java.security.KeyStore;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import android.content.*;
import android.os.*;
import android.net.Uri;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import java.io.*;
import java.net.*;
import org.json.*;
import java.util.concurrent.*;
import java.nio.charset.StandardCharsets;

public class AdminActivity extends Activity {
 private final ExecutorService queue=Executors.newSingleThreadExecutor();
 private volatile String token="";
 private WebView web;
 private ValueCallback<Uri[]> picker;
 private String export;
 private Button submit;
 private EditText code;
 private volatile boolean closing;
 private boolean loggingOut;
 private String draftName;
 static boolean remembered(Context c){return new AtomicFile(new File(c.getNoBackupFilesDir(),"session-supabase")).getBaseFile().exists();}
 private AtomicFile file(String name){return new AtomicFile(new File(getNoBackupFilesDir(),name));}
 private Cipher cipher(String name,byte[] iv)throws Exception{
  KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
  String alias="fq-private-v1";
  if(!ks.containsAlias(alias)){
   KeyGenerator gen=KeyGenerator.getInstance("AES","AndroidKeyStore");
   gen.init(new KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
    .setBlockModes("GCM").setEncryptionPaddings("NoPadding").setKeySize(256).build());
   gen.generateKey();
  }
  Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
  if(iv==null)c.init(Cipher.ENCRYPT_MODE,ks.getKey(alias,null));
  else c.init(Cipher.DECRYPT_MODE,ks.getKey(alias,null),new GCMParameterSpec(128,iv));
  c.updateAAD(name.getBytes(StandardCharsets.UTF_8));return c;
 }
 private synchronized boolean writePrivate(String name,String data){
  AtomicFile f=file(name);FileOutputStream out=null;
  try{
   Cipher c=cipher(name,null);
   byte[] encrypted=c.doFinal(data.getBytes(StandardCharsets.UTF_8));
   if(c.getIV().length!=12)return false;
   out=f.startWrite();out.write(c.getIV());out.write(encrypted);f.finishWrite(out);return true;
  }catch(Exception ex){if(out!=null)f.failWrite(out);return false;}
 }
 private synchronized String readPrivate(String name)throws Exception{
  byte[] bytes=file(name).readFully();
  Cipher c=cipher(name,java.util.Arrays.copyOf(bytes,12));
  return new String(c.doFinal(bytes,12,bytes.length-12),StandardCharsets.UTF_8);
 }
 private void session(JSONObject r){
  token=r.optString("token");
  String account=r.optString("account","");
  draftName="draft-"+(account.matches("[a-f0-9-]{36}")?account:java.util.UUID.randomUUID().toString());
 }
 public void onCreate(Bundle b){
  super.onCreate(b);

  getWindow().setStatusBarColor(0xff07554f);
  try{
   JSONObject saved=new JSONObject(readPrivate("session-supabase"));
   String id=saved.getString("draft"),key=saved.getString("token");
   if(key.matches("[a-zA-Z0-9._~-]{8,2048}")&&id.matches("draft-[a-zA-Z0-9_=-]+")){
    draftName=id;token=key;openAdmin();return;
   }
  }catch(Exception ex){file("session-supabase").delete();}
  LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setGravity(Gravity.CENTER_VERTICAL);
  int pad=(int)(24*getResources().getDisplayMetrics().density);root.setPadding(pad,pad,pad,pad);
  TextView title=new TextView(this);title.setText("Admin Fathul Qorib");title.setTextColor(0xff07554f);title.setTextSize(24);
  android.graphics.drawable.Drawable logo=getDrawable(R.drawable.hadir);
  int unit=Math.round(8*getResources().getDisplayMetrics().density);
  logo.setBounds(0,0,4*unit,4*unit);title.setCompoundDrawables(logo,null,null,null);
  title.setCompoundDrawablePadding(unit);title.setGravity(android.view.Gravity.CENTER_VERTICAL);root.addView(title);
  TextView info=new TextView(this);info.setText("Masuk dengan akun Supabase yang terdaftar.");info.setPadding(0,pad,0,pad);root.addView(info);
  EditText email=new EditText(this);email.setHint("Email Supabase");email.setSingleLine();email.setInputType(33);root.addView(email);
  code=new EditText(this);code.setHint("Kata sandi Supabase");code.setSingleLine();code.setInputType(129);code.setSaveEnabled(false);root.addView(code);
  submit=new Button(this);submit.setText("Buka menu admin");root.addView(submit);
  submit.setOnClickListener(v->{
   String k=code.getText().toString();
   if(k.isEmpty()||email.length()==0){code.setError("Lengkapi email dan kata sandi");return;}
   submit.setEnabled(false);submit.setText("Memeriksa akun…");code.setText("");
   request("login",email.getText().toString().trim(),k,0);
  });
  Button cancel=new Button(this);cancel.setText("Kembali ke laporan");cancel.setOnClickListener(v->finish());root.addView(cancel);
  ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.addView(root);setContentView(scroll);
 }
 void notice(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
 static String enc(String s)throws Exception{return URLEncoder.encode(s,"UTF-8");}
 private String bearer="";
 private long until;
 private synchronized JSONObject post(String op,String rev,String payload)throws Exception{
  if("login".equals(op)||bearer.isEmpty()||System.currentTimeMillis()>=until){
   boolean login="login".equals(op);
   JSONObject auth=login?FqSupabase.login(rev,payload):FqSupabase.send("/auth/v1/token?grant_type=refresh_token",new JSONObject().put("refresh_token",token),"");
   if(!auth.has("access_token"))return new JSONObject().put("expired",true).put("error","Silakan masuk kembali ke Supabase.");
   String access=auth.getString("access_token"),account=auth.getJSONObject("user").getString("id");
   if(!login&&!draftName.equals("draft-"+account))throw new IOException();
   bearer=access;token=auth.getString("refresh_token");until=System.currentTimeMillis()+1000L*(auth.optInt("expires_in",3600)-90);
   if(login){
    JSONObject result=FqSupabase.rpc(access,"check","",new JSONObject());
    if(!result.optBoolean("ok")){bearer="";token="";return result;}
    return result.put("token",token).put("account",account);
   }
   if(!closing)writePrivate("session-supabase",new JSONObject().put("token",token).put("draft",draftName).toString());
  }
  if("logout".equals(op))return FqSupabase.send("/auth/v1/logout?scope=local",new JSONObject(),bearer);
  JSONObject data=("addAdmin".equals(op)||op.endsWith("Viewer"))?new JSONObject().put("email",payload):payload.isEmpty()?new JSONObject():new JSONObject(payload);
  if(op.matches("allow|revoke|devices|people|patch|save241|previous|versions")){
   JSONObject q=new JSONObject().put("op",op).put("payload",data);
   if(op.equals("save241")||op.equals("patch"))q.put("rev",rev).put("request_id",java.util.UUID.randomUUID().toString());
   return FqSupabase.send("/rest/v1/rpc/fq_manage241",q,bearer);
  }
  if("pinMap".equals(op)){
   String month=data.getString("p_month");
   if(!month.matches("[0-9]{4}-(0[1-9]|1[0-2])"))throw new IOException();
   return FqSupabase.send("/rest/v1/rpc/fq_pin_map",new JSONObject().put("p_month",month),bearer);
  }
  return FqSupabase.rpc(bearer,op,rev,data);
 }
 InputStream stream(String op,String rev,String payload)throws Exception{
  return new ByteArrayInputStream(post(op,rev,payload).toString().getBytes(StandardCharsets.UTF_8));
 }
 void request(String op,String rev,String data,int id){
  queue.execute(()->{
   JSONObject result;
   try{result=post(op,rev,data);}catch(Exception ex){result=new JSONObject();try{result.put("error","Respons belum diterima. Periksa internet dan akun Supabase sebelum mencoba lagi.");}catch(Exception ignored){}}
   final JSONObject r=result;
   runOnUiThread(()->{
    if(isDestroyed()||isFinishing()||closing)return;
    if(op.matches("devices|allow|revoke")){deviceResult(r);return;}
    if(op.endsWith("Viewer")){
     notice(r.optBoolean("ok")?(op.equals("approveViewer")?"Pengurus disetujui.":"Akses pengurus dicabut."):"Periksa hak Super Admin, email dan status login Google.");
     return;
    }
    if(op.equals("addAdmin")){
     String message=r.optBoolean("added")?data+" sudah aktif sebagai Admin. Silakan masuk dengan Supabase di APK.":
       r.optString("error","Admin belum ditambahkan. Pastikan akun sudah terverifikasi.");
     new AlertDialog.Builder(this).setTitle(r.optBoolean("added")?"Admin ditambahkan":"Periksa penambahan admin")
      .setMessage(message).setPositiveButton("Tutup",null).show();
     return;
    }
    if(op.equals("login")){
     submit.setEnabled(true);submit.setText("Buka menu admin");
     if(!r.optBoolean("ok")||!r.optString("token").matches("[a-zA-Z0-9._~-]{8,2048}")){notice(r.optString("error","Login gagal"));return;}
     session(r);
     if(!writePrivate("session-supabase","{\"token\":\""+token+"\",\"draft\":\""+draftName+"\"}"))notice("Sesi tidak dapat disimpan di HP ini.");
     openAdmin();
    }else if(web!=null){
     String value=android.util.Base64.encodeToString(r.toString().getBytes(StandardCharsets.UTF_8),android.util.Base64.NO_WRAP);
     for(int i=0;i<value.length();i+=150000)web.evaluateJavascript("window.replyPart("+id+",'"+value.substring(i,Math.min(i+150000,value.length()))+"',"+(i+150000>=value.length())+")",null);
    }
   });
  });
 }
 // Only the native confirmation can submit an address. Never accept it from WebView frames.
 private void deviceDialog(){
  new AlertDialog.Builder(this).setTitle("Perangkat pengurus").setItems(new String[]{"Setujui perangkat","Daftar dan cabut akses"},(d,i)->{
   if(i==1){request("devices","","",0);return;}
   LinearLayout fields=new LinearLayout(this);fields.setOrientation(LinearLayout.VERTICAL);
   EditText label=new EditText(this),code=new EditText(this);label.setHint("Nama pengurus dan HP");code.setHint("Tempel kode perangkat");
   fields.addView(label);fields.addView(code);
   new AlertDialog.Builder(this).setTitle("Setujui akses baca").setView(fields).setNegativeButton("Batal",null).setPositiveButton("Lanjut",(q,j)->{
    String n=label.getText().toString().trim(),c=code.getText().toString().trim();
    if(n.length()<1||n.length()>80||!c.matches("[0-9a-f]{64}")){notice("Periksa nama dan kode 64 karakter.");return;}
    new AlertDialog.Builder(this).setTitle("Konfirmasi perangkat").setMessage("Sudah memastikan kode ini milik "+n+"? Perangkat dapat membaca semua laporan yang diterbitkan.\n"+c)
    .setNegativeButton("Batal",null).setPositiveButton("Setujui",(x,k)->request("allow","","{\"label\":"+JSONObject.quote(n)+",\"code\":"+JSONObject.quote(c)+"}",0)).show();
   }).show();
  }).show();
 }
 private void deviceResult(JSONObject r){
  if(!r.optBoolean("ok")){notice("Periksa koneksi dan hak Super Admin.");return;}
  JSONArray list=r.optJSONArray("items");
  if(list==null||list.length()==0){notice("Belum ada perangkat yang disetujui.");return;}
  String[] names=new String[list.length()];
  for(int j=0;j<names.length;j++){JSONObject row=list.optJSONObject(j);names[j]=row.optString("label")+" · "+row.optString("code").substring(0,8);}
  new AlertDialog.Builder(this).setTitle("Akses aktif · pilih untuk mencabut").setItems(names,(d,j)->{
   new AlertDialog.Builder(this).setMessage("Cabut akses "+names[j]+"?").setNegativeButton("Batal",null).setPositiveButton("Cabut",(x,k)->request("revoke","","{\"code\":"+JSONObject.quote(list.optJSONObject(j).optString("code"))+"}",0)).show();
  }).setNegativeButton("Tutup",null).show();
 }
 private void addAdminDialog(){
  new AlertDialog.Builder(this).setTitle("Kelola akses").setItems(new String[]{"Setujui pengurus","Cabut akses pengurus","Tambah admin","Perangkat tanpa Google"},(d,i)->{
   if(i==3){deviceDialog();return;}if(i==2){grantAdmin();return;}
   EditText input=new EditText(this);input.setHint("Email Google pengurus");input.setSingleLine();input.setInputType(33);
   String action=i==0?"Setujui":"Cabut akses";
   new AlertDialog.Builder(this).setTitle(action+" pengurus").setMessage("Pengurus harus sudah pernah masuk dengan Google.").setView(input).setNegativeButton("Batal",null).setPositiveButton("Lanjut",(f,n)->{
    String address=input.getText().toString().trim();
    if(!android.util.Patterns.EMAIL_ADDRESS.matcher(address).matches()){notice("Periksa alamat email.");return;}
    new AlertDialog.Builder(this).setTitle(action+"?").setMessage(address).setNegativeButton("Batal",null)
     .setPositiveButton(action,(x,y)->request(i==0?"approveViewer":"revokeViewer","",address,0)).show();
   }).show();
  }).show();
 }
 private void grantAdmin(){
  if(closing||isFinishing()||token.isEmpty())return;
  EditText field=new EditText(this);
  field.setSingleLine();field.setHint("Email akun Supabase");
  field.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
  int pad=(int)(24*getResources().getDisplayMetrics().density);
  AlertDialog form=new AlertDialog.Builder(this).setTitle("Tambah admin")
   .setMessage("Masukkan akun Supabase pengurus yang akan diberi akses admin.")
   .setView(field).setNegativeButton("Batal",null).setPositiveButton("Lanjut",null).create();
  form.show();
  field.setPadding(pad,pad/2,pad,pad/2);
  form.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
   String address=field.getText().toString().trim().toLowerCase(java.util.Locale.ROOT);
   if(address.length()>254||!address.matches("[a-z0-9][a-z0-9._%+-]{0,63}@[a-z0-9.-]+")||
     !android.util.Patterns.EMAIL_ADDRESS.matcher(address).matches()){
    field.setError("Periksa alamat email");return;
   }
   new AlertDialog.Builder(this).setTitle("Beri akses Admin?")
    .setMessage(address+"\n\nAkun ini dapat melihat dan mengubah data santri serta menerbitkan laporan.")
    .setNegativeButton("Kembali",null).setPositiveButton("Tambah admin",(d,i)->{
     form.dismiss();
     if(!closing&&!isFinishing()){notice("Mendaftarkan admin…");request("addAdmin","",address,0);}
    }).show();
  });
 }
 public class Bridge {
  @JavascriptInterface public void addAdmin(){runOnUiThread(()->addAdminDialog());}
  private int backupIndex(){
   int index=0;
   for(int i=1;i<3;i++)if(file(draftName+"-copy"+i).getBaseFile().lastModified()<file(draftName+"-copy"+index).getBaseFile().lastModified())index=i;
   return index;
  }
  @JavascriptInterface public synchronized boolean checkpoint(String data){
   if(closing||token.isEmpty()||data==null||data.length()>14000000)return false;
   return writePrivate(draftName+"-copy"+backupIndex(),data);
  }
  @JavascriptInterface public String copyList(){
   JSONArray list=new JSONArray();
   if(!closing&&!token.isEmpty())try{for(int i=0;i<3;i++){
    long time=file(draftName+"-copy"+i).getBaseFile().lastModified();
    if(time>0)list.put(new JSONObject().put("i",i).put("time",time));
   }}catch(Exception ignored){}
   return list.toString();
  }
  @JavascriptInterface public String readCopy(int i){
   if(!closing&&!token.isEmpty()&&i>=0&&i<3)try{return readPrivate(draftName+"-copy"+i);}catch(Exception ignored){}
   return "";
  }
  @JavascriptInterface public String draft(){
   if(closing||token.isEmpty())return "";
   try{return readPrivate(draftName);}catch(FileNotFoundException ex){return "";}catch(Exception ex){return "invalid";}
  }
  @JavascriptInterface public boolean storeDraft(String data){
   if(closing||token.isEmpty()||data==null||data.length()>29500000)return false;
   if(data.isEmpty()){file(draftName).delete();return true;}
   return writePrivate(draftName,data);
  }
  @JavascriptInterface public void loginAgain(){
   runOnUiThread(()->{if(!closing){closing=true;file("session-supabase").delete();recreate();}});
  }
  @JavascriptInterface public void call(String op,String rev,String data,int id){
   if(!token.isEmpty()&&!closing&&op.matches("save|publish|check|pinMap|people|patch|save241|previous|versions")&&data.length()<=14000000)request(op,rev,data,id);
   else runOnUiThread(()->notice("Data terlalu besar atau sesi berakhir."));
  }
  @JavascriptInterface public void leave(){runOnUiThread(()->confirmExit());}
  @JavascriptInterface public void signOut(){runOnUiThread(()->confirmLogout());}
  @JavascriptInterface public void save(String name,String content){
   runOnUiThread(()->{
    if(export!=null)return;
    export=content;
    Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(name.endsWith(".csv")?"text/csv":"application/json").putExtra(Intent.EXTRA_TITLE,name);
    try{startActivityForResult(i,2);}catch(Exception e){export=null;notice("Tidak ada pengelola file.");}
   });
  }
 }

 void releaseWeb(){
  WebView old=web;web=null;
  if(old!=null){
   if(old.getParent() instanceof ViewGroup)((ViewGroup)old.getParent()).removeView(old);
   old.destroy();
  }
 }
 void recovery(String cause){
  if(isFinishing()||isDestroyed())return;
  LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setGravity(Gravity.CENTER);root.setPadding(40,40,40,40);
  TextView message=new TextView(this);message.setTextSize(17);
  message.setText("Tampilan admin terhenti ("+cause+"). Coba buka kembali data pusat. Perubahan yang belum disimpan mungkin hilang.");
  root.addView(message);
  Button retry=new Button(this);retry.setText("Buka kembali");retry.setOnClickListener(v->openAdmin());root.addView(retry);
  Button exit=new Button(this);exit.setText("Keluar admin");exit.setOnClickListener(v->confirmExit());root.addView(exit);
  setContentView(root);
 }
 void openAdmin(){
  try{openPage();}catch(RuntimeException ex){releaseWeb();recovery("A01");}
 }
 void openPage(){
  web=new WebView(this);web.setSaveEnabled(false);setContentView(web);WebSettings s=web.getSettings();
  s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);
  s.setCacheMode(WebSettings.LOAD_NO_CACHE);web.addJavascriptInterface(new Bridge(),"FQAdmin");
  final String page="https://admin.fq.invalid/admin.html";
  web.setWebViewClient(new WebViewClient(){
   public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail detail){
    if(v==web){releaseWeb();recovery(detail.didCrash()?"A02":"A03");}
    return true;
   }
   public void onPageFinished(WebView v,String address){
    if(v==web&&page.equals(address))v.evaluateJavascript("typeof startAdmin==='function'",result->{
     if(v==web&&"false".equals(result)){releaseWeb();recovery("A04");}
    });
   }
   public boolean shouldOverrideUrlLoading(WebView w,String url){return true;}
   public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){return true;}
   public WebResourceResponse shouldInterceptRequest(WebView w,WebResourceRequest r){
    if(!r.isForMainFrame()&&"https://admin.fq.invalid/central".equals(r.getUrl().toString())&&!token.isEmpty()&&!closing){
     try{
      return new WebResourceResponse("application/json","UTF-8",200,"OK",
       java.util.Collections.singletonMap("Cache-Control","no-store"),stream("load","",""));
     }catch(Exception ex){
      return new WebResourceResponse("application/json","UTF-8",new ByteArrayInputStream(
       "{\"error\":\"Koneksi pusat terputus (A05). Coba lagi.\"}".getBytes(StandardCharsets.UTF_8)));
     }
    }
    try{if(r.isForMainFrame()&&page.equals(r.getUrl().toString()))return new WebResourceResponse("text/html","UTF-8",getAssets().open("admin.html"));}catch(Exception ignored){}
    return new WebResourceResponse("text/plain","UTF-8",new ByteArrayInputStream(new byte[0]));
   }
  });
  web.setWebChromeClient(new WebChromeClient(){
   public boolean onShowFileChooser(WebView v,ValueCallback<Uri[]> cb,FileChooserParams p){
    if(picker!=null)picker.onReceiveValue(null);picker=cb;
    Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE,p.getMode()==FileChooserParams.MODE_OPEN_MULTIPLE);
    try{startActivityForResult(i,1);}catch(Exception e){picker=null;return false;}return true;
   }
  });web.loadUrl(page);
 }
 protected void onActivityResult(int req,int result,Intent data){
  super.onActivityResult(req,result,data);
  if(req==1&&picker!=null){
   Uri[] files=null;
   if(result==RESULT_OK&&data!=null){
    ClipData list=data.getClipData();
    if(list!=null){files=new Uri[list.getItemCount()];for(int n=0;n<files.length;n++)files[n]=list.getItemAt(n).getUri();}
    else if(data.getData()!=null)files=new Uri[]{data.getData()};
    if(files!=null)for(Uri f:files)if(f==null||!"content".equals(f.getScheme())){files=null;break;}
   }
   picker.onReceiveValue(files);picker=null;
  }
  if(req==2&&export!=null){
   final String text=export;export=null;
   if(result==RESULT_OK&&data!=null&&data.getData()!=null){
    final Uri dest=data.getData();
    queue.execute(()->{try(OutputStream out=getContentResolver().openOutputStream(dest,"wt")){out.write(text.getBytes(StandardCharsets.UTF_8));runOnUiThread(()->notice("File tersimpan."));}catch(Exception ex){runOnUiThread(()->notice("Gagal menulis file."));}});
   }
  }
 }
 private AlertDialog exitDialog;
 void closeApp(){
  closing=true;
  setResult(RESULT_OK);
  finish();
 }
 void confirmExit(){
  if(closing||isFinishing()||isDestroyed()||(exitDialog!=null&&exitDialog.isShowing()))return;
  exitDialog=new AlertDialog.Builder(this).setTitle("Keluar dari aplikasi?")
   .setNegativeButton("Tidak",null).setPositiveButton("Ya",(d,i)->closeApp()).show();
 }
 void confirmLogout(){
  new AlertDialog.Builder(this).setTitle("Keluar dari akun?").setMessage("Sesi dan draf lokal akan dihapus. Sinkronkan dahulu.").setNegativeButton("Tidak",null).setPositiveButton("Ya",(d,i)->{loggingOut=true;closing=true;file("session-supabase").delete();file(draftName).delete();for(int slot=0;slot<3;slot++)file(draftName+"-copy"+slot).delete();closeApp();}).show();
 }
 public void onBackPressed(){if(web==null){confirmExit();return;}web.evaluateJavascript("typeof adminBack==='function' && adminBack()",v->{if(!"true".equals(v))confirmExit();});}
 protected void onDestroy(){
  closing=true;releaseWeb();
  if(loggingOut&&!token.isEmpty())queue.execute(()->{try{post("logout","","");}catch(Exception ignored){}token="";});
  queue.shutdown();super.onDestroy();
 }
}

final class FqSupabase {
 static final String ROOT="https://rhnvvehozpcijoiekumj.supabase.co";
 static final String KEY="sb_publishable_askwH4vzpL3UPjWlx_duiw_YIJz4zka";
 static JSONObject send(String path,JSONObject data,String bearer)throws Exception{
  HttpURLConnection c=(HttpURLConnection)new URL(ROOT+path).openConnection();
  try{
   c.setUseCaches(false);c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(90000);
   c.setRequestMethod("POST");c.setRequestProperty("Content-Type","application/json");c.setRequestProperty("apikey",KEY);
   if(!bearer.isEmpty())c.setRequestProperty("Authorization","Bearer "+bearer);
   byte[] body=data.toString().getBytes(StandardCharsets.UTF_8);c.setDoOutput(true);c.setFixedLengthStreamingMode(body.length);
   try(OutputStream out=c.getOutputStream()){out.write(body);}
   int status=c.getResponseCode();
   if(status==204)return new JSONObject().put("ok",true);
   if(status<200||status>=300)return new JSONObject().put("status",status).put("expired",status==401||status==403).put("error","Permintaan Supabase gagal ("+status+"). Periksa akun, akses dan revisi.");
   ByteArrayOutputStream out=new ByteArrayOutputStream();
   try(InputStream in=c.getInputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()+n>48000000)throw new IOException();out.write(b,0,n);}}
   return new JSONObject(out.toString("UTF-8"));
  }finally{c.disconnect();}
 }
 static JSONObject login(String email,String pass)throws Exception{
  return send("/auth/v1/token?grant_type=password",new JSONObject().put("email",email).put("password",pass),"");
 }
 static JSONObject rpc(String bearer,String op,String rev,JSONObject data)throws Exception{
  JSONObject q=new JSONObject().put("op",op).put("payload",data);
  if(rev!=null&&!rev.isEmpty()&&!"null".equals(rev))q.put("rev",rev);
  if("save".equals(op))q.put("request_id",java.util.UUID.randomUUID().toString());
  JSONObject r=send("/rest/v1/rpc/fq_api",q,bearer);
  if(r.has("rev")&&r.isNull("rev"))r.put("rev","");
  if(!r.optBoolean("ok")&&r.has("conflict"))r.put("error","Versi pusat berubah. Cadangkan dulu dan muat ulang.");
  return r;
 }
}
