package id.alanwar.fathulqorib.absensi;
import android.app.*;
import android.os.*;
import android.webkit.*;
import android.widget.*;
import android.view.*;
import android.content.*;
import android.net.Uri;
import org.json.*;
import android.security.keystore.*;
import android.util.AtomicFile;
import java.security.KeyStore;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import java.io.*;
import java.nio.charset.StandardCharsets;
public class MainActivity extends Activity {
 private volatile String viewerToken="";
 private AtomicFile file(String name){return new AtomicFile(new File(getNoBackupFilesDir(),name));}
 private Cipher cipher(String name,byte[] iv)throws Exception{
  KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
  String alias="fq-viewer-v1";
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
 static final String REDIRECT="id.alanwar.fathulqorib.absensi://login/callback";
 static final String SESSION="viewer-session", PENDING="viewer-pending";
 private volatile long expires;
 private boolean busy;
 private static String b64(byte[] data){return android.util.Base64.encodeToString(data,android.util.Base64.NO_WRAP|android.util.Base64.URL_SAFE|android.util.Base64.NO_PADDING);}
 void beginGoogle(){
  try{
   byte[] seed=new byte[48];new java.security.SecureRandom().nextBytes(seed);
   String verifier=b64(seed);
   String challenge=b64(java.security.MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII)));
   if(!writePrivate(PENDING,new JSONObject().put("v",verifier).put("time",System.currentTimeMillis()).toString()))throw new IOException();
   Uri url=Uri.parse(FqSupabase.ROOT+"/auth/v1/authorize").buildUpon().appendQueryParameter("provider","google")
    .appendQueryParameter("redirect_to",REDIRECT).appendQueryParameter("code_challenge",challenge)
    .appendQueryParameter("code_challenge_method","s256").build();
   startActivity(new Intent(Intent.ACTION_VIEW,url));
  }catch(Exception e){Toast.makeText(this,"Gagal memulai login Google.",Toast.LENGTH_LONG).show();}
 }
 private synchronized String activeToken()throws Exception{
  if(!viewerToken.isEmpty()&&System.currentTimeMillis()<expires)return viewerToken;
  JSONObject auth=FqSupabase.send("/auth/v1/token?grant_type=refresh_token",new JSONObject().put("refresh_token",readPrivate(SESSION)),"");
  return remember(auth);
 }
 private synchronized String remember(JSONObject auth)throws Exception{
  if(!auth.has("access_token")){
   if(auth.optInt("status")==400||auth.optBoolean("expired"))file(SESSION).delete();
   viewerToken="";throw new IOException("Masuk kembali dengan Google.");
  }
  if(!writePrivate(SESSION,auth.getString("refresh_token")))throw new IOException();
  expires=System.currentTimeMillis()+Math.max(0,auth.optInt("expires_in",3600)-90)*1000L;
  viewerToken=auth.getString("access_token");return viewerToken;
 }
 private boolean handleGoogle(Intent i){
  Uri uri=i.getData();
  if(uri==null||!REDIRECT.equals(uri.buildUpon().clearQuery().fragment(null).build().toString()))return false;
  setIntent(new Intent());if(busy)return true;
  try{
   JSONObject p=new JSONObject(readPrivate(PENDING));file(PENDING).delete();
   long age=System.currentTimeMillis()-p.getLong("time");String code=uri.getQueryParameter("code");
   if(age<0||age>600000||code==null||code.length()>1024)throw new IOException();
   verify(new JSONObject().put("auth_code",code).put("code_verifier",p.getString("v")));
  }catch(Exception e){if(web==null)loginPanel("Login dibatalkan atau kedaluwarsa. Silakan ulangi.");}
  return true;
 }
 protected void onNewIntent(Intent i){super.onNewIntent(i);if(web==null)handleGoogle(i);}
 void verify(JSONObject exchange){
  if(busy)return;busy=true;
  TextView wait=new TextView(this);wait.setGravity(Gravity.CENTER);wait.setText("Memeriksa akses pengurus…");setContentView(wait);
  new Thread(()->{
   String message=null;
   try{
    String access=exchange==null?activeToken():remember(FqSupabase.send("/auth/v1/token?grant_type=pkce",exchange,""));
    JSONObject r=FqSupabase.rpc(access,"viewerCheck","",new JSONObject());
    if(!r.optBoolean("ok")){
     message=r.optInt("status")==400?"Akses belum disetujui. Hubungi Super Admin, lalu ketuk Periksa lagi.":"Sesi tidak valid atau layanan sedang terganggu.";
     if(r.optBoolean("expired")){file(SESSION).delete();viewerToken="";}
    }
   }catch(Exception ex){message="Sesi belum dapat diperiksa. Periksa koneksi atau masuk lagi.";}
   String error=message;
   runOnUiThread(()->{busy=false;if(isFinishing()||isDestroyed())return;
    if(error!=null)loginPanel(error);else {pairedMode=false;openViewer();}});
  }).start();
 }
 static final String DEVICE="fq-reader-device";
 private volatile boolean pairedMode;
 private JSONObject deviceRead(String op,String rev,JSONObject p)throws Exception{
  JSONObject req=new JSONObject().put("secret",readPrivate(DEVICE)).put("op",op).put("payload",p);
  if(!rev.isEmpty()&&!"empty".equals(rev)&&!"null".equals(rev))req.put("rev",rev);
  return FqSupabase.send("/rest/v1/rpc/fq_reader241",req,"");
 }
 private void pairCode(){
  try{
   if(!file(DEVICE).getBaseFile().exists()){
    byte[] bytes=new byte[32];new java.security.SecureRandom().nextBytes(bytes);
    if(!writePrivate(DEVICE,b64(bytes)))throw new IOException();
   }
   byte[] digest=java.security.MessageDigest.getInstance("SHA-256").digest(readPrivate(DEVICE).getBytes(StandardCharsets.UTF_8));
   StringBuilder b=new StringBuilder();for(byte v:digest)b.append(String.format(java.util.Locale.ROOT,"%02x",v&255));
   String code=b.toString();
   new AlertDialog.Builder(this).setTitle("Akses baca perangkat")
    .setMessage("Salin kode, lalu kirim beserta nama Anda ke Super Admin. Setelah disetujui, tekan Periksa akses.\n\n"+code)
    .setPositiveButton("Salin kode",(d,i)->{
     ((ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Kode perangkat FQ",code));
     loginPanel("Kode disalin. Kirim ke Super Admin dan tunggu persetujuan.");
    }).setNeutralButton("Periksa akses",(d,i)->checkDevice()).setNegativeButton("Tutup",null).show();
  }catch(Exception e){loginPanel("Tidak dapat membaca kunci perangkat.");}
 }
 private void checkDevice(){
  if(busy)return;busy=true;
  TextView wait=new TextView(this);wait.setGravity(Gravity.CENTER);wait.setText("Memeriksa perangkat…");setContentView(wait);
  new Thread(()->{
   String error=null;
   try{
    JSONObject r=deviceRead("viewerCheck","",new JSONObject());
    if(!r.optBoolean("ok"))error=r.optBoolean("pending")?"Akses belum disetujui atau sudah dicabut.":"Gagal memeriksa perangkat.";
   }catch(Exception e){error="Periksa koneksi lalu ulangi.";}
   String msg=error;
   runOnUiThread(()->{busy=false;if(isDestroyed()||isFinishing())return;
    if(msg==null){pairedMode=true;openViewer();}else loginPanel(msg);
   });
  }).start();
 }
 void showViewer(){
  if(file(DEVICE).getBaseFile().exists()&&(pairedMode||!file(SESSION).getBaseFile().exists())){checkDevice();return;}
  if(file(SESSION).getBaseFile().exists())verify(null);else loginPanel("Pengurus bisa memakai kode perangkat atau akun Google yang disetujui Super Admin.");
 }
 void loginPanel(String msg){
  LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setGravity(Gravity.CENTER_VERTICAL);
  box.setPadding(dp(24),dp(24),dp(24),dp(24));
  TextView title=new TextView(this);title.setText("Laporan Absensi Fathul Qorib");title.setTextSize(23);title.setTextColor(0xff07554f);box.addView(title);
  TextView info=new TextView(this);info.setText(msg);info.setPadding(0,dp(16),0,dp(16));box.addView(info);
  if(file(SESSION).getBaseFile().exists()){
   Button retry=new Button(this);retry.setText("Periksa lagi");retry.setOnClickListener(v->verify(null));box.addView(retry);
   Button out=new Button(this);out.setText("Keluar dari akun");out.setOnClickListener(v->connect());box.addView(out);
  }
  Button go=new Button(this),admin=new Button(this);go.setText("Masuk dengan Google");admin.setText("Masuk sebagai Admin");
  go.setOnClickListener(v->beginGoogle());admin.setOnClickListener(v->startActivityForResult(new Intent(this,AdminActivity.class),71));
  Button pair=new Button(this);pair.setText("Pengurus · kode perangkat");pair.setOnClickListener(v->pairCode());box.addView(pair);
  if(file(DEVICE).getBaseFile().exists()){
   Button check=new Button(this);check.setText("Periksa akses perangkat");check.setOnClickListener(v->checkDevice());box.addView(check);
  }
  box.addView(go);box.addView(admin);ScrollView scroll=new ScrollView(this);scroll.addView(box);setContentView(scroll);
 }
 synchronized void connect(){
  file(SESSION).delete();file(PENDING).delete();expires=0;
  String prev=viewerToken;viewerToken="";releaseViewer();
  if(!prev.isEmpty())new Thread(()->{try{FqSupabase.send("/auth/v1/logout?scope=local",new JSONObject(),prev);}catch(Exception ignored){}}).start();
  showViewer();
 }
 ComponentName alias(int n){return new ComponentName(this,getPackageName()+".Icon"+n);}
 void icons(){
  String[] labels={"FQ · Hijau","Kitab · Biru","Kalender · Marun"};
  int[] images={R.drawable.hadir,R.drawable.kitab,R.drawable.kalender};
  android.content.pm.PackageManager pm=getPackageManager();
  LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);
  AlertDialog d=new AlertDialog.Builder(this).setTitle("Ikon aplikasi").setView(box).setNegativeButton("Tutup",null).create();
  for(int i=0;i<3;i++){
   final int index=i;
   int state=pm.getComponentEnabledSetting(alias(i));
   boolean active=state==1||(state==0&&i==0);
   TextView row=new TextView(this);row.setText(labels[i]+(active?"   ✓":""));row.setTextSize(16);row.setTextColor(0xff173d38);
   row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(24),dp(10),dp(12),dp(10));
   android.graphics.drawable.Drawable icon=getDrawable(images[i]);icon.setBounds(0,0,dp(46),dp(46));
   row.setCompoundDrawables(icon,null,null,null);row.setCompoundDrawablePadding(dp(16));
   row.setOnClickListener(v->{
    d.dismiss();if(active)return;
    pm.setComponentEnabledSetting(alias(index),1,1);
    for(int j=0;j<3;j++)if(j!=index)pm.setComponentEnabledSetting(alias(j),2,1);
    Toast.makeText(this,"Ikon diperbarui. Layar utama mungkin perlu beberapa saat.",Toast.LENGTH_LONG).show();
   });box.addView(row,-1,-2);
  }d.show();
 }
 static final String ORIGIN="https://appassets.androidplatform.net";
 WebView web;
 int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 @JavascriptInterface public void menu(){
  runOnUiThread(()->{
   if(isFinishing()||isDestroyed())return;
   new AlertDialog.Builder(this).setTitle("Pengaturan")
    .setItems(new String[]{"Keluar dari akun pengurus","Ikon aplikasi","Salin ringkasan","Masuk sebagai Admin"},(dialog,index)->{
      if(index==0&&pairedMode)new AlertDialog.Builder(this).setMessage("Hapus kode perangkat dari HP? Untuk masuk lagi perlu persetujuan baru.").setNegativeButton("Batal",null).setPositiveButton("Keluar",(dd,ii)->{pairedMode=false;file(DEVICE).delete();releaseViewer();showViewer();}).show();
      else if(index==0)connect();
      else if(index==1)icons();
      else if(index==2)web.evaluateJavascript("copyDesignSummary()",null);else {
       startActivityForResult(new Intent(this,AdminActivity.class),71);
       releaseViewer();
      }
    }).setNegativeButton("Tutup",null).show();
  });
 }
 @JavascriptInterface public void printPage(){
  runOnUiThread(()->{
   if(isFinishing()||isDestroyed())return;
   android.print.PrintManager printer=(android.print.PrintManager)getSystemService(PRINT_SERVICE);
   if(printer!=null)printer.print("Absensi FQ",web.createPrintDocumentAdapter("Laporan Fathul Qorib"),null);
  });
 }
 WebResourceResponse response(String mime,java.io.InputStream data){
  WebResourceResponse result=new WebResourceResponse(mime,"UTF-8",data);
  result.setResponseHeaders(java.util.Collections.singletonMap("Cache-Control","no-store"));
  return result;
 }
 WebResourceResponse fail(String message){
  String json="{\"ok\":false,\"error\":"+org.json.JSONObject.quote(message)+"}";
  return response("application/json",new java.io.ByteArrayInputStream(json.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
 }
 WebResourceResponse data(Uri request)throws Exception{
  String method=request.getQueryParameter("method"),args=request.getQueryParameter("args");
  if(method==null||!method.matches("getBootstrap|getProfile|getReport")||args==null||args.length()>1600)return fail("Permintaan tidak valid.");
  JSONArray a=new JSONArray(args);
  boolean boot=method.equals("getBootstrap"),profile=method.equals("getProfile");
  JSONObject p=new JSONObject();
  if(!boot)p.put(profile?"sid":"key",a.getString(0));
  JSONObject r=pairedMode?deviceRead(boot?"index":profile?"profile":"report",boot?"":a.optString(1,""),p):FqSupabase.rpc(activeToken(),boot?"index":profile?"profile":"report",boot?"":a.optString(1,""),p);
  if(!r.optBoolean("ok"))return fail("Laporan belum dapat dimuat. Periksa hak akses atau masuk kembali.");
  if(boot){
   if(r.isNull("revision"))r.put("revision","empty");
   JSONArray reports=r.getJSONArray("reports");
   for(int i=0;i<reports.length();i++){
    JSONObject c=reports.getJSONObject(i).optJSONObject("compare");if(c==null)continue;
    for(String g:new String[]{"lokal","kelas","khos"}){
     JSONArray arr=c.optJSONArray(g);if(arr==null)continue;
     for(int j=0;j<arr.length();j++){
      JSONObject item=arr.getJSONObject(j),values=item.optJSONObject("a");
      if(values!=null)for(String k:new String[]{"active","hadir","izin","G"})item.put(k,values.opt(k));
     }
    }
   }
   r=new JSONObject().put("ok",true).put("data",r.put("admin",false).put("gzip",false).put("reads",1).put("packets",new JSONArray()));
  }else if(!profile)r.put("data",r.getJSONObject("data").toString());
  return response("application/json",new java.io.ByteArrayInputStream(r.toString().getBytes("UTF-8")));
 }
 public void onCreate(Bundle state){
  super.onCreate(state);getWindow().setStatusBarColor(0xff07554f);
  if(handleGoogle(getIntent()))return;
  if(state==null&&!file(SESSION).getBaseFile().exists()&&AdminActivity.remembered(this)){
   startActivityForResult(new Intent(this,AdminActivity.class),71);return;
  }
  showViewer();
 }
 void releaseViewer(){
  WebView old=web;web=null;
  if(old!=null){
   if(old.getParent() instanceof ViewGroup)((ViewGroup)old.getParent()).removeView(old);
   old.destroy();
  }
 }
 protected void onActivityResult(int req,int result,Intent data){
  super.onActivityResult(req,result,data);
  if(req==71&&result==RESULT_OK){finishAndRemoveTask();return;}
  if(req==71&&web==null&&!isFinishing())showViewer();
 }
 void openViewer(){
  releaseViewer();
  web=new WebView(this);setContentView(web);
  WebSettings settings=web.getSettings();settings.setJavaScriptEnabled(true);
  settings.setAllowFileAccess(false);settings.setAllowContentAccess(false);
  settings.setCacheMode(WebSettings.LOAD_NO_CACHE);
  web.addJavascriptInterface(this,"AndroidFQ");
  web.setWebViewClient(new WebViewClient(){
   public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail detail){
    if(v==web){releaseViewer();Button retry=new Button(MainActivity.this);retry.setText("Buka kembali laporan");retry.setOnClickListener(x->showViewer());setContentView(retry);}
    return true;
   }
   public boolean shouldOverrideUrlLoading(WebView v,String s){return true;}
   public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return true;}
   public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){
    Uri u=r.getUrl();
    try{
     if((ORIGIN+"/index.html").equals(u.toString()))return response("text/html",getAssets().open("index.html"));
     if(!r.isForMainFrame()&&"https".equals(u.getScheme())&&"appassets.androidplatform.net".equals(u.getAuthority())&&"/data".equals(u.getPath()))return data(u);
    }catch(Exception ex){return fail("Tidak dapat mengambil laporan. Periksa internet dan coba lagi.");}
    return fail("Alamat tidak didukung.");
   }
  });
  web.loadUrl(ORIGIN+"/index.html");
 }
 protected void onResume(){
  super.onResume();
  if(web!=null&&!busy){releaseViewer();showViewer();}
 }
 public void onBackPressed(){
  if(web==null){finish();return;}
  web.evaluateJavascript("typeof fqHandleBack==='function' && fqHandleBack()",result->{
   if(!"true".equals(result))finish();
  });
 }
 public void onDestroy(){releaseViewer();super.onDestroy();}
}
