# 浮生・視差修仙桌布

以 Android 原生 Kotlin 製作的仙俠動態桌布：陀螺儀 2.5D 視差、分層山海背景、低打擾的自動修煉世界，以及可持久保存的境界、靈石、裝備與通天塔進度。桌布優先服務「隨手觀看」，點觸與滑動是可選操作，不需要持續停留遊玩。

## 專案結構

- `app/src/main/java/.../SettingsActivity.kt`：深色青玉主題控制頁、世界模式選擇、視差、粒子、自訂圖層、備份與套用入口。
- `app/src/main/java/.../ParallaxWallpaperService.kt`：桌布生命週期、感測器、視差與模式專屬背景選取。
- `app/src/main/java/.../StickmanWarEngine.kt`：修士、境界、妖獸／Boss／靈寵、資源、技能、煉丹、黑市、副本及通天塔世界規則與 Canvas 繪製。
- `app/src/main/java/.../GameArt.kt`：延遲解碼並快取精靈圖，避免每幀重複載入。
- `app/src/main/res/drawable-nodpi/`：Android 執行期的 WebP 背景與透明精靈圖。
- repo 根目錄 `.github/workflows/main.yml`：Temurin JDK 17 的原始碼建置工作流，不在 CI 動態覆寫 Kotlin 檔案。

## 第一性原則與設計決策

手機桌布上的主要輸入是短促點擊或滑動，持續動畫又必須控制記憶體與耗電。因此玩法不做成大量選單，而是用一條可閱讀的循環串起角色與資源：**觀看修士巡行 → 採集靈寶／靈脈或出手 → 取得修為與靈石 → 支付技能／養成成本 → 境界與塔層保存**。人物與妖獸置於螢幕高度約 17%–74%，盡量避開狀態列及常見底部 Dock；畫面不顯示時停止模擬與感測器。

## 世界模式

在設定頁「選擇世界」卡片中選擇，選項會寫入 `parallax_prefs.world_mode`，桌布服務讀取後切換相應場景與規則：

1. **山海開放世界**：保留自由巡遊、採集靈脈／天材地寶、自動戰鬥與 Boss。此模式不會被計時器切到副本或通天塔。
2. **秘境副本**：使用劍塚場景，並在上古劍塚、丹鼎遺址、幽冥鬼市之間輪替；劍塚強化修為、丹鼎秘境提高修為收益、鬼市提高靈石掉落。
3. **無盡通天塔**：使用通天塔場景；妖獸生命與傷害隨已存塔層提升，每擊敗四隻妖獸升一層並保存進度。離開塔模式時不會繼續累加塔層擊殺數。

切換後通常返回桌面即更新；少數 Launcher 若未刷新，重新套用一次動態桌布即可。若指定自訂背景，自訂背景會覆蓋三種模式的內建背景，但各模式玩法及 HUD 標示仍會切換。

## 桌布互動

- **點發光靈寶**：採集，取得修為、15 靈石並回復少量生命；自動巡行中的修士也可能採得。
- **點靈脈範圍**：每條靈脈可採一次，獲得 22 靈石與修為；耗盡後淡出，待世界刷新新靈脈。
- **點其他位置**：造成範圍傷害；若至少有 25 靈石且同時存在的陣法未滿，支付 25 靈石額外發動天罡劍陣。靈石不足時仍能普通攻擊。
- **滑動**：沿路徑施展劍氣，不消耗靈石。
- **煉丹**：世界每約 7.5 秒嘗試一次；至少 30 靈石才會扣款並替一位修士恢復生命、增加修為。
- **黑市**：每約 15 秒嘗試交易；需有 50 靈石，可換坐騎、靈翼或修為獎勵；餘額不足不扣款。
- **妖獸與靈寵**：修士自動戰鬥；一般妖獸有機率招募為靈寵，Boss 提供較高報酬。

## 美術資產

內建山海背景、月華光暈及松枝前景是原專案已有圖層。本輪加入兩張直式模式背景，以及 13 張透明角色、妖獸、坐騎與裝備精靈圖：

- 背景：`background_dungeon.webp`、`background_tower.webp`。
- 修士：`hero_muchen.webp`（牧塵）、`hero_qinglan.webp`（青嵐）、`hero_xuanxiao.webp`（玄霄）。
- 妖獸／Boss：`beast_flame_qilin.webp`、`beast_shadow_wolf.webp`、`beast_ink_drake.webp`、`boss_demon_dragon.webp`、`boss_taotie.webp`。
- 坐騎與裝備：`mount_cloud_crane.webp`、`mount_flame_steed.webp`、`mount_jade_qilin.webp`、`spirit_wings.webp`、`spirit_sword.webp`。

新產生的高解析 PNG 原圖保存在 repo 根目錄 `artwork-source/`；App 使用裁去透明空白、保留比例的 WebP。`GameArt` 首次使用才解碼與快取，並以 `drawFit` 避免精靈被拉伸。符籙、陣法、三系功法光效、劍氣和粒子仍由 Canvas 動態繪製，不是獨立點陣圖；羽翼另有輕微擺動動畫。

## 儲存與備份

設定與長期進度存於 `SharedPreferences` 檔 `parallax_prefs`（`MODE_PRIVATE`）。既有 JSON `backup_version: 1` 保持相容；新版新增 `world_mode`，舊備份會預設回到山海開放世界。可匯出及還原景深、粒子、世界開關、世界模式、塔層、靈石、主角修為／境界／坐騎／靈翼。即時座標、妖獸、靈寵和倒數計時不逐隻保存；自訂圖片本身不包含在 JSON 中。

## 建置與 GitHub Actions

需求：JDK 17、Android SDK Platform 35。此交付為 app 版本 2.1.0（versionCode 3）。使用 Android Studio 開啟 `live-wallpaper-parallax/`，或執行：

```bash
cd live-wallpaper-parallax
./gradlew clean assembleDebug --console=plain
```

APK：`app/build/outputs/apk/debug/app-debug.apk`。Repo 根目錄 `.github/workflows/main.yml` 會在 push 至 `main` 或手動 `workflow_dispatch` 時，使用 Temurin JDK 17 執行 `assembleDebug` 並上傳 `app-debug-apk` Artifact。要讓 GitHub Actions 使用交接檔，需將變更提交到 `Rainyking/ParallaxLiveWallpaper` 的 `main`；本工作目錄沒有該 repo 的 push 認證，因此不會替使用者推送。

## 安裝及首次套用

1. 把 Debug APK 傳至 Android 手機並安裝；側載時按系統提示授予該來源安裝權限。本交付與本工作目錄先前產出的 Debug APK 使用相同簽署憑證，可直接覆蓋更新並保留設定。若手機裝的是另一台電腦或 GitHub Actions runner 以不同 debug key 建置的 APK，簽章可能不符；先在設定頁匯出 JSON，再依 Android 提示卸載舊版後安裝新 APK，匯入備份即可還原設定／長期進度。
2. 開啟「浮生・視差修仙桌布」，先在「選擇世界」挑模式，再依喜好調視差與粒子。
3. 點「開啟系統桌布預覽」，確認預覽後套用至主畫面，或主畫面與鎖定畫面。
4. 回桌面傾斜手機查看視差；點靈寶／靈脈採集、點空白區域攻擊、滑動施展劍氣。

## 驗收範圍與界線

本交接以原始碼檢查、Android Gradle Debug 建置、APK 資源與備份欄位檢查為準。未在此回合實機驗證不同 Android Launcher、觸控回報、長時間耗電、感測器差異或鎖定畫面；Debug APK 供測試／側載，不是 Play 商店簽署版本。
