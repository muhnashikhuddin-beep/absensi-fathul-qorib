package id.alanwar.fathulqorib.absensi;
import android.app.*;
import android.os.*;
import android.webkit.*;
import android.widget.*;
import android.view.*;
import android.content.*;
import android.net.Uri;
public class MainActivity extends Activity {
 static final String HOME="https://script.google.com/macros/s/AKfycbxwvW4sFmD-HmA-g0wzFtHDQ47AcFLLtcRm9j-U5UizWiDix_JH4SYYcmQrE1lJXJGe/exec";
 String endpoint(){return getPreferences(0).getString("exec",HOME);}
 void connect(){
  EditText field=new EditText(this);
  field.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
  field.setMaxLines(5);field.setTextSize(14);field.setText(endpoint());field.setSelectAllOnFocus(true);
  LinearLayout box=new LinearLayout(this);box.setPadding(dp(18),0,dp(18),0);box.addView(field,-1,-2);
  AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Sambungan data")
   .setMessage("Gunakan alamat laporan yang Anda percaya. Pilih Bawaan lalu Simpan untuk kembali ke laporan awal.")
   .setView(box).setNegativeButton("Batal",null).setNeutralButton("Bawaan",null).setPositiveButton("Simpan",null).show();
  dialog.getButton(-3).setOnClickListener(v->{field.setText(HOME);field.setSelection(0);});
  dialog.getButton(-1).setOnClickListener(v->{
   String url=field.getText().toString().trim().replaceFirst("/$","");
   if(!url.matches("https://script[.]google[.]com/(?:a/[-a-zA-Z0-9.]+/)?macros/s/[-A-Za-z0-9_]+/exec")){
    field.setError("Gunakan https://script.google.com/macros/s/…/exec");return;
   }
   getPreferences(0).edit().putString("exec",url).apply();
   dialog.dismiss();recreate();
  });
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
    .setItems(new String[]{"Sambungan data","Ikon aplikasi","Salin ringkasan","Masuk sebagai Admin"},(dialog,index)->{
      if(index==0)connect();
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
  java.net.URL url=new java.net.URL(endpoint()+"?fq=2&method="+method+"&args="+Uri.encode(args));
  for(int hop=0;hop<4;hop++){
   if(!"https".equals(url.getProtocol())||!("script.google.com".equals(url.getHost())||"script.googleusercontent.com".equals(url.getHost())))return fail("Akses laporan dibatasi. Periksa sambungan data.");
   java.net.HttpURLConnection conn=(java.net.HttpURLConnection)url.openConnection();
   try{
    conn.setInstanceFollowRedirects(false);conn.setConnectTimeout(12000);conn.setReadTimeout(42000);conn.setUseCaches(false);
    int status=conn.getResponseCode();
    if(status>=300&&status<400){url=new java.net.URL(url,conn.getHeaderField("Location"));continue;}
    if(status!=200)return fail("Server tidak dapat diakses ("+status+").");
    String mime=conn.getContentType();
    if(mime==null||!mime.startsWith("application/json"))return fail("Sambungan masih menampilkan halaman web. Minta admin mengaktifkan API laporan versi 1.2.");
    java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();
    try(java.io.InputStream in=conn.getInputStream()){
     byte[] block=new byte[16384];int n;
     while((n=in.read(block))!=-1){
      if(bytes.size()+n>24000000)return fail("Laporan terlalu besar.");
      bytes.write(block,0,n);
     }
    }
    return response("application/json",new java.io.ByteArrayInputStream(bytes.toByteArray()));
   }finally{conn.disconnect();}
  }
  return fail("Periksa alamat laporan.");
 }
 public void onCreate(Bundle state){
  super.onCreate(state);getWindow().setStatusBarColor(0xff07554f);
  if(state==null&&AdminActivity.remembered(this)){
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
 void showViewer(){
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
 public void onBackPressed(){
  if(web==null){finish();return;}
  web.evaluateJavascript("typeof fqHandleBack==='function' && fqHandleBack()",result->{
   if(!"true".equals(result))finish();
  });
 }
 public void onDestroy(){releaseViewer();super.onDestroy();}
}
