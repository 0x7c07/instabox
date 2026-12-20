package sh.instabox.app.ui

import android.app.Activity
import android.app.DownloadManager
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.os.Message
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

const val AGENTS_ANYWHERE_URL = "https://v3.agents-anywhere.com"

private val IN_WEBVIEW_SCHEMES = setOf("http", "https", "about", "data", "blob", "javascript")

private class WebViewHolder {
    var webView: WebView? = null
    var fileChooserCallback: ValueCallback<Array<Uri>>? = null
}

private fun destroyWebView(holder: WebViewHolder) {
    holder.fileChooserCallback?.onReceiveValue(null)
    holder.fileChooserCallback = null
    val webView = holder.webView ?: return
    holder.webView = null
    (webView.parent as? ViewGroup)?.removeView(webView)
    webView.stopLoading()
    webView.destroy()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentsAnywhereScreen(onBack: () -> Unit) {
    val holder = remember { WebViewHolder() }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var webViewGeneration by remember { mutableStateOf(0) }
    var currentHost by remember {
        mutableStateOf(Uri.parse(AGENTS_ANYWHERE_URL).host.orEmpty())
    }

    val fileChooserLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val callback = holder.fileChooserCallback
        holder.fileChooserCallback = null
        val uris: Array<Uri>? = if (result.resultCode != Activity.RESULT_OK) {
            null
        } else {
            val data = result.data
            val clip = data?.clipData
            if (clip != null && clip.itemCount > 0) {
                Array(clip.itemCount) { index -> clip.getItemAt(index).uri }
            } else {
                data?.data?.let { arrayOf(it) }
            }
        }
        callback?.onReceiveValue(uris)
    }

    val updateHost: (String?) -> Unit = { url ->
        url?.let { Uri.parse(it).host }
            ?.takeIf { it.isNotBlank() }
            ?.let { currentHost = it }
    }

    val goBackOrExit: () -> Unit = {
        val webView = holder.webView
        if (webView != null && webView.canGoBack()) {
            webView.goBack()
        } else {
            onBack()
        }
    }

    val reload: () -> Unit = {
        error = null
        loading = true
        val webView = holder.webView
        if (webView != null) {
            webView.reload()
        } else {
            webViewGeneration += 1
        }
    }

    BackHandler(onBack = goBackOrExit)

    DisposableEffect(Unit) {
        onDispose { destroyWebView(holder) }
    }

    val officialHost = currentHost == "agents-anywhere.com" ||
        currentHost.endsWith(".agents-anywhere.com")

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    TextButton(onClick = goBackOrExit) { Text("返回") }
                },
                title = {
                    Column {
                        Text("Agents Anywhere")
                        Text(
                            text = currentHost.ifBlank { "v3.agents-anywhere.com" },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (officialHost) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.error
                            },
                        )
                    }
                },
                actions = {
                    TextButton(onClick = reload) {
                        Text("刷新")
                    }
                },
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            key(webViewGeneration) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            val view = this
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                databaseEnabled = true
                                mediaPlaybackRequiresUserGesture = false
                                javaScriptCanOpenWindowsAutomatically = true
                                setSupportMultipleWindows(true)
                                cacheMode = WebSettings.LOAD_DEFAULT
                                userAgentString = "$userAgentString InstaboxAndroid/1.0"
                            }
                            CookieManager.getInstance().apply {
                                setAcceptCookie(true)
                                setAcceptThirdPartyCookies(view, true)
                            }
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                ): Boolean {
                                    // Subframe navigations (data:, blob:, about:blank) stay in the WebView.
                                    if (request == null || !request.isForMainFrame) return false
                                    val uri: Uri = request.url
                                    val scheme = uri.scheme?.lowercase()
                                    if (scheme in IN_WEBVIEW_SCHEMES) return false
                                    runCatching {
                                        ctx.startActivity(
                                            Intent(Intent.ACTION_VIEW, uri)
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                        )
                                    }
                                    return true
                                }

                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    loading = true
                                    error = null
                                    updateHost(url)
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    loading = false
                                    updateHost(url)
                                }

                                override fun doUpdateVisitedHistory(
                                    view: WebView?,
                                    url: String?,
                                    isReload: Boolean,
                                ) {
                                    updateHost(url)
                                }

                                override fun onReceivedError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    webError: WebResourceError?,
                                ) {
                                    if (request?.isForMainFrame == true) {
                                        loading = false
                                        error = webError?.description?.toString()
                                            ?.takeIf { it.isNotBlank() }
                                            ?: "页面加载失败"
                                    }
                                }

                                override fun onReceivedHttpError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    errorResponse: WebResourceResponse?,
                                ) {
                                    if (request?.isForMainFrame == true) {
                                        val status = errorResponse?.statusCode ?: return
                                        if (status >= 400) {
                                            loading = false
                                            val reason = errorResponse.reasonPhrase
                                                ?.takeIf { it.isNotBlank() }
                                            error = if (reason != null) "HTTP $status · $reason" else "HTTP $status"
                                        }
                                    }
                                }

                                override fun onRenderProcessGone(
                                    view: WebView?,
                                    detail: RenderProcessGoneDetail?,
                                ): Boolean {
                                    destroyWebView(holder)
                                    loading = false
                                    error = "页面渲染进程异常退出，请重试"
                                    return true
                                }
                            }
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    if (newProgress >= 100) {
                                        loading = false
                                    } else if (error == null) {
                                        loading = true
                                    }
                                }

                                override fun onShowFileChooser(
                                    webView: WebView?,
                                    filePathCallback: ValueCallback<Array<Uri>>?,
                                    fileChooserParams: WebChromeClient.FileChooserParams?,
                                ): Boolean {
                                    holder.fileChooserCallback?.onReceiveValue(null)
                                    holder.fileChooserCallback = filePathCallback
                                    return try {
                                        val intent = fileChooserParams?.createIntent()
                                            ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                                                addCategory(Intent.CATEGORY_OPENABLE)
                                                type = "*/*"
                                            }
                                        fileChooserLauncher.launch(intent)
                                        true
                                    } catch (_: Exception) {
                                        holder.fileChooserCallback = null
                                        filePathCallback?.onReceiveValue(null)
                                        false
                                    }
                                }

                                override fun onCreateWindow(
                                    view: WebView?,
                                    isDialog: Boolean,
                                    isUserGesture: Boolean,
                                    resultMsg: Message?,
                                ): Boolean {
                                    val transport = resultMsg?.obj as? WebView.WebViewTransport
                                        ?: return false
                                    val popup = WebView(view?.context ?: return false)
                                    popup.webViewClient = object : WebViewClient() {
                                        private var handled = false

                                        private fun forward(target: String?) {
                                            if (handled) return
                                            if (target.isNullOrBlank() || target == "about:blank") return
                                            handled = true
                                            popup.stopLoading()
                                            popup.post { popup.destroy() }
                                            val scheme = Uri.parse(target).scheme?.lowercase()
                                            if (scheme == "http" || scheme == "https") {
                                                view?.loadUrl(target)
                                            }
                                        }

                                        override fun shouldOverrideUrlLoading(
                                            v: WebView?,
                                            request: WebResourceRequest?,
                                        ): Boolean {
                                            forward(request?.url?.toString())
                                            return true
                                        }

                                        override fun onPageStarted(
                                            v: WebView?,
                                            url: String?,
                                            favicon: Bitmap?,
                                        ) {
                                            forward(url)
                                        }
                                    }
                                    transport.webView = popup
                                    resultMsg.sendToTarget()
                                    return true
                                }
                            }
                            setDownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
                                val uri = Uri.parse(url)
                                if (uri.scheme == "http" || uri.scheme == "https") {
                                    runCatching {
                                        val filename = URLUtil.guessFileName(
                                            url,
                                            contentDisposition,
                                            mimetype,
                                        ).replace('/', '_').replace('\\', '_')
                                        val request = DownloadManager.Request(uri)
                                            .setTitle(filename)
                                            .setNotificationVisibility(
                                                DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED,
                                            )
                                            .setDestinationInExternalFilesDir(
                                                ctx,
                                                Environment.DIRECTORY_DOWNLOADS,
                                                filename,
                                            )
                                            .addRequestHeader("User-Agent", userAgent)
                                        if (!mimetype.isNullOrBlank()) {
                                            request.setMimeType(mimetype)
                                        }
                                        CookieManager.getInstance().getCookie(url)
                                            ?.takeIf { it.isNotBlank() }
                                            ?.let { cookie ->
                                                request.addRequestHeader("Cookie", cookie)
                                            }
                                        ctx.getSystemService(DownloadManager::class.java)
                                            ?.enqueue(request)
                                    }
                                }
                            }
                            holder.webView = this
                            loadUrl(AGENTS_ANYWHERE_URL)
                        }
                    },
                )
            }

            if (loading) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                )
            }

            error?.let { message ->
                Surface(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "无法加载 Agents Anywhere",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 8.dp, bottom = 12.dp),
                        )
                        Button(onClick = reload) {
                            Text("重试")
                        }
                    }
                }
            }
        }
    }
}
