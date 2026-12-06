# 浮生・視差修仙桌布：設計與工程交接

## 1. 產品原則

這是「會呼吸的桌布微世界」，不是要求玩家長時間盯著手機的完整大型遊戲。以手機桌布的實際限制為基礎：輸入以點擊／滑動為主、重要畫面需避開底部 Dock、服務不可見時應停下動畫，且角色、場景和特效須在 Canvas 上可快速重繪。因此採用循環：

> 選擇世界 → 觀看修士巡行 → 點採或出手 → 獲得修為／靈石 → 煉丹／陣法／黑市 → 保存長期進度。

核心決策：

1. 設定頁提供三種明確世界，不讓一個全域計時器把開放世界自動切走。
2. 玩法由桌布觸控就能理解，避免新增大型背包、任務或社交層級。
3. 長期進度寫入 SharedPreferences；位置、敵人與短計時器在服務重建時再生成。
4. Canvas 及 Android 位圖資源即可執行，不引入遊戲引擎或網路依賴。
5. 視覺採深靛、青玉、月白與古金；HUD 使用暗色背板，活動區主要落在畫面高度 17%–74%。

## 2. UI 與世界切換

`SettingsActivity.kt` 重新設計為深色青玉控制頁：模式場景預覽、三個世界選項、主修進度摘要、世界顯示開關、視差滑桿、粒子特效、自訂圖層、JSON 備份與系統桌布預覽。模式按鈕寫入 `world_mode` 並遞增 `assets_version`，讓可見的 `ParallaxWallpaperService` 重新讀取背景與引擎模式。

| SharedPreferences 值 | 場景／規則 |
|---|---|
| `open_world` | 既有山海夜景；自由巡遊、採集與 Boss；不輪替進副本。 |
| `dungeon` | `background_dungeon.webp`；只在上古劍塚、丹鼎遺址、幽冥鬼市輪替。 |
| `infinite_tower` | `background_tower.webp`；敵人依塔層增強，每四次擊破升一層，塔層只在此模式累加。 |

自訂背景路徑若存在，會覆蓋三種模式的內建背景；模式玩法及 HUD 仍會切換。個別 Launcher 可能需重新套用桌布才能刷新背景。

## 3. 世界玩法與持久化

- **資源**：靈寶可採集，取得修為與 15 靈石；靈脈採一次可得 22 靈石及修為，採完淡出後會刷新。
- **攻擊**：點擊空白處造成範圍傷害；至少 25 靈石且陣法數量未滿時額外發動劍陣；滑動畫出免費劍氣。
- **修煉**：修士自動巡行，透過戰鬥、採集及週期性煉丹獲得修為；升境會恢復生命並可能取得靈翼。
- **副本**：在三個副本循環；劍塚提高修為收益、丹鼎遺址提供較高修為加成、鬼市提高妖獸靈石掉落。
- **塔**：敵方生命與傷害隨塔層成長；每四次擊敗升層。開放世界／副本不累加塔層擊殺數。
- **黑市**：週期性以 50 靈石交易坐騎、靈翼或修為獎勵；餘額不足不扣款。
- **靈寵**：一般妖獸有機率成為跟隨寵物；Boss 提供較高報酬。

每約五秒及桌布隱藏／Surface 銷毀時保存境界、修為、坐騎、靈翼、靈石、塔層及塔層擊殺數。SharedPreferences 檔名 `parallax_prefs`、`MODE_PRIVATE` 不變。

備份仍用 `backup_version: 1`。匯出欄位新增 `world_mode`；舊備份沒有此欄位時預設 `open_world`。JSON 備份含桌布設定與長期進度，不含自訂圖二進位、即時角色座標、個別妖獸／靈寵或短計時器。

## 4. 美術資產與繪製

舊有 9:16 山海底圖、透明月華光暈及透明松枝框景持續沿用。本輪新增兩張模式背景及 13 張透明精靈圖：

