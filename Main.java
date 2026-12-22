package dev.mint.ipmonitor.release;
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
  super.onCreate(b);Servers.init(this);
  prefs=getSharedPreferences("ip",0);
  getWindow().setStatusBarColor(0xff0a0c0e);
  WebView.setWebContentsDebuggingEnabled(false);
  w=new WebView(this);w.setBackgroundColor(0xff0a0c0e);
  setContentView(w);
  if(Build.VERSION.SDK_INT>=35)w.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets a=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(a.left,a.top,a.right,a.bottom);return i;});
  w.getSettings().setJavaScriptEnabled(true);
  w.getSettings().setUserAgentString(w.getSettings().getUserAgentString()+" IPMonitor/1.6.2 (dev.mint.ipmonitor.release)");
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
  try{ProxyProfile current=Wire.proxy;NotificationChannel warnings=getSystemService(NotificationManager.class).getNotificationChannel("warnings");return new JSONObject(prefs.getAll()).put("pool",Servers.state()).put("noTLS",current!=null&&"none".equals(current.outbound.getJSONObject("streamSettings").getString("security"))).put("wire",Wire.stopping?"stopping":Wire.status).put("wireRunning",Wire.running).put("profile",Wire.loaded()).put("kind",Wire.kind()).put("wireIP",Wire.location).put("usage",Guard.access(this)).put("busy",Guard.busy).put("warningDisabled",warnings!=null&&warnings.getImportance()==0).put("active",Monitor.active).put("vpn",Monitor.vpn(this)).put("allowed",getSystemService(NotificationManager.class).areNotificationsEnabled()).toString();}catch(Exception e){return "{}";}
 }
 @JavascriptInterface public void ping(String id){Servers.ping(this,id);}
 @JavascriptInterface public void useServer(String id){Servers.choose(this,id);}
 @JavascriptInterface public void refreshFeed(String id){if(Servers.current.feeds.containsKey(id))Servers.add(this,id,null,true);}
 @JavascriptInterface public void deleteServer(String id){runOnUiThread(()->{
  boolean fa=prefs.getBoolean("fa",false);
  new AlertDialog.Builder(this).setMessage(fa?"این مورد حذف شود؟ حذف اشتراک، سرورهای آن را نیز حذف می‌کند.":"Delete this entry? Deleting a subscription removes its servers.")
  .setNegativeButton(android.R.string.cancel,null).setPositiveButton(android.R.string.ok,(d,i)->Servers.remove(this,id)).show();
 });}
 @JavascriptInterface public void pasteProfile(){input(false);}
 @JavascriptInterface public void subscription(){input(true);}
 void input(boolean feed){runOnUiThread(()->{
  boolean fa=prefs.getBoolean("fa",false);
  android.widget.EditText field=new android.widget.EditText(this);
  field.setSaveEnabled(false);
  field.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS|(feed?0:android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE));
  field.setSingleLine(feed);field.setMaxLines(feed?1:6);
  field.setTransformationMethod(android.text.method.PasswordTransformationMethod.getInstance());
  field.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
  field.setHint(feed?"https://…":(fa?"هر لینک در یک خط":"One link per line"));
  AlertDialog dialog=new AlertDialog.Builder(this).setTitle(feed?(fa?"افزودن اشتراک HTTPS":"Add HTTPS subscription"):(fa?"افزودن کانفیگ‌ها":"Add profiles"))
    .setView(field).setNegativeButton(android.R.string.cancel,null)
    .setPositiveButton(android.R.string.ok,(d,i)->{
     String value=field.getText().toString().trim();field.setText("");
     Servers.add(this,value,null,feed||value.startsWith("https://"));
    }).create();
  dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
  dialog.show();
 });}
 @JavascriptInterface public void profile(){runOnUiThread(()->{
  try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),70);}
  catch(Exception e){toast("No file picker","انتخاب فایل در دسترس نیست");}
 });}
 void toast(String en,String fa){runOnUiThread(()->android.widget.Toast.makeText(this,prefs.getBoolean("fa",false)?fa:en,android.widget.Toast.LENGTH_LONG).show());}
 void prepareWire(){
  if(Wire.stopping)return;
  try{
   Intent consent=android.net.VpnService.prepare(this);
   if(consent!=null)startActivityForResult(consent,71);
   else startForegroundService(new Intent(this,Wire.class));
  }catch(Exception e){toast("Check Android VPN settings","تنظیمات VPN اندروید را بررسی کنید");}
 }
 public void onRequestPermissionsResult(int id,String[] perms,int[] result){
  super.onRequestPermissionsResult(id,perms,result);
  if(id==72)prepareWire();
 }
 protected void onActivityResult(int id,int result,Intent data){
  super.onActivityResult(id,result,data);
  if(id==71){
   if(result==RESULT_OK&&!Wire.stopping)startForegroundService(new Intent(this,Wire.class));
   else toast("VPN permission denied","مجوز VPN داده نشد");
  }
  if(id!=70||result!=RESULT_OK||data==null||data.getData()==null)return;
  Servers.add(this,"",data.getData(),false);
 }
 @JavascriptInterface public void disconnect(){runOnUiThread(()->{
  boolean fa=prefs.getBoolean("fa",false);
  new AlertDialog.Builder(this).setMessage(fa?"با قطع تونل، برنامه‌های منتخب ممکن است از اینترنت مستقیم استفاده کنند. ادامه می‌دهید؟":"Stopping the tunnel may restore direct internet for selected apps. Continue?")
   .setNegativeButton(android.R.string.cancel,null).setPositiveButton(android.R.string.ok,(d,i)->startService(new Intent(this,Wire.class).setAction(Wire.DISCONNECT))).show();
 });}
 @JavascriptInterface public String apps(){return Guard.apps(this);}
 @JavascriptInterface public void usage(){openSettings("android.settings.USAGE_ACCESS_SETTINGS");}
 @JavascriptInterface public void vpnSettings(){openSettings("android.settings.VPN_SETTINGS");}
 void openSettings(String action){runOnUiThread(()->{try{startActivity(new Intent(action));}catch(Exception e){startActivity(new Intent("android.settings.SETTINGS"));}});}
 @JavascriptInterface public void checkRoot(){Guard.test(prefs);}
 @JavascriptInterface public void unlock(){Guard.unlock(prefs);}
 @JavascriptInterface public void targets(String list,boolean kill,boolean integrated){
  if(Wire.running)return;

  prefs.edit().putBoolean("integrated",integrated).apply();
  prefs.edit().putString("targets",list).putBoolean("kill",kill&&!list.isEmpty()&&Guard.access(this)&&"ready".equals(prefs.getString("rootState",""))).apply();
 }
 @JavascriptInterface public void language(boolean fa){prefs.edit().putBoolean("fa",fa).apply();if(Monitor.active&&!prefs.getBoolean("integrated",false))start();}
 @JavascriptInterface public void configure(int seconds,boolean alerts,boolean map,boolean vpnAlert,String blocked){
  if(!blocked.isEmpty()&&!blocked.matches("[A-Z]{2}(,[A-Z]{2}){0,249}"))return;
  prefs.edit().putBoolean("vpnAlert",vpnAlert).putString("blocked",blocked).putInt("seconds",Math.max(15,seconds)).putBoolean("alerts",alerts).putBoolean("map",map).putBoolean("setup",true).apply();
  if(Monitor.active&&!prefs.getBoolean("integrated",false))start();
 }
 @JavascriptInterface public void start(){runOnUiThread(()->{
  if(prefs.getBoolean("integrated",false)){
   stopService(new Intent(this,Monitor.class));
   if(!Wire.loaded()||prefs.getString("targets","").isEmpty()){toast("Select apps and import a VPN profile","برنامه‌ها و کانفیگ را انتخاب کنید");return;}
   if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0)requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},72);
   else prepareWire();
   return;
  }
  if(Wire.running)return;
  if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0)requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},7);
  startForegroundService(new Intent(this,Monitor.class));
 });}
 @JavascriptInterface public void stop(){stopService(new Intent(this,Monitor.class));}
 @JavascriptInterface public void clear(){prefs.edit().remove("history").apply();}
 @JavascriptInterface public void copy(){runOnUiThread(()->getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("IP",prefs.getString("ip",""))));}
 @JavascriptInterface public void permissions(){runOnUiThread(()->startActivity(new Intent("android.settings.APP_NOTIFICATION_SETTINGS").putExtra("android.provider.extra.APP_PACKAGE",getPackageName())));}
 public void onDestroy(){w.destroy();super.onDestroy();}
}
