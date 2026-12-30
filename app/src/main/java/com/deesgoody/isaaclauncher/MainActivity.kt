package com.deesgoody.isaaclauncher

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import java.io.File
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream

data class IsaacEntry(val id: Int, val name: String, val cat: String, val isActive: Boolean = false)

class MainActivity : AppCompatActivity() {
    private val modsDir = File("/sdcard/Android/media/com.tboi.rebirth/mods")
    private val modsTxt = File(modsDir, "mods.txt")
    private lateinit var listContainer: LinearLayout
    private var pendingTargetFile: File? = null

    private val catalog = listOf(
        // Demon-Girl & Top Pets
        IsaacEntry(417, "Succubus (Damage Aura)", "Demon Girls"),
        IsaacEntry(360, "Incubus (Copies Tears)", "Demon Girls"),
        IsaacEntry(698, "Twisted Pair (2 Mini Incubus)", "Demon Girls"),
        IsaacEntry(113, "Demon Baby (Auto-Shoots)", "Demon Girls"),
        IsaacEntry(679, "Lil Abaddon (Brimstone Ring)", "Demon Girls"),
        IsaacEntry(526, "7 Seals (Harbinger Locusts)", "Demon Girls"),
        IsaacEntry(10,  "Sister Maggy", "Demon Girls"),
        IsaacEntry(388, "Seraphim", "Demon Girls"),
        IsaacEntry(652, "Fruity Plum", "Demon Girls"),
        IsaacEntry(581, "Psy Fly (Blocks All Shots)", "Demon Girls"),
        // Permanent OP Damage & Tear Multipliers (Auto costume="")
        IsaacEntry(247, "BFFS! (2x Pet Size & Damage)", "OP Buffs"),
        IsaacEntry(562, "Rock Bottom (Stats Never Drop)", "OP Buffs"),
        IsaacEntry(182, "Sacred Heart (2.3x Dmg + Homing)", "OP Buffs"),
        IsaacEntry(118, "Brimstone (Blood Laser)", "OP Buffs"),
        IsaacEntry(331, "Godhead (Homing Aura Tears)", "OP Buffs"),
        IsaacEntry(395, "Tech X (Laser Rings)", "OP Buffs"),
        IsaacEntry(678, "C Section (Homing Fetus Tears)", "OP Buffs"),
        IsaacEntry(245, "20/20 (Double Shot)", "OP Buffs"),
        IsaacEntry(153, "Mutant Spider (Quad Shot)", "OP Buffs"),
        IsaacEntry(169, "Polyphemus (Mega Damage)", "OP Buffs"),
        IsaacEntry(330, "Soy Milk (Max Fire Rate)", "OP Buffs"),
        IsaacEntry(415, "Crown of Light (2x Damage)", "OP Buffs"),
        IsaacEntry(3,   "Spoon Bender (Strong Homing)", "OP Buffs"),
        IsaacEntry(373, "Dead Eye (Stacking Damage)", "OP Buffs"),
        IsaacEntry(531, "Haemolacria (Burst Tears)", "OP Buffs"),
        IsaacEntry(621, "Red Stew (Massive Dmg Boost)", "OP Buffs"),
        // 0-Cooldown Active Abilities
        IsaacEntry(357, "Box of Friends (Duplicate Pets)", "OP Actives", true),
        IsaacEntry(123, "Monster Manual (Summon Pet)", "OP Actives", true),
        IsaacEntry(712, "Lemegeton (Summon Item Wisp)", "OP Actives", true),
        IsaacEntry(705, "Dark Arts (Shadow Dash)", "OP Actives", true),
        IsaacEntry(706, "Abyss (Summon Locusts)", "OP Actives", true),
        IsaacEntry(711, "Flip (Reroll Pedestals)", "OP Actives", true),
        IsaacEntry(723, "Spindown Dice (Target Items)", "OP Actives", true),
        IsaacEntry(628, "Death Certificate (Pick Any Item)", "OP Actives", true),
        IsaacEntry(636, "R Key (Restart Keeping Items)", "OP Actives", true),
        IsaacEntry(625, "Mega Mush (Giant Invincible)", "OP Actives", true),
        IsaacEntry(263, "Clear Rune (Infinite Runes)", "OP Actives", true),
        IsaacEntry(105, "The D6 (Reroll Items)", "OP Actives", true),
        IsaacEntry(45,  "Yum Heart (Infinite Heal)", "OP Actives", true)
    )

