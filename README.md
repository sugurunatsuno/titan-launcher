# Titan Launcher

Unihertz Titan 2 Elite（物理QWERTYキーボード付きコンパクト端末）専用の、最小構成のAndroidホームランチャー。
壁紙を主役にし、テキストリストとインクリメンタル検索でアプリを起動します。
設計の詳細は [SPEC.md](SPEC.md) を参照してください。

## 特徴

### トップ画面
- 壁紙が透けて見える（ライブ壁紙含む）。壁紙オフセットは中央（0.5, 0.5）に固定
- 内蔵ウィジェット：時計・日付・バッテリー（表示ON/OFF、配置、文字サイズ、余白を調整可能）
- 固定アプリ：テキストリストで表示。タップで起動
- 空き領域の**長押しで設定画面**を開く
- 物理キーボード：文字を打つとその文字で検索しながら一覧が開く／`↓`・`Enter`で一覧を開く

### アプリ一覧
- `LauncherApps` で取得した全アプリの縦リスト（半透明の暗幕の上に表示）
- **タイプ・トゥ・サーチ**、 `↑`/`↓` 選択（循環）、`PgUp`/`PgDn`/`Home`/`End`、`Enter` 起動、`Esc` でトップへ復帰
- 行の**長押しでピン留め／解除**（★印で表示）
- 検索は前方一致を優先してランク付け。スペース等は無視（`googlemaps` で `Google Maps` に一致）
- 設定で「一致が1件だけなら自動起動」をONにすると、絞り込みと同時に起動

### 設定画面
DataStore（Preferences）に即時保存されます。

- 内蔵ウィジェット：表示ON/OFF、配置（上左／上中央／下）、時計サイズ、上下余白
- 固定アプリ：選択（アプリ一覧の長押し）、並び替え（↑↓）、文字サイズ、行間
- アプリ一覧：アイコン表示ON/OFF、暗幕不透明度（0〜100%）、非表示アプリの管理
- 見た目：テキスト色（白／黒）、ドロップシャドウ強度
- 操作：タイプ・トゥ・サーチON/OFF、一致1件時の自動起動ON/OFF、Appsボタン表示ON/OFF

### そのほか
- 画面遷移・アプリ起動はすべてアニメーションなし（`makeCustomAnimation(ctx, 0, 0)`）
- `minSdk 31` / `targetSdk 35` / Kotlin + Jetpack Compose (Material 3)

## ビルド

Android Studio で開くか、コマンドラインでビルドします。

```bash
./gradlew testDebugUnitTest   # ユニットテスト
./gradlew assembleDebug       # デバッグAPK: app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease     # リリースAPK（署名は未設定）
```

必要なもの:

- JDK 17+
- Android SDK Platform 35 と Build-Tools 35.0.0（`local.properties` の `sdk.dir` か `ANDROID_HOME` で指定）

## インストールとホームアプリ化

1. APK をインストールする（個人用サイドロード前提。Playストア向けではありません）
2. アプリを開き、空き領域を長押しして設定 →「ホームアプリの設定を開く」
3. Titan Launcher を既定のホームアプリとして選択する

このアプリは `QUERY_ALL_PACKAGES` パーミッションを持ちます（ラベル・コンポーネント解決を確実にするため。`LauncherApps` 自体は不要）。配布形態上問題ない個人用ランチャーのみの権限です。

## 物理キーボード操作まとめ

| キー | トップ画面 | アプリ一覧 |
| --- | --- | --- |
| 文字キー | 英数字で検索して一覧を開く | インクリメンタル検索 |
| `↑` / `↓` | 一覧を開く | 選択移動（循環） |
| `PgUp`/`PgDn`/`Home`/`End` | — | 一括移動 |
| `Enter` | 一覧を開く | 選択中のアプリを起動 |
| `Esc` / `◁`（戻る） | 消費（何もしない） | トップへ戻る |
| `Backspace` | — | 検索文字を削除 |

## プロジェクト構成

```
app/src/main/java/jp/sugurunatsuno/titanlauncher/
├── MainActivity.kt          # HOME アクティビティ、壁紙オフセット固定
├── data/
│   ├── AppEntry.kt          # アプリ1件（ラベル/コンポーネント/ユーザー）
│   ├── AppRepository.kt     # LauncherApps 取得＋Callback
│   ├── AppLauncher.kt       # アニメーションなし起動
│   ├── AppSearch.kt         # 検索・ランク付け・ピン解決（純粋ロジック）
│   ├── LauncherSettings.kt  # 設定データクラスと列挙型
│   └── SettingsRepository.kt# DataStore 永続化
└── ui/
    ├── LauncherApp.kt       # 画面切替ルート
    ├── TopScreen.kt         # トップ画面（時計/日付/バッテリー/固定）
    ├── AppListScreen.kt     # アプリ一覧＋検索
    ├── SettingsScreen.kt    # 設定画面
    ├── Appearance.kt        # 文字色・影・パネル色
    ├── KeyboardNavigation.kt# キー操作の純粋ロジック（循環/クランプ/自動起動）
    └── LauncherViewModel.kt # 設定/アプリ/画面状態
```

## 将来拡張（Phase 3）

- `AppWidgetHost` / `AppWidgetManager` による標準ウィジェットの配置・リサイズ（SPEC参照）
