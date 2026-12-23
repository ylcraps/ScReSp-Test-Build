// Author: ylcraps
package com.ylcraps.scresp

import android.app.Activity
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.provider.Settings
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

class MainActivity:AppCompatActivity(){
 private val capture=registerForActivityResult(ActivityResultContracts.StartActivityForResult()){r->
  if(r.resultCode==Activity.RESULT_OK&&r.data!=null)beginService(r.resultCode,r.data!!)
  else Toast.makeText(this,getString(R.string.permission),Toast.LENGTH_SHORT).show()
 }
 private val micPermission=registerForActivityResult(ActivityResultContracts.RequestPermission()){ok->
  if(ok)requestCapture() else Toast.makeText(this,getString(R.string.audio_permission),Toast.LENGTH_LONG).show()
 }
 private var pendingAudio=0
 private var taps=0;private var lastTap=0L
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);setContentView(R.layout.activity_main)
  val prefs=getSharedPreferences("scresp",MODE_PRIVATE)
  val light=prefs.getBoolean("light",false);findViewById<SpaceStarfieldView>(R.id.starfield).setLightTheme(light)
  findViewById<Button>(R.id.themeButton).setOnClickListener{prefs.edit().putBoolean("light",!prefs.getBoolean("light",false)).apply();recreate()}
  val lang=findViewById<Button>(R.id.languageButton);lang.text=if(prefs.getString("lang","en")=="ru")"RU" else "EN"
  lang.setOnClickListener{val n=if(prefs.getString("lang","en")=="ru")"en" else "ru";prefs.edit().putString("lang",n).apply();AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(n))}
  spinner(R.id.qualitySpinner,listOf(getString(R.string.resolution_native),getString(R.string.qhd),getString(R.string.uhd)))
  spinner(R.id.fpsSpinner,listOf("30","60","90","120"),1)
  spinner(R.id.codecSpinner,listOf("H.265 / HEVC","H.264 / AVC"))
  spinner(R.id.audioSpinner,listOf(getString(R.string.sound_off),getString(R.string.system_audio),getString(R.string.microphone),getString(R.string.system_mic)))
  findViewById<Button>(R.id.startButton).setOnClickListener{pendingAudio=findViewById<Spinner>(R.id.audioSpinner).selectedItemPosition;if(pendingAudio==2||pendingAudio==3){micPermission.launch(android.Manifest.permission.RECORD_AUDIO)}else requestCapture()}
  findViewById<Button>(R.id.stopButton).setOnClickListener{startService(Intent(this,ScreenRecordService::class.java).setAction(ScreenRecordService.ACTION_STOP))}
  findViewById<Button>(R.id.stopButton).setOnLongClickListener{startService(Intent(this,ScreenRecordService::class.java).setAction(ScreenRecordService.ACTION_STOP));true}
  findViewById<Button>(R.id.overlayButton).setOnClickListener{startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));Toast.makeText(this,getString(R.string.overlay_enable),Toast.LENGTH_LONG).show()}
  findViewById<TextView>(R.id.authorText).setOnClickListener{val now=System.currentTimeMillis();taps=if(now-lastTap<1200)taps+1 else 1;lastTap=now
   if(taps==4)Toast.makeText(this,getString(R.string.debug_hint),Toast.LENGTH_SHORT).show()
   if(taps>=7){taps=0;DebugMenuDialog.show(this)}}
  findViewById<TextView>(R.id.authorText).setOnLongClickListener{AlertDialogAbout.show(this);true}
 }
 private fun spinner(id:Int,items:List<String>,selection:Int=0){val s=findViewById<Spinner>(id);s.adapter=ArrayAdapter(this,android.R.layout.simple_spinner_dropdown_item,items);s.setSelection(selection)}
 private fun requestCapture(){val m=getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager;capture.launch(m.createScreenCaptureIntent())}
 private fun beginService(code:Int,data:Intent){
  val i=Intent(this,ScreenRecordService::class.java).apply{
   action=ScreenRecordService.ACTION_START;putExtra(ScreenRecordService.EXTRA_RESULT,code);putExtra(ScreenRecordService.EXTRA_DATA,data)
   putExtra(ScreenRecordService.EXTRA_QUALITY,findViewById<Spinner>(R.id.qualitySpinner).selectedItemPosition)
   putExtra(ScreenRecordService.EXTRA_FPS,findViewById<Spinner>(R.id.fpsSpinner).selectedItem.toString().toInt())
   putExtra(ScreenRecordService.EXTRA_HEVC,findViewById<Spinner>(R.id.codecSpinner).selectedItemPosition==0)
   putExtra(ScreenRecordService.EXTRA_AUDIO,pendingAudio);putExtra(ScreenRecordService.EXTRA_EXTREME,findViewById<CheckBox>(R.id.extremeCheck).isChecked)
  };androidx.core.content.ContextCompat.startForegroundService(this,i)
  findViewById<TextView>(R.id.statusText).setText(R.string.status_recording)
 }
}
object AlertDialogAbout{fun show(a:Activity){android.app.AlertDialog.Builder(a).setTitle(a.getString(R.string.about)).setMessage(a.getString(R.string.about_text)+"\nAuthor: ylcraps").setPositiveButton(android.R.string.ok,null).show()}}
