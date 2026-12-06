package com.example.parallaxwallpaper

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

class StickmanWarEngine(private val art: GameArt) {
    private val contentSystem = JiuxiaoContentSystem()

    enum class Realm(val title: String, val maxCultivation: Float, val powerScale: Float, val auraColor: Int) {
        QI("煉氣", 100f, 1.0f, 0xFF4CC9F0.toInt()),
        FOUNDATION("築基", 220f, 1.35f, 0xFF48CAE4.toInt()),
        GOLDEN_CORE("金丹", 420f, 1.85f, 0xFFFFD166.toInt()),
        NASCENT_SOUL("元嬰", 760f, 2.45f, 0xFFC77DFF.toInt()),
        TRANSFORMATION("化神", 1600f, 3.2f, 0xFFFF9E00.toInt())
    }

    enum class ArtStyle(val label: String, val color: Int) {
        SWORD_LOTUS("青蓮劍訣", 0xFF72EFDD.toInt()),
        VOID_AETHER("太虛御氣訣", 0xFFE0AAFF.toInt()),
        NINE_TURN_BODY("九轉煉體功", 0xFFFF9F1C.toInt())
    }
    /** 九霄第一章的四選一構築；效果只影響短促桌布互動，不改變背景低打擾節奏。 */
    enum class JiuxiaoBuild(val label: String, val color: Int, val attack: Float, val defense: Float, val spirit: Float) {
        METAL("金・破軍", 0xFFFFD166.toInt(), 1.28f, 1.0f, 1.0f),
        WATER("水・回春", 0xFF48CAE4.toInt(), 1.0f, 1.0f, 1.22f),
        WIND("風・疾行", 0xFF72EFDD.toInt(), 1.08f, 1.0f, 1.08f),
        VOID("玄・護脈", 0xFFC77DFF.toInt(), 1.04f, 1.30f, 1.05f)
    }
    private enum class FishCatch(val label: String, val effect: String, val color: Int) {
        TIER_ONE("青鱗小魚", "真氣回復", 0xFF48CAE4.toInt()),
        TIER_TWO("霧腹鯉", "氣血回復", 0xFF80ED99.toInt()),
        TIER_THREE("赤紋刀魚", "攻擊提升", 0xFFFF6B6B.toInt()),
        TIER_FOUR("玄甲鯰", "防禦提升", 0xFFB8B8FF.toInt()),
        TIER_FIVE("幻潮星魚", "看見青玉破綻", 0xFFFFD166.toInt())
    }

    enum class MountType(val label: String, val color: Int, val speedBonus: Float) {
        NONE("步虛", 0, 0f),
        CLOUD_CRANE("踏雲白鶴", 0xFFE0FBFC.toInt(), 28f),
        FLAME_STEED("烈焰赤兔", 0xFFFF5400.toInt(), 38f),
        JADE_QILIN("玄水麒麟", 0xFF4CC9F0.toInt(), 48f)
    }

    enum class FlightMode { WALKING, SWORD_FLIGHT, WING_FLIGHT }

    enum class VeinType(val label: String, val color: Int) {
        WOOD_SPIRIT("青木灵脉", 0xFF52B788.toInt()),
        FIRE_EARTH("离火地脉", 0xFFF77F00.toInt()),
        THUNDER_SKY("紫霄雷脉", 0xFFB5179E.toInt())
    }

    enum class DungeonType(val label: String, val accentColor: Int, val cultivationMultiplier: Float, val spiritStoneMultiplier: Float) {
        OPEN_WORLD("山海大世界", 0xFF4CC9F0.toInt(), 1f, 1f),
        SWORD_TOMB("副本·上古劍塚", 0xFF72EFDD.toInt(), 1.25f, 1f),
        ALCHEMY_RUIN("副本·丹鼎秘境", 0xFFFFD166.toInt(), 1.5f, 1f),
        NETHER_MARKET("副本·幽冥鬼市", 0xFFC77DFF.toInt(), 1f, 1.4f)
    }

    enum class TreasureType(val label: String, val color: Int, val expGain: Float) {
        STAR_HERB("星髓草", 0xFF80ED99.toInt(), 45f),
        PURPLE_FRUIT("紫霄靈果", 0xFFC77DFF.toInt(), 75f),
        SKY_CRYSTAL("九天玄晶", 0xFF48CAE4.toInt(), 110f)
    }

    enum class BeastKind(val label: String, val color: Int, val hp: Float, val dmg: Float, val isBoss: Boolean = false) {
        INK_DRAKE("墨蛟", 0xFF9B5DE5.toInt(), 135f, 18f),
        FLAME_QILIN("火麒麟", 0xFFFF5400.toInt(), 175f, 24f),
        SHADOW_WOLF("幽冥狼", 0xFF5E60CE.toInt(), 110f, 15f),
        BOSS_DEMON_DRAGON("Boss·九幽魔龍", 0xFFFF0054.toInt(), 950f, 36f, true),
        BOSS_TAOTIE("Boss·太古吞天犼", 0xFFFF9E00.toInt(), 1200f, 42f, true)
    }

    private data class Cultivator(
        val name: String,
        var x: Float,
        var y: Float,
        var vx: Float,
        var vy: Float,
        var hp: Float,
        var maxHp: Float,
        var cultivation: Float,
        var realm: Realm,
        val art: ArtStyle,
        var mount: MountType,
        var hasWings: Boolean,
        var flightMode: FlightMode,
        var pillTimer: Float = 0f,
        var attackCd: Float = 0.6f,
        var talismanCd: Float = 2.8f,
        var formationCd: Float = 6.0f,
        var animPhase: Float = Random.nextFloat() * 6.28f,
        var wingPhase: Float = Random.nextFloat() * 6.28f,
        var hitFlash: Float = 0f,
        var qi: Float = 100f,
        var maxQi: Float = 100f,
        var guardTimer: Float = 0f,
        var dodgeTimer: Float = 0f,
        var combo: Int = 0
    )

    private data class Beast(
        val kind: BeastKind,
        var x: Float,
        var y: Float,
        var hp: Float,
        val maxHp: Float,
        val dmg: Float,
        var isPet: Boolean = false,
        var attackCd: Float = 1.1f,
        var animPhase: Float = Random.nextFloat() * 6.28f,
        var hitFlash: Float = 0f
    )

    private data class SpiritVein(
        val type: VeinType,
        var x: Float,
        var y: Float,
        val radius: Float,
        var pulse: Float = 0f,
        var life: Float = 22f,
        var harvested: Boolean = false
    )

    private data class FormationArray(
        var x: Float,
        var y: Float,
        val radius: Float,
        val color: Int,
        var angle: Float = 0f,
        var life: Float = 6.5f,
        var tickCd: Float = 0.5f
    )

    private data class TalismanProjectile(
        var x: Float,
        var y: Float,
        var vx: Float,
        var vy: Float,
        var spin: Float = 0f,
        val dmg: Float,
        var life: Float = 2.0f
    )

    private data class TreasureNode(
        val type: TreasureType,
        var x: Float,
        var y: Float,
        var bobPhase: Float = Random.nextFloat() * 6.28f,
        var life: Float = 20f
    )

    private data class FlyingSword(
        var x: Float,
        var y: Float,
        var vx: Float,
        var vy: Float,
        val dmg: Float,
        val color: Int,
        val element: JiuxiaoContentSystem.Element = JiuxiaoContentSystem.Element.METAL,
        var life: Float = 1.6f
    )

    private data class FxSpark(
        var x: Float,
        var y: Float,
        var vx: Float,
        var vy: Float,
        val color: Int,
        val size: Float,
        var life: Float,
        val maxLife: Float
    )

    private data class SlashArc(
        val x1: Float,
        val y1: Float,
        val x2: Float,
        val y2: Float,
        val color: Int,
        var life: Float = 0.30f
    )

