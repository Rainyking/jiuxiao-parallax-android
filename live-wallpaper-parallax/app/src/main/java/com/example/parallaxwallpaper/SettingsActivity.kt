package com.example.parallaxwallpaper

import android.app.Activity
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SettingsActivity : Activity() {
    companion object {
        const val PREFERENCES = "parallax_prefs"
        const val PREFS_NAME = PREFERENCES
        const val ASSETS_VERSION = "assets_version"
        const val EFFECT = "effect"
        const val EFFECT_NONE = "none"
        const val EFFECT_SNOW = "snow"
        const val EFFECT_CHERRY = "cherry"
        const val DEPTH_STRENGTH = "depth_strength"
        const val KEY_DEPTH_STRENGTH = DEPTH_STRENGTH
        const val WAR_ENABLED = "war_enabled"
        const val WORLD_MODE = "world_mode"
        const val MODE_OPEN_WORLD = "open_world"
        const val MODE_DUNGEON = "dungeon"
        const val MODE_INFINITE_TOWER = "infinite_tower"
        const val LAYER_BACKGROUND = "layer_background"
        const val LAYER_GLOW = "layer_glow"
        const val LAYER_FOREGROUND = "layer_foreground"
        const val MIN_DEPTH = 0.5f
        const val MAX_DEPTH = 2.0f
        const val STEP_SIZE = 0.05f
        const val DEFAULT_DEPTH = 1.0f
        private const val PICK_IMAGE_REQUEST = 4101
        private const val EXPORT_BACKUP_REQUEST = 4102
        private const val IMPORT_BACKUP_REQUEST = 4103
        private val IMAGE_LAYERS = listOf(LAYER_BACKGROUND, LAYER_GLOW, LAYER_FOREGROUND)
    }

    private var pendingLayer: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        val density = resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()
        val ink = 0xFF09151B.toInt()
        val jade = 0xFF57D7B5.toInt()
        val muted = 0xFFB4C2C4.toInt()

        fun label(text: String, size: Float = 14f, color: Int = Color.WHITE) = TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            setLineSpacing(dp(2).toFloat(), 1f)
        }
        fun heading(text: String) = label(text, 16f, 0xFFE4C985.toInt()).apply {
            setTypeface(null, Typeface.BOLD)
            setPadding(0, dp(20), 0, dp(9))
        }
        fun card() = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(15), dp(14), dp(15), dp(14))
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(0xE516292E.toInt())
                setStroke(dp(1), 0xFF29464A.toInt())
            }
        }
        fun chip(text: String, selected: Boolean = false, small: Boolean = false) = Button(this).apply {
            this.text = text
            isAllCaps = false
            textSize = if (small) 12f else 14f
            setTextColor(if (selected) 0xFF071915.toInt() else 0xFFE8F1EF.toInt())
            minHeight = dp(if (small) 62 else 46)
            background = chipBackground(selected, dp(13), if (selected) 0xFF73D7B7.toInt() else 0xFF24383B.toInt())
            setPadding(dp(7), dp(7), dp(7), dp(7))
        }
        fun row(parent: LinearLayout, top: Int = 0) = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            parent.addView(this, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(top) })
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(14), dp(18), dp(28))
        }
        val scroll = ScrollView(this).apply {
            setBackgroundColor(ink)
            isFillViewport = true
            addView(content, ViewGroup.LayoutParams(-1, -2))
        }

        // Live scene preview: this is the same scene art selected by the wallpaper engine.
        val initialMode = normalizeMode(prefs.getString(WORLD_MODE, MODE_OPEN_WORLD))
        val preview = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            setImageResource(sceneResource(initialMode))
            alpha = 0.84f
            contentDescription = "目前選取的修仙世界場景"
        }
        val banner = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                cornerRadius = dp(22).toFloat()
                setColor(0xFF102027.toInt())
                setStroke(dp(1), 0xFF42645D.toInt())
            }
            clipToOutline = true
            addView(preview, FrameLayout.LayoutParams(-1, dp(204)))
            val shade = TextView(this@SettingsActivity).apply {
                text = "浮生・3D 視差修仙桌布\n山海為境，靈息自生"
                textSize = 22f
                setTextColor(Color.WHITE)
                setTypeface(null, Typeface.BOLD)
                setPadding(dp(17), dp(18), dp(17), dp(17))
                gravity = Gravity.BOTTOM or Gravity.START
                background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(0x08314246, 0xEE09151B.toInt()))
            }
            addView(shade, FrameLayout.LayoutParams(-1, dp(204)))
        }
        content.addView(banner, LinearLayout.LayoutParams(-1, dp(204)))
        content.addView(label("以低打擾的三維桌面微世界為核心：地形具備透視深度、浮島與立體晶體，修士自行巡行、修煉與戰鬥。", 13f, muted).apply {
            setPadding(dp(2), dp(10), dp(2), dp(1))
        })

        content.addView(heading("選擇世界"))
        val modeCard = card()
        val modeInfo = label("", 13f, muted)
        val modeButtonsRow = row(modeCard)
        val modes = listOf(
            MODE_OPEN_WORLD to "山海\n開放世界",
            MODE_DUNGEON to "秘境\n副本",
            MODE_INFINITE_TOWER to "無盡\n通天塔"
        )
        val modeButtons = modes.map { (key, title) ->
            val button = chip(title, key == initialMode, small = true)
            modeButtonsRow.addView(button, LinearLayout.LayoutParams(0, dp(64), 1f).apply {
                if (key != modes.last().first) rightMargin = dp(7)
            })
            key to button
        }
        val modeDescriptions = mapOf(
            MODE_OPEN_WORLD to "山海大世界：自由巡遊、採集靈脈與天材地寶；環境不會自動切出此模式。",
            MODE_DUNGEON to "秘境副本：在上古劍塚、丹鼎遺址與幽冥鬼市輪替，獎勵依秘境各異。",
            MODE_INFINITE_TOWER to "無盡通天塔：逐層迎戰妖獸與 Boss；每擊敗四隻妖獸提升一層，進度會保存。"
        )
        modeCard.addView(modeInfo, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        content.addView(modeCard, LinearLayout.LayoutParams(-1, -2))
        fun setMode(mode: String) {
            val normalized = normalizeMode(mode)
            val changed = prefs.getString(WORLD_MODE, MODE_OPEN_WORLD) != normalized
            if (changed) prefs.edit().putString(WORLD_MODE, normalized)
                .putLong(ASSETS_VERSION, prefs.getLong(ASSETS_VERSION, 0L) + 1L).apply()
            modeInfo.text = modeDescriptions[normalized]
            preview.setImageResource(sceneResource(normalized))
            modeButtons.forEach { (key, button) ->
                val selected = key == normalized
                button.background = chipBackground(selected, dp(13), if (selected) 0xFF73D7B7.toInt() else 0xFF24383B.toInt())
                button.setTextColor(if (selected) 0xFF071915.toInt() else 0xFFE8F1EF.toInt())
            }
            if (changed) Toast.makeText(this, "世界已切換；返回桌面後生效", Toast.LENGTH_SHORT).show()
        }
        setMode(initialMode)
        modeButtons.forEach { (mode, button) -> button.setOnClickListener { setMode(mode) } }

        content.addView(heading("修士進度"))
        val realmNames = listOf("煉氣", "築基", "金丹", "元嬰", "化神")
        val realmIndex = prefs.getInt("world_lead_realm", 1).coerceIn(realmNames.indices)
        val stateText = label(
            "主修境界　${realmNames[realmIndex]}\n通天塔　　第 ${prefs.getInt("world_tower_floor", 1).coerceAtLeast(1)} 層\n靈石　　　${prefs.getInt("world_spirit_stones", 120).coerceAtLeast(0)} 枚",
            14f, 0xFFE7F0EC.toInt()
        )
        content.addView(card().apply { addView(stateText) })

        content.addView(heading("九霄・第一章構築"))
        val buildCard = card()
        buildCard.addView(label("《斷脈古道》的四選一構築會影響桌布中的自動巡行、短促攻擊與資源循環；它與原有境界、坐騎及通天塔進度共用同一份本機存檔。", 13f, muted))
        val buildRow = row(buildCard, 8)
        val buildOptions = listOf(
            StickmanWarEngine.JiuxiaoBuild.METAL.ordinal to "金・破軍\n攻勢",
            StickmanWarEngine.JiuxiaoBuild.WATER.ordinal to "水・回春\n續航",
            StickmanWarEngine.JiuxiaoBuild.WIND.ordinal to "風・疾行\n移動",
            StickmanWarEngine.JiuxiaoBuild.VOID.ordinal to "玄・護脈\n防守"
        )
        val currentBuild = prefs.getInt("jiuxiao_build", StickmanWarEngine.JiuxiaoBuild.METAL.ordinal)
            .coerceIn(0, StickmanWarEngine.JiuxiaoBuild.entries.lastIndex)
        val buildButtons = buildOptions.map { (key, title) ->
            val button = chip(title, currentBuild == key, small = true)
            buildRow.addView(button, LinearLayout.LayoutParams(0, dp(64), 1f).apply {
                if (key != buildOptions.last().first) rightMargin = dp(5)
            })
            key to button
        }
        buildButtons.forEach { (key, button) -> button.setOnClickListener {
            prefs.edit().putInt("jiuxiao_build", key)
                .putLong(ASSETS_VERSION, prefs.getLong(ASSETS_VERSION, 0L) + 1L).apply()
            buildButtons.forEach { (candidate, item) ->
                val selected = candidate == key
                item.background = chipBackground(selected, dp(13), if (selected) 0xFF73D7B7.toInt() else 0xFF24383B.toInt())
                item.setTextColor(if (selected) 0xFF071915.toInt() else 0xFFE8F1EF.toInt())
            }
            Toast.makeText(this, "構築已切換；返回桌面後生效", Toast.LENGTH_SHORT).show()
        } }
        buildCard.addView(label("互動熱區：左下水漥垂釣；右側斷碑循環觸發「救商隊／借黑霧／沉默觀望」；首領出現朱砂預警後，點擊或滑動可出手。", 13f, muted).apply { setPadding(0, dp(10), 0, 0) })
        content.addView(buildCard)

        content.addView(heading("九霄・完整微系統狀態"))
        val elementLabels = "金木水火土風雷冰光暗毒咒幻鬼靈影玄"
        val elementIndex = prefs.getInt("jiuxiao_element", 0).coerceIn(0, 16)
        val equipmentNames = listOf("斷脈劍", "青玉護符", "古道行衣", "潮痕魚叉", "無聲天劫印")
        val equipmentIndex = prefs.getInt("jiuxiao_equipment", 0).coerceIn(0, equipmentNames.lastIndex)
        val questDone = (0..3).count { prefs.getBoolean("jiuxiao_quest_${it}_done", false) }
        content.addView(card().apply {
            addView(label(
                "十七系脈輪　${elementLabels[elementIndex]}系\n" +
                    "目前裝備　　${equipmentNames[equipmentIndex]} Lv.${prefs.getInt("jiuxiao_equipment_level", 1).coerceIn(1, 9)}\n" +
                    "任務日誌　　$questDone / 4 完成\n" +
                    "近海航次　　${prefs.getInt("jiuxiao_near_sea_unlocks", 0)}　·　海怪擊破 ${prefs.getInt("jiuxiao_sea_monsters", 0)}\n" +
                    "十七系攻法　各系具獨立招式、倍率、範圍與戰鬥效果\n" +
                    "設計轉譯　　完整 RPG 系統以低頻自動循環、短觸控熱區與本機存檔運作",
                13f, 0xFFE7F0EC.toInt()
            ))
        })

        content.addView(heading("桌布互動"))
        val toggleCard = card()
        val toggleRow = row(toggleCard)
        val enabledInitially = prefs.getBoolean(WAR_ENABLED, true)
        val onButton = chip("顯示修仙世界", enabledInitially)
        val offButton = chip("隱藏角色", !enabledInitially)
        toggleRow.addView(onButton, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(7) })
        toggleRow.addView(offButton, LinearLayout.LayoutParams(0, -2, 1f))
        fun setWorldEnabled(enabled: Boolean) {
            prefs.edit().putBoolean(WAR_ENABLED, enabled)
                .putLong(ASSETS_VERSION, prefs.getLong(ASSETS_VERSION, 0L) + 1L).apply()
            onButton.background = chipBackground(enabled, dp(13), if (enabled) 0xFF73D7B7.toInt() else 0xFF24383B.toInt())
            offButton.background = chipBackground(!enabled, dp(13), if (!enabled) 0xFF73D7B7.toInt() else 0xFF24383B.toInt())
            onButton.setTextColor(if (enabled) 0xFF071915.toInt() else 0xFFE8F1EF.toInt())
            offButton.setTextColor(if (!enabled) 0xFF071915.toInt() else 0xFFE8F1EF.toInt())
        }
        onButton.setOnClickListener { setWorldEnabled(true) }
        offButton.setOnClickListener { setWorldEnabled(false) }
        toggleCard.addView(label(
            "點靈寶採集、點靈脈開採；點空白處發動劍陣（消耗 25 靈石），滑動施展劍氣。煉丹每次 30 靈石，黑市交易 50 靈石。角色、境界、靈石與塔層會保存在本機。",
            13f, muted
        ).apply { setPadding(0, dp(10), 0, 0) })
        content.addView(toggleCard)

        content.addView(heading("視差深度"))
        val initialDepth = prefs.getFloat(DEPTH_STRENGTH, DEFAULT_DEPTH).coerceIn(MIN_DEPTH, MAX_DEPTH)
        val depthText = label(formatDepthLabel(initialDepth), 14f, 0xFFE7F0EC.toInt())
        content.addView(card().apply {
            addView(depthText)
            val steps = ((MAX_DEPTH - MIN_DEPTH) / STEP_SIZE).toInt()
            addView(SeekBar(this@SettingsActivity).apply {
                max = steps
                progress = ((initialDepth - MIN_DEPTH) / STEP_SIZE).toInt().coerceIn(0, steps)
                progressTintList = android.content.res.ColorStateList.valueOf(jade)
                thumbTintList = android.content.res.ColorStateList.valueOf(jade)
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(bar: SeekBar?, value: Int, fromUser: Boolean) {
                        val amount = (MIN_DEPTH + value * STEP_SIZE).coerceIn(MIN_DEPTH, MAX_DEPTH)
                        depthText.text = formatDepthLabel(amount)
                        if (fromUser) prefs.edit().putFloat(DEPTH_STRENGTH, amount).apply()
                    }
                    override fun onStartTrackingTouch(bar: SeekBar?) = Unit
                    override fun onStopTrackingTouch(bar: SeekBar?) = Unit
                })
            })
            addView(label("0.5× 柔和　　1.0× 標準　　2.0× 強烈", 12f, muted))
        })

        content.addView(heading("飄落粒子"))
        val effectCard = card()
        val effectRow = row(effectCard)
        val effectOptions = listOf(EFFECT_NONE to "無", EFFECT_SNOW to "飛雪", EFFECT_CHERRY to "櫻花")
        val currentEffect = prefs.getString(EFFECT, EFFECT_NONE) ?: EFFECT_NONE
        val effectButtons = effectOptions.map { (key, title) ->
            val button = chip(title, currentEffect == key, small = true)
            effectRow.addView(button, LinearLayout.LayoutParams(0, dp(48), 1f).apply {
                if (key != effectOptions.last().first) rightMargin = dp(7)
            })
            key to button
        }
        effectButtons.forEach { (key, button) -> button.setOnClickListener {
            prefs.edit().putString(EFFECT, key)
                .putLong(ASSETS_VERSION, prefs.getLong(ASSETS_VERSION, 0L) + 1L).apply()
            effectButtons.forEach { (candidate, item) ->
                val selected = candidate == key
                item.background = chipBackground(selected, dp(13), if (selected) 0xFF73D7B7.toInt() else 0xFF24383B.toInt())
                item.setTextColor(if (selected) 0xFF071915.toInt() else 0xFFE8F1EF.toInt())
            }
        } }
        content.addView(effectCard)

        content.addView(heading("自訂景深圖層"))
        val layerCard = card()
        layerCard.addView(label("自選圖會複製到 App 私有儲存空間，不依賴原始檔案位置。\n自訂背景會覆蓋三種模式的預設場景。", 13f, muted))
        IMAGE_LAYERS.forEach { layer ->
            val title = when (layer) {
                LAYER_BACKGROUND -> "背景層"
                LAYER_GLOW -> "月華光暈層"
                else -> "前景框景層"
            }
            val imageButton = chip("選擇 $title 圖片")
            layerCard.addView(imageButton, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
            imageButton.setOnClickListener { pickImage(layer) }
        }
        content.addView(layerCard)

        content.addView(heading("備份與還原"))
        val backupCard = card()
        backupCard.addView(label("匯出桌布設定、世界模式與修仙進度為 JSON；自選圖像檔案本身不包含在備份中。舊版 v1 備份仍可還原。", 13f, muted))
        val backupRow = row(backupCard, 8)
        val exportButton = chip("匯出備份")
        val importButton = chip("還原備份")
        backupRow.addView(exportButton, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(7) })
        backupRow.addView(importButton, LinearLayout.LayoutParams(0, -2, 1f))
        exportButton.setOnClickListener {
            startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "application/json"
                putExtra(Intent.EXTRA_TITLE, "parallax-backup.json")
            }, EXPORT_BACKUP_REQUEST)
        }
        importButton.setOnClickListener {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "application/json"
            }, IMPORT_BACKUP_REQUEST)
        }
        content.addView(backupCard)

        content.addView(heading("套用桌布"))
        val applyButton = chip("開啟系統桌布預覽", true).apply {
            textSize = 16f
            minHeight = dp(54)
            background = chipBackground(true, dp(16), 0xFF73D7B7.toInt())
        }
        content.addView(applyButton, LinearLayout.LayoutParams(-1, -2))
        applyButton.setOnClickListener { openLiveWallpaperChooser() }
        content.addView(label("若裝置沒有旋轉向量感測器，畫面仍可作靜態動態桌布使用。世界模式切換後返回桌面即可載入；少數 Launcher 需重新套用桌布。", 12f, muted).apply {
            setPadding(dp(2), dp(11), dp(2), 0)
        })
        setContentView(scroll)
    }

    private fun normalizeMode(mode: String?): String = when (mode) {
        MODE_DUNGEON -> MODE_DUNGEON
        MODE_INFINITE_TOWER -> MODE_INFINITE_TOWER
        else -> MODE_OPEN_WORLD
    }

    private fun sceneResource(mode: String): Int = when (mode) {
        MODE_DUNGEON -> R.drawable.background_dungeon
        MODE_INFINITE_TOWER -> R.drawable.background_tower
        else -> R.drawable.background
    }

    private fun pickImage(layer: String) {
        pendingLayer = layer
        val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
        }
        startActivityForResult(pick, PICK_IMAGE_REQUEST)
    }

    @Deprecated("Uses the platform document picker for broad Android compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        when (requestCode) {
            PICK_IMAGE_REQUEST -> {
                val layer = pendingLayer ?: return
                try {
                    saveLayerImage(uri, layer)
                    Toast.makeText(this, "圖片已套用至桌布", Toast.LENGTH_SHORT).show()
                } catch (_: Exception) {
                    Toast.makeText(this, "無法讀取圖片，請改選其他檔案", Toast.LENGTH_LONG).show()
                } finally {
                    pendingLayer = null
                }
            }
            EXPORT_BACKUP_REQUEST -> runCatching { exportBackup(uri) }
                .onSuccess { Toast.makeText(this, "備份已匯出", Toast.LENGTH_SHORT).show() }
                .onFailure { Toast.makeText(this, "備份匯出失敗", Toast.LENGTH_LONG).show() }
            IMPORT_BACKUP_REQUEST -> runCatching { importBackup(uri) }
                .onSuccess { Toast.makeText(this, "設定與修仙進度已還原；重新套用桌布後生效", Toast.LENGTH_LONG).show() }
                .onFailure { Toast.makeText(this, "備份格式無效或版本不支援", Toast.LENGTH_LONG).show() }
        }
    }

    private fun exportBackup(uri: Uri) {
        val prefs = getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        val all = prefs.all
        val entries = JSONObject()
            .put(DEPTH_STRENGTH, prefs.getFloat(DEPTH_STRENGTH, DEFAULT_DEPTH))
            .put(EFFECT, prefs.getString(EFFECT, EFFECT_NONE))
            .put(WAR_ENABLED, prefs.getBoolean(WAR_ENABLED, true))
            .put(WORLD_MODE, normalizeMode(prefs.getString(WORLD_MODE, MODE_OPEN_WORLD)))
            .put(ASSETS_VERSION, prefs.getLong(ASSETS_VERSION, 0L))
            .put("${LAYER_BACKGROUND}_path", JSONObject.NULL)
            .put("${LAYER_GLOW}_path", JSONObject.NULL)
            .put("${LAYER_FOREGROUND}_path", JSONObject.NULL)
        listOf("world_tower_floor", "world_tower_kills", "world_spirit_stones", "world_lead_cultivation", "world_lead_realm", "world_lead_mount", "world_lead_wings", "jiuxiao_phase", "jiuxiao_phase_time", "jiuxiao_zone", "jiuxiao_element", "jiuxiao_build", "jiuxiao_branch", "jiuxiao_fishing_gear", "jiuxiao_catches", "jiuxiao_near_sea_unlocks", "jiuxiao_sea_monsters", "jiuxiao_equipment_level", "jiuxiao_equipment", "jiuxiao_last_catch", "jiuxiao_last_event", "jiuxiao_quest_0", "jiuxiao_quest_0_done", "jiuxiao_quest_1", "jiuxiao_quest_1_done", "jiuxiao_quest_2", "jiuxiao_quest_2_done", "jiuxiao_quest_3", "jiuxiao_quest_3_done").forEach { key ->
            all[key]?.let { entries.put(key, it) }
        }
        val realms = JSONArray().put("煉氣").put("築基").put("金丹").put("元嬰").put("化神")
        val root = JSONObject()
            .put("backup_version", 1)
            .put("exported_at", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).format(Date()))
            .put("preferences_file", PREFERENCES)
            .put("entries", entries)
            .put("runtime_world_defaults", JSONObject()
                .put("active_y_range", "17% - 74% of screen height")
                .put("realms", realms)
                .put("art_styles", JSONArray().put("青蓮劍訣").put("太虛御氣訣").put("九轉煉體功"))
                .put("mounts", JSONArray().put("步虛").put("踏雲白鶴").put("烈焰赤兔").put("玄水麒麟"))
                .put("world_modes", JSONArray().put(MODE_OPEN_WORLD).put(MODE_DUNGEON).put(MODE_INFINITE_TOWER))
                .put("jiuxiao_chapter", "第一章：斷脈古道")
                .put("jiuxiao_builds", JSONArray().put("金・破軍").put("水・回春").put("風・疾行").put("玄・護脈"))
                .put("fishing", JSONArray().put("青鱗小魚").put("霧腹鯉").put("赤紋刀魚").put("玄甲鯰").put("幻潮星魚")))
        val output = contentResolver.openOutputStream(uri, "wt") ?: error("Cannot open destination")
        output.use { it.write(root.toString(2).toByteArray(Charsets.UTF_8)) }
    }

    private fun importBackup(uri: Uri) {
        val input = contentResolver.openInputStream(uri) ?: error("Cannot open backup")
        val root = input.bufferedReader(Charsets.UTF_8).use { JSONObject(it.readText()) }
        require(root.optInt("backup_version", -1) == 1) { "Unsupported backup version" }
        val entries = root.getJSONObject("entries")
        val effect = entries.optString(EFFECT, EFFECT_NONE)
        require(effect in setOf(EFFECT_NONE, EFFECT_SNOW, EFFECT_CHERRY)) { "Invalid particle effect" }
        val mode = normalizeMode(entries.optString(WORLD_MODE, MODE_OPEN_WORLD))
        val depth = entries.optDouble(DEPTH_STRENGTH, DEFAULT_DEPTH.toDouble()).toFloat()
            .coerceIn(MIN_DEPTH, MAX_DEPTH)
        getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).edit()
            .putFloat(DEPTH_STRENGTH, depth)
            .putString(EFFECT, effect)
            .putBoolean(WAR_ENABLED, entries.optBoolean(WAR_ENABLED, true))
            .putString(WORLD_MODE, mode)
            .putLong(ASSETS_VERSION, entries.optLong(ASSETS_VERSION, 0L) + 1L)
            .putInt("world_tower_floor", entries.optInt("world_tower_floor", 1).coerceAtLeast(1))
            .putInt("world_tower_kills", entries.optInt("world_tower_kills", 0).coerceIn(0, 3))
            .putInt("world_spirit_stones", entries.optInt("world_spirit_stones", 120).coerceAtLeast(0))
            .putFloat("world_lead_cultivation", entries.optDouble("world_lead_cultivation", 0.0).toFloat().coerceAtLeast(0f))
            .putInt("world_lead_realm", entries.optInt("world_lead_realm", 1).coerceIn(0, 4))
            .putInt("world_lead_mount", entries.optInt("world_lead_mount", StickmanWarEngine.MountType.CLOUD_CRANE.ordinal)
                .coerceIn(0, StickmanWarEngine.MountType.entries.lastIndex))
            .putBoolean("world_lead_wings", entries.optBoolean("world_lead_wings", true))
            .putInt("jiuxiao_phase", entries.optInt("jiuxiao_phase", 0).coerceIn(0, 7))
            .putFloat("jiuxiao_phase_time", entries.optDouble("jiuxiao_phase_time", 0.0).toFloat().coerceAtLeast(0f))
            .putInt("jiuxiao_zone", entries.optInt("jiuxiao_zone", 0).coerceIn(0, 4))
            .putInt("jiuxiao_element", entries.optInt("jiuxiao_element", 0).coerceIn(0, 16))
            .putInt("jiuxiao_build", entries.optInt("jiuxiao_build", 0).coerceIn(0, StickmanWarEngine.JiuxiaoBuild.entries.lastIndex))
            .putInt("jiuxiao_branch", entries.optInt("jiuxiao_branch", 0).coerceIn(0, 3))
            .putInt("jiuxiao_fishing_gear", entries.optInt("jiuxiao_fishing_gear", 0).coerceIn(0, 4))
            .putInt("jiuxiao_catches", entries.optInt("jiuxiao_catches", 0).coerceAtLeast(0))
            .putInt("jiuxiao_near_sea_unlocks", entries.optInt("jiuxiao_near_sea_unlocks", 0).coerceAtLeast(0))
            .putInt("jiuxiao_sea_monsters", entries.optInt("jiuxiao_sea_monsters", 0).coerceAtLeast(0))
            .putInt("jiuxiao_equipment_level", entries.optInt("jiuxiao_equipment_level", 1).coerceIn(1, 9))
            .putInt("jiuxiao_equipment", entries.optInt("jiuxiao_equipment", 0).coerceIn(0, 4))
            .putString("jiuxiao_last_catch", entries.optString("jiuxiao_last_catch", "尚未垂釣"))
            .putString("jiuxiao_last_event", entries.optString("jiuxiao_last_event", "無命格流浪者踏入斷脈古道"))
            .putInt("jiuxiao_quest_0", entries.optInt("jiuxiao_quest_0", 0).coerceIn(0, 3))
            .putBoolean("jiuxiao_quest_0_done", entries.optBoolean("jiuxiao_quest_0_done", false))
            .putInt("jiuxiao_quest_1", entries.optInt("jiuxiao_quest_1", 0).coerceIn(0, 3))
            .putBoolean("jiuxiao_quest_1_done", entries.optBoolean("jiuxiao_quest_1_done", false))
            .putInt("jiuxiao_quest_2", entries.optInt("jiuxiao_quest_2", 0).coerceIn(0, 1))
            .putBoolean("jiuxiao_quest_2_done", entries.optBoolean("jiuxiao_quest_2_done", false))
            .putInt("jiuxiao_quest_3", entries.optInt("jiuxiao_quest_3", 0).coerceIn(0, 1))
            .putBoolean("jiuxiao_quest_3_done", entries.optBoolean("jiuxiao_quest_3_done", false))
            .apply()
    }

    private fun saveLayerImage(uri: Uri, layer: String) {
        val target = File(filesDir, "$layer.png")
        val input = contentResolver.openInputStream(uri) ?: throw IllegalArgumentException("Image unavailable")
        input.use { source -> target.outputStream().use { output -> source.copyTo(output) } }
        val prefs = getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        prefs.edit().putString("${layer}_path", target.absolutePath)
            .putLong(ASSETS_VERSION, prefs.getLong(ASSETS_VERSION, 0L) + 1L).apply()
    }

    private fun formatDepthLabel(depth: Float) = String.format(Locale.getDefault(), "目前深度：%.2f×", depth)

    private fun chipBackground(selected: Boolean, radius: Int, color: Int = if (selected) 0xFF465AA8.toInt() else 0xFF282D39.toInt()) =
        GradientDrawable().apply { cornerRadius = radius.toFloat(); setColor(color) }

    private fun openLiveWallpaperChooser() {
        val component = ComponentName(this, ParallaxWallpaperService::class.java)
        val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
            putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, component)
        }
        try {
            startActivity(intent)
        } catch (_: Exception) {
            try {
                startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER))
            } catch (_: Exception) {
                Toast.makeText(this, "此裝置未提供動態桌布選擇器", Toast.LENGTH_LONG).show()
            }
        }
    }
}
