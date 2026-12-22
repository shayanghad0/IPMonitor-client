package dev.mint.ipmonitor.release;
import java.net.*;
import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import org.json.*;
import com.wireguard.config.Config;

final class Catalog {
 static final int LIMIT=500, BYTES=2097152;
 static final class Entry {
  final String id,raw,source,name,kind;
  final ProxyProfile proxy;
  final Config wg;
  volatile long latency=-1;
  volatile String verifiedCountry="";
  Entry(String id,String source,String raw)throws Exception{
   this.raw=raw;this.id=id;this.source=source;
   if(raw.length()>65536)throw new IOException();
   if(raw.startsWith("[Interface]")||raw.startsWith("#")&&raw.contains("[Interface]")){
    wg=Profile.parse(raw.getBytes(StandardCharsets.UTF_8));proxy=null;kind="WireGuard";
    name=wg.getPeers().get(0).getEndpoint().get().getHost();
   }else{
    wg=null;proxy=ProxyProfile.parse(raw);kind=proxy.protocol.toUpperCase(Locale.ROOT);
    String label="";
    try{
     if(raw.startsWith("{"))label=new JSONObject(raw).optString("remarks","");
     else if(raw.contains("#"))label=ProxyProfile.decode(raw.substring(raw.indexOf('#')+1));
     else if(raw.startsWith("vmess://"))label=new JSONObject(unbase(raw.substring(8))).optString("ps","");
    }catch(Exception ignored){}
    if(label.trim().isEmpty()){
     JSONObject settings=proxy.outbound.getJSONObject("settings");
     label=settings.getJSONArray(proxy.protocol.equals("trojan")?"servers":"vnext").getJSONObject(0).getString("address");
    }
    label=label.replaceAll("[\\p{Cntrl}\\u202A-\\u202E\\u2066-\\u2069]","").trim();
    name=label.substring(0,Math.min(label.length(),80));
   }
  }
  void activate(){Wire.proxy=proxy;Wire.config=wg;}
 }
 final LinkedHashMap<String,Entry> items=new LinkedHashMap<>();
 final LinkedHashMap<String,String> feeds=new LinkedHashMap<>();
 String selected="";
 static String id(){return UUID.randomUUID().toString();}
 static String unbase(String value){
  return new String(Base64.getDecoder().decode(value.replaceAll("\\s","").replace('-','+').replace('_','/')),StandardCharsets.UTF_8);
 }
 static String read(InputStream in)throws Exception{
  ByteArrayOutputStream buf=new ByteArrayOutputStream();byte[] b=new byte[8192];int count;
  while((count=in.read(b))!=-1){if(buf.size()+count>BYTES)throw new IOException();buf.write(b,0,count);}
  return buf.toString("UTF-8").replace("\uFEFF","").trim();
 }
 static URL endpoint(String url)throws Exception{
  URI u=new URI(url);
  if(!"https".equalsIgnoreCase(u.getScheme())||u.getHost()==null||u.getRawUserInfo()!=null||url.length()>8192)throw new IOException();
  return u.toURL();
 }
 static String download(String url)throws Exception{
  URL target=endpoint(url);
  for(int tries=0;tries<4;tries++){
   HttpURLConnection c=(HttpURLConnection)target.openConnection();
   c.setConnectTimeout(9000);c.setReadTimeout(12000);c.setInstanceFollowRedirects(false);c.setUseCaches(false);
   c.setRequestProperty("User-Agent","IPMonitor/1.7.1 (Android; V2Ray)");
   c.setRequestProperty("Accept","text/plain, application/json, */*");
   try{
    int status=c.getResponseCode();
    if(status>=300&&status<400){
     URL next=endpoint(new URL(target,c.getHeaderField("Location")).toString());
     if(!target.getHost().equalsIgnoreCase(next.getHost()))throw new IOException();
     target=next;continue;
    }
    if(status!=200)throw new IOException();
    try(InputStream in=c.getInputStream()){return read(in);}
   }finally{c.disconnect();}
  }
  throw new IOException();
 }
 static List<String> split(String text)throws Exception{
  String body=text.trim();
  if(body.length()>BYTES||body.isEmpty())throw new IOException();
  if(!body.contains("://")&&!body.startsWith("[")&&!body.startsWith("{")&&!body.contains("[Interface]"))body=unbase(body).trim();
  if(body.startsWith("{")){
   JSONArray outs=new JSONObject(body).optJSONArray("outbounds");
   if(outs!=null&&outs.length()>1){
    if(outs.length()>2000)throw new IOException();
    List<String> separate=new ArrayList<>();
    for(int i=0;i<outs.length();i++){
     JSONObject out=outs.getJSONObject(i);
     if(out.optString("protocol","").matches("vless|vmess|trojan"))separate.add(out.toString());
    }
    if(separate.size()>1)return separate;
   }
   return Collections.singletonList(body);
  }
  if(body.startsWith("[Interface]")||body.startsWith("#")&&body.contains("[Interface]"))return Collections.singletonList(body);
  List<String> result=new ArrayList<>();
  if(body.startsWith("[")){
   JSONArray a=new JSONArray(body);if(a.length()>2000)throw new IOException();
   for(int i=0;i<a.length();i++)result.add(a.get(i).toString());
  }else{
   for(String line:body.split("[\\r\\n]+",2002))if(!line.trim().isEmpty())result.add(line.trim());
  }
  if(result.size()>2000)throw new IOException();
  return result;
 }
 static final class Batch{
  int bad,duplicate;
  final Map<String,Entry> parsed=new LinkedHashMap<>();
  Batch(String source,String text)throws Exception{
   for(String raw:split(text)){
    if(parsed.containsKey(raw)){duplicate++;continue;}
    if(parsed.size()>=LIMIT)throw new IOException();
    try{parsed.put(raw,new Entry(id(),source,raw));}catch(Exception|LinkageError err){bad++;}
   }
   if(parsed.isEmpty())throw new IOException();
  }
 }
 Catalog copy(){
  Catalog c=new Catalog();c.items.putAll(items);c.feeds.putAll(feeds);c.selected=selected;return c;
 }
 int merge(String src,String link,Batch b)throws Exception{
  boolean feed=!src.isEmpty();
  Map<String,Entry> old=new HashMap<>();
  for(Entry e:items.values())if(e.source.equals(src))old.put(e.raw,e);
  if(feed){
   if(feeds.size()>=32&&!feeds.containsKey(src))throw new IOException();
   feeds.put(src,link);
   for(Entry e:old.values())if(!b.parsed.containsKey(e.raw)){
    if(e.id.equals(selected))items.put(e.id,new Entry(e.id,"",e.raw));
    else items.remove(e.id);
   }
  }
  int added=0;
  for(Entry e:b.parsed.values()){
   if(old.containsKey(e.raw))continue;
   items.put(e.id,e);added++;
   if(selected.isEmpty())selected=e.id;
  }
  if(items.size()>LIMIT)throw new IOException();
  return added;
 }
 void remove(String key,boolean active)throws Exception{
  if(feeds.containsKey(key)){
   if(active&&items.containsKey(selected)&&items.get(selected).source.equals(key))throw new IOException();
   feeds.remove(key);
   items.values().removeIf(e->e.source.equals(key));
  }else{
   if(active&&selected.equals(key))throw new IOException();
   items.remove(key);
  }
  if(!items.containsKey(selected))selected=items.isEmpty()?"":items.keySet().iterator().next();
 }
 String data()throws Exception{
  JSONArray arr=new JSONArray();
  for(Entry e:items.values())arr.put(ProxyProfile.obj("id",e.id,"source",e.source,"raw",e.raw));
  return ProxyProfile.obj("servers",arr,"selected",selected,"feeds",new JSONObject(feeds)).toString();
 }
 static Catalog restore(String text)throws Exception{
  Catalog c=new Catalog();JSONObject doc=new JSONObject(text),urls=doc.getJSONObject("feeds");
  for(Iterator<String> it=urls.keys();it.hasNext();){String k=it.next();c.feeds.put(k,urls.getString(k));}
  JSONArray arr=doc.getJSONArray("servers");
  for(int i=0;i<arr.length();i++){
   JSONObject x=arr.getJSONObject(i);
   Entry e=new Entry(x.getString("id"),x.getString("source"),x.getString("raw"));c.items.put(e.id,e);
  }
  c.selected=doc.optString("selected","");return c;
 }
 JSONObject view()throws Exception{
  JSONArray nodes=new JSONArray(),sources=new JSONArray();
  for(Entry e:items.values())nodes.put(ProxyProfile.obj("id",e.id,"name",e.name,"kind",e.kind,"feed",e.source,"ms",e.latency,"code",e.verifiedCountry));
  for(Map.Entry<String,String> f:feeds.entrySet())sources.put(ProxyProfile.obj("id",f.getKey(),"host",endpoint(f.getValue()).getHost()));
  return ProxyProfile.obj("nodes",nodes,"sources",sources,"selected",selected);
 }
}
