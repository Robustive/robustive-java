# Maven Central に出す手順

最終更新: 2026-12-24（手で起こす口が、実際のランナーで通った）

- もとの決定: [SPEC.md](../SPEC.md) の D-4、D-6、D-10、D-53、D-54、D-55、D-56
- 正は SPEC。食い違ったら、SPEC を正として、ここを直す
- **タグの push は、公開そのもの（D-56）。タグを打つことも、push することも、毎回、ユーザーに確認してから行う。公開した版は、取り消せない。**

## 1. いちどだけの準備（ユーザー）

| 準備 | 状態 |
|---|---|
| Central Portal（central.sonatype.com）のアカウントと、名前空間 `io.github.robustive` の証明 | 済み（2026-12-23） |
| 署名の鍵（GPG）を作り、公開鍵を鍵サーバーに上げる | 済み（2026-12-23。RSA 4096、期限 2028-12-22。鍵サーバーに上がったことは、こちらでは見ていない） |
| Portal で、上げるためのトークン（User Token）を作る | 済み（2026-12-23。ユーザーの知らせ。トークンが通るかは、上げるまで分からない） |
| 鍵とトークンを、`~/.gradle/gradle.properties` に書く（下） | 済み（2026-12-23。鍵の束のファイルで渡す形 (b)。`gpg --export-secret-keys <鍵の ID> > ~/.gnupg/secring.gpg` で書き出した） |

`~/.gradle/gradle.properties`（リポジトリには置かない）:

```properties
mavenCentralUsername=<User Token の名前>
mavenCentralPassword=<User Token のパスワード。Portal に入るパスワードではない>
# 鍵は、どちらか一方の形で渡す
# (a) 中身で渡す。gpg --export-secret-keys --armor <鍵の ID> の出力
signingInMemoryKey=<鍵の中身>
signingInMemoryKeyPassword=<鍵のパスフレーズ>
# (b) 鍵の束のファイルで渡す
# signing.keyId=<鍵の ID の末尾 8 桁>
# signing.password=<鍵のパスフレーズ>
# signing.secretKeyRingFile=<鍵の束のファイルの道>
```

環境変数で渡すときは、名前の頭に `ORG_GRADLE_PROJECT_` を付ける。性質の名前は、プラグイン `com.vanniktech.maven.publish` 0.37.0 の文書で確かめた（サブエージェント。メインは、文書を読み直していない）。

## 2. GitHub の Secrets（いちどだけ。ユーザー）

置く場所: GitHub のリポジトリ Robustive/robustive-java の Settings → Secrets and variables → Actions → Repository secrets。ワークフロー（`.github/workflows/publish.yml`）が、`ORG_GRADLE_PROJECT_…` の環境変数で Gradle の性質に渡す。

| Secret の名前 | 入れる値 | Gradle の性質 |
|---|---|---|
| `MAVEN_CENTRAL_USERNAME` | Portal の User Token の名前 | `mavenCentralUsername` |
| `MAVEN_CENTRAL_PASSWORD` | Portal の User Token のパスワード（Portal に入るパスワードではない） | `mavenCentralPassword` |
| `SIGNING_IN_MEMORY_KEY` | 署名の秘密鍵を、文字で書き出したもの: `gpg --export-secret-keys --armor <鍵の ID>` の出力をまるごと（`-----BEGIN PGP PRIVATE KEY BLOCK-----` から `-----END PGP PRIVATE KEY BLOCK-----` まで） | `signingInMemoryKey` |
| `SIGNING_IN_MEMORY_KEY_PASSWORD` | その鍵のパスフレーズ | `signingInMemoryKeyPassword` |

- 鍵の ID は、`gpg --list-secret-keys --keyid-format long` で分かる。書き出した鍵は、Secrets に貼ったら、ファイルに残さない（端末に出したときは、端末の履歴にも気を付ける）。
- 手元の `~/.gradle/gradle.properties` は、鍵の束のファイルで渡す形 (b) のまま。Actions は、中身で渡す形 (a) を使う。
- **鍵は、ブラウザの欄に貼らず、端末から直に渡す**: `gpg --export-secret-keys --armor <鍵の ID> | gh secret set SIGNING_IN_MEMORY_KEY --repo Robustive/robustive-java`。2026-12-23 に、いちど置いた値では `Could not read PGP secret key` で落ち、置き直して通った（落ちた値のどこが違ったかは、分かっていない）。
- Secrets を置いたら、下の 3 の「手で起こす」で、公開せずに確かめる。

## 3. 版を出すとき（タグの push。D-56）

