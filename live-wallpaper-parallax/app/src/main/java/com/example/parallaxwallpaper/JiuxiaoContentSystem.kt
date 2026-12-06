package com.example.parallaxwallpaper

import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * 九霄未實裝內容的桌布化 runtime：以低頻章節循環、熱區互動與可保存狀態，
 * 將完整 RPG 企劃轉成適合背景執行的微世界，而不是持續佔用前景操作。
 */
class JiuxiaoContentSystem {
    enum class Phase(val label: String, val duration: Float) {
        TUTORIAL("戰鬥教學", 18f), WAVE_ONE("古道第一波", 26f), BUILD("四選一構築", 16f),
        WAVE_TWO("混合敵群", 30f), TABLET("斷碑分歧", 18f), BOSS("沉碑客", 42f),
        VICTORY("第一章完成", 12f), DEFEAT("古道失守", 10f)
    }
    enum class Zone(val label: String, val color: Int) {
        ANCIENT_ROAD("斷脈古道", 0xFFE4C985.toInt()), RUINS("殘碑遺跡", 0xFFC77DFF.toInt()),
        POND("水漥", 0xFF48CAE4.toInt()), NEAR_SEA("近海", 0xFF72EFDD.toInt()), SEA_NEST("海怪巢穴", 0xFFFF536D.toInt())
    }
    enum class Element(val label: String, val color: Int) {
        METAL("金", 0xFFFFD166.toInt()), WOOD("木", 0xFF80ED99.toInt()), WATER("水", 0xFF48CAE4.toInt()),
        FIRE("火", 0xFFFF6B35.toInt()), EARTH("土", 0xFFB08968.toInt()), WIND("風", 0xFF72EFDD.toInt()),
        THUNDER("雷", 0xFFB5179E.toInt()), ICE("冰", 0xFFB8E0FF.toInt()), LIGHT("光", 0xFFFFF3B0.toInt()),
        DARK("暗", 0xFF6C63A8.toInt()), POISON("毒", 0xFF9EF01A.toInt()), CURSE("咒", 0xFF9B2226.toInt()),
        ILLUSION("幻", 0xFFE0AAFF.toInt()), GHOST("鬼", 0xFF8D99AE.toInt()), SPIRIT("靈", 0xFF80FFDB.toInt()),
        SHADOW("影", 0xFF4A4E69.toInt()), VOID("玄", 0xFFBDB2FF.toInt())
    }
    enum class AttackForm(val label: String, val effect: String) {
        BREAK("破防", "降低首領護勢"), ROOT("纏根", "短暫束縛"), TIDE("潮返", "吸收傷害回氣"), BURN("焚脈", "持續灼傷"),
        CRUSH("鎮岳", "範圍震退"), DASH("掠影", "高速穿透"), CHAIN("引雷", "連鎖命中"), FREEZE("凝霜", "減速"),
        PURIFY("曜斬", "驅散暗蝕"), DRAIN("噬影", "削弱敵勢"), TOXIN("蝕骨", "累積毒傷"), HEX("厄咒", "提高受傷"),
        MIRROR("幻身", "短暫閃避"), SOUL("攝魂", "回復真氣"), AURA("靈息", "強化友軍"), AMBUSH("伏影", "背擊增傷"),
        NULLIFY("歸寂", "重置敵方增益")
    }
    data class AttackSpec(
        val element: Element,
        val name: String,
        val form: AttackForm,
        val multiplier: Float,
        val radius: Float,
        val color: Int
    )
    enum class Rarity(val label: String, val color: Int) {
        COMMON("凡", 0xFFB4C2C4.toInt()), RARE("稀", 0xFF48CAE4.toInt()), EPIC("玄", 0xFFC77DFF.toInt()), LEGENDARY("傳", 0xFFFFD166.toInt())
    }
    enum class Catch(val label: String, val effect: String, val color: Int) {
        SMALL_FISH("青鱗小魚", "回氣", 0xFF48CAE4.toInt()), MIST_CARP("霧腹鯉", "回血", 0xFF80ED99.toInt()),
        RED_BLADE("赤紋刀魚", "增攻", 0xFFFF6B35.toInt()), IRON_CATFISH("玄甲鯰", "增防", 0xFFB8B8FF.toInt()),
        STAR_TIDE("幻潮星魚", "預見破綻", 0xFFFFD166.toInt())
    }
    enum class Item(val label: String, val rarity: Rarity, val element: Element) {
        BROKEN_SWORD("斷脈劍", Rarity.COMMON, Element.METAL), JADE_CORE("青玉護符", Rarity.RARE, Element.VOID),
        ANCIENT_ROBE("古道行衣", Rarity.RARE, Element.EARTH), TIDE_HARPOON("潮痕魚叉", Rarity.EPIC, Element.WATER),
        SILENT_SEAL("無聲天劫印", Rarity.LEGENDARY, Element.DARK)
    }
    data class Quest(val title: String, var progress: Int, val goal: Int, var completed: Boolean = false)

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private var phase = Phase.TUTORIAL
    private var phaseTime = 0f
    private var zone = Zone.ANCIENT_ROAD
    private var elementIndex = 0
    private var buildOrdinal = 0
    private var branch = 0
    private var fishGear = 0
    private var totalCatches = 0
    private var nearSeaUnlocks = 0
    private var seaMonsterDefeats = 0
    private var equipmentLevel = 1
    private var equipmentIndex = 0
    private var lastCatch = "尚未垂釣"
    private var lastEvent = "無命格流浪者踏入斷脈古道"
    private var eventTimer = 4f
    private var pulse = 0f
    private val quests = arrayListOf(
        Quest("看見古道巡行", 0, 3), Quest("完成三次互動", 0, 3), Quest("追查無聲天劫", 0, 1), Quest("近海試航", 0, 1)
    )
    private val inventory = arrayListOf(Item.BROKEN_SWORD, Item.JADE_CORE, Item.ANCIENT_ROBE)

