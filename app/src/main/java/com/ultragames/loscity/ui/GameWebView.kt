package com.ultragames.loscity.ui

import android.annotation.SuppressLint
import android.graphics.Color
import android.net.Uri
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.webkit.WebViewAssetLoader
import com.ultragames.loscity.BuildConfig
import com.ultragames.loscity.bridge.LosCityNativeBridge
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets

private const val LOCAL_HOST = "appassets.androidplatform.net"
private const val ENTRY_URL = "https://$LOCAL_HOST/assets/www/index.html"
private const val TAG = "LosCityWebView"

private val OFFLINE_TTS_SHIM_JS = """
    (function() {
      if (window.__losCityNativeShimInstalled) return;
      window.__losCityNativeShimInstalled = true;
      var nativeBridge = window.LosCityNative;
      if (!nativeBridge) return;
      if (!window.speechSynthesis) {
        window.speechSynthesis = {
          speaking: false,
          pending: false,
          paused: false,
          getVoices: function() { return []; },
          cancel: function() { try { nativeBridge.stopVoice(); } catch (e) {} },
          pause: function() {},
          resume: function() {},
          speak: function(u) {
            try {
              var text = (u && u.text) ? String(u.text) : '';
              var pitch = (u && typeof u.pitch === 'number') ? u.pitch : 1.0;
              var rate = (u && typeof u.rate === 'number') ? u.rate : 1.0;
              nativeBridge.speakVoice(text, pitch, rate);
              if (u && typeof u.onend === 'function') {
                setTimeout(u.onend, Math.max(450, text.length * 60));
              }
            } catch (e) {}
          }
        };
      } else {
        var origSpeak = window.speechSynthesis.speak.bind(window.speechSynthesis);
        var origCancel = window.speechSynthesis.cancel.bind(window.speechSynthesis);
        window.speechSynthesis.speak = function(u) {
          try {
            if (nativeBridge.isTtsAvailable()) {
              var text = (u && u.text) ? String(u.text) : '';
              var pitch = (u && typeof u.pitch === 'number') ? u.pitch : 1.0;
              var rate = (u && typeof u.rate === 'number') ? u.rate : 1.0;
              if (nativeBridge.speakVoice(text, pitch, rate)) {
                if (u && typeof u.onend === 'function') {
                  setTimeout(u.onend, Math.max(450, text.length * 60));
                }
                return;
              }
            }
          } catch (e) {}
          origSpeak(u);
        };
        window.speechSynthesis.cancel = function() {
          try { nativeBridge.stopVoice(); } catch (e) {}
          try { origCancel(); } catch (e) {}
        };
      }
      document.addEventListener('click', function(ev) {
        try {
          var target = ev.target && ev.target.closest ? ev.target.closest('button, a') : null;
          if (!target) return;
          var label = (target.textContent || '').replace(/\s+/g, ' ').trim().toLowerCase();
          if (label === 'android apk' || label === 'download apk') {
            ev.preventDefault();
            ev.stopPropagation();
            nativeBridge.openApkShare();
          }
        } catch (e) {}
      }, true);
    })();
""".trimIndent()

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun GameWebView(
    reloadNonce: Int,
    nativeBridge: LosCityNativeBridge,
    onProgressChanged: (Int) -> Unit,
    onPageFinished: () -> Unit,
    onLoadError: (String) -> Unit,
    onWebViewCreated: (WebView) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val assetLoader = remember(context) {
        WebViewAssetLoader.Builder()
            .setDomain(LOCAL_HOST)
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(context))
            .build()
    }

    val webView = remember(context) {
        WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor("#070b14"))
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER

            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                mediaPlaybackRequiresUserGesture = false
                allowFileAccess = false
                allowContentAccess = false
                cacheMode = WebSettings.LOAD_DEFAULT
                builtInZoomControls = false
                displayZoomControls = false
                setSupportZoom(false)
                useWideViewPort = true
                loadWithOverviewMode = true
                userAgentString = "$userAgentString LosCityAndroid/1.0.1"
            }

            addJavascriptInterface(nativeBridge, LosCityNativeBridge.JS_OBJECT_NAME)

            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView,
                    request: WebResourceRequest
                ): WebResourceResponse? {
                    val url = request.url
                    if (LOCAL_HOST == url.host) {
                        val path = url.path
                        if (path != null && path.startsWith("/api/")) {
                            return WebResourceResponse(
                                "application/json",
                                "UTF-8",
                                404,
                                "Offline",
                                null,
                                ByteArrayInputStream(
                                    "{\"offline\":true}".toByteArray(StandardCharsets.UTF_8)
                                )
                            )
                        }
                        val resolvedUri = when {
                            path.isNullOrEmpty() || path == "/" -> Uri.parse(ENTRY_URL)
                            !path.startsWith("/assets/www/") -> {
                                val normalized = if (path.startsWith("/")) path else "/$path"
                                Uri.parse("https://$LOCAL_HOST/assets/www$normalized")
                            }
                            else -> url
                        }
                        return assetLoader.shouldInterceptRequest(resolvedUri)
                    }
                    return super.shouldInterceptRequest(view, request)
                }

                override fun shouldOverrideUrlLoading(
                    view: WebView,
                    request: WebResourceRequest
                ): Boolean {
                    return request.url.host != LOCAL_HOST
                }

                override fun onPageFinished(view: WebView, url: String?) {
                    super.onPageFinished(view, url)
                    view.evaluateJavascript(OFFLINE_TTS_SHIM_JS, null)
                    onPageFinished()
                }

                override fun onReceivedError(
                    view: WebView,
                    request: WebResourceRequest,
                    error: WebResourceError
                ) {
                    super.onReceivedError(view, request, error)
                    if (request.isForMainFrame) {
                        onLoadError(error.description?.toString() ?: "Failed to load game assets")
                    }
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    super.onProgressChanged(view, newProgress)
                    onProgressChanged(newProgress)
                }

                override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                    if (BuildConfig.DEBUG && consoleMessage != null) {
                        Log.d(
                            TAG,
                            "${consoleMessage.messageLevel()}: ${consoleMessage.message()}"
                        )
                    }
                    return super.onConsoleMessage(consoleMessage)
                }
            }

            onWebViewCreated(this)
            loadUrl(ENTRY_URL)
        }
    }

    DisposableEffect(reloadNonce) {
        if (reloadNonce > 0) {
            webView.loadUrl(ENTRY_URL)
        }
        onDispose { }
    }

    DisposableEffect(lifecycleOwner, webView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    webView.onResume()
                    webView.resumeTimers()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    nativeBridge.stopVoice()
                    webView.pauseTimers()
                    webView.onPause()
                }
                Lifecycle.Event.ON_DESTROY -> {
                    webView.destroy()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    AndroidView(
        factory = { webView },
        modifier = modifier
    )
}
