// Author: ylcraps
package com.ylcraps.scresp
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.CopyOnWriteArrayList
object LogStore {
 private val lines=CopyOnWriteArrayList<String>()
 fun add(s:String){ lines.add(SimpleDateFormat("HH:mm:ss",Locale.US).format(Date())+" "+s); while(lines.size>1000) lines.removeAt(0) }
 fun dump()=lines.joinToString("\n").ifEmpty{"No internal errors or events."}
}
