package com.jakld.brainwave.ui.theme

import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.Modifier
import kotlinx.coroutines.launch

/**
 * easy-total's press feedback: content fades to 75 % opacity while pressed, no ripple.
 * Provided as LocalIndication, so every `clickable` without an explicit indication uses it.
 */
object AlphaIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = AlphaNode(interactionSource)

    override fun hashCode(): Int = -1

    override fun equals(other: Any?) = other === this

    private class AlphaNode(private val source: InteractionSource) : Modifier.Node(), DrawModifierNode {
        private var pressed = 0
        private val paint = Paint().apply { alpha = 0.75f }

        override fun onAttach() {
            coroutineScope.launch {
                source.interactions.collect {
                    when (it) {
                        is PressInteraction.Press -> pressed++
                        is PressInteraction.Release, is PressInteraction.Cancel -> pressed = (pressed - 1).coerceAtLeast(0)
                    }
                    invalidateDraw()
                }
            }
        }

        override fun ContentDrawScope.draw() {
            if (pressed > 0) {
                drawIntoCanvas { canvas ->
                    canvas.saveLayer(size.toRect(), paint)
                    drawContent()
                    canvas.restore()
                }
            } else {
                drawContent()
            }
        }
    }
}
