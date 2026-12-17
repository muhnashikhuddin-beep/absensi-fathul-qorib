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
 static boolean remembered(Context c){return new AtomicFile(new File(c.getNoBackupFilesDir(),"session")).getBaseFile().exists();}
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
  draftName="draft-"+(account.matches("[a-zA-Z0-9_-]{43}=?")?account:java.util.UUID.randomUUID().toString());
 }
 public void onCreate(Bundle b){
  super.onCreate(b);

  getWindow().setStatusBarColor(0xff07554f);
  try{
   JSONObject saved=new JSONObject(readPrivate("session"));
   String id=saved.getString("draft"),key=saved.getString("token");
   if(key.matches("[a-f0-9]{64}")&&id.matches("draft-[a-zA-Z0-9_=-]+")){
    draftName=id;token=key;openAdmin();return;
   }
  }catch(Exception ex){file("session").delete();}
  LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setGravity(Gravity.CENTER_VERTICAL);
  int pad=(int)(24*getResources().getDisplayMetrics().density);root.setPadding(pad,pad,pad,pad);
  TextView title=new TextView(this);title.setText("Admin Fathul Qorib");title.setTextColor(0xff07554f);title.setTextSize(24);
  android.graphics.drawable.Drawable logo=getDrawable(R.drawable.hadir);
  int unit=Math.round(8*getResources().getDisplayMetrics().density);
  logo.setBounds(0,0,4*unit,4*unit);title.setCompoundDrawables(logo,null,null,null);
  title.setCompoundDrawablePadding(unit);title.setGravity(android.view.Gravity.CENTER_VERTICAL);root.addView(title);
  TextView info=new TextView(this);info.setText("Pilih akun Google yang terdaftar. Salin kode dari browser, lalu kembali ke sini dalam 2 menit.");info.setPadding(0,pad,0,pad);root.addView(info);
  Button go=new Button(this);go.setText("Masuk dengan Google");
  go.setOnClickListener(v->{try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(MainActivity.HOME+"?fq=login")));}catch(Exception e){notice("Browser tidak tersedia");}});root.addView(go);
  code=new EditText(this);code.setHint("Kode sekali pakai");code.setSingleLine();code.setInputType(129);code.setSaveEnabled(false);root.addView(code);
  submit=new Button(this);submit.setText("Buka menu admin");root.addView(submit);
  submit.setOnClickListener(v->{
   String k=code.getText().toString().trim().toLowerCase(java.util.Locale.ROOT);
   if(!k.matches("[a-f0-9]{16}")){code.setError("Masukkan 16 karakter kode");return;}
   submit.setEnabled(false);submit.setText("Memeriksa akun…");code.setText("");
   request("login","",k,0);
  });
  Button cancel=new Button(this);cancel.setText("Kembali ke laporan");cancel.setOnClickListener(v->finish());root.addView(cancel);
  ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.addView(root);setContentView(scroll);
 }
 void notice(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
 static String enc(String s)throws Exception{return URLEncoder.encode(s,"UTF-8");}
 JSONObject post(String op,String rev,String payload)throws Exception{
  try(InputStream in=stream(op,rev,payload)){
   ByteArrayOutputStream bytes=new ByteArrayOutputStream();
   byte[] buf=new byte[8192];int n;
   while((n=in.read(buf))!=-1){if(bytes.size()+n>262144)throw new IOException();bytes.write(buf,0,n);}
   return new JSONObject(bytes.toString("UTF-8"));
  }
 }
 InputStream stream(String op,String rev,String payload)throws Exception{
  URL u=new URL(MainActivity.HOME);
  String form="action=fq-admin-2&op="+enc(op)+"&rev="+enc(rev)+"&token="+enc(token)+("login".equals(op)?"&codeFq=":"&payload=")+enc(payload);
  for(int hop=0;hop<4;hop++){
   if(!"https".equals(u.getProtocol())||!("script.google.com".equals(u.getHost())||"script.googleusercontent.com".equals(u.getHost())))throw new IOException();
   HttpURLConnection c=(HttpURLConnection)u.openConnection();
   boolean transferred=false;
   try{
    c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(90000);c.setUseCaches(false);
    if(hop==0){
     c.setDoOutput(true);c.setRequestMethod("POST");c.setRequestProperty("Content-Type","application/x-www-form-urlencoded; charset=UTF-8");
     byte[] body=form.getBytes(StandardCharsets.UTF_8);c.setFixedLengthStreamingMode(body.length);
     try(OutputStream out=c.getOutputStream()){out.write(body);}
    }
    int status=c.getResponseCode();
    if(status==302||status==303){u=new URL(u,c.getHeaderField("Location"));continue;}
    if(status!=200||!String.valueOf(c.getContentType()).startsWith("application/json"))throw new IOException();
    InputStream in=new FilterInputStream(c.getInputStream()){
     int consumed;
     public int read(byte[] b,int off,int len)throws IOException{
      int n=super.read(b,off,len);
      if(n>0&&(consumed+=n)>24000000)throw new IOException();
      return n;
     }
     public void close()throws IOException{try{super.close();}finally{c.disconnect();}}
    };
    transferred=true;return in;
   }finally{if(!transferred)c.disconnect();}
  }throw new IOException();
 }
 void request(String op,String rev,String data,int id){
  queue.execute(()->{
   JSONObject result;
   try{result=post(op,rev,data);}catch(Exception ex){result=new JSONObject();try{result.put("error","Respons belum diterima. Periksa internet dan deployment admin v2.0 sebelum mencoba lagi.");}catch(Exception ignored){}}
   final JSONObject r=result;
   runOnUiThread(()->{
    if(isDestroyed()||isFinishing()||closing)return;
    if(op.equals("addAdmin")){
     String message=r.optBoolean("added")?data+" sudah aktif sebagai Admin. Silakan masuk dengan Google di APK.":
       r.optString("error","Admin belum ditambahkan. Perbarui deployment Code.gs ke 2.2.0.");
     new AlertDialog.Builder(this).setTitle(r.optBoolean("added")?"Admin ditambahkan":"Periksa penambahan admin")
      .setMessage(message).setPositiveButton("Tutup",null).show();
     return;
    }
    if(op.equals("login")){
     submit.setEnabled(true);submit.setText("Buka menu admin");
     if(!r.optBoolean("ok")||!r.optString("token").matches("[a-f0-9]{64}")){notice(r.optString("error","Kode tidak berlaku"));return;}
     session(r);
     if(!writePrivate("session","{\"token\":\""+token+"\",\"draft\":\""+draftName+"\"}"))notice("Sesi tidak dapat disimpan di HP ini.");
     openAdmin();
    }else if(web!=null){
     String value=android.util.Base64.encodeToString(r.toString().getBytes(StandardCharsets.UTF_8),android.util.Base64.NO_WRAP);
     for(int i=0;i<value.length();i+=150000)web.evaluateJavascript("window.replyPart("+id+",'"+value.substring(i,Math.min(i+150000,value.length()))+"',"+(i+150000>=value.length())+")",null);
    }
   });
  });
 }
 // Only the native confirmation can submit an address. Never accept it from WebView frames.
 private void addAdminDialog(){
  if(closing||isFinishing()||token.isEmpty())return;
  EditText field=new EditText(this);
  field.setSingleLine();field.setHint("Email akun Google");
  field.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
  int pad=(int)(24*getResources().getDisplayMetrics().density);
  AlertDialog form=new AlertDialog.Builder(this).setTitle("Tambah admin")
   .setMessage("Masukkan akun Google pengurus yang akan diberi akses admin.")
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
   runOnUiThread(()->{if(!closing){closing=true;file("session").delete();recreate();}});
  }
  @JavascriptInterface public void call(String op,String rev,String data,int id){
   if(!token.isEmpty()&&!closing&&op.matches("save|publish|check")&&data.length()<=14000000)request(op,rev,data,id);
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
  new AlertDialog.Builder(this).setTitle("Keluar dari akun?").setMessage("Sesi dan draf lokal akan dihapus. Sinkronkan dahulu.").setNegativeButton("Tidak",null).setPositiveButton("Ya",(d,i)->{loggingOut=true;closing=true;file("session").delete();file(draftName).delete();closeApp();}).show();
 }
 public void onBackPressed(){if(web==null){confirmExit();return;}web.evaluateJavascript("typeof adminBack==='function' && adminBack()",v->{if(!"true".equals(v))confirmExit();});}
 protected void onDestroy(){
  closing=true;releaseWeb();
  if(loggingOut&&!token.isEmpty())queue.execute(()->{try{post("logout","","");}catch(Exception ignored){}token="";});
  queue.shutdown();super.onDestroy();
 }
}
