package dev.mint.ipmonitor.release;

import android.content.res.AssetManager;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.Map;

/** Serves the complete WebView, including the main frame, from APK assets. */
final class UiClient extends WebViewClient {
    static final String ROOT = "https://appassets.androidplatform.net/assets/";
    static final String START = ROOT + "index.html";
    private static final Map<String,String> HEADERS =
            Collections.singletonMap("Cache-Control", "no-store");
    private final AssetManager assets;

    private UiClient(AssetManager assets) {
        this.assets = assets;
    }

    static void load(WebView view, AssetManager assets) {
        view.setWebViewClient(new UiClient(assets));
        // loadDataWithBaseURL may trigger an intercept of a synthetic data:
        // navigation. Give the document the same origin as its dependencies.
        view.loadUrl(START);
    }

    @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
        return !request.isForMainFrame() || !START.equals(request.getUrl().toString());
    }

    private static String mime(String path) {
        switch (path) {
            case "index.html": return "text/html";
            case "app.css": return "text/css";
            case "globe-ltr.webp": case "globe-rtl.webp": return "image/webp";
            case "app.js": case "icons.js": case "regions.js":
            case "earth.js": case "globe.js": return "application/javascript";
            case "dm-sans-latin-wght-normal.woff2":
            case "vazirmatn-arabic-wght-normal.woff2": return "font/woff2";
            default: return path.matches("flags/[a-z]{2}[.]svg") ? "image/svg+xml" : null;
        }
    }

    @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
        String url = request.getUrl().toString();
        // Never fall through to network or expose files outside the UI bundle.
        if ("GET".equals(request.getMethod()) && url.startsWith(ROOT)
                && (!request.isForMainFrame() || START.equals(url))) {
            String name = url.substring(ROOT.length());
            String type = mime(name);
            if (type != null) {
                try {
                    InputStream in = assets.open(name);
                    String encoding = (type.startsWith("font/") || "image/webp".equals(type)) ? null : "UTF-8";
                    return new WebResourceResponse(type, encoding, 200, "OK", HEADERS, in);
                } catch (IOException ignored) {
                    // Return a real, non-null error body rather than an invalid stream.
                }
            }
        }
        return new WebResourceResponse("text/plain", "UTF-8", 404, "Not Found",
                HEADERS, new ByteArrayInputStream(new byte[0]));
    }
}
