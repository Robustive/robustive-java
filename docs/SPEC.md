# SPEC — robustive-java

最終更新: 2026-12-15（3.2 節を、返事の文書を指す形にした）

このファイルは仕様の Single Source of Truth。実装がここと食い違ったら、どちらが正しいかを決めてから直す。黙って実装に合わせない。

元になった頼み: [handoff/from-robustive-harness-ts-runtime.md](./handoff/from-robustive-harness-ts-runtime.md)（写し。案を含む。決まったことは、このファイルが正）

## 1. 目的

### 1.1 解決する課題

Robustive の Java の実行の仕組みは、今、試作（robustive-java-poc の `java/robustive`。JDK だけに依る、本体 約 1,000 行）の中にある。robustive-harness-ts の `scaffold` が作る Java の雛形は、この仕組みを使うが、プロダクトごとに写して持つと、版がばらける。**仕組みを、独り立ちしたライブラリとして切り出し、1 か所から配る。**

### 1.2 対象ユーザー

- robustive-harness-ts の `scaffold` が作った雛形を使う、Java のプロダクトの開発者（とそのエージェント）。
- robustive-harness-ts（雛形の形と、`check` の読み方を、このライブラリに合わせる）。

### 1.3 やらないこと

- 生成の道具（試作の `tools/scene-contract/`）。robustive-harness-ts の仕事。
- Java の読み手（図を作るために、Java のソースを読む所）。robustive-harness-ts の仕事。
- Spring、DB、HTTP の層（試作の `java/backend`、`java/dependencies`）。プロダクトのもの。
- robustive-java-poc、`@robustive/robustive-ts`、robustive-harness-ts を直すこと。頼むことは、`docs/handoff/to-*.md` に書く。

## 2. 要件

### 2.1 機能要件

| ID | 要件 | 優先度 |
|---|---|---|
| R-1 | 試作の `java/robustive` の本体（18 の型）を、動きを変えずに移す | 必須 |
| R-2 | 試作の試験（`ScenarioTest`、`SceneTest`、`RawValuesTest`、層の守り `LayerRulesTest`、見本 `sample/`）を移す。見本に、プロダクトの名前を入れない | 必須 |
| R-3 | `NotWritten` を `NotImplementedYet` に、`FailureReason.NotWrittenYet` を `FailureReason.NotImplementedYet` に改める（D-2、D-8） | 必須 |
| R-4 | 別の Gradle のプロジェクトから、依存として読める。雛形が読み込む型（`Usecase`、`Choreography`、`ShouldNotRunHere`、`SceneNotFound`、`Scene`、`RawValues`、`Context`、`RawValue`、`Course`、`@Omittable`、`@Discriminator`）で書いたコードが、コンパイルできる | 必須 |
| R-5 | Maven Central から配る（D-4、D-6、D-10） | 必須 |
| R-6 | robustive-harness-ts 向けの返事を `docs/handoff/to-robustive-harness-ts.md` に置く（依存の 1 行、パッケージの名前、公開の型の一覧、シグネチャ、`NotImplementedYet` の形、版が合わないときの分かり方） | 必須 |
| R-8 | 振る舞いから `interactedBy` で流せる（D-11） | 必須 |
| R-7 | jar から「どのビルドか」が分かる（マニフェストにコミットとビルドの時刻）。ビルドし直すと、値が変わる | 任意 |

移す型（試作の 2026-12-15、コミット `f201670` の時点）: `Actor`、`Choreography`、`Completion`、`Context`、`Course`、`Discriminator`、`FailureReason`、`NotWritten`（→ `NotImplementedYet`）、`Omittable`、`RawValue`、`RawValues`、`Result`、`Scenario`、`Scene`、`SceneNotFound`、`ShouldNotRunHere`、`Start`、`Usecase`。

### 2.2 非機能要件

