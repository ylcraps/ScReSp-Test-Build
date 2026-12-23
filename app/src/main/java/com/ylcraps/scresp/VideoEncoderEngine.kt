// Author: ylcraps
package com.ylcraps.scresp

import android.media.*
import android.view.Surface

data class VideoEncoder(val codec: MediaCodec, val surface: Surface)
class VideoEncoderEngine {
    fun create(width:Int,height:Int,fps:Int,hevc:Boolean,bitrate:Int,extreme:Boolean):VideoEncoder {
        val mime=if(hevc) MediaFormat.MIMETYPE_VIDEO_HEVC else MediaFormat.MIMETYPE_VIDEO_AVC
        val codec=MediaCodec.createEncoderByType(mime)
        val format=MediaFormat.createVideoFormat(mime,width,height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT,MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE,bitrate)
            setInteger(MediaFormat.KEY_BITRATE_MODE,MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_VBR)
            setInteger(MediaFormat.KEY_FRAME_RATE,fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL,1)
            setInteger(MediaFormat.KEY_OPERATING_RATE,fps)
            if(extreme && hevc) setInteger(MediaFormat.KEY_PROFILE,MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10)
            if(extreme && !hevc) setInteger(MediaFormat.KEY_PROFILE,MediaCodecInfo.CodecProfileLevel.AVCProfileHigh)
        }
        try { codec.configure(format,null,null,MediaCodec.CONFIGURE_FLAG_ENCODE); val surface=codec.createInputSurface(); codec.start(); return VideoEncoder(codec,surface) }
        catch(e:Exception){ codec.release(); throw e }
    }
}
