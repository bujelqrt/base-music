package com.example.musicbase.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.util.fastCoerceIn
import com.kyant.backdrop.RuntimeShader
import com.kyant.backdrop.asComposeShader
import com.kyant.backdrop.isRuntimeShaderSupported

internal class LiquidTouchGlow {
    private val shader = if (isRuntimeShaderSupported()) {
        RuntimeShader(
            """
uniform float2 size;
layout(color) uniform half4 color;
uniform float radius;
uniform float2 position;

half4 main(float2 coord) {
    float dist = distance(coord, position);
    float intensity = smoothstep(radius, radius * 0.45, dist);
    return color * intensity;
}""",
        )
    } else {
        null
    }

    fun modifier(
        progress: () -> Float,
        centerXFraction: () -> Float,
    ): Modifier = Modifier.drawWithContent {
        val p = progress().fastCoerceIn(0f, 1f)
        if (p > 0.005f) {
            if (shader != null) {
                drawRect(
                    color = Color.White.copy(alpha = 0.06f * p),
                    blendMode = BlendMode.Plus,
                )
                val cx = (centerXFraction().fastCoerceIn(0f, 1f) * size.width)
                shader.setFloatUniform("size", size.width, size.height)
                shader.setColorUniform("color", Color.White.copy(alpha = 0.16f * p))
                shader.setFloatUniform("radius", size.minDimension * 1.6f)
                shader.setFloatUniform("position", cx, size.height * 0.5f)
                drawRect(
                    brush = ShaderBrush(shader.asComposeShader()),
                    blendMode = BlendMode.Plus,
                )
            } else {
                drawRect(
                    color = Color.White.copy(alpha = 0.14f * p),
                    blendMode = BlendMode.Plus,
                )
            }
        }
        drawContent()
    }
}
