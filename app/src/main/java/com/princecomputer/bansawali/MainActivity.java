package com.princecomputer.bansawali;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.IntentSender;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintManager;
import android.provider.MediaStore;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.IntentSenderRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.webkit.WebViewAssetLoader;

import com.google.mlkit.vision.documentscanner.GmsDocumentScanner;
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions;
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning;
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

public class MainActivity extends AppCompatActivity {

    private static final int REQ_FILE_CHOOSER = 1001;
    private static final int REQ_CAMERA_CAPTURE = 1002;
    private static final int REQ_CAMERA_PERM = 2001;

    private WebView webView;
    private ValueCallback<Uri[]> filePathCallback;
    private Uri pendingCameraUri;
    private boolean pendingDirectCapture = false;
    private WebChromeClient.FileChooserParams pendingChooserParams;
    private long lastBackPressTime = 0;

    private ActivityResultLauncher<IntentSenderRequest> docScannerLauncher;
    private boolean useMlKitScanner = true;

    @SuppressLint({"SetJavaScriptEnabled", "JavascriptInterface"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        docScannerLauncher = registerForActivityResult(
                new ActivityResultContracts.StartIntentSenderForResult(),
                result -> {
                    if (filePathCallback == null) return;
                    Uri[] results = null;
                    if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                        GmsDocumentScanningResult scanResult =
                                GmsDocumentScanningResult.fromActivityResultIntent(result.getData());
                        if (scanResult != null && scanResult.getPages() != null && !scanResult.getPages().isEmpty()) {
                            Uri pageUri = scanResult.getPages().get(0).getImageUri();
                            if (pageUri != null) {
                                Uri copied = copyUriToCache(pageUri, "mlkit_scan_");
                                results = new Uri[]{copied != null ? copied : pageUri};
                            }
                        }
                    }
                    filePathCallback.onReceiveValue(results);
                    filePathCallback = null;
                    pendingCameraUri = null;
                    pendingDirectCapture = false;
                    pendingChooserParams = null;
                }
        );

        webView = new WebView(this);
        setContentView(webView);

        WebSettings ws = webView.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setDatabaseEnabled(true);
        ws.setAllowFileAccess(true);
        ws.setAllowContentAccess(true);
        ws.setMediaPlaybackRequiresUserGesture(false);
        ws.setUseWideViewPort(true);
        ws.setLoadWithOverviewMode(true);
        ws.setBuiltInZoomControls(false);
        ws.setDisplayZoomControls(false);

        final WebViewAssetLoader assetLoader = new WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
                .build();

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                return assetLoader.shouldInterceptRequest(request.getUrl());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (uri != null && "https".equals(uri.getScheme())
                        && !"appassets.androidplatform.net".equals(uri.getHost())) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, uri));
                        return true;
                    } catch (Exception ignored) {}
                }
                return false;
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(final PermissionRequest request) {
                runOnUiThread(() -> request.grant(request.getResources()));
            }

            @Override
            public boolean onShowFileChooser(
                    WebView webView,
                    ValueCallback<Uri[]> callback,
                    FileChooserParams params
            ) {
                if (filePathCallback != null) {
                    filePathCallback.onReceiveValue(null);
                }
                filePathCallback = callback;
                pendingChooserParams = params;
                pendingDirectCapture = params != null && params.isCaptureEnabled();

                if (pendingDirectCapture) {
                    if (useMlKitScanner) {
                        launchMlKitDocumentScanner();
                    } else {
                        launchDirectCameraWithPermission();
                    }
                } else {
                    launchFileOrGalleryChooser(params);
                }
                return true;
            }
        });

        webView.addJavascriptInterface(new AndroidBridge(), "AndroidBridge");
        webView.loadUrl("https://appassets.androidplatform.net/assets/bansawali_mobile.html");
    }

    private void launchMlKitDocumentScanner() {
        try {
            GmsDocumentScannerOptions options = new GmsDocumentScannerOptions.Builder()
                    .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
                    .setPageLimit(1)
                    .setGalleryImportAllowed(true)
                    .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
                    .build();
            GmsDocumentScanner scanner = GmsDocumentScanning.getClient(options);
            scanner.getStartScanIntent(this)
                    .addOnSuccessListener(intentSender -> {
                        IntentSenderRequest req = new IntentSenderRequest.Builder(intentSender).build();
                        docScannerLauncher.launch(req);
                    })
                    .addOnFailureListener(e -> {
                        useMlKitScanner = false;
                        launchDirectCameraWithPermission();
                    });
        } catch (Exception e) {
            useMlKitScanner = false;
            launchDirectCameraWithPermission();
        }
    }

    private Uri copyUriToCache(Uri srcUri, String prefix) {
        try {
            File outFile = File.createTempFile(prefix, ".jpg", getCacheDir());
            try (InputStream in = getContentResolver().openInputStream(srcUri);
                 FileOutputStream out = new FileOutputStream(outFile)) {
                if (in == null) return null;
                byte[] buf = new byte[8192];
                int len;
                while ((len = in.read(buf)) > 0) {
                    out.write(buf, 0, len);
                }
            }
            return FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", outFile);
        } catch (Exception ignored) {
            return null;
        }
    }

    private void launchDirectCameraWithPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(
                    this,
                    new String[]{Manifest.permission.CAMERA},
                    REQ_CAMERA_PERM
            );
            return;
        }
        openCameraIntent();
    }

    private void openCameraIntent() {
        try {
            File photoFile = File.createTempFile("bansawali_cam_", ".jpg", getCacheDir());
            pendingCameraUri = FileProvider.getUriForFile(
                    this,
                    getPackageName() + ".fileprovider",
                    photoFile
            );
            Intent camIntent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            camIntent.putExtra(MediaStore.EXTRA_OUTPUT, pendingCameraUri);
            camIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            startActivityForResult(camIntent, REQ_CAMERA_CAPTURE);
        } catch (Exception e) {
            Toast.makeText(this, "Camera open nahi ho saka: " + e.getMessage(), Toast.LENGTH_LONG).show();
            clearFileCallback();
        }
    }

    private void launchFileOrGalleryChooser(WebChromeClient.FileChooserParams params) {
        try {
            Intent contentIntent = new Intent(Intent.ACTION_GET_CONTENT);
            contentIntent.addCategory(Intent.CATEGORY_OPENABLE);
            String[] acceptTypes = (params != null) ? params.getAcceptTypes() : null;
            String joined = "";
            if (acceptTypes != null) {
                StringBuilder sb = new StringBuilder();
                for (String t : acceptTypes) {
                    if (t != null) sb.append(t.toLowerCase()).append(",");
                }
                joined = sb.toString();
            }
            if (joined.contains("image") && joined.contains("pdf")) {
                contentIntent.setType("*/*");
                contentIntent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"image/*", "application/pdf"});
            } else if (joined.contains("image") && !joined.contains("bansawali") && !joined.contains("json")) {
                contentIntent.setType("image/*");
            } else {
                contentIntent.setType("*/*");
            }
            Intent chooser = Intent.createChooser(contentIntent, "Photo ya File chunein");
            startActivityForResult(chooser, REQ_FILE_CHOOSER);
        } catch (Exception e) {
            Toast.makeText(this, "File picker open nahi hua", Toast.LENGTH_SHORT).show();
            clearFileCallback();
        }
    }

    private void clearFileCallback() {
        if (filePathCallback != null) {
            filePathCallback.onReceiveValue(null);
            filePathCallback = null;
        }
        pendingCameraUri = null;
        pendingDirectCapture = false;
        pendingChooserParams = null;
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_CAMERA_PERM) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                openCameraIntent();
            } else {
                Toast.makeText(this, "Camera permission allow karein", Toast.LENGTH_SHORT).show();
                if (pendingChooserParams != null) {
                    launchFileOrGalleryChooser(pendingChooserParams);
                } else {
                    clearFileCallback();
                }
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (filePathCallback == null) return;

        Uri[] results = null;
        if (resultCode == Activity.RESULT_OK) {
            if (requestCode == REQ_CAMERA_CAPTURE && pendingCameraUri != null) {
                results = new Uri[]{pendingCameraUri};
            } else if (requestCode == REQ_FILE_CHOOSER && data != null) {
                if (data.getData() != null) {
                    results = new Uri[]{data.getData()};
                }
            }
        }
        filePathCallback.onReceiveValue(results);
        filePathCallback = null;
        pendingCameraUri = null;
        pendingDirectCapture = false;
        pendingChooserParams = null;
    }

    @Override
    public void onBackPressed() {
        long now = System.currentTimeMillis();
        if (now - lastBackPressTime < 2000) {
            super.onBackPressed();
        } else {
            lastBackPressTime = now;
            Toast.makeText(this, "App band karne ke liye Back dobara dabayein", Toast.LENGTH_SHORT).show();
        }
    }

    public class AndroidBridge {

        @JavascriptInterface
        public void setLiveScannerMode(boolean enabled) {
            runOnUiThread(() -> {
                useMlKitScanner = enabled;
                Toast.makeText(
                        MainActivity.this,
                        enabled ? "Live Auto Border Scanner ON" : "Standard Camera Mode ON",
                        Toast.LENGTH_SHORT
                ).show();
            });
        }

        @JavascriptInterface
        public void printPage() {
            runOnUiThread(() -> {
                try {
                    PrintManager printManager = (PrintManager) getSystemService(Context.PRINT_SERVICE);
                    if (printManager == null) {
                        Toast.makeText(MainActivity.this, "Print service uplabdh nahi hai", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String jobName = "Prince_Computer_Bansawali_A4";
                    PrintDocumentAdapter adapter = webView.createPrintDocumentAdapter(jobName);
                    PrintAttributes attrs = new PrintAttributes.Builder()
                            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                            .build();
                    printManager.print(jobName, adapter, attrs);
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "Print error: " + e.getMessage(), Toast.LENGTH_LONG).show();
                }
            });
        }

        @JavascriptInterface
        public void saveAndShareFile(String filename, String mimeType, String base64Data) {
            runOnUiThread(() -> {
                try {
                    byte[] bytes = Base64.decode(base64Data, Base64.DEFAULT);
                    String safeName = (filename == null || filename.trim().isEmpty())
                            ? "bansawali_file.bin" : filename.replaceAll("[/\\\\:*?\"<>|]", "_");

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        ContentValues cv = new ContentValues();
                        cv.put(MediaStore.Downloads.DISPLAY_NAME, safeName);
                        cv.put(MediaStore.Downloads.MIME_TYPE, mimeType);
                        cv.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/PrinceBansawali");
                        Uri savedUri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                        if (savedUri != null) {
                            try (OutputStream os = getContentResolver().openOutputStream(savedUri)) {
                                if (os != null) os.write(bytes);
                            }
                        }
                    } else {
                        File dlDir = new File(
                                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                                "PrinceBansawali"
                        );
                        if (!dlDir.exists()) dlDir.mkdirs();
                        File outFile = new File(dlDir, safeName);
                        try (FileOutputStream fos = new FileOutputStream(outFile)) {
                            fos.write(bytes);
                        }
                    }

                    File shareFile = new File(getCacheDir(), safeName);
                    try (FileOutputStream fos = new FileOutputStream(shareFile)) {
                        fos.write(bytes);
                    }
                    Uri shareUri = FileProvider.getUriForFile(
                            MainActivity.this,
                            getPackageName() + ".fileprovider",
                            shareFile
                    );
                    Intent shareIntent = new Intent(Intent.ACTION_SEND);
                    shareIntent.setType(mimeType);
                    shareIntent.putExtra(Intent.EXTRA_STREAM, shareUri);
                    shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

                    Toast.makeText(MainActivity.this, "Saved: Downloads/PrinceBansawali/" + safeName, Toast.LENGTH_LONG).show();
                    startActivity(Intent.createChooser(shareIntent, "Share ya Open karein: " + safeName));
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "File save error: " + e.getMessage(), Toast.LENGTH_LONG).show();
                }
            });
        }
    }
}
