package com.iptvflow.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** Small native vector set; avoids packaging thousands of unused glyphs. */
object FlowIcons {
    val Download=icon("Download") { moveTo(12f,2f); lineTo(12f,16f); moveTo(6f,10f); lineTo(12f,16f); lineTo(18f,10f); moveTo(3f,16f); lineTo(3f,22f); lineTo(21f,22f); lineTo(21f,16f) }
    private fun icon(name: String,draw: androidx.compose.ui.graphics.vector.PathBuilder.()->Unit) = ImageVector.Builder(name,24.dp,24.dp,24f,24f).apply { path(fill=null,stroke=SolidColor(Color.White),strokeLineWidth=1.8f,pathBuilder=draw) }.build()
    val LiveTv=icon("TV") { moveTo(8f,2f); lineTo(12f,6f); lineTo(16f,2f); moveTo(4f,6f); lineTo(20f,6f); lineTo(20f,20f); lineTo(4f,20f); close(); moveTo(10f,10f); lineTo(15f,13f); lineTo(10f,16f); close() }
    val Movie=icon("Movie") { moveTo(3f,8f); lineTo(21f,8f); lineTo(21f,21f); lineTo(3f,21f); close(); moveTo(3f,8f); lineTo(2f,4f); lineTo(20f,1f); lineTo(21f,5f); close(); moveTo(7f,3f); lineTo(10f,7f); moveTo(14f,2f); lineTo(17f,6f) }
    val VideoLibrary=icon("Series") { moveTo(3f,3f); lineTo(21f,3f); lineTo(21f,21f); lineTo(3f,21f); close(); moveTo(7f,3f); lineTo(7f,21f); moveTo(17f,3f); lineTo(17f,21f); moveTo(3f,8f); lineTo(7f,8f); moveTo(3f,16f); lineTo(7f,16f); moveTo(17f,8f); lineTo(21f,8f); moveTo(17f,16f); lineTo(21f,16f) }
    val Search=icon("Search") { moveTo(16f,10f); curveTo(16f,18f,4f,18f,4f,10f); curveTo(4f,2f,16f,2f,16f,10f); moveTo(15f,15f); lineTo(21f,21f) }
    val Refresh=icon("Refresh") { moveTo(20f,10f); curveTo(18f,0f,4f,2f,4f,12f); curveTo(4f,22f,18f,23f,20f,15f); moveTo(20f,3f); lineTo(20f,10f); lineTo(14f,10f) }
    val Settings=icon("Settings") { moveTo(12f,3f); lineTo(20f,7f); lineTo(20f,17f); lineTo(12f,21f); lineTo(4f,17f); lineTo(4f,7f); close(); moveTo(16f,12f); curveTo(16f,17f,8f,17f,8f,12f); curveTo(8f,7f,16f,7f,16f,12f) }
    val Visibility=icon("Show") { moveTo(2f,12f); curveTo(7f,3f,17f,3f,22f,12f); curveTo(17f,21f,7f,21f,2f,12f); moveTo(15f,12f); curveTo(15f,16f,9f,16f,9f,12f); curveTo(9f,8f,15f,8f,15f,12f) }
    val VisibilityOff=icon("Hide") { moveTo(2f,12f); curveTo(7f,3f,17f,3f,22f,12f); curveTo(17f,21f,7f,21f,2f,12f); moveTo(3f,3f); lineTo(21f,21f) }
    val History=icon("History") { moveTo(4f,8f); curveTo(10f,-2f,23f,4f,21f,14f); curveTo(19f,24f,5f,24f,3f,15f); moveTo(2f,3f); lineTo(3f,9f); lineTo(8f,8f); moveTo(12f,7f); lineTo(12f,13f); lineTo(16f,15f) }
    val Favorite=icon("Favorite") { moveTo(12f,21f); curveTo(9f,17f,2f,13f,2f,7f); curveTo(2f,1f,10f,1f,12f,6f); curveTo(14f,1f,22f,1f,22f,7f); curveTo(22f,13f,15f,17f,12f,21f) }
    val Check=icon("Check") { moveTo(3f,12f); lineTo(9f,18f); lineTo(21f,5f) }
}
