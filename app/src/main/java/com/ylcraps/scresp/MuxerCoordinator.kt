// Author: ylcraps
package com.ylcraps.scresp

import android.media.MediaCodec
import android.media.MediaMuxer
import java.nio.ByteBuffer

class MuxerCoordinator(private val muxer:MediaMuxer) {
    private val lock=Any()
    private var videoTrack=-1
    private var audioTrack=-1
    private var started=false
    private var videoReady=false
    private var audioExpected=false
    private var audioReady=false
    fun expectAudio(value:Boolean){ synchronized(lock){audioExpected=value; maybeStart()} }
    fun format(isVideo:Boolean,format:android.media.MediaFormat):Int = synchronized(lock) {
        val id=muxer.addTrack(format)
        if(isVideo){videoTrack=id;videoReady=true}else{audioTrack=id;audioReady=true}
        maybeStart(); id
    }
    private fun maybeStart(){ if(!started&&videoReady&&(!audioExpected||audioReady)){muxer.start();started=true;lock.notifyAll()} }
    fun write(track:Int,buffer:ByteBuffer,info:MediaCodec.BufferInfo){
        synchronized(lock){ if(!started)return; muxer.writeSampleData(track,buffer,info) }
    }
    fun finish(){ synchronized(lock){ if(started){try{muxer.stop()}catch(_:Exception){};started=false}; try{muxer.release()}catch(_:Exception){} } }
}
