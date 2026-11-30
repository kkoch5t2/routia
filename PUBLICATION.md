# 公開とリリース

公開対象はGitで管理するソース・リソース・テスト・文書・Gradle Wrapperです。
作業フォルダ全体をZIPにして公開しないでください。

## 公開前の確認

新しい作業コピーでは `git config core.hooksPath .githooks` を実行すると、コミット前・push前にも検査します。作者・コミッターはGitHubの `noreply` メールを使います。

1. 自分のGitHubアカウントに紐づく名前と `noreply` メールを、リポジトリ単位でGitに設定します。
2. `git add .` の後に `python3 scripts/check-publication.py` を実行します。
   検査はステージした内容を読み、検出時にも秘密の値は表示しません。
3. `bash scripts/test-domain.sh` と `./gradlew --no-daemon lintRelease assembleRelease` を実行します。
4. 差分を確認してコミットし、公開前に `python3 scripts/check-publication.py --ref HEAD` で確定内容を再確認します。
5. 配布用ソースZIPは `bash scripts/export-source.sh` で作成します。
   生成物は `build/deliverables/` に入り、Gitには追加されません。

検査は一般的な認証情報、個人メール、端末接続先、ローカルパス、
秘密鍵・署名鍵、実データや開発生成物の混入を検出する補助です。
未知の形式の秘密情報や、画像内の文字を完全に検出するものではありません。
追加画像・文書とコミット内容は公開前に確認してください。

`local.properties`、`.env`、秘密鍵・署名鍵、DB、ログ、
ビルド出力、APK、検証用ZIPは公開ソースから除外します。
端末で入力したAPIキーや習慣記録をリポジトリへコピーしないでください。
いったん追跡されたファイルは `.gitignore` への追記だけでは除外できません。

## 署名済みAPK

`JAVA_HOME` と `ANDROID_HOME` を自分のビルド環境で設定します。
署名鍵とパスワードファイルは、リポジトリの外に保管します。
`ROUTIA_KEYSTORE` と `ROUTIA_PASSWORD_FILE` にそのファイルを指定して
`bash scripts/sign-release.sh` を実行します。
鍵のエイリアスは既定で `routia`、必要なら `ROUTIA_KEY_ALIAS` で指定できます。
パスワード自体をコマンドやソースへ記入しないでください。

出力名のバージョンはビルド済みAPKのメタデータから取得します。
`ROUTIA_OUTPUT_DIR` を指定すれば、検証用署名を通常の配布先と分けられます。
既存利用者へのアップデートには、従来と同じ正式な署名鍵を使ってください。
テスト用鍵で署名したAPKはリリースしません。

## 料金情報の更新（有料AIレポート）

`ReportBudget.PRICE_CHECKED` の日付から30日後（`PRICE_VALID_DAYS`）を過ぎると、有料生成は自動で止まります。
期限の7日前から画面で予告します。毎週月曜に `price-expiry` ワークフローが期限を確認し、14日以内になるとIssueを作ります。
手元でも `python3 scripts/check-price-expiry.py` で残り日数を確認できます。

更新手順:

1. OpenAIの公式料金ページで、使うモデルのStandard・短いコンテキストの入力・12時間キャッシュ書き込み・出力の単価と、モデルIDを確認する。
2. `ReportBudget.MODELS` の単価とID、`YEN_PER_USD`、`PRICE_CHECKED`（確認した日）を更新する。値が変わらなくても `PRICE_CHECKED` は更新する。
3. READMEと `AI-REPORTS.md` の金額の目安（モデルごとの円の幅）を、新しい単価で計算し直す。
4. `versionCode` と `versionName` を上げ、`bash scripts/test-domain.sh` と `./gradlew --no-daemon lintRelease` を実行する。
5. PRを作ってCIを通し、マージ後に署名済みAPKを作る。
6. 実機への適用は、利用者が指定した端末・順番・タイミングで行う。

## ライセンスとデータ

この公開ではRoutia独自のコード・文書・キャラクター素材の権利を留保します。
自由な再配布・商用利用を認めるオープンソースライセンスは付与していません。
第三者の素材・ツールのライセンスはそのまま維持します。
詳細は `LICENSE` と `THIRD-PARTY-NOTICES.md` を参照してください。

通常の習慣記録は端末内で処理します。利用者が任意で継続レビューを
有効にした場合は、利用者自身のAPIキーでOpenAIへ対象の目標・きっかけ・
達成日・数値・集計・過去レビューを送信します。
生のメモと端末IDを送信する設計ではありません。
目標名などに個人情報を入力すると送信対象に含まれ得ます。
ソース公開と、端末データを外部送信する設定は別のものです。
