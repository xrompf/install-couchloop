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
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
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
    contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    bottomBar = {
      WebViewNavigationBar(
        canGoBack = uiState.canGoBack,
        canGoForward = uiState.canGoForward,
        isLoading = uiState.isLoading,
        onBack = { webViewRef?.goBack() },
        onForward = { webViewRef?.goForward() },
        onHome = {
          viewModel.clearError()
          webViewRef?.loadUrl(uiState.homeUrl)
        },
        onRefreshOrStop = {
          val wv = webViewRef ?: return@WebViewNavigationBar
          if (uiState.isLoading) {
            wv.stopLoading()
          } else {
            retryCurrentPage()
          }
        },
        onOpenExternal = { openInExternalBrowser(uiState.currentUrl) },
      )
    },
  ) { innerPadding ->
    Box(
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .imePadding()
    ) {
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
        visible = uiState.isLoading && uiState.error == null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.TopCenter),
      ) {
        if (uiState.progress in 1..99) {
          LinearProgressIndicator(
            progress = { uiState.progress / 100f },
            modifier = Modifier.fillMaxWidth().height(3.dp).testTag("loading_progress_bar"),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
          )
        } else {
          LinearProgressIndicator(
            modifier = Modifier.fillMaxWidth().height(3.dp).testTag("loading_progress_bar"),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
          )
        }
      }

      AnimatedVisibility(
        visible = uiState.error != null,
        enter = fadeIn(),
        exit = fadeOut(),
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
private fun WebViewNavigationBar(
  canGoBack: Boolean,
  canGoForward: Boolean,
  isLoading: Boolean,
  onBack: () -> Unit,
  onForward: () -> Unit,
  onHome: () -> Unit,
  onRefreshOrStop: () -> Unit,
  onOpenExternal: () -> Unit,
) {
  Surface(
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 2.dp,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .windowInsetsPadding(
            WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
          )
    ) {
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
      Row(
        modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = onBack,
          enabled = canGoBack,
          modifier = Modifier.testTag("nav_back_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = stringResource(R.string.nav_back),
          )
        }

        IconButton(
          onClick = onForward,
          enabled = canGoForward,
          modifier = Modifier.testTag("nav_forward_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
            contentDescription = stringResource(R.string.nav_forward),
          )
        }

        IconButton(
          onClick = onHome,
          modifier = Modifier.testTag("nav_home_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Home,
            contentDescription = stringResource(R.string.nav_home),
          )
        }

        IconButton(
          onClick = onRefreshOrStop,
          modifier = Modifier.testTag("nav_refresh_button"),
        ) {
          Icon(
            imageVector = if (isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
            contentDescription = stringResource(R.string.nav_refresh),
          )
        }

        IconButton(
          onClick = onOpenExternal,
          modifier = Modifier.testTag("nav_open_browser_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
            contentDescription = stringResource(R.string.nav_open_external),
          )
        }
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
    modifier = Modifier.fillMaxSize(),
    color = MaterialTheme.colorScheme.background,
  ) {
    Box(
      modifier = Modifier.fillMaxSize().padding(24.dp),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        modifier = Modifier.widthIn(max = 420.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Surface(
          shape = MaterialTheme.shapes.extraLarge,
          color = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.size(72.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = if (error.isOffline) Icons.Rounded.WifiOff else Icons.Rounded.CloudOff,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.size(36.dp),
            )
          }
        }

        Text(
          text =
            stringResource(
              if (error.isOffline) R.string.offline_title else R.string.error_title
            ),
          style = MaterialTheme.typography.headlineSmall,
          color = MaterialTheme.colorScheme.onBackground,
          textAlign = TextAlign.Center,
        )

        Text(
          text =
            if (error.isOffline) {
              stringResource(R.string.offline_message)
            } else {
              error.description
            },
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(8.dp))

        Button(
          onClick = onRetry,
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("retry_button"),
        ) {
          Text(text = stringResource(R.string.retry_button))
        }

        OutlinedButton(
          onClick = onOpenExternal,
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_browser_error_button"),
        ) {
          Text(text = stringResource(R.string.open_browser_button))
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
