package com.happypuppy.rootbeerrush

import com.badlogic.gdx.backends.iosrobovm.IOSApplication
import com.badlogic.gdx.backends.iosrobovm.IOSApplicationConfiguration
import com.badlogic.gdx.graphics.glutils.HdpiMode
import com.happypuppy.rootbeerrush.ui.AppBuildInfo
import com.happypuppy.rootbeerrush.ui.SafeInsets
import org.robovm.apple.dispatch.DispatchQueue
import org.robovm.apple.foundation.NSAutoreleasePool
import org.robovm.apple.foundation.NSBundle
import org.robovm.apple.foundation.NSThread
import org.robovm.apple.foundation.NSURL
import org.robovm.apple.uikit.UIAccessibilityGlobals
import org.robovm.apple.uikit.UIApplication
import org.robovm.apple.uikit.UIApplicationOpenURLOptions
import org.robovm.apple.uikit.UIImpactFeedbackGenerator
import org.robovm.apple.uikit.UIImpactFeedbackStyle
import org.robovm.apple.uikit.UINotificationFeedbackGenerator
import org.robovm.apple.uikit.UINotificationFeedbackType
import org.robovm.objc.ObjCClass
import org.robovm.objc.block.VoidBooleanBlock

class IOSLauncher : IOSApplication.Delegate() {
    /** The libGDX application; [IOSSceneDelegate] attaches its window to the UIWindowScene. */
    internal var iosApplication: IOSApplication? = null
        private set

    private var game: RootBeerRushGdxGame? = null

    internal fun invalidateSafeInsets() {
        game?.invalidateSafeInsets()
    }

    private var lightImpact: UIImpactFeedbackGenerator? = null
    private var mediumImpact: UIImpactFeedbackGenerator? = null
    private var heavyImpact: UIImpactFeedbackGenerator? = null
    private var errorNotification: UINotificationFeedbackGenerator? = null

    override fun createApplication(): IOSApplication {
        val config = IOSApplicationConfiguration().apply {
            useAccelerometer = false
            useCompass = false
            useHaptics = false
            allowIpod = true
            statusBarVisible = false
            orientationPortrait = false
            orientationLandscape = true
            // Logical mode keeps UIKit safeAreaInsets (points) aligned with Gdx.graphics.width/height.
            hdpiMode = HdpiMode.Logical
        }
        val (versionName, versionCode) = readBundleVersion()
        val buildInfo = AppBuildInfo(
            versionName = versionName,
            versionCode = versionCode,
            systemReducedMotion = readSystemReducedMotion(),
            systemReducedMotionProvider = { readSystemReducedMotion() },
            storeLabel = APP_STORE_LABEL,
        )
        val gdxGame = RootBeerRushGdxGame(
            buildInfo = buildInfo,
            onRateApp = { openRateApp() },
            onOpenPrivacyPolicy = { openExternalUrl(RootBeerRushGdxGame.PRIVACY_POLICY_URL) },
            safeInsetsPxProvider = { out -> readSafeAreaInsets(out) },
            onHapticTap = { durationMs -> triggerHaptic(durationMs) },
        ).also { game = it }
        return IOSApplication(
            gdxGame,
            config,
        ).also { iosApplication = it }
    }

