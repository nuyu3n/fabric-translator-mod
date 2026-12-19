English readme is >>> https://modrinth.com/mod/translation-mod

***

# Translator Mod
Minecraftのチャットをワンクリックで指定の言語に翻訳するMODです。GASのAPI経由で翻訳します。Fabric環境、Minecraft 26.4 / 26.4.1で動作します。

## 1. 前提MOD
このMODを完全に動作させるには、以下の導入が必要です。
* Fabric Loader
* Fabric API
* Mod Menu

## 2. GoogleAppScriptのプロジェクト作成方法と翻訳APIの取得方法
この手順を踏まないと、翻訳することができません。
1. あなたのGoogleアカウントで https://script.google.com/ にアクセスします。
2. 新しいプロジェクトを作成してください。プロジェクト名は、「Minecraft翻訳用API」など適当につけてもらって大丈夫です。
3. 最初に表示されているコードをすべて選択し、削除してから以下のコードを貼り付けてください。
```
function doGet(e) {
  var {text, target = 'ja', source = ''} = e.parameter;
  var translatedText = LanguageApp.translate(text, source, target);
  return ContentService.createTextOutput(translatedText).setMimeType(ContentService.MimeType.TEXT);
}
```
4. デプロイボタンをクリックし、新しくウェブアプリとしてデプロイをしてください。概要は適当に入力し、実行者は自分、アクセス権は全員に設定した後、デプロイボタンを押してください。生成されたWeb Appの https://script.google.com/macros/s/.../exec という型のURLをコピーし、この手順は完了です。このURLは誰にも知らせないでください。

## 3. 使い方と初期設定
1. ダウンロードした `.jar` ファイルを `mods` フォルダに配置します。
2. 一度Minecraftを起動して閉じると、`config` フォルダ内に設定ファイルが生成されます。
3. `translator-url.txt` を開き、自身で用意した翻訳API（GASなど）のURLを貼り付けて保存してください。
4. `translator-lang.txt` で、翻訳先の言語コード（日本語なら `ja`、ゲームの言語に合わせるなら `auto`）を変更できます。

設定はゲーム内の設定画面（Mod Menu の「設定」ボタン）からも変更できます。
* **API URL**: 貼り付けると形式をチェックし、「接続テスト」で保存前に動作を確認できます。
* **翻訳先の言語**: 名前やコードで検索して一覧から選べます（「日本語」「English」「ja」など）。「自動」にするとゲームの言語に合わせます。一覧にない言語もコードを入力すれば使えます。
* **表示**: チャットの翻ボタンや、アイテム説明のキー案内をオン/オフできます。

### アイテム説明の翻訳
インベントリなどでアイテムにカーソルを合わせて **T** を押すと、そのアイテムの説明文を翻訳して説明の下に表示します。もう一度押すと隠れます。キーは変更できます。

### キー設定
「設定 → 操作設定 → キー割り当て」の「翻訳MOD」カテゴリで変更できます。
* **アイテム説明を翻訳（インベントリ内）**: 初期値は T。画面を開いている時だけ効くので、ゲーム中のチャットキーとはぶつかりません。
* **翻訳MOD設定を開く**: Mod Menuを開かずに設定画面を開きます（初期状態は未割り当て）。
* **最新のチャットを翻訳**: 一番新しいチャットメッセージを、クリックせずにそのまま翻訳します（初期状態は未割り当て）。

## 4. その他
ライセンス: Apache-2.0
なにかバグや問題や要望がある場合はDiscordのDMまでお願いします。<ユーザー名: @nuyuchi>

Copyright (c) 2026 Nuyuchi