    private val cultivators = ArrayList<Cultivator>()
    private val beasts = ArrayList<Beast>()
    private val veins = ArrayList<SpiritVein>()
    private val formations = ArrayList<FormationArray>()
    private val talismans = ArrayList<TalismanProjectile>()
    private val treasures = ArrayList<TreasureNode>()
    private val swords = ArrayList<FlyingSword>()
    private val sparks = ArrayList<FxSpark>()
    private val arcs = ArrayList<SlashArc>()

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val hudPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 23f
    }
    private val subHudPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 20f
    }

    private var beastSpawnTimer = 1.4f
    private var treasureSpawnTimer = 1.6f
    private var veinSpawnTimer = 3.0f
    private var bossSpawnTimer = 18.0f
    private var dungeonTimer = 24.0f
    private var auctionTimer = 14.0f
    private var alchemyTimer = 7.0f
    private var towerFloor = 1
    private var towerKills = 0
    private var spiritStones = 120
    private var currentDungeon = DungeonType.OPEN_WORLD
    private var auctionBanner = "黑市待开市"
    private var auctionBannerTimer = 0f
    private var lastTouchX = -1f
    private var lastTouchY = -1f
    private var initialized = false
    private var currentWidth = 1080f
    private var currentHeight = 1920f
    private var savedTowerFloor = 1
    private var savedTowerKills = 0
    private var savedSpiritStones = 120
    private var savedLeadCultivation = 0f
    private var savedLeadRealmOrdinal = Realm.FOUNDATION.ordinal
    private var savedLeadMountOrdinal = MountType.CLOUD_CRANE.ordinal
    private var savedLeadHasWings = true
    private var worldMode = SettingsActivity.MODE_OPEN_WORLD
    private var alchemyTargetIndex = 0
    private var jiuxiaoBuild = JiuxiaoBuild.METAL
    private var branchChoice = 0
    private var fishingGear = 0 // 0 無釣具，1 青竹釣竿，2 水紋捕具，3 船支，4 魚叉（後兩者為能力提示）
    private var lastCatch = "尚未垂釣"
    private var chapterPhase = 1
    private var bossDangerTimer = 0f
    private var bossWeaknessTimer = 0f
    private var lastAction = "斷脈古道：觀看巡行 · 點擊採集／攻擊 · 滑動劍氣"
    private var lastActionTimer = 0f

    private fun minWorldY(h: Float) = h * 0.17f
    private fun maxWorldY(h: Float) = h * 0.74f

    fun setWorldMode(mode: String) {
        val normalized = when (mode) {
            SettingsActivity.MODE_DUNGEON -> SettingsActivity.MODE_DUNGEON
            SettingsActivity.MODE_INFINITE_TOWER -> SettingsActivity.MODE_INFINITE_TOWER
            else -> SettingsActivity.MODE_OPEN_WORLD
        }
        if (normalized == worldMode) return
        worldMode = normalized
        currentDungeon = if (worldMode == SettingsActivity.MODE_DUNGEON) DungeonType.SWORD_TOMB else DungeonType.OPEN_WORLD
        dungeonTimer = 22f
        lastAction = when (worldMode) {
            SettingsActivity.MODE_DUNGEON -> "秘境副本已開啟：劍塚、丹鼎與鬼市將輪替"
            SettingsActivity.MODE_INFINITE_TOWER -> "無盡通天塔已開啟：每四次擊破登上一層"
            else -> "山海開放世界已開啟：自由巡遊與採集"
        }
        lastActionTimer = 4f
    }

    fun reset(width: Float, height: Float) {
        currentWidth = width.coerceAtLeast(100f)
        currentHeight = height.coerceAtLeast(100f)
        cultivators.clear()
        beasts.clear()
        veins.clear()
        formations.clear()
        talismans.clear()
        treasures.clear()
        swords.clear()
        sparks.clear()
        arcs.clear()
        contentSystem.reset()

        val profiles = listOf(
            Triple("青嵐", ArtStyle.SWORD_LOTUS, MountType.CLOUD_CRANE),
            Triple("玄霄", ArtStyle.VOID_AETHER, MountType.FLAME_STEED),
            Triple("牧塵", ArtStyle.NINE_TURN_BODY, MountType.JADE_QILIN)
        )
        profiles.forEachIndexed { idx, (name, art, mount) ->
            cultivators += Cultivator(
                name = name,
                x = currentWidth * (0.24f + idx * 0.26f),
                y = currentHeight * (0.36f + idx * 0.11f),
                vx = if (idx % 2 == 0) 55f else -55f,
                vy = 20f,
                hp = 150f,
                maxHp = 150f,
                cultivation = idx * 45f,
                realm = if (idx == 0) Realm.FOUNDATION else Realm.QI,
                art = art,
                mount = if (idx == 0) mount else MountType.NONE,
                hasWings = idx == 0,
                flightMode = if (idx == 0) FlightMode.WING_FLIGHT else FlightMode.SWORD_FLIGHT
            )
        }

        repeat(2) { spawnVein() }
        repeat(3) { spawnTreasure() }
        repeat(2) { spawnBeast(asPet = false, forceBoss = false) }
        initialized = true
        applySavedProgress()
    }

    /** Restore durable advancement only; transient entities are regenerated for the new surface. */
    fun restoreProgress(preferences: android.content.SharedPreferences) {
        savedTowerFloor = preferences.getInt("world_tower_floor", 1).coerceAtLeast(1)
        savedTowerKills = preferences.getInt("world_tower_kills", 0).coerceIn(0, 3)
        savedSpiritStones = preferences.getInt("world_spirit_stones", 120).coerceAtLeast(0)
        savedLeadCultivation = preferences.getFloat("world_lead_cultivation", 0f).coerceAtLeast(0f)
        savedLeadRealmOrdinal = preferences.getInt("world_lead_realm", Realm.FOUNDATION.ordinal)
            .coerceIn(Realm.entries.indices)
        savedLeadMountOrdinal = preferences.getInt("world_lead_mount", MountType.CLOUD_CRANE.ordinal)
            .coerceIn(MountType.entries.indices)
        savedLeadHasWings = preferences.getBoolean("world_lead_wings", true)
        jiuxiaoBuild = JiuxiaoBuild.entries.getOrElse(preferences.getInt("jiuxiao_build", JiuxiaoBuild.METAL.ordinal)) { JiuxiaoBuild.METAL }
        branchChoice = preferences.getInt("jiuxiao_branch", 0).coerceIn(0, 3)
        fishingGear = preferences.getInt("jiuxiao_fishing_gear", 0).coerceIn(0, 4)
        lastCatch = preferences.getString("jiuxiao_last_catch", "尚未垂釣") ?: "尚未垂釣"
        contentSystem.restore(preferences)
        contentSystem.setBuild(jiuxiaoBuild.ordinal)
        contentSystem.setFishingGear(fishingGear)
        applySavedProgress()
    }

    /** Persist progression without serializing short-lived combat objects or timers. */
    fun saveProgress(preferences: android.content.SharedPreferences) {
        val lead = cultivators.maxByOrNull { it.realm.ordinal * 10000f + it.cultivation }
        if (lead != null) {
            savedLeadCultivation = lead.cultivation
            savedLeadRealmOrdinal = lead.realm.ordinal
            savedLeadMountOrdinal = lead.mount.ordinal
            savedLeadHasWings = lead.hasWings
        }
        savedTowerFloor = towerFloor
        savedTowerKills = towerKills
        savedSpiritStones = spiritStones
        preferences.edit()
            .putInt("world_tower_floor", savedTowerFloor)
            .putInt("world_tower_kills", savedTowerKills)
            .putInt("world_spirit_stones", savedSpiritStones)
            .putFloat("world_lead_cultivation", savedLeadCultivation)
            .putInt("world_lead_realm", savedLeadRealmOrdinal)
            .putInt("world_lead_mount", savedLeadMountOrdinal)
            .putBoolean("world_lead_wings", savedLeadHasWings)
            .putInt("jiuxiao_build", jiuxiaoBuild.ordinal)
            .putInt("jiuxiao_branch", branchChoice)
            .putInt("jiuxiao_fishing_gear", fishingGear)
            .putString("jiuxiao_last_catch", lastCatch)
            .apply()
        contentSystem.save(preferences)
    }

    private fun applySavedProgress() {
        towerFloor = savedTowerFloor
        towerKills = savedTowerKills
        spiritStones = savedSpiritStones
        val lead = cultivators.firstOrNull() ?: return
        lead.realm = Realm.entries[savedLeadRealmOrdinal.coerceIn(Realm.entries.indices)]
        lead.cultivation = savedLeadCultivation.coerceAtMost(lead.realm.maxCultivation - 0.01f)
        lead.mount = MountType.entries[savedLeadMountOrdinal.coerceIn(MountType.entries.indices)]
        lead.hasWings = savedLeadHasWings || lead.realm.ordinal >= Realm.GOLDEN_CORE.ordinal
        lead.maxHp = 150f * lead.realm.powerScale * if (jiuxiaoBuild == JiuxiaoBuild.WATER) 1.18f else 1f
        lead.hp = lead.maxHp
        lead.maxQi = 100f * jiuxiaoBuild.spirit
        lead.qi = lead.maxQi
        if (lead.hasWings) {
            lead.flightMode = FlightMode.WING_FLIGHT
        }
    }

    fun setJiuxiaoBuild(buildOrdinal: Int) {
        jiuxiaoBuild = JiuxiaoBuild.entries.getOrElse(buildOrdinal.coerceIn(0, JiuxiaoBuild.entries.lastIndex)) { JiuxiaoBuild.METAL }
        contentSystem.setBuild(jiuxiaoBuild.ordinal)
        cultivators.firstOrNull()?.let { lead ->
            lead.maxHp = 150f * lead.realm.powerScale * if (jiuxiaoBuild == JiuxiaoBuild.WATER) 1.18f else 1f
            lead.hp = lead.hp.coerceAtMost(lead.maxHp)
            lead.maxQi = 100f * jiuxiaoBuild.spirit
            lead.qi = lead.qi.coerceAtMost(lead.maxQi)
        }
        lastAction = "構築切換：${jiuxiaoBuild.label}"
        lastActionTimer = 4f
    }

    private fun triggerStoneTablet() {
        branchChoice = (branchChoice % 3) + 1
        val lead = cultivators.firstOrNull()
        when (branchChoice) {
            1 -> { lead?.let { it.hp = (it.hp + it.maxHp * 0.35f).coerceAtMost(it.maxHp) }; lastAction = "斷碑分歧：救商隊 · 氣血回復" }
            2 -> { lastAction = "斷碑分歧：借黑霧 · 攻勢增強" }
            else -> { spiritStones += 40; lastAction = "斷碑分歧：沉默觀望 · 靈石 +40" }
        }
        contentSystem.onExistingHotspot(branchChoice = branchChoice)
        chapterPhase = 2
        lastActionTimer = 5f
    }

    private fun fishAtPond() {
        if (fishingGear == 0) { lastAction = "水漥：需要青竹釣竿或水紋捕具（由黑市取得）"; lastActionTimer = 4f; return }
        val caught = FishCatch.entries[Random.nextInt(FishCatch.entries.size)]
        contentSystem.catchFish()
        lastCatch = "${caught.label}（${caught.effect}）"
        val lead = cultivators.firstOrNull()
        when (caught) {
            FishCatch.TIER_ONE -> lead?.let { it.qi = (it.qi + it.maxQi * .25f).coerceAtMost(it.maxQi) }
            FishCatch.TIER_TWO -> lead?.let { it.hp = (it.hp + it.maxHp * .30f).coerceAtMost(it.maxHp) }
            FishCatch.TIER_THREE -> lastAction = "釣獲${caught.label}：${caught.effect}"
            FishCatch.TIER_FOUR -> lastAction = "釣獲${caught.label}：${caught.effect}"
            FishCatch.TIER_FIVE -> { bossWeaknessTimer = 8f; lastAction = "釣獲${caught.label}：青玉破綻已可預見" }
        }
        spiritStones += 12 + caught.ordinal * 8
        lastAction = "釣獲${caught.label}：${caught.effect} · 靈石 +${12 + caught.ordinal * 8}"
        lastActionTimer = 5f
        spawnBurst(currentWidth * .18f, currentHeight * .62f, caught.color, 16)
    }

    fun onTap(x: Float, y: Float, width: Float, height: Float) {
        if (width <= 10f || height <= 10f) return
        val clampedY = y.coerceIn(minWorldY(height), maxWorldY(height))
        // 桌布上以固定、低打擾熱區承載章節物件：右側斷碑、左下水漥。
        if (x > width * 0.74f && clampedY > height * 0.50f) { triggerStoneTablet(); return }
        if (x < width * 0.30f && clampedY > height * 0.55f) { contentSystem.onExistingHotspot(zoneHotspot = JiuxiaoContentSystem.Zone.POND); fishAtPond(); return }
        if (x > width * 0.34f && x < width * 0.66f && clampedY > height * 0.68f) {
            if (fishingGear >= 4) {
                contentSystem.onExistingHotspot(zoneHotspot = JiuxiaoContentSystem.Zone.SEA_NEST)
                lastAction = "魚叉入口：海怪巢穴已開啟，背景循環正在追獵"
            } else if (fishingGear >= 3) {
                contentSystem.onExistingHotspot(zoneHotspot = JiuxiaoContentSystem.Zone.NEAR_SEA)
                lastAction = "船支入口：近海海釣已開啟，大型魚仍以微循環呈現"
            } else {
                lastAction = "近海入口：先從黑市取得船支；魚叉可追獵海怪"
            }
            lastActionTimer = 4f
            return
        }
        contentSystem.onTap(x, y, width, height)?.let { action -> lastAction = action; lastActionTimer = 4f; return }
        val treasure = treasures.minByOrNull { hypot(it.x - x, it.y - clampedY) }
        if (treasure != null && hypot(treasure.x - x, treasure.y - clampedY) <= width * 0.12f) {
            collectTreasure(treasure, cultivators.minByOrNull { hypot(it.x - treasure.x, it.y - treasure.y) })
            treasures.remove(treasure)
            return
        }
        val vein = veins.firstOrNull { !it.harvested && hypot(it.x - x, it.y - clampedY) <= it.radius }
        if (vein != null) {
            vein.harvested = true
            spiritStones += 22
            cultivators.firstOrNull()?.let { gainCultivation(it, 30f) }
            lastAction = "採得${vein.type.label}：靈石 +22"
            lastActionTimer = 4f
            spawnBurst(vein.x, vein.y, vein.type.color, 18)
            return
        }
        arcs += SlashArc(x, clampedY - height * 0.16f, x, clampedY, 0xFFFFD166.toInt(), 0.36f)
        spawnBurst(x, clampedY, 0xFFFFD166.toInt(), 24)

        if (spiritStones >= 25 && formations.size < 3) {
            spiritStones -= 25
            formations += FormationArray(x, clampedY, width * 0.13f, 0xFF72EFDD.toInt(), 0f, 5.5f, 0.45f)
            lastAction = "天罡劍陣發動：靈石 −25"
        } else if (spiritStones < 25) {
            lastAction = "靈石不足 25：仍可滑動施展劍氣"
        }
        contentSystem.recordAttack()
        lastActionTimer = 3f

        val boss = beasts.firstOrNull { it.kind.isBoss }
        if (bossDangerTimer > 0f && boss != null && hypot(boss.x - x, boss.y - clampedY) <= width * 0.22f) {
            bossDangerTimer = 0f
            bossWeaknessTimer = 3.5f
            val spec = contentSystem.currentAttack()
            val perfectDamage = 100f * jiuxiaoBuild.attack * contentSystem.buildBonus() * spec.multiplier
            applyElementHit(boss, spec, perfectDamage)
            lastAction = "完美格擋！${spec.name}反震朱砂攻勢，青玉破綻開啟"
            lastActionTimer = 4f
            spawnBurst(boss.x, boss.y, 0xFF72EFDD.toInt(), 24)
            return
        }

        val radius = width * 0.18f
        val bIter = beasts.iterator()
        while (bIter.hasNext()) {
            val b = bIter.next()
            if (b.isPet) continue
            if (hypot(b.x - x, b.y - clampedY) <= radius) {
                val lead = cultivators.firstOrNull()
                val spec = contentSystem.currentAttack()
                val damage = 65f * jiuxiaoBuild.attack * contentSystem.buildBonus() * spec.multiplier * if (b.kind.isBoss && bossWeaknessTimer > 0f) 2.2f else 1f
                applyElementHit(b, spec, damage)
                lastAction = "${spec.name}・${spec.form.effect}"
                if (b.kind.isBoss) bossWeaknessTimer = 0f
                b.hitFlash = 0.25f
                if (b.hp <= 0f) {
                    onBeastDefeated(b, bIter)
                }
            }
        }
    }

    fun onDragStart(x: Float, y: Float) {
        lastTouchX = x
        lastTouchY = y
    }

    fun onDragMove(x: Float, y: Float, width: Float, height: Float) {
        if (lastTouchX < 0f) {
            lastTouchX = x
            lastTouchY = y
            return
        }
        val dist = hypot(x - lastTouchX, y - lastTouchY)
        if (dist < 24f) return
        arcs += SlashArc(lastTouchX, lastTouchY, x, y, 0xFF72EFDD.toInt(), 0.28f)
        spawnBurst(x, y, 0xFF72EFDD.toInt(), 8)

        val hitRadius = width * 0.095f
        val bIter = beasts.iterator()
        while (bIter.hasNext()) {
            val b = bIter.next()
            if (b.isPet) continue
            val d = pointToSegmentDist(b.x, b.y, lastTouchX, lastTouchY, x, y)
            if (d <= hitRadius) {
                val spec = contentSystem.currentAttack()
                applyElementHit(b, spec, 45f * jiuxiaoBuild.attack * contentSystem.buildBonus() * spec.multiplier)
                b.hitFlash = 0.2f
                if (b.hp <= 0f) {
                    onBeastDefeated(b, bIter)
                }
            }
        }
        lastTouchX = x
        lastTouchY = y
    }

    fun onDragEnd() {
        lastTouchX = -1f
        lastTouchY = -1f
    }

    /** 每一系不是換顏色，而是對同一個低打擾碰撞模型施加不同攻法結果。 */
    private fun applyElementHit(target: Beast, spec: JiuxiaoContentSystem.AttackSpec, damage: Float) {
        target.hp -= damage
        when (spec.form) {
            JiuxiaoContentSystem.AttackForm.BREAK -> if (target.kind.isBoss) bossWeaknessTimer = 3.5f
            JiuxiaoContentSystem.AttackForm.ROOT -> target.attackCd += 0.8f
            JiuxiaoContentSystem.AttackForm.TIDE -> cultivators.firstOrNull()?.let { it.qi = (it.qi + it.maxQi * .06f).coerceAtMost(it.maxQi) }
            JiuxiaoContentSystem.AttackForm.BURN -> target.hp -= damage * .12f
            JiuxiaoContentSystem.AttackForm.CRUSH -> target.x += if (target.x < currentWidth * .5f) -18f else 18f
            JiuxiaoContentSystem.AttackForm.DASH -> target.hp -= damage * .16f
            JiuxiaoContentSystem.AttackForm.CHAIN -> beasts.filter { it !== target && !it.isPet && hypot(it.x - target.x, it.y - target.y) < currentWidth * .16f }.forEach { it.hp -= damage * .28f }
            JiuxiaoContentSystem.AttackForm.FREEZE -> target.attackCd += 1.4f
            JiuxiaoContentSystem.AttackForm.PURIFY -> if (target.kind.isBoss) bossWeaknessTimer = (bossWeaknessTimer + 1.5f).coerceAtMost(8f)
            JiuxiaoContentSystem.AttackForm.DRAIN -> target.attackCd += .45f
            JiuxiaoContentSystem.AttackForm.TOXIN -> target.hp -= damage * .10f
            JiuxiaoContentSystem.AttackForm.HEX -> if (target.kind.isBoss) bossWeaknessTimer = 2.5f
            JiuxiaoContentSystem.AttackForm.MIRROR -> cultivators.firstOrNull()?.let { it.dodgeTimer = 1.2f }
            JiuxiaoContentSystem.AttackForm.SOUL -> cultivators.firstOrNull()?.let { it.qi = (it.qi + it.maxQi * .12f).coerceAtMost(it.maxQi) }
            JiuxiaoContentSystem.AttackForm.AURA -> cultivators.forEach { it.qi = (it.qi + it.maxQi * .035f).coerceAtMost(it.maxQi) }
            JiuxiaoContentSystem.AttackForm.AMBUSH -> if (target.x > currentWidth * .58f) target.hp -= damage * .22f
            JiuxiaoContentSystem.AttackForm.NULLIFY -> { target.attackCd += .9f; if (target.kind.isBoss) bossWeaknessTimer = 4f }
        }
        target.hitFlash = 0.22f
        spawnBurst(target.x, target.y, spec.color, 8)
    }

    fun updateAndDraw(canvas: Canvas, width: Float, height: Float, dt: Float, tiltRoll: Float) {
        if (width <= 10f || height <= 10f) return
        if (!initialized) reset(width, height)
        currentWidth = width
        currentHeight = height

        val step = dt.coerceIn(0.005f, 0.05f)
        contentSystem.update(step, width, height)
        bossDangerTimer = (bossDangerTimer - step).coerceAtLeast(0f)
        bossWeaknessTimer = (bossWeaknessTimer - step).coerceAtLeast(0f)
        val minY = minWorldY(height)
        val maxY = maxWorldY(height)

        if (auctionBannerTimer > 0f) auctionBannerTimer = (auctionBannerTimer - step).coerceAtLeast(0f)
        if (lastActionTimer > 0f) lastActionTimer = (lastActionTimer - step).coerceAtLeast(0f)

        veinSpawnTimer -= step
        if (veinSpawnTimer <= 0f) {
            if (veins.size < 3) spawnVein()
            veinSpawnTimer = 6.5f
        }

        treasureSpawnTimer -= step
        if (treasureSpawnTimer <= 0f) {
            if (treasures.size < 6) spawnTreasure()
            treasureSpawnTimer = 3.0f
        }

        beastSpawnTimer -= step
        if (beastSpawnTimer <= 0f) {
            val wildCount = beasts.count { !it.isPet && !it.kind.isBoss }
            if (wildCount < 5) spawnBeast(asPet = false, forceBoss = false)
            beastSpawnTimer = 3.2f
        }

        bossSpawnTimer -= step
        if (bossSpawnTimer <= 0f) {
            if (beasts.none { it.kind.isBoss }) {
                spawnBeast(asPet = false, forceBoss = true)
                bossDangerTimer = 2.5f
            }
            bossSpawnTimer = 26.0f
        }

        if (worldMode == SettingsActivity.MODE_DUNGEON) {
            dungeonTimer -= step
            if (dungeonTimer <= 0f) {
                val dungeons = listOf(DungeonType.SWORD_TOMB, DungeonType.ALCHEMY_RUIN, DungeonType.NETHER_MARKET)
                val currentIdx = dungeons.indexOf(currentDungeon).coerceAtLeast(0)
                currentDungeon = dungeons[(currentIdx + 1) % dungeons.size]
                dungeonTimer = 22.0f
                repeat(2) { spawnTreasure() }
            }
        } else {
            currentDungeon = DungeonType.OPEN_WORLD
        }

        auctionTimer -= step
        if (auctionTimer <= 0f) {
            runBlackMarketAuction()
            auctionTimer = 15.0f
        }

        alchemyTimer -= step
        if (alchemyTimer <= 0f) {
            performAlchemy()
            alchemyTimer = 7.5f
        }

        updateVeins(step)
        updateTreasures(step)
        updateFormations(step)
        updateCultivators(step, width, minY, maxY, tiltRoll)
        updateBeasts(step, width, minY, maxY, tiltRoll)
        updateTalismans(step, width, minY, maxY)
        updateSwords(step, width, minY, maxY)
        updateFx(step)

        drawCelestialBackdrop(canvas, width, minY, maxY, tiltRoll)
        veins.forEach { drawVein(canvas, it) }
        formations.forEach { drawFormation(canvas, it) }
        treasures.forEach { drawTreasure(canvas, it) }
        beasts.forEach { drawBeast(canvas, it, width) }
        cultivators.forEach { drawCultivator(canvas, it, width) }
        talismans.forEach { drawTalisman(canvas, it) }
        swords.forEach { drawSword(canvas, it) }
        arcs.forEach { drawArc(canvas, it) }
        sparks.forEach { drawSpark(canvas, it) }
        drawJiuxiaoObjects(canvas, width, height)
        contentSystem.draw(canvas, width, height, minY)
        drawImmortalHud(canvas, width, minY)
    }

    private fun drawCelestialBackdrop(canvas: Canvas, width: Float, minY: Float, maxY: Float, tiltRoll: Float) {
        // Subtle mountain & floating island silhouettes
        val shift = tiltRoll * width * 0.06f
        fillPaint.color = 0x221B263B.toInt()
        val ridge = Path().apply {
            moveTo(0f, maxY)
            lineTo(width * 0.18f + shift, maxY - 95f)
            lineTo(width * 0.42f + shift, maxY - 40f)
            lineTo(width * 0.68f + shift, maxY - 120f)
            lineTo(width, maxY - 55f)
            lineTo(width, maxY + 12f)
            lineTo(0f, maxY + 12f)
            close()
        }
        canvas.drawPath(ridge, fillPaint)

        // Floating immortal island
        val islandX = width * 0.76f - shift * 1.4f
        val islandY = minY + 48f
        fillPaint.color = 0x332B2D42.toInt()
        val island = Path().apply {
            moveTo(islandX - 58f, islandY)
            lineTo(islandX + 58f, islandY)
            lineTo(islandX + 24f, islandY + 34f)
            lineTo(islandX - 18f, islandY + 26f)
            close()
        }
        canvas.drawPath(island, fillPaint)
        linePaint.color = currentDungeon.accentColor
        linePaint.strokeWidth = 2f
        canvas.drawLine(islandX - 54f, islandY, islandX + 54f, islandY, linePaint)
    }

    private fun spawnVein() {
        val type = VeinType.entries[Random.nextInt(VeinType.entries.size)]
        veins += SpiritVein(
            type = type,
            x = currentWidth * (Random.nextFloat() * 0.68f + 0.16f),
            y = currentHeight * (Random.nextFloat() * 0.42f + 0.25f),
            radius = currentWidth * 0.11f
        )
    }

    private fun spawnTreasure() {
        val type = TreasureType.entries[Random.nextInt(TreasureType.entries.size)]
        treasures += TreasureNode(
            type = type,
            x = currentWidth * (Random.nextFloat() * 0.76f + 0.12f),
            y = currentHeight * (Random.nextFloat() * 0.48f + 0.21f)
        )
    }

    private fun spawnBeast(asPet: Boolean, forceBoss: Boolean) {
        val kind = if (forceBoss) {
            if (Random.nextBoolean()) BeastKind.BOSS_DEMON_DRAGON else BeastKind.BOSS_TAOTIE
        } else {
            val normals = listOf(BeastKind.INK_DRAKE, BeastKind.FLAME_QILIN, BeastKind.SHADOW_WOLF)
            normals[Random.nextInt(normals.size)]
        }
        val sideLeft = Random.nextBoolean()
        val bx = if (forceBoss) currentWidth * 0.5f else if (sideLeft) currentWidth * 0.12f else currentWidth * 0.88f
        val by = minWorldY(currentHeight) + Random.nextFloat() * (maxWorldY(currentHeight) - minWorldY(currentHeight))
        val floorScale = if (worldMode == SettingsActivity.MODE_INFINITE_TOWER) 1f + (towerFloor - 1) * 0.12f else 1f
        beasts += Beast(
            kind = kind,
            x = bx,
            y = by,
            hp = kind.hp * floorScale,
            maxHp = kind.hp * floorScale,
            dmg = kind.dmg * if (worldMode == SettingsActivity.MODE_INFINITE_TOWER) 1f + (towerFloor - 1) * 0.08f else 1f,
            isPet = asPet
        )
        if (forceBoss) {
            spawnBurst(bx, by, kind.color, 28)
        }
    }

    private fun collectTreasure(t: TreasureNode, picker: Cultivator?) {
        val collector = picker ?: cultivators.firstOrNull()
        if (collector != null) {
            collector.hp = (collector.hp + 25f).coerceAtMost(collector.maxHp)
            gainCultivation(collector, t.type.expGain)
        }
        spiritStones += 15
        lastAction = "採得${t.type.label}：修為 +${t.type.expGain.toInt()} · 靈石 +15"
        lastActionTimer = 4f
        spawnBurst(t.x, t.y, t.type.color, 14)
    }

    private fun runBlackMarketAuction() {
        val target = cultivators.maxByOrNull { it.cultivation } ?: return
        if (spiritStones < 50) {
            auctionBanner = "黑市未成交：需 50 靈石"
            auctionBannerTimer = 5.0f
            return
        }
        spiritStones -= 50
        val roll = Random.nextInt(4)
        when (roll) {
            0 -> {
                val mounts = listOf(MountType.CLOUD_CRANE, MountType.FLAME_STEED, MountType.JADE_QILIN)
                val prize = mounts[Random.nextInt(mounts.size)]
                if (target.mount == prize) {
                    gainCultivation(target, 85f)
                    auctionBanner = "黑市折價換得修為丹"
                } else {
                    target.mount = prize
                    auctionBanner = "黑市成交：坐騎·${target.mount.label}（−50）"
                }
            }
            1 -> {
                if (target.hasWings) {
                    gainCultivation(target, 85f)
                    auctionBanner = "黑市折價換得修為丹"
                } else {
                    target.hasWings = true
                    target.flightMode = FlightMode.WING_FLIGHT
                    auctionBanner = "黑市成交：太古靈翼（−50）"
                }
            }
            2 -> {
                gainCultivation(target, 95f)
                auctionBanner = "黑市成交：九轉仙丹（−50）"
            }
            else -> {
                fishingGear = (fishingGear + 1).coerceAtMost(4)
                val item = when (fishingGear) {
                    1 -> "青竹釣竿"
                    2 -> "水紋捕具"
                    3 -> "船支（近海提示）"
                    else -> "魚叉（海怪提示）"
                }
                auctionBanner = "黑市成交：$item（−50）"
            }
        }
        auctionBannerTimer = 5.0f
        contentSystem.setFishingGear(fishingGear)
        spawnBurst(target.x, target.y - 26f, 0xFFFFD166.toInt(), 18)
    }

    private fun performAlchemy() {
        if (spiritStones < 30 || cultivators.isEmpty()) return
        spiritStones -= 30
        val c = cultivators[alchemyTargetIndex % cultivators.size]
        alchemyTargetIndex++
        c.pillTimer = 2.6f
        c.hp = (c.hp + c.maxHp * 0.25f).coerceAtMost(c.maxHp)
        gainCultivation(c, 32f)
        lastAction = "煉丹助修：${c.name} 修為 +32 · 靈石 −30"
        lastActionTimer = 4f
        spawnBurst(c.x, c.y - 22f, 0xFFFFD166.toInt(), 8)
    }

    private fun onBeastDefeated(b: Beast, iter: MutableIterator<Beast>) {
        spawnBurst(b.x, b.y, b.kind.color, if (b.kind.isBoss) 32 else 16)
        val exp = if (b.kind.isBoss) 140f else 32f
        val baseStones = if (b.kind.isBoss) 150 else 25
        spiritStones += (baseStones * currentDungeon.spiritStoneMultiplier).toInt()
        cultivators.forEach { gainCultivation(it, exp) }

        if (worldMode == SettingsActivity.MODE_INFINITE_TOWER) {
            towerKills++
            if (towerKills >= 4) {
                towerKills = 0
                towerFloor++
                lastAction = "通天塔突破：登上第 ${towerFloor} 層"
                lastActionTimer = 5f
            }
        }

        val petCount = beasts.count { it.isPet }
        if (!b.kind.isBoss && petCount < 2 && Random.nextFloat() < 0.42f) {
            b.isPet = true
            b.hp = b.maxHp * 0.85f
            b.hitFlash = 0.3f
        } else {
            iter.remove()
        }
    }

    private fun gainCultivation(c: Cultivator, amount: Float) {
        val inVein = veins.any { hypot(it.x - c.x, it.y - c.y) <= it.radius }
        val mult = (if (c.pillTimer > 0f) 1.3f else 1.0f) * (if (inVein) 1.5f else 1.0f) * currentDungeon.cultivationMultiplier
        c.cultivation += amount * mult
        while (c.cultivation >= c.realm.maxCultivation) {
            c.cultivation -= c.realm.maxCultivation
            val nextIdx = (c.realm.ordinal + 1).coerceAtMost(Realm.entries.lastIndex)
            c.realm = Realm.entries[nextIdx]
            c.maxHp = 150f * c.realm.powerScale
            c.hp = c.maxHp
            if (c.realm.ordinal >= Realm.GOLDEN_CORE.ordinal) {
                c.hasWings = true
                c.flightMode = FlightMode.WING_FLIGHT
            }
            spawnBurst(c.x, c.y - 28f, c.realm.auraColor, 22)
        }
    }

    private fun updateVeins(dt: Float) {
        val iter = veins.iterator()
        while (iter.hasNext()) {
            val v = iter.next()
            v.pulse += dt * 3f
            v.life -= dt
            if (v.life <= 0f) iter.remove()
        }
    }

    private fun updateTreasures(dt: Float) {
        val iter = treasures.iterator()
        while (iter.hasNext()) {
            val t = iter.next()
            t.bobPhase += dt * 3.5f
            t.life -= dt
            if (t.life <= 0f) iter.remove()
        }
    }

    private fun updateFormations(dt: Float) {
        val iter = formations.iterator()
        while (iter.hasNext()) {
            val f = iter.next()
            f.life -= dt
            f.angle += dt * 1.8f
            f.tickCd -= dt
            if (f.tickCd <= 0f) {
                f.tickCd = 0.55f
                val bIter = beasts.iterator()
                while (bIter.hasNext()) {
                    val b = bIter.next()
                    if (b.isPet) continue
                    if (hypot(b.x - f.x, b.y - f.y) <= f.radius) {
                        b.hp -= 16f
                        b.hitFlash = 0.14f
                        if (b.hp <= 0f) onBeastDefeated(b, bIter)
                    }
                }
            }
            if (f.life <= 0f) iter.remove()
        }
    }

    private fun updateCultivators(dt: Float, width: Float, minY: Float, maxY: Float, tiltRoll: Float) {
        for (c in cultivators) {
            gainCultivation(c, 6.0f * dt)
            c.qi = (c.qi + 4.5f * dt * jiuxiaoBuild.spirit).coerceAtMost(c.maxQi)
            if (c.pillTimer > 0f) c.pillTimer = (c.pillTimer - dt).coerceAtLeast(0f)
            if (c.hitFlash > 0f) c.hitFlash = (c.hitFlash - dt).coerceAtLeast(0f)
            if (c.attackCd > 0f) c.attackCd -= dt
            if (c.talismanCd > 0f) c.talismanCd -= dt
            if (c.formationCd > 0f) c.formationCd -= dt
            c.animPhase += dt * 8f
            c.wingPhase += dt * 11f

            val targetBeast = beasts.filter { !it.isPet }.minByOrNull { hypot(it.x - c.x, it.y - c.y) }
            val targetTreasure = treasures.minByOrNull { hypot(it.x - c.x, it.y - c.y) }
            val desiredX = targetBeast?.x ?: targetTreasure?.x ?: (width * 0.5f)
            val desiredY = (targetBeast?.y ?: targetTreasure?.y ?: ((minY + maxY) * 0.5f)).coerceIn(minY, maxY)

            val dx = desiredX - c.x
            val dy = desiredY - c.y
            val dist = hypot(dx, dy).coerceAtLeast(1f)

            c.flightMode = when {
                c.hasWings && c.y < (minY + maxY) * 0.58f -> FlightMode.WING_FLIGHT
                dist > 95f -> FlightMode.SWORD_FLIGHT
                else -> FlightMode.WALKING
            }

            val flightBonus = when (c.flightMode) {
                FlightMode.WING_FLIGHT -> 34f
                FlightMode.SWORD_FLIGHT -> 24f
                FlightMode.WALKING -> 0f
            }
            val speed = (64f + c.realm.ordinal * 9f + c.mount.speedBonus + flightBonus + tiltRoll * 18f) * if (jiuxiaoBuild == JiuxiaoBuild.WIND) 1.16f else 1f
            c.vx = (dx / dist) * speed
            c.vy = (dy / dist) * speed * 0.78f
            c.x = (c.x + c.vx * dt).coerceIn(width * 0.08f, width * 0.92f)
            c.y = (c.y + c.vy * dt).coerceIn(minY, maxY)

            if (targetBeast != null) {
                val bDist = hypot(targetBeast.x - c.x, targetBeast.y - c.y)
                if (bDist < width * 0.48f && c.attackCd <= 0f) {
                    c.attackCd = 0.78f
                    val ang = atan2(targetBeast.y - c.y, targetBeast.x - c.x)
                    val spec = contentSystem.currentAttack()
                    swords += FlyingSword(c.x, c.y - 14f, cos(ang) * 330f, sin(ang) * 330f, 18f * c.realm.powerScale * jiuxiaoBuild.attack * contentSystem.buildBonus() * spec.multiplier, spec.color, spec.element)
                }
                if (bDist < width * 0.42f && c.talismanCd <= 0f) {
                    c.talismanCd = 3.4f
                    val ang = atan2(targetBeast.y - c.y, targetBeast.x - c.x)
                    talismans += TalismanProjectile(c.x, c.y - 20f, cos(ang) * 260f, sin(ang) * 260f, 0f, 34f * c.realm.powerScale * jiuxiaoBuild.attack)
                }
                if (targetBeast.kind.isBoss && c.formationCd <= 0f && formations.size < 3) {
                    c.formationCd = 9.0f
                    formations += FormationArray(targetBeast.x, targetBeast.y, width * 0.14f, c.realm.auraColor, 0f, 6.5f, 0.45f)
                }
            }
        }

        val tIter = treasures.iterator()
        while (tIter.hasNext()) {
            val t = tIter.next()
            val picker = cultivators.firstOrNull { hypot(it.x - t.x, it.y - t.y) < 46f }
            if (picker != null) {
                collectTreasure(t, picker)
                tIter.remove()
            }
        }
    }

    private fun updateBeasts(dt: Float, width: Float, minY: Float, maxY: Float, tiltRoll: Float) {
        val bIter = beasts.iterator()
        while (bIter.hasNext()) {
            val b = bIter.next()
            if (b.hitFlash > 0f) b.hitFlash = (b.hitFlash - dt).coerceAtLeast(0f)
            if (b.attackCd > 0f) b.attackCd -= dt
            b.animPhase += dt * (if (b.kind.isBoss) 4.5f else 7.5f)

            if (b.isPet) {
                val owner = cultivators.firstOrNull() ?: continue
                val tx = (owner.x - 56f).coerceIn(width * 0.08f, width * 0.92f)
                val ty = (owner.y - 26f).coerceIn(minY, maxY)
                b.x += (tx - b.x) * (3.4f * dt)
                b.y += (ty - b.y) * (3.4f * dt)
                val foe = beasts.firstOrNull { !it.isPet && hypot(it.x - b.x, it.y - b.y) < width * 0.40f }
                if (foe != null && b.attackCd <= 0f) {
                    b.attackCd = 1.1f
                    val ang = atan2(foe.y - b.y, foe.x - b.x)
                    swords += FlyingSword(b.x, b.y, cos(ang) * 300f, sin(ang) * 300f, b.dmg, b.kind.color)
                }
            } else {
                val targetC = cultivators.minByOrNull { hypot(it.x - b.x, it.y - b.y) }
                val tx = targetC?.x ?: (width * 0.5f)
                val ty = targetC?.y ?: ((minY + maxY) * 0.5f)
                val dx = tx - b.x
                val dy = ty - b.y
                val dist = hypot(dx, dy).coerceAtLeast(1f)
                val spd = (if (b.kind.isBoss) 32f else 48f) + tiltRoll * 12f
                b.x = (b.x + (dx / dist) * spd * dt).coerceIn(width * 0.07f, width * 0.93f)
                b.y = (b.y + (dy / dist) * spd * 0.72f * dt).coerceIn(minY, maxY)

                val reach = if (b.kind.isBoss) 74f else 44f
                if (targetC != null && dist < reach && b.attackCd <= 0f) {
                    b.attackCd = 1.3f
                    targetC.hp -= b.dmg / jiuxiaoBuild.defense
                    targetC.hitFlash = 0.2f
                    spawnBurst(targetC.x, targetC.y - 16f, b.kind.color, 10)
                    if (targetC.hp <= 0f) {
                        targetC.hp = targetC.maxHp * 0.8f
                        targetC.x = width * 0.5f
                        targetC.y = (minY + maxY) * 0.5f
                    }
                }
            }
        }
    }

    private fun updateTalismans(dt: Float, width: Float, minY: Float, maxY: Float) {
        val iter = talismans.iterator()
        while (iter.hasNext()) {
            val t = iter.next()
            t.life -= dt
            t.spin += dt * 14f
            t.x += t.vx * dt
            t.y += t.vy * dt
            var exploded = false
            val bIter = beasts.iterator()
            while (bIter.hasNext()) {
                val b = bIter.next()
                if (b.isPet) continue
                if (hypot(b.x - t.x, b.y - t.y) < (if (b.kind.isBoss) 48f else 30f)) {
                    b.hp -= t.dmg
                    b.hitFlash = 0.22f
                    arcs += SlashArc(b.x, b.y - 90f, b.x, b.y, 0xFFFFD166.toInt(), 0.28f)
                    spawnBurst(b.x, b.y, 0xFFFFD166.toInt(), 14)
                    if (b.hp <= 0f) onBeastDefeated(b, bIter)
                    exploded = true
                    break
                }
            }
            if (exploded || t.life <= 0f || t.x < 0f || t.x > width || t.y < minY - 40f || t.y > maxY + 40f) {
                iter.remove()
            }
        }
    }

    private fun updateSwords(dt: Float, width: Float, minY: Float, maxY: Float) {
        val iter = swords.iterator()
        while (iter.hasNext()) {
            val s = iter.next()
            s.life -= dt
            s.x += s.vx * dt
            s.y += s.vy * dt
            var consumed = false
            val bIter = beasts.iterator()
            while (bIter.hasNext()) {
                val b = bIter.next()
                if (b.isPet) continue
                if (hypot(b.x - s.x, b.y - s.y) < (if (b.kind.isBoss) 46f else 28f)) {
                    applyElementHit(b, contentSystem.currentAttack(), s.dmg)
                    spawnBurst(s.x, s.y, s.color, 6)
                    if (b.hp <= 0f) onBeastDefeated(b, bIter)
                    consumed = true
                    break
                }
            }
            if (consumed || s.life <= 0f || s.x < 0f || s.x > width || s.y < minY - 40f || s.y > maxY + 60f) {
                iter.remove()
            }
        }
    }

    private fun updateFx(dt: Float) {
        val pIter = sparks.iterator()
        while (pIter.hasNext()) {
            val p = pIter.next()
            p.life -= dt
            p.vy += 240f * dt
            p.x += p.vx * dt
            p.y += p.vy * dt
            if (p.life <= 0f) pIter.remove()
        }
        val aIter = arcs.iterator()
        while (aIter.hasNext()) {
            val a = aIter.next()
            a.life -= dt
            if (a.life <= 0f) aIter.remove()
        }
    }

    private fun drawVein(canvas: Canvas, v: SpiritVein) {
        val r = v.radius * (0.92f + 0.08f * sin(v.pulse))
        val alpha = if (v.harvested) 0x0C else 0x22
        fillPaint.color = (alpha shl 24) or (v.type.color and 0x00FFFFFF)
        canvas.drawCircle(v.x, v.y, r, fillPaint)
        linePaint.color = ((if (v.harvested) 0x28 else 0x77) shl 24) or (v.type.color and 0x00FFFFFF)
        linePaint.strokeWidth = 2.4f
        canvas.drawCircle(v.x, v.y, r, linePaint)
    }

    private fun drawFormation(canvas: Canvas, f: FormationArray) {
        val alpha = ((f.life / 6.5f).coerceIn(0.25f, 1f) * 210f).toInt()
        canvas.save()
        canvas.rotate(Math.toDegrees(f.angle.toDouble()).toFloat(), f.x, f.y)
        linePaint.color = (alpha shl 24) or (f.color and 0x00FFFFFF)
        linePaint.strokeWidth = 2.4f
        canvas.drawCircle(f.x, f.y, f.radius, linePaint)
        canvas.drawCircle(f.x, f.y, f.radius * 0.78f, linePaint)
        canvas.drawCircle(f.x, f.y, f.radius * 0.35f, linePaint)
        for (i in 0 until 8) {
            val angle = i * PI.toFloat() / 4f
            val inner = f.radius * 0.55f
            val outer = f.radius * 0.96f
            canvas.drawLine(f.x + cos(angle) * inner, f.y + sin(angle) * inner,
                f.x + cos(angle) * outer, f.y + sin(angle) * outer, linePaint)
        }
        for (k in 0..1) {
            val baseAng = k * PI.toFloat() / 3f
            val tri = Path()
            for (i in 0..2) {
                val a = baseAng + i * (2f * PI.toFloat() / 3f)
                val px = f.x + cos(a) * f.radius * 0.68f
                val py = f.y + sin(a) * f.radius * 0.68f
                if (i == 0) tri.moveTo(px, py) else tri.lineTo(px, py)
            }
            tri.close()
            canvas.drawPath(tri, linePaint)
        }
        fillPaint.color = (alpha shl 24) or 0x00E7D39A
        canvas.drawCircle(f.x, f.y, f.radius * 0.07f, fillPaint)
        canvas.restore()
    }

    private fun drawTreasure(canvas: Canvas, t: TreasureNode) {
        val ty = t.y + sin(t.bobPhase) * 5f
        fillPaint.color = (0x38 shl 24) or (t.type.color and 0x00FFFFFF)
        canvas.drawCircle(t.x, ty, 23f, fillPaint)
        fillPaint.color = t.type.color
        val diamond = Path().apply {
            moveTo(t.x, ty - 14f)
            lineTo(t.x + 9f, ty - 2f)
            lineTo(t.x + 5f, ty + 12f)
            lineTo(t.x - 5f, ty + 12f)
            lineTo(t.x - 9f, ty - 2f)
            close()
        }
        canvas.drawPath(diamond, fillPaint)
        linePaint.color = 0xAAFFFFFF.toInt()
        linePaint.strokeWidth = 1.6f
        val facets = Path().apply {
            moveTo(t.x, ty - 14f)
            lineTo(t.x, ty + 12f)
            moveTo(t.x - 9f, ty - 2f)
            lineTo(t.x + 9f, ty - 2f)
        }
        canvas.drawPath(facets, linePaint)
        canvas.drawCircle(t.x, ty, 19f + sin(t.bobPhase) * 2f, linePaint)
    }

    private fun drawBeast(canvas: Canvas, b: Beast, width: Float) {
        val bossMult = if (b.kind.isBoss) 1.85f else 1.0f
        val scale = (width / 1080f).coerceIn(0.85f, 1.3f) * bossMult
        val by = b.y + sin(b.animPhase) * 6f * scale
        val color = b.kind.color
        val sprite = when (b.kind) {
            BeastKind.INK_DRAKE -> R.drawable.beast_ink_drake
            BeastKind.FLAME_QILIN -> R.drawable.beast_flame_qilin
            BeastKind.SHADOW_WOLF -> R.drawable.beast_shadow_wolf
            BeastKind.BOSS_DEMON_DRAGON -> R.drawable.boss_demon_dragon
            BeastKind.BOSS_TAOTIE -> R.drawable.boss_taotie
        }
        if (b.isPet || b.kind.isBoss) {
            linePaint.color = if (b.isPet) 0xAA72EFDD.toInt() else 0x88FF536D.toInt()
            linePaint.strokeWidth = (if (b.kind.isBoss) 3.5f else 2f) * scale
            canvas.drawCircle(b.x, by, (if (b.kind.isBoss) 48f else 36f) * scale, linePaint)
            fillPaint.color = (0x28 shl 24) or (color and 0x00FFFFFF)
            canvas.drawCircle(b.x, by, (if (b.kind.isBoss) 46f else 33f) * scale, fillPaint)
        }
        val spriteW = (if (b.kind.isBoss) 140f else 82f) * scale
        val spriteH = (if (b.kind.isBoss) 128f else 78f) * scale
        art.drawFit(canvas, sprite, b.x, by - spriteH * 0.12f, spriteW, spriteH,
            flipX = b.x < width * 0.5f)
        if (b.hitFlash > 0f) {
            linePaint.color = 0xDDF8FFFF.toInt()
            linePaint.strokeWidth = 2.5f * scale
            canvas.drawCircle(b.x, by - 4f * scale, spriteW * 0.38f, linePaint)
        }
        val barW = (if (b.kind.isBoss) 54f else 38f) * scale
        val ratio = (b.hp / b.maxHp).coerceIn(0f, 1f)
        fillPaint.color = 0x88000000.toInt()
        canvas.drawRoundRect(b.x - barW * 0.5f, by - spriteH * 0.68f, b.x + barW * 0.5f,
            by - spriteH * 0.68f + 5f * scale, 3f * scale, 3f * scale, fillPaint)
        fillPaint.color = if (b.isPet) 0xFF72EFDD.toInt() else color
        canvas.drawRoundRect(b.x - barW * 0.5f, by - spriteH * 0.68f,
            b.x - barW * 0.5f + barW * ratio, by - spriteH * 0.68f + 5f * scale,
            3f * scale, 3f * scale, fillPaint)
    }

    private fun drawFallbackBeast(canvas: Canvas, b: Beast, y: Float, scale: Float) {
        val x = b.x
        val color = b.kind.color
        val boss = b.kind.isBoss
        val width = (if (boss) 66f else 42f) * scale
        val height = (if (boss) 39f else 25f) * scale
        fillPaint.color = color
        val body = Path().apply {
            moveTo(x - width * 0.55f, y + height * 0.18f)
            quadTo(x - width * 0.25f, y - height * 0.75f, x + width * 0.35f, y - height * 0.12f)
            quadTo(x + width * 0.77f, y - height * 0.32f, x + width * 0.50f, y + height * 0.35f)
            quadTo(x, y + height * 0.80f, x - width * 0.55f, y + height * 0.18f)
            close()
        }
        canvas.drawPath(body, fillPaint)
        val tail = Path().apply {
            moveTo(x - width * 0.42f, y + height * 0.12f)
            quadTo(x - width * 0.80f, y - height * 0.02f, x - width * 0.94f, y - height * 0.48f)
            quadTo(x - width * 0.90f, y + height * 0.40f, x - width * 0.42f, y + height * 0.30f)
            close()
        }
        canvas.drawPath(tail, fillPaint)
        linePaint.color = if (boss) 0xFFFFC857.toInt() else 0xFFB7F7E8.toInt()
        linePaint.strokeWidth = 2.3f * scale
        for (i in 0..2) {
            val sx = x - width * 0.24f + i * width * 0.28f
            val spike = Path().apply {
                moveTo(sx - 3f * scale, y - height * 0.42f)
                lineTo(sx, y - height * (if (boss) 0.95f else 0.78f))
                lineTo(sx + 4f * scale, y - height * 0.35f)
            }
            canvas.drawPath(spike, linePaint)
        }
        fillPaint.color = 0xFFFFE7A3.toInt()
        canvas.drawCircle(x + width * 0.38f, y - height * 0.14f, 2.7f * scale, fillPaint)
        if (boss) {
            val horn = Path().apply {
                moveTo(x + width * 0.22f, y - height * 0.42f)
                quadTo(x + width * 0.08f, y - height * 1.18f, x + width * 0.58f, y - height * 1.02f)
                moveTo(x + width * 0.42f, y - height * 0.37f)
                quadTo(x + width * 0.50f, y - height * 1.05f, x + width * 0.82f, y - height * 0.76f)
            }
            canvas.drawPath(horn, linePaint)
        }
    }

    private fun drawCultivator(canvas: Canvas, c: Cultivator, width: Float) {
        val scale = (width / 1080f).coerceIn(0.85f, 1.3f) * (1f + c.realm.ordinal * 0.06f)
        val floatY = c.y + sin(c.animPhase * 0.5f) * 5f * scale
        drawTechniqueAura(canvas, c, floatY, scale)
        if (c.hasWings) drawSpiritWings(canvas, c, floatY, scale)
        if (c.mount != MountType.NONE) drawSpiritMount(canvas, c.mount, c.x, floatY + 7f * scale,
            scale, c.animPhase, c.vx < 0f)
        if (c.flightMode == FlightMode.SWORD_FLIGHT && c.mount == MountType.NONE) {
            drawRideSword(canvas, c.x, floatY + 8f * scale, scale, c.art.color, c.animPhase)
        }
        val heroSprite = when (c.name) {
            "青嵐" -> R.drawable.hero_qinglan
            "玄霄" -> R.drawable.hero_xuanxiao
            "牧塵" -> R.drawable.hero_muchen
            else -> 0
        }
        if (heroSprite != 0) {
            art.drawFit(canvas, heroSprite, c.x, floatY - 44f * scale,
                94f * scale, 132f * scale, alpha = if (c.hitFlash > 0f) 180 else 255,
                flipX = c.vx < 0f)
        } else {
            drawRobeCultivator(canvas, c, floatY, scale)
        }

        // HP Bar
        val barW = 44f * scale
        val hpRatio = (c.hp / c.maxHp).coerceIn(0f, 1f)
        fillPaint.color = 0x88000000.toInt()
        canvas.drawRoundRect(c.x - barW * 0.5f, floatY - 108f * scale, c.x + barW * 0.5f,
            floatY - 103f * scale, 3f * scale, 3f * scale, fillPaint)
        fillPaint.color = c.realm.auraColor
        canvas.drawRoundRect(c.x - barW * 0.5f, floatY - 108f * scale,
            c.x - barW * 0.5f + barW * hpRatio, floatY - 103f * scale, 3f * scale, 3f * scale, fillPaint)
    }

    private fun drawRobeCultivator(canvas: Canvas, c: Cultivator, y: Float, scale: Float) {
        val x = c.x
        val robe = if (c.art == ArtStyle.SWORD_LOTUS) 0xFFECE8D8.toInt() else 0xFF3A395D.toInt()
        val inner = if (c.art == ArtStyle.SWORD_LOTUS) 0xFF65CDB5.toInt() else 0xFF9E82D7.toInt()
        val hair = 0xFF171820.toInt()
        val sway = sin(c.animPhase) * 4f * scale
        fillPaint.color = 0x99000000.toInt()
        canvas.drawOval(x - 17f * scale, y - 1f * scale, x + 18f * scale, y + 8f * scale, fillPaint)
        // Layered robe body and two flowing sleeves.
        fillPaint.color = robe
        val robePath = Path().apply {
            moveTo(x - 8f * scale, y - 62f * scale)
            quadTo(x - 20f * scale, y - 53f * scale, x - 16f * scale, y - 31f * scale)
            lineTo(x - 24f * scale + sway, y + 3f * scale)
            quadTo(x, y + 12f * scale, x + 24f * scale - sway, y + 3f * scale)
            lineTo(x + 15f * scale, y - 31f * scale)
            quadTo(x + 20f * scale, y - 51f * scale, x + 8f * scale, y - 62f * scale)
            close()
        }
        canvas.drawPath(robePath, fillPaint)
        val sleeveL = Path().apply {
            moveTo(x - 11f * scale, y - 55f * scale)
            quadTo(x - 22f * scale, y - 53f * scale, x - 32f * scale, y - 38f * scale)
            quadTo(x - 27f * scale, y - 30f * scale, x - 19f * scale, y - 35f * scale)
            lineTo(x - 6f * scale, y - 45f * scale)
            close()
        }
        val sleeveR = Path().apply {
            moveTo(x + 11f * scale, y - 55f * scale)
            quadTo(x + 22f * scale, y - 53f * scale, x + 31f * scale, y - 39f * scale)
            quadTo(x + 27f * scale, y - 30f * scale, x + 18f * scale, y - 35f * scale)
            lineTo(x + 6f * scale, y - 45f * scale)
            close()
        }
        canvas.drawPath(sleeveL, fillPaint)
        canvas.drawPath(sleeveR, fillPaint)
        fillPaint.color = inner
        val sash = Path().apply {
            moveTo(x - 7f * scale, y - 61f * scale)
            lineTo(x + 2f * scale, y - 51f * scale)
            lineTo(x - 8f * scale, y - 22f * scale)
            lineTo(x - 13f * scale, y - 50f * scale)
            close()
        }
        canvas.drawPath(sash, fillPaint)
        fillPaint.color = 0xFFD8B56E.toInt()
        canvas.drawRect(x - 11f * scale, y - 32f * scale, x + 12f * scale, y - 28f * scale, fillPaint)
        // Head, topknot and long hair silhouette.
        fillPaint.color = 0xFFF0D5BD.toInt()
        canvas.drawOval(x - 8f * scale, y - 82f * scale, x + 8f * scale, y - 62f * scale, fillPaint)
        fillPaint.color = hair
        val hairPath = Path().apply {
            moveTo(x - 9f * scale, y - 75f * scale)
            quadTo(x - 10f * scale, y - 89f * scale, x + 2f * scale, y - 86f * scale)
            quadTo(x + 13f * scale, y - 82f * scale, x + 8f * scale, y - 71f * scale)
            quadTo(x + 3f * scale, y - 77f * scale, x - 9f * scale, y - 75f * scale)
            close()
            moveTo(x - 7f * scale, y - 68f * scale)
            quadTo(x - 17f * scale, y - 43f * scale, x - 8f * scale, y - 34f * scale)
            quadTo(x - 10f * scale, y - 56f * scale, x - 7f * scale, y - 68f * scale)
        }
        canvas.drawPath(hairPath, fillPaint)
        fillPaint.color = 0xFFE5BF73.toInt()
        canvas.drawCircle(x + 2f * scale, y - 86f * scale, 2.5f * scale, fillPaint)
        linePaint.color = 0xFFEBDDBB.toInt()
        linePaint.strokeWidth = 1.4f * scale
        canvas.drawLine(x - 5f * scale, y + 1f * scale, x + 5f * scale, y + 2f * scale, linePaint)
        // Sword glint and a small, readable face profile.
        linePaint.color = c.art.color
        linePaint.strokeWidth = 2f * scale
        canvas.drawLine(x + 15f * scale, y - 43f * scale, x + 29f * scale, y - 62f * scale, linePaint)
        fillPaint.color = 0xFF392E2A.toInt()
        canvas.drawCircle(x + 5f * scale, y - 73f * scale, 1.1f * scale, fillPaint)
    }

    private fun drawTechniqueAura(canvas: Canvas, c: Cultivator, y: Float, scale: Float) {
        val x = c.x
        val cy = y - 43f * scale
        val pulse = 0.7f + 0.3f * sin(c.animPhase * 1.7f)
        linePaint.color = ((0x45 + (pulse * 35f).toInt()) shl 24) or (c.art.color and 0x00FFFFFF)
        linePaint.strokeWidth = 2f * scale
        canvas.drawOval(x - 33f * scale, cy - 41f * scale, x + 33f * scale, cy + 35f * scale, linePaint)
        for (i in 0..2) {
            val angle = c.animPhase + i * (2f * PI.toFloat() / 3f)
            val px = x + cos(angle) * 34f * scale
            val py = cy + sin(angle) * 38f * scale
            fillPaint.color = (0xCC shl 24) or (c.art.color and 0x00FFFFFF)
            canvas.drawCircle(px, py, (2.2f + pulse) * scale, fillPaint)
        }
        if (c.art == ArtStyle.SWORD_LOTUS) {
            for (i in 0..2) {
                val angle = c.animPhase * 0.45f + i * 2.094f
                val px = x + cos(angle) * 20f * scale
                val py = cy + sin(angle) * 21f * scale
                linePaint.color = 0xAA72EFDD.toInt()
                canvas.drawOval(px - 4f * scale, py - 7f * scale, px + 4f * scale, py + 7f * scale, linePaint)
            }
        }
    }

    private fun drawSpiritWings(canvas: Canvas, c: Cultivator, y: Float, scale: Float) {
        val flap = sin(c.wingPhase) * 2.8f
        val wingHeight = 104f * scale * (0.94f + 0.06f * sin(c.wingPhase))
        art.drawFit(canvas, R.drawable.spirit_wings, c.x, y - 63f * scale,
            194f * scale, wingHeight, alpha = 238, rotationDegrees = flap)
    }

    private fun drawSpiritMount(canvas: Canvas, mount: MountType, x: Float, y: Float, scale: Float,
        phase: Float, flipX: Boolean) {
        val bob = sin(phase * 0.65f) * 2.5f * scale
        val sprite = when (mount) {
            MountType.CLOUD_CRANE -> R.drawable.mount_cloud_crane
            MountType.FLAME_STEED -> R.drawable.mount_flame_steed
            MountType.JADE_QILIN -> R.drawable.mount_jade_qilin
            MountType.NONE -> return
        }
        fillPaint.color = 0x55394044
        canvas.drawOval(x - 46f * scale, y + 9f * scale, x + 46f * scale, y + 17f * scale, fillPaint)
        art.drawFit(canvas, sprite, x, y - 10f * scale + bob, 152f * scale, 91f * scale,
            flipX = flipX)
    }

    private fun drawRideSword(canvas: Canvas, x: Float, y: Float, scale: Float, color: Int, phase: Float) {
        val lift = sin(phase) * 2f * scale
        art.drawFit(canvas, R.drawable.spirit_sword, x, y + 5f * scale + lift,
            88f * scale, 58f * scale, alpha = 224)
    }

    private fun drawTalisman(canvas: Canvas, t: TalismanProjectile) {
        canvas.save()
        canvas.rotate(Math.toDegrees(t.spin.toDouble()).toFloat(), t.x, t.y)
        val paper = Path().apply {
            moveTo(t.x - 8f, t.y - 13f)
            lineTo(t.x + 7f, t.y - 11f)
            lineTo(t.x + 6f, t.y + 12f)
            lineTo(t.x - 7f, t.y + 13f)
            close()
        }
        fillPaint.color = 0xFFECCB83.toInt()
        canvas.drawPath(paper, fillPaint)
        linePaint.color = 0xFF9B2635.toInt()
        linePaint.strokeWidth = 1.6f
        canvas.drawPath(paper, linePaint)
        linePaint.strokeWidth = 1.4f
        val seal = Path().apply {
            moveTo(t.x, t.y - 8f)
            lineTo(t.x - 3f, t.y - 3f)
            lineTo(t.x + 3f, t.y + 1f)
            lineTo(t.x - 2f, t.y + 7f)
            moveTo(t.x - 4f, t.y + 2f)
            lineTo(t.x + 4f, t.y + 2f)
        }
        canvas.drawPath(seal, linePaint)
        canvas.restore()
    }

    private fun drawSword(canvas: Canvas, s: FlyingSword) {
        val angle = Math.toDegrees(kotlin.math.atan2(s.vy, s.vx).toDouble()).toFloat()
        val fade = (s.life / 1.6f).coerceIn(0.15f, 1f)
        art.drawFit(canvas, R.drawable.spirit_sword, s.x, s.y, 66f, 56f,
            alpha = (fade * 255f).toInt(), rotationDegrees = angle + 45f)
    }

    private fun drawArc(canvas: Canvas, a: SlashArc) {
        val alpha = ((a.life / 0.36f).coerceIn(0f, 1f) * 255f).toInt()
        val dx = a.x2 - a.x1
        val dy = a.y2 - a.y1
        val bend = minOf(24f, hypot(dx, dy) * 0.12f)
        val slash = Path().apply {
            moveTo(a.x1, a.y1)
            quadTo((a.x1 + a.x2) * 0.5f + bend, (a.y1 + a.y2) * 0.5f - bend, a.x2, a.y2)
        }
        linePaint.color = (alpha shl 24) or (a.color and 0x00FFFFFF)
        linePaint.strokeWidth = 7f * (a.life / 0.36f).coerceIn(0.25f, 1f)
        canvas.drawPath(slash, linePaint)
        linePaint.color = (alpha shl 24) or 0x00FFFFFF
        linePaint.strokeWidth = 1.6f
        canvas.drawPath(slash, linePaint)
    }

    private fun drawSpark(canvas: Canvas, p: FxSpark) {
        val alpha = ((p.life / p.maxLife).coerceIn(0f, 1f) * 255f).toInt()
        fillPaint.color = (alpha shl 24) or (p.color and 0x00FFFFFF)
        canvas.drawCircle(p.x, p.y, p.size, fillPaint)
    }

    private fun drawJiuxiaoObjects(canvas: Canvas, width: Float, height: Float) {
        // 斷碑與水漥是第一章的低干擾互動提示；不遮住主要角色。
        linePaint.strokeWidth = 2f
        linePaint.color = 0xAAE4C985.toInt()
        canvas.drawLine(width * .82f, height * .62f, width * .82f, height * .70f, linePaint)
        canvas.drawLine(width * .78f, height * .64f, width * .86f, height * .64f, linePaint)
        linePaint.color = 0xAA48CAE4.toInt()
        canvas.drawOval(width * .08f, height * .62f, width * .27f, height * .68f, linePaint)
        linePaint.color = 0xAAFF536D.toInt()
        beasts.filter { it.kind.isBoss && bossDangerTimer > 0f }.forEach { b ->
            canvas.drawCircle(b.x, b.y, width * .18f, linePaint)
            linePaint.color = 0xCCFF536D.toInt()
            canvas.drawCircle(b.x, b.y, width * .08f, linePaint)
            linePaint.color = 0xAAFF536D.toInt()
        }
        beasts.filter { it.kind.isBoss && bossWeaknessTimer > 0f }.forEach { b ->
            linePaint.color = 0xEE72EFDD.toInt()
            canvas.drawCircle(b.x, b.y - 36f, 18f, linePaint)
        }
    }

    private fun drawImmortalHud(canvas: Canvas, width: Float, topY: Float) {
        val lead = cultivators.maxByOrNull { it.realm.ordinal * 10000f + it.cultivation } ?: return
        val pets = beasts.count { it.isPet }
        val scale = (width / 1080f).coerceIn(0.62f, 1.05f)
        hudPaint.textSize = 22f * scale
        subHudPaint.textSize = 17f * scale
        val modeLabel = when (worldMode) {
            SettingsActivity.MODE_DUNGEON -> "秘境副本"
            SettingsActivity.MODE_INFINITE_TOWER -> "無盡通天塔"
            else -> "山海巡遊"
        }
        val firstLine = "斷脈古道  ·  ${jiuxiaoBuild.label}  ·  ${lead.realm.title}"
        val detail = when (worldMode) {
            SettingsActivity.MODE_DUNGEON -> "${currentDungeon.label}  ·  靈石 $spiritStones  ·  靈寵 $pets"
            SettingsActivity.MODE_INFINITE_TOWER -> "第 $towerFloor 層  ·  擊破 $towerKills / 4  ·  靈石 $spiritStones"
            else -> "${modeLabel}  ·  靈石 $spiritStones  ·  真氣 ${lead.qi.toInt()}/${lead.maxQi.toInt()}  ·  靈寵 $pets"
        }
        val activity = when {
            auctionBannerTimer > 0f -> auctionBanner
            lastActionTimer > 0f -> lastAction
            worldMode == SettingsActivity.MODE_DUNGEON -> when (currentDungeon) {
                DungeonType.SWORD_TOMB -> "上古劍塚：修為獲取提升"
                DungeonType.ALCHEMY_RUIN -> "丹鼎秘境：修為獲取提升"
                DungeonType.NETHER_MARKET -> "幽冥鬼市：靈石掉落提升"
                DungeonType.OPEN_WORLD -> "秘境探索中"
            }
            worldMode == SettingsActivity.MODE_INFINITE_TOWER -> "擊敗四隻妖獸即可登上一層"
            else -> when {
                bossDangerTimer > 0f -> "朱砂危險預警：點擊紅圈可出手，避開首領範圍"
                bossWeaknessTimer > 0f -> "青玉弱點暴露：點擊首領造成破綻傷害"
                branchChoice > 0 -> "斷碑分歧已記錄：右側斷碑可再次查看"
                else -> contentSystem.statusText()
            }
        }
        val left = width * 0.035f
        val right = width * 0.965f
        val panelTop = topY - 48f * scale
        val panelBottom = topY + 12f * scale
        fillPaint.color = 0xC909151B.toInt()
        canvas.drawRoundRect(RectF(left, panelTop, right, panelBottom), 12f * scale, 12f * scale, fillPaint)
        linePaint.color = 0x594CD5B0
        linePaint.strokeWidth = 1f * scale
        canvas.drawRoundRect(RectF(left, panelTop, right, panelBottom), 12f * scale, 12f * scale, linePaint)
        hudPaint.color = 0xFFF2E8CA.toInt()
        canvas.drawText(firstLine, left + 11f * scale, topY - 25f * scale, hudPaint)
        subHudPaint.color = 0xFFD3E9E1.toInt()
        val maxTextWidth = width * 0.91f
        var secondLine = detail
        while (subHudPaint.measureText(secondLine) > maxTextWidth && secondLine.length > 5) {
            secondLine = secondLine.dropLast(2) + "…"
        }
        canvas.drawText(secondLine, left + 11f * scale, topY - 7f * scale, subHudPaint)
        if (activity.isNotBlank()) {
            subHudPaint.color = currentDungeon.accentColor
            var shortActivity = activity
            while (subHudPaint.measureText(shortActivity) > maxTextWidth && shortActivity.length > 5) {
                shortActivity = shortActivity.dropLast(2) + "…"
            }
            canvas.drawText(shortActivity, left + 11f * scale, panelBottom + 16f * scale, subHudPaint)
        }
    }

    private fun spawnBurst(x: Float, y: Float, color: Int, count: Int) {
        repeat(count) {
            val ang = Random.nextFloat() * (PI.toFloat() * 2f)
            val spd = Random.nextFloat() * 150f + 35f
            val life = Random.nextFloat() * 0.35f + 0.18f
            sparks += FxSpark(x, y, cos(ang) * spd, sin(ang) * spd - 45f, color, Random.nextFloat() * 4.5f + 2f, life, life)
        }
    }

    private fun pointToSegmentDist(px: Float, py: Float, x1: Float, y1: Float, x2: Float, y2: Float): Float {
        val dx = x2 - x1
        val dy = y2 - y1
        val lenSq = dx * dx + dy * dy
        if (lenSq == 0f) return hypot(px - x1, py - y1)
        val t = (((px - x1) * dx + (py - y1) * dy) / lenSq).coerceIn(0f, 1f)
        return hypot(px - (x1 + t * dx), py - (y1 + t * dy))
    }
}
