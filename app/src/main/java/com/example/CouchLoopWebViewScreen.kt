package com.example

import android.annotation.SuppressLint
import android.app.Activity
import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Environment
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.theme.LogoBackground
import com.example.ui.theme.LogoOnBackground
import kotlinx.coroutines.launch

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun CouchLoopWebViewScreen(
  modifier: Modifier = Modifier,
  viewModel: WebViewViewModel = viewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }

  var webViewRef by remember { mutableStateOf<WebView?>(null) }
  var fileUploadCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }

  val fileChooserLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
      val uris =
        if (result.resultCode == Activity.RESULT_OK) {
          WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
        } else {
          null
        }
      fileUploadCallback?.onReceiveValue(uris)
      fileUploadCallback = null
    }

  BackHandler(enabled = uiState.canGoBack) { webViewRef?.goBack() }

  DisposableEffect(Unit) {
    onDispose {
      fileUploadCallback?.onReceiveValue(null)
      fileUploadCallback = null
      webViewRef?.destroy()
      webViewRef = null
    }
  }

  fun openInExternalBrowser(url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
    try {
      context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
      scope.launch {
        snackbarHostState.showSnackbar(context.getString(R.string.external_app_error))
      }
    }
  }

  fun retryCurrentPage() {
    val targetUrl = uiState.error?.failedUrl ?: uiState.currentUrl
    viewModel.clearError()
    val wv = webViewRef
    if (wv != null) {
      if (wv.url == targetUrl && targetUrl != "about:blank") {
        wv.reload()
      } else {
        wv.loadUrl(targetUrl)
      }
    }
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = LogoBackground,
    contentWindowInsets = WindowInsets.safeDrawing,
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
  ) { innerPadding ->
    Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      AndroidView(
        modifier = Modifier.fillMaxSize().testTag("couchloop_webview"),
        factory = { ctx ->
          WebView(ctx).apply {
            layoutParams =
              ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
              )

            val cookieManager = CookieManager.getInstance()
            cookieManager.setAcceptCookie(true)
            cookieManager.setAcceptThirdPartyCookies(this, true)

            settings.apply {
              javaScriptEnabled = true
              domStorageEnabled = true
              databaseEnabled = true
              loadsImagesAutomatically = true
              useWideViewPort = true
              loadWithOverviewMode = true
              setSupportZoom(true)
              builtInZoomControls = true
              displayZoomControls = false
              mediaPlaybackRequiresUserGesture = false
              allowFileAccess = false
              allowContentAccess = true
              mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
              javaScriptCanOpenWindowsAutomatically = true
              setSupportMultipleWindows(false)
            }

            webViewClient =
              object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                  view: WebView?,
                  request: WebResourceRequest?,
                ): Boolean {
                  val uri = request?.url ?: return false
                  val scheme = uri.scheme?.lowercase() ?: return false
                  return if (scheme == "http" || scheme == "https") {
                    false
                  } else {
                    try {
                      ctx.startActivity(Intent(Intent.ACTION_VIEW, uri))
                    } catch (_: ActivityNotFoundException) {
                      scope.launch {
                        snackbarHostState.showSnackbar(ctx.getString(R.string.external_app_error))
                      }
                    }
                    true
                  }
                }

                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                  super.onPageStarted(view, url, favicon)
                  viewModel.onPageStarted(
                    url = url,
                    canGoBack = view?.canGoBack() == true,
                    canGoForward = view?.canGoForward() == true,
                  )
                }

                override fun onPageCommitVisible(view: WebView?, url: String?) {
                  super.onPageCommitVisible(view, url)
                  if (!url.isNullOrBlank() && url != "about:blank" && isNetworkAvailable(ctx)) {
                    viewModel.onFirstVisualCommit()
                  }
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                  super.onPageFinished(view, url)
                  viewModel.onPageFinished(
                    url = url,
                    canGoBack = view?.canGoBack() == true,
                    canGoForward = view?.canGoForward() == true,
                  )
                }

                override fun onReceivedError(
                  view: WebView?,
                  request: WebResourceRequest?,
                  error: WebResourceError?,
                ) {
                  super.onReceivedError(view, request, error)
                  if (request?.isForMainFrame == true) {
                    val offline = !isNetworkAvailable(ctx)
                    val description =
                      error?.description?.toString()?.takeIf { it.isNotBlank() }
                        ?: ctx.getString(R.string.error_message_generic)
                    viewModel.onMainFrameError(
                      failedUrl = request.url?.toString() ?: uiState.currentUrl,
                      description = description,
                      isOffline = offline,
                    )
                  }
                }
              }

            webChromeClient =
              object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                  super.onProgressChanged(view, newProgress)
                  viewModel.onProgressChanged(newProgress)
                }

                override fun onReceivedTitle(view: WebView?, title: String?) {
                  super.onReceivedTitle(view, title)
                  viewModel.onReceivedTitle(title)
                }

                override fun onShowFileChooser(
                  webView: WebView?,
                  filePathCallback: ValueCallback<Array<Uri>>?,
                  fileChooserParams: FileChooserParams?,
                ): Boolean {
                  fileUploadCallback?.onReceiveValue(null)
                  fileUploadCallback = filePathCallback
                  val chooserIntent =
                    fileChooserParams?.createIntent()
                      ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "*/*"
                      }
                  return try {
                    fileChooserLauncher.launch(chooserIntent)
                    true
                  } catch (_: ActivityNotFoundException) {
                    fileUploadCallback?.onReceiveValue(null)
                    fileUploadCallback = null
                    false
                  }
                }
              }

            setDownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
              try {
                val fileName = URLUtil.guessFileName(url, contentDisposition, mimetype)
                val request =
                  DownloadManager.Request(Uri.parse(url)).apply {
                    setMimeType(mimetype)
                    addRequestHeader("User-Agent", userAgent)
                    addRequestHeader("Cookie", CookieManager.getInstance().getCookie(url))
                    setTitle(fileName)
                    setNotificationVisibility(
                      DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
                    )
                    setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                  }
                val downloadManager =
                  ctx.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                downloadManager.enqueue(request)
                scope.launch {
                  snackbarHostState.showSnackbar(
                    ctx.getString(R.string.download_started, fileName)
                  )
                }
              } catch (_: Exception) {
                scope.launch {
                  snackbarHostState.showSnackbar(ctx.getString(R.string.download_failed))
                }
              }
            }

            webViewRef = this
            loadUrl(uiState.homeUrl)
          }
        },
      )

      AnimatedVisibility(
        visible = uiState.hasCompletedInitialLoad && uiState.isLoading && uiState.error == null,
        enter = fadeIn(tween(150)),
        exit = fadeOut(tween(220)),
        modifier = Modifier.align(Alignment.TopCenter),
      ) {
        val animatedProgress by
          animateFloatAsState(
            targetValue = (uiState.progress / 100f).coerceIn(0f, 1f),
            animationSpec = tween(durationMillis = 180),
            label = "top_progress",
          )
        if (uiState.progress in 1..99) {
          LinearProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier.fillMaxWidth().height(3.dp).testTag("loading_progress_bar"),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
          )
        } else {
          LinearProgressIndicator(
            modifier = Modifier.fillMaxWidth().height(3.dp).testTag("loading_progress_bar"),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
          )
        }
      }

      AnimatedVisibility(
        visible = !uiState.hasCompletedInitialLoad && uiState.error == null,
        enter = fadeIn(tween(150)),
        exit = fadeOut(tween(260)),
        modifier = Modifier.fillMaxSize(),
      ) {
        CouchLoopLaunchOverlay(progress = uiState.progress)
      }

      AnimatedVisibility(
        visible = uiState.error != null,
        enter = fadeIn(tween(200)),
        exit = fadeOut(tween(200)),
        modifier = Modifier.fillMaxSize(),
      ) {
        val currentError = uiState.error
        if (currentError != null) {
          WebViewErrorOverlay(
            error = currentError,
            onRetry = ::retryCurrentPage,
            onOpenExternal = { openInExternalBrowser(currentError.failedUrl) },
          )
        }
      }
    }
  }
}

