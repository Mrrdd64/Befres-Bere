package ir.RSL.BefresBere.feature.ajan
import android.content.Context
import ir.RSL.BefresBere.core.orchestrationapi.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import org.json.JSONArray
import org.json.JSONObject
class PersistentOperationMonitor(context:Context):OperationMonitor,OperationEventSink,OperationEventSource{
 private val prefs=context.applicationContext.getSharedPreferences("ajan_history",Context.MODE_PRIVATE);private val stream=MutableSharedFlow<DispatchEvent>(extraBufferCapacity=128);private val lock=Any();private var cache:List<DispatchEvent> = readHistory()
 fun refreshFromDisk(){ synchronized(lock){ cache=readHistory() } }
 override fun observeOperations():Flow<DispatchEvent> = stream.asSharedFlow();override fun observe():Flow<DispatchEvent> = stream.asSharedFlow();override suspend fun recentOperations(limit:Int)=recent(limit);override suspend fun recent(limit:Int):List<DispatchEvent> = synchronized(lock){cache.takeLast(limit.coerceIn(1,1000)).asReversed()}
 override suspend fun append(event:DispatchEvent){synchronized(lock){cache=(cache.filterNot{it.id==event.id}+event).takeLast(MAX_EVENTS);persist()};stream.emit(event)}
 private fun persist(){prefs.edit().putString("events_v1",JSONArray().apply{cache.forEach{e->put(JSONObject().put("id",e.id).put("dispatch",e.dispatchId).put("automation",e.automationId).put("connection",e.connectionId).put("state",e.state.name).put("at",e.occurredAtEpochMillis).put("details",e.detailsJson).put("correlation",e.correlationId))}}.toString()).apply()}
 private fun readHistory():List<DispatchEvent> = runCatching{val a=JSONArray(prefs.getString("events_v1","[]")?:"[]");(0 until a.length()).mapNotNull{i->runCatching{a.getJSONObject(i).let{o->DispatchEvent(o.getString("id"),o.getString("dispatch"),o.getString("automation"),o.getString("connection"),DispatchState.valueOf(o.getString("state")),o.getLong("at"),o.optString("details","{}"),o.getString("correlation"))}}.getOrNull()}}.getOrDefault(emptyList())
 private companion object{const val MAX_EVENTS=1000}
}
