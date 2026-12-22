package dev.mint.ipmonitor.release;
class RuleTest {
 public static void main(String[] args){
  Rules r=new Rules();
  assert !r.lostVpn(false,true);
  assert !r.lostVpn(true,true);
  assert r.lostVpn(false,true);
  assert !r.lostVpn(false,true);
  r.lostVpn(true,true);
  assert !r.lostVpn(false,false);
  assert r.warnCountry("IR,DE","DE","1");
  assert !r.warnCountry("IR,DE","DE","1");
  assert r.warnCountry("IR,DE","DE","2");
  assert r.warnCountry("IR,DE","IR","2");
  assert !r.warnCountry("IR,DE","US","2");
  assert r.warnCountry("IR,DE","IR","2");
  assert !r.warnCountry("","IR","2");
  System.out.println("PASS");
 }
}
