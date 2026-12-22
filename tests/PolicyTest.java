package dev.mint.ipmonitor.release;
public class PolicyTest {
 public static void main(String[] args) {
  assert Policy.selected("one,two","two");
  assert !Policy.selected("one,two","on");
  assert !Policy.selected("one,two","");
  assert Policy.reason(false,"DE","US").equals("vpn");
  assert Policy.reason(true,"DE,FR","FR").equals("country");
  assert Policy.reason(true,"DE,FR","IT").isEmpty();
  assert Policy.reason(true,"DE,FR","").isEmpty();
  for(int id:new int[]{0,9999,20000,-1}){
   try{Policy.firewall(id,true);throw new AssertionError();}catch(IllegalArgumentException expected){}
  }
  System.out.println(Policy.firewall(10123,true));
  System.out.println(Policy.firewall(10123,false));
 }
}
