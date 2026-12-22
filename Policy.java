package dev.mint.ipmonitor.release;
final class Policy {
 static boolean selected(String list,String pkg){
  return !pkg.isEmpty()&&(","+list+",").contains(","+pkg+",");
 }
 static String reason(boolean connected,String list,String code){
  if(!connected)return "vpn";
  return code.matches("[A-Z]{2}")&&selected(list,code)?"country":"";
 }
 static String firewall(int uid, boolean block){
  if(uid<10000||uid>19999)throw new IllegalArgumentException();
  String rule=" OUTPUT -m owner --uid-owner "+uid+" -m comment --comment IPMonitorGuard -j DROP";
  String cmd="set -e; [ \"$(id -u)\" = 0 ]; for bin in iptables ip6tables; do "+
   "$bin -w 2 -S OUTPUT >/dev/null; ";
  if(block)cmd+="$bin -w 2 -C"+rule+" 2>/dev/null || $bin -w 2 -I"+rule+"; $bin -w 2 -C"+rule+"; ";
  else cmd+="if $bin -w 2 -C"+rule+" 2>/dev/null; then $bin -w 2 -D"+rule+"; fi; "+
   "listing=$($bin -w 2 -S OUTPUT); if echo \"$listing\" | grep -F -- '--uid-owner "+uid+" ' | grep -q IPMonitorGuard; then exit 1; fi; ";
  return cmd+"done; exit 0";
 }
}
