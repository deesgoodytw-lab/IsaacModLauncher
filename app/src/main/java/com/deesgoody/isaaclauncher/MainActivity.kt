package com.deesgoody.isaaclauncher

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.Gravity
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import java.io.File

class MainActivity : AppCompatActivity() {
    private val modsDir = File("/sdcard/Android/media/com.tboi.rebirth/mods")
    private val modsTxt = File(modsDir, "mods.txt")
    private lateinit var listContainer: LinearLayout
    private var pendingSpriteTarget: File? = null

    private val pickPng = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val target = pendingSpriteTarget ?: return@registerForActivityResult
        if (uri != null) {
            target.parentFile?.mkdirs()
            contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
            Toast.makeText(this, "Replaced ${target.name}!", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        checkStoragePermission()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#141418"))
            setPadding(24, 24, 24, 24)
        }

        val topBar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val btnCreate = Button(this).apply {
            text = "+ NEW MOD"
            setOnClickListener { showCreateModDialog() }
        }
        val btnLaunch = Button(this).apply {
            text = "▶ LAUNCH ISAAC"
            setBackgroundColor(Color.parseColor("#2E7D32"))
            setTextColor(Color.WHITE)
            setOnClickListener { launchIsaac() }
        }
        topBar.addView(btnCreate, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = 12 })
        topBar.addView(btnLaunch, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(topBar)

        val hint = TextView(this).apply {
            text = "Top of list = highest priority (keep skin packs at top)"
            setTextColor(Color.LTGRAY)
            textSize = 12f
            setPadding(0, 14, 0, 14)
        }
        root.addView(hint)

        val scroll = ScrollView(this)
        listContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(listContainer)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        setContentView(root)
        refreshModList()
    }

