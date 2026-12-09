package com.ea.games.r3_row;

import android.Manifest;
import android.app.Activity;
import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLSurface;
import android.opengl.GLES20;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.StatFs;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Enumeration;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * First-run installer for the preserved Real Racing 3 data.
 *
 * Runs as the game's own package, so it can write directly into
 * getExternalFilesDir(null) = Android/data/com.ea.games.r3_row/files.
 * No ADB, Shizuku or storage permission is required.
 */
public class BootstrapActivity extends Activity {
    private static final String TAG = "RR3Bootstrap";
    private static final String DATA_BASE =
            "https://rr3-upload.devel60.net/asset_zips/";
    private static final String DATA_ZIP = "rr3-data.zip";
    private static final String MARKER = ".rr3_data_ready";
    private static final String GAME_ACTIVITY = "com.firemint.realracing.UnpackAssetsActivity";
    private static final String RICH_SAVE_ASSET = "rr3-rich-save.dat";
    private static final long MIN_FREE_BYTES = 15L * 1024 * 1024 * 1024;

    private File root;
    private TextView status;
    private ProgressBar progress;
    private Button downloadButton;
    private Button localButton;
    private CheckBox richSave;
    private Spinner gpuSpinner;
    private String detectedGpu;
    private String[] gpuOptions;
    private SharedPreferences prefs;
    private Handler handler = new Handler(Looper.getMainLooper());
    private long downloadId = -1;
    private boolean extracting = false;
    private boolean localMode = false;
    private Runnable poll;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        root = getExternalFilesDir(null);
        prefs = getSharedPreferences("rr3_bootstrap", MODE_PRIVATE);
        detectedGpu = detectGpu();
        setContentView(buildUi());
        if (root == null) {
            setStatus("External storage is not available.");
            return;
        }
        requestNotificationPermission();
        applyGpuExtra();

