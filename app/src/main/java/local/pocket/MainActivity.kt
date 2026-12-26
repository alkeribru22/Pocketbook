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

import kotlin.concurrent.thread

class MainActivity : Activity() {
    private val green = Color.rgb(23,84,70)
    private val paper = Color.rgb(248,247,241)
    private val mint = Color.rgb(222,238,227)
    private val ink = Color.rgb(28,48,43)
    private lateinit var root: LinearLayout
    private lateinit var body: LinearLayout
    private var folder = ""
    private var access: FolderKey? = null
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
        root = directory()
        root.setBackgroundColor(paper)
        root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        root.setOnApplyWindowInsetsListener { v,i ->
            v.setPadding(i.systemWindowInsetLeft,i.systemWindowInsetTop,i.systemWindowInsetRight,i.systemWindowInsetBottom)
            i
        }
        setContentView(root)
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
            person.isNotEmpty() -> {
                dialog = AlertDialog.Builder(this).setTitle("Leave without saving changes?")
                    .setNegativeButton("Keep editing",null).setPositiveButton("Leave") { _,_ -> listPeople() }.show()
            }
            folder.isNotEmpty() -> home()
            else -> finish()
        }
    }
    private fun home() {
        generation++
        dialog?.dismiss()
        dialog = null
        access = null
        people = JSONObject()
        folder = ""
        person = ""
        screen("My folders","POCKETBOOK    /    OFFLINE")
        body.action("＋   New folder",green) { login("") }
        val folders = filesDir.listFiles().orEmpty().filter { it.isDirectory && File(it,"index").exists() }
        body.label("FOLDERS   ·   ${folders.size}",12,green)
        folders.sortedBy { it.name }.forEach { dir ->
            val mode = if(openFolder(dir)) "Open" else "Locked"
            body.action("${dir.name}    ·    $mode    ›") { login(dir.name) }
        }
        if(folders.isEmpty()) body.label("Create a folder with just a name. You can add a password later.")
        body.label("Folder names are visible. Keep passwords safe. There’s no recovery or cloud backup. Only store details you have permission to keep.",14)
    }
    private fun openFolder(dir:File) = runCatching {
        AtomicFile(File(dir,"index")).openRead().use {
            val prefix = ByteArray(10)
            java.io.DataInputStream(it).readFully(prefix)
            FolderKey.isOpen(prefix)
        }
    }.getOrDefault(false)

    private fun login(id:String, after:(()->Unit)?=null) {
        if(id.isEmpty()) {
            val form = directory()
            form.setPadding(dp(20),0,dp(20),0)
            val name = form.field("Folder name")
            form.label("Anyone using this app can open this folder. Choose Add password inside the folder to protect it.")
            val box = AlertDialog.Builder(this).setTitle("New folder").setView(form)
                .setNegativeButton("Cancel",null).setPositiveButton("Create",null).show()
            dialog = box
            box.getButton(-1).setOnClickListener {
                val title = name.text.toString().trim()
                if(title.length !in 1..60 || '/' in title || title.startsWith(".") || title.toByteArray().size>255) {
                    name.error = "Use 1–60 characters without slashes or a leading dot."
                } else if(file(title).exists()) {
                    name.error = "That name is already in use."
                } else if(!file(title).mkdir()) {
                    name.error = "Couldn’t create folder. Check storage."
                } else {
                    folder = title
                    access = FolderKey.create()
                    box.dismiss()
                    if(save(JSONObject())) listPeople() else {
                        file(title).delete()
                        home()
                    }
                }
            }
            return
        }
        if(openFolder(file(id))) {
            try {
                val (keys,raw) = FolderKey.read(AtomicFile(File(file(id),"index")).readFully(),"")
                people = JSONObject(raw.toString(Charsets.UTF_8))
                access = keys
                folder = id
            } catch(e:Exception) { message("Couldn’t read folder."); return }
            if(after!=null) after() else listPeople()
        } else passwordDialog(id,false,after)
    }

    private fun passwordDialog(id:String,setting:Boolean,after:(()->Unit)?=null) {
        val current = access
        val form = directory()
        form.setPadding(dp(20),0,dp(20),0)
        val pass = form.field(if(setting) "New password · 8+ characters" else "Password")
        pass.inputType = 129
        val confirm = if(setting) form.field("Repeat password").apply { inputType=129 } else null
        if(setting) form.label("Keep your password safe. It cannot be recovered.")
        val box = AlertDialog.Builder(this).setTitle(if(setting) "Protect folder" else id)
            .setView(ScrollView(this).apply { addView(form) }).setNegativeButton("Cancel",null)
            .setPositiveButton(if(setting) "Add password" else "Unlock",null).show()
        dialog = box
        box.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val button = box.getButton(-1)
        button.setOnClickListener {
            val password = pass.text.toString()
            if(setting && (password.isBlank() || password.length<8)) {
                pass.error = "Use at least 8 characters."
                pass.requestFocus()
                return@setOnClickListener
            }
            if(setting && password!=confirm!!.text.toString()) {
                confirm.error = "Passwords don’t match."
                confirm.requestFocus()
                return@setOnClickListener
            }
            button.isEnabled = false
            button.text = "Working…"
            val token = generation
            val records = people
            thread {
                val result = runCatching {
                    if(setting) current!!.protect(password) to records
                    else {
                        val (keys,raw) = FolderKey.read(AtomicFile(File(file(id),"index")).readFully(),password)
                        keys to JSONObject(raw.toString(Charsets.UTF_8))
                    }
                }
                runOnUiThread {
                    if(token != generation || !box.isShowing) return@runOnUiThread
                    button.text = "Retry"
                    button.isEnabled = true
                    if(result.isFailure) {
                        pass.error = if(setting) "Couldn’t protect folder." else "Incorrect password or unreadable folder."
                        pass.requestFocus()
                    } else {
                        val (keys,data) = result.getOrThrow()
                        if(setting && !save(data,keys)) return@runOnUiThread
                        folder = id
                        access = keys
                        people = data
                        box.dismiss()
                        if(after!=null) after() else listPeople()
                    }
                }
            }
        }
    }
    private fun save(data:JSONObject,keys:FolderKey=access!!):Boolean = try {
        val bytes = keys.encode(data.toString().toByteArray())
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
        val open = access!!.unlockedByDefault
        body.action(if(open) "‹   My folders" else "‹   Lock & close",mint) { home() }
        if(open) body.action("Add password",mint) { passwordDialog(folder,true) }
        body.action("＋   Add person",green) { edit(uid()) }
        val search = body.field("Search names or notes")
        val rows = directory()
        body.place(rows)
        fun filter(q:String) {
            rows.removeAllViews()
            people.keys().asSequence().sortedBy { people.getJSONObject(it).getString("Name").lowercase() }.forEach { id ->
                val p = people.getJSONObject(id)
                if(Profile.matches(p,q)) {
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
        val fields = mutableMapOf<String,EditText>()
        val extra = mutableListOf<Pair<EditText,EditText>>()
        fun commit():Boolean {
            val name = fields.getValue("Name")
            if(name.text.isBlank()) {
                name.error = "Enter a name to save this profile."
                name.requestFocus()
                message("Enter a name first.")
                return false
            }
            for((label,value) in extra) {
                if(label.text.isBlank() && value.text.isNotBlank()) {
                    label.error = "Enter a field label."
                    label.requestFocus()
                    return false
                }
            }
            val record = Profile.record(p,fields.mapValues { it.value.text.toString() },
                extra.map { it.first.text.toString() to it.second.text.toString() })
            return save(JSONObject(people.toString()).put(id,record))
        }
        fun finishProfile(another:Boolean) {
            if(commit()) {
                message("Saved " + fields.getValue("Name").text.toString().trim())
                if(another) edit(uid()) else listPeople()
            }
        }
        val actions = LinearLayout(this).apply {
            setPadding(dp(12),dp(6),dp(12),dp(6))
            setBackgroundColor(Color.WHITE)
            elevation = dp(6).toFloat()
        }
        fun choice(text:String,primary:Boolean,run:()->Unit) {
            val button = Button(this).apply {
                this.text = text
                isAllCaps = false
                textSize = 15f
                setTextColor(if(primary) Color.WHITE else green)
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(if(primary) green else mint)
                }
                setOnClickListener { run() }
            }
            actions.addView(button,LinearLayout.LayoutParams(0,-2,if(primary) 1f else 1.65f).apply {
                setMargins(dp(4),dp(3),dp(4),dp(3))
            })
        }
        choice("Save",true) { finishProfile(false) }
        choice("Save & add next",false) { finishProfile(true) }
        root.addView(actions)
        fun addField(group:LinearLayout,label:String) {
            val input = group.field(if(label=="Name") "Name  *" else label,p.optString(label),
                label in listOf("Notes","Other details","Address","Work address","How we met"))
            if(label.contains("phone",true)) input.inputType = android.text.InputType.TYPE_CLASS_PHONE
            if(label.contains("email",true)) input.inputType = 33
            fields[label] = input
        }
        addField(body,"Name")
        val photo = File(file(folder),"$id.jpg")
        if(photo.exists()) {
            val bitmap = runCatching {
                val bytes = Vault.open(access!!.key,photo.readBytes())
                BitmapFactory.decodeByteArray(bytes,0,bytes.size)
            }.getOrNull()
            if(bitmap!=null) body.place(ImageView(this).apply {
                setImageBitmap(bitmap)
                adjustViewBounds = true
                maxHeight = dp(180)
                contentDescription = "Profile photo"
            })
            body.action("Remove photo") {
                confirm("Remove this photo?") {
                    if(commit()) {
                        if(!photo.delete()) message("Couldn’t remove photo.")
                        edit(id)
                    }
                }
            }
        }
        body.action(if(photo.exists()) "Change profile photo" else "＋   Add profile photo",mint) {
            dialog = AlertDialog.Builder(this).setTitle("Save profile and add photo")
                .setItems(arrayOf("Take photo","Choose from gallery")) { _,which ->
                    if(commit()) {
                        val camera = which==0
                        val intent = if(camera) Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE)
                        else Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*")
                            .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_LOCAL_ONLY,true)
                        pending = Triple(folder,id,"")
                        try { startActivityForResult(intent,if(camera) 3 else 4) }
                        catch(e:Exception) {
                            pending = null
                            message("Couldn’t open camera or gallery. Profile saved.")
                        }
                    }
                }.show()
        }
        Profile.sections.getValue("Basics").drop(1).forEach { addField(body,it) }
        body.label("More details",23)
        body.label("Open any section to add details. Only the name is required.",14)
        Profile.sections.forEach { (title,labels) ->
            if(title!="Basics") {
                val group = directory()
                group.visibility = View.GONE
                val count = labels.count { p.optString(it).isNotBlank() }
                val caption = title + if(count>0) "  ·  $count" else ""
                lateinit var toggle:Button
                body.action("＋   $caption",mint) {
                    val expand = group.visibility != View.VISIBLE
                    if(expand && group.childCount==0) labels.forEach { addField(group,it) }
                    group.visibility = if(expand) View.VISIBLE else View.GONE
                    toggle.text = (if(expand) "−   " else "＋   ") + caption
                }
                toggle = body.getChildAt(body.childCount-1) as Button
                body.place(group)
            }
        }
        body.label("Custom fields",23)
        val custom = directory()
        body.place(custom)
        fun addExtra(label:String,value:String) {
            val row = directory()
            val pair = row.field("Field label",label) to row.field("Value",value,true)
            extra.add(pair)
            row.action("Remove field",mint) { extra.remove(pair); custom.removeView(row) }
            custom.place(row)
            if(label.isEmpty()) pair.first.requestFocus()
        }
        p.optJSONArray("custom")?.let { items ->
            for(i in 0 until items.length()) {
                val item = items.getJSONObject(i)
                addExtra(item.optString("label"),item.optString("value"))
            }
        }
        body.action("＋   Add custom field",mint) { addExtra("","") }
        body.label("Documents",23)
        body.label("Choosing a file saves this profile. Protected folders require unlocking again. Exported copies are unencrypted.",14)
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
                    photo.delete()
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
        if(result!=RESULT_OK || request>=3) {
            home()
            login(title) {
                if(result!=RESULT_OK) edit(id)
                else importPhoto(id,intent,request==3)
            }
            return
        }
        val uri = intent?.data ?: return
        home()
        login(title) {
            val k = access!!.key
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
    private fun importPhoto(id:String,intent:Intent?,camera:Boolean) {
        val token = generation
        val k = access!!.key
        val destination = AtomicFile(File(file(folder),"$id.jpg"))
        screen("Preparing photo…","PROFILE")
        thread {
            val photo = runCatching {
                val bitmap = if(camera) intent?.extras?.get("data") as? Bitmap
                    else galleryBitmap(requireNotNull(intent?.data))
                requireNotNull(bitmap)
                val size = minOf(bitmap.width,bitmap.height)
                val crop = Bitmap.createBitmap(bitmap,(bitmap.width-size)/2,(bitmap.height-size)/2,size,size)
                val side = minOf(512,size)
                val output = java.io.ByteArrayOutputStream()
                check(Bitmap.createScaledBitmap(crop,side,side,true).compress(Bitmap.CompressFormat.JPEG,88,output))
                Vault.seal(k,output.toByteArray())
            }
            runOnUiThread {
                if(token!=generation) return@runOnUiThread
                runCatching {
                    val bytes = photo.getOrThrow()
                    val stream = destination.startWrite()
                    try { stream.write(bytes); destination.finishWrite(stream) }
                    catch(e:Exception) { destination.failWrite(stream); throw e }
                }.onFailure { message("Photo unavailable. Try another image.") }
                edit(id)
            }
        }
    }
    private fun galleryBitmap(uri:android.net.Uri):Bitmap {
        fun stream() = requireNotNull(contentResolver.openInputStream(uri))
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        stream().use { BitmapFactory.decodeStream(it,null,options) }
        require(options.outWidth>0 && options.outHeight>0)
        options.inJustDecodeBounds = false
        options.inSampleSize = 1
        while(maxOf(options.outWidth,options.outHeight)/options.inSampleSize>1600) options.inSampleSize *= 2
        val image = stream().use { requireNotNull(BitmapFactory.decodeStream(it,null,options)) }
        val orientation = runCatching {
            stream().use { android.media.ExifInterface(it).getAttributeInt("Orientation",1) }
        }.getOrDefault(1)
        val matrix = Matrix()
        when(orientation) {
            3,4 -> matrix.setRotate(180f)
            5,6 -> matrix.setRotate(90f)
            7,8 -> matrix.setRotate(-90f)
        }
        if(orientation in listOf(2,4,5,7)) matrix.postScale(-1f,1f)
        return Bitmap.createBitmap(image,0,0,image.width,image.height,matrix,true)
    }
}
