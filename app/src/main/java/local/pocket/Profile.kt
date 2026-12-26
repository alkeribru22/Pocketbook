package local.pocket

import org.json.JSONObject
import org.json.JSONArray

object Profile {
    val sections = linkedMapOf(
        "Basics" to listOf("Name","Nickname","Phone","Email","Notes"),
        "Personal details" to listOf("Full legal name","Pronouns","Birthday","Birthplace","Languages","Nationality","Time zone"),
        "More contact options" to listOf("Alternate phone","Work phone","Work email","WhatsApp","Telegram","Instagram","LinkedIn","Website","Preferred contact method"),
        "Addresses" to listOf("Address","City","State or province","Postal code","Country","Hometown","Work address"),
        "Family & relationships" to listOf("Relationship to me","Parents","Mother","Father","Siblings","Partner","Children","Pets","Anniversary","Emergency contact","Emergency phone"),
        "Work & education" to listOf("Job title","Company","Department","School or university","Qualification","Graduation year","Skills"),
        "Interests & preferences" to listOf("Hobbies","Favourite food","Dietary preferences","Favourite music","Favourite books","Gift ideas"),
        "Connections & reminders" to listOf("How we met","First met","Last contact","Next follow-up date","Tags","Other details")
    )
    fun matches(p:JSONObject,q:String):Boolean {
        if(sections.values.any { group -> group.any { p.optString(it).contains(q,true) } }) return true
        val extra = p.optJSONArray("custom") ?: return false
        return (0 until extra.length()).any {
            val item = extra.getJSONObject(it)
            item.optString("label").contains(q,true) || item.optString("value").contains(q,true)
        }
    }
    fun record(original:JSONObject,values:Map<String,String>,custom:List<Pair<String,String>>):JSONObject {
        val record = JSONObject(original.toString())
        if(!record.has("files")) record.put("files",JSONObject())
        values.forEach { (name,value) ->
            if(value.isBlank()) record.remove(name) else record.put(name,value.trim())
        }
        val extras = JSONArray()
        custom.forEach { (label,value) ->
            if(label.isNotBlank()) extras.put(JSONObject().put("label",label.trim()).put("value",value.trim()))
        }
        return record.put("custom",extras)
    }
}