@Composable
private fun CouchLoopLaunchOverlay(progress: Int) {
  val animatedProgress by
    animateFloatAsState(
      targetValue = (progress / 100f).coerceIn(0.22f, 1f),
      animationSpec = tween(durationMillis = 280),
      label = "launch_progress",
    )

  Surface(
    modifier = Modifier.fillMaxSize().testTag("launch_overlay"),
    color = LogoBackground,
  ) {
    Box(
      modifier = Modifier.fillMaxSize().padding(32.dp),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(28.dp),
      ) {
        Image(
          painter = painterResource(id = R.drawable.couchloop_launcher_icon),
          contentDescription = stringResource(R.string.app_name),
          contentScale = ContentScale.Fit,
          modifier = Modifier.size(120.dp),
        )

        SquigglyLinearProgressIndicator(
          progress = animatedProgress,
          modifier = Modifier.width(200.dp).testTag("launch_squiggly_progress"),
          activeColor = LogoOnBackground,
          trackColor = LogoOnBackground.copy(alpha = 0.28f),
        )
      }
    }
  }
}

@Composable
private fun WebViewErrorOverlay(
  error: WebViewError,
  onRetry: () -> Unit,
  onOpenExternal: () -> Unit,
) {
  Surface(
    modifier = Modifier.fillMaxSize().testTag("error_overlay"),
    color = LogoBackground,
  ) {
    Box(
      modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(32.dp),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Icon(
          imageVector = if (error.isOffline) Icons.Rounded.WifiOff else Icons.Rounded.CloudOff,
          contentDescription = null,
          tint = LogoOnBackground.copy(alpha = 0.9f),
          modifier = Modifier.size(48.dp),
        )

        Spacer(modifier = Modifier.height(20.dp))

        Text(
          text =
            stringResource(
              if (error.isOffline) R.string.offline_title else R.string.error_title
            ),
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Medium,
          color = LogoOnBackground,
          textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
          text =
            if (error.isOffline) {
              stringResource(R.string.offline_message)
            } else {
              error.description
            },
          style = MaterialTheme.typography.bodyMedium,
          color = LogoOnBackground.copy(alpha = 0.72f),
          textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(28.dp))

        Button(
          onClick = onRetry,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = LogoOnBackground,
              contentColor = LogoBackground,
            ),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("retry_button"),
        ) {
          Text(
            text = stringResource(R.string.retry_button),
            style = MaterialTheme.typography.labelLarge,
          )
        }

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedButton(
          onClick = onOpenExternal,
          colors = ButtonDefaults.outlinedButtonColors(contentColor = LogoOnBackground),
          border = BorderStroke(1.dp, LogoOnBackground.copy(alpha = 0.35f)),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_browser_error_button"),
        ) {
          Text(
            text = stringResource(R.string.open_browser_button),
            style = MaterialTheme.typography.labelLarge,
          )
        }
      }
    }
  }
}

private fun isNetworkAvailable(context: Context): Boolean {
  val connectivityManager =
    context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
  val network = connectivityManager.activeNetwork ?: return false
  val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
  return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}
