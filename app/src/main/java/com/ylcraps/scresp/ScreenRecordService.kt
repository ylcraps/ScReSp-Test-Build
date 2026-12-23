// Author: ylcraps
package com.ylcraps.scresp

import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.*
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.*
import android.provider.MediaStore
import android.util.DisplayMetrics
import android.view.WindowManager
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

class ScreenRecordService:Service(){
 companion object{
  const val ACTION_START="com.ylcraps.scresp.START";const val ACTION_STOP="com.ylcraps.scresp.STOP"
  const val ACTION_PAUSE="com.ylcraps.scresp.PAUSE";const val ACTION_RESUME="com.ylcraps.scresp.RESUME"
  const val EXTRA_RESULT="resultCode";const val EXTRA_DATA="data";const val EXTRA_FPS="fps";const val EXTRA_HEVC="hevc"
  const val EXTRA_QUALITY="quality";const val EXTRA_AUDIO="audio";const val EXTRA_EXTREME="extreme"
  const val AUDIO_NONE=0;const val AUDIO_SYSTEM=1;const val AUDIO_MIC=2;const val AUDIO_BOTH=3
 }
 private var projection:MediaProjection?=null;private var display:VirtualDisplay?=null
 private var video:MediaCodec?=null;private var audioCodec:MediaCodec?=null;private var muxer:MediaMuxer?=null
 private var coordinator:MuxerCoordinator?=null;private var videoThread:Thread?=null;private var audioThread:Thread?=null;private var audioFeedThread:Thread?=null
 private var audioRecorders=mutableListOf<AudioRecord>();private var uri:Uri?=null
 private val running=AtomicBoolean(false);private val paused=AtomicBoolean(false)
 private var wake:PowerManager.WakeLock?=null;private var startedAt=0L;private var frameCount=0L;private var drops=0L
 private var audioMode=AUDIO_NONE;private var intentAudioNeedsMic=false
 override fun onBind(i:Intent?)=null
 override fun onStartCommand(i:Intent?,flags:Int,id:Int):Int{
  when(i?.action){
   ACTION_STOP->{stopCapture();return START_NOT_STICKY}
   ACTION_PAUSE->{paused.set(true);return START_NOT_STICKY}
   ACTION_RESUME->{paused.set(false);return START_NOT_STICKY}
   ACTION_START->{intentAudioNeedsMic=i.getIntExtra(EXTRA_AUDIO,AUDIO_NONE)==AUDIO_MIC||i.getIntExtra(EXTRA_AUDIO,AUDIO_NONE)==AUDIO_BOTH;startForegroundCompat();try{startCapture(i)}catch(e:Exception){LogStore.add("Start error: ${e.stackTraceToString()}");stopCapture()}}
  };return START_NOT_STICKY
 }
 private fun startForegroundCompat(){
  val channel="scresp_recording"
  if(Build.VERSION.SDK_INT>=26)getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(channel,"ScReSp recording",NotificationManager.IMPORTANCE_LOW))
  val n=Notification.Builder(this,channel).setContentTitle("ScReSp").setContentText(getString(R.string.recording))
   .setSmallIcon(android.R.drawable.presence_video_online).setOngoing(true).build()
  if(Build.VERSION.SDK_INT>=29)val audioNeedsMic = intentAudioNeedsMic
   val types = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION or
    (if(audioNeedsMic) ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0)
   startForeground(41,n,types)
  else startForeground(41,n)
 }
 private fun startCapture(i:Intent){
  val result=i.getIntExtra(EXTRA_RESULT,Activity.RESULT_CANCELED)
  val data=i.getParcelableExtra<Intent>(EXTRA_DATA)?:error("Missing projection token")
  val manager=getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
  projection=manager.getMediaProjection(result,data)?:error("Projection denied")
  projection!!.registerCallback(object:MediaProjection.Callback(){override fun onStop(){stopCapture()}},Handler(Looper.getMainLooper()))
  val wm=getSystemService(WINDOW_SERVICE) as WindowManager;val dm=DisplayMetrics()
  @Suppress("DEPRECATION") wm.defaultDisplay.getRealMetrics(dm)
  val q=i.getIntExtra(EXTRA_QUALITY,0);val ratio=dm.widthPixels.toFloat()/dm.heightPixels
  val targetW=when(q){1->2560;2->3840;else->dm.widthPixels}
  var w=(targetW.coerceAtMost(3840)/2)*2;var h=((w/ratio).roundToInt()/2)*2
  val fps=i.getIntExtra(EXTRA_FPS,60);val hevc=i.getBooleanExtra(EXTRA_HEVC,true)
  val extreme=i.getBooleanExtra(EXTRA_EXTREME,false);audioMode=i.getIntExtra(EXTRA_AUDIO,AUDIO_NONE)
  val bitrate=if(extreme)180_000_000 else when(q){2->100_000_000;1->70_000_000;else->35_000_000}
  var enc=try{VideoEncoderEngine().create(w,h,fps,hevc,bitrate,extreme)}
   catch(e:Exception){LogStore.add("Requested format rejected, fallback: ${e.message}");w=dm.widthPixels/2*2;h=dm.heightPixels/2*2;VideoEncoderEngine().create(w,h,fps.coerceAtMost(60),hevc,24_000_000,false)}
  video=enc.codec
  val filename="ScReSp_"+SimpleDateFormat("yyyyMMdd_HHmmss",Locale.US).format(Date())+".mp4"
  val cv=ContentValues().apply{put(MediaStore.Video.Media.DISPLAY_NAME,filename);put(MediaStore.Video.Media.MIME_TYPE,"video/mp4");put(MediaStore.Video.Media.RELATIVE_PATH,Environment.DIRECTORY_MOVIES+"/ScReByYlcraps");put(MediaStore.Video.Media.IS_PENDING,1)}
  uri=contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI,cv)?:error("Unable to create MediaStore file")
  val pfd=contentResolver.openFileDescriptor(uri!!,"w")?:error("Unable to open output")
  muxer=MediaMuxer(pfd.fileDescriptor,MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);pfd.close()
  coordinator=MuxerCoordinator(muxer!!)
  configureAudioIfNeeded()
  display=projection!!.createVirtualDisplay("ScReSp",w,h,dm.densityDpi,DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,enc.surface,null,Handler(Looper.getMainLooper()))
  running.set(true);startedAt=SystemClock.elapsedRealtime()
  val pm=getSystemService(POWER_SERVICE) as PowerManager
  wake=pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"ScReSp:recording").also{it.acquire(6*60*60*1000L)}
  videoThread=Thread{drainVideo()}.also{it.start()}
  if(audioCodec!=null)audioThread=Thread{drainAudio()}.also{it.start()}
  LogStore.add("Started ${w}x${h} fps=$fps codec=${if(hevc)"HEVC" else "AVC"} audio=$audioMode")
 }
 private fun configureAudioIfNeeded(){
  if(audioMode==AUDIO_NONE){coordinator!!.expectAudio(false);return}
  val sys=audioMode==AUDIO_SYSTEM||audioMode==AUDIO_BOTH
  val mic=audioMode==AUDIO_MIC||audioMode==AUDIO_BOTH
  try{
   val engine=AudioCaptureEngine(this)
   if(sys)audioRecorders.add(engine.createSystemRecorder(projection!!))
   if(mic)audioRecorders.add(engine.createMicRecorder())
   val format=MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC,48000,2).apply{
    setInteger(MediaFormat.KEY_AAC_PROFILE,MediaCodecInfo.CodecProfileLevel.AACObjectLC)
    setInteger(MediaFormat.KEY_BIT_RATE,320000);setInteger(MediaFormat.KEY_MAX_INPUT_SIZE,16384)
   }
   audioCodec=MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).also{it.configure(format,null,null,MediaCodec.CONFIGURE_FLAG_ENCODE);it.start()}
   coordinator!!.expectAudio(true)
   audioRecorders.forEach{it.startRecording()}
   audioFeedThread=Thread{feedAudio(sys,mic)}.also{it.start()}
  }catch(e:Exception){LogStore.add("Audio disabled: ${e.message}");audioRecorders.forEach{try{it.release()}catch(_:Exception){}};audioRecorders.clear();audioCodec?.release();audioCodec=null;coordinator!!.expectAudio(false)}
 }
 private fun feedAudio(sys:Boolean,mic:Boolean){
  val bufA=ShortArray(2048);val bufB=ShortArray(2048);val mixed=ShortArray(2048)
  var pts=0L
  while(running.get()){
   if(paused.get()){SystemClock.sleep(20);continue}
   val a=if(audioRecorders.isNotEmpty())audioRecorders[0].read(if(sys)bufA else bufB,0,2048) else 0
   val b=if(audioRecorders.size>1)audioRecorders[1].read(bufB,0,2048) else 0
   val n=maxOf(a,b).coerceAtLeast(0);if(n==0)continue
   for(k in 0 until n){val x=if(sys&&k<a)bufA[k].toInt() else 0;val y=if(mic&&k<b)bufB[k].toInt() else if(mic&& !sys&&k<a)bufB[k].toInt() else 0;mixed[k]=(x+y).coerceIn(-32768,32767).toShort()}
   val c=audioCodec?:break;val idx=c.dequeueInputBuffer(10000)
   if(idx>=0){val input=c.getInputBuffer(idx)!!;input.clear();for(k in 0 until n) {input.put(mixed[k].toByte());input.put((mixed[k].toInt() shr 8).toByte())};c.queueInputBuffer(idx,0,n*2,pts,0);pts+=n*1_000_000L/48000}
  }
  try{audioCodec?.let{val ix=it.dequeueInputBuffer(10000);if(ix>=0)it.queueInputBuffer(ix,0,0,pts,MediaCodec.BUFFER_FLAG_END_OF_STREAM)}}catch(_:Exception){}
 }
 private fun drainVideo(){
  val c=video?:return;val info=MediaCodec.BufferInfo();var track=-1
  try{while(true){val ix=c.dequeueOutputBuffer(info,10000)
   when{ix==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED->{track=coordinator!!.format(true,c.outputFormat)}
    ix>=0->{val b=c.getOutputBuffer(ix);if(b!=null&&info.size>0&&track>=0){b.position(info.offset);b.limit(info.offset+info.size);coordinator!!.write(track,b,info);frameCount++};val eos=info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM!=0;c.releaseOutputBuffer(ix,false);if(eos)break}
   }
   if(!running.get()&&ix==MediaCodec.INFO_TRY_AGAIN_LATER)break
  }}catch(e:Exception){LogStore.add("Video drain: ${e.message}")}
 }
 private fun drainAudio(){
  val c=audioCodec?:return;val info=MediaCodec.BufferInfo();var track=-1
  try{while(true){val ix=c.dequeueOutputBuffer(info,10000)
   when{ix==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED->{track=coordinator!!.format(false,c.outputFormat)}
    ix>=0->{val b=c.getOutputBuffer(ix);if(b!=null&&info.size>0&&track>=0){b.position(info.offset);b.limit(info.offset+info.size);coordinator!!.write(track,b,info)};val eos=info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM!=0;c.releaseOutputBuffer(ix,false);if(eos)break}
   }
   if(!running.get()&&ix==MediaCodec.INFO_TRY_AGAIN_LATER)break
  }}catch(e:Exception){LogStore.add("Audio drain: ${e.message}")}
 }
 private fun stopCapture(){
  if(!running.get()&&projection==null){stopSelf();return}
  running.set(false)
  audioRecorders.forEach{try{it.stop()}catch(_:Exception){}}
  try{videoThread?.join(1800);audioThread?.join(1800)}catch(_:InterruptedException){}
  try{display?.release()}catch(_:Exception){};display=null
  try{audioRecorders.forEach{it.release()}}catch(_:Exception){};audioRecorders.clear()
  try{video?.stop();video?.release()}catch(_:Exception){};video=null;audioFeedThread=null
  try{audioCodec?.stop();audioCodec?.release()}catch(_:Exception){};audioCodec=null
  try{coordinator?.finish()}catch(e:Exception){LogStore.add("Muxer finalize: ${e.message}")};coordinator=null
  uri?.let{contentResolver.update(it,ContentValues().apply{put(MediaStore.Video.Media.IS_PENDING,0)},null,null)}
  try{projection?.stop()}catch(_:Exception){};projection=null
  wake?.let{if(it.isHeld)it.release()};wake=null
  LogStore.add("Stopped. Frames=$frameCount drops=$drops")
  stopForeground(STOP_FOREGROUND_REMOVE);stopSelf()
 }
 override fun onDestroy(){if(running.get()||projection!=null)stopCapture();super.onDestroy()}
}
