package android.webkit;
import java.util.Map;
import java.io.InputStream;
public class WebResourceResponse {
 public final int status;
 public final String type,encoding;
 public final InputStream data;
 public WebResourceResponse(String mime,String charset,int code,String label,Map<String,String> headers,InputStream stream) {
  status=code; type=mime; encoding=charset; data=stream;
 }
}
