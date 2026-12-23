// Author: ylcraps
package com.ylcraps.scresp

import android.app.AlertDialog
import android.content.Context
import android.media.MediaCodecList
import android.os.*
import java.io.File

object DebugMenuDialog {
 fun show(context:Context){
  val codecs=MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos.filter{it.isEncoder}.joinToString("\n"){info->
   info.supportedTypes.joinToString("\n"){type->try{val v=info.getCapabilitiesForType(type).videoCapabilities
    "${info.name} / $type: ${v.supportedWidths} × ${v.supportedHeights}; fps=${v.supportedFrameRates}; bitrate=${v.bitrateRange}"
   }catch(_:Exception){"${info.name} / $type"}}}
  val mem=Debug.MemoryInfo().also{Debug.getMemoryInfo(it)}
  val bm=context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
  val temp=try{(context.getSystemService(Context.BATTERY_SERVICE) as android.os.BatteryManager).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)}catch(_:Exception){-1}
  val msg="CODEC CAPABILITIES\n$codecs\n\nLIVE TELEMETRY\nBattery: $temp%\nRAM PSS: ${mem.totalPss} KB\nFPS: reported by service log\nDropped frames: unavailable from public MediaCodec API\n\nAUDIO\n${AudioCaptureEngine(context).let{"Playback capture: Android 10+; source app may block capture."}}\n\nINTERNAL LOG\n${LogStore.dump()}"
  AlertDialog.Builder(context).setTitle(context.getString(R.string.debug)).setMessage(msg)
   .setPositiveButton(android.R.string.ok,null)
   .setNeutralButton(context.getString(R.string.export_logs)){_,_->try{
    val f=File(context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS),"ScReSp_log.txt");f.parentFile?.mkdirs();f.writeText(LogStore.dump())
    android.widget.Toast.makeText(context,f.absolutePath,android.widget.Toast.LENGTH_LONG).show()
   }catch(e:Exception){LogStore.add("Export failed: ${e.message}")}}.show()
 }
}