    fun reset() {
        phase = Phase.TUTORIAL; phaseTime = 0f; zone = Zone.ANCIENT_ROAD; elementIndex = 0
        branch = 0; totalCatches = 0; nearSeaUnlocks = 0; seaMonsterDefeats = 0
        equipmentLevel = 1; equipmentIndex = 0; lastCatch = "尚未垂釣"; lastEvent = "無命格流浪者踏入斷脈古道"; eventTimer = 4f
        quests.forEach { it.progress = 0; it.completed = false }
    }

    fun restore(prefs: SharedPreferences) {
        phase = Phase.entries.getOrElse(prefs.getInt("jiuxiao_phase", 0).coerceIn(0, Phase.entries.lastIndex)) { Phase.TUTORIAL }
        phaseTime = prefs.getFloat("jiuxiao_phase_time", 0f).coerceAtLeast(0f)
        zone = Zone.entries.getOrElse(prefs.getInt("jiuxiao_zone", 0).coerceIn(0, Zone.entries.lastIndex)) { Zone.ANCIENT_ROAD }
        elementIndex = prefs.getInt("jiuxiao_element", 0).coerceIn(0, Element.entries.lastIndex)
        buildOrdinal = prefs.getInt("jiuxiao_build", 0).coerceIn(0, 3)
        branch = prefs.getInt("jiuxiao_branch", 0).coerceIn(0, 3)
        fishGear = prefs.getInt("jiuxiao_fishing_gear", 0).coerceIn(0, 4)
        totalCatches = prefs.getInt("jiuxiao_catches", 0).coerceAtLeast(0)
        nearSeaUnlocks = prefs.getInt("jiuxiao_near_sea_unlocks", 0).coerceAtLeast(0)
        seaMonsterDefeats = prefs.getInt("jiuxiao_sea_monsters", 0).coerceAtLeast(0)
        equipmentLevel = prefs.getInt("jiuxiao_equipment_level", 1).coerceIn(1, 9)
        equipmentIndex = prefs.getInt("jiuxiao_equipment", 0).coerceIn(0, Item.entries.lastIndex)
        lastCatch = prefs.getString("jiuxiao_last_catch", "尚未垂釣") ?: "尚未垂釣"
        lastEvent = prefs.getString("jiuxiao_last_event", "無命格流浪者踏入斷脈古道") ?: "無命格流浪者踏入斷脈古道"
        quests.forEachIndexed { index, quest ->
            quest.progress = prefs.getInt("jiuxiao_quest_$index", 0).coerceIn(0, quest.goal)
            quest.completed = prefs.getBoolean("jiuxiao_quest_${index}_done", quest.progress >= quest.goal)
        }
    }