1. `build.gradle.kts` の版を、`-SNAPSHOT` の無い版（例 `0.1.1`）にしてコミットする（D-10）。作業ツリーに、変更を残さない。
2. 根と見本の `check` を、手元で通す（`--no-watch-fs` を付ける）。
3. **ユーザーに確認してから**、そのコミットを push する。
4. **ユーザーに確認してから**、そのコミットにタグ `v<版>`（例 `v0.1.1`）を付けて push する: `git tag v0.1.1 && git push origin v0.1.1`。
5. Actions の「Publish to Maven Central」が流れる: 根と見本の `check` → `publishAndReleaseToMavenCentral`（上げて、そのまま公開）→ GitHub の Release を作る。結果は、リポジトリの Actions の画面で見る。
6. 版を、次の版の `-SNAPSHOT`（例 `0.1.2-SNAPSHOT`）に進めて、コミットする。

タグが版に合わない（例: 版が `0.1.1` で、タグが `v0.1.2`）と、ビルドの守りが、上げる前に落とす（下の 5）。そのときは、タグを消して（`git push --delete origin <タグ>`、`git tag -d <タグ>`）、正しいコミットに打ち直す。

### 手で起こす（公開せずに確かめる）

Actions の画面で「Publish to Maven Central」を選び、「Run workflow」で、ブランチ（ふつうは `main`）を選んで流す。流れるのは、根と見本の `check` と、Secrets の鍵で署名して、ランナーの中の空のディレクトリに出す所まで（`publishToMavenLocal`）。jar、ソースの jar、javadoc の jar、POM、`.module` のそれぞれに `.asc` があることを確かめる。**外へは上げない。Release も作らない**（公開の段と Release の段は、タグの push のときだけ流れる）。Central のトークンは、この口では使わないので、確かめられない。

## 4. Actions が使えないとき（手元から上げて、Portal で公開する）

1. 3 の 1〜3 と同じ（リリースの版にしてコミットし、`check` を通し、push する）。
2. 手元に出して、中身を見る: `./gradlew --no-watch-fs publishToMavenLocal -Dmaven.repo.local=<空のディレクトリ>`。jar、ソースの jar、javadoc の jar、POM、それぞれの `.asc` があること。
3. **ユーザーに確認してから**、上げる: `./gradlew --no-watch-fs publishToMavenCentral`。上がるだけで、公開はされない。
4. ユーザーが、Portal の Deployments の画面で中身を見て、Publish を押す。やめるときは、Drop。
5. 公開のあと、タグを打つ（ユーザーに確認してから）。**このタグの push で、Actions が流れ、同じ版をもう一度上げようとする**（Central は、公開した版を上げ直せないので、そこで落ちるはず。確かめていない）。版を、次の版の `-SNAPSHOT` に進める。

## 5. ビルドが止める所

- `publishAndReleaseToMavenCentral`（上げてすぐ公開する。`enableAutomaticMavenCentralPublishing` も）は、GitHub Actions の上で、push されたタグの名前が `v<build.gradle.kts の版>` に合うときだけ通る（環境変数 `GITHUB_ACTIONS` が `true`、`GITHUB_REF_TYPE` が `tag`、`GITHUB_REF_NAME` が `v<版>`）。それ以外（手元、タグでない実行、タグと版が合わない）は、上げる前に失敗する（D-56）。手元から上げる口は `publishToMavenCentral`（上げるだけ）。
- リリースの版を、鍵なしで上げようとすると、上げる前に失敗する。
- リリースの版を、コミットしていない変更がある状態、または git が読めない状態で上げようとすると、上げる前に失敗する（D-55）。
- POM に、必須の項目が無い、または email が入っていると、`check`（`checkPom`）が落ちる。
- jar のマニフェストに、版、コミット、ビルドの時刻が、このビルドの値で入っていないと、`check`（`checkJarManifest`）が落ちる（D-55）。

## 6. 確かめていないこと

- 雛形が出したものそのものを、公開した jar に当ててコンパイルすること。0.1.0 は公開済みで（2026-12-23。ユーザーが Portal の画面で Publish）、何も無い新しいプロジェクトから座標だけで読めることは、確かめた。上げることは、確かめた: 2026-12-23 に、`main`（`e79b0fe`。版 `0.1.0`）を push し、`publishToMavenCentral` で Portal に上げた（deployment id `8a73ae04-4bc0-493b-83c1-a3c98512940a`。上がっただけで、公開はまだ。Portal の検証の結果は、こちらでは見ていない）。本物の鍵での署名は、確かめた（2026-12-23。手元に出した jar、ソースの jar、javadoc の jar、POM、`.module` の 5 つに `.asc` が付き、`gpg --verify` がどれも正しい署名と言った）。
- プラグインが試している Gradle は 9.6.0 まで。このリポジトリは 9.9.4（手元の `check` と `publishToMavenLocal` は通る）。
- タグの push での公開と Release の作成（D-56）。タグを push するまで流れない。手で起こす口は、実際のランナーで通った（2026-12-23。実行 51354999764 のやり直し、`main` の `348115e`: 根と見本の `check`、Secrets の鍵での署名、`.asc` 5 つ）。Portal のトークンの 2 つの Secrets は、この口では使わないので、まだ確かめていない。
