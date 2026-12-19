package com.happypuppy.rootbeerrush

import com.happypuppy.rootbeerrush.ui.AppBuildInfo
import org.junit.Test

class RootBeerRushGdxGameLifecycleTest {
    @Test
    fun resizeBeforeCreateIsSafeOnIosSceneAttach() {
        val game = RootBeerRushGdxGame(
            buildInfo = AppBuildInfo(versionName = "1.0.0", versionCode = 1L, storeLabel = "App Store"),
        )
        // On iOS RoboVM, UIWindow.setRootViewController invokes viewDidLayoutSubviews -> resize()
        // before libGDX calls create().
        game.resize(874, 402)
        game.resize(402, 874)
    }
}
