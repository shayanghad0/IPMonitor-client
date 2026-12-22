package dev.mint.ipmonitor;
import android.app.*;
import android.content.*;
import android.os.*;
import android.webkit.*;
import android.view.*;
import org.json.*;
public class Main extends Activity {
 WebView w;
 SharedPreferences prefs;
 public void onCreate(Bundle b){
  super.onCreate(b);
  prefs=getSharedPreferences("ip",0);
  getWindow().setStatusBarColor(0xff0a0c0e);
  w=new WebView(this);w.setBackgroundColor(0xff0a0c0e);
  setContentView(w);
  if(Build.VERSION.SDK_INT>=35)w.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets a=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(a.left,a.top,a.right,a.bottom);return i;});
  w.getSettings().setJavaScriptEnabled(true);
  w.getSettings().setUserAgentString(w.getSettings().getUserAgentString()+" IPMonitor/1.3 (dev.mint.ipmonitor)");
  w.getSettings().setAllowFileAccess(false);w.getSettings().setAllowContentAccess(false);
  w.setWebViewClient(new WebViewClient(){public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return true;}});
  w.addJavascriptInterface(this,"App");
  try(java.io.InputStream in=getAssets().open("index.html")){
   java.io.ByteArrayOutputStream data=new java.io.ByteArrayOutputStream();byte[] buf=new byte[4096];int n;
   while((n=in.read(buf))!=-1)data.write(buf,0,n);
   w.loadDataWithBaseURL("https://monitor.invalid/",data.toString("UTF-8"),"text/html","UTF-8",null);
  }catch(Exception e){throw new RuntimeException(e);}
 }
 @JavascriptInterface public String state(){
  try{NotificationChannel warnings=getSystemService(NotificationManager.class).getNotificationChannel("warnings");return new JSONObject(prefs.getAll()).put("usage",Guard.access(this)).put("busy",Guard.busy).put("warningDisabled",warnings!=null&&warnings.getImportance()==0).put("active",Monitor.active).put("vpn",Monitor.vpn(this)).put("allowed",getSystemService(NotificationManager.class).areNotificationsEnabled()).toString();}catch(Exception e){return "{}";}
 }
 @JavascriptInterface public String apps(){return Guard.apps(this);}
 @JavascriptInterface public void usage(){openSettings("android.settings.USAGE_ACCESS_SETTINGS");}
 @JavascriptInterface public void vpnSettings(){openSettings("android.settings.VPN_SETTINGS");}
 void openSettings(String action){runOnUiThread(()->{try{startActivity(new Intent(action));}catch(Exception e){startActivity(new Intent("android.settings.SETTINGS"));}});}
 @JavascriptInterface public void checkRoot(){Guard.test(prefs);}
 @JavascriptInterface public void unlock(){Guard.unlock(prefs);}
 @JavascriptInterface public void targets(String list,boolean kill){
  prefs.edit().putString("targets",list).putBoolean("kill",kill&&!list.isEmpty()&&Guard.access(this)&&"ready".equals(prefs.getString("rootState",""))).apply();
 }
 @JavascriptInterface public void language(boolean fa){prefs.edit().putBoolean("fa",fa).apply();if(Monitor.active)start();}
 @JavascriptInterface public void configure(int seconds,boolean alerts,boolean map,boolean vpnAlert,String blocked){
  if(!blocked.isEmpty()&&!blocked.matches("[A-Z]{2}(,[A-Z]{2}){0,249}"))return;
  prefs.edit().putBoolean("vpnAlert",vpnAlert).putString("blocked",blocked).putInt("seconds",Math.max(15,seconds)).putBoolean("alerts",alerts).putBoolean("map",map).putBoolean("setup",true).apply();
  if(Monitor.active)start();
 }
 @JavascriptInterface public void start(){runOnUiThread(()->{
  if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0)requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},7);
  startForegroundService(new Intent(this,Monitor.class));
 });}
 @JavascriptInterface public void stop(){stopService(new Intent(this,Monitor.class));}
 @JavascriptInterface public void clear(){prefs.edit().remove("history").apply();}
 @JavascriptInterface public void copy(){runOnUiThread(()->getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("IP",prefs.getString("ip",""))));}
 @JavascriptInterface public void permissions(){runOnUiThread(()->startActivity(new Intent("android.settings.APP_NOTIFICATION_SETTINGS").putExtra("android.provider.extra.APP_PACKAGE",getPackageName())));}
 public void onDestroy(){w.destroy();super.onDestroy();}
}
