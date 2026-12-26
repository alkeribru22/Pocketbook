package local.pocket

import android.app.*
import android.os.Bundle
import android.content.Intent
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.view.*
import android.widget.*
import android.util.AtomicFile
import org.json.JSONObject
import java.io.File
import java.util.UUID
import javax.crypto.SecretKey
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private val green = Color.rgb(23,84,70)
    private val paper = Color.rgb(248,247,241)
    private val mint = Color.rgb(222,238,227)
    private val ink = Color.rgb(28,48,43)
    private val labels = listOf("Name","Nickname","Phone","Email","Address","Birthday","Parents","Partner","Pets","Other details","Notes")
    private lateinit var body: LinearLayout
    private var folder = ""
    private var key: SecretKey? = null
    private var salt = byteArrayOf()
    private var people = JSONObject()
    private var person = ""
    private var dialog: AlertDialog? = null
    private var generation = 0
    private var pending: Triple<String,String,String>? = null
    private fun dp(n:Int) = (n * resources.displayMetrics.density).toInt()
    private fun uid() = UUID.randomUUID().toString()
    private fun message(s:String) = Toast.makeText(this,s,Toast.LENGTH_LONG).show()
    private fun file(id:String) = File(filesDir,id)
    private fun directory() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
    }
    private fun LinearLayout.place(v:View, bg:Int = Color.TRANSPARENT) {
        v.background = GradientDrawable().apply { setColor(bg); cornerRadius = dp(16).toFloat() }
        addView(v, LinearLayout.LayoutParams(-1,-2).apply { bottomMargin = dp(9) })
    }
    private fun LinearLayout.label(s:String,size:Int=15,color:Int=ink) {
        place(TextView(this@MainActivity).apply {
            text = s
            textSize = size.toFloat()
            setTextColor(color)
            if(size >= 22 || size == 12) setTypeface(null,Typeface.BOLD)
            if(size == 12) letterSpacing = .09f
            setPadding(dp(3),dp(8),dp(3),dp(4))
        })
    }
    private fun LinearLayout.action(s:String, bg:Int=Color.WHITE, click:()->Unit) {
        place(Button(this@MainActivity).apply {
            text = s
            isAllCaps = false
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            textSize = 16f
            setTextColor(if(bg==green) Color.WHITE else green)
            setPadding(dp(18),dp(16),dp(18),dp(16))
            setOnClickListener { click() }
        },bg)
    }
    private fun LinearLayout.field(title:String,value:String="",multi:Boolean=false):EditText {
        label(title,12,green)
        return EditText(this@MainActivity).also {
            it.setText(value)
            it.setTextColor(ink)
            it.setSingleLine(!multi)
            it.setPadding(dp(14),dp(13),dp(14),dp(13))
            if(multi) it.minLines = 3
            it.isSaveEnabled = false
            place(it,Color.WHITE)
        }
    }
    private fun screen(title:String, section:String) {
        body = directory()
        body.setPadding(dp(20),dp(24),dp(20),dp(32))
        val scroll = ScrollView(this)
        scroll.setBackgroundColor(paper)
        scroll.importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
        scroll.addView(body)
        scroll.setOnApplyWindowInsetsListener { v,i ->
            v.setPadding(i.systemWindowInsetLeft,i.systemWindowInsetTop,i.systemWindowInsetRight,i.systemWindowInsetBottom)
            i
        }
        setContentView(scroll)
        body.label(section,12,green)
        body.label(title,30)
    }
    override fun onCreate(state:Bundle?) {
        super.onCreate(state)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        window.statusBarColor = green
        home()
    }
    override fun onStop() {
        super.onStop()
        home()
    }
    override fun onBackPressed() {
        when {
            person.isNotEmpty() -> listPeople()
            folder.isNotEmpty() -> home()
            else -> finish()
        }
    }
    private fun home() {
        generation++
        dialog?.dismiss()
        dialog = null
        key = null
        people = JSONObject()
        folder = ""
        person = ""
        screen("My folders","POCKETBOOK    /    OFFLINE")
        body.action("＋   New folder",green) { login("") }
        val folders = filesDir.listFiles().orEmpty().filter { it.isDirectory && File(it,"index").exists() }
        body.label("LOCKED FOLDERS   ·   ${folders.size}",12,green)
        folders.sortedBy { it.name }.forEach { dir ->
            body.action("▣    ${dir.name}     ›") { login(dir.name) }
        }
        if(folders.isEmpty()) body.label("Create a password-protected folder to start adding people and documents.")
        body.label("Folder names are visible. Keep passwords safe. There’s no recovery or cloud backup. Only store details you have permission to keep.",14)
    }
    private fun login(id:String, after:(()->Unit)?=null) {
        val fresh = id.isEmpty()
        val form = directory()
        form.setPadding(dp(20),0,dp(20),0)
        val name = if(fresh) form.field("Folder name") else null
        val pass = form.field("Password")
        pass.inputType = 129
        val confirm = if(fresh) form.field("Repeat password").apply { inputType=129 } else null
        val box = AlertDialog.Builder(this).setTitle(if(fresh) "New folder" else id)
            .setView(ScrollView(this).apply { addView(form) }).setNegativeButton("Cancel",null)
            .setPositiveButton(if(fresh) "Create" else "Unlock",null).show()
        dialog = box
        box.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val button = box.getButton(-1)
        button.setOnClickListener {
            val title = name?.text?.toString()?.trim() ?: id
            val password = pass.text.toString()
            if(fresh && (title.length !in 1..60 || '/' in title || title.startsWith(".") || file(title).exists())) {
                message("Choose a unique folder name without slashes.")
                return@setOnClickListener
            }
            if(fresh && (password.length<8 || password!=confirm?.text.toString())) {
                message("Enter matching passwords of at least 8 characters.")
                return@setOnClickListener
            }
            button.isEnabled = false
            button.text = "Working…"
            val token = generation
            thread {
                val result = runCatching {
                    val bytes = if(fresh) Vault.salt() else AtomicFile(File(file(title),"index")).readFully()
                    val s = bytes.copyOf(16)
                    val k = Vault.derive(password,s)
                    val data = if(fresh) JSONObject() else JSONObject(String(Vault.open(k,bytes.copyOfRange(16,bytes.size)),Charsets.UTF_8))
                    Triple(s,k,data)
                }
                runOnUiThread {
                    if(token != generation || !box.isShowing) return@runOnUiThread
                    if(result.isFailure) {
                        message("Incorrect password or unreadable folder.")
                        button.text = "Retry"
                        button.isEnabled = true
                    } else {
                        val (s,k,data) = result.getOrThrow()
                        folder = title
                        salt = s
                        key = k
                        people = data
                        box.dismiss()
                        if(fresh && (!file(title).mkdir() || !save(data))) home()
                        else if(after!=null) after() else listPeople()
                    }
                }
            }
        }
    }
    private fun save(data:JSONObject):Boolean = try {
        val bytes = salt + Vault.seal(key!!, data.toString().toByteArray())
        val f = AtomicFile(File(file(folder),"index"))
        val stream = f.startWrite()
        try { stream.write(bytes); f.finishWrite(stream) }
        catch(e:Exception) { f.failWrite(stream); throw e }
        people = data
        true
    } catch(e:Exception) { message("Couldn’t save. Check device storage."); false }

    private fun listPeople() {
        person = ""
        screen(folder,"PEOPLE    /    ${people.length()}")
        body.action("‹   Lock & close",mint) { home() }
        body.action("＋   Add person",green) { edit(uid()) }
        val search = body.field("Search names or notes")
        val rows = directory()
        body.place(rows)
        fun filter(q:String) {
            rows.removeAllViews()
            people.keys().asSequence().sortedBy { people.getJSONObject(it).getString("Name").lowercase() }.forEach { id ->
                val p = people.getJSONObject(id)
                if(labels.any { p.optString(it).contains(q,true) }) {
                    val nick = p.optString("Nickname")
                    rows.action(p.getString("Name") + if(nick.isBlank()) "" else "   ·   $nick") { edit(id) }
                }
            }
            if(rows.childCount==0) rows.label(if(q.isEmpty()) "Add your first person here." else "No matches.")
        }
        search.addTextChangedListener(object:android.text.TextWatcher {
            override fun afterTextChanged(s:android.text.Editable?) = filter(s.toString())
            override fun beforeTextChanged(s:CharSequence?,a:Int,b:Int,c:Int) {}
            override fun onTextChanged(s:CharSequence?,a:Int,b:Int,c:Int) {}
        })
        filter("")
    }
    private fun edit(id:String) {
        person = id
        val p = people.optJSONObject(id) ?: JSONObject()
        val docs = p.optJSONObject("files") ?: JSONObject()
        screen(p.optString("Name","New person"),folder)
        body.label("Save before leaving. Closing the app locks this folder and discards unsaved edits.",14)
        val fields = mutableMapOf<String,EditText>()
        fun commit():Boolean {
            if(fields.getValue("Name").text.isBlank()) {
                message("Enter a name first.")
                return false
            }
            val record = JSONObject().put("files",docs)
            fields.forEach { (label,input) -> record.put(label,input.text.toString().trim()) }
            return save(JSONObject(people.toString()).put(id,record))
        }
        fun done() { if(commit()) listPeople() }
        body.action("Save person",green) { done() }
        labels.forEach { fields[it] = body.field(it,p.optString(it),it in listOf("Notes","Other details","Address")) }
        body.action("Save person",green) { done() }
        body.label("Documents",23)
        body.label("Choosing a file saves this profile. Unlock again to finish. Exported copies are unencrypted.",14)
        body.action("＋   Attach document  ·  up to 8 MB",mint) {
            if(commit()) {
                pending = Triple(folder,id,"")
                startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_LOCAL_ONLY,true),1)
            }
        }
        docs.keys().forEach { doc ->
            val name = docs.getString(doc)
            body.action("Save a copy   ·   $name") {
                if(commit()) {
                    pending = Triple(folder,id,doc)
                    startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/octet-stream")
                        .putExtra(Intent.EXTRA_TITLE,name).putExtra(Intent.EXTRA_LOCAL_ONLY,true),2)
                }
            }
            body.action("Remove attachment",mint) {
                confirm("Remove $name?") {
                    if(commit()) {
                        val data = JSONObject(people.toString())
                        data.getJSONObject(id).getJSONObject("files").remove(doc)
                        if(save(data)) { File(file(folder),doc).delete(); edit(id) }
                    }
                }
            }
        }
        if(people.has(id)) body.action("Delete person",Color.rgb(254,226,213)) {
            confirm("Delete this person and all attached documents?") {
                val data = JSONObject(people.toString())
                data.remove(id)
                if(save(data)) {
                    docs.keys().forEach { File(file(folder),it).delete() }
                    listPeople()
                }
            }
        }
    }
    private fun confirm(title:String, action:()->Unit) {
        dialog = AlertDialog.Builder(this).setTitle(title).setNegativeButton("Cancel",null)
            .setPositiveButton("Delete") { _,_ -> action() }.show()
        dialog?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
    override fun onActivityResult(request:Int,result:Int,intent:Intent?) {
        super.onActivityResult(request,result,intent)
        val (title,id,doc) = pending ?: return
        pending = null
        val uri = intent?.data ?: return
        if(result!=RESULT_OK) return
        home()
        login(title) {
            val k = key!!
            val token = generation
            val dir = file(title)
            val next = uid()
            screen("Working…","DOCUMENTS")
            thread {
                val job = runCatching {
                    if(request==1) {
                        val name = contentResolver.query(uri,arrayOf("_display_name"),null,null,null)?.use {
                            if(it.moveToFirst()) it.getString(0) else null
                        } ?: "Document"
                        val out = java.io.ByteArrayOutputStream()
                        contentResolver.openInputStream(uri)!!.use { input ->
                            val buffer = ByteArray(32768)
                            while(true) {
                                val n = input.read(buffer)
                                if(n<0) break
                                require(out.size()+n<=8*1024*1024)
                                out.write(buffer,0,n)
                            }
                        }
                        File(dir,next).writeBytes(Vault.seal(k,out.toByteArray()))
                        name
                    } else {
                        val bytes = Vault.open(k,File(dir,doc).readBytes())
                        contentResolver.openOutputStream(uri,"wt")!!.use { it.write(bytes) }
                        ""
                    }
                }
                runOnUiThread {
                    if(token!=generation || job.isFailure) {
                        File(dir,next).delete()
                        if(token!=generation) return@runOnUiThread
                        message("Transfer failed. Check file access, storage and the 8 MB limit.")
                    } else if(request==1) {
                        val data = JSONObject(people.toString())
                        data.getJSONObject(id).getJSONObject("files").put(next,job.getOrThrow())
                        if(!save(data)) File(dir,next).delete() else message("Document attached")
                    } else message("Copy saved")
                    edit(id)
                }
            }
        }
    }
}
