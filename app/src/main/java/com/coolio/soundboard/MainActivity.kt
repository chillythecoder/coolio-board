package com.coolio.soundboard

import android.graphics.Bitmap
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.io.File
import kotlin.math.roundToInt

class MainActivity : AppCompatActivity() {

    companion object {
        const val ALL = -1L
        private val AUDIO_MIME = arrayOf("audio/*", "application/ogg", "application/octet-stream")
        private val IMAGE_MIME = arrayOf("image/png", "image/jpeg", "image/webp")
    }

    private class Act(val label: String, val run: () -> Unit)

    private lateinit var prefs: Prefs
    private lateinit var db: Db
    private lateinit var engine: AudioEngine
    private lateinit var pal: Palette
    private lateinit var ui: Ui
    private lateinit var adapter: SoundAdapter
    private lateinit var chipRow: LinearLayout
    private lateinit var empty: TextView
    private lateinit var masterSeek: SeekBar
    private lateinit var masterLabel: TextView

    private var currentCat = ALL
    private var query = ""
    private var pendingId = 0L

    private val pickAudio =
        registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { onAudioPicked(it) }
    private val pickReplace =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { if (it != null) onReplacePicked(it) }
    private val pickImage =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { if (it != null) onImagePicked(it) }

    private fun dp(v: Int) = ui.dp(v)
    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    private fun audioFile(s: Sound) = File(Storage.audioDir(this), s.audioFile)
    private fun imageFile(name: String) = File(Storage.imagesDir(this), name)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        db = Db(this)
        pal = Palette.of(prefs.accent)
        ui = Ui(this, pal)
        engine = AudioEngine(this, prefs)
        engine.onError = { toast(it) }
        pendingId = savedInstanceState?.getLong("pending") ?: 0L
        currentCat = prefs.lastCategory
        if (currentCat != ALL && db.categories().none { it.id == currentCat }) currentCat = ALL
        setContentView(buildUi())
        refresh()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putLong("pending", pendingId)
    }

    override fun onDestroy() {
        engine.shutdown()
        db.close()
        super.onDestroy()
    }

    // ------------------------------------------------------------------ UI

    private fun buildUi(): LinearLayout {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(pal.bg)
            setPadding(dp(24), dp(16), dp(24), dp(12))
        }

        // top bar
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        top.addView(TextView(this).apply {
            text = "COOLIO SOUND BOARD"
            setTextColor(pal.text)
            textSize = 24f
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.12f
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        val search = ui.edit("", "Search all sounds").apply {
            inputType = InputType.TYPE_CLASS_TEXT
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            setSelectAllOnFocus(false)
        }
        search.doAfterTextChanged {
            query = it?.toString().orEmpty()
            refresh()
        }
        top.addView(search, LinearLayout.LayoutParams(dp(280), dp(56)).apply { marginEnd = dp(12) })

        val add = ui.pill("+ Add Sound", filled = true)
        add.setOnClickListener { pickAudio.launch(AUDIO_MIME) }
        top.addView(add, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(8) })

        val stop = ui.pill("Stop All")
        stop.setOnClickListener { engine.stopAll() }
        top.addView(stop, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(8) })

        val settings = ui.pill("Settings")
        settings.setOnClickListener { showSettings() }
        top.addView(settings, LinearLayout.LayoutParams(-2, -2))
        root.addView(top, LinearLayout.LayoutParams(-1, -2))

        // master volume
        val mRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        mRow.addView(TextView(this).apply {
            text = "MASTER VOLUME"
            setTextColor(pal.sub)
            textSize = 14f
            letterSpacing = 0.1f
        })
        masterSeek = SeekBar(this).apply {
            max = 100
            progress = (prefs.masterVolume * 100).roundToInt()
            ui.styleSeek(this)
            setOnSeekBarChangeListener(seekListener { p -> setMaster(p / 100f) })
        }
        mRow.addView(masterSeek, LinearLayout.LayoutParams(0, dp(56), 1f).apply {
            marginStart = dp(12)
            marginEnd = dp(12)
        })
        masterLabel = TextView(this).apply {
            setTextColor(pal.text)
            textSize = 16f
            text = "${(prefs.masterVolume * 100).roundToInt()}%"
            minWidth = dp(52)
        }
        mRow.addView(masterLabel)
        root.addView(mRow, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })

        // categories
        chipRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val chipScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(chipRow)
        }
        root.addView(chipScroll, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8); bottomMargin = dp(8) })

        // grid
        val frame = FrameLayout(this)
        val lm = GridLayoutManager(this, 4)
        adapter = SoundAdapter(ui, { Storage.imagesDir(this) }, { playSound(it) }, { showSoundMenu(it) })
        val rv = RecyclerView(this).apply {
            layoutManager = lm
            adapter = this@MainActivity.adapter
            clipToPadding = false
            setHasFixedSize(false)
            itemAnimator = null
            addOnLayoutChangeListener { v, l, _, r, _, _, _, _, _ ->
                val span = maxOf(2, (r - l) / dp(230))
                if (lm.spanCount != span) v.post { lm.spanCount = span }
            }
        }
        frame.addView(rv, FrameLayout.LayoutParams(-1, -1))
        empty = TextView(this).apply {
            setTextColor(pal.sub)
            textSize = 18f
            gravity = Gravity.CENTER
            setPadding(dp(32), dp(32), dp(32), dp(32))
        }
        frame.addView(empty, FrameLayout.LayoutParams(-1, -1))
        root.addView(frame, LinearLayout.LayoutParams(-1, 0, 1f))
        return root
    }

    private fun seekListener(onDone: (() -> Unit)? = null, onChange: (Int) -> Unit) =
        object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) onChange(progress)
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                onDone?.invoke()
            }
        }

    private fun setMaster(v: Float) {
        prefs.masterVolume = v
        engine.applyMaster()
        masterLabel.text = "${(v * 100).roundToInt()}%"
        if (masterSeek.progress != (v * 100).roundToInt()) masterSeek.progress = (v * 100).roundToInt()
    }

    private fun refresh() {
        rebuildChips()
        val cat: Long? = if (query.isNotBlank() || currentCat == ALL) null else currentCat
        val list = db.sounds(cat, query)
        adapter.submit(list)
        if (list.isEmpty()) {
            empty.visibility = android.view.View.VISIBLE
            empty.text = if (query.isBlank() && currentCat == ALL)
                "No sounds yet.\nTap \"+ Add Sound\" to import WAV, MP3, OGG or M4A files."
            else "No sounds found."
        } else {
            empty.visibility = android.view.View.GONE
        }
    }

    private fun rebuildChips() {
        chipRow.removeAllViews()
        fun addChip(label: String, id: Long) {
            val c = ui.pill(label, filled = query.isBlank() && currentCat == id)
            c.setOnClickListener {
                currentCat = id
                prefs.lastCategory = id
                refresh()
            }
            chipRow.addView(c, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(8) })
        }
        addChip("All Sounds", ALL)
        db.categories().forEach { addChip(it.name, it.id) }
        val manage = ui.pill("Manage categories")
        manage.setOnClickListener { showCategories() }
        chipRow.addView(manage, LinearLayout.LayoutParams(-2, -2))
    }

    // ------------------------------------------------------------------ dialogs (helpers)

    private fun builder() = AlertDialog.Builder(this, R.style.CoolioDialog)

    private fun inputDialog(title: String, initial: String, hint: String, ok: (String) -> Unit) {
        val et = ui.edit(initial, hint)
        val box = FrameLayout(this).apply {
            setPadding(dp(24), dp(8), dp(24), dp(8))
            addView(et, FrameLayout.LayoutParams(-1, dp(56)))
        }
        val d = builder().setTitle(title).setView(box)
            .setPositiveButton("Save") { _, _ ->
                val t = et.text.toString().trim()
                if (t.isNotEmpty()) ok(t)
            }
            .setNegativeButton("Cancel", null)
            .create()
        d.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
        d.show()
        et.requestFocus()
    }

    private fun confirm(title: String, msg: String, action: String, run: () -> Unit) {
        builder().setTitle(title).setMessage(msg)
            .setPositiveButton(action) { _, _ -> run() }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun pickCategory(cb: (Long?) -> Unit) {
        val cats = db.categories()
        val labels = listOf("All Sounds (no category)") + cats.map { it.name }
        builder().setTitle("Choose category")
            .setItems(labels.toTypedArray()) { _, i -> cb(if (i == 0) null else cats[i - 1].id) }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // ------------------------------------------------------------------ sounds

    private fun playSound(s: Sound) {
        if (!engine.play(s.id, audioFile(s), s.volume)) toast("Could not play \"${s.name}\" (file missing?)")
    }

    private fun showSoundMenu(s: Sound) {
        val acts = ArrayList<Act>()
        acts.add(Act("Play") { playSound(s) })
        acts.add(Act("Volume\u2026") { volumeDialog(s) })
        acts.add(Act("Edit name\u2026") { renameDialog(s) })
        acts.add(Act("Change image\u2026") {
            pendingId = s.id
            pickImage.launch(IMAGE_MIME)
        })
        if (s.imageFile != null) {
            acts.add(Act("Preview image") { previewImage(s) })
            acts.add(Act("Remove image") { removeImage(s) })
        }
        acts.add(Act("Replace audio\u2026") {
            pendingId = s.id
            pickReplace.launch(AUDIO_MIME)
        })
        acts.add(Act("Move to category\u2026") {
            pickCategory { cat ->
                db.updateCategory(s.id, cat)
                refresh()
            }
        })
        acts.add(Act("Delete\u2026") { confirmDelete(s) })

        val titleView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(20), dp(24), dp(8))
        }
        titleView.addView(TextView(this).apply {
            text = s.name
            setTextColor(pal.text)
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
        })
        titleView.addView(TextView(this).apply {
            text = "File: " + s.originalName.ifBlank { s.audioFile }
            setTextColor(pal.sub)
            textSize = 14f
        })
        builder().setCustomTitle(titleView)
            .setItems(acts.map { it.label }.toTypedArray()) { _, i -> acts[i].run() }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun renameDialog(s: Sound) {
        inputDialog("Edit name", s.name, "Sound name") {
            db.updateName(s.id, it)
            refresh()
        }
    }

    private fun volumeDialog(s: Sound) {
        var vol = s.volume
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(8), dp(24), dp(8))
        }
        val label = TextView(this).apply {
            setTextColor(pal.text)
            textSize = 18f
            text = "${(vol * 100).roundToInt()}%"
        }
        val sb = SeekBar(this).apply {
            max = 100
            progress = (vol * 100).roundToInt()
            ui.styleSeek(this)
            setOnSeekBarChangeListener(seekListener({ db.updateVolume(s.id, vol) }) { p ->
                vol = p / 100f
                label.text = "$p%"
                engine.setIndividual(s.id, vol)
            })
        }
        box.addView(label)
        box.addView(sb, LinearLayout.LayoutParams(-1, dp(56)))
        val d = builder().setTitle("Volume \u2013 ${s.name}").setView(box)
            .setPositiveButton("Done", null)
            .setNeutralButton("Test", null)
            .setOnDismissListener {
                db.updateVolume(s.id, vol)
                refresh()
            }
            .create()
        d.show()
        d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
            engine.stopSound(s.id)
            engine.play(s.id, audioFile(s), vol)
        }
    }

    private fun previewImage(s: Sound) {
        val name = s.imageFile ?: return
        val bmp: Bitmap? = ImageLoader.decode(imageFile(name).absolutePath, 512)
        if (bmp == null) {
            toast("Image could not be loaded")
            return
        }
        val iv = ImageView(this).apply {
            setImageBitmap(bmp)
            adjustViewBounds = true
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(dp(16), dp(8), dp(16), dp(8))
        }
        builder().setTitle(s.name).setView(iv).setPositiveButton("Close", null).show()
    }

    private fun removeImage(s: Sound) {
        val name = s.imageFile ?: return
        db.updateImage(s.id, null)
        val f = imageFile(name)
        ImageLoader.evict(f.absolutePath)
        f.delete()
        refresh()
    }

    private fun confirmDelete(s: Sound) {
        confirm("Delete sound?", "\"${s.name}\" and its audio and image will be removed from this device.", "Delete") {
            engine.stopSound(s.id)
            audioFile(s).delete()
            s.imageFile?.let {
                val f = imageFile(it)
                ImageLoader.evict(f.absolutePath)
                f.delete()
            }
            db.deleteSound(s.id)
            refresh()
        }
    }

    // ------------------------------------------------------------------ importing

    private fun nameFrom(display: String) = display.substringBeforeLast('.').ifBlank { display }

    private fun onAudioPicked(uris: List<Uri>) {
        if (uris.isEmpty()) return
        toast("Importing\u2026")
        Thread {
            val ok = ArrayList<AudioStore.Imported>()
            var failed = 0
            for (u in uris) {
                val r = AudioStore.import(this, u)
                if (r != null) ok.add(r) else failed++
            }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                if (failed > 0) toast("$failed file(s) were not valid audio and were skipped.")
                if (ok.size == 1) {
                    showAddDialog(ok[0])
                } else if (ok.size > 1) {
                    val cat: Long? = if (currentCat == ALL) null else currentCat
                    ok.forEach { db.insertSound(nameFrom(it.displayName), it.file.name, it.displayName, cat) }
                    refresh()
                    toast("Added ${ok.size} sounds")
                }
            }
        }.start()
    }

    private fun showAddDialog(imp: AudioStore.Imported) {
        var added = false
        var cat: Long? = if (currentCat == ALL) null else currentCat
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(8), dp(24), dp(8))
        }
        box.addView(TextView(this).apply {
            text = "File: ${imp.displayName}"
            setTextColor(pal.sub)
            textSize = 14f
        })
        val nameEt = ui.edit(nameFrom(imp.displayName), "Sound name")
        box.addView(nameEt, LinearLayout.LayoutParams(-1, dp(56)).apply { topMargin = dp(12) })
        val catBtn = ui.pill("")
        fun catLabel() {
            catBtn.text = "Category: " + (db.categories().firstOrNull { it.id == cat }?.name ?: "All Sounds")
        }
        catLabel()
        catBtn.setOnClickListener {
            pickCategory {
                cat = it
                catLabel()
            }
        }
        box.addView(catBtn, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
        val prev = ui.pill("Preview (tap again to stop)")
        prev.setOnClickListener {
            if (engine.isPlaying(AudioEngine.PREVIEW_ID)) engine.stopSound(AudioEngine.PREVIEW_ID)
            else engine.play(AudioEngine.PREVIEW_ID, imp.file, 1f)
        }
        box.addView(prev, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })

        builder().setTitle("Add sound").setView(box)
            .setPositiveButton("Add") { _, _ ->
                val n = nameEt.text.toString().trim().ifBlank { nameFrom(imp.displayName) }
                db.insertSound(n, imp.file.name, imp.displayName, cat)
                added = true
                refresh()
            }
            .setNegativeButton("Cancel", null)
            .setOnDismissListener {
                engine.stopSound(AudioEngine.PREVIEW_ID)
                if (!added) imp.file.delete()
            }
            .show()
    }

    private fun onReplacePicked(uri: Uri) {
        val id = pendingId
        Thread {
            val r = AudioStore.import(this, uri)
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                val s = db.sound(id)
                if (r == null || s == null) {
                    r?.file?.delete()
                    toast("That file is not valid audio.")
                    return@runOnUiThread
                }
                engine.stopSound(id)
                val old = audioFile(s)
                db.updateAudio(id, r.file.name, r.displayName)
                old.delete()
                refresh()
                toast("Audio replaced")
            }
        }.start()
    }

    private fun onImagePicked(uri: Uri) {
        val id = pendingId
        Thread {
            val saved = ImageStore.saveFromUri(this, uri)
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                val s = db.sound(id)
                if (saved == null || s == null) {
                    if (saved != null) imageFile(saved).delete()
                    toast("That image could not be loaded.")
                    return@runOnUiThread
                }
                s.imageFile?.let {
                    val f = imageFile(it)
                    ImageLoader.evict(f.absolutePath)
                    f.delete()
                }
                db.updateImage(id, saved)
                refresh()
            }
        }.start()
    }

    // ------------------------------------------------------------------ categories

    private fun showCategories() {
        val cats = db.categories()
        val labels = cats.map { it.name } + "+ New category"
        builder().setTitle("Categories")
            .setItems(labels.toTypedArray()) { _, i ->
                if (i == cats.size) newCategory() else categoryActions(cats[i])
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun newCategory() {
        inputDialog("New category", "", "Category name") {
            currentCat = db.addCategory(it)
            prefs.lastCategory = currentCat
            refresh()
        }
    }

    private fun categoryActions(c: Category) {
        val acts = listOf(
            Act("Rename\u2026") {
                inputDialog("Rename category", c.name, "Category name") {
                    db.renameCategory(c.id, it)
                    refresh()
                }
            },
            Act("Delete\u2026") {
                confirm("Delete category?", "\"${c.name}\" will be removed. Its sounds are kept and stay in All Sounds.", "Delete") {
                    db.deleteCategory(c.id)
                    if (currentCat == c.id) {
                        currentCat = ALL
                        prefs.lastCategory = ALL
                    }
                    refresh()
                }
            }
        )
        builder().setTitle(c.name)
            .setItems(acts.map { it.label }.toTypedArray()) { _, i -> acts[i].run() }
            .setNegativeButton("Close", null)
            .show()
    }

    // ------------------------------------------------------------------ settings

    private fun showSettings() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(8), dp(24), dp(16))
        }
        val sv = ScrollView(this).apply { addView(box) }

        fun label(t: String) = TextView(this).apply {
            text = t
            setTextColor(pal.sub)
            textSize = 14f
            letterSpacing = 0.08f
            setPadding(0, dp(18), 0, dp(4))
        }

        fun body(t: String) = TextView(this).apply {
            text = t
            setTextColor(pal.text)
            textSize = 16f
        }

        // master volume
        box.addView(label("MASTER VOLUME"))
        val ms = SeekBar(this).apply {
            max = 100
            progress = (prefs.masterVolume * 100).roundToInt()
            ui.styleSeek(this)
            setOnSeekBarChangeListener(seekListener { p -> setMaster(p / 100f) })
        }
        box.addView(ms, LinearLayout.LayoutParams(-1, dp(56)))

        // audio
        box.addView(label("AUDIO"))
        val boostText = body("Boost: ${prefs.boostDb} dB")
        box.addView(boostText)
        val boost = SeekBar(this).apply {
            max = 12
            progress = prefs.boostDb
            ui.styleSeek(this)
            setOnSeekBarChangeListener(seekListener { p ->
                prefs.boostDb = p
                boostText.text = "Boost: $p dB (applies to the next sound you play)"
            })
        }
        box.addView(boost, LinearLayout.LayoutParams(-1, dp(56)))
        box.addView(TextView(this).apply {
            text = "Extra gain can help the headset microphone pick sounds up from the speakers. High values may distort."
            setTextColor(pal.sub)
            textSize = 13f
        })
        val focus = SwitchCompat(this).apply {
            text = "Request audio focus while playing (can lower other apps' volume)"
            setTextColor(pal.text)
            textSize = 16f
            isChecked = prefs.useAudioFocus
            setOnCheckedChangeListener { _, checked -> prefs.useAudioFocus = checked }
            setPadding(0, dp(12), 0, dp(12))
        }
        box.addView(focus, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        box.addView(TextView(this).apply {
            text = "Quest does not let apps send audio into another app's microphone. Other players only hear " +
                "these sounds if your headset microphone picks them up acoustically. " +
                "See documentation/AUDIO_ROUTING.md in the project."
            setTextColor(pal.sub)
            textSize = 13f
        })

        // theme
        box.addView(label("THEME ACCENT"))
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        Palette.NAMES.forEachIndexed { i, n ->
            val p = ui.pill(n, filled = prefs.accent == i)
            p.setOnClickListener {
                prefs.accent = i
                recreate()
            }
            row.addView(p, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(6) })
        }
        box.addView(row)

        // storage
        box.addView(label("STORAGE"))
        box.addView(body(
            "${db.countSounds()} sounds\nAudio: ${Storage.formatSize(Storage.sizeOf(Storage.audioDir(this)))}" +
                "\nImages: ${Storage.formatSize(Storage.sizeOf(Storage.imagesDir(this)))}"
        ))
        val clear = ui.pill("Clear all application data", danger = true)
        clear.setOnClickListener {
            confirm(
                "Clear all data?",
                "This permanently deletes every sound, image and category and resets all settings.",
                "Delete everything"
            ) {
                engine.stopAll()
                db.clearAll()
                Storage.wipe(this)
                ImageLoader.clear()
                prefs.clearAll()
                currentCat = ALL
                recreate()
            }
        }
        box.addView(clear, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })

        // version
        val version = try {
            packageManager.getPackageInfo(packageName, 0).versionName ?: "?"
        } catch (e: Exception) {
            "?"
        }
        box.addView(label("ABOUT"))
        box.addView(body("Coolio Sound Board v$version"))

        builder().setTitle("Settings").setView(sv).setPositiveButton("Close", null).show()
    }
}
