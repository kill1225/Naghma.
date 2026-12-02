package com.naghma.offline;

import android.Manifest;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private static final int REQ_MEDIA_PERMS = 1001;
    private WebView webView;
    private boolean pageLoaded = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        webView = findViewById(R.id.naghmaWebView);
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setMediaPlaybackRequiresUserGesture(false);

        webView.addJavascriptInterface(new NativeBridge(), "NaghmaNative");

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                pageLoaded = true;
                ensurePermissionsAndScan(false);
            }
        });

        // Load bundled offline index.html directly from local assets (no external site)
        webView.loadUrl("file:///android_asset/index.html");
    }

    private String[] requiredPermissions() {
        List<String> perms = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.READ_MEDIA_AUDIO);
            perms.add(Manifest.permission.READ_MEDIA_VIDEO);
        } else {
            perms.add(Manifest.permission.READ_EXTERNAL_STORAGE);
        }
        return perms.toArray(new String[0]);
    }

    private boolean hasAllPermissions() {
        for (String p : requiredPermissions()) {
            if (ContextCompat.checkSelfPermission(this, p) != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
        }
        return true;
    }

    private void ensurePermissionsAndScan(boolean promptIfMissing) {
        if (hasAllPermissions()) {
            pushMusicListToWebView();
        } else if (promptIfMissing) {
            ActivityCompat.requestPermissions(this, requiredPermissions(), REQ_MEDIA_PERMS);
        } else {
            ActivityCompat.requestPermissions(this, requiredPermissions(), REQ_MEDIA_PERMS);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_MEDIA_PERMS) {
            if (hasAllPermissions()) {
                pushMusicListToWebView();
            }
        }
    }

    private void pushMusicListToWebView() {
        if (!pageLoaded || webView == null) return;
        new Thread(() -> {
            JSONArray arr = queryLocalMusicFiles();
            String jsonStr = arr.toString();
            runOnUiThread(() -> {
                String escaped = JSONObject.quote(jsonStr);
                webView.evaluateJavascript("window.onNativeMediaScanned(" + escaped + ");", null);
            });
        }).start();
    }

    private JSONArray queryLocalMusicFiles() {
        JSONArray results = new JSONArray();
        ContentResolver resolver = getContentResolver();
        Uri collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;

        String[] projection = {
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.DISPLAY_NAME,
                MediaStore.Audio.Media.DATA,
                MediaStore.Audio.Media.DATE_MODIFIED
        };

        String selection = MediaStore.Audio.Media.IS_MUSIC + " != 0 OR " + MediaStore.Audio.Media.DISPLAY_NAME + " IS NOT NULL";
        String sortOrder = MediaStore.Audio.Media.DATE_MODIFIED + " DESC";

        try (Cursor cursor = resolver.query(collection, projection, selection, null, sortOrder)) {
            if (cursor != null) {
                int idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID);
                int nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME);
                int dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA);
                int dateCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_MODIFIED);

                while (cursor.moveToNext()) {
                    long id = cursor.getLong(idCol);
                    String name = cursor.getString(nameCol);
                    if (name == null || name.trim().isEmpty()) continue;

                    Uri contentUri = ContentUris.withAppendedId(collection, id);
                    String folderLabel = "ذاكرة الجهاز";
                    if (dataCol >= 0) {
                        String path = cursor.getString(dataCol);
                        if (path != null && !path.isEmpty()) {
                            File f = new File(path);
                            File parent = f.getParentFile();
                            if (parent != null && parent.getName() != null && !parent.getName().isEmpty()) {
                                folderLabel = parent.getName();
                            }
                        }
                    }

                    long modified = dateCol >= 0 ? cursor.getLong(dateCol) : 0L;

                    JSONObject obj = new JSONObject();
                    obj.put("name", name);
                    obj.put("uri", contentUri.toString());
                    obj.put("kind", "audio");
                    obj.put("folder", folderLabel);
                    obj.put("dateModified", modified);
                    results.put(obj);
                }
            }
        } catch (Exception ignored) {
        }
        return results;
    }

    private class NativeBridge {
        @JavascriptInterface
        public void scanDeviceMusic(boolean promptIfMissing) {
            runOnUiThread(() -> ensurePermissionsAndScan(promptIfMissing));
        }
    }
}
