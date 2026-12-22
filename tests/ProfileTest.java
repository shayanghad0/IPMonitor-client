package dev.mint.ipmonitor.release;
import java.util.Base64;
public class ProfileTest {
 public static void main(String[] args)throws Exception{
  String k=Base64.getEncoder().encodeToString(new byte[32]);
  String c="[Interface]\nPrivateKey = "+k+"\nAddress = 10.1.1.4/32\nDNS = 10.1.1.1\n[Peer]\nPublicKey = "+k+"\nEndpoint = 192.0.2.10:51820\nAllowedIPs = 0.0.0.0/0\n";
  assert Profile.parse(c.getBytes()).toWgUserspaceString().contains("192.0.2.10:51820");
  for(String invalid:new String[]{c.replace("0.0.0.0/0","10.0.0.0/8"),c.replace("192.0.2.10","example.org"),c.replace("DNS = 10.1.1.1",""),"",c+"[Peer]\nPublicKey = "+k}){
   try{Profile.parse(invalid.getBytes());throw new AssertionError();}catch(Exception expected){}
  }
  System.out.println("profile validation passed");
 }
}
