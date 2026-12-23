# Maven Central に出す手順

最終更新: 2026-12-23（0.1.0 を公開した）

- もとの決定: [SPEC.md](../SPEC.md) の D-4、D-6、D-10、D-53、D-54
- 正は SPEC。食い違ったら、SPEC を正として、ここを直す
- **上げることも、公開することも、毎回、ユーザーに確認してから行う。公開した版は、取り消せない。**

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

## 2. 版を出すとき

1. リモートに push されていること（POM が指すリポジトリが、実在する）。
2. `build.gradle.kts` の版を、`-SNAPSHOT` の無い版にし、README 2 つ（`README.md`、`README.ja.md`）の頭の「準備中」の行を外して、コミットする（D-10）。作業ツリーに、変更を残さない。
3. 根と見本の `check` を通す。
4. 手元に出して、中身を見る: `./gradlew --no-watch-fs publishToMavenLocal -Dmaven.repo.local=<空のディレクトリ>`。jar、ソースの jar、javadoc の jar、POM、それぞれの `.asc` があること。
5. **ユーザーに確認してから**、上げる: `./gradlew --no-watch-fs publishToMavenCentral`。上がるだけで、公開はされない。
6. ユーザーが、Portal の Deployments の画面で中身を見て、Publish を押す。やめるときは、Drop。
7. 公開のあと、タグを打つ（ユーザーに確認してから）。版を、次の版の `-SNAPSHOT` に進める。

## 3. ビルドが止める所

- `publishAndReleaseToMavenCentral`（上げてすぐ公開する）は、流すと必ず失敗する。公開は、6 のとおり、人が行う。
- リリースの版を、鍵なしで上げようとすると、上げる前に失敗する。
- リリースの版を、コミットしていない変更がある状態、または git が読めない状態で上げようとすると、上げる前に失敗する（D-55）。
- POM に、必須の項目が無い、または email が入っていると、`check`（`checkPom`）が落ちる。

## 4. 確かめていないこと

- 公開のあと、利用側から座標で読めること。ユーザーが、Portal の画面で Publish を押した（2026-12-23）。上げることは、確かめた: 2026-12-23 に、`main`（`e79b0fe`。版 `0.1.0`）を push し、`publishToMavenCentral` で Portal に上げた（deployment id `8a73ae04-4bc0-493b-83c1-a3c98512940a`。上がっただけで、公開はまだ。Portal の検証の結果は、こちらでは見ていない）。本物の鍵での署名は、確かめた（2026-12-23。手元に出した jar、ソースの jar、javadoc の jar、POM、`.module` の 5 つに `.asc` が付き、`gpg --verify` がどれも正しい署名と言った）。
- プラグインが試している Gradle は 9.6.0 まで。このリポジトリは 9.9.4（手元の `check` と `publishToMavenLocal` は通る）。
