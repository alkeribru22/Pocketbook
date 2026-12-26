import local.pocket.*
import org.json.JSONObject

fun main() {
    val first = Profile.record(JSONObject(),mapOf("Name" to "Anu","City" to "Kochi"),listOf("Favourite colour" to "Teal"))
    first.getJSONObject("files").put("abc","sample.pdf")
    val people = JSONObject().put("one",first)
    people.put("two",Profile.record(JSONObject(),mapOf("Name" to "Alex"),emptyList()))
    val updated = Profile.record(first,mapOf("Name" to "Anu K"), listOf("Favourite colour" to "Teal"))
    people.put("one",updated)
    val keys = FolderKey.create()
    val stored = keys.encode(people.toString().toByteArray())
    val saved = JSONObject(String(FolderKey.read(stored,"").second))
    check(saved.length()==2 && saved.getJSONObject("two").getString("Name")=="Alex")
    val person = saved.getJSONObject("one")
    check(person.getString("Name")=="Anu K")
    check(Profile.matches(person,"kochi") && Profile.matches(person,"teal"))
    check(person.getJSONObject("files").getString("abc")=="sample.pdf")
    check(!Profile.matches(Profile.record(person,mapOf("City" to ""),emptyList()),"Kochi"))
    println("Profiles passed. Field count " + Profile.sections.values.flatten().distinct().size)
}
