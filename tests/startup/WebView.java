package android.webkit;
public class WebView {
 public WebViewClient client;
 public String initialUrl;
 public void setWebViewClient(WebViewClient client) { this.client=client; }
 public void loadUrl(String url) { assert client!=null; initialUrl=url; }
}
