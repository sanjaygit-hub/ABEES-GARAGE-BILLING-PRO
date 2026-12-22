package com.abeesgarage.billingpro;

import android.app.Activity;
import android.os.Bundle;
import android.os.Build;
import android.os.Environment;
import android.Manifest;
import android.content.Intent;
import android.content.ContentValues;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.provider.MediaStore;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.webkit.WebView;
import android.webkit.WebSettings;
import android.webkit.WebChromeClient;
import android.webkit.WebViewClient;
import android.webkit.ValueCallback;
import android.webkit.JavascriptInterface;
import android.widget.Toast;
import java.io.OutputStream;
import java.io.File;
import java.io.FileOutputStream;
import android.util.Base64;

public class MainActivity extends Activity {

    WebView webView;
    ValueCallback<Uri[]> fileCallback;
    static final int FILE_REQUEST = 100;
    String pendingBase64;
    String pendingFilename;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        webView = new WebView(this);
        setContentView(webView);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);

        webView.addJavascriptInterface(new Object() {

            @JavascriptInterface
            public void shareText(String message) {
                runOnUiThread(() -> {
                    Intent intent = new Intent(Intent.ACTION_SEND);
                    intent.setType("text/plain");
                    intent.putExtra(Intent.EXTRA_TEXT, message);
                    startActivity(Intent.createChooser(
                        intent, "Share ABEES GARAGE Bill"
                    ));
                });
            }

            @JavascriptInterface
            public void shareJpg(String base64, String filename) {
                runOnUiThread(() -> {
                    pendingBase64 = base64;
                    pendingFilename = filename;

                    if (Build.VERSION.SDK_INT < 29 &&
                        checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                        != PackageManager.PERMISSION_GRANTED) {

                        requestPermissions(
                            new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE},
                            200
                        );
                    } else {
                        saveAndShareJpg();
                    }
                });
            }

        }, "Android");

        webView.setWebViewClient(new WebViewClient());

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(
                WebView view,
                ValueCallback<Uri[]> callback,
                FileChooserParams params) {

                fileCallback = callback;
                Intent intent = params.createIntent();
                startActivityForResult(intent, FILE_REQUEST);
                return true;
            }
        });

        webView.loadUrl("file:///android_asset/index.html");
    }

    private void saveAndShareJpg() {
        try {
            byte[] bytes = Base64.decode(pendingBase64, Base64.DEFAULT);
            Uri imageUri;

            if (Build.VERSION.SDK_INT >= 29) {

                ContentValues values = new ContentValues();
                values.put(MediaStore.Images.Media.DISPLAY_NAME, pendingFilename);
                values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
                values.put(
                    MediaStore.Images.Media.RELATIVE_PATH,
                    Environment.DIRECTORY_PICTURES + "/ABEES GARAGE"
                );
                values.put(MediaStore.Images.Media.IS_PENDING, 1);

                imageUri = getContentResolver().insert(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    values
                );

                if (imageUri == null) throw new Exception("Gallery save failed");

                OutputStream out = getContentResolver().openOutputStream(imageUri);
                if (out == null) throw new Exception("Cannot write image");

                out.write(bytes);
                out.close();

                values.clear();
                values.put(MediaStore.Images.Media.IS_PENDING, 0);
                getContentResolver().update(imageUri, values, null, null);

            } else {

                File folder = new File(
                    Environment.getExternalStoragePublicDirectory(
                        Environment.DIRECTORY_PICTURES
                    ),
                    "ABEES GARAGE"
                );

                if (!folder.exists()) folder.mkdirs();

                File file = new File(folder, pendingFilename);
                FileOutputStream out = new FileOutputStream(file);
                out.write(bytes);
                out.close();

                String savedUri = MediaStore.Images.Media.insertImage(
                    getContentResolver(),
                    file.getAbsolutePath(),
                    pendingFilename,
                    "ABEES GARAGE Bill"
                );

                if (savedUri == null) throw new Exception("Gallery save failed");
                imageUri = Uri.parse(savedUri);
            }

            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType("image/jpeg");
            share.putExtra(Intent.EXTRA_STREAM, imageUri);
            share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

            startActivity(Intent.createChooser(
                share, "Share ABEES GARAGE Bill"
            ));

            Toast.makeText(
                this,
                "JPG saved to Pictures/ABEES GARAGE",
                Toast.LENGTH_LONG
            ).show();

        } catch (Exception e) {
            Toast.makeText(
                this,
                "JPG Error: " + e.getMessage(),
                Toast.LENGTH_LONG
            ).show();
        }
    }

    @Override
    public void onRequestPermissionsResult(
        int requestCode, String[] permissions, int[] grantResults) {

        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == 200) {
            if (grantResults.length > 0 &&
                grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                saveAndShareJpg();
            } else {
                Toast.makeText(this, "Storage permission required", Toast.LENGTH_LONG).show();
            }
        }
    }

    @Override
    protected void onActivityResult(
        int requestCode, int resultCode, Intent data) {

        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == FILE_REQUEST && fileCallback != null) {
            Uri[] result = null;

            if (resultCode == RESULT_OK && data != null) {
                Uri uri = data.getData();
                if (uri != null) result = new Uri[]{uri};
            }

            fileCallback.onReceiveValue(result);
            fileCallback = null;
        }
    }

    @Override
    public void onBackPressed() {
        if (webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }
}