    private val pickAssetFile = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val target = pendingTargetFile ?: return@registerForActivityResult
        if (uri != null) {
            target.parentFile?.mkdirs()
            contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
            Toast.makeText(this, "Imported ${target.name}!", Toast.LENGTH_SHORT).show()
        }
    }

    private val pickZipMod = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) importZipArchive(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageManager()) {
            startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")))
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#111116"))
            setPadding(20, 20, 20, 20)
        }

        val topBar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val btnCreate = Button(this).apply {
            text = "+ OP FORGE"
            textSize = 12f
            setBackgroundColor(Color.parseColor("#6A1B9A"))
            setTextColor(Color.WHITE)
            setOnClickListener { showCreateModDialog() }
        }
        val btnZip = Button(this).apply {
            text = "IMPORT .ZIP"
            textSize = 12f
            setBackgroundColor(Color.parseColor("#1565C0"))
            setTextColor(Color.WHITE)
            setOnClickListener { pickZipMod.launch("application/zip") }
        }
        val btnLaunch = Button(this).apply {
            text = "▶ LAUNCH"
            textSize = 12f
            setBackgroundColor(Color.parseColor("#2E7D32"))
            setTextColor(Color.WHITE)
            setOnClickListener { launchIsaac() }
        }
        topBar.addView(btnCreate, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = 8 })
        topBar.addView(btnZip, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = 8 })
        topBar.addView(btnLaunch, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(topBar)

        val hint = TextView(this).apply {
            text = "Keep [SKINS] at top • Tap EDIT on any mod for XML/Sprites/Music"
            setTextColor(Color.LTGRAY)
            textSize = 11f
            setPadding(0, 10, 0, 10)
        }
        root.addView(hint)

        val scroll = ScrollView(this)
        listContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(listContainer)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        setContentView(root)
        refreshModList()
    }
    private fun inspectModBadges(folder: File): String {
        val files = folder.walkTopDown().filter { it.isFile }.toList()
        val hasSkins = files.any { it.extension.equals("png", true) || it.extension.equals("anm2", true) }
        val hasPlayersXml = files.any { it.name.equals("players.xml", true) }
        val hasXml = files.any { it.extension.equals("xml", true) && !it.name.equals("players.xml", true) }
        val tags = mutableListOf<String>()
        if (hasSkins) tags.add("SKINS")
        if (hasXml) tags.add("BUFFS/POOLS")
        if (hasPlayersXml) tags.add("WARN: players.xml")
        return if (tags.isEmpty()) "EMPTY" else tags.joinToString(" • ")
    }

    private fun importZipArchive(uri: Uri) {
        val modName = "ImportedMod_${System.currentTimeMillis() % 10000}"
        val destDir = File(modsDir, modName).apply { mkdirs() }
        var hasSkins = false
        var hasPlayersXml = false

        contentResolver.openInputStream(uri)?.use { raw ->
            ZipInputStream(raw).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val cleanPath = entry.name.substringAfter("resources/", missingDelimiterValue = entry.name)
                    val outFile = if (entry.name.contains("resources")) File(destDir, entry.name.substring(entry.name.indexOf("resources"))) else File(destDir, entry.name)
                    if (entry.isDirectory) outFile.mkdirs()
                    else {
                        outFile.parentFile?.mkdirs()
                        outFile.outputStream().use { out -> zis.copyTo(out) }
                        if (outFile.extension.equals("png", true) || outFile.extension.equals("anm2", true)) hasSkins = true
                        if (outFile.name.equals("players.xml", true)) hasPlayersXml = true
                    }
                    entry = zis.nextEntry
                }
            }
        }

        val statusMsg = buildString {
            append("Extracted to: $modName\n")
            append(if (hasSkins) "✓ Contains Character/Boss Skins\n" else "• No Skins Detected\n")
            append(if (hasPlayersXml) "⚠ Contains players.xml (can override skins or cause instant-death!)" else "✓ Safe (no players.xml)")
        }

        AlertDialog.Builder(this)
            .setTitle("Mod Scan Report")
            .setMessage(statusMsg)
            .setPositiveButton(if (hasPlayersXml) "Strip players.xml & Enable" else "Enable Mod") { _, _ ->
                if (hasPlayersXml) {
                    destDir.walkTopDown().filter { it.name.equals("players.xml", true) }.forEach { it.delete() }
                }
                val order = readOrder()
                if (hasSkins) order.add(0, true to modName) else order.add(true to modName)
                saveOrder(order)
                refreshModList()
            }
            .setNegativeButton("Delete") { _, _ -> destDir.deleteRecursively() }
            .show()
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
            val folder = File(modsDir, name)
            val badgeText = inspectModBadges(folder)

            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundColor(Color.parseColor("#1E1E26"))
                setPadding(14, 10, 14, 10)
            }
            val sw = Switch(this).apply {
                isChecked = enabled
                setOnCheckedChangeListener { _, isChecked ->
                    val updated = readOrder(); updated[idx] = isChecked to name; saveOrder(updated)
                }
            }
            val textCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(10, 0, 6, 0) }
            val title = TextView(this).apply { text = name; setTextColor(Color.WHITE); textSize = 14f }
            val sub = TextView(this).apply {
                text = badgeText
                setTextColor(if (badgeText.contains("WARN")) Color.parseColor("#FF5252") else Color.parseColor("#80CBC4"))
                textSize = 10f
            }
            textCol.addView(title); textCol.addView(sub)

            val btnEdit = Button(this).apply {
                text = "EDIT"; textSize = 11f
                setOnClickListener { showModFilesDialog(folder) }
            }
            val btnUp = Button(this).apply {
                text = "↑"
                setOnClickListener {
                    if (idx > 0) {
                        val u = readOrder(); val t = u[idx - 1]; u[idx - 1] = u[idx]; u[idx] = t
                        saveOrder(u); refreshModList()
                    }
                }
            }
            val btnDown = Button(this).apply {
                text = "↓"
                setOnClickListener {
                    if (idx < items.size - 1) {
                        val u = readOrder(); val t = u[idx + 1]; u[idx + 1] = u[idx]; u[idx] = t
                        saveOrder(u); refreshModList()
                    }
                }
            }
            row.addView(sw)
            row.addView(textCol, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(btnEdit); row.addView(btnUp); row.addView(btnDown)
            listContainer.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 10 })
        }
    }

    private fun openCatalogPicker(selectedIds: MutableSet<Int>, onDone: () -> Unit) {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(28, 16, 28, 10) }
        val search = EditText(this).apply { hint = "Search pets, buffs, or actives..." }
        val scroll = ScrollView(this)
        val checksLayout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(checksLayout)
        box.addView(search)
        box.addView(scroll, LinearLayout.LayoutParams(-1, 650))

        fun renderFilter(q: String) {
            checksLayout.removeAllViews()
            catalog.filter { q.isEmpty() || it.name.contains(q, true) || it.cat.contains(q, true) }.forEach { item ->
                val cb = CheckBox(this).apply {
                    text = "[${item.cat}] ${item.name} (#${item.id})"
                    isChecked = selectedIds.contains(item.id)
                    setOnCheckedChangeListener { _, checked ->
                        if (checked) selectedIds.add(item.id) else selectedIds.remove(item.id)
                    }
                }
                checksLayout.addView(cb)
            }
        }
        renderFilter("")
        search.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) = renderFilter(s?.toString() ?: "")
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })

        AlertDialog.Builder(this)
            .setTitle("Pick Permanent Buffs & Pets")
            .setView(box)
            .setPositiveButton("Apply") { _, _ -> onDone() }
            .show()
    }
    private fun writeSafeOneHpEntities(resDlc3: File, resBase: File) {
        val apk = File("/sdcard/Download/TBOI-RepentanceI-v1-77.apk")
        if (!apk.exists()) return
        try {
            ZipFile(apk).use { z ->
                val entry = z.entries().toList().filter { it.name.endsWith("entities2.xml") }.maxByOrNull { it.name } ?: return
                val raw = z.getInputStream(entry).bufferedReader().readText()
                val mobLines = Regex("]*>").findAll(raw).mapNotNull { m ->
                    val tag = m.value
                    if (tag.contains("boss=\"1\"") || Regex("\\bid=\"(1|2|3|4|5|6|7|8|9|1000)\"").containsMatchIn(tag)) null
                    else tag.replace(Regex("\\bbaseHP=\"[0-9.]+\""), "baseHP=\"1\"").replace(Regex("\\bstageHP=\"[0-9.]+\""), "stageHP=\"0\"")
                }.joinToString("\n")
                val outXml = "<entities anm2root=\"gfx/\" version=\"5\">\n$mobLines\n</entities>"
                File(resDlc3, "entities2.xml").writeText(outXml)
                File(resBase, "entities2.xml").writeText(outXml)
            }
        } catch (_: Exception) {}
    }

    private fun showCreateModDialog() {
        val selectedIds = mutableSetOf(113, 360, 417, 526, 679, 698, 247, 357)
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(32, 20, 32, 10) }
        val nameInput = EditText(this).apply { hint = "Mod name (e.g. GodModePets)" }
        val summaryLbl = TextView(this).apply { text = "Selected: ${selectedIds.size} items (Demon Girls + BFFS + Box of Friends)"; textSize = 12f }

        val presetRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val btnPresetPets = Button(this).apply {
            text = "PET ARMY"
            textSize = 11f
            setOnClickListener {
                selectedIds.clear(); selectedIds.addAll(listOf(113, 360, 417, 526, 679, 698, 247, 357, 581))
                summaryLbl.text = "Selected: ${selectedIds.size} items (OP Demon-Girl Pet Army)"
            }
        }
        val btnPresetGod = Button(this).apply {
            text = "GOD DPS + PETS"
            textSize = 11f
            setOnClickListener {
                selectedIds.clear(); selectedIds.addAll(listOf(113, 360, 417, 698, 247, 562, 182, 118, 678, 245, 581))
                summaryLbl.text = "Selected: ${selectedIds.size} items (God DPS + Demon Girls)"
            }
        }
        val btnPick = Button(this).apply {
            text = "PICK LIST"
            textSize = 11f
            setOnClickListener { openCatalogPicker(selectedIds) { summaryLbl.text = "Selected: ${selectedIds.size} custom items" } }
        }
        presetRow.addView(btnPresetPets); presetRow.addView(btnPresetGod); presetRow.addView(btnPick)

        val chkStripCostumes = CheckBox(this).apply { text = "Strip Item Hats/Costumes (Keep Skins 100% Clean)"; isChecked = true }
        val chkInfinite = CheckBox(this).apply { text = "0-Cooldown Infinite Active Abilities"; isChecked = true }
        val chkRunes = CheckBox(this).apply { text = "Runes & Soul Stones Only (Jera, Soul of Lilith)"; isChecked = true }
        val chkNoCurses = CheckBox(this).apply { text = "Disable All Floor Curses"; isChecked = true }
        val chkOneHp = CheckBox(this).apply { text = "1-HP Regular Enemies (Keeps Boss Skins Safe)"; isChecked = false }

        layout.addView(nameInput); layout.addView(presetRow); layout.addView(summaryLbl)
        layout.addView(chkStripCostumes); layout.addView(chkInfinite); layout.addView(chkRunes)
        layout.addView(chkNoCurses); layout.addView(chkOneHp)
        AlertDialog.Builder(this)
            .setTitle("OP Mod Forge")
            .setView(ScrollView(this).apply { addView(layout) })
            .setPositiveButton("Build Mod") { _, _ ->
                val rawName = nameInput.text.toString().trim().replace(Regex("[^a-zA-Z0-9_-]"), "")
                if (rawName.isEmpty() || selectedIds.isEmpty()) return@setPositiveButton
                val modFolder = File(modsDir, rawName)
                val resDlc3 = File(modFolder, "resources-dlc3").apply { mkdirs() }
                val resBase = File(modFolder, "resources").apply { mkdirs() }

                File(modFolder, "mod.json").writeText("""{"name":"$rawName","description":"OP Mod built with Isaac Mod Launcher v2.1"}""")

                val pools = listOf("treasure","shop","boss","devil","angel","secret","library","shellGame","goldenChest","redChest","beggar","demonBeggar","curse","keyMaster","batteryBum","momsChest","greedTreasure","greedBoss","greedShop","greedDevil","greedAngel","greedCurse","greedSecret","craneGame","ultraSecret","bombBum","planetarium","oldChest","babyShop","woodenChest","rottenBeggar")
                val poolXml = buildString {
                    append("<ItemPools>\n")
                    for (p in pools) {
                        append("  <Pool Name=\"$p\">\n")
                        for (id in selectedIds) append("    <Item Id=\"$id\" Weight=\"25\" DecreaseBy=\"0\" RemoveOn=\"0.0\" />\n")
                        append("  </Pool>\n")
                    }
                    append("</ItemPools>")
                }
                File(resDlc3, "itempools.xml").writeText(poolXml)
                File(resBase, "itempools.xml").writeText(poolXml)

                val itemLines = mutableListOf<String>()
                if (chkStripCostumes.isChecked) {
                    catalog.filter { !it.isActive && selectedIds.contains(it.id) }.forEach {
                        itemLines.add("""  <passive id="${it.id}" name="${it.name}" costume="" />""")
                    }
                }
                if (chkInfinite.isChecked) {
                    val actives = (catalog.filter { it.isActive }.map { it.id } + listOf(33,34,35,36,37,38,44,49,58,78,83,84,85,97,102,127,130,133,135,145,146,158,160,164,166,175,181,283,284,285,286,287,288,289,292,293,297,347,348,349,351,386,406,419,422,437,439,441,476,477,479,485,488,489,490,510,512,515,516,521,523,527,536,545,556,557,577,580,584,585,609,622,638,640,642,650,685,687,704,710,713,714,715,720,722,728,729)).distinct()
                    actives.forEach { itemLines.add("""  <active id="$it" costume="" maxcharges="0" />""") }
                }
                if (itemLines.isNotEmpty()) {
                    val iXml = "<items gfxroot=\"gfx/items/\" version=\"1\">\n${itemLines.joinToString("\n")}\n</items>"
                    File(resDlc3, "items.xml").writeText(iXml)
                    File(resBase, "items.xml").writeText(iXml)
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

                if (chkOneHp.isChecked) writeSafeOneHpEntities(resDlc3, resBase)

                val order = readOrder()
                order.add(true to rawName)
                saveOrder(order)
                refreshModList()
                Toast.makeText(this, "Built OP mod: $rawName!", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
    private fun showModFilesDialog(modFolder: File) {
        val xmlFiles = modFolder.walkTopDown().filter { it.isFile && (it.extension == "xml" || it.extension == "json") }.toList()
        val options = xmlFiles.map { "Edit: ${it.relativeTo(modFolder).path}" } + listOf("Swap Wisp Sprite (.png)", "Import Boss Music (.ogg)", "Strip players.xml (Fix Skins)", "Delete Mod")

        AlertDialog.Builder(this)
            .setTitle("${modFolder.name} (${inspectModBadges(modFolder)})")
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
                            refreshModList()
                        }
                        .setNegativeButton("Cancel", null)
                        .show()
                } else if (which == xmlFiles.size) {
                    pendingTargetFile = File(modFolder, "resources-dlc3/gfx/familiar/familiar_237_itemwisp.png")
                    pickAssetFile.launch("image/png")
                } else if (which == xmlFiles.size + 1) {
                    pendingTargetFile = File(modFolder, "resources/music/basic boss fight.ogg")
                    pickAssetFile.launch("audio/*")
                } else if (which == xmlFiles.size + 2) {
                    modFolder.walkTopDown().filter { it.name.equals("players.xml", true) }.forEach { it.delete() }
                    refreshModList()
                    Toast.makeText(this, "Removed players.xml!", Toast.LENGTH_SHORT).show()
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
