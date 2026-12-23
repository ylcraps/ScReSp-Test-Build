// Author: ylcraps
package com.ylcraps.scresp

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import kotlin.math.sin
import kotlin.random.Random

class SpaceStarfieldView @JvmOverloads constructor(c: Context, a: AttributeSet? = null) : View(c, a) {
    private data class Star(val x: Float, val y: Float, val radius: Float, val phase: Float, val speed: Float)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stars = List(130) { Star(Random.nextFloat(), Random.nextFloat(), .5f + Random.nextFloat()*1.5f, Random.nextFloat()*6.28f, .4f+Random.nextFloat()*1.4f) }
    private var tick = 0f
    private var light = false
    fun setLightTheme(value: Boolean) { light = value; invalidate() }
    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        val w=width.toFloat(); val h=height.toFloat()
        c.drawColor(if(light) 0xFFEEF2FF.toInt() else 0xFF060913.toInt())
        paint.shader=RadialGradient(w*.25f,h*.25f,w*.85f,
            if(light) intArrayOf(0x665D8ACB,0x224F46E5,0x00000000) else intArrayOf(0x663B1B78,0x22312B75,0x00000000),
            null,Shader.TileMode.CLAMP)
        c.drawRect(0f,0f,w,h,paint); paint.shader=null
        stars.forEach { s ->
            paint.color=if(light) 0xFF607AA5.toInt() else 0xFFE4F7FF.toInt()
            paint.alpha=(80+120*(.5+.5*sin(tick*s.speed+s.phase))).toInt()
            c.drawCircle((s.x*w+tick*s.speed*1.2f)%w,s.y*h,s.radius,paint)
        }
        tick+=.025f
        postInvalidateOnAnimation()
    }
}
