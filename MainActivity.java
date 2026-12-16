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
  AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Sambungan /exec")
   .setMessage("Gunakan alamat Google Apps Script yang Anda percaya. Pilih Bawaan lalu Simpan untuk kembali ke laporan awal.")
   .setView(box).setNegativeButton("Batal",null).setNeutralButton("Bawaan",null).setPositiveButton("Simpan",null).show();
  dialog.getButton(-3).setOnClickListener(v->{field.setText(HOME);field.setSelection(0);});
  dialog.getButton(-1).setOnClickListener(v->{
   String url=field.getText().toString().trim().replaceFirst("/$","");
   if(!url.matches("https://script[.]google[.]com/(?:a/[-a-zA-Z0-9.]+/)?macros/s/[-A-Za-z0-9_]+/exec")){
    field.setError("Gunakan https://script.google.com/macros/s/…/exec");return;
   }
   getPreferences(0).edit().putString("exec",url).apply();
   dialog.dismiss();web.stopLoading();web.clearHistory();home();
  });
 }
 ComponentName alias(int n){return new ComponentName(this,getPackageName()+".Icon"+n);}
 void icons(){
  String[] labels={"Hadir · Hijau","Kitab · Biru","Kalender · Marun"};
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
 void install(FrameLayout frame){
  LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
  LinearLayout bar=new LinearLayout(this);bar.setBackgroundColor(0xff07554f);
  String[] items={"Sambungan /exec","Ikon","Muat ulang"};
  for(int i=0;i<3;i++){
   final int n=i;Button b=new Button(this,null,android.R.attr.borderlessButtonStyle);
   b.setText(items[i]);b.setTextSize(13);b.setTextColor(-1);b.setAllCaps(false);b.setPadding(0,0,0,0);
   b.setOnClickListener(v->{if(n==0)connect();else if(n==1)icons();else home();});
   bar.addView(b,new LinearLayout.LayoutParams(0,dp(48),i==0?1.9f:i==1?0.8f:1.3f));
  }
  root.addView(frame,new LinearLayout.LayoutParams(-1,0,1));root.addView(bar,-1,-2);setContentView(root);
 }
 WebView web; ProgressBar progress; LinearLayout error;
 int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 public void onCreate(Bundle state){
  super.onCreate(state);
  getWindow().setStatusBarColor(0xff07554f);
  FrameLayout frame=new FrameLayout(this);
  web=new WebView(this);frame.addView(web);
  error=new LinearLayout(this);error.setGravity(Gravity.CENTER);error.setOrientation(LinearLayout.VERTICAL);
  error.setBackgroundColor(0xfff6faf9);error.setPadding(dp(26),0,dp(26),0);
  TextView msg=new TextView(this);msg.setText("Laporan belum bisa dibuka.\nPeriksa koneksi internet Anda.");msg.setTextSize(17);msg.setGravity(Gravity.CENTER);msg.setPadding(0,0,0,dp(18));error.addView(msg);
  Button retry=new Button(this);retry.setText("Coba lagi");retry.setOnClickListener(new View.OnClickListener(){public void onClick(View v){home();}});error.addView(retry);
  Button open=new Button(this);open.setText("Buka di browser");open.setOnClickListener(new View.OnClickListener(){public void onClick(View v){external(Uri.parse(endpoint()));}});error.addView(open);
  frame.addView(error);progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);frame.addView(progress,-1,dp(4));install(frame);
  WebSettings settings=web.getSettings();settings.setJavaScriptEnabled(true);settings.setDomStorageEnabled(true);settings.setAllowFileAccess(false);settings.setAllowContentAccess(false);settings.setUseWideViewPort(true);
  CookieManager.getInstance().setAcceptThirdPartyCookies(web,true);
  web.setWebChromeClient(new WebChromeClient(){public void onProgressChanged(WebView v,int n){progress.setProgress(n);progress.setVisibility(n>=100?View.GONE:View.VISIBLE);}});
  web.setWebViewClient(new WebViewClient(){
   public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return r.isForMainFrame()&&route(r.getUrl());}
   public boolean shouldOverrideUrlLoading(WebView v,String s){return route(Uri.parse(s));}
   public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){if(r.isForMainFrame())error.setVisibility(View.VISIBLE);}
   public void onReceivedHttpError(WebView v,WebResourceRequest r,WebResourceResponse e){if(r.isForMainFrame()&&e.getStatusCode()>=400)error.setVisibility(View.VISIBLE);}
  });home();
 }
 void home(){error.setVisibility(View.GONE);web.loadUrl(endpoint());}
 boolean route(Uri u){String h=u.getHost();if("https".equals(u.getScheme())){
 if("script.google.com".equals(h)||"script.googleusercontent.com".equals(h))return false;
 external("accounts.google.com".equals(h)?Uri.parse(endpoint()):u);}return true;}
 void external(Uri u){try{startActivity(new Intent(Intent.ACTION_VIEW,u));}catch(ActivityNotFoundException e){Toast.makeText(this,"Browser tidak tersedia",Toast.LENGTH_SHORT).show();}}
 public void onBackPressed(){if(web.canGoBack()&&error.getVisibility()!=View.VISIBLE){web.goBack();return;}
 new AlertDialog.Builder(this).setTitle("Absensi Fathul Qorib").setItems(new String[]{"Muat ulang","Buka di browser","Keluar"},new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int i){if(i==0)home();else if(i==1)external(Uri.parse(endpoint()));else finish();}}).show();}
 public void onDestroy(){web.destroy();super.onDestroy();}
}