- 依存: 本体は、JDK だけ。試験は、JUnit Jupiter、AssertJ、ArchUnit。
- 対応環境: Java 25 以上（D-7）。
- ビルド: Gradle（Kotlin DSL）。版は `gradle/libs.versions.toml` の 1 か所。整形は Spotless（google-java-format。日本語の javadoc は整えない）。JDK は、手元のものを使い、Gradle に取らせない。
- 言葉は、Robustive-ts と揃える（`Scenario`、`Context`、`Course`、basics／alternatives／goals）。

## 3. 設計

### 3.1 全体像

1 つのモジュールのライブラリ。中身は、試作の `java/robustive` を、そのまま移したもの。試作では、複数のモジュールのビルドの 1 つで、試験の道具の版を Spring Boot の BOM から借りていた。ここでは、Spring Boot の BOM を読まず、試験の道具の版を、自分の `libs.versions.toml` に持つ（D-3）。Gradle のプラグインは `java-library`。試作の試験の設定のうち、DB の試験のためのもの（時刻の帯、`TEST_DATABASE_URL`）は、移していない。

### 3.2 公開の型

型の一覧と、シグネチャは、[handoff/to-robustive-harness-ts.md](./handoff/to-robustive-harness-ts.md) の 4 節（試作から名前を変えたのは、`NotImplementedYet` の 2 つだけ。足したのは、`Choreography#interactedBy` だけ）。公開の型を変えるときは、その文書を、同じターンで直す。

### 3.3 `NotImplementedYet`

D-2、D-8 のとおり。

### 3.4 利用側の見本

`examples/consumer/`（独り立ちした Gradle のプロジェクト。D-9）。`settings.gradle.kts` の `includeBuild("../..")` で、このライブラリをソースから読み、依存は座標（`io.github.robustive:robustive-java:0.1.0-SNAPSHOT`）で書く。公開したあとは、`includeBuild` の 1 行を消すと、Maven Central から読む形になる。パッケージは `example`（`io.github.robustive` の外。公開の範囲が足りることを、コンパイルで確かめる）。流し方は `CLAUDE.md` のコマンド。

### 3.5 流し方（`interactedBy`）

D-11 のとおり。`behavior.interactedBy(actor, start)`（id は `UUID` で作り、完了の受け口は `Completion.NONE`）と、`behavior.interactedBy(actor, start, id, completion)`。どちらも、毎回、既定の `Scenario`（上限 1,000 回、系の時計）で `Scenario#run` を呼ぶ。結果は、時刻とかかった時間のほかは、`Scenario#run` と同じ（`ChoreographyInteractedByTest` が比べる）。見本（3.4）は、短いほうで流す。

## 4. 決定記録

### D-1: Java の実行の仕組みは、別のリポジトリが配る

- 日付: 2026-12-15（ユーザー）
- 決定: 実行の仕組みは、プロダクトでも、robustive-harness-ts でもなく、このリポジトリが配る。
- 理由: 雛形を使うプロダクトが、同じ 1 つの仕組みに依るため。
- 却下した案: プロダクトごとに写して持つ — 版がばらける。robustive-harness-ts に同梱する — 道具（TypeScript）と、実行時のライブラリ（Java）は、配り方も、版の上がり方も違う。
- 代償: 公開の型を変えるとき、雛形（robustive-harness-ts）と、時期を合わせる要がある。
- **測っていないもの**: なし
- 覆す条件: 利用するプロダクトが 1 つだけに留まり、配る手間のほうが大きいと分かったとき。

### D-2: 「まだ書いていない」の印の名前は `NotImplementedYet`

- 日付: 2026-12-15（ユーザー）
- 決定: 試作の `NotWritten` を、`NotImplementedYet` に改める。
- 理由: TypeScript の側の印（`NotImplementedYet`）と、言葉を揃える。
- 却下した案: `NotWritten` のまま — TypeScript と名前が違い、robustive-harness-ts の `check` が、言語ごとに別の言葉を数えることになる。
- 代償: 試作が、このライブラリに切り替えるとき、`NotWritten` を書き換える要がある。失敗の種類の名前は、D-8。
- **測っていないもの**: なし
- 覆す条件: なし

