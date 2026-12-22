package dev.mint.ipmonitor.release;
import android.content.res.AssetManager;
import android.net.Uri;
import android.webkit.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.regex.*;
import java.util.zip.ZipFile;

/** Invoke the production WebView client against the actual release APK. */
public class StartupTest {
 private static final WebView view=new WebView();
 static WebResourceRequest request(String url,boolean main,String method) {
  return new WebResourceRequest() {
   public Uri getUrl(){return new Uri(url);}
   public String getMethod(){return method;}
   public boolean isForMainFrame(){return main;}
  };
 }
 static byte[] fetch(String url,boolean main,String type)throws IOException {
  WebResourceRequest r=request(url,main,"GET");
  if(main) assert !view.client.shouldOverrideUrlLoading(view,r);
  WebResourceResponse reply=view.client.shouldInterceptRequest(view,r);
  assert reply!=null && reply.status==200 && type.equals(reply.type):url;
  if(type.startsWith("font/")||"image/webp".equals(type)) assert reply.encoding==null;
  else assert "UTF-8".equals(reply.encoding);
  try(InputStream in=reply.data){
   byte[] bytes=in.readAllBytes();
   assert bytes.length>0:url;
   return bytes;
  }
 }
 static void blocked(String url,boolean main,String method)throws IOException {
  WebResourceRequest r=request(url,main,method);
  if(main)assert view.client.shouldOverrideUrlLoading(view,r);
  WebResourceResponse reply=view.client.shouldInterceptRequest(view,r);
  assert reply!=null && reply.status==404 && reply.data!=null:url;
  reply.data.close();
 }
 public static void main(String[] args)throws Exception {
  try(AssetManager assets=new AssetManager(args[0]); ZipFile zip=new ZipFile(args[0])){
   UiClient.load(view,assets);
   String base="https://appassets.androidplatform.net/assets/";
   assert view.initialUrl.equals(base+"index.html");
   String html=new String(fetch(view.initialUrl,true,"text/html"),StandardCharsets.UTF_8);
   assert html.contains("id=\"screen\"") && html.contains("app.js");
   Matcher links=Pattern.compile("<(?:script src|link rel=\"stylesheet\" href)=\"([^\"]+)\"").matcher(html);
   int scripts=0,fonts=0;
   while(links.find()){
    String path=links.group(1);
    if(path.endsWith(".css")){
     String css=new String(fetch(base+path,false,"text/css"),StandardCharsets.UTF_8);
     Matcher f=Pattern.compile("url\\(([^)]+[.]woff2)\\)").matcher(css);
     while(f.find()){fetch(base+f.group(1),false,"font/woff2");fonts++;}
    }else {fetch(base+path,false,"application/javascript");scripts++;}
   }
   assert scripts==5 && fonts==2;
   for(String dir:new String[]{"ltr","rtl"}){
    byte[] image=fetch(base+"globe-"+dir+".webp",false,"image/webp");
    assert new String(image,8,4,StandardCharsets.US_ASCII).equals("WEBP");
   }
   int flags=0;
   for(String file:zip.stream().map(e->e.getName()).filter(n->n.startsWith("assets/flags/")&&n.endsWith(".svg")).toArray(String[]::new)){
    fetch(base+file.substring(7),false,"image/svg+xml");flags++;
   }
   assert flags>200;
   for(String url:new String[]{"data:text/html;charset=utf-8;base64,","file:///android_asset/index.html",
      "https://example.org/assets/app.js",base+"../app.js",base+"%2E%2E/app.js",base+"missing.js",base+"index.html?external=true"}){
    blocked(url,true,"GET");blocked(url,false,"GET");
   }
   blocked(base+"app.js",true,"GET");
   blocked(base+"app.js",false,"POST");
   System.out.println("PASS: APK main document, "+scripts+" scripts, CSS, two startup globes, "+fonts+" fonts, "+flags+" flags and blocked requests");
  }
 }
}
