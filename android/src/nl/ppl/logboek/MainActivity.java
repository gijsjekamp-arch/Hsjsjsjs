package nl.ppl.logboek;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;

public class MainActivity extends Activity {
  private static final int PICK = 41;
  private static final String PHOTO_HOST = "appassets.androidplatform.net";
  private WebView web;
  private ValueCallback<Uri[]> pending;
  private File camFile;

  private File photoDir() {
    File d = new File(getFilesDir(), "photos");
    if (!d.exists()) d.mkdirs();
    return d;
  }

  private static boolean validId(String id) {
    return id != null && id.matches("^p[a-z0-9]{4,24}$");
  }

  /** Called from the page: progress photos are stored privately inside the app. */
  private class Bridge {
    @JavascriptInterface
    public boolean savePhoto(String id, String b64) {
      if (!validId(id) || b64 == null) return false;
      File tmp = new File(photoDir(), id + ".tmp");
      try (FileOutputStream out = new FileOutputStream(tmp)) {
        out.write(Base64.decode(b64, Base64.DEFAULT));
      } catch (Exception e) {
        tmp.delete();
        return false;
      }
      return tmp.renameTo(new File(photoDir(), id + ".jpg"));
    }

    @JavascriptInterface
    public void deletePhoto(String id) {
      if (validId(id)) new File(photoDir(), id + ".jpg").delete();
    }
  }

  @Override
  protected void onCreate(Bundle saved) {
    super.onCreate(saved);
    int bg = Color.parseColor("#0b0c0f");
    getWindow().setStatusBarColor(bg);
    getWindow().setNavigationBarColor(bg);
    web = new WebView(this);
    web.setBackgroundColor(bg);
    WebSettings s = web.getSettings();
    s.setJavaScriptEnabled(true);
    s.setDomStorageEnabled(true);
    s.setDatabaseEnabled(true);
    s.setAllowFileAccess(true);
    s.setTextZoom(100);
    web.addJavascriptInterface(new Bridge(), "PPLNative");
    web.setWebViewClient(new WebViewClient() {
      @Override
      public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
        if ("file".equals(r.getUrl().getScheme())) return false;
        try { startActivity(new Intent(Intent.ACTION_VIEW, r.getUrl())); } catch (Exception e) { }
        return true;
      }

      @Override
      public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
        Uri u = r.getUrl();
        if (!PHOTO_HOST.equals(u.getHost()) || u.getPath() == null || !u.getPath().startsWith("/photos/")) return null;
        String name = u.getLastPathSegment();
        if (name != null && name.endsWith(".jpg") && validId(name.substring(0, name.length() - 4))) {
          File f = new File(photoDir(), name);
          try {
            if (f.isFile()) return new WebResourceResponse("image/jpeg", null, new FileInputStream(f));
          } catch (Exception e) { }
        }
        return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found", null, new ByteArrayInputStream(new byte[0]));
      }
    });
    web.setWebChromeClient(new WebChromeClient() {
      @Override
      public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams params) {
        if (pending != null) pending.onReceiveValue(null);
        pending = cb;
        return openChooser();
      }
    });
    setContentView(web);
    if (saved != null) web.restoreState(saved);
    else web.loadUrl("file:///android_asset/index.html");
  }

  /** Lets the user pick a photo from the gallery or take a new one with the camera. */
  private boolean openChooser() {
    Intent pick = new Intent(Intent.ACTION_GET_CONTENT);
    pick.addCategory(Intent.CATEGORY_OPENABLE);
    pick.setType("image/*");
    Intent chooser = Intent.createChooser(pick, "Progressiefoto");
    camFile = null;
    try {
      File dir = new File(getCacheDir(), "cam");
      File[] old = dir.listFiles();
      if (old != null) for (File f : old) f.delete();
      dir.mkdirs();
      camFile = new File(dir, "cam" + System.currentTimeMillis() + ".jpg");
      Intent cam = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
      Uri out = Uri.parse("content://" + PhotoProvider.AUTHORITY + "/" + camFile.getName());
      cam.putExtra(MediaStore.EXTRA_OUTPUT, out);
      cam.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
      if (cam.resolveActivity(getPackageManager()) != null) chooser.putExtra(Intent.EXTRA_INITIAL_INTENTS, new Intent[]{cam});
      else camFile = null;
    } catch (Exception e) {
      camFile = null;
    }
    try {
      startActivityForResult(chooser, PICK);
      return true;
    } catch (Exception e) {
      pending = null;
      return false;
    }
  }

  @Override
  protected void onActivityResult(int req, int res, Intent data) {
    if (req != PICK) { super.onActivityResult(req, res, data); return; }
    Uri result = null;
    if (res == RESULT_OK) {
      if (data != null && data.getData() != null) result = data.getData();
      else if (camFile != null && camFile.isFile() && camFile.length() > 0)
        result = Uri.parse("content://" + PhotoProvider.AUTHORITY + "/" + camFile.getName());
    }
    if (pending != null) pending.onReceiveValue(result == null ? null : new Uri[]{result});
    pending = null;
  }

  @Override
  protected void onSaveInstanceState(Bundle out) {
    super.onSaveInstanceState(out);
    web.saveState(out);
  }
}
