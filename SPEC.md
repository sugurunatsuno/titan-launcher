# SPEC.md — Minimal Custom Home Launcher (for Titan 2 Elite)

## 1. 概要・設計思想
Unihertz Titan 2 Elite（コンパクト画面＋物理QWERTYキーボード）での日常利用に最適化した、自分専用のAndroidホームランチャー。

- **最小トップ表示:** 壁紙（Wallpaper Engine等のライブ壁紙を含む）を主役にし、画面中央の余白を確保する。
- **リスト選択ファースト:** アプリアイコンのグリッド配置は行わず、テキスト中心の縦リストとインクリメンタル検索で起動する。
- **ノーアニメーション:** 画面切替やアプリ起動時のトランジションアニメーションを極力排除し、即座に応答する。
- **物理キーボード最適化:** タイプ・トゥ・サーチ、上下選択、Enter起動、Esc復帰を標準サポートする。
- **端末上での調整:** 端末上の設定画面から内蔵ウィジェット類（時計・日付・バッテリー・固定アプリ）の配置や見た目を調整できる。

## 2. 初期実装スコープ（Phase 1〜2）

### Phase 1: MVP
- ホームアプリ登録（`CATEGORY_HOME`, `CATEGORY_DEFAULT`）
- 壁紙透過（`windowShowWallpaper="true"`, `Color.Transparent`）および `WallpaperManager.setWallpaperOffsets(token, 0.5f, 0.5f)` による中央固定
- 最小トップ画面（時計・日付・バッテリー、固定アプリ、Appsトリガー）
- アプリ縦一覧画面（`LauncherApps` 取得、半透明暗幕、インクリメンタル検索、アニメーションなし即時切替）
- 物理キーボード操作（タイプ・トゥ・サーチ、`↑`/`↓`選択、`Enter`起動、`Esc`/`◁`でトップ復帰）
- アプリ起動時のアニメーション抑制（`ActivityOptions.makeCustomAnimation(context, 0, 0)`）

### Phase 2: 設定画面＆内蔵ウィジェット調整
- Jetpack DataStore (Preferences) による設定・ピン留め・非表示リストの永続化
- トップ画面の空き領域長押し、またはアプリ一覧メニューから設定画面を開く
- 調整項目:
  - **内蔵ウィジェット:** 時計・日付・バッテリーの表示ON/OFF、配置（上左／上中央／下）、フォントサイズ、上下余白
  - **固定アプリ:** 選択・並び替え・文字サイズ・行間（一覧からの長押しピン留め／解除にも対応）
  - **アプリ一覧:** 非表示アプリ管理、一覧アイコン表示ON/OFF、暗幕不透明度（0〜100%）
  - **見た目:** テキスト色（白／黒）、ドロップシャドウ強度
  - **操作:** タイプ・トゥ・サーチON/OFF、一致1件時の自動起動ON/OFF、Appsボタン表示ON/OFF

## 3. 将来拡張（Phase 3・初期スコープ外）
- `AppWidgetHost` / `AppWidgetManager` によるAndroid標準の外部ウィジェット配置・リサイズ

## 4. 技術スタック
- Kotlin / Jetpack Compose (Material 3 最小構成)
- minSdk 31 (Android 12) / targetSdk 35
- Jetpack DataStore (Preferences)
- `LauncherApps` API + `LauncherApps.Callback`