    private fun triggerHaptic(durationMs: Int) {
        runOnMainThread {
            try {
                when {
                    durationMs >= 50 -> {
                        val gen = errorNotification
                            ?: UINotificationFeedbackGenerator().also { errorNotification = it }
                        gen.prepare()
                        gen.notificationOccurred(UINotificationFeedbackType.Error)
                    }
                    durationMs >= 30 -> {
                        val gen = heavyImpact
                            ?: createImpactGenerator(UIImpactFeedbackStyle.Heavy).also { heavyImpact = it }
                        gen.prepare()
                        gen.impactOccurred()
                    }
                    durationMs >= 20 -> {
                        val gen = mediumImpact
                            ?: createImpactGenerator(UIImpactFeedbackStyle.Medium).also { mediumImpact = it }
                        gen.prepare()
                        gen.impactOccurred()
                    }
                    else -> {
                        val gen = lightImpact
                            ?: createImpactGenerator(UIImpactFeedbackStyle.Light).also { lightImpact = it }
                        gen.prepare()
                        gen.impactOccurred()
                    }
                }
            } catch (_: Throwable) {
                // Ignore simulator/hardware haptic failures.
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun createImpactGenerator(style: UIImpactFeedbackStyle): UIImpactFeedbackGenerator =
        UIImpactFeedbackGenerator(style)

    private fun openRateApp() {
        runOnMainThread {
            try {
                val reviewUrl = AppStoreLinks.writeReviewUrl(APPLE_APP_ID)
                if (reviewUrl != null) {
                    UIApplication.getSharedApplication().openURL(
                        NSURL(reviewUrl),
                        UIApplicationOpenURLOptions(),
                        VoidBooleanBlock { },
                    )
                } else {
                    @Suppress("DEPRECATION")
                    org.robovm.apple.storekit.SKStoreReviewController.requestReview()
                }
            } catch (_: Throwable) {
                // Best-effort rating trigger; never crash the game.
            }
        }
    }

    private fun openExternalUrl(url: String) {
        runOnMainThread {
            try {
                UIApplication.getSharedApplication().openURL(
                    NSURL(url),
                    UIApplicationOpenURLOptions(),
                    VoidBooleanBlock { },
                )
            } catch (_: Throwable) {
                // Ignore URL launch failures safely.
            }
        }
    }

    private fun runOnMainThread(block: () -> Unit) {
        if (NSThread.isCurrentThreadMainThread()) {
            block()
        } else {
            DispatchQueue.getMainQueue().async { block() }
        }
    }

    private fun readBundleVersion(): Pair<String, Long> {
        return try {
            val bundle = NSBundle.getMainBundle()
            val versionName = bundle.getInfoDictionaryObject("CFBundleShortVersionString")
                ?.toString()
                ?.takeIf { it.isNotBlank() }
                ?: DEFAULT_VERSION_NAME
            val versionCode = bundle.getInfoDictionaryObject("CFBundleVersion")
                ?.toString()
                ?.toLongOrNull()
                ?: DEFAULT_VERSION_CODE
            versionName to versionCode
        } catch (_: Throwable) {
            DEFAULT_VERSION_NAME to DEFAULT_VERSION_CODE
        }
    }

    private fun readSafeAreaInsets(out: SafeInsets) {
        try {
            val window = iosApplication?.uiWindow
            val winInsets = window?.safeAreaInsets
            val vcInsets = window?.rootViewController?.view?.safeAreaInsets
            val l = maxOf(winInsets?.left ?: 0.0, vcInsets?.left ?: 0.0).toFloat()
            val r = maxOf(winInsets?.right ?: 0.0, vcInsets?.right ?: 0.0).toFloat()
            val t = maxOf(winInsets?.top ?: 0.0, vcInsets?.top ?: 0.0).toFloat()
            val b = maxOf(winInsets?.bottom ?: 0.0, vcInsets?.bottom ?: 0.0).toFloat()
            val bounds = window?.bounds
            val windowIsPortrait = bounds != null && bounds.height > bounds.width
            // On iOS 27 UIScene + libGDX RoboVM landscape, UIWindow/UIView safeAreaInsets can
            // remain in portrait coordinates (e.g. top=62, bottom=34, left=0, right=0) while the
            // GL view renders landscape. Map vertical notch/home insets to horizontal sides so the
            // HUD bar stays compact and clears the Dynamic Island and curved corners.
            if (windowIsPortrait || (l == 0f && r == 0f && t >= 32f)) {
                val side = maxOf(t, b)
                out.set(left = side, right = side, top = 0f, bottom = 0f)
            } else {
                out.set(left = l, right = r, top = t, bottom = b)
            }
        } catch (_: Throwable) {
            // Keep zero insets safely.
        }
    }

    private fun readSystemReducedMotion(): Boolean {
        return try {
            UIAccessibilityGlobals.isReduceMotionEnabled()
        } catch (_: Throwable) {
            false
        }
    }

    companion object {
        private const val DEFAULT_VERSION_NAME = "1.0.0"
        private const val DEFAULT_VERSION_CODE = 1L
        private const val APP_STORE_LABEL = "App Store"

        // Numeric Apple app ID from App Store Connect (`cicd/apps.json` `apple_app_id`).
        private const val APPLE_APP_ID = ""

        @JvmStatic
        fun main(argv: Array<String>) {
            val pool = NSAutoreleasePool()
            // Register @CustomClass before UIApplication.main so iOS 27 UIKit resolves IOSSceneDelegate.
            ObjCClass.getByType(IOSSceneDelegate::class.java)
            UIApplication.main<UIApplication, IOSLauncher>(argv, null, IOSLauncher::class.java)
            pool.close()
        }
    }
}
