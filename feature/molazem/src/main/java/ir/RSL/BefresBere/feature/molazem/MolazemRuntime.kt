package ir.RSL.BefresBere.feature.molazem
import android.content.Context
import ir.RSL.BefresBere.core.orchestrationapi.*
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class SharedPreferencesAutomationRepository(context: Context) : AutomationRepository {
 private val prefs=context.applicationContext.getSharedPreferences("molazem_automations",Context.MODE_PRIVATE)
 @Synchronized override fun all():List<AutomationDefinition> = decode(prefs.getString(KEY,"[]") ?: "[]").sortedByDescending{it.updatedAtEpochMillis}
 @Synchronized override fun find(id:String)=all().firstOrNull{it.id==id}
 @Synchronized override fun save(definition:AutomationDefinition){prefs.edit().putString(KEY,encode(all().filterNot{it.id==definition.id}+definition)).apply()}
 @Synchronized override fun delete(id:String){prefs.edit().putString(KEY,encode(all().filterNot{it.id==id})).apply()}
 private fun encode(items:List<AutomationDefinition>)=JSONArray().apply{items.forEach{a->put(JSONObject().apply{put("id",a.id);put("name",a.name);put("enabled",a.enabled);put("created",a.createdAtEpochMillis);put("updated",a.updatedAtEpochMillis);put("trigger",JSONObject().put("provider",a.trigger.providerId).put("type",a.trigger.eventType).put("filter",a.trigger.filterJson));put("actions",JSONArray().apply{a.actions.forEach{x->put(JSONObject().put("id",x.id).put("connection",x.connectionId).put("method",x.method).put("body",x.bodyTemplate))}})})}}.toString()
 private fun decode(raw:String):List<AutomationDefinition> = runCatching{val a=JSONArray(raw);(0 until a.length()).mapNotNull{i->runCatching{val o=a.getJSONObject(i);val t=o.getJSONObject("trigger");val aa=o.getJSONArray("actions");val actions=(0 until aa.length()).map{j->aa.getJSONObject(j).let{x->AutomationAction(x.getString("id"),x.getString("connection"),x.getString("method"),x.optString("body","{}"))}};AutomationDefinition(o.getString("id"),o.getString("name"),AutomationTrigger(t.getString("provider"),t.getString("type"),t.optString("filter","{}")),actions,o.optBoolean("enabled",true),o.getLong("created"),o.getLong("updated"))}.getOrNull()}}.getOrDefault(emptyList())
 private companion object{const val KEY="definitions_v1"}
}
class DefaultAutomationEngine(private val repository:AutomationRepository):AutomationEngine{
 override fun evaluate(input:AutomationInput):List<DispatchRequest>{val payload=runCatching{JSONObject(input.payloadJson)}.getOrElse{JSONObject()};return repository.all().asSequence().filter{it.enabled&&it.trigger.providerId==input.providerId&&it.trigger.eventType==input.eventType}.filter{matches(it.trigger.filterJson,payload)}.flatMap{a->a.actions.asSequence().map{x->val body=x.bodyTemplate.replace("{{event.id}}",input.eventId).replace("{{event.provider}}",input.providerId).replace("{{event.type}}",input.eventType).replace("{{event.payload}}",payload.toString());DispatchRequest(UUID.nameUUIDFromBytes((input.eventId+":"+a.id+":"+x.id).toByteArray(Charsets.UTF_8)).toString(),a.id,x.id,x.connectionId,x.method,body,input.receivedAtEpochMillis,input.eventId)}}.toList()}
 private fun matches(raw:String,payload:JSONObject):Boolean { return try { val f=JSONObject(raw);val keys=f.keys();while(keys.hasNext()){val k=keys.next();if(payload.opt(k)?.toString()!=f.opt(k)?.toString())return false};true } catch (_:Exception) { false } }
}