### D-3: 試験の道具の版は、自分で持つ（Spring Boot の BOM を読まない）

- 日付: 2026-12-15（裁量）
- 決定: JUnit Jupiter、AssertJ、ArchUnit の版を、`gradle/libs.versions.toml` に書く。
- 理由: 「JDK だけに依る」ライブラリのビルドが、試験の側でも Spring を読むと、決まりが読み取りにくい。
- 却下した案: 試作と同じく、Spring Boot の BOM から借りる — このリポジトリに、Spring の版を上げる理由が無い。
- 代償: 試験の道具の版を、自分で上げる。
- **測っていないもの**: なし（JUnit 6.1.3、AssertJ 3.27.7 は、試作で BOM が解決していた版と同じ。BOM が引き上げていた推移的な依存 2 つ — byte-buddy、slf4j-api — は、各道具が求める版のままで、固定していない。試験 44 件は通る）
- 覆す条件: なし

### D-4: Maven Central から配る

- 日付: 2026-12-15（ユーザー）
- 決定: 最後は、Maven Central から配る。M1 は、composite build（ソースを指す形）で通し、公開の設定は M2 で入れる。
- 理由: 利用側が、依存の 1 行だけで読める。社外にも配れる。
- 却下した案: GitHub Packages — 利用側に、読むためのトークンが要る。composite build のまま — 利用側が、ソースを手元に置く要がある。
- 代償: 持ち主を証明できるグループ名と、署名が要る。公開した版は、取り消せない（公開は、毎回、ユーザーに確認してから行う）。
- **測っていないもの**: グループ名の持ち主の証明が、通るか（M2 で確かめる）
- 覆す条件: 証明か署名の手間が、利用側の数に見合わないと分かったとき。

### D-5: リモートのリポジトリは `Robustive/robustive-java`

- 日付: 2026-12-15（ユーザー）
- 決定: `git@github.com:Robustive/robustive-java.git`。
- 理由: Robustive の組織に置く（ユーザーの指定）。
- 却下した案: `JIBUNSTYLE/robustive-java`（試作と同じ組織） — ユーザーが、Robustive の組織を指定した。
- 代償: なし
- **測っていないもの**: なし
- 覆す条件: なし

### D-6: 座標は `io.github.robustive:robustive-java`、パッケージは `io.github.robustive`

- 日付: 2026-12-15（ユーザー）
- 決定: グループは `io.github.robustive`、アーティファクトは `robustive-java`。Java のパッケージは、グループと同じ `io.github.robustive`（試作の `robustive` から変える）。
- 理由: グループは、GitHub の組織 Robustive で証明でき、ドメインの用意と維持が要らない。パッケージをグループに揃えると、ほかのライブラリと名前がぶつからない。アーティファクトは、TypeScript 版（`@robustive/robustive-ts`）、リポジトリの名前と揃う。
- 却下した案: 自分のドメイン（`dev.robustive`、`com.jibunstyle`） — ドメインを持ち続ける要がある。パッケージを `robustive` のまま — 1 語のパッケージは、ぶつからない保証が無い。アーティファクトを `robustive`、`robustive-runtime` — TypeScript 版と名前が揃わない。
- 代償: 雛形と、試作の `import` の行が変わる（robustive-harness-ts は、パッケージの名前を設定で受け取る。返事の文書で知らせる）。グループは、公開したあとは、実質変えられない。
- **測っていないもの**: 組織の名前（個人のアカウントでない）の `io.github.*` を、今の Maven Central で証明する手順（M2 の初めに確かめる）
- 覆す条件: 初めの公開の前に、証明が通らないと分かったとき。

### D-7: 対象の Java の版は 25

