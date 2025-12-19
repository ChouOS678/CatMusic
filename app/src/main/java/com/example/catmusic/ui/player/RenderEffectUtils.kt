package com.example.catmusic.ui.player

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.RenderEffect as ComposeRenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect

@RequiresApi(Build.VERSION_CODES.S)
internal fun createBlurRenderEffect(radius: Float): ComposeRenderEffect {
    return RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.MIRROR).asComposeRenderEffect()
}

