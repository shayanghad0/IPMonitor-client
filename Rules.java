package dev.mint.ipmonitor.release;

final class Rules {
 private boolean connected;
 private String lastRisk="";
 boolean lostVpn(boolean current,boolean enabled){
  boolean lost=connected&&!current&&enabled;
  connected=current;
  return lost;
 }
 boolean warnCountry(String list,String code,String ip){
  if(!code.matches("[A-Z]{2}"))return false;
  String key=(","+list+",").contains(","+code+",")?code+":"+ip:"";
  boolean warn=!key.isEmpty()&&!key.equals(lastRisk);
  lastRisk=key;
  return warn;
 }
}