- 日付: 2026-12-15（ユーザー）
- 決定: Java 25 でビルドし、25 以上を対象にする（試作と同じ）。
- 理由: 試作を、そのまま移せる。対象の版は、あとから下げても利用側を壊さない（上げると壊す）ので、高いほうから始めるのが安全。
- 却下した案: 21 — 利用できるプロダクトは広いが、今、求めが無い。求めが出たら下げる。
- 代償: Java 21 のプロダクトは、下げるまで使えない。
- **測っていないもの**: 本体が 21 でコンパイルできるか（粗い検索では、22 以降の機能は見つからなかった。コンパイルでは確かめていない）
- 覆す条件: Java 21 のプロダクトで使いたい、という求めが出たとき。

### D-8: `NotImplementedYet` の形

- 日付: 2026-12-15（ユーザー）
- 決定: `new NotImplementedYet("<場所>")`。`getMessage()` は `NotImplementedYet: <場所>` を返す。`where()` は、場所だけを返す（試作と同じ）。失敗の種類も、`FailureReason.NotWrittenYet` から `FailureReason.NotImplementedYet` に改める。ライブラリは、場所の文字の形を確かめない（受け取った文字を、そのまま持つ）。
- 理由: TypeScript の印と、文字も言葉も揃う。ログを検索する言葉が、2 つの言語で 1 つになる。「Written」と「Implemented」の 2 つの言葉を残さない。
- 却下した案: 日本語の文字（`まだ書いていない振る舞い: …`）のまま — TypeScript の印と揃わない。`FailureReason.NotWrittenYet` のまま、別の名前（`NotImplemented` など） — 言葉が 2 つ残る。場所の文字の形を、ライブラリが確かめる — 形を作るのは雛形の側で、ライブラリが決まりを持つと、2 か所に同じ決まりが要る。
- 代償: 例外と、失敗の種類が、同じ単純な名前になる（`FailureReason.java` の中の 1 か所で、完全な名前を書く。利用側が両方を import すると、ぶつかる。失敗の種類は `FailureReason.NotImplementedYet` と書く）。
- **測っていないもの**: 場所の文字の形が、指示書（`<ドメイン>.<ユースケース>/<シーン>`）と、試作（`<ドメイン>.<ユースケース>.basics.<シーン>`、入口は `….endpoints.basics.<シーン>`）で違う。どちらにするかは、雛形の側（robustive-harness-ts）が決める。返事の文書で知らせる
- 覆す条件: なし

### D-9: M1 の利用側は、リポジトリの中の見本。試作の切り替えは、M2 のあとに頼む

- 日付: 2026-12-15（ユーザー）
- 決定: M1 の完了条件は「利用側の見本のプロジェクト（このリポジトリの中の、別の Gradle のプロジェクト。composite build で読む）が、このライブラリを依存に書くと、雛形の形のコードがコンパイルでき、シナリオが 1 本ゴールまで流れ、未実装の骨組みは `NotImplementedYet` で止まる」。見本の中身は、試作の試験の見本（`sample/`）を使う。試作（robustive-java-poc）の切り替えは、M2（配れるようになったあと）に、頼む文書を出す。
- 理由: ほかのリポジトリに触らずに、M1 を閉じられる。別のプロジェクトから読めることは、公開の前に分かる。
- 却下した案: 試作を差し替える所までを M1 にする — 試作は直さない決まりで、試作の側のセッションを待つことになる。見本を置かない — 別のプロジェクトから読めるかが、公開のときに初めて分かる。
- 代償: 本物のプロダクト（Spring、DB、HTTP の層つき）で足りるかは、M2 のあとまで分からない。
- **測っていないもの**: 見本の形（試作の `sample/`）が、robustive-harness-ts の `scaffold` が作る雛形の形と、同じか（雛形の本物は、まだ無い）
- 覆す条件: 雛形の本物ができたとき（見本を、それに差し替える）。

### D-10: 版は `0.1.0` から（セマンティック バージョニング）

