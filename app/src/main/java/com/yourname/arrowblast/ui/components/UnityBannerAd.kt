package com.yourname.arrowblast.ui.components

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.unity3d.services.banners.BannerView
import com.yourname.arrowblast.ads.AdsManager
import com.yourname.arrowblast.util.findActivity

@Composable
fun UnityBannerAd(
    adsManager: AdsManager,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

    if (activity == null) return

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp),
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            factory = { ctx ->
                FrameLayout(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                    runCatching {
                        val banner = adsManager.createBannerView(activity)
                        if (banner != null) {
                            (banner.parent as? ViewGroup)?.removeView(banner)
                            addView(banner)
                        }
                    }
                }
            },
            update = { container ->
                if (container.childCount == 0) {
                    runCatching {
                        val banner = adsManager.createBannerView(activity)
                        if (banner != null) {
                            (banner.parent as? ViewGroup)?.removeView(banner)
                            container.addView(banner)
                        }
                    }
                }
            },
            onReset = { container ->
                runCatching {
                    for (i in 0 until container.childCount) {
                        val child = container.getChildAt(i)
                        (child as? BannerView)?.destroy()
                    }
                    container.removeAllViews()
                }
            },
            onRelease = { container ->
                runCatching {
                    for (i in 0 until container.childCount) {
                        val child = container.getChildAt(i)
                        (child as? BannerView)?.destroy()
                    }
                    container.removeAllViews()
                }
            }
        )
    }
}
