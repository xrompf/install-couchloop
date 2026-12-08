import SwiftUI
import WebKit

private let logoBackgroundColor = Color(red: 54.0 / 255.0, green: 54.0 / 255.0, blue: 54.0 / 255.0)
private let homeURL = URL(string: "https://couchloop.co.uk")!

struct ContentView: View {
  @State private var estimatedProgress: Double = 0.22
  @State private var hasLoadedFirstPage = false
  @State private var errorMessage: String? = nil
  @State private var reloadTrigger = UUID()

  var body: some View {
    ZStack {
      logoBackgroundColor.ignoresSafeArea()

      CouchLoopWebView(
        url: homeURL,
        reloadTrigger: reloadTrigger,
        onProgressChanged: { progress in
          estimatedProgress = max(0.22, progress)
        },
        onPageReady: {
          if errorMessage == nil {
            withAnimation(.easeOut(duration: 0.28)) {
              hasLoadedFirstPage = true
            }
          }
        },
        onError: { message in
          withAnimation(.easeInOut(duration: 0.2)) {
            errorMessage = message
          }
        }
      )
      .ignoresSafeArea(edges: .bottom)

      if !hasLoadedFirstPage && errorMessage == nil {
        VStack(spacing: 28) {
          Image("LaunchLogo")
            .resizable()
            .scaledToFit()
            .frame(width: 120, height: 120)

          SquigglyProgressView(progress: estimatedProgress)
            .frame(width: 200, height: 18)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(logoBackgroundColor.ignoresSafeArea())
        .transition(.opacity)
      }

      if let errorMessage {
        OfflineView(
          message: errorMessage,
          onRetry: {
            self.errorMessage = nil
            self.estimatedProgress = 0.22
            self.reloadTrigger = UUID()
          },
          onOpenSafari: {
            UIApplication.shared.open(homeURL)
          }
        )
        .transition(.opacity)
      }
    }
    .preferredColorScheme(.dark)
  }
}

private struct OfflineView: View {
  let message: String
  let onRetry: () -> Void
  let onOpenSafari: () -> Void

  var body: some View {
    VStack(spacing: 0) {
      Image(systemName: "wifi.slash")
        .font(.system(size: 44, weight: .regular))
        .foregroundColor(.white.opacity(0.9))
        .padding(.bottom, 20)

      Text("You're offline")
        .font(.title2.weight(.medium))
        .foregroundColor(.white)
        .padding(.bottom, 8)

      Text(message)
        .font(.subheadline)
        .foregroundColor(.white.opacity(0.72))
        .multilineTextAlignment(.center)
        .padding(.bottom, 28)

      Button(action: onRetry) {
        Text("Try Again")
          .font(.subheadline.weight(.semibold))
          .foregroundColor(logoBackgroundColor)
          .frame(maxWidth: .infinity)
          .frame(height: 48)
          .background(Color.white)
          .clipShape(Capsule())
      }
      .padding(.bottom, 12)

      Button(action: onOpenSafari) {
        Text("Open in Browser")
          .font(.subheadline.weight(.medium))
          .foregroundColor(.white)
          .frame(maxWidth: .infinity)
          .frame(height: 48)
          .overlay(
            Capsule()
              .stroke(Color.white.opacity(0.35), lineWidth: 1)
          )
      }
    }
    .padding(32)
    .frame(maxWidth: 360)
    .frame(maxWidth: .infinity, maxHeight: .infinity)
    .background(logoBackgroundColor.ignoresSafeArea())
  }
}

private struct SquigglyProgressView: View {
  let progress: Double

  var body: some View {
    TimelineView(.animation) { timeline in
      Canvas { context, size in
        let strokeWidth: CGFloat = 4
        let halfStroke = strokeWidth / 2
        let amplitude: CGFloat = 3.5
        let wavelength: CGFloat = 28
        let gap: CGFloat = 8
        let centerY = size.height / 2

        let startX = halfStroke
        let endX = max(startX, size.width - halfStroke)
        let totalSpan = max(0, endX - startX)
        let clamped = min(1, max(0, progress))
        let activeEndX = startX + totalSpan * clamped

        let elapsed = timeline.date.timeIntervalSinceReferenceDate
        let phase = CGFloat(elapsed * 2.0 * .pi / 0.9).truncatingRemainder(dividingBy: 2.0 * .pi)

        if activeEndX > startX {
          var wavePath = Path()
          let twoPiOverLambda = (2.0 * .pi) / wavelength
          wavePath.move(to: CGPoint(x: startX, y: centerY + amplitude * sin(-phase)))

          var x = startX + 2.5
          while x < activeEndX {
            let y = centerY + amplitude * sin((x - startX) * twoPiOverLambda - phase)
            wavePath.addLine(to: CGPoint(x: x, y: y))
            x += 2.5
          }
          let endY = centerY + amplitude * sin((activeEndX - startX) * twoPiOverLambda - phase)
          wavePath.addLine(to: CGPoint(x: activeEndX, y: endY))

          context.stroke(
            wavePath,
            with: .color(.white),
            style: StrokeStyle(lineWidth: strokeWidth, lineCap: .round, lineJoin: .round)
          )
        }

        let trackStartX = activeEndX > startX ? activeEndX + gap : startX
        if trackStartX < endX {
          var trackPath = Path()
          trackPath.move(to: CGPoint(x: trackStartX, y: centerY))
          trackPath.addLine(to: CGPoint(x: endX, y: centerY))
          context.stroke(
            trackPath,
            with: .color(.white.opacity(0.28)),
            style: StrokeStyle(lineWidth: strokeWidth, lineCap: .round)
          )
        }

        if clamped < 0.99 && totalSpan > strokeWidth {
          let dotRect = CGRect(
            x: endX - halfStroke,
            y: centerY - halfStroke,
            width: strokeWidth,
            height: strokeWidth
          )
          context.fill(Path(ellipseIn: dotRect), with: .color(.white))
        }
      }
    }
  }
}

private struct CouchLoopWebView: UIViewRepresentable {
  let url: URL
  let reloadTrigger: UUID
  let onProgressChanged: (Double) -> Void
  let onPageReady: () -> Void
  let onError: (String) -> Void

