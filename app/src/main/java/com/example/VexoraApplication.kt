package com.example

import android.app.Application
import android.graphics.Bitmap
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import java.io.File

class VexoraApplication : Application(), ImageLoaderFactory {

  override fun newImageLoader(): ImageLoader {
    val isLowLegacyApi = Build.VERSION.SDK_INT < Build.VERSION_CODES.P
    return ImageLoader.Builder(this)
      .allowHardware(!isLowLegacyApi)
      .bitmapConfig(if (isLowLegacyApi) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888)
      .memoryCache {
        MemoryCache.Builder(this)
          .maxSizePercent(0.15)
          .build()
      }
      .diskCache {
        DiskCache.Builder()
          .directory(File(cacheDir, "vexora_image_cache"))
          .maxSizeBytes(48L * 1024L * 1024L)
          .build()
      }
      .crossfade(true)
      .respectCacheHeaders(false)
      .build()
  }
}
