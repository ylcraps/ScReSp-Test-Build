// Author: ylcraps
package com.ylcraps.scresp

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.PixelFormat
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.Button

class FloatingOverlayService:AccessibilityService(){
 private var wm:WindowManager?=null;private var panel:LinearLayout?=null
 override fun onServiceConnected(){
  super.onServiceConnected();wm=getSystemService(WINDOW_SERVICE) as WindowManager
  val p=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(6,6,6,6);setBackgroundColor(0xCC17152B.toInt())}
  fun action(label:String,act:String){p.addView(Button(this).apply{text=label;setOnClickListener{startService(Intent(this@FloatingOverlayService,ScreenRecordService::class.java).setAction(act))}})}
  action("Pause",ScreenRecordService.ACTION_PAUSE);action("Resume",ScreenRecordService.ACTION_RESUME);action("Stop",ScreenRecordService.ACTION_STOP)
  val params=WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT,WindowManager.LayoutParams.WRAP_CONTENT,
   WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT)
   .apply{gravity=Gravity.END or Gravity.CENTER_VERTICAL}
  wm?.addView(p,params);panel=p
 }
 override fun onAccessibilityEvent(event:android.view.accessibility.AccessibilityEvent?){}
 override fun onInterrupt(){}
 override fun onDestroy(){panel?.let{try{wm?.removeView(it)}catch(_:Exception){}};super.onDestroy()}
}