        String localZip = getIntent().getStringExtra("local_zip");
        boolean noLaunch = getIntent().getBooleanExtra("no_launch", false);
        if (localZip != null) {
            localMode = true;
            extract(new File(localZip), !noLaunch, false);
            return;
        }
        if (isReady()) {
            markReady(selectedGpu());
            launchGame();
            return;
        }
        updateStorageText();
        if (getIntent().getBooleanExtra("auto_download", false)) {
            startDownload();
        }
    }

    private int dp(int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics()));
    }

    private View buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(Color.rgb(10, 25, 47));

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(dp(36), dp(48), dp(36), dp(36));
        scroll.addView(box, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));

        TextView title = new TextView(this);
        title.setText("Real Racing 3");
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 34);
        title.setGravity(Gravity.CENTER);
        box.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("One-time game data setup");
        subtitle.setTextColor(Color.rgb(96, 165, 250));
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(0, dp(4), 0, dp(24));
        box.addView(subtitle);

        status = new TextView(this);
        status.setTextColor(Color.WHITE);
        status.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        status.setGravity(Gravity.CENTER);
        status.setPadding(0, 0, 0, dp(18));
        box.addView(status);

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(1000);
        progress.setVisibility(View.GONE);
        LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(12));
        progressParams.bottomMargin = dp(18);
        box.addView(progress, progressParams);

        TextView gpuLabel = new TextView(this);
        gpuLabel.setText("GPU type (Auto reads the GL renderer)");
        gpuLabel.setTextColor(Color.rgb(203, 213, 225));
        gpuLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        gpuLabel.setPadding(0, dp(4), 0, dp(2));
        box.addView(gpuLabel);

        gpuSpinner = new Spinner(this);
        gpuOptions = new String[]{
                "Auto (" + ("Unknown".equals(detectedGpu) ? "choose below" : detectedGpu) + ")",
                "Mali", "Adreno", "PowerVR", "Xclipse"
        };
        ArrayAdapter<String> gpuAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, gpuOptions);
        gpuAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        gpuSpinner.setAdapter(gpuAdapter);
        String savedGpu = prefs.getString("gpu_choice", null);
        if (savedGpu != null) {
            int savedIndex = findGpuIndex(savedGpu);
            if (savedIndex > 0) gpuSpinner.setSelection(savedIndex);
        }
        gpuSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position > 0) {
                    prefs.edit().putString("gpu_choice", gpuOptions[position]).apply();
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
        LinearLayout.LayoutParams gpuParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(48));
        gpuParams.bottomMargin = dp(10);
        box.addView(gpuSpinner, gpuParams);

        richSave = new CheckBox(this);
        richSave.setText("Start with max resources (optional)");
        richSave.setTextColor(Color.rgb(203, 213, 225));
        richSave.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        richSave.setChecked(false);
        box.addView(richSave);

        downloadButton = new Button(this);
        downloadButton.setText("Download game data (4.9 GB)");
        downloadButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        downloadButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startDownload();
            }
        });
        LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(54));
        buttonParams.topMargin = dp(16);
        box.addView(downloadButton, buttonParams);

        localButton = new Button(this);
        localButton.setText("I already have the data ZIP");
        localButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        localButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickLocalZip();
            }
        });
        LinearLayout.LayoutParams localParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(48));
        localParams.topMargin = dp(10);
        box.addView(localButton, localParams);

        TextView note = new TextView(this);
        note.setText("Wi-Fi recommended. The data is downloaded into this app's own "
                + "Android/data folder, so no ADB or Shizuku is needed. Keep this screen "
                + "open while the data is being extracted.");
        note.setTextColor(Color.rgb(148, 163, 184));
        note.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        note.setGravity(Gravity.CENTER);
        note.setPadding(0, dp(24), 0, 0);
        box.addView(note);

        return scroll;
    }

    private void setStatus(String text) {
        if (status != null) status.setText(text);
        Log.i(TAG, text);
    }

    private void updateStorageText() {
        long free = new StatFs(root.getAbsolutePath()).getAvailableBytes();
        setStatus("Game data is not installed.\nFree storage: "
                + (free / (1024L * 1024L * 1024L)) + " GB");
    }

    private boolean isReady() {
        File marker = new File(root, MARKER);
        File depot = new File(root, ".depot/data");
        File apk = new File(root, "apk/res.zip");
        if (!marker.exists() && !(depot.exists() && apk.exists())) return false;
        String installedGpu = markerGpu(marker);
        String selected = selectedGpu();
        if (installedGpu != null && !installedGpu.equalsIgnoreCase(selected)) {
            setStatus("Installed data is for " + installedGpu + ".\nSelect " + installedGpu
                    + " above, or reinstall data for " + selected + ".");
            return false;
        }
        return true;
    }

    private String markerGpu(File marker) {
        if (!marker.exists()) return null;
        try {
            java.io.BufferedReader reader = new java.io.BufferedReader(
                    new java.io.InputStreamReader(new java.io.FileInputStream(marker), "UTF-8"));
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("gpu=")) {
                    reader.close();
                    return line.substring(4).trim();
                }
            }
            reader.close();
        } catch (Exception ignored) {
        }
        return null;
    }

    private void markReady(String gpu) {
        try {
            FileOutputStream out = new FileOutputStream(new File(root, MARKER));
            out.write(("version=2\ngpu=" + gpu + "\ninstalled=" + System.currentTimeMillis() + "\n")
                    .getBytes("UTF-8"));
            out.close();
        } catch (Exception e) {
            Log.w(TAG, "marker write failed", e);
        }
    }

    private String[] gpuFileNames() {
        return new String[]{"mali", "adreno", "powervr-002", "xclipse-002"};
    }

    private String dataUrlFor(String gpu) {
        String g = gpu == null ? "" : gpu.toLowerCase(java.util.Locale.US);
        if (g.equals("adreno")) return DATA_BASE + "com.ea.games.r3_row_adreno.zip";
        if (g.equals("powervr")) return DATA_BASE + "com.ea.games.r3_row_powervr-002.zip";
        if (g.equals("xclipse")) return DATA_BASE + "com.ea.games.r3_row_xclipse-002.zip";
        return DATA_BASE + "com.ea.games.r3_row_mali.zip";
    }

    private int findGpuIndex(String gpu) {
        if (gpu == null) return -1;
        for (int i = 1; i < gpuOptions.length; i++) {
            if (gpuOptions[i].equalsIgnoreCase(gpu)) return i;
        }
        return -1;
    }

    private String selectedGpu() {
        if (gpuSpinner == null) return detectedGpu;
        int position = gpuSpinner.getSelectedItemPosition();
        if (position <= 0) return detectedGpu;
        return gpuOptions[position];
    }

    private void applyGpuExtra() {
        String forced = getIntent().getStringExtra("gpu");
        if (forced == null) return;
        int index = findGpuIndex(forced);
        if (index > 0) {
            gpuSpinner.setSelection(index);
            prefs.edit().putString("gpu_choice", gpuOptions[index]).apply();
        }
    }

    private String detectGpu() {
        EGLDisplay display = null;
        EGLContext context = null;
        EGLSurface surface = null;
        try {
            display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
            int[] version = new int[2];
            if (display != null && EGL14.eglInitialize(display, version, 0, version, 1)) {
                int[] configAttribs = {
                        EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                        EGL14.EGL_NONE
                };
                EGLConfig[] configs = new EGLConfig[1];
                int[] numConfigs = new int[1];
                if (EGL14.eglChooseConfig(display, configAttribs, 0, configs, 0, 1, numConfigs, 0)
                        && numConfigs[0] > 0) {
                    int[] contextAttribs = {
                            EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE
                    };
                    context = EGL14.eglCreateContext(
                            display, configs[0], EGL14.EGL_NO_CONTEXT, contextAttribs, 0);
                    int[] surfaceAttribs = {
                            EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE
                    };
                    surface = EGL14.eglCreatePbufferSurface(display, configs[0], surfaceAttribs, 0);
                    if (context != null && surface != null
                            && EGL14.eglMakeCurrent(display, surface, surface, context)) {
                        String renderer = GLES20.glGetString(GLES20.GL_RENDERER);
                        if (renderer != null) {
                            String r = renderer.toLowerCase(java.util.Locale.US);
                            if (r.contains("mali")) return "Mali";
                            if (r.contains("adreno")) return "Adreno";
                            if (r.contains("powervr")) return "PowerVR";
                            if (r.contains("xclipse")) return "Xclipse";
                        }
                    }
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "GL renderer detection failed", e);
        } finally {
            try {
                if (display != null) {
                    EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE,
                            EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
                    if (surface != null) EGL14.eglDestroySurface(display, surface);
                    if (context != null) EGL14.eglDestroyContext(display, context);
                    EGL14.eglTerminate(display);
                }
            } catch (Exception ignored) {
            }
        }
        String hw = (Build.HARDWARE + " " + Build.BOARD + " " + Build.MANUFACTURER)
                .toLowerCase(java.util.Locale.US);
        if (hw.contains("qcom") || hw.contains("adreno")) return "Adreno";
        if (hw.contains("mt") || hw.contains("mali") || hw.contains("exynos")
                || hw.contains("kirin") || hw.contains("tensor")) return "Mali";
        if (hw.contains("powervr")) return "PowerVR";
        return "Unknown";
    }

    private void launchGame() {
        try {
            Intent intent = new Intent();
            intent.setClassName(this, GAME_ACTIVITY);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        } catch (Exception e) {
            setStatus("Could not start the game: " + e.getMessage());
            Log.e(TAG, "launch failed", e);
        }
    }

    private boolean isWifiConnected() {
        ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return false;
        Network network = cm.getActiveNetwork();
        if (network == null) return false;
        NetworkCapabilities caps = cm.getNetworkCapabilities(network);
        return caps != null && (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                || caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET));
    }

    private void startDownload() {
        if (extracting) return;
        String gpu = selectedGpu();
        if (gpu == null || "Unknown".equalsIgnoreCase(gpu)) {
            setStatus("Select the GPU type above first (Mali, Adreno, PowerVR or Xclipse).");
            return;
        }
        boolean allowAnyNetwork = getIntent().getBooleanExtra("allow_any_network", false);
        if (!allowAnyNetwork && !isWifiConnected()) {
            setStatus("Connect to Wi-Fi first. Game data is about 4.9 GB.\n"
                    + "You can also use a data ZIP you already have.");
            return;
        }
        long free = new StatFs(root.getAbsolutePath()).getAvailableBytes();
        if (free < MIN_FREE_BYTES) {
            setStatus("Not enough free storage. About 15 GB is needed during install.");
            return;
        }
        try {
            File dir = new File(root, "bootstrap");
            if (!dir.exists()) dir.mkdirs();
            File out = new File(dir, DATA_ZIP);
            if (out.exists()) out.delete();

            String urlOverride = getIntent().getStringExtra("download_url");
            String url = (urlOverride != null && urlOverride.startsWith("http"))
                    ? urlOverride : dataUrlFor(gpu);
            DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
            DownloadManager.Request request = new DownloadManager.Request(Uri.parse(url));
            request.setTitle("Real Racing 3 data (" + gpu + ")");
            request.setDescription("Downloading game data");
            request.setNotificationVisibility(
                    DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.setDestinationInExternalFilesDir(this, "bootstrap", DATA_ZIP);
            request.setAllowedOverMetered(allowAnyNetwork);
            request.setAllowedOverRoaming(false);
            downloadId = dm.enqueue(request);

            downloadButton.setEnabled(false);
            localButton.setEnabled(false);
            progress.setVisibility(View.VISIBLE);
            progress.setIndeterminate(true);
            setStatus("Downloading game data...");
            pollDownload();
        } catch (Exception e) {
            setStatus("Could not start the download: " + e.getMessage());
            Log.e(TAG, "download start failed", e);
        }
    }

    private void pollDownload() {
        final DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
        poll = new Runnable() {
            @Override
            public void run() {
                if (downloadId < 0) return;
                DownloadManager.Query query = new DownloadManager.Query().setFilterById(downloadId);
                Cursor cursor = null;
                try {
                    cursor = dm.query(query);
                    if (cursor != null && cursor.moveToFirst()) {
                        int status = cursor.getInt(
                                cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
                        long done = cursor.getLong(
                                cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
                        long total = cursor.getLong(
                                cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES));
                        if (status == DownloadManager.STATUS_SUCCESSFUL) {
                            progress.setIndeterminate(false);
                            progress.setProgress(1000);
                            setStatus("Download complete. Installing...");
                            File zip = new File(new File(root, "bootstrap"), DATA_ZIP);
                            extract(zip, true, true);
                            return;
                        }
                        if (status == DownloadManager.STATUS_FAILED) {
                            int reason = cursor.getInt(
                                    cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON));
                            setStatus("Download failed (code " + reason + "). Check Wi-Fi and retry.");
                            downloadButton.setEnabled(true);
                            localButton.setEnabled(true);
                            return;
                        }
                        if (total > 0) {
                            progress.setIndeterminate(false);
                            progress.setProgress((int) (done * 1000 / total));
                            setStatus("Downloading game data: "
                                    + (done / (1024L * 1024L)) + " / "
                                    + (total / (1024L * 1024L)) + " MB");
                        } else if (status == DownloadManager.STATUS_PAUSED) {
                            setStatus("Waiting for Wi-Fi...");
                        }
                    }
                } catch (Exception e) {
                    Log.w(TAG, "download poll failed", e);
                } finally {
                    if (cursor != null) cursor.close();
                }
                handler.postDelayed(this, 600);
            }
        };
        handler.post(poll);
    }

    private void pickLocalZip() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/zip");
        startActivityForResult(intent, 42);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != 42 || resultCode != RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        final Uri uri = data.getData();
        setStatus("Copying selected ZIP...");
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    File dir = new File(root, "bootstrap");
                    if (!dir.exists()) dir.mkdirs();
                    File out = new File(dir, DATA_ZIP);
                    InputStream in = getContentResolver().openInputStream(uri);
                    OutputStream os = new FileOutputStream(out);
                    byte[] buffer = new byte[1024 * 1024];
                    int read;
                    while ((read = in.read(buffer)) > 0) os.write(buffer, 0, read);
                    in.close();
                    os.close();
                    extract(out, true, true);
                } catch (Exception e) {
                    setStatus("Could not copy ZIP: " + e.getMessage());
                    Log.e(TAG, "local zip copy failed", e);
                }
            }
        }).start();
    }

    private void extract(final File zip, final boolean launch, final boolean deleteZip) {
        if (extracting) return;
        extracting = true;
        progress.setVisibility(View.VISIBLE);
        progress.setIndeterminate(true);
        downloadButton.setEnabled(false);
        localButton.setEnabled(false);
        setStatus("Preparing to extract game data...");
        new Thread(new Runnable() {
            @Override
            public void run() {
                ZipFile zf = null;
                try {
                    zf = new ZipFile(zip);
                    String prefix = findPrefix(zf);
                    int total = zf.size();
                    int index = 0;
                    long written = 0;
                    Enumeration<? extends ZipEntry> entries = zf.entries();
                    while (entries.hasMoreElements()) {
                        ZipEntry entry = entries.nextElement();
                        String name = entry.getName();
                        if (prefix.length() > 0 && !name.startsWith(prefix)) continue;
                        String rel = prefix.length() > 0 ? name.substring(prefix.length()) : name;
                        if (rel.length() == 0) continue;
                        if (rel.equals(".depot/character.2.dat")
                                || rel.equals(".depot/character.2.dat.bak")) {
                            continue; // never install the all-cars seed
                        }
                        File out = new File(root, rel);
                        if (!out.getCanonicalPath().startsWith(root.getCanonicalPath())) continue;
                        if (entry.isDirectory()) {
                            out.mkdirs();
                            continue;
                        }
                        if (out.exists() && entry.getSize() >= 0 && out.length() == entry.getSize()) {
                            index++;
                            continue;
                        }
                        File parent = out.getParentFile();
                        if (parent != null) parent.mkdirs();
                        InputStream in = zf.getInputStream(entry);
                        FileOutputStream os = new FileOutputStream(out);
                        byte[] buffer = new byte[64 * 1024];
                        int read;
                        while ((read = in.read(buffer)) > 0) {
                            os.write(buffer, 0, read);
                            written += read;
                        }
                        in.close();
                        os.close();
                        index++;
                        if (index % 40 == 0) {
                            final int done = index;
                            final long bytes = written;
                            runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    progress.setIndeterminate(false);
                                    progress.setProgress((int) (done * 1000L / Math.max(1, total)));
                                    setStatus("Extracting game data: " + done + " / " + total
                                            + " files (" + (bytes / (1024L * 1024L)) + " MB)");
                                }
                            });
                        }
                    }
                    zf.close();
                    zf = null;
                    if (richSave.isChecked()) {
                        try {
                            copyAsset(RICH_SAVE_ASSET, new File(root, "doc/character.2.dat"));
                        } catch (Exception e) {
                            Log.w(TAG, "optional rich save asset missing", e);
                        }
                    }
                    markReady(selectedGpu());
                    if (deleteZip) zip.delete();
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            progress.setProgress(1000);
                            setStatus("Game data installed.");
                            extracting = false;
                            if (launch) launchGame();
                        }
                    });
                } catch (final Exception e) {
                    Log.e(TAG, "extract failed", e);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            setStatus("Install failed: " + e.getMessage());
                            progress.setIndeterminate(false);
                            downloadButton.setEnabled(true);
                            localButton.setEnabled(true);
                            extracting = false;
                        }
                    });
                } finally {
                    if (zf != null) {
                        try { zf.close(); } catch (Exception ignored) {}
                    }
                }
            }
        }).start();
    }

    private String findPrefix(ZipFile zf) {
        // Match both "com.ea.games.r3_row/files/..." at the root and
        // "some_dir/com.ea.games.r3_row/files/..." (the b62 packs).
        String marker = "com.ea.games.r3_row/files/";
        Enumeration<? extends ZipEntry> entries = zf.entries();
        while (entries.hasMoreElements()) {
            String name = entries.nextElement().getName();
            int idx = name.indexOf(marker);
            if (idx >= 0) return name.substring(0, idx + marker.length());
        }
        return "";
    }

    private void copyAsset(String asset, File out) throws Exception {
        File parent = out.getParentFile();
        if (parent != null) parent.mkdirs();
        InputStream in = getAssets().open(asset);
        FileOutputStream os = new FileOutputStream(out);
        byte[] buffer = new byte[64 * 1024];
        int read;
        while ((read = in.read(buffer)) > 0) os.write(buffer, 0, read);
        in.close();
        os.close();
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
    }

    @Override
    protected void onDestroy() {
        if (poll != null) handler.removeCallbacks(poll);
        super.onDestroy();
    }
}