    fun save(prefs: SharedPreferences) {
        val edit = prefs.edit()
            .putInt("jiuxiao_phase", phase.ordinal).putFloat("jiuxiao_phase_time", phaseTime)
            .putInt("jiuxiao_zone", zone.ordinal).putInt("jiuxiao_element", elementIndex)
            .putInt("jiuxiao_build", buildOrdinal).putInt("jiuxiao_branch", branch)
            .putInt("jiuxiao_fishing_gear", fishGear).putInt("jiuxiao_catches", totalCatches)
            .putInt("jiuxiao_near_sea_unlocks", nearSeaUnlocks).putInt("jiuxiao_sea_monsters", seaMonsterDefeats)
            .putInt("jiuxiao_equipment_level", equipmentLevel).putInt("jiuxiao_equipment", equipmentIndex)
            .putString("jiuxiao_last_catch", lastCatch).putString("jiuxiao_last_event", lastEvent)
        quests.forEachIndexed { index, quest -> edit.putInt("jiuxiao_quest_$index", quest.progress).putBoolean("jiuxiao_quest_${index}_done", quest.completed) }
        edit.apply()
    }

    fun setBuild(value: Int) { buildOrdinal = value.coerceIn(0, 3) }
    fun setFishingGear(value: Int) { fishGear = value.coerceIn(0, 4) }
    fun currentElement(): Element = Element.entries[elementIndex]
    fun currentAttack(): AttackSpec {
        val e = currentElement()
        val forms = listOf(
            "破軍金芒" to AttackForm.BREAK, "青木縛" to AttackForm.ROOT, "回潮" to AttackForm.TIDE,
            "離火焚脈" to AttackForm.BURN, "鎮岳崩" to AttackForm.CRUSH, "風遁掠" to AttackForm.DASH,
            "紫霄雷引" to AttackForm.CHAIN, "太陰凝霜" to AttackForm.FREEZE, "曜世淨斬" to AttackForm.PURIFY,
            "幽冥噬" to AttackForm.DRAIN, "萬毒蝕骨" to AttackForm.TOXIN, "無聲厄咒" to AttackForm.HEX,
            "蜃樓幻身" to AttackForm.MIRROR, "攝魂鈴" to AttackForm.SOUL, "靈息回天" to AttackForm.AURA,
            "影遁伏殺" to AttackForm.AMBUSH, "玄極歸寂" to AttackForm.NULLIFY
        )
        val pair = forms[elementIndex]
        return AttackSpec(e, pair.first, pair.second, 1f + elementIndex * .018f, if (elementIndex == 4 || elementIndex == 6) 1.28f else 1f, e.color)
    }
    fun statusText(): String = "${phase.label}・${zone.label}・${currentAttack().name}・裝備 Lv.$equipmentLevel・${quests.count { it.completed }}/${quests.size}任務"
    fun buildBonus(): Float = when (buildOrdinal) { 0 -> 1.18f; 1 -> 1.08f; 2 -> 1.12f; else -> 1.05f }
    fun attackText(): String = "${currentAttack().element.label}系・${currentAttack().name}（${currentAttack().form.label}／${currentAttack().form.effect}）"
    fun recordAttack(): String { advanceQuest(1, 1f); lastEvent = "施展${attackText()}"; eventTimer = 2.5f; return lastEvent }