  func makeCoordinator() -> Coordinator {
    Coordinator(
      onProgressChanged: onProgressChanged,
      onPageReady: onPageReady,
      onError: onError
    )
  }

  func makeUIView(context: Context) -> WKWebView {
    let config = WKWebViewConfiguration()
    config.allowsInlineMediaPlayback = true

    let webView = WKWebView(frame: .zero, configuration: config)
    let bg = UIColor(red: 54.0 / 255.0, green: 54.0 / 255.0, blue: 54.0 / 255.0, alpha: 1.0)
    webView.isOpaque = false
    webView.backgroundColor = bg
    webView.scrollView.backgroundColor = bg
    webView.allowsBackForwardNavigationGestures = true
    webView.navigationDelegate = context.coordinator
    webView.uiDelegate = context.coordinator

    context.coordinator.observe(webView)
    context.coordinator.lastReloadTrigger = reloadTrigger
    webView.load(URLRequest(url: url))
    return webView
  }

  func updateUIView(_ webView: WKWebView, context: Context) {
    if context.coordinator.lastReloadTrigger != reloadTrigger {
      context.coordinator.lastReloadTrigger = reloadTrigger
      webView.load(URLRequest(url: url))
    }
  }

  final class Coordinator: NSObject, WKNavigationDelegate, WKUIDelegate {
    private let onProgressChanged: (Double) -> Void
    private let onPageReady: () -> Void
    private let onError: (String) -> Void
    private var progressObservation: NSKeyValueObservation?
    var lastReloadTrigger = UUID()

    init(
      onProgressChanged: @escaping (Double) -> Void,
      onPageReady: @escaping () -> Void,
      onError: @escaping (String) -> Void
    ) {
      self.onProgressChanged = onProgressChanged
      self.onPageReady = onPageReady
      self.onError = onError
    }

    func observe(_ webView: WKWebView) {
      progressObservation = webView.observe(\.estimatedProgress, options: .new) { [weak self] view, _ in
        DispatchQueue.main.async {
          self?.onProgressChanged(view.estimatedProgress)
        }
      }
    }

    deinit {
      progressObservation?.invalidate()
    }

    func webView(
      _ webView: WKWebView,
      decidePolicyFor navigationAction: WKNavigationAction,
      decisionHandler: @escaping (WKNavigationActionPolicy) -> Void
    ) {
      if let url = navigationAction.request.url,
         let scheme = url.scheme?.lowercased(),
         scheme != "http" && scheme != "https" {
        UIApplication.shared.open(url)
        decisionHandler(.cancel)
        return
      }
      decisionHandler(.allow)
    }

    func webView(
      _ webView: WKWebView,
      createWebViewWith configuration: WKWebViewConfiguration,
      for navigationAction: WKNavigationAction,
      windowFeatures: WKWindowFeatures
    ) -> WKWebView? {
      if navigationAction.targetFrame == nil {
        webView.load(navigationAction.request)
      }
      return nil
    }

    func webView(_ webView: WKWebView, didCommit navigation: WKNavigation!) {
      onPageReady()
    }

    func webView(_ webView: WKWebView, didFinish navigation: WKNavigation!) {
      onPageReady()
    }

    func webView(
      _ webView: WKWebView,
      didFailProvisionalNavigation navigation: WKNavigation!,
      withError error: Error
    ) {
      let nsError = error as NSError
      if nsError.domain == NSURLErrorDomain && nsError.code == NSURLErrorCancelled {
        return
      }
      onError("Check your Wi-Fi or mobile data connection, then try loading CouchLoop again.")
    }

    func webView(
      _ webView: WKWebView,
      didFail navigation: WKNavigation!,
      withError error: Error
    ) {
      let nsError = error as NSError
      if nsError.domain == NSURLErrorDomain && nsError.code == NSURLErrorCancelled {
        return
      }
      onError(error.localizedDescription)
    }
  }
}
