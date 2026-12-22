package android.webkit;
public abstract class WebViewClient {
 public abstract boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest request);
 public abstract WebResourceResponse shouldInterceptRequest(WebView view,WebResourceRequest request);
}
