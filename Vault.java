package dev.mint.ipmonitor.release;
import android.content.Context;
import android.security.keystore.*;
import android.util.AtomicFile;
import java.io.*;
import java.security.KeyStore;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

final class Vault {
 private static final String NAME="IPMonitor.Servers.v1";
 private final AtomicFile file;
 Vault(Context c){file=new AtomicFile(new File(c.getNoBackupFilesDir(),"servers.bin"));}
 private SecretKey key()throws Exception{
  KeyStore store=KeyStore.getInstance("AndroidKeyStore");store.load(null);
  if(store.containsAlias(NAME))return (SecretKey)store.getKey(NAME,null);
  KeyGenerator gen=KeyGenerator.getInstance("AES","AndroidKeyStore");
  gen.init(new KeyGenParameterSpec.Builder(NAME,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
    .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build());
  return gen.generateKey();
 }
 Catalog read()throws Exception{
  if(!file.getBaseFile().exists()&&!new File(file.getBaseFile()+".bak").exists())return new Catalog();
  byte[] sealed=file.readFully();
  Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
  cipher.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Arrays.copyOf(sealed,12)));
  return Catalog.restore(new String(cipher.doFinal(sealed,12,sealed.length-12),StandardCharsets.UTF_8));
 }
 void save(Catalog c)throws Exception{
  Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key());
  byte[] plain=c.data().getBytes(StandardCharsets.UTF_8);
  if(plain.length>8388608||cipher.getIV().length!=12)throw new IOException();
  byte[] sealed=cipher.doFinal(plain);
  FileOutputStream out=file.startWrite();
  try{out.write(cipher.getIV());out.write(sealed);file.finishWrite(out);}catch(Exception err){file.failWrite(out);throw err;}
 }
}