    fun update(dt: Float, width: Float, height: Float) {
        phaseTime += dt; pulse += dt * 2.4f; eventTimer = (eventTimer - dt).coerceAtLeast(0f)
        if (phaseTime >= phase.duration) {
            phaseTime = 0f
            phase = Phase.entries[(phase.ordinal + 1) % Phase.entries.size]
            lastEvent = when (phase) {
                Phase.TUTORIAL -> "朱砂危險預警與完美格擋教學"
                Phase.WAVE_ONE -> "裂脈徒、玄甲鬼、燼羽客現身"
                Phase.BUILD -> "古道拾得構築殘頁：四系可選"
                Phase.WAVE_TWO -> "混合敵群封鎖斷橋"
                Phase.TABLET -> "斷碑留下：救火，或借火"
                Phase.BOSS -> "沉碑客醒轉，青玉核心顯現"
                Phase.VICTORY -> "第一章完成：無聲天劫留下人為痕跡"
                Phase.DEFEAT -> "斷脈古道失守，重新踏入"
            }
            eventTimer = 5f
        }
        if (phase == Phase.WAVE_ONE || phase == Phase.WAVE_TWO || phase == Phase.BOSS) advanceQuest(0, dt * .10f)
        if (zone == Zone.POND && fishGear > 0 && Random.nextFloat() < dt * .035f) catchFish()
        if (zone == Zone.NEAR_SEA && fishGear >= 3 && Random.nextFloat() < dt * .012f) {
            nearSeaUnlocks++
            lastEvent = "近海海釣：大型魚群掠過船側"
            eventTimer = 4f
        }
        if (zone == Zone.SEA_NEST && fishGear >= 4 && Random.nextFloat() < dt * .018f) {
            seaMonsterDefeats++
            advanceQuest(3, 1f)
            lastEvent = "魚叉命中海怪：潮痕材料收入物品欄"
            equipmentIndex = Item.TIDE_HARPOON.ordinal
            equipmentLevel = (equipmentLevel + 1).coerceAtMost(9)
            eventTimer = 4f
        }
    }

    /** 回傳非 null 表示觸發了額外的九霄物件，不再讓同一次觸控誤發普通攻擊。 */
    fun onTap(x: Float, y: Float, width: Float, height: Float): String? {
        if (y < height * .30f && x > width * .34f && x < width * .66f) {
            elementIndex = (elementIndex + 1) % Element.entries.size
            lastEvent = "十七系脈輪切換：${Element.entries[elementIndex].label}・${Element.entries[elementIndex].label}系"
            advanceQuest(1, 1f); eventTimer = 4f; return lastEvent
        }
        if (y > height * .48f && y < height * .60f && x > width * .34f && x < width * .66f) {
            equipmentIndex = (equipmentIndex + 1) % Item.entries.size
            equipmentLevel = (equipmentLevel + 1).coerceAtMost(9)
            lastEvent = "拾得${Item.entries[equipmentIndex].rarity.label}品：${Item.entries[equipmentIndex].label} Lv.$equipmentLevel"
            advanceQuest(1, 1f); eventTimer = 4f; return lastEvent
        }
        return null
    }

    fun onExistingHotspot(zoneHotspot: Zone? = null, branchChoice: Int? = null) {
        zoneHotspot?.let {
            zone = it
            if (it == Zone.NEAR_SEA && fishGear >= 3) { nearSeaUnlocks++; advanceQuest(3, 1f) }
            lastEvent = "進入${it.label}：${when (it) { Zone.NEAR_SEA -> "船支航線已開啟"; Zone.SEA_NEST -> "魚叉入口與海怪巢穴"; Zone.POND -> "五階漁獲循環"; else -> "古道探索循環" }}"
            eventTimer = 4f
        }
        branchChoice?.let { branch = it.coerceIn(1, 3); advanceQuest(1, 1f); lastEvent = "斷碑分歧${branch}已記錄"; eventTimer = 4f }
    }

