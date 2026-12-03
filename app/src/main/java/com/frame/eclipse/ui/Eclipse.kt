package com.frame.eclipse.ui

import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.text.format.Formatter
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.layout.ContentScale
import com.frame.eclipse.FrameApp
import com.frame.eclipse.data.Media
import kotlinx.coroutines.*

private val Dark = darkColorScheme(background=Color(0xff0b0b0b),surface=Color(0xff161616),surfaceVariant=Color(0xff252422),
    primary=Color(0xffb9a58c),onPrimary=Color(0xff171715),onSurface=Color(0xfff2f0ec),onBackground=Color(0xfff2f0ec),
    onSurfaceVariant=Color(0xffa2a09d),error=Color(0xffe49b94))
private val Light = lightColorScheme(background=Color(0xfff4f2ef),surface=Color.White,surfaceVariant=Color(0xffeae7e2),
    primary=Color(0xff806b53),onPrimary=Color.White,onSurface=Color(0xff171715),onBackground=Color(0xff171715),
    onSurfaceVariant=Color(0xff62605d),error=Color(0xffa33c32))
val colors @Composable get() = MaterialTheme.colorScheme
val radius = RoundedCornerShape(12.dp)
val easing = CubicBezierEasing(.2f,0f,0f,1f)
@Composable fun Eclipse(dark: Boolean, content: @Composable () -> Unit) {
    val inter = androidx.compose.ui.text.font.FontFamily(androidx.compose.ui.text.font.Font(com.frame.eclipse.R.font.inter))
    val base = Typography()
    MaterialTheme(colorScheme = if (dark) Dark else Light, typography=Typography(
        bodyLarge=base.bodyLarge.copy(fontFamily=inter), bodyMedium=base.bodyMedium.copy(fontFamily=inter),
        labelLarge=base.labelLarge.copy(fontFamily=inter),titleLarge=base.titleLarge.copy(fontFamily=inter)), content=content)
}
@Composable fun Action(icon: ImageVector, name: String, enabled: Boolean = true, onClick: () -> Unit) {
    IconButton(onClick=onClick,enabled=enabled,modifier=Modifier.sizeIn(minWidth=48.dp,minHeight=48.dp)) {
        Icon(icon,contentDescription=name,modifier=Modifier.size(23.dp))
    }
}
@Composable fun Label(text: String, size: Int = 15, muted: Boolean = false, modifier: Modifier = Modifier) {
    Text(text,modifier,fontSize=size.sp,lineHeight=(size+6).sp,maxLines=2,overflow=TextOverflow.Ellipsis,
        color=if (muted) colors.onSurfaceVariant else colors.onSurface)
}
@Composable fun Heading(title: String, action: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().heightIn(min=56.dp),verticalAlignment=Alignment.CenterVertically) {
        Text(title,Modifier.weight(1f),fontSize=24.sp,fontWeight=FontWeight.Medium); action()
    }
}
@Composable fun Segments(labels: List<String>, selected: Int, select: (Int)->Unit) {
    Row(Modifier.fillMaxWidth().clip(radius).background(colors.surface).padding(3.dp)) {
        labels.forEachIndexed { i,s ->
            Box(Modifier.weight(1f).heightIn(min=48.dp).clip(RoundedCornerShape(9.dp))
                .background(if(i==selected) colors.primary else Color.Transparent).clickable { select(i) },
                contentAlignment=Alignment.Center) {
                Text(s,fontSize=14.sp,color=if(i==selected) colors.onPrimary else colors.onSurfaceVariant)
            }
        }
    }
}
@Composable fun Arc(modifier: Modifier = Modifier) {
    val bg = colors.background
    val tint = if (bg==Dark.background) Color(0xfff5e4ca) else Color(0xff806b53)
    Canvas(modifier.clipToBounds()) {
        val r = size.width * .77f
        val center = Offset(size.width*.56f, r+size.height*.18f)
        drawCircle(Brush.radialGradient(
            0f to bg, .976f to bg, .993f to tint.copy(alpha=.16f), .998f to tint.copy(alpha=.85f),
            1f to tint.copy(alpha=.18f), center=center,radius=r),r,center)
        drawCircle(Brush.radialGradient(0f to Color.Transparent,.948f to Color.Transparent,.951f to tint.copy(alpha=.17f),
            .97f to tint.copy(alpha=.065f),1f to Color.Transparent,center=center,radius=r*1.052f),r*1.052f,center)
        drawRect(Brush.horizontalGradient(listOf(bg.copy(alpha=.24f),Color.Transparent,bg)))
    }
}
fun time(ms: Long): String {
    val sec=ms.coerceAtLeast(0)/1000
    return if(sec>=3600) "%d:%02d:%02d".format(sec/3600,sec/60%60,sec%60) else "%d:%02d".format(sec/60,sec%60)
}
@Composable fun bytes(n: Long) = Formatter.formatFileSize(LocalContext.current,n)
private val artCache = object : android.util.LruCache<String,android.graphics.Bitmap>(12*1024*1024) {
    override fun sizeOf(key: String,value: android.graphics.Bitmap) = value.allocationByteCount
}
@Composable fun Art(item: Media, modifier: Modifier = Modifier, cover: Boolean = true) {
    val app = LocalContext.current.applicationContext as FrameApp
    val bitmap by produceState<android.graphics.Bitmap?>(artCache.get(item.id),item.id) {
        if (value == null) value = withContext(Dispatchers.IO) {
            val r = MediaMetadataRetriever()
            try {
                r.setDataSource(app.media.file(item).path)
                val result = if (item.video && android.os.Build.VERSION.SDK_INT >= 27) r.getScaledFrameAtTime(0,MediaMetadataRetriever.OPTION_CLOSEST_SYNC,480,
                    (480f * item.height.coerceAtLeast(1) / (r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 480)).toInt().coerceIn(1,720))
                else r.embeddedPicture?.let { data ->
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(data,0,data.size,bounds)
                    val options = BitmapFactory.Options().apply { inSampleSize = maxOf(bounds.outWidth,bounds.outHeight).div(480).coerceAtLeast(1) }
                    BitmapFactory.decodeByteArray(data,0,data.size,options)
                }
                result?.also { artCache.put(item.id,it) }
            } catch (_: Exception) { null } finally { r.release() }
        }
    }
    Box(modifier.clip(RoundedCornerShape(12.dp)).background(colors.surfaceVariant),contentAlignment=Alignment.Center) {
        val image=bitmap
        if(image!=null) Image(image.asImageBitmap(),null,Modifier.fillMaxSize(),contentScale=if(cover) ContentScale.Crop else ContentScale.Fit)
        else Icon(if(item.video) Icons.Outlined.Movie else Icons.Outlined.MusicNote,null,tint=colors.primary)
    }
}
@Composable fun MediaRow(item: Media, play: ()->Unit, menu: @Composable ()->Unit = {}) {
    Row(Modifier.fillMaxWidth().heightIn(min=66.dp).clickable(onClick=play),verticalAlignment=Alignment.CenterVertically,
        horizontalArrangement=Arrangement.spacedBy(12.dp)) {
        Art(item,Modifier.size(64.dp,44.dp))
        Column(Modifier.weight(1f)) { Label(item.title); Label(time(item.duration)+" · "+bytes(item.bytes),12,true) }
        menu()
    }
}
@Composable fun Notice(text: String) {
    Box(Modifier.fillMaxWidth().padding(vertical=16.dp)) { Label(text,14,true) }
}