- `live-wallpaper-parallax/app/src/main/res/drawable-nodpi/background_dungeon.webp`
- `live-wallpaper-parallax/app/src/main/res/drawable-nodpi/background_tower.webp`
- `live-wallpaper-parallax/app/src/main/res/drawable-nodpi/hero_muchen.webp`
- `live-wallpaper-parallax/app/src/main/res/drawable-nodpi/hero_qinglan.webp`
- `live-wallpaper-parallax/app/src/main/res/drawable-nodpi/hero_xuanxiao.webp`
- `live-wallpaper-parallax/app/src/main/res/drawable-nodpi/beast_ink_drake.webp`
- `live-wallpaper-parallax/app/src/main/res/drawable-nodpi/beast_flame_qilin.webp`
- `live-wallpaper-parallax/app/src/main/res/drawable-nodpi/beast_shadow_wolf.webp`
- `live-wallpaper-parallax/app/src/main/res/drawable-nodpi/boss_demon_dragon.webp`
- `live-wallpaper-parallax/app/src/main/res/drawable-nodpi/boss_taotie.webp`
- `live-wallpaper-parallax/app/src/main/res/drawable-nodpi/mount_cloud_crane.webp`
- `live-wallpaper-parallax/app/src/main/res/drawable-nodpi/mount_flame_steed.webp`
- `live-wallpaper-parallax/app/src/main/res/drawable-nodpi/mount_jade_qilin.webp`
- `live-wallpaper-parallax/app/src/main/res/drawable-nodpi/spirit_wings.webp`
- `live-wallpaper-parallax/app/src/main/res/drawable-nodpi/spirit_sword.webp`

高解析原始 PNG 檔保存於 repo 根目錄 `artwork-source/`；Android 資源依 Alpha 外框裁切、保留長寬比縮小為 WebP，角落 alpha 為 0。`GameArt.kt` 對位圖首次使用時才解碼並快取；`drawFit()` 根據精靈比例置中繪製，避免素材失真。

符籙、陣法與三系功法光效保留為 Canvas 動態繪製，配合呼吸、旋轉、羽翼擺動、劍氣和粒子動畫；它們不是獨立點陣圖。角色、已列出的妖獸／Boss、坐騎、羽翼及飛劍圖已接入實際戰鬥渲染，不只是隨 ZIP 附送的美術。

## 5. 程式模組與資料流

- `SettingsActivity.kt`：UI、世界模式設定、JSON 匯入／匯出及自選圖片複製。
- `ParallaxWallpaperService.kt`：讀 `parallax_prefs`，依模式載入背景，處理視差、粒子、觸控與服務生命週期。
- `StickmanWarEngine.kt`：模擬、保存狀態及 Canvas 世界繪製。
- `GameArt.kt`：透明 WebP 延遲解碼及快取。
- 專案：`live-wallpaper-parallax/`；GitHub Actions：repo root `.github/workflows/main.yml`。

## 6. 建置、Actions 與交付

建置需求：Temurin／JDK 17、Android SDK Platform 35。交付版本為 2.1.0（versionCode 3）。命令：

```bash
cd live-wallpaper-parallax
./gradlew clean assembleDebug --console=plain
```

Debug APK：`live-wallpaper-parallax/app/build/outputs/apk/debug/app-debug.apk`。Workflow 在 `main` push 或 `workflow_dispatch` 觸發，會執行 `assembleDebug` 並上傳 `app-debug-apk` Artifact。專案工作目錄由使用者 ZIP 衍生，沒有 `Rainyking/ParallaxLiveWallpaper` 的遠端推送權限；要讓 GitHub Actions 使用新版本，需將交接內容提交並推送至該 repo 的 `main`。

## 7. 驗收清單與界線

本次應確認：

- JDK 17 下 `./gradlew clean assembleDebug --console=plain` 成功。
- APK 內含兩種新背景與 13 張 sprite WebP，精靈比例與透明通道保留。
- 設定頁三個模式皆能儲存；`world_mode` 在匯出／還原後保留，舊 v1 JSON 缺鍵時可用預設值。
- 塔層只在通天塔模式提升；Dungeon 不切回 Open World；自訂背景覆蓋內建背景但不改變模式邏輯。

本回合未做 Android 實機觸控、不同 Launcher、長時間耗電／熱量、鎖屏與各感測器差異驗收。APK 為側載用 Debug 版本，不是 Play Store 發布簽署版。