- 日付: 2026-12-15（ユーザー）
- 決定: 初めの公開は `0.1.0`。0.x のあいだは、壊す変更（公開の型の名前、シグネチャ、動き）で 2 桁目を上げ、壊さない変更で 3 桁目を上げる。雛形の形が固まったら `1.0.0` にする（そのときに訊く）。公開の前のビルドの版は、次に出す版に `-SNAPSHOT` を付ける（裁量）。
- 理由: 雛形（robustive-harness-ts の `scaffold`）の形が、まだ動く。
- 却下した案: `1.0.0` から — 壊すたびに 1 桁目が上がる。TypeScript 版に合わせる（`1.2.0` から） — 片方だけ直したときの番号の決まりが、別に要る。
- 代償: 0.x のあいだ、利用側は、2 桁目の上がりを「壊れるかもしれない」と読む要がある。
- **測っていないもの**: なし
- 覆す条件: なし

### D-11: `interactedBy` を、振る舞い（`Choreography`）から呼ぶ形で足す

- 日付: 2026-12-15（ユーザー。細かい形は裁量。T-1.5 で見せる）
- 決定: `Choreography` に、`default` のメソッドを 2 つ足す。`interactedBy(Actor actor, Start<S> start)` と、`interactedBy(Actor actor, Start<S> start, String id, Completion completion)`。どちらも、中で `Scenario#run` を呼び、`Result` を返す（流す芯、`Result`、失敗の種類は、変えない）。短いほうは、id を新しく作り（`UUID`）、完了の受け口は、何もしないものを渡す。回数の上限と時計を変えたいときは、今までどおり `Scenario#run` を直に使う（残す）。
- 理由: 呼び方が、Robustive-ts（`usecase.interactedBy(actor)`）、RobustiveSwift（`scene.interacted(by:)`）と揃う。シーンからも、入口からも、同じ 1 つの呼び方で始められる。足すだけなので、今ある型と試験は変わらない。
- 却下した案: シーンから呼ぶ（Swift の形。`scene.interactedBy(actor, choreography)`） — 入口（生の値）から始めるときは、シーンがまだ無く、別の呼び方が残る。両方を置く — 書き方が 2 つになる。モデルごと Swift に揃える（指示、入口、`Result`、完了の受け口を外す） — Robustive-ts 1.2.0 と揃わなくなる。
- 代償: 流す入口が 2 つ（`interactedBy` と `Scenario#run`）になる。雛形と、利用側の説明は、`interactedBy` を先に書く。
- **測っていないもの**: 雛形（robustive-harness-ts）と、試作の入口の層が、この形で書きやすいか（T-1.5 で、見本を人が見る。返事の文書で知らせる）
- 覆す条件: T-1.5 で、書き味が合わないと分かったとき（公開の前なので、変えられる）。

## 5. 未決事項

決まっていないことを明示する。ここにある項目は実装してはいけない。番号は、指示書の 4 節に合わせる。

- [x] 1. リモートのリポジトリ → D-5。
- [x] 2. 版の付け方 → D-10。
- [x] 3. パッケージの名前 → D-6。
- [x] 4. 対象の Java の版 → D-7。
- [x] 5. `NotImplementedYet` の形 → D-8。
- [x] 6. 試作の切り替えの時期 → D-9。
- [x] 7. M1 の完了条件 → D-9。

---

## 決定記録の形式

```markdown
### D-n: <一行の決定>
- 日付:
- 決定:
- 理由:
- 却下した案: <なぜ却下したか。これが無いと同じ案が再び出る>
- 代償:
- **測っていないもの**: <この決定の前提で、実測していない部分。無ければ「なし」>
- 覆す条件:
```

**数字を書くときは、反証を 1 つ添えるか、分母のある表にする。**
**決定と実測は別節にする。**

**SPEC を簡潔に保つ。** 長い根拠は `docs/decisions/D-<番号>-<名前>.md` に、込み入った仕組みの詳しい説明は `docs/specifications/<名前>.md` に切り出し、SPEC には決定そのもの、1 行の理由、1 行の却下した案、リンクだけを残す。正は SPEC。置き場は、切り出す 1 件目が出たときに作る。
