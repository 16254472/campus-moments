// 安卓壳：一个全屏 WebView，加载打包在 assets 里的 index.html。
// 不联网、不要后端；网页里改了什么都不用改这里。
// 拍照：WebView 的 <input type="file" capture> 不会自己调相机，这里手动起系统相机。
package com.kejian.blank;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.View;
import android.view.Window;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

public class MainActivity extends Activity {

    private WebView web;
    private ValueCallback<Uri[]> fileCallback;
    private Uri cameraUri;
    private static final int REQ_FILE = 1001;
    private static final int REQ_CAMERA = 1002;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Window w = getWindow();
        w.setStatusBarColor(Color.parseColor("#FAF8F3"));
        if (Build.VERSION.SDK_INT >= 23) {
            w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        }
        if (Build.VERSION.SDK_INT >= 27) {
            w.setNavigationBarColor(Color.parseColor("#FAF8F3"));
            w.getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        }

        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);          // localStorage：课表、笔记、日志都存这儿
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);
        // file:// 页面调 https 的 AI 接口 / 本地 http 服务，需要放开跨源和明文
        s.setAllowFileAccessFromFileURLs(true);
        s.setAllowUniversalAccessFromFileURLs(true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        }
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(false);
        s.setTextZoom(100);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);

        web.setBackgroundColor(Color.parseColor("#FAF8F3"));
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return false;
            }
        });

        // <input type="file">：图片 → 相册/相机；文件 → 文件管理器
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view,
                                             ValueCallback<Uri[]> callback,
                                             FileChooserParams params) {
                if (fileCallback != null) {
                    fileCallback.onReceiveValue(null);
                }
                fileCallback = callback;
                try {
                    String accept = acceptsOf(params);
                    boolean imageOnly = accept.contains("image/")
                            && !accept.contains("docx") && !accept.contains("pdf")
                            && !accept.contains("word") && !accept.contains("video/");
                    boolean wantCamera = params.isCaptureEnabled() && imageOnly;

                    if (wantCamera) {
                        return startCamera();
                    }

                    Intent intent = new Intent(imageOnly ? Intent.ACTION_PICK : Intent.ACTION_GET_CONTENT);
                    if (imageOnly) {
                        intent.setType("image/*");
                    } else {
                        intent.addCategory(Intent.CATEGORY_OPENABLE);
                        intent.setType("*/*");
                        String[] mimes = mimesFor(accept);
                        if (mimes.length > 0) intent.putExtra(Intent.EXTRA_MIME_TYPES, mimes);
                    }
                    if (params.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE) {
                        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                    }
                    startActivityForResult(Intent.createChooser(intent, imageOnly ? "选图片" : "选文件"), REQ_FILE);
                    return true;
                } catch (Exception e) {
                    fileCallback = null;
                    return false;
                }
            }
        });

        // 网页里的全屏时钟需要真实旋转屏幕；其他页面由网页请求锁回竖屏
        // 返回键：网页决定何时真正退出；只由网页调用 DSHShell.exit()，避免侧滑手势被系统回调误判
        web.addJavascriptInterface(new Object() {
            @JavascriptInterface
            public void exit() {
                runOnUiThread(() -> doExit());
            }
        }, "DSHShell");

        web.addJavascriptInterface(new Object() {
            @JavascriptInterface
            public void setPortrait() {
                runOnUiThread(() -> setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT));
            }

            @JavascriptInterface
            public void setLandscape() {
                runOnUiThread(() -> setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE));
            }

            @JavascriptInterface
            public void followSystem() {
                runOnUiThread(() -> setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR));
            }
        }, "DSHOrientation");

        web.loadUrl("file:///android_asset/index.html");
        setContentView(web);
    }

    private String acceptsOf(WebChromeClient.FileChooserParams params) {
        StringBuilder all = new StringBuilder();
        String[] accepts = params.getAcceptTypes();
        if (accepts != null) {
            for (String a : accepts) {
                if (a != null && a.length() > 0) all.append(a).append(",");
            }
        }
        return all.toString().toLowerCase();
    }

    /** 起系统相机，照片写进 App 自己的目录，回来再把 content:// 交给网页 */
    private boolean startCamera() {
        try {
            java.io.File photo = SimpleFileProvider.newPhotoFile(this);
            cameraUri = SimpleFileProvider.uriFor(this, photo);
            Intent cam = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            cam.putExtra(MediaStore.EXTRA_OUTPUT, cameraUri);
            cam.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            if (cam.resolveActivity(getPackageManager()) == null) {
                fileCallback = null;
                return false;
            }
            startActivityForResult(cam, REQ_CAMERA);
            return true;
        } catch (Exception e) {
            fileCallback = null;
            cameraUri = null;
            return false;
        }
    }

    private String[] mimesFor(String accept) {
        java.util.ArrayList<String> out = new java.util.ArrayList<>();
        for (String p : accept.split(",")) {
            String a = p.trim();
            if (a.length() == 0) continue;
            if (a.contains("/")) {
                if (!out.contains(a)) out.add(a);
            } else if (a.equals(".docx")) {
                addOnce(out, "application/vnd.openxmlformats-officedocument.wordprocessingml.document");
            } else if (a.equals(".doc")) {
                addOnce(out, "application/msword");
            } else if (a.equals(".pdf")) {
                addOnce(out, "application/pdf");
            } else if (a.equals(".xlsx")) {
                addOnce(out, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            } else if (a.equals(".xls")) {
                addOnce(out, "application/vnd.ms-excel");
            } else if (a.equals(".txt")) {
                addOnce(out, "text/plain");
            } else if (a.equals(".png")) {
                addOnce(out, "image/png");
            } else if (a.equals(".jpg") || a.equals(".jpeg")) {
                addOnce(out, "image/jpeg");
            }
        }
        return out.toArray(new String[0]);
    }

    private void addOnce(java.util.List<String> list, String v) {
        if (!list.contains(v)) list.add(v);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQ_CAMERA) {
            if (fileCallback != null) {
                Uri[] results = null;
                if (resultCode == RESULT_OK && cameraUri != null) {
                    results = new Uri[]{ cameraUri };
                }
                fileCallback.onReceiveValue(results);
                fileCallback = null;
            }
            cameraUri = null;
            return;
        }
        if (requestCode == REQ_FILE) {
            if (fileCallback == null) return;
            Uri[] results = null;
            if (resultCode == RESULT_OK && data != null) {
                if (data.getClipData() != null) {
                    int n = data.getClipData().getItemCount();
                    results = new Uri[n];
                    for (int i = 0; i < n; i++) {
                        results[i] = data.getClipData().getItemAt(i).getUri();
                    }
                } else if (data.getData() != null) {
                    results = new Uri[]{ data.getData() };
                }
            }
            fileCallback.onReceiveValue(results);
            fileCallback = null;
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    @Override
    public void onBackPressed() {
        if (web == null) {
            super.onBackPressed();
            return;
        }
        // 交给网页处理：关弹层 / 回上一页 / 双击返回退出。
        // 不根据 evaluateJavascript 的返回值直接退出：侧滑手势可能重复派发，
        // 真正退出只走网页调用的 DSHShell.exit()。
        web.evaluateJavascript("(window.__appBack ? window.__appBack() : true)", value -> {});
    }

    /** 真正退出（网页已经连划两次并提示过） */
    private void doExit() {
        super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        if (web != null) {
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }
}