    fun catchFish(): Catch {
        val catch = Catch.entries[Random.nextInt(Catch.entries.size)]
        totalCatches++; lastCatch = "${catch.label}・${catch.effect}"; advanceQuest(1, 1f)
        lastEvent = "水漥漁獲：$lastCatch"; eventTimer = 4f
        return catch
    }

    private fun advanceQuest(index: Int, amount: Float) {
        if (index !in quests.indices || quests[index].completed) return
        val q = quests[index]; q.progress = (q.progress + amount.toInt().coerceAtLeast(1)).coerceAtMost(q.goal)
        if (q.progress >= q.goal) { q.completed = true; lastEvent = "任務完成：${q.title}"; equipmentLevel = (equipmentLevel + 1).coerceAtMost(9) }
    }

    fun draw(canvas: Canvas, width: Float, height: Float, topY: Float) {
        val scale = (width / 1080f).coerceIn(.62f, 1.1f)
        val centerX = width * .5f
        val y = height * .33f
        // 中央低透明度脈輪：讓十七系即使沒有正式技能 sprite，也有可辨識的 runtime 回饋。
        line.color = ((0x34 + (sin(pulse) * 14f).toInt()) shl 24) or (Element.entries[elementIndex].color and 0x00FFFFFF)
        line.strokeWidth = 2.2f * scale
        canvas.drawCircle(centerX, y, width * .055f, line)
        canvas.drawCircle(centerX, y, width * .072f, line)
        for (i in Element.entries.indices) {
            val a = pulse * .18f + i * (Math.PI * 2.0 / Element.entries.size).toFloat()
            val px = centerX + cos(a) * width * .09f
            val py = y + sin(a) * width * .045f
            paint.color = if (i == elementIndex) Element.entries[i].color else 0x665C7180
            canvas.drawCircle(px, py, if (i == elementIndex) 4f * scale else 2f * scale, paint)
        }
        val cardLeft = width * .035f; val cardRight = width * .965f
        val cardTop = topY + 22f * scale; val cardBottom = cardTop + 36f * scale
        paint.color = 0xA609151B.toInt(); canvas.drawRoundRect(RectF(cardLeft, cardTop, cardRight, cardBottom), 9f * scale, 9f * scale, paint)
        line.color = 0x6657D7B5; line.strokeWidth = scale; canvas.drawRoundRect(RectF(cardLeft, cardTop, cardRight, cardBottom), 9f * scale, 9f * scale, line)
        paint.color = 0xFFE7F0EC.toInt(); paint.textSize = 15f * scale
        var text = statusText()
        while (paint.measureText(text) > width * .88f && text.length > 8) text = text.dropLast(2) + "…"
        canvas.drawText(text, cardLeft + 9f * scale, cardTop + 15f * scale, paint)
        paint.color = 0xFFB4C2C4.toInt(); paint.textSize = 12f * scale
        var detail = if (eventTimer > 0f) lastEvent else "漁獲：$lastCatch・海怪擊破 $seaMonsterDefeats・近海航次 $nearSeaUnlocks"
        while (paint.measureText(detail) > width * .88f && detail.length > 8) detail = detail.dropLast(2) + "…"
        canvas.drawText(detail, cardLeft + 9f * scale, cardTop + 30f * scale, paint)
        // 事件階段短條，不遮擋主角。
        val progress = (phaseTime / phase.duration).coerceIn(0f, 1f)
        paint.color = 0xFF1A2B2E.toInt(); canvas.drawRect(cardLeft, cardBottom + 3f * scale, cardRight, cardBottom + 6f * scale, paint)
        paint.color = phaseColor(); canvas.drawRect(cardLeft, cardBottom + 3f * scale, cardLeft + (cardRight - cardLeft) * progress, cardBottom + 6f * scale, paint)
    }

    private fun phaseColor(): Int = when (phase) {
        Phase.BOSS, Phase.DEFEAT -> 0xFFFF536D.toInt()
        Phase.VICTORY -> 0xFFFFD166.toInt()
        Phase.TABLET, Phase.BUILD -> 0xFFC77DFF.toInt()
        else -> 0xFF57D7B5.toInt()
    }
}
