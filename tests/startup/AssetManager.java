package android.content.res;
import java.io.*;
import java.util.zip.*;
public class AssetManager implements Closeable {
 private final ZipFile apk;
 public AssetManager(String path) throws IOException { apk = new ZipFile(path); }
 public InputStream open(String name) throws IOException {
  ZipEntry entry = apk.getEntry("assets/"+name);
  if(entry==null) throw new FileNotFoundException(name);
  return apk.getInputStream(entry);
 }
 public void close() throws IOException { apk.close(); }
}