    private fun checkStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageManager()) {
            startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")))
        }
    }

    private fun readOrder(): MutableList<Pair<Boolean, String>> {
        val folders = modsDir.listFiles()?.filter { it.isDirectory }?.map { it.name }?.toMutableSet() ?: mutableSetOf()
        val result = mutableListOf<Pair<Boolean, String>>()
        if (modsTxt.exists()) {
            modsTxt.readLines().forEach { line ->
                val t = line.trim()
                if (t.startsWith("on ") || t.startsWith("off ")) {
                    val on = t.startsWith("on ")
                    val name = t.substringAfter(" ").trim()
                    if (folders.remove(name)) result.add(on to name)
                }
            }
        }
        folders.sorted().forEach { result.add(true to it) }
        return result
    }

    private fun saveOrder(list: List<Pair<Boolean, String>>) {
        modsDir.mkdirs()
        modsTxt.writeText(list.joinToString("\n") { (on, name) -> "${if (on) "on" else "off"} $name" } + "\n")
    }

    private fun refreshModList() {
        listContainer.removeAllViews()
        val items = readOrder()
        saveOrder(items)

        items.forEachIndexed { idx, (enabled, name) ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundColor(Color.parseColor("#22222A"))
                setPadding(18, 14, 18, 14)
            }
            val sw = Switch(this).apply {
                isChecked = enabled
                setOnCheckedChangeListener { _, isChecked ->
                    val updated = readOrder()
                    updated[idx] = isChecked to name
                    saveOrder(updated)
                }
            }
            val title = TextView(this).apply {
                text = name
                setTextColor(Color.WHITE)
                textSize = 14f
                setPadding(12, 0, 8, 0)
            }
            val btnEdit = Button(this).apply {
                text = "EDIT"
                textSize = 11f
                setOnClickListener { showModFilesDialog(File(modsDir, name)) }
            }
            val btnUp = Button(this).apply {
                text = "↑"
                setOnClickListener {
                    if (idx > 0) {
                        val updated = readOrder()
                        val tmp = updated[idx - 1]; updated[idx - 1] = updated[idx]; updated[idx] = tmp
                        saveOrder(updated); refreshModList()
                    }
                }
            }
            val btnDown = Button(this).apply {
                text = "↓"
                setOnClickListener {
                    val updated = readOrder()
                    if (idx < updated.size - 1) {
                        val tmp = updated[idx + 1]; updated[idx + 1] = updated[idx]; updated[idx] = tmp
                        saveOrder(updated); refreshModList()
                    }
                }
            }
            row.addView(sw)
            row.addView(title, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(btnEdit)
            row.addView(btnUp)
            row.addView(btnDown)
            listContainer.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 10 })
        }
    }
    private fun showCreateModDialog() {
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(36, 24, 36, 12) }
        val nameInput = EditText(this).apply { hint = "Mod folder name (e.g. CustomPets)" }
        val idsInput = EditText(this).apply {
            hint = "Item/Pet IDs (comma separated)"
            setText("113, 360, 417, 526, 679, 698")
        }
        val chkInfinite = CheckBox(this).apply { text = "Infinite Active Charges (0 cooldown)"; isChecked = true }
        val chkRunes = CheckBox(this).apply { text = "Runes & Soul Stones Only"; isChecked = true }
        val chkNoCurses = CheckBox(this).apply { text = "Disable All Floor Curses"; isChecked = true }

        layout.addView(nameInput); layout.addView(idsInput)
        layout.addView(chkInfinite); layout.addView(chkRunes); layout.addView(chkNoCurses)

        AlertDialog.Builder(this)
            .setTitle("Create Custom Isaac Mod")
            .setView(layout)
            .setPositiveButton("Create") { _, _ ->
                val rawName = nameInput.text.toString().trim().replace(Regex("[^a-zA-Z0-9_-]"), "")
                if (rawName.isEmpty()) return@setPositiveButton
                val modFolder = File(modsDir, rawName)
                val resDlc3 = File(modFolder, "resources-dlc3").apply { mkdirs() }
                val resBase = File(modFolder, "resources").apply { mkdirs() }

                File(modFolder, "mod.json").writeText("""{"name":"$rawName","description":"Created with Isaac Mod Launcher"}""")

                val ids = idsInput.text.toString().split(",").mapNotNull { it.trim().toIntOrNull() }
                if (ids.isNotEmpty()) {
                    val pools = listOf("treasure","shop","boss","devil","angel","secret","library","shellGame","goldenChest","redChest","beggar","demonBeggar","curse","keyMaster","batteryBum","momsChest","greedTreasure","greedBoss","greedShop","greedDevil","greedAngel","greedCurse","greedSecret","craneGame","ultraSecret","bombBum","planetarium","oldChest","babyShop","woodenChest","rottenBeggar")
                    val xml = buildString {
                        append("<ItemPools>\n")
                        for (p in pools) {
                            append("  <Pool Name=\"$p\">\n")
                            for (id in ids) append("    <Item Id=\"$id\" Weight=\"20\" DecreaseBy=\"0\" RemoveOn=\"0.0\" />\n")
                            append("  </Pool>\n")
                        }
                        append("</ItemPools>")
                    }
                    File(resDlc3, "itempools.xml").writeText(xml)
                    File(resBase, "itempools.xml").writeText(xml)
                }

                if (chkRunes.isChecked) {
                    val pXml = """<pocketitems><rune id="32" name="Hagalaz"/><rune id="33" name="Jera"/><rune id="34" name="Ehwaz"/><rune id="35" name="Dagaz"/><rune id="36" name="Ansuz"/><rune id="37" name="Perthro"/><rune id="38" name="Berkano"/><rune id="39" name="Algiz"/><rune id="40" name="Blank Rune"/><rune id="41" name="Black Rune"/><rune id="81" name="Soul of Isaac"/><rune id="89" name="Soul of Lilith"/><rune id="92" name="Soul of the Keeper"/></pocketitems>"""
                    File(resDlc3, "pocketitems.xml").writeText(pXml)
                    File(resBase, "pocketitems.xml").writeText(pXml)
                }

                if (chkNoCurses.isChecked) {
                    val cXml = "<curses>" + (1..8).joinToString("") { """<curse id="${1 shl (it - 1)}" name=""/>""" } + "</curses>"
                    File(resDlc3, "curses.xml").writeText(cXml)
                    File(resBase, "curses.xml").writeText(cXml)
                }

                if (chkInfinite.isChecked) {
                    val actives = listOf(33,34,35,36,37,38,44,45,49,58,78,83,84,85,97,102,105,123,127,130,133,135,145,146,158,160,164,166,175,181,263,283,284,285,286,287,288,289,292,293,297,347,348,349,351,357,386,406,419,422,437,439,441,476,477,479,485,488,489,490,510,512,515,516,521,523,527,536,545,556,557,577,580,584,585,609,622,625,628,636,638,640,642,650,685,687,704,705,706,710,711,712,713,714,715,720,722,723,728,729)
                    val iXml = "<items gfxroot=\"gfx/items/\" version=\"1\">\n" + actives.joinToString("\n") { """  <active id="$it" maxcharges="0"/>""" } + "\n</items>"
                    File(resDlc3, "items.xml").writeText(iXml)
                    File(resBase, "items.xml").writeText(iXml)
                }

                val order = readOrder()
                order.add(true to rawName)
                saveOrder(order)
                refreshModList()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showModFilesDialog(modFolder: File) {
        val xmlFiles = modFolder.walkTopDown().filter { it.isFile && (it.extension == "xml" || it.extension == "json") }.toList()
        val options = xmlFiles.map { "Edit: ${it.relativeTo(modFolder).path}" } + listOf("Swap Wisp Sprite (PNG)", "Delete Mod")

        AlertDialog.Builder(this)
            .setTitle(modFolder.name)
            .setItems(options.toTypedArray()) { _, which ->
                if (which < xmlFiles.size) {
                    val file = xmlFiles[which]
                    val editor = EditText(this).apply { setText(file.readText()); textSize = 12f }
                    AlertDialog.Builder(this)
                        .setTitle(file.name)
                        .setView(ScrollView(this).apply { addView(editor) })
                        .setPositiveButton("Save") { _, _ ->
                            file.writeText(editor.text.toString())
                            File(modFolder, "resources/${file.name}").takeIf { it.parentFile.exists() }?.writeText(editor.text.toString())
                            Toast.makeText(this, "Saved ${file.name}", Toast.LENGTH_SHORT).show()
                        }
                        .setNegativeButton("Cancel", null)
                        .show()
                } else if (which == xmlFiles.size) {
                    pendingSpriteTarget = File(modFolder, "resources-dlc3/gfx/familiar/familiar_237_itemwisp.png")
                    pickPng.launch("image/png")
                } else {
                    modFolder.deleteRecursively()
                    refreshModList()
                }
            }
            .show()
    }

    private fun launchIsaac() {
        val intent = packageManager.getLaunchIntentForPackage("com.tboi.rebirth")
        if (intent != null) startActivity(intent)
        else Toast.makeText(this, "Isaac (com.tboi.rebirth) not found!", Toast.LENGTH_SHORT).show()
    }
}
