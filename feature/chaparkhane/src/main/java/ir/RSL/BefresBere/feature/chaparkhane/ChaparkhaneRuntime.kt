package ir.RSL.BefresBere.feature.chaparkhane
import android.content.Context
import ir.RSL.BefresBere.core.orchestrationapi.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
fun interface DispatchExecutor{suspend fun execute(request:DispatchRequest):DispatchExecutionResult}
data class DispatchExecutionResult(val success:Boolean,val detailsJson:String="{}",val error:String?=null)
class PersistentDispatchScheduler(context:Context,private val eventSink:OperationEventSink,private val executor:DispatchExecutor,private val clock:()->Long=System::currentTimeMillis,private val maxAttempts:Int=5):DispatchScheduler{
 private data class Entry(val request:DispatchRequest,val attempts:Int=0)
 private val prefs=context.applicationContext.getSharedPreferences("chaparkhane_queue",Context.MODE_PRIVATE);private val mutex=Mutex();private val entries=mutableListOf<Entry>().apply{addAll(readEntries())}
 override suspend fun enqueue(request:DispatchRequest){
  val added=mutex.withLock{if(entries.any{it.request.id==request.id}) false else {entries+=Entry(request);persist();true}}
  if(added) eventSink.append(event(request,DispatchState.QUEUED,"در صف اجرا قرار گرفت."))
 }
 override suspend fun cancel(dispatchId:String){
  val removed=mutex.withLock{val item=entries.firstOrNull{it.request.id==dispatchId}?:return;entries.removeAll{it.request.id==dispatchId};persist();item}
  eventSink.append(event(removed.request,DispatchState.CANCELLED,"درخواست لغو شد."))
 }
 override suspend fun pending():List<DispatchRequest> = mutex.withLock{entries.map{it.request}.sortedBy{it.scheduledAtEpochMillis}}
 suspend fun runDue(limit:Int=25):Int{
  var completed=0
  repeat(limit.coerceIn(1,100)){
   val entry=mutex.withLock{entries.firstOrNull{it.request.scheduledAtEpochMillis<=clock()}?:return completed}
   eventSink.append(event(entry.request,DispatchState.RUNNING,"تلاش شماره "+(entry.attempts+1)))
   val result=runCatching{executor.execute(entry.request)}.getOrElse{DispatchExecutionResult(false,error=it.message?:"خطای نامشخص")}
   if(result.success){
    mutex.withLock{entries.removeAll{it.request.id==entry.request.id};persist()}
    eventSink.append(event(entry.request,DispatchState.SUCCEEDED,result.detailsJson));completed++
   }else if(entry.attempts+1<maxAttempts){
    val delay=(30_000L*(1L shl entry.attempts.coerceIn(0,10))).coerceAtMost(21_600_000L)
    val retry=entry.copy(attempts=entry.attempts+1,request=entry.request.copy(scheduledAtEpochMillis=clock()+delay))
    mutex.withLock{val index=entries.indexOfFirst{it.request.id==entry.request.id};if(index>=0)entries[index]=retry else entries+=retry;persist()}
    eventSink.append(event(entry.request,DispatchState.FAILED,JSONObject().put("error",result.error?:"ارسال ناموفق").put("retryAt",retry.request.scheduledAtEpochMillis).toString()))
   }else{
    mutex.withLock{entries.removeAll{it.request.id==entry.request.id};persist()}
    eventSink.append(event(entry.request,DispatchState.FAILED,JSONObject().put("error",result.error?:"حداکثر تلاش مجاز تمام شد").put("final",true).toString()))
   }
  }
  return completed
 }
 private fun event(r:DispatchRequest,s:DispatchState,d:String)=DispatchEvent(UUID.randomUUID().toString(),r.id,r.automationId,r.connectionId,s,clock(),d,r.correlationId)
 private fun persist(){prefs.edit().putString("queue_v1",JSONArray().apply{entries.forEach{e->val r=e.request;put(JSONObject().put("id",r.id).put("automation",r.automationId).put("action",r.actionId).put("connection",r.connectionId).put("method",r.method).put("body",r.body).put("at",r.scheduledAtEpochMillis).put("correlation",r.correlationId).put("attempts",e.attempts))}}.toString()).apply()}
 private fun readEntries():List<Entry> = runCatching{val a=JSONArray(prefs.getString("queue_v1","[]")?:"[]");(0 until a.length()).map{i->a.getJSONObject(i).let{o->Entry(DispatchRequest(o.getString("id"),o.getString("automation"),o.getString("action"),o.getString("connection"),o.getString("method"),o.optString("body","{}"),o.getLong("at"),o.getString("correlation")),o.optInt("attempts",0))}}}.getOrDefault(emptyList())
}
