package dev.mint.ipmonitor.release;
import java.util.Base64;
import org.json.*;
public class CatalogTest {
 public static void main(String[] args)throws Exception{
  String a="vless://f4937c11-2182-400d-9dab-7dea6b927a81@127.0.0.1:28443?security=tls&sni=localhost&type=tcp#Paris";
  String b="trojan://demo%2Bone@127.0.0.1:28445?security=tls&sni=localhost#Berlin";
  String c="vmess://"+Base64.getEncoder().encodeToString(ProxyProfile.obj("v","2","add","127.0.0.1","port","28444","id","f4937c11-2182-400d-9dab-7dea6b927a81","aid",0,"net","ws","path","/check","tls","tls","sni","localhost","ps","Tokyo").toString().getBytes());
  String plain=a+"\r\n"+b+"\n"+a+"\n"+c+"\nunsupported://test";
  String encoded=Base64.getEncoder().encodeToString(plain.getBytes());
  Catalog.Batch batch=new Catalog.Batch("feed",encoded);
  assert batch.bad==1&&batch.duplicate==1&&batch.parsed.size()==3;
  Catalog lib=new Catalog();String url="https://example.org/secret-token";
  assert lib.merge("feed",url,batch)==3;
  String first=lib.selected;
  assert lib.merge("feed",url,new Catalog.Batch("feed",plain))==0;
  assert lib.selected.equals(first);
  Catalog saved=Catalog.restore(lib.data());
  assert saved.view().toString().contains("Tokyo");
  assert !saved.view().toString().contains("secret-token");
  assert !saved.view().toString().contains("demo");
  assert saved.view().toString().contains("Paris");
  try{saved.remove("feed",true);throw new AssertionError();}catch(java.io.IOException expected){}
  assert saved.merge("feed",url,new Catalog.Batch("feed",b))==0;
  assert saved.items.size()==2&&saved.items.get(first).source.isEmpty();
  saved.remove("feed",true);assert saved.items.size()==1;
  try{saved.merge("feed",url,new Catalog.Batch("feed","broken body"));throw new AssertionError();}catch(Exception ok){}
  assert saved.items.size()==1;
  try{Catalog.endpoint("http://example.org/secret");throw new AssertionError();}catch(Exception ok){}
  assert new Catalog.Batch("",new JSONArray().put(a).put(b).toString()).parsed.size()==2;
  if(args.length>0){
   String response=Catalog.download(args[0]);
   assert new Catalog.Batch("https",response).parsed.size()==2;
  }
  System.out.println("PASS catalog, Base64, duplicate, refresh, persistence, invalid input and redaction");
 }
}
