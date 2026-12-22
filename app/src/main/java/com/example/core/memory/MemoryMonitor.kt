package com.example.core.memory

import android.app.ActivityManager
import android.content.Context
import android.os.Debug
import android.os.Process

data class MemorySnapshot(
  val appPssMb: Int,
  val javaHeapMb: Int,
  val deviceAvailMb: Int,
  val deviceTotalMb: Int,
  val isLowMemory: Boolean,
)

object MemoryMonitor {
  fun read(context: Context): MemorySnapshot {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val memInfo = ActivityManager.MemoryInfo()
    am.getMemoryInfo(memInfo)
    val pssKb = runCatching {
      val info = am.getProcessMemoryInfo(intArrayOf(Process.myPid()))
      info.firstOrNull()?.totalPss ?: (Debug.getPss().toInt())
    }.getOrElse { Debug.getPss().toInt() }
    val runtime = Runtime.getRuntime()
    val heapUsedMb = ((runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L)).toInt()
    return MemorySnapshot(
      appPssMb = (pssKb / 1024).coerceAtLeast(1),
      javaHeapMb = heapUsedMb.coerceAtLeast(1),
      deviceAvailMb = (memInfo.availMem / (1024L * 1024L)).toInt(),
      deviceTotalMb = (memInfo.totalMem / (1024L * 1024L)).toInt().coerceAtLeast(1),
      isLowMemory = memInfo.lowMemory,
    )
  }
}
