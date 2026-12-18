package com.maisha.wifiscanner.app;

import android.Manifest;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.ImageFormat;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.Image;
import android.media.ImageReader;
import android.net.Uri;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.net.wifi.WifiNetworkSuggestion;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Vibrator;
import android.provider.MediaStore;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.NotFoundException;
import com.google.zxing.Result;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.PlanarYUVLuminanceSource;

import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public class QrActivity extends AppCompatActivity {

    public static final String EXTRA_MODE = "mode";
    private static final int REQ_CAMERA = 201;

    private TextureView previewView;
    private LinearLayout scanBox, genBox, resultBox;
    private TextView scanHint, resultSsid, resultSec, resultPass, resultNote, genNote;
    private ImageView qrImage;
    private EditText etSsid, etPass;
    private Spinner spSec;
    private CheckBox cbHidden;

    private WifiManager wifiManager;
    private CameraDevice cameraDevice;
    private CameraCaptureSession captureSession;
    private ImageReader imageReader;
    private HandlerThread bgThread;
    private Handler bgHandler;
    private MultiFormatReader reader;
    private volatile boolean scanning = false;
    private boolean firstFrameSeen = false;
    private boolean cameraOpening = false;
    private boolean permissionRequesting = false;
    private boolean cameraPermissionDenied = false;
    private android.util.Size previewSize = new android.util.Size(1280, 720);
    private long lastDecodeMs = 0;
    private String foundSsid, foundPass, foundSec;
    private boolean foundHidden;
    private Bitmap generatedQr;
    private String generatedName = "wifi-qr";
    private boolean qrGenerated = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        CrashLog.install(this);
        setContentView(R.layout.activity_qr);

        wifiManager = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);

        previewView = findViewById(R.id.previewView);
        scanBox = findViewById(R.id.scanBox);
        genBox = findViewById(R.id.genBox);
        resultBox = findViewById(R.id.resultBox);
        scanHint = findViewById(R.id.scanHint);
        resultSsid = findViewById(R.id.resultSsid);
        resultSec = findViewById(R.id.resultSec);
        resultPass = findViewById(R.id.resultPass);
        resultNote = findViewById(R.id.resultNote);
        genNote = findViewById(R.id.genNote);
        qrImage = findViewById(R.id.qrImage);
        etSsid = findViewById(R.id.etSsid);
        etPass = findViewById(R.id.etPass);
        spSec = findViewById(R.id.spSec);
        cbHidden = findViewById(R.id.cbHidden);

        Map<DecodeHintType, Object> hints = new EnumMap<>(DecodeHintType.class);
        hints.put(DecodeHintType.POSSIBLE_FORMATS, Collections.singletonList(BarcodeFormat.QR_CODE));
        hints.put(DecodeHintType.TRY_HARDER, Boolean.TRUE);
        reader = new MultiFormatReader();
        reader.setHints(hints);

        ArrayAdapter<String> secAdapter = new ArrayAdapter<>(this,
                R.layout.spinner_item,
                new String[]{"WPA / WPA2", "WPA3", "WEP",
                        getString(R.string.sec_open_option)});
        secAdapter.setDropDownViewResource(R.layout.spinner_dropdown_item);
        spSec.setAdapter(secAdapter);

        // Prefill the connected WiFi's name (password cannot be read — user types it).
        try {
            WifiInfo info = wifiManager.getConnectionInfo();
            if (info != null && info.getSSID() != null) {
                etSsid.setText(info.getSSID().replace("\"", ""));
            }
        } catch (Exception ignored) {}

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnModeScan).setOnClickListener(v -> showScan());
        findViewById(R.id.btnModeGen).setOnClickListener(v -> showGen());
        findViewById(R.id.btnConnect).setOnClickListener(v -> connectToFoundWifi());
        findViewById(R.id.btnCopyPass).setOnClickListener(v -> copyFoundPassword());
        findViewById(R.id.btnScanAgain).setOnClickListener(v -> {
            resultBox.setVisibility(View.GONE);
            resultNote.setText("");
            scanHint.setText(R.string.qr_scan_hint);
            scanning = true;
        });
        findViewById(R.id.btnGenerate).setOnClickListener(v -> generateQr());
        findViewById(R.id.btnSaveQr).setOnClickListener(v -> saveQr());

        if ("generate".equals(getIntent().getStringExtra(EXTRA_MODE))) {
            showGen();
        } else {
            showScan();
        }
    }

    private void showScan() {
        findViewById(R.id.btnModeScan).setSelected(true);
        findViewById(R.id.btnModeGen).setSelected(false);
        genBox.setVisibility(View.GONE);
        scanBox.setVisibility(View.VISIBLE);
        resultBox.setVisibility(View.GONE);
        scanning = true;
        scanHint.setText(R.string.qr_scan_hint);
        startCameraIfReady();
    }

    private void showGen() {
        findViewById(R.id.btnModeScan).setSelected(false);
        findViewById(R.id.btnModeGen).setSelected(true);
        scanning = false;
        stopCamera();
        scanBox.setVisibility(View.GONE);
        genBox.setVisibility(View.VISIBLE);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean("qr_generated", qrGenerated);
    }

    @Override
    protected void onRestoreInstanceState(@NonNull Bundle savedInstanceState) {
        super.onRestoreInstanceState(savedInstanceState);
        if (savedInstanceState.getBoolean("qr_generated", false)
                && genBox.getVisibility() == View.VISIBLE) {
            generateQr();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (scanBox.getVisibility() == View.VISIBLE) startCameraIfReady();
    }

    @Override
    protected void onPause() {
        super.onPause();
        stopCamera();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopCamera();
        stopBgThread();
    }

    // ---------- Camera ----------

    private void startCameraIfReady() {
        if (cameraDevice != null || cameraOpening || permissionRequesting) return;
        if (cameraPermissionDenied) {
            scanHint.setText(R.string.qr_camera_permission);
            return;
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
            permissionRequesting = true;
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.CAMERA}, REQ_CAMERA);
            return;
        }
        if (previewView.isAvailable()) {
            openCamera();
        } else {
            previewView.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
                @Override public void onSurfaceTextureAvailable(@NonNull SurfaceTexture st, int w, int h) { openCamera(); }
                @Override public void onSurfaceTextureSizeChanged(@NonNull SurfaceTexture st, int w, int h) {}
                @Override public boolean onSurfaceTextureDestroyed(@NonNull SurfaceTexture st) { return true; }
                @Override public void onSurfaceTextureUpdated(@NonNull SurfaceTexture st) {}
            });
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_CAMERA) {
            permissionRequesting = false;
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                cameraPermissionDenied = false;
                scanning = true;
                startCameraIfReady();
            } else {
                cameraPermissionDenied = true;
                scanHint.setText(R.string.qr_camera_permission);
                Toast.makeText(this, R.string.toast_camera_permission, Toast.LENGTH_LONG).show();
            }
        }
    }

    private void startBgThread() {
        if (bgThread == null) {
            bgThread = new HandlerThread("qr-camera");
            bgThread.start();
            bgHandler = new Handler(bgThread.getLooper());
        }
    }

    private void stopBgThread() {
        if (bgThread != null) {
            bgThread.quitSafely();
            try { bgThread.join(); } catch (InterruptedException ignored) {}
            bgThread = null;
            bgHandler = null;
        }
    }

    private void openCamera() {
        if (cameraDevice != null || cameraOpening) return;
        cameraOpening = true;
        try {
            startBgThread();
            CameraManager manager = (CameraManager) getSystemService(Context.CAMERA_SERVICE);
            String cameraId = null;
            Integer afMode = null;
            for (String id : manager.getCameraIdList()) {
                CameraCharacteristics c = manager.getCameraCharacteristics(id);
                Integer facing = c.get(CameraCharacteristics.LENS_FACING);
                if (facing != null && facing == CameraCharacteristics.LENS_FACING_BACK) {
                    cameraId = id;
                    StreamConfigurationMap map = c.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
                    if (map != null) {
                        android.util.Size[] sizes = map.getOutputSizes(ImageFormat.YUV_420_888);
                        if (sizes != null && sizes.length > 0) {
                            android.util.Size best = null;
                            for (android.util.Size s : sizes) {
                                if (s.getWidth() <= 1280 && (best == null
                                        || s.getWidth() * s.getHeight() > best.getWidth() * best.getHeight())) {
                                    best = s;
                                }
                            }
                            if (best == null) {
                                best = sizes[0];
                                for (android.util.Size s : sizes) {
                                    if (s.getWidth() * s.getHeight() < best.getWidth() * best.getHeight()) best = s;
                                }
                            }
                            previewSize = best;
                        }
                        int[] afModes = c.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES);
                        if (afModes != null) {
                            for (int m : afModes) {
                                if (m == CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE) { afMode = m; break; }
                            }
                        }
                    }
                    break;
                }
            }
            if (cameraId == null) cameraId = manager.getCameraIdList()[0];
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                    != PackageManager.PERMISSION_GRANTED) { cameraOpening = false; return; }
            final Integer chosenAf = afMode;
            manager.openCamera(cameraId, new CameraDevice.StateCallback() {
                @Override public void onOpened(@NonNull CameraDevice camera) {
                    cameraOpening = false;
                    cameraDevice = camera;
                    runOnUiThread(() -> startPreview(chosenAf));
                }
                @Override public void onDisconnected(@NonNull CameraDevice camera) {
                    cameraOpening = false;
                    camera.close();
                    cameraDevice = null;
                }
                @Override public void onError(@NonNull CameraDevice camera, int error) {
                    cameraOpening = false;
                    camera.close();
                    cameraDevice = null;
                    runOnUiThread(() -> scanHint.setText(
                        getString(R.string.qr_camera_error, error)));
                }
            }, bgHandler);
        } catch (Throwable t) {
            cameraOpening = false;
            runOnUiThread(() -> scanHint.setText(R.string.qr_camera_failed));
        }
    }

    private void startPreview(Integer afMode) {
        try {
            SurfaceTexture texture = previewView.getSurfaceTexture();
            if (texture == null || cameraDevice == null) return;
            texture.setDefaultBufferSize(previewSize.getWidth(), previewSize.getHeight());
            Surface previewSurface = new Surface(texture);
            imageReader = ImageReader.newInstance(previewSize.getWidth(), previewSize.getHeight(),
                    ImageFormat.YUV_420_888, 2);
            imageReader.setOnImageAvailableListener(this::tryDecode, bgHandler);
            cameraDevice.createCaptureSession(
                    Arrays.asList(previewSurface, imageReader.getSurface()),
                    new CameraCaptureSession.StateCallback() {
                        @Override public void onConfigured(@NonNull CameraCaptureSession session) {
                            try {
                                if (cameraDevice == null) return;
                                captureSession = session;
                                CaptureRequest.Builder builder =
                                        cameraDevice.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
                                builder.addTarget(previewSurface);
                                // The reader surface MUST be a target of the repeating
                                // request too — a surface that is only in the session
                                // never receives frames, so the scanner could never
                                // see a QR code at all.
                                if (imageReader != null) {
                                    builder.addTarget(imageReader.getSurface());
                                }
                                if (afMode != null) {
                                    builder.set(CaptureRequest.CONTROL_AF_MODE, afMode);
                                }
                                session.setRepeatingRequest(builder.build(), null, bgHandler);
                                // Camera is live now — (re)enable scanning. This matters
                                // after the permission dialog paused the activity, which
                                // had switched scanning off via stopCamera().
                                scanning = true;
                                runOnUiThread(() -> scanHint.setText(R.string.qr_camera_live));
                            } catch (Throwable t) {
                                runOnUiThread(() -> scanHint.setText(R.string.qr_camera_start_failed));
                            }
                        }
                        @Override public void onConfigureFailed(@NonNull CameraCaptureSession session) {
                            runOnUiThread(() -> scanHint.setText(R.string.qr_camera_start_failed));
                        }
                    }, bgHandler);
        } catch (Throwable t) {
            runOnUiThread(() -> scanHint.setText(R.string.qr_camera_failed));
        }
    }

    private void stopCamera() {
        scanning = false;
        firstFrameSeen = false;
        cameraOpening = false;
        try {
            if (captureSession != null) { captureSession.close(); captureSession = null; }
            if (cameraDevice != null) { cameraDevice.close(); cameraDevice = null; }
            if (imageReader != null) { imageReader.close(); imageReader = null; }
        } catch (Exception ignored) {}
    }

    // ---------- QR decode ----------

    private void tryDecode(ImageReader reader) {
        Image image = null;
        try {
            image = reader.acquireLatestImage();
            if (image == null || !scanning) return;
            long now = System.currentTimeMillis();
            if (now - lastDecodeMs < 200) return;
            lastDecodeMs = now;
            if (!firstFrameSeen) {
                firstFrameSeen = true;
                runOnUiThread(() -> scanHint.setText(R.string.qr_searching));
            }
            int w = image.getWidth();
            int h = image.getHeight();
            Image.Plane yPlane = image.getPlanes()[0];
            ByteBuffer buf = yPlane.getBuffer();
            int rowStride = yPlane.getRowStride();
            byte[] data = new byte[w * h];
            if (rowStride == w) {
                buf.get(data, 0, Math.min(data.length, buf.remaining()));
            } else {
                // Copy row by row, never reading past the buffer: on some
                // devices the last row is shorter than rowStride, and an
                // unguarded read would throw on every frame (silent no-scan).
                byte[] row = new byte[rowStride];
                for (int y = 0; y < h; y++) {
                    int remaining = buf.remaining();
                    if (remaining <= 0) break;
                    int toRead = Math.min(rowStride, remaining);
                    buf.get(row, 0, toRead);
                    System.arraycopy(row, 0, data, y * w, Math.min(w, toRead));
                }
            }
            PlanarYUVLuminanceSource source =
                    new PlanarYUVLuminanceSource(data, w, h, 0, 0, w, h, false);
            Result result = this.reader.decodeWithState(new BinaryBitmap(new HybridBinarizer(source)));
            handleQrText(result.getText());
        } catch (NotFoundException ignored) {
            // No QR in this frame — keep scanning.
        } catch (Exception ignored) {
        } finally {
            if (image != null) image.close();
            try { QrActivity.this.reader.reset(); } catch (Exception ignored) {}
        }
    }

    private void handleQrText(String text) {
        WifiQr wifi = parseWifiQr(text);
        runOnUiThread(() -> {
            if (wifi == null) {
                scanHint.setText(R.string.qr_not_wifi);
                return;
            }
            scanning = false;
            try {
                Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
                if (v != null) v.vibrate(120);
            } catch (Exception ignored) {}
            foundSsid = wifi.ssid;
            foundPass = wifi.pass;
            foundSec = wifi.sec;
            foundHidden = wifi.hidden;
            resultSsid.setText(getString(R.string.qr_result_ssid, wifi.ssid));
            resultSec.setText(getString(R.string.qr_result_security, wifi.sec,
                    wifi.hidden ? getString(R.string.qr_hidden_suffix) : ""));
            resultPass.setText(getString(R.string.qr_result_password,
                    wifi.pass == null || wifi.pass.isEmpty()
                            ? getString(R.string.qr_no_password) : wifi.pass));
            resultNote.setText("");
            resultBox.setVisibility(View.VISIBLE);
            scanHint.setText(R.string.qr_found);
        });
    }

    // ---------- WiFi QR format ----------

    static class WifiQr {
        String ssid, pass, sec;
        boolean hidden;
    }

    static WifiQr parseWifiQr(String text) {
        if (text == null || !text.startsWith("WIFI:")) return null;
        String body = text.substring(5);
        List<String> parts = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (int i = 0; i < body.length(); i++) {
            char c = body.charAt(i);
            if (c == '\\' && i + 1 < body.length()) {
                cur.append(c);
                cur.append(body.charAt(++i));
            } else if (c == ';') {
                parts.add(cur.toString());
                cur.setLength(0);
            } else {
                cur.append(c);
            }
        }
        WifiQr w = new WifiQr();
        for (String p : parts) {
            int idx = p.indexOf(':');
            if (idx <= 0) continue;
            String k = p.substring(0, idx);
            String v = unescape(p.substring(idx + 1));
            if (k.equals("S")) w.ssid = v;
            else if (k.equals("P")) w.pass = v;
            else if (k.equals("T")) w.sec = v;
            else if (k.equals("H")) w.hidden = v.equalsIgnoreCase("true");
        }
        if (w.ssid == null || w.ssid.isEmpty()) return null;
        if (w.sec == null || w.sec.isEmpty()) w.sec = "WPA";
        return w;
    }

    static String unescape(String s) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) out.append(s.charAt(++i));
            else out.append(c);
        }
        return out.toString();
    }

    static String escape(String s) {
        return s.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,")
                .replace(":", "\\:").replace("\"", "\\\"");
    }

    static String formatWifiQr(String ssid, String pass, String sec, boolean hidden) {
        StringBuilder sb = new StringBuilder("WIFI:");
        sb.append("T:").append(sec).append(';');
        sb.append("S:").append(escape(ssid)).append(';');
        if (pass != null && !pass.isEmpty()) sb.append("P:").append(escape(pass)).append(';');
        if (hidden) sb.append("H:true;");
        sb.append(';');
        return sb.toString();
    }

    // ---------- Connect & copy ----------

    private void connectToFoundWifi() {
        if (foundSsid == null) return;
        if (Build.VERSION.SDK_INT < 29) {
            resultNote.setText(R.string.qr_connect_unsupported);
            return;
        }
        if ("WEP".equalsIgnoreCase(foundSec)) {
            resultNote.setText(R.string.qr_connect_wep);
            return;
        }
        try {
            WifiNetworkSuggestion.Builder b = new WifiNetworkSuggestion.Builder().setSsid(foundSsid);
            if (foundHidden) b.setIsHiddenSsid(true);
            if ("nopass".equalsIgnoreCase(foundSec)) {
                // Open network — no passphrase.
            } else if ("WPA3".equalsIgnoreCase(foundSec)) {
                b.setWpa3Passphrase(foundPass == null ? "" : foundPass);
            } else {
                b.setWpa2Passphrase(foundPass == null ? "" : foundPass);
            }
            int status = wifiManager.addNetworkSuggestions(Collections.singletonList(b.build()));
            if (status == WifiManager.STATUS_NETWORK_SUGGESTIONS_SUCCESS) {
                resultNote.setText(R.string.qr_connect_approve);
            } else {
                resultNote.setText(R.string.qr_connect_failed);
            }
        } catch (Throwable t) {
            resultNote.setText(R.string.qr_connect_failed);
        }
    }

    private void copyFoundPassword() {
        if (foundPass == null || foundPass.isEmpty()) {
            Toast.makeText(this, R.string.toast_no_password, Toast.LENGTH_SHORT).show();
            return;
        }
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("WiFi password", foundPass));
        Toast.makeText(this, R.string.toast_password_copied, Toast.LENGTH_SHORT).show();
    }

    // ---------- Generate & save ----------

    private void generateQr() {
        String ssid = etSsid.getText().toString().trim();
        String pass = etPass.getText().toString();
        int pos = spSec.getSelectedItemPosition();
        String sec = pos == 0 ? "WPA" : pos == 1 ? "WPA3" : pos == 2 ? "WEP" : "nopass";
        if (ssid.isEmpty()) {
            genNote.setText(R.string.gen_need_ssid);
            return;
        }
        if (!sec.equals("nopass") && pass.isEmpty()) {
            genNote.setText(R.string.gen_need_password);
            return;
        }
        String wifi = formatWifiQr(ssid, pass, sec, cbHidden.isChecked());
        try {
            BitMatrix m = new QRCodeWriter().encode(wifi, BarcodeFormat.QR_CODE, 512, 512);
            Bitmap bmp = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888);
            for (int x = 0; x < 512; x++) {
                for (int y = 0; y < 512; y++) {
                    bmp.setPixel(x, y, m.get(x, y) ? 0xFF000000 : 0xFFFFFFFF);
                }
            }
            generatedQr = bmp;
            generatedName = ssid;
            qrGenerated = true;
            qrImage.setImageBitmap(bmp);
            qrImage.setVisibility(View.VISIBLE);
            findViewById(R.id.btnSaveQr).setVisibility(View.VISIBLE);
            genNote.setText(getString(R.string.gen_done, ssid));
        } catch (WriterException e) {
            genNote.setText(R.string.gen_failed);
        }
    }

    private void saveQr() {
        if (generatedQr == null) return;
        try {
            ContentValues values = new ContentValues();
            values.put(MediaStore.Images.Media.DISPLAY_NAME, "wifi-" + generatedName + ".png");
            values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
            if (Build.VERSION.SDK_INT >= 29) {
                values.put(MediaStore.Images.Media.RELATIVE_PATH,
                        Environment.DIRECTORY_PICTURES + "/WiFiScanner");
            }
            Uri uri = getContentResolver().insert(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            if (uri == null) {
                genNote.setText(R.string.gen_save_failed);
                return;
            }
            try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                generatedQr.compress(Bitmap.CompressFormat.PNG, 100, os);
            }
            genNote.setText(R.string.gen_saved);
        } catch (Exception e) {
            genNote.setText(R.string.gen_save_failed);
        }
    }
}
