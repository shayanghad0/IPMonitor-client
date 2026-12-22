package dev.mint.ipmonitor.release;
import com.wireguard.config.*;
import java.io.*;
final class Profile {
 static Config parse(byte[] bytes)throws Exception{
  Config c=Config.parse(new ByteArrayInputStream(bytes));
  if(c.getPeers().size()!=1||c.getInterface().getAddresses().isEmpty()||c.getInterface().getDnsServers().isEmpty()||
    !c.getInterface().getIncludedApplications().isEmpty()||!c.getInterface().getExcludedApplications().isEmpty())throw new IOException();
  Peer peer=c.getPeers().get(0);
  String host=peer.getEndpoint().get().getHost();
  if(!host.matches("[0-9.]+")&&!host.contains(":"))throw new IOException();
  if(!peer.getEndpoint().get().getResolved().isPresent())throw new IOException();
  for(InetNetwork r:peer.getAllowedIps())if(r.getMask()==0&&r.getAddress() instanceof java.net.Inet4Address)return c;
  throw new IOException();
 }
}
