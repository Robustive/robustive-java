# SPEC — robustive-java

最終更新: 2026-12-23（D-54: 雛形の出したものが、公開した jar で通った（先方の知らせ））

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
| R-1 | 試作の `java/robustive` の本体を移す（済み）。そのうえで、型の顔ぶれと名前を、D-12 で揃える | 必須 |
| R-2 | 試作の試験（`ScenarioTest`、`SceneTest`、`RawValuesTest`、層の守り `LayerRulesTest`、見本 `sample/`）を移す。見本に、プロダクトの名前を入れない | 必須 |
| R-3 | `NotWritten` を `NotImplementedYet` に、`FailureReason.NotWrittenYet` を `FailureReason.NotImplementedYet` に改める（D-2、D-8） | 必須 |
| R-4 | 別の Gradle のプロジェクトから、依存として読める。生成物の形のコード（`R`、コースの型、振る舞いの枠。使う型は `Robustive`、`Usecase`、`Scenario`、`ScenarioDelegate`、`ScenarioFactory`、`InteractResult`、`Context`、`Scene`、`Course`、`RawValues`、`RawValue`、`SceneNotFound`、`ShouldNotRunHere`、`NotImplementedYet`、`@Omittable`、`@Discriminator`）が、コンパイルできる | 必須 |
| R-5 | Maven Central から配る（D-4、D-6、D-10） | 必須 |
| R-6 | robustive-harness-ts 向けの返事を `docs/handoff/to-robustive-harness-ts.md` に置く（依存の 1 行、パッケージの名前、公開の型の一覧、シグネチャ、`NotImplementedYet` の形、版が合わないときの分かり方） | 必須 |
| R-8 | `R.ドメイン.ユースケース.コース.シーン(値).interactedBy(actor)` で流せる。`set(delegate)`、`interactedByAsync`、名前と生の値からの入口（D-12） | 必須 |
| R-7 | jar から「どのビルドか」が分かる（マニフェストにコミットとビルドの時刻）。ビルドし直すと、値が変わる | 任意 |

移す型（試作の 2026-12-15、コミット `f201670` の時点）: `Actor`、`Choreography`、`Completion`、`Context`、`Course`、`Discriminator`、`FailureReason`、`NotWritten`（→ `NotImplementedYet`）、`Omittable`、`RawValue`、`RawValues`、`Result`、`Scenario`、`Scene`、`SceneNotFound`、`ShouldNotRunHere`、`Start`、`Usecase`。

### 2.2 非機能要件

- 依存: 本体は、JDK だけ。試験は、JUnit Jupiter、AssertJ、ArchUnit。
- 対応環境: Java 25 以上（D-7）。
- ビルド: Gradle（Kotlin DSL）。版は `gradle/libs.versions.toml` の 1 か所。整形は Spotless（google-java-format。日本語の javadoc は整えない）。JDK は、手元のものを使い、Gradle に取らせない。
- 言葉と、型の名前は、Robustive-ts と揃える（D-12）。

## 3. 設計

### 3.1 全体像

1 つのモジュールのライブラリ。中身は、試作の `java/robustive` を、そのまま移したもの。試作では、複数のモジュールのビルドの 1 つで、試験の道具の版を Spring Boot の BOM から借りていた。ここでは、Spring Boot の BOM を読まず、試験の道具の版を、自分の `libs.versions.toml` に持つ（D-3）。Gradle のプラグインは `java-library`。試作の試験の設定のうち、DB の試験のためのもの（時刻の帯、`TEST_DATABASE_URL`）は、移していない。

### 3.2 公開の型

型と、シグネチャは、[specifications/robustive-flow.md](./specifications/robustive-flow.md) の 2 節。robustive-harness-ts への写しは [handoff/to-robustive-harness-ts.md](./handoff/to-robustive-harness-ts.md)（公開の型を変えるときは、同じターンで直す）。

### 3.3 `NotImplementedYet`

D-2、D-8 のとおり。

### 3.4 利用側の見本

`examples/consumer/`（独り立ちした Gradle のプロジェクト。D-9）。`settings.gradle.kts` の `includeBuild("../..")` で、このライブラリをソースから読み、依存は座標（`io.github.robustive:robustive-java:0.1.0-SNAPSHOT`）で書く。公開したあとは、`includeBuild` の 1 行を消すと、Maven Central から読む形になる。生成物の形（`R`、コースの型、振る舞いの枠）を、ここに手で書いて決める（D-12）。パッケージは `example`（`io.github.robustive` の外。公開の範囲が足りることを、コンパイルで確かめる）。流し方は `CLAUDE.md` のコマンド。

### 3.5 流し方

D-12 のとおり。型、手順、失敗したときの結果、生成物の形は、[specifications/robustive-flow.md](./specifications/robustive-flow.md)。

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
- **測っていないもの**: なし。名前空間 `io.github.robustive` の持ち主の証明は、ユーザーが Central Portal で済ませた（2026-12-23。ユーザーの知らせ。Portal の画面は、こちらでは見ていない）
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

### D-9: M1 の利用側は、リポジトリの中の見本。試作の切り替えは、公開の前に、手元のソースから読む形で頼む

- 日付: 2026-12-15（ユーザー）
- 決定: M1 の完了条件は「利用側の見本のプロジェクト（このリポジトリの中の、別の Gradle のプロジェクト。composite build で読む）が、このライブラリを依存に書くと、雛形の形のコードがコンパイルでき、シナリオが 1 本ゴールまで流れ、未実装の骨組みは `NotImplementedYet` で止まる」。見本の中身は、試作の試験の見本（`sample/`）を使う。試作（robustive-java-poc）の切り替えは、Maven Central に出す前に、手元のソースから読む形（composite build）で頼む（2026-12-16、ユーザー。もとは「M2 のあと」。頼む文書は `docs/handoff/to-robustive-java-poc.md`）。
- 理由: ほかのリポジトリに触らずに、M1 を閉じられる。別のプロジェクトから読めることは、公開の前に分かる。
- 却下した案: 試作を差し替える所までを M1 にする — 試作は直さない決まりで、試作の側のセッションを待つことになる。見本を置かない — 別のプロジェクトから読めるかが、公開のときに初めて分かる。
- 代償: 試作の切り替えは、試作の側のセッションの仕事になる（こちらは、直さない）。公開の前なので、試作の Docker のビルドは、そのままでは通らない（頼む文書の 2.3 節）。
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

### D-12: 流れと名前を、Robustive-ts に揃える（`R.…シーン(値).interactedBy(actor)`）

- 日付: 2026-12-15（ユーザー）
- 決定: 公開の型の顔ぶれと名前を、Robustive-ts 1.2.0 に揃える。生成物の `R`（`Robustive` を継ぐ）から、`R.ドメイン.ユースケース.コース.シーン(値)` で `Usecase` を作り、`interactedBy(actor)` で流す。振る舞いは、`Scenario` が持つ形と、`usecase.set(delegate)` で渡す形の、両方。同期。加えて、仮想スレッドで流す `interactedByAsync(actor)`。`register` が返す、`Usecase` を作るものの型は `Robustive.UsecaseFactory`（もとは `Registration`。ユーザーが名前を決めた。2026-12-16。`ScenarioFactory` と対）。入口（`entry`、`RawValues`）は、ライブラリに残す。名前から作る口は、D-13。権限が無いときは、失敗の結果を返す。`Choreography`、`Result`、`Completion`、`Start`、名前の組の `Usecase`、流す芯の `Scenario`、`Choreography#interactedBy`（もとの D-11）は、無くなる。
- 理由: 2 つの言語で、同じ言葉、同じ流れで話せる。`R` からの補完で、ユースケースとシーンを探せる。
- 却下した案: 振る舞いから呼ぶ（もとの D-11。`behavior.interactedBy(actor, start)`） — `R` からの補完が無い。全部を `CompletableFuture` にする — 振る舞いが、非同期の型に染まる。権限で投げる（Robustive-ts と同じ） — 失敗の道が 2 本になる。
- 代償: 指示書の「試作を、そのまま移す」から外れ、試作が切り替えるときの書き換えが増える。雛形の形が変わり、robustive-harness-ts の生成の道具を直す要がある。
- **測っていないもの**: 生成物の形（`R`、コースの型、`Requirements`）が、生成の道具で作りやすいか。仮想スレッドで流したときの、振る舞いの中の DB の口の動き
- 覆す条件: T-1.5（人が触る回）で、書き味が合わないと分かったとき（公開の前なので、変えられる）。
- 詳しく: 動きは [specifications/robustive-flow.md](./specifications/robustive-flow.md)、比べた案は [decisions/D-12-align-with-robustive-ts.md](./decisions/D-12-align-with-robustive-ts.md)

### D-13: 名前から作る口は `R.usecaseFrom(domain, usecase, course, sceneName, raw)` の 1 つ（D-20 で取り消し。口は、生成物の `R` に移った）

- 日付: 2026-12-16
- 決定: `Robustive#usecaseFrom(String domain, String usecase, String course, String sceneName, RawValues raw)` が `Optional<Usecase<?, ?>>` を返す。ドメインかユースケースの名前が登録に無ければ、空（投げない）。名前から引く口（`find`、のちに `scenarioFrom`）と、登録の型の入口の口（`entry`、のちに `usecaseFrom`）は、公開の型から無くす。振る舞いの側の `Scenario#entry`、`ScenarioDelegate#entry` は、残す。コースとシーンの名前が無いときは、今までどおり、流したときの失敗（`NoSuchScene`）。決まった id は `withId`。
- 理由: Robustive-ts 1.3.0（決めた時点では、先方は 2.0.0 と呼んでいた。公開の版は、先方の CHANGELOG で確かめた）が、`Robustive#usecaseFrom` の 1 つだけを入れた（`../robustive-ts/docs/handoff/usecase-from.md`、先方の D-18）。呼ぶ側（HTTP の層）の形を、2 つの言語で揃える。
- 却下した案: 委譲の `entry` も無くし、生の値から record を作る変換を生成物が持つ（生成の道具の直しが大きい。「外から始めてよいシーンか」を `next` が知れない）。2 段の形（`scenarioFrom(…).usecaseFrom(…)`）のまま（Robustive-ts と食い違う）。コースとシーンの名前を、作る時点で照合する（生成物が名前を登録する要がある）。
- 代償: 委譲の `entry` は、Robustive-ts に無いメソッドのまま。名前が無いときの返り方が、2 通りある（空と、失敗の結果）。
- **測っていないもの**: HTTP の層で、空と `NoSuchScene` の 2 つを 404 に揃える書き方が、手間にならないか（利用側の見本には、HTTP の層が無い）。
- 覆す条件: 生成の道具が、生の値から record を作る変換を作れるようになり、委譲の入口を無くせるとき。

### D-14: `usecaseFrom` に、委譲を作るもの（`DelegateProvider`）を渡せる（D-20 で取り消し）

- 日付: 2026-12-16
- 決定: `DelegateProvider`（`ScenarioDelegate<?, ?> delegateFor(String domain, String usecase)`）を足し、`Robustive#usecaseFrom` に、6 つめの引数で受ける口を足す（5 つの引数の口は残す）。名前が登録にあるときだけ、1 回呼び、返った委譲を `set` する。型の守りは、生成物の `Delegates`（ユースケースごとのフィールドが `Supplier<ScenarioDelegate<S, D>>` の record。`DelegateProvider` を実装する）が受け持つ。
- 理由: Robustive-ts 1.3.0 が、`usecaseFrom` に `delegateProvider` を足した。名前から作った `Usecase<?, ?>` に、型の付いた委譲を渡す道が、`Requirements`（配線のときに登録）しか無かった。要求ごとの値を、委譲のコンストラクタで渡せるようにする。
- 却下した案: ライブラリの型だけ（取り違えが、流したときにしか分からない）。フィールドを委譲そのものにする（要求のたびに、全部のユースケースの委譲を作る）。`delegateFor` を型の引数つきのメソッドにする（ラムダで書けず、未検査のキャストが、渡す側に出る）。
- 代償: ライブラリの口は、型を確かめない（生成物を通さずに、ラムダで渡すと、取り違えは実行時に分かる）。生成の道具が作るものが、1 つ増える。
- **測っていないもの**: robustive-harness-ts が `Delegates` を作りやすいか。ユースケースが多いとき（数十）に、`new R.Delegates(…)` の引数の並びが、書きやすいか。
- 覆す条件: 要求ごとの委譲が要らないと分かったとき（`Requirements` だけで足りる）。

### D-15: 雛形の `Requirements` と `Delegates` は、ドメインごとに入れ子。場所の文字は、ライブラリの形

- 日付: 2026-12-16
- 決定: robustive-harness-ts の返事（[handoff/from-robustive-harness-ts-scaffold-shape.md](./handoff/from-robustive-harness-ts-scaffold-shape.md)）のとおり。(1) 生成物の `R.Requirements` と `R.Delegates` は、ドメインごとに入れ子の record（`new R.Delegates(new R.Delegates.Messaging(() -> …))`、`R.Requirements.plain().withMessaging(m -> m.withListConversations(…))`）。`delegateFor` は、ドメイン → ユースケースの、入れ子の `switch`。(2) 「まだ書いていない」の印の場所の文字は、ライブラリの形（`Usecase.pathOf`／`entryPathOf` の出力）。(3) 枠は、アクターを、ライブラリの `Actor` で受ける（型の引数にしない）。こちらの見本（`examples/consumer`、試験の `sample/`）を、この形に揃える。ライブラリの公開の型は、変わらない。
- 理由: (1) と (2) は、robustive-harness-ts の側で、ユーザーが決めた。`R` の呼び方、Robustive-ts の `requirements` と、同じ並びになる。(3) は、先方の案で、今のライブラリの形のまま。
- 却下した案: 平らな record（フィールドの名前が `<ドメイン>_<ユースケース>`。ユースケースが多いと、引数が長く並ぶ）。指示書の場所の文字の形（`ドメイン.ユースケース/シーン`。ライブラリが作る形と、2 つになる）。
- 代償: `new R.Delegates(…)` の書き方が、1 段、深くなる。
- **測っていないもの**: 先方は、`javac` を直に流して確かめた（Gradle、座標での依存、`includeBuild` は、試していない）。`Usecase.pathOf` の出力と、雛形の印の文字を、1 つずつ照らすことは、していない。こちらの見本は、本物の雛形に揃えて手で書いたもので、道具の出力そのものではない。
- 覆す条件: robustive-harness-ts が、雛形の形を変えたとき。

### D-16: アクターの型引数は、足さない（試作からの提案 1 を見送る）

- 日付: 2026-12-16
- 決定: `ScenarioDelegate<S, D>`、`Usecase<S, D>` に、アクターの型引数を足さない。アクターは、ライブラリの `Actor` で受け、プロダクトのアクターの型には、枠（生成物）か、手で書く側が見分ける。
- 理由: 名前から作る口（`usecaseFrom`）が返す `Usecase` では、アクターの型が `?` になり、`interactedBy` に何も渡せなくなる。試作の製品のコードが通る道（HTTP の層）では、守りが増えない。本物の雛形は、`Actor` のまま受ける形で、もう作られている（D-15）。Robustive-ts も、アクターの型をクラスに持たせていない。
- 却下した案: 型引数 `A extends Actor` を足す（[handoff/from-robustive-java-poc-proposals.md](./handoff/from-robustive-java-poc-proposals.md) の提案 1。コースの型から流す道では、違うアクターがコンパイルで落ちるが、公開の型のほぼ全部と、雛形との約束が変わる）。
- 代償: 枠を持たない利用者は、振る舞いごとに `instanceof` を書く。違うアクターを渡した誤りは、流したときに分かる。
- **測っていないもの**: なし。
- 覆す条件: 枠を使わずに、手で委譲を書く利用者が出て、アクターの取り違えが、実際に起きたとき。

### D-17: `UsecaseFactory#usecaseFrom(course, sceneName, raw)` を公開にする（試作からの提案 2）

- 日付: 2026-12-16
- 決定: `Robustive.UsecaseFactory<S, D>` に、公開の `Usecase<S, D> usecaseFrom(String course, String sceneName, RawValues raw)` を置く（今の、パッケージの中だけの `fromEntry` を、公開にして、名前を変える）。動きは、`Robustive#usecaseFrom` で作った `Usecase` と同じ（入口から始める。コースとシーンの名前は、作るときには確かめず、流したときの失敗 `NoSuchScene` になる。D-13）。`Robustive#usecaseFrom`（名前が全部、文字の口）は、残す。
- 理由: ユースケースが、コンパイルのときに決まっている所（`register` の結果を持つ所）で、入口から流すと、型（`S`、`D`）が残る。試作の試験の道具の、未検査のキャストが消える。生成物の `R` が、ドメインとユースケースの名前で振り分けたあと、型の付いたまま、委譲を `set` できる（ライブラリの中の未検査のキャストを通らず、指示の型 `D` が、全部のユースケースで同じなら、振り分けの外まで残る）。名前は、ユーザーが決めた（`Robustive#usecaseFrom` と揃える）。
- 却下した案: 名前を `startingFromEntry`（`startingWith` と対になるが、`usecaseFrom` と揃わない）。`Robustive#usecaseFrom` に、型の引数を付ける（呼ぶ側が型を言い張るだけで、守りが増えない）。`Class` の印を渡して、実行時に確かめる（`register` のシグネチャが変わる）。見送る。
- 代償: 公開のメソッドが 1 つ増える。今の雛形のコースの型は、`UsecaseFactory` を `private` で持つので、`R.ドメイン.ユースケース` からは、呼べない（雛形の側の直しが要る）。
- **測っていないもの**: 生成物の `R` に、型の付いた振り分けを作る形が、robustive-harness-ts の道具で、作りやすいか。（ユーザーが、生成すると決めて、頼んだ: [handoff/to-robustive-harness-ts-typed-usecase-from.md](./handoff/to-robustive-harness-ts-typed-usecase-from.md)）
- 覆す条件: なし（足すだけ）。

### D-18: 委譲を包む土台のクラス `ScenarioDelegateWrapper` を足す（試作からの提案 3）

- 日付: 2026-12-16
- 決定: 公開の `abstract class ScenarioDelegateWrapper<S extends Scene, D> implements ScenarioDelegate<S, D>` を足す。コンストラクタ（`protected`）で、中の委譲を受け（null は断る）、`next`、`entry`、`authorize`、`complete` の 4 つを、そのまま中へ回す。利用側は、継いで、足したい所だけ上書きする（`super.…` を呼んでから、足す）。`ScenarioDelegate` にメソッドを足すときは、同じコミットで、このクラスにも、中へ回す実装を足す（試験で、漏れを落とす）。見本（`examples/consumer`）に、後始末を付ける書き方を、1 つ置く（D-19 のあとは、`R.Delegates` の `Supplier` を、ユースケースごとに包む形。`DelegateProvider` を包む形は、ライブラリの口に、手で書いた `DelegateProvider` を渡すときだけ）。
- 理由: `ScenarioDelegate` の `entry`、`authorize`、`complete` には、既定の実装がある。包む委譲を手で書いて、回し忘れても、コンパイルが通り、既定の動きにすり替わる（`authorize` を忘れると、権限の確かめが、いつも「よい」になる）。あとで、ライブラリが既定のメソッドを足したときも、利用側の包む委譲は、回し忘れた形になる。土台をライブラリが持てば、どちらも起きない。名前は、ユーザーが決めた。
- 却下した案: 名前を `ForwardingScenarioDelegate`（Java の慣習の呼び名だが、Robustive-ts では通じにくい）。見本だけ置く（回し忘れの穴は、残る）。見送る。
- 代償: 公開の型が 1 つ増える。Robustive-ts にも、同じ名前の型が入った（提案: [handoff/to-robustive-ts-delegate-wrapper.md](./handoff/to-robustive-ts-delegate-wrapper.md)、返事: [handoff/from-robustive-ts-scenario-delegate-wrapper.md](./handoff/from-robustive-ts-scenario-delegate-wrapper.md)。1.4.0 で公開した。回すメソッドは、`entry` が無いので 3 つ）。
- **測っていないもの**: なし。
- 覆す条件: なし（足すだけ）。

### D-19: 雛形の `R` が、型の付いた `usecaseFrom` を持つ。`R.Delegates` は、`DelegateProvider` を実装しない

- 日付: 2026-12-16
- 決定: robustive-harness-ts の返事（[handoff/from-robustive-harness-ts-typed-usecase-from.md](./handoff/from-robustive-harness-ts-typed-usecase-from.md)）のとおり。(1) 生成物の `R` が、`usecaseFrom(domain, usecase, course, sceneName, raw, R.Delegates)` を持つ（`Optional<Usecase<?, ResponseDirective>>` を返す。中は、ドメイン → ユースケースの `switch` で、`UsecaseFactory#usecaseFrom` を呼び、型の付いたまま `set` する）。(2) `R.Delegates` は、ただの record で、`DelegateProvider` を実装しない（`delegateFor` は無い）。こちらの見本を、この形に揃える。ライブラリの公開の型は、変わらない。`Robustive#usecaseFrom(…, DelegateProvider)` は、生成物を通さずに、名前だけで流すときの口として、残す（D-14 の「型の守りは、生成物の `Delegates` が受け持つ」は、「生成物の `R` の `usecaseFrom` が受け持つ」に変わる）。
- 理由: (1) は、こちらが頼み（D-17）、(2) は、robustive-harness-ts の側で、ユーザーが決めた（残すと、`delegateFor` が呼ばれるのは、型をわざと広げたときだけになり、黙って型の無い口が選ばれる道が残る。振り分けの表も 2 つになる）。
- 却下した案: `R.Delegates` が `DelegateProvider` も実装する（こちらの案だった。どちらの口でも使えるが、上の理由で、先方が外した）。
- 代償: 生成物の `R.Delegates` を、`DelegateProvider` を受ける所（ライブラリの口、`DelegateProvider` を包む書き方）に、渡せない。全部のユースケースの委譲を、1 か所で包むには、`Supplier` を 1 つずつ包むか、手で書いた `DelegateProvider` と、ライブラリの口（型の無い道）を使う。
- **測っていないもの**: 試作の完了のログ（`DelegateProvider` を包んでいる）を、この形で、どう書くのがよいか。
- 覆す条件: robustive-harness-ts が、雛形の形を変えたとき。

### D-20: ライブラリの、名前から引く口（`Robustive#usecaseFrom` の 2 つ）と `DelegateProvider` を消す

- 日付: 2026-12-17
- 決定: `Robustive#usecaseFrom(domain, usecase, course, sceneName, raw)`、`Robustive#usecaseFrom(…, DelegateProvider)`、型 `DelegateProvider` を、消す（D-13、D-14 を取り消す）。名前（文字）からユースケースを引くのは、生成物の `R` の `usecaseFrom(domain, usecase, course, sceneName, raw, R.Delegates)`（D-19）が受け持つ。ライブラリに残る、生の値から作る口は、`UsecaseFactory#usecaseFrom(course, sceneName, raw)`（D-17）だけ。`register`、`domains()`、`usecasesOf(domain)`、二重登録の検査は、そのまま。
- 理由: 型の残る道（D-17、D-19）ができたので、型の消える道を残す理由が無い。委譲なしの口は、戻りが `Usecase<?, ?>` で `set` を書けず、使い道がほぼ無かった。`DelegateProvider` つきの口は、中で未検査のキャストをしていた（これで、本体から未検査のキャストが無くなる）。同じ名前の口が 2 つ並ぶ紛らわしさ（素の `null` で、どちらか決まらない）も消える。まだ公開していないので、今が、いちばん安い。
- 却下した案: 残す（Robustive-ts と揃ったまま、手で書いた `DelegateProvider` で 1 か所で包める。ただ、型の消える道が楽なので、そちらに流れる）。
- 代償: Robustive-ts との食い違いが、1 つ増える（r-ts には `usecaseFrom` と `DelegateProvider` がある。[specifications/robustive-flow.md](./specifications/robustive-flow.md) の 5 節）。生成物の `R` を使わないプロダクトは、`switch` を自分で書く。「全部のユースケースの委譲を、1 か所で包む」手段は、ライブラリには無い（`Supplier` を 1 つずつ `ScenarioDelegateWrapper` で包むか、`interactedBy` の戻りの結果を、呼んだ所で扱う）。試作は、5 か所を書き換える。
- **測っていないもの**: こちらでは、試作の試験を流していない。試作のセッションの知らせ（2026-12-17）では、5 か所を書き換え（試作の `e29e9ab`）、こちらの `40f33df` を composite build で読んで、試作の検査が通り、完了のログは `interactedBy` の戻りで、期待を変えずに通った、とのこと（こちらは、試作のコードに `DelegateProvider` が 0 件で、書き換えた形になっていることだけを、読んで確かめた）。
- 覆す条件: 「1 か所で、型の付いたまま、全部の委譲を包む」が、実際に要ると分かったとき（そのときは、口を戻すのではなく、`DelegateWrapping`（型の引数つきの `wrap`）と、生成物の `R.Delegates#wrappedBy` を足す。足すだけなので、あとからでも壊さない）。

### D-21: 権限まわりを、Robustive-ts 1.5.0 に合わせる（形は、robustive-harness-ts と詰めてから）

- 日付: 2026-12-18
- 決定: Robustive-ts 1.5.0（先方のブランチ `feature/authorizations`。初めに読んだのは `4544185`、次に `614cbe8`。2026-12-23 に npm に公開された。タグ `v1.5.0`、master の `47c1495`。先方の SPEC D-22〜D-24、D-26、D-27）の権限まわりに、Java も合わせる。合わせるもの: (1) `authorize` に、始めようとしたコースとシーンの名前を渡す。(2) 権限が無いときの行き先（goal）を、委譲が作れる（`unauthorized`）。作れば、成功の結果（印つき）で終え、`complete` を呼ぶ。作らなければ、今と同じ `Failure(NotAuthorized)`。**実装は、まだしない。** 形（5 節の 8〜11）を、robustive-harness-ts と詰めてから、雛形の作り直し（権限の表）と同じ回に、1 回で行う。それまで、今のコードは、動いたまま。
- 理由: 同じ定義から、TS のプロダクトは検査が通り、Java は「コードが進まない」になる（robustive-harness-ts の指摘）。`authorize` の引数が変わると、雛形の枠と試作が、同時に直すまでコンパイルできないので、ばらばらに入れない。
- 却下した案: 今すぐ実装する（TS の側が、Inspector と robustive-harness-ts の試しの途中で、形が変わると、やり直しになる）。合わせない（食い違いが増える）。
- 代償: Java の公開（M2）が、その分うしろに下がる。
- **測っていないもの**: Robustive-ts 1.5.0 のコードを、当てて流していない（読んだのは、proposal と、`src/usecase.ts`、`src/actor.ts` の該当の行）。robustive-harness-ts の検査が、入口から拒否されたときの並び `[goal]` で通せるか。
- 覆す条件: Robustive-ts が、1.5.0 のあとの版で、権限まわりの形を変えたとき（合わせる先を、読み直す）。1.5.0 は、公開された。`614cbe8` から公開の版までの `src` の差分は、読んだ: こちらが頼んだ 2 つ（D-46、D-47 に当たる）、型 `EntriesOf` の公開、シーンを作る関数の戻りの型を狭めたこと。権限まわりの動きは、変わっていない。

### D-22: 権限の表と `kind` は、生成物が持つ。`register` に、確かめる関数を渡し、ライブラリが AND を取る

- 日付: 2026-12-18
- 決定: ライブラリは、アクターの `kind` も、表の形も、知らない。生成物（雛形）が、`kind`（enum）と、表（種別 → コースごとの、入口のシーン）を持ち、ユースケースを `register` するときに、「このアクターが、このコースのこのシーンから、始めてよいか」を確かめる関数を渡す。ライブラリは、流す頭で、その関数と、委譲の `authorize` の両方を呼び、AND を取る（委譲は、表の拒否を、覆せない）。関数の型は `Authorizer`、メソッドは `boolean canAuthorize(Actor actor, String course, String sceneName)`（ユーザーが決めた）。`register` は、4 引数（`register(domain, usecase, scenarioFactory, authorizer)`）だけにし、3 引数の形は消す（ユーザーが決めた、2026-12-19。書き忘れを、コンパイルで止める。Robustive-ts が、表を必須にしたのと同じ。だれでも通すときは、`(actor, course, sceneName) -> true` と書く。「だれでも通す」の定数は、置かない。要ると分かったら、足す）。**実装は、まだしない**（D-21）。
- 理由: `Usecase` は、必ず `register` の結果から作られるので、どの道（`R.…シーン(値)`、`R` の `usecaseFrom`、`UsecaseFactory` を直に）で流しても、表が効く。`kind` を enum のままにできる。
- 却下した案: (i) ライブラリの `Actor` に `String kind()` を足し、`register` に表を渡す（Robustive-ts と同じ作り。`kind` が文字になり、表の形が、公開の型になる）。(ii) 生成物の `R` が、委譲を、表を引く包みでくるむ（足すものは最小。`R` の `usecaseFrom` を通らない道には、表が効かない）。
- 代償: 公開の型が 1 つ増える（Robustive-ts には無い型）。`register` の引数が増え、雛形の `R` が変わる。
- **測っていないもの**: この形を、コンパイルも、実行もしていない。robustive-harness-ts には、この案を、まだ見せていない（先方に見せたのは、(i) と (ii)）。
- 追記（2026-12-18）: Robustive-ts が、開始のルールを変えた（先方の `614cbe8`。開始のシーンは、その `kind` が必ず挙げていること。途中で着いたシーンは、`kind` の鍵があるかだけ）。Java は、ルールが生成物の関数の中にあり、ライブラリが関数を呼ぶのは、流す頭の 1 回（始めのシーンの名前で）だけなので、ライブラリの形は、変わらない。表に、フロントが始めるシーンも入るので、雛形の枠の `entry` が知る「外から受けるシーン」の一覧とは、別のものになる。
- 覆す条件: robustive-harness-ts の側で、関数を生成物として作れない事情が出たとき。

### D-23: `Actor#isAuthorizedTo` を消す

- 日付: 2026-12-19
- 決定: `Actor#isAuthorizedTo(String domain, String usecase)` を消す。`Actor` は、印だけの interface になる。権限を確かめる口は、`Authorizer`（D-22）と、委譲の `authorize` の 2 つ。**実装は、まだしない**（D-21。ほかの変更と、同じ回に入れる）。
- 理由: Robustive-ts 1.5.0 が消した。役目は、`Authorizer` に移る。残すと、既定が `true` で、ライブラリは呼ばず、だれが呼ぶかも決まっていない口が残る。
- 却下した案: 残す（今のコードが、そのまま動く。権限を確かめる口が、3 つ並ぶ）。
- 代償: 試作の手書きのアクターと、雛形の枠・`FrontendOnlyDelegate`（どちらも、今これを呼んでいる）を、直す要がある。robustive-harness-ts は、「消して困らない」と返事した。生成物は、アクターから種別を取る口を、プロダクトのアクターの型に、約束として置くことになる。
- **測っていないもの**: 試作と雛形の側の、直しの量。
- 覆す条件: なし（足し直すのは、壊さない）。

### D-24: `entry` の引数の順を変える（アクターを先に）（D-26 で置き換え）

- 日付: 2026-12-19
- 決定: `ScenarioDelegate#entry(Actor actor, String course, String sceneName, RawValues raw, Scenario<S, D> scenario)`、`Scenario#entry(Actor actor, String course, String sceneName, RawValues raw)` にする（今は、`actor` が `raw` のあと）。`ScenarioDelegateWrapper#entry` も同じ。**実装は、まだしない**（D-21。ほかの変更と、同じ回に入れる）。
- 理由: `authorize(actor, domain, usecase, course, sceneName)` と `unauthorized(actor, course, sceneName, scenario)` を、Robustive-ts と同じ順（アクターが先、シナリオが最後）にしたので、Java だけの `entry` も、同じ並びに揃える（ユーザーの案）。
- 却下した案: 今のまま（`entry` だけ、アクターの位置が違う）。
- 代償: 雛形の枠（`entry` を実装している）と、試作と、包む委譲を、直す要がある。`authorize` の引数が変わる回に、どのみち直すので、同じ回に入れる。`next(to, actor, scenario)` は、Robustive-ts と同じ順のままで、アクターは 2 つめ（変えない）。
- **測っていないもの**: なし。
- 覆す条件: なし。

### D-25: 権限まわりの形（`entry` を先に呼び、拒否されたら `[X, goal]`。`entry` の失敗は、そのまま返す）

- 日付: 2026-12-19
- 決定: D-21〜D-24 をまとめた、公開の形と、流す頭の順。**実装は、まだしない**（D-21。robustive-harness-ts と、入れる時を合わせる）。

  ```java
  @FunctionalInterface
  public interface Authorizer { boolean canAuthorize(Actor actor, String course, String sceneName); }   // D-22

  public interface Actor { Enum<?> kind(); }                                                            // D-23、D-28

  // Robustive（3 引数の register は、消す。D-22）
  protected final <S extends Scene, D> UsecaseFactory<S, D> register(
      String domain, String usecase, ScenarioFactory<S, D> scenarioFactory, Authorizer authorizer);

  // ScenarioDelegate<S, D>（ScenarioDelegateWrapper と Scenario にも、同じ口）
  Context<S, D> next(Context<S, D> to, Actor actor, Scenario<S, D> scenario);                                          // 変えない
  default Context<S, D> validateEntry(Actor actor, String course, String sceneName, RawValues raw, Scenario<S, D> scenario);   // D-26、D-27
  default boolean authorize(Actor actor, String domain, String usecase, String course, String sceneName);              // 既定は true
  default Context<S, D> unauthorized(Actor actor, String course, String sceneName, Scenario<S, D> scenario);           // 既定は null
  default void complete(InteractResult<S, D> result);                                                                  // 変えない

  // InteractResult.Success<S, D>
  boolean unauthorized();   // 拒否されて、goal で終えたとき true
  ```

  流す頭の順:
  1. 始めのシーン X を決める。シーンから始めたときは、そのシーン。入口から始めたときは、委譲の `validateEntry` を呼ぶ（**権限の確かめより先**。D-26）。終わりのシーンが返ったら、権限を確かめずに、ふつうの成功で終える。失敗したら（知らない名前、値が壊れている、投げた）、権限を確かめずに、その失敗（`Failure`。今と同じ種類）を返す。
  2. `authorizer.canAuthorize(actor, course, sceneName)` と、`authorize(actor, domain, usecase, course, sceneName)` の AND（先が false なら、あとは呼ばない）。
  3. 通れば、X から、今までどおり進む。
  4. 通らなければ、`unauthorized(actor, course, sceneName, scenario)` を呼ぶ。goal（コースが goals のシーン）を返したら、`Success`（`unauthorized() == true`）で、通った並びは `[X, goal]`。null か、goal でないものなら、`Failure(NotAuthorized)`。
  5. どの場合も、`complete` は、ちょうど 1 回。
- 理由: 通った並びを、Robustive-ts 1.5.0 と同じ `[始めようとしたシーン, goal]` にする（ユーザーが決めた）。Java は、値を確かめる前にシーンの record を作れないので、`entry` を、権限の確かめより先に呼ぶ。`entry` の失敗は、そのまま返す（ユーザーが決めた。仕組みが単純）。
- 却下した案: 並びは `[goal]` だけ（権限の無い相手の値に触らないが、TS と並びが揃わない）。`entry` が失敗しても、権限の答えを先にする（「拒否が先」を保てるが、仕組みが込み入る）。
- 代償: (1) 権限の無い相手にも、`entry`（値の確かめと、手で書いた入口の処理）が走る。(2) 権限の無い相手にも、名前の有無と、値の形が合っているかが、答えから分かる。(3) **今の動きから変わる**: 今は、権限の無い相手には、名前や値に関わらず、拒否（`NotAuthorized`）が先。これからは、知らない名前は `NoSuchScene`、壊れた値は値の失敗が先。雛形の `FrontendOnlyDelegate`（`entry` を書かない）は、権限の無い相手にも `NoSuchScene` になる。(4) 値が壊れているとき、Robustive-ts は `[X, goal]`（値を確かめない）、Java は値の失敗。
- こちらで決めた細かい所（公開でない）: 2 と 4 に渡す名前は、入口から始めたときは、外から来たコースとシーンの名前（`entry` が返したシーンの名前ではない）。`Failure(NotAuthorized)` のときの通った並びは、`[X]`（今は、空）。始めようとした名前は、結果には足さない（X が並びに入る。`Usecase#course()`／`scene()` でも読める）。`unauthorized` が投げたときは、`next` や `entry` が投げたときと同じ扱い（`NotImplementedYet` なら `Failure(NotImplementedYet)`、ほかは `Failure(BehaviorThrew)` など。骨組みの、まだ書いていない行き先が、印で分かる）。goal かどうかは、返ったシーンのコースが goals か、で見る（指示が付いているだけでは、goal としない）。`unauthorized` には、`next` と同じく `throws Exception` が付く。`Authorizer` が投げたときは、`Failure(BehaviorThrew)`。`unauthorized` の呼び出しは、上限の回数に数えない（数えるのは、入口の 1 歩と、`next`）。
- **測っていないもの**: この形を、コンパイルも、実行もしていない。試作の、TypeScript と Java を比べる試験が、「拒否が先」の順を見ているか。
- 覆す条件: 権限の無い相手に `entry` が走ることが、利用側で困ると分かったとき（「権限の答えを先にする」案に戻す。公開の型は、変わらない）。

### D-26: 委譲の `entry` を `validateEntry` に変え、アクターを渡さない（D-24 を置き換える）（「アクターを渡さない」は、D-27 で取り消し。名前と、終わりのシーンの扱いは、生きている）

- 日付: 2026-12-19
- 決定: `ScenarioDelegate#entry` を、`validateEntry(String course, String sceneName, RawValues raw, Scenario<S, D> scenario)` にする。`Scenario` は `validateEntry(course, sceneName, raw)`、`ScenarioDelegateWrapper` も同じ。**アクターは、渡さない。** 役目は、外から来た生の値を確かめて、始めのシーンを作ることだけ。権限と、アクターごとの処理は、ここでは書けない（アクターが要る処理は、次のシーンの `next(to, actor, scenario)` で書く）。順は、`validateEntry` → 権限の確かめ（D-25 のまま）。`validateEntry` が、終わりのシーン（ゴール、または指示つき）を返したら、権限を確かめずに、ふつうの成功として終える（`unauthorized() == false`。並びは、そのシーンだけ）。シーンから始めたとき（`R.…シーン(値)`）は、始めのシーンが終わりのシーンでも、権限を確かめる（プロダクトが、アクターを見て作ったシーンでありうるため）。実装は、ブランチ `feature/authorization`。
- 理由: 入口は、Java だけのもので、型の付いた record に、確かめていない値を入れられないから在る（ユーザーの整理）。役目を、値の確かめだけに絞れば、だれが来ても、値が正しければ X を作れる。入口がアクターを見て、ゴールを返す書き方（権限の無い相手には X を作れず、並びが `[ゴール, ゴール]` になった）が、書けなくなる。入口が返すゴールは、値の理由のものだけになり、アクターによらず同じ答えなので、権限を確かめずに返してよい。名前も、役目を表すものにした（ユーザーの案）。
- 却下した案: アクターを渡したまま、規約で「権限を見ない」と書く（縛れない）。入口がゴールを返したときに、権限を確かめて印を付ける／`unauthorized` に訊き直す（入口がアクターを見られなければ、要らない）。
- 代償: 雛形の枠（`entry` を実装し、手で書く入口のメソッドにアクターを渡している）と、試作（入口が、初めにアクターの種別を見ている）を、直す要がある。アクターから取る値（会員の id など）を、入口のシーンの record に持たせられない（次のシーンの処理で、アクターから取る）。入口が、値を使って DB を引くことは、ライブラリでは止められない（雛形の規約で書く）。
- **測っていないもの**: 雛形と試作の入口で、アクターから取った値を、入口のシーンに入れている所の数。
- 覆す条件: 入口のシーンを作るのに、アクターの値が、どうしても要る場面が出たとき。

### D-27: `validateEntry` に、アクターを渡す（D-26 の「渡さない」を取り消す）

- 日付: 2026-12-19
- 決定: `ScenarioDelegate#validateEntry(Actor actor, String course, String sceneName, RawValues raw, Scenario<S, D> scenario)`、`Scenario#validateEntry(Actor actor, String course, String sceneName, RawValues raw)`。`ScenarioDelegateWrapper` も同じ。順と、終わりのシーンの扱いは、D-26 のまま: 入口から始めたときは、**`validateEntry` を、権限の確かめより先に呼ぶ**。終わりのシーン（ゴールか、指示つき）が返ったら、権限を確かめずに、ふつうの成功で終える（`unauthorized() == false`。並びは、そのシーンだけ。捨てない。`unauthorized` に訊き直さない）。終わりでないシーン X が返ったら、権限（`Authorizer` と `authorize` の AND）を確かめ、無ければ `unauthorized` に訊く（goal なら `[X, goal]` と印、無ければ `Failure(NotAuthorized)`）。`validateEntry` が失敗したら（投げた、知らない名前）、権限を確かめずに、その失敗を返す。
- 理由: 試作の 17 の入口のうち 7 つは、入口のシーンそのものが、定義（TS の Scenes）の上で、名義（`accountId`）を持ち、入口が、アクターから足している（「名義は、本文から取らない」）。TS のプロダクト（prototype-boilerplate の 1.5.0 用のブランチ）も、同じ書き方（robustive-harness-ts が読んだ）。アクターが渡らないと、そのシーンを作れず、Java のために、定義を変えさせることになる。行き先を書く所は、2 つに分かれる: 入口（X を作れないとき。サインインしていない、値が正しくない）と、`unauthorized`（X は作れたが、表が許していないとき）。
- 却下した案: アクターを渡さない（D-26。定義 7 つと、TS のバックエンドの直しが要る。道具は、どの値がアクターから決まるかを、確かめられない）。権限を先にして、入口は、権限のある相手だけに呼ぶ（拒否のときの並びが `[Y]` だけになる）。権限の無い相手には、入口のゴールを捨てて、`unauthorized` に訊き直す（仕組みが込み入る。行き先を、同じものを 2 か所に書く）。
- 代償: (1) 入口が返した「サインインを求める」などには、権限で断った印が付かない（印を見る所は、「入口の断り」と「`unauthorized` の断り」を、読み分ける）。(2) 入口が、アクターを見ずにゴールを返すと、表を通らずに、そのゴールが、だれにでも返る（データを載せたゴールを返す書き方をすると、漏れる。ライブラリでは止められない。雛形の規約に書く）。(3) 入口は、だれに対しても走る（表が許していない相手にも、値の誤りが先に返る。副作用を書かない、を規約に書く）。(4) 表と入口の食い違い（表が許す種別を、入口が扱っていない）は、ライブラリも道具も見つけられない。
- **測っていないもの**: 試作と雛形を、この形で組み立てて流すこと。
- 覆す条件: (2) の漏れが、実際のプロダクトで起きたとき（権限を先にする案に戻す）。
- 追記（2026-12-21）: 雛形の規約が、「入口の責務は、来た値の形のチェックだけ。アクターを見ない。名義は、同じ名前のシーンの本体が、アクターから取る」に改まった（robustive-harness-ts のユーザーの決定。`docs/handoff/to-robustive-harness-ts-restructure.md` の 20 節）。上の理由（名義を、入口がアクターから足す）は、雛形の規約では、使わなくなった。**シグネチャと順は、変えない**: 雛形の `<Usecase>Delegate` が、`validateEntry` でも、アクターから手で書くクラスを引くので、アクターは要る。代償の (2)（入口が、表を通らずにゴールを返す）は、入口が返すゴールが「形が悪いとき」だけになるので、軽くなる。

### D-28: `Actor` に `Enum<?> kind()` を足す

- 日付: 2026-12-19
- 決定: `public interface Actor { Enum<?> kind(); }`。プロダクトのアクターは、戻りの型を狭めて書ける（`@Override public ActorKind kind()`）。ライブラリは、どの enum かを知らず、`kind` を、自分では使わない（表を引くのは、生成物の `Authorizer`。D-22 のまま）。
- 理由: 生成物の `Authorizer` が、ライブラリの `Actor` から、種別を取る口になる（雛形が、プロダクトのアクターの型に、別の約束を置かずに済む。robustive-harness-ts の返事）。enum のままなので、生成物が `switch` で、種別の漏れを、コンパイルに言わせられる。Robustive-ts 1.5.0 の `IActor.kind` と、名前が揃う。
- 却下した案: `String kind()`（Robustive-ts と同じ型。打ち間違いを、型で止められない）。`Actor<K extends Enum<K>>`（型の引数が、`ScenarioDelegate` などに広がる。D-16 で見送ったのと、同じ種類）。足さない（種別を取る口を、雛形が、別に約束として置く）。
- 代償: `Actor` を実装する全部（試験の仮のアクターも）が、種別を返すことになる。`Actor` として受けた所では、キャストか `instanceof` が 1 回要る。Robustive-ts の `kind`（文字）とは、型が違う。
- **測っていないもの**: robustive-harness-ts の側の、生成物の形（先方のユーザーの決めは、まだ、と聞いた）。
- 覆す条件: なし。

### D-29: シーンの印の名前を、`Scene` → `Scenes` に変える

- 日付: 2026-12-20
- 決定: ライブラリの印 `Scene` を `Scenes` に変える（コースの印は `Scenes.Basic`、`Scenes.Alternative`、`Scenes.Goal`。`Scenes.nameOf(…)`、`Scenes.courseOf(…)`。型引数は `S extends Scenes`）。仕組みは、変えない。1 つのシーンを指す名前（`Context#scene()`、`SceneNotFound`、`NoSuchScene`、引数の `sceneName`）は、そのまま。
- 理由: ユースケースの型（`sealed interface AssignPredictions`）は、TS で言う Union Type（`Basics | Alternatives | Goals`）で、「シーンの、どれか」。それが `Scene` を継ぎ、コースも `Scene.Basic` を継ぐと、シーンの中にシーンがあるように読める。Robustive-ts の型 `Scenes`（`{ basics, alternatives, goals }` の形。プロダクトは、`Scenes<D, U>` のような別名で引く）と、名前が揃う。
- 却下した案: 今のまま（`Scene`）。まとまりを `Scenario`、葉を `Scene` と分ける（`Scenario` は、振る舞いを持つクラスの名前で、使っている。record は、まとまりの印の一種に必ずなるので、葉の印は、型の検査に何も足さない）。
- 代償: 公開の型の名前（雛形との約束）が変わる。雛形の生成物と、試作の `Scene` を、全部直す。
- **測っていないもの**: 雛形と試作の、直す量。
- 覆す条件: なし。

### D-30: 設計の軸: Robustive-ts でできることを実現し、形は、Java で単純にできる所は単純にする

- 日付: 2026-12-20
- 決定: 揃えるのは、Robustive-ts で**できること**。型の名前、道のたどり方、部品の分け方（**形**）は、Java なら（Swift の版のように）単純にできる所は、単純にする。案を比べるときは、「できることが、漏れなくできるか」で確かめ、形は、部品の少ないほうを取る。
- 理由: Java には、型の計算が無い。Robustive-ts の形（`new Robustive(requirements)` → `R`）を写すと、生成物（`R` のインスタンス、`Requirements`、コースの型）が増えて、込み入る。
- 却下した案: 形まで、Robustive-ts に揃える（それまでの方針）。
- 代償: Robustive-ts と、見た目が離れる。TS と Java の両方を書く人は、2 つの書き方を覚える。
- **測っていないもの**: Robustive-ts でできることの一覧（まだ、突き合わせていない）。
- 覆す条件: なし。

### D-31: 振る舞いの渡し方を、`set(delegate)` だけにする（D-12 の「両方」のうち、`Scenario` を継ぐ形をやめる）

- 日付: 2026-12-20
- 決定: 振る舞いは、委譲（`ScenarioDelegate`）に書き、`Usecase#set(delegate)` で渡す。`Scenario` を継いだクラスに書く形（`Requirements`、`ScenarioFactory` で差し替える）は、やめる。**実装は、未決 14（組み直し）と一緒に。それまで、今の型は残す。**
- 理由: prototype-boilerplate では、`Scenario` を継いだクラスは、シーンの定義と権限の表を持つだけで、`next` を上書きしている所が無い（0）。渡し方が 1 つになり、`Requirements` と `ScenarioFactory` が要らなくなる。
- 却下した案: 両方残す（D-12）。
- 代償: Robustive-ts でできること（C2）を、1 つ落とす。
- **測っていないもの**: inspector での使われ方（数えきれていない）。
- 覆す条件: `Scenario` を継いだクラスに振る舞いを書いているプロダクトが、Java に移るとき。

### D-32: `progress`、`currentContext`、`canAccessPage` を足す（Robustive-ts でできることを、漏らさない）

- 日付: 2026-12-20
- 決定: Robustive-ts にあって Java に無い、次の 3 つを足す。(1) `Usecase` の、1 歩だけ進める口（Robustive-ts の `progress(actor)`）。(2) `Usecase` の、今のコンテキストを読む口（`currentContext`）。(3) `Actor` の、ページを見てよいかを答える、任意の口（`canAccessPage(pageId)`）。**名前とシグネチャは、未決 15、16。決まるまで、実装しない。**
- 理由: D-30（Robustive-ts でできることを実現する）。ユーザーの決定。
- 却下した案: 足さない（どちらのプロダクトでも、`progress` は使われていない。`canAccessPage` は、フロントの画面の話）。
- 代償: `Usecase` が、今のコンテキストを覚える。`Actor` のメソッドが増える。
- **測っていないもの**: Java での使い道（まだ、使う側が無い）。
- 覆す条件: なし。

### D-33: 生成物と公開の型を、組み直す（`R` のインスタンスを無くし、ユースケースごとの 1 ファイルにまとめる）

- 日付: 2026-12-20
- 決定: 次の向きで、組み直す。**細かい形（未決 12〜17）を順に詰めてから、実装する。それまで、`main` と、未公開の版（`feature/authorization`）の型は、今のまま。**
  - 無くすもの: `R` のインスタンス（`new R(requirements)`）、`Requirements`、`ScenarioFactory`（D-31）、コースの型（`…Courses`）、`Robustive#register`、基底クラスとしての `Robustive`。
  - ユースケースごとの 1 ファイル（生成物）に、シーンの型（コースの中に入れ子。未決 13）、シーンと同じ名前の static な口（`Usecase` を返す。`new` を付けると、シーンの値）、名前と権限を束ねた定数を置く。
  - 振る舞いは、置き場から引いて、`Usecase#set(delegate)` で渡す（プロダクトの `trigger` の中で）。外から来た名前で始める口は、定数の一覧から引く。
- 理由: D-30（形は、Java で単純にできる所は単純にする）。流すものを作る道と、シーンの値を作る道が、1 本になる。部品が減る。Robustive-ts でできることは、D-31 で落とすと決めた 1 つを除いて、全部できる（`docs/decisions/D-30-robustive-ts-capabilities.md`）。
- 却下した案: 今の形に足す（`R` のインスタンスを残す。変える量は小さいが、部品が多いまま、道が 2 本のまま）。先に試しに書いて確かめてから決める（勧めたが、ユーザーは、決めて進めるを選んだ）。
- 代償: 公開の型、生成物、雛形、試作の、作り直し。Robustive-ts と、見た目が離れる。
- **測っていないもの**: 案の全体を、コンパイルして流すこと（同じ名前の型と static なメソッドの共存、入れ子の型を継いでたどることだけ、小さなコードで試した）。エディタの補完の効き方。
- 覆す条件: 実装して、書けない所、試験で差し替えられない所が出たとき。

### D-34: 道のたどり方: クラス `R` の、型の入れ子でたどる。インスタンスは作らない（未決 13、17(a)）

- 日付: 2026-12-20
- 決定: 生成物のクラス `R`（インスタンスを作らない。コンストラクタは `private`）の中に、ドメインごとの interface を置き、ユースケースごとのファイルの入れ物を、継いで取り込む。シーンの record は、コースの interface の中に入れ子にする（未決 13 を、ここで決める）。コースの interface に、シーンと同じ名前の static な口を置く。

  ```java
  new R.Messaging.AssignPredictions.Basics.確認する("x")     // new あり: シーンの値
      R.Messaging.AssignPredictions.Basics.確認する("x")     // new なし: 流すもの（Usecase）
  ```

  ```java
  public final class R {                                                    // 生成物
    private R() {}
    public interface Messaging extends AssignPredictionsUsecase, ListConversationsUsecase {}   // ドメインごとに 1 行
  }
  public interface AssignPredictionsUsecase {                               // ユースケースごとに 1 ファイル。入れ物（名前は、仮）
    sealed interface AssignPredictions extends Scenes {
      sealed interface Basics extends AssignPredictions, Scenes.Basic {
        record 確認する(String search) implements Basics {}
        static Usecase<AssignPredictions, ResponseDirective> 確認する(String search) { … }
      }
    }
  }
  ```

- 理由: 道が 1 本になる（`new` の有無で、シーンの値と、流すものを書き分ける）。`R` から、補完で、ドメインとユースケースをたどれる（Robustive-ts の探し方が残る）。ユースケースごとに、ファイルを分けられる。たどるためだけのクラス（今のコースの型）が要らない。
- 却下した案: ユースケースの型から直にたどる（`R` が無い。ドメインとユースケースを、`R` から探せない）。インスタンスを作って、フィールドをたどる（`Requirements R = new Requirements()`。Java では、変数から型をたどれないので、道が 2 本になり、たどるためのクラスが要る。試して確かめた）。
- 代償: ユースケースごとのファイルに、入れ物が 1 枚増える（実行時の型の名前が、その分長い）。`R` という名前の変数があると、`new` の無いほうが、コンパイルできない（Java が、変数を選ぶ）。型の名前は大文字始まりで、Robustive-ts の小文字の道とは、見た目が違う。
- **測っていないもの**: 本物の `Usecase` を返す形で、書いて流すこと（仕組みだけの小さなコードで、6 通りの組み合わせを試した）。エディタの補完が、入れ物を通した型でも効くか。
- 覆す条件: エディタの補完が、効かないとき。

### D-35: 名前と権限を束ねた定数は、`UsecaseFactory`／`FACTORY`。シーンの値から作る口は、`create(scene)`（未決 17(b)）

- 日付: 2026-12-20
- 決定: ライブラリの `UsecaseFactory<S extends Scenes, D>`（最上位の型。今の `Robustive.UsecaseFactory` を、ここへ移す）。持つのは、ドメインの名前、ユースケースの名前、権限の関数（`Authorizer`）。生成物が、ユースケースの型の中に、定数 `FACTORY` として置く。

  ```java
  public final class UsecaseFactory<S extends Scenes, D> {
    public static <S extends Scenes, D> UsecaseFactory<S, D> of(String domain, String usecase, Authorizer authorizer);
    public String domain();
    public String usecase();
    public Usecase<S, D> create(S scene);                                             // シーンの値を持たせて、作る（今の startingWith）
    public Usecase<S, D> usecaseFrom(String course, String sceneName, RawValues raw); // 外から来た名前と、生の値から、作る
  }

  // 生成物
  sealed interface AssignPredictions extends Scenes {
    UsecaseFactory<AssignPredictions, ResponseDirective> FACTORY =
        UsecaseFactory.of("messaging", "assignPredictions", AssignPredictionsAuthorizer::canAuthorize);
    sealed interface Basics extends AssignPredictions, Scenes.Basic {
      record 確認する(String search) implements Basics {}
      static Usecase<AssignPredictions, ResponseDirective> 確認する(String search) { return FACTORY.create(new 確認する(search)); }
    }
  }
  ```

- 理由: `R` のインスタンス（`register`）が無くなるので、束ねる所を、ユースケースの型の中の定数に移す。型引数 `S`、`D` が付いているので、振る舞いの置き場の鍵にすると、型を合わせられる。名前は、ユーザーの決定（`UsecaseFactory` は、前に決めた名前を引き継ぐ）。
- 却下した案: `UsecaseDefinition`／`DEFINITION`。作る口の名前: `startingWith`（今）、`usecaseFrom(scene)`、`usecaseWith(scene)`、`usecaseAt(scene)`、`createFrom(scene)`。
- 代償: `ScenarioFactory` を持たない（D-31）。上限と時計は、ここでは持てない（定数なので。未決 17(e)）。同じ名前の二重登録は、ここでは見ない（一覧を作る所で見る。未決 17(d)）。
- **測っていないもの**: 書いて流すこと。
- 覆す条件: なし。

### D-36: 振る舞いの置き場は、ライブラリの `DelegateMap`（未決 17(c)）

- 日付: 2026-12-20
- 決定: ライブラリに `DelegateMap` を置く。`FACTORY` を鍵にして、振る舞いの作り方（`Supplier<ScenarioDelegate<S, D>>`）を入れ、`get(usecase)` で、型の付いたまま引く。

  ```java
  DelegateMap delegateMap = DelegateMap.builder()
      .put(R.Messaging.AssignPredictions.FACTORY, () -> new AssignPredictionsBehavior(repository))   // S、D が合わないと、コンパイルが止まる
      .build();

  // プロダクトの trigger
  public <S extends Scenes, D> InteractResult<S, D> trigger(Usecase<S, D> usecase) {
    return usecase.set(delegateMap.get(usecase)).interactedBy(actor);
  }
  ```

  細かい所（裁量で決めた。変えるときは、ユーザーに知らせる）: 作ったあとは、変えられない（`builder` で作る）。同じ鍵を 2 回入れたら、投げる。`get(usecase)` は、呼ぶたびに、作り方（`Supplier`）を 1 回呼んで、返す。入っていなければ、`IllegalStateException`（ドメインとユースケースの名前を、文に出す）。入れ忘れを、起動のときに確かめる口を持つ（一覧を渡すと、足りないものを挙げて投げる。名前は、未決 17(d) の一覧の型と一緒に決める）。キャストは、この型の中の 1 か所だけ。
- 理由: 生成物が減る（今の `R.Delegates` の record と、`switch` が要らない）。鍵で入れるので、読みやすい。試験や、フロントとバックで扱うユースケースが違うときに、一部だけ入れられる。名前は、ユーザーの決定。
- 却下した案: 生成物の record（`R.Delegates`。入れ忘れが、コンパイルで止まる。生成物に、record と `switch` が増える。全部の部品を埋める必要がある）。
- 代償: 入れ忘れに気づくのが、コンパイルではなく、起動のとき（確かめる口を呼んだとき）か、流したとき。
- **測っていないもの**: 書いて流すこと。
- 覆す条件: 入れ忘れが、起動の確かめをすり抜けて、実際に起きたとき（生成物の record に戻す）。
- 追記（2026-12-21。ユーザーの決定。robustive-harness-ts の提案）: ライブラリは、`DelegateMap` と `builder` を出す（上のとおり）。雛形は、その上に、**全部のユースケースの作り方を、引数で受けて、`DelegateMap` を返す口**を生成する（引数が足りないと、コンパイルが止まる）。本番の組み立ては、生成物の口。試験や、一部だけ入れるときは、`builder`。どちらも使える。

### D-37: 1 つのユースケースの中で、コースをまたいで、同じ名前のシーンを置けるようにする

- 日付: 2026-12-21
- 決定: コースが違えば、同じ名前のシーンを置ける（Robustive-ts でできること A3）。ライブラリは、シーンを、**コースと名前の組**で指す（名前だけで引かない）。道具と規約の側（定義の `@next` に、コースを書く書き方。振る舞いの抽象クラスの、手で書くメソッドの名前の決まり）は、robustive-harness-ts と決める。
- 理由: ユーザーの決定。D-30（Robustive-ts でできることを、漏らさない）。D-34 で、シーンの record を、コースの interface の中に入れ子にしたので、Java の型としては、置ける。
- 却下した案: 規約で禁じる（「ユースケースの中で、シーンの名前は 1 つ」。道具は単純なまま。robustive-harness-ts の勧め）。
- 代償: 道具が、名前だけで引いている所（定義の `@next <名前>`、手で書くメソッドの名前、TS の behavior の表の鍵）を、直す。
- **測っていないもの**: ライブラリの中に、名前だけでシーンを引いている所が無いか（入口の振り分けは、コースと名前の組。ほかは、実装のときに確かめる）。TS の側で、同じ名前を置いたときの動き。
- 覆す条件: なし。
- **2026-12-22 追記**: 前提が変わった（D-51）。定義の側で、シーンの名前は、シナリオの全体で 1 つになった。雛形の作るコードは、この決定の動きを使わない。ライブラリが、シーンをコースと名前の組で指すこと（シグネチャと動き）は、変えていない。

### D-38: フロントの中だけのユースケースは、Java のバックエンドの一覧に載せない

- 日付: 2026-12-21
- 決定: バックエンドにシーンの型が無いユースケース（フロントだけで完結するもの）は、`FACTORY` を作らず、一覧にも載せない。名前で叩かれたら、定義に無い名前と同じく、「そのユースケースは無い」。**HTTP の答えは 404**（プロダクトの入口が、名前で引いて見つからないときに、404 にする）。雛形の `FrontendOnlyDelegate` は、要らなくなる。
- 理由: ユーザーの決定（載せる必要が無いなら、載せない）。届かないものを、生成物に置かなくて済む。外に見える答えは、どちらでも「無い」。
- 却下した案: 載せる（名前だけの `FACTORY` と、`FrontendOnlyDelegate`。今の雛形の動き。名前の一覧に、定義の全部が出る）。
- 代償: Java の側の名前の一覧（`domains()`、`usecasesOf()` に当たるもの）は、バックエンドにあるものだけになる。試作の入口は、今、見つからないときに 500 になる書き方なので、404 に直す。
- **測っていないもの**: robustive-harness-ts が、一覧を、検査で当てにしているか（訊く）。
- 覆す条件: 一覧に、定義の全部が要る場面が出たとき。

### D-39: `FACTORY` の一覧と、外から来た名前で始める口は、ライブラリの `UsecaseFactoryMap`（未決 17(d)）

- 日付: 2026-12-21
- 決定: ライブラリに `UsecaseFactoryMap<D>` を置く。生成物の `R` は、`FACTORY` を並べた定数を 1 つ持つ。

  ```java
  // 生成物の R
  public static final UsecaseFactoryMap<ResponseDirective> FACTORIES = UsecaseFactoryMap.of(
      Messaging.ListConversations.FACTORY, Messaging.AssignPredictions.FACTORY);

  // ライブラリ
  public final class UsecaseFactoryMap<D> {
    @SafeVarargs public static <D> UsecaseFactoryMap<D> of(UsecaseFactory<?, D>... factories);   // 同じ名前が 2 つあれば、投げる
    public Optional<Usecase<?, D>> usecaseFrom(String domain, String usecase, String course, String sceneName, RawValues raw);   // 見つからなければ、空
    public Set<String> domains();
    public Set<String> usecasesOf(String domain);
  }
  ```

  中は、`FACTORY` が持つ名前（`domain()`、`usecase()`）を鍵にした `Map`。名前で 2 回引いて、見つけた `FACTORY` に作らせる。`DelegateMap` の、入れ忘れの確かめも、これを受け取る。
- 理由: 生成物が、並べるだけで済む（名前を、`FACTORY` を作る所と、`switch` の `case` の 2 か所に書かない）。一覧を、入れ忘れの確かめと、名前の一覧にも使える。robustive-harness-ts も、こちらが作りやすい、と返事。
- 却下した案: 生成物に `switch` を書く（今の `R#usecaseFrom`。名前の重なりが、コンパイルで止まる。一覧は、別に要る）。
- 代償: 名前の重なりは、コンパイルではなく、一覧を作るとき（クラスを読み込むとき）に止まる。
- **測っていないもの**: `Usecase<?, D>` を、型引数つきの `trigger` に、キャスト無しで渡せること（Java の決まりから、通る見込み。コンパイルしていない）。
- 名前（`UsecaseFactoryMap`、`R.FACTORIES`）: ユーザーの決定。
- 覆す条件: なし。

### D-40: 上限は、ライブラリの既定（100）を、プロダクトが 1 か所で上書きする。時計の差し替えは、無くす（未決 17(e)）

- 日付: 2026-12-21
- 決定:
  - 振る舞いを呼ぶ回数の上限は、ライブラリが、static な設定として持つ。**既定は 100**。プロダクトは、起動のときに 1 か所で、上書きできる。

    ```java
    Robustive.setStepLimit(50);     // 起動のとき。呼ばなければ 100。1 未満は、投げる
    Robustive.stepLimit();          // 今の値
    ```

    `Robustive` は、基底クラスではなくなり（D-33）、この設定の置き場になる（インスタンスを作らない）。値は、流し始めるとき（`interactedBy` の頭）に読む。
  - 時計の差し替え（`InstantSource` を渡す口）は、無くす。結果の時刻は、その場で取る（Robustive-ts と同じ）。
- 理由: ユーザーの決定。`R` のインスタンスが無くなり、渡す所が無くなる。Robustive-ts には、上限も、時計の差し替えも無い（Java で足したもの）。上限は、同期で流す Java では、輪になったときの安全網として残す。
- 却下した案: 流す前に `Usecase` に付ける（`withClock`、`withStepLimit`）。JVM の起動の引数。生成物に埋める。上限を固定にする。上限を無くす。
- 代償: 上限は、どこからでも変えられる 1 つの値になる（試験が変えたら、終わりに戻す。流している途中で変えると、次に流すものから効く）。既定が、試作の 1,000 から 100 に変わる（100 歩を超えるシナリオは、上書きが要る）。ライブラリの試験は、時刻そのものではなく、前後の関係（終わりが、始めより後）で確かめる形に直す。
- **測っていないもの**: 試作と、雛形の見本で、100 歩を超えるシナリオがあるか。
- 名前（`setStepLimit`、`stepLimit`）は、裁量で置いた。変えるなら、実装の前に。
- 覆す条件: 試験どうしが、上限の値で影響し合って、困ったとき（流す前に付ける口を足す）。

### D-41: 流れを包む引数（`recursiveWrapper`）を足す（未決 12）

- 日付: 2026-12-21
- 決定: `Usecase<S, D>` に、包む引数つきの形を足す。

  ```java
  public InteractResult<S, D> interactedBy(
      Actor actor, Function<Supplier<InteractResult<S, D>>, InteractResult<S, D>> recursiveWrapper);
  public CompletableFuture<InteractResult<S, D>> interactedByAsync(
      Actor actor, Function<Supplier<InteractResult<S, D>>, InteractResult<S, D>> recursiveWrapper);

  usecase.interactedBy(actor, recursive -> transaction.runWithAutoClose(where, recursive));
  ```

  - **包む範囲**: シーンを進める繰り返しと、結果を作って `complete` を呼ぶ所まで（Robustive-ts と同じ）。
  - **包みの外**: `validateEntry`、権限の確かめ（`Authorizer` と `authorize`）、`unauthorized`。ここで終わるとき（入口が失敗した、入口が終わりのシーンを返した、権限で断られた）は、包む口を呼ばない。そのときの `complete` は、包みの外で呼ぶ。
  - `interactedByAsync` では、包む口は、仮想スレッドの中で走る。
  - 包む口が投げたら、そのまま出る（結果は返らない）。包む口が、渡された `recursive` を呼ばなかった、2 回呼んだ、のときの扱いは、実装のときに決めて、ここに書く。
- 理由: Robustive-ts でできること（D2）。inspector が、トランザクションの文脈（`AsyncLocalStorage`）を、流れの間だけ用意し、開いたままなら巻き戻すのに使っている。Java では、`ScopedValue` が当たり、結び付けたスレッドの中でしか読めないので、`interactedByAsync` は、外から包めない。
- 却下した案: 足さない（呼ぶ側が、外から包む。`interactedByAsync` で、届かない）。`validateEntry` も、包みの中に入れる（権限で断られる相手にも、文脈を用意することになる）。専用の関数型の interface を足す（JDK の型で足りる）。
- 代償: 包みの外で終わったときの `complete` は、文脈の外で走る（`complete` の中で、文脈を当てにできない）。流れの失敗は、例外ではなく、失敗の結果で返るので、巻き戻すかどうかは、包む側が、結果か、文脈の状態を見て決める。
- **測っていないもの**: 書いて流すこと。`ScopedValue` と組み合わせた試験。
- 覆す条件: なし。

### D-42: `progress` と `currentContext` の形（未決 15）

- 日付: 2026-12-21
- 決定: `Usecase<S, D>` に足す。Robustive-ts の動きを、そのまま写す。

  ```java
  public Context<S, D> currentContext();
  public Context<S, D> progress(Actor actor) throws Exception;
  ```

  - `currentContext()`: 今のコンテキスト。作った直後は、始めのシーン。`progress` や `interactedBy` で進むと、進んだ先。外から来た名前で作った直後（`usecaseFrom`。まだ `validateEntry` を呼んでいない）は、`IllegalStateException`。
  - `progress(actor)`: 1 歩だけ進めて、進んだ先のコンテキストを返す。`complete` は呼ばない。結果（`InteractResult`）は作らない。上限に数えない。失敗は、例外で出る（振る舞いが投げたものを、そのまま）。
  - 権限は、初めの 1 歩で、表（`Authorizer`）と `authorize` を確かめる。断られたら、`unauthorized` のゴールに進む（それを返す）。ゴールが無ければ、例外 `ActorNotAuthorized`（新しい型。Robustive-ts の `ActorNotAuthorizedToInteractIn` に当たる）を投げる。`interactedBy` は、今までどおり、失敗の結果（`NotAuthorized`）を返す。
  - ゴールのシーンで呼んだら、`IllegalStateException`。指示つきのシーン（ゴールでないもの）からは、進められる（D-49 で直した。初めは、指示つきでも投げるとしていた）。
  - 外から来た名前で作ったとき: 初めの `progress` は、`validateEntry` を呼んで、始めのシーンを作るだけ（それを返す）。権限の確かめは、その次の 1 歩。
  - `progress` のあとに `interactedBy` を呼ぶと、今のコンテキストから、続きを流す。表の確かめは、まだ進んでいないときだけ（Robustive-ts と同じ）。
- 理由: Robustive-ts でできること（D3）。D-32。
- 却下した案: `currentContext()` を `Optional` で返す（いつも外す手間が付く）。`progress` も、失敗を結果で返す（結果の型は、流しきったときのもの）。
- 代償: `Usecase` が、今のコンテキストと、進んだかどうかを覚える（1 つの `Usecase` を、2 つのスレッドから進めない）。例外の型が 1 つ増える。外から来た名前で作ったときの 1 歩めは、Java だけの段。
- **測っていないもの**: 使う側が、まだ無い（どちらのプロダクトでも、`progress` は使われていない）。
- 覆す条件: 使う側が出て、形が合わないとき。

### D-43: `Actor#canAccessPage` の形（未決 16）

- 日付: 2026-12-21
- 決定: `Actor` に、既定の実装つきで足す。既定は、`false`（見せない）。

  ```java
  public interface Actor {
    Enum<?> kind();
    default boolean canAccessPage(String pageId) { return false; }
  }
  ```

  ライブラリは、このメソッドを呼ばない（呼ぶのは、プロダクトの画面の側。遷移の前に確かめる）。実装が要るメソッドは `kind()` だけなので、仮のアクターは、`Actor actor = () -> ActorKind.member;` と書ける（試験用の型は、ライブラリに置かない）。
- 理由: Robustive-ts でできること（E6）。D-32。書き忘れたときに、閉じている側に倒す。
- 却下した案: 既定 `true`。既定を置かない（画面の無いプロダクトでも、書かされる。仮のアクターを 1 行で書けない）。
- 代償: 引数は `String`（プロダクトのページの型は、ライブラリが知らない）。Robustive-ts は、任意のメソッド（無ければ、呼べない）で、Java は、いつも呼べて `false`。
- **測っていないもの**: Java での使い道（Java のフロントエンドは、まだ無い）。
- 覆す条件: なし。

### D-44: 振る舞いのメソッドから、`scenario` の引数を外す。実行の id は、`Usecase.currentId()` で読む（未決 17(f)）

- 日付: 2026-12-21
- 決定:
  - `ScenarioDelegate<S, D>` のメソッドから、最後の引数 `Scenario<S, D> scenario` を外す。

    ```java
    Context<S, D> next(Context<S, D> to, Actor actor) throws Exception;
    Context<S, D> validateEntry(Actor actor, String course, String sceneName, RawValues raw) throws Exception;
    Context<S, D> unauthorized(Actor actor, String course, String sceneName) throws Exception;
    ```

    `authorize`、`complete` は、今のまま。`ScenarioDelegateWrapper` も、同じ並びに直す。
  - `Scenario` は、公開の型ではなくす（ライブラリの中だけのものにするか、無くすかは、実装の中身）。
  - 実行の id は、流れている間だけ読める値として、ライブラリが用意する。

    ```java
    String id = Usecase.currentId();     // 振る舞いの中。流れの外で呼ぶと、IllegalStateException
    ```

    ライブラリが、`interactedBy`、`interactedByAsync`（仮想スレッドの中）、`progress` で、`ScopedValue` に結び付ける。`validateEntry`、`authorize`、`unauthorized`、`next`、`complete` のどれからも読める。
- 理由: ユーザーの決定。D-30（形は、単純に）。次のシーンは `Context.just(new …)` で作れるので、振る舞いは `scenario` を要さない。実物では、`scenario.domain()` と `scenario.usecase()`（雛形の抽象クラスが、誤りの文に入れる。生成物が、定数として知っている）しか使われていない。Robustive-ts でできること（`scenario.id`）は、`Usecase.currentId()` で残す。
- 却下した案: 残す（Robustive-ts と、引数の並びが同じ）。外すだけで、id を読む口は、要るときに足す。振る舞いを作るときに渡す（`DelegateMap` の `Supplier` を `Function` に変える。id を使わない振る舞いも、引数を受ける）。プロダクトが、`trigger` で用意する（`interactedByAsync` で、`validateEntry` と `unauthorized` に届かない）。
- 代償: 振る舞いが、自分で別のスレッドを起こすと、そこでは読めない。雛形の抽象クラス、試作と雛形の振る舞いの全部を、直す。Robustive-ts と、引数の数が違う。
- **測っていないもの**: 書いて流すこと。
- 覆す条件: なし。

### D-45: 組み直しの実装で、裁量で決めた所

- 日付: 2026-12-21
- 決定（ブランチ `feature/restructure`）:
  - `DelegateMap` の鍵は、`FACTORY` そのもの（同じ名前で作った別の `UsecaseFactory` は、別の鍵）。入れ忘れの確かめは `delegateMap.requireAll(UsecaseFactoryMap<?>)`（入っていないものを、全部挙げて投げる）。作り手は `DelegateMap.Builder`。
  - `put` の二重と、`UsecaseFactoryMap.of` の名前の重なりは、`IllegalArgumentException`。作り方が `null` を返したら、`NullPointerException`。
  - `Robustive.DEFAULT_STEP_LIMIT = 100` を、公開の定数として残す。
  - `ActorNotAuthorized` は `RuntimeException`。`actor()`、`domain()`、`usecase()` を読める。コンストラクタは、公開しない。
  - `withId` の写しは、もとが進んでいても、始めから（振る舞いは、引き継ぐ）。
  - 既定の `validateEntry`（印を投げる）は、流れている `Usecase` から、場所の文字を作る。流れの外で直に呼ぶと、`IllegalStateException`。
- 理由: SPEC に無い細部。公開の名前（`requireAll`、`Builder`）は、D-36 の「起動の確かめの口」「`builder()`」の中身。
- 却下した案: なし。
- 代償: なし。
- **測っていないもの**: 本物の雛形と、試作で組み立てること。
- 覆す条件: 雛形の側で、名前が合わないとき。

### D-46: 包む口が、`recursive` を、呼ばなかった／2 回以上呼んだら、`IllegalStateException`（未決 18）

- 日付: 2026-12-21
- 決定: `interactedBy(actor, recursiveWrapper)`、`interactedByAsync(actor, recursiveWrapper)` で、包む口が、渡された `recursive` を、ちょうど 1 回呼ぶことを、ライブラリが確かめる。
  - 2 回め以降の呼び出しは、`recursive` の中で、`IllegalStateException`（包む口の中で例外になるので、包む側の後始末を通る）。
  - 1 回も呼ばずに戻ってきたら、戻ったあとに、`IllegalStateException`。`complete` は、呼ばれない。
  - どちらも、失敗の結果ではなく、例外として出る（`interactedByAsync` では、`CompletableFuture` が、例外で終わる）。
  - 包む口が、`recursive` の結果とは別のものを返すことは、止めない。包む引数の無い形は、中で 1 回呼ぶので、当たらない。
- 理由: ユーザーの決定。「どの場合も、`complete` を 1 回呼ぶ」が、黙って崩れない。包む側の書き間違いに、すぐ気づく。
- 却下した案: 今のまま（Robustive-ts と同じ。呼ばなければ、流れず、`complete` も呼ばれない。2 回呼べば、`complete` が 2 回）。2 回めは、1 回めの結果を返す。
- 代償: Robustive-ts でできること（包む側が、流さないことを選ぶ）を、狭める（使われている所は、見つかっていない）。Robustive-ts と、動きが違う（同じ確かめを、Robustive-ts にも入れられる。頼むかは、ユーザーが決める）。
- **測っていないもの**: 包む口が、別のスレッドで `recursive` を呼ぶ使い方。
- 覆す条件: 「条件によって、流さない」包み方が、要るとき。

### D-47: 終わった `Usecase` を、もう 1 回流したら、`IllegalStateException`（未決 19 の前半）

- 日付: 2026-12-21
- 決定: **流して**（`interactedBy` の成功か、`progress`）、終わりのシーン（ゴールか、指示つき）に着いた `Usecase` に、`interactedBy`／`interactedByAsync` を呼んだら、`IllegalStateException`（`interactedByAsync` では、`CompletableFuture` が、例外で終わる）。`complete` は、呼ばない。包む口も、呼ばない。
  - 指示つきのシーンで終わったものは、`progress` で 1 歩進め、進んだ先が終わりのシーンでなければ、また流せる（D-49）。
  - 終わっていない所（`progress` で途中まで進めた、流れが途中で失敗した）からの `interactedBy` は、今までどおり、着いた所から続ける。
  - 作ったばかりで、まだ流していない `Usecase` は、始めのシーンが終わりのシーン（`R.….Goals.シーン(値)`）でも、1 回は流せる（D-26 の「シーンから始めたときは、始めが終わりのシーンでも、権限を確かめる」を保つ）。
  - 始めから流し直したいときは、`withId` で写しを作る（写しは、始めから。D-45）か、作り直す。
- 理由: ユーザーの決定。同じ `Usecase` を 2 回流すのは、ふつうは書き間違いで、`complete` の記録が重なる。
- 却下した案: 今のまま（Robustive-ts と同じ。すぐ成功で返り、`complete` を、もう 1 回呼ぶ）。始めから流し直す（前の Java。`currentContext` と、両立しない）。
- 代償: Robustive-ts と、動きが違う。
- **測っていないもの**: なし。
- 覆す条件: なし。

### D-48: 振る舞いの `authorize` は、`progress`／`interactedBy` を呼ぶたびに確かめる（未決 19 の残り）

- 日付: 2026-12-21
- 決定: 権限の確かめの 2 段を、分ける（Robustive-ts と同じ）。
  - **権限の表**（`Authorizer`）: 1 つの `Usecase` で、まだ進んでいないときだけ（D-42 のまま）。
  - **振る舞いの `authorize`**: `progress`、`interactedBy`、`interactedByAsync` を呼ぶたびに、1 回。渡すコースとシーンの名前は、そのときの今のコンテキストのもの（まだ進んでいないときは、始めの名前。入口から作ったときは、入口の名前。D-27）。
  - 断られたら、`unauthorized(actor, そのコース, そのシーンの名前)` に訊く。ゴールが返れば、そこへ進んで終える（`interactedBy` は、`unauthorized` が `true` の成功）。無ければ、`interactedBy` は失敗の結果（`NotAuthorized`）、`progress` は `ActorNotAuthorized`。どれも、包みの外。
  - 入口の 1 歩（`validateEntry`）では、今までどおり、確かめない（入口が先。D-27）。終わった `Usecase` は、確かめる前に、D-47 で投げる。
- 理由: ユーザーの決定。Robustive-ts と同じ動き。続きを、別のアクターで流したときに、確かめが効く。
- 却下した案: 1 つの `Usecase` で 1 回だけ（組み直しの初めの実装。Robustive-ts と違う。選んだ理由が無かった）。
- 代償: `progress` を続けて呼ぶと、そのたびに `authorize` が呼ばれる。
- **測っていないもの**: 使う側が、まだ無い。
- 覆す条件: なし。

### D-49: 指示つきのシーンで止まった `Usecase` は、`progress` で進められる

- 日付: 2026-12-21
- 決定: D-42 の「終わりのシーンで `progress` を呼んだら、投げる」を、ゴールだけにする。
  - 今のコンテキストが、**ゴールのシーン**（コースが goals。指示の有る無しは問わない）: `progress` は、今までどおり、`IllegalStateException`。
  - 今のコンテキストが、**指示つきで、ゴールでないシーン**: `progress` は、ほかのシーンと同じに進む（振る舞いの `authorize` を確かめ（D-48）、`next` を 1 回呼ぶ）。
  - 進んだ先が、終わりのシーン（ゴールか、指示つき）でなければ、「終わった」の印（D-47）を外す。そのあとの `interactedBy`／`interactedByAsync` は、着いた所から続きを流す。進んだ先が、また終わりのシーンなら、印は付いたまま。
  - 断られて、`unauthorized` のゴールへ進んだときは、ゴールに着くので、印は付いたまま。
  - 指示つきのシーンで止まった `Usecase` に、`progress` を挟まずに `interactedBy` を呼んだら、D-47 のとおり、投げる。
- 理由: ユーザーの決定。Robustive-ts でできること（指示で止まったあと、`progress` で 1 歩進めて、`interactedBy` で続ける）を、漏らさない（D-30）。ゴールは、進む先が無いので、呼び間違いを早く出す。
- 却下した案: 今のまま（指示つきでも投げる。Robustive-ts でできることを 1 つ落とす）。Robustive-ts と全く同じ（ゴールでも、振る舞いの `next` を呼ぶ。呼び間違いが、`next` の書き方しだいの誤りになる）。
- 代償: 「終わりのシーン」の扱いが、ゴールと指示つきで分かれる。ゴールで `progress` を呼んだときの動きは、Robustive-ts と違う。
- **測っていないもの**: 使う側が、まだ無い（inspector、prototype-boilerplate、試作のどれも、この使い方をしていない）。入口（`validateEntry`）が、指示つきで、ゴールでないシーンを返したあとの `progress` は、試験を置いていない（今の実装は、まだ進んでいない扱いなので、D-48 のとおり、表を入口の名前で引いてから進む）。
- 覆す条件: 使う側が出て、形が合わないとき。

### D-50: 利用側の見本を、層のパッケージに分ける。Application 層の名前は `implementation`

- 日付: 2026-12-22
- 決定: 利用側の見本（`examples/consumer`）のパッケージを、Robustive-ts の利用側（prototype-boilerplate の `src`）と同じ 4 つの層に分ける。
  - Domain 層 `example.domain`: `actors`（`ActorKind`、`SampleActor`）、`models`（`AccountId`、`ConversationSummary`）、`repositories`（`ConversationQuery`）、`usecases`（`R`、`ResponseDirective`）と `usecases.<ドメイン>`（`<Usecase>Usecase`、`<Usecase>Authorizer`）。
  - Infrastructure 層 `example.dependencies`: `domain.repositories` の実装。
  - Application 層 `example.implementation`: `behaviors`（`BehaviorDelegates`、`CompletionRecorder`）と `behaviors.<ドメイン>`（`<Usecase>Delegate`、`<Usecase>Behavior`、骨組みは `skeleton`）。
  - Presentation 層 `example.presentation`: `Service`、`Main`。
  - 層の向き: `domain` は、ほかの層を読まない。`implementation` と `dependencies` は、`domain` だけを読む。`presentation` は、どれも読める。見本の試験（ArchUnit）で守る。
  - 見本は、1 つの Gradle のモジュールのまま、パッケージで分ける。試験の中の見本（`src/test` の `sample/`）は、平らなまま。ライブラリの本体は、変えない。
- 理由: ユーザーの決定。Robustive-ts の利用側と、同じ層の形で読めるようにする。Application 層を `application` と名づけると、並びで `domain` より上に出て、層の上下と合わない（ユーザー）。
- 却下した案: `application`（雛形が、今 `<basePackage>.application.behaviors` と出している名前。先方の直しは要らないが、並びが層の上下と合わない）。平らなまま（層が読み取れない）。
- 代償: 雛形の実物は、今 `<basePackage>.application.behaviors`。先方が名前を変えるまで、見本と実物で、Application 層のパッケージの名前が違う（頼みは `docs/handoff/to-robustive-harness-ts-restructure.md` の 23 節）。
- **測っていないもの**: 雛形が、`implementation` の名前で出したものを、こちらでコンパイルすること（先方は、まだ変えていない）。
- 覆す条件: 先方（robustive-harness-ts）で、パッケージの名前が別に決まったとき。

### D-51: シーンの名前は、シナリオの全体で 1 つ。手本の手書きの振る舞いは、フィールド 3 つ

- 日付: 2026-12-22
- 決定（前提。ユーザーが決め、robustive-harness-ts の決定 042 に入っている）:
  - ロバストネス図の上で、同じ名前のシーンは、basics／alternatives を問わず、同じ処理を行う。シナリオの全体で、1 つしか置けない（alternatives のシーンが、basics のシーンへつながることもある）。
  - 処理が違うなら、名前を書き分ける（「バックエンドはデータを保存する」を、売上と仕入れで共通にはできない。「バックエンドは売上データを保存する」「バックエンドは仕入れデータを保存する」と書く）。
  - そのため、手書きの `<Usecase>Behavior` は、コースごとのフィールド（`basics`、`alternatives`）を持たない。フィールドは `endpoints`（`new Endpoints() {…}`）、`unauthorized`（`new Unauthorized() {…}`）、`scenes`（`new Scenes() {…}`）の 3 つ。シーンを作る式は、コースつきのまま（`new <Usecase>.Basics.<シーン>(…)`）。
- こちらで合わせること: 利用側の見本と、試験の見本の、手書きと `<Usecase>Delegate` に当たる所を、この形に揃える。権限の行き先は、先方の規約の決まり 11 に合わせる（ゴール（401）を返すのは nobody だけ。ほかのアクターは、`unauthorized` が null を返し、権限なしの失敗 `FailureReason.NotAuthorized` で終わる。先方の規約は、HTTP なら 403。**ユーザーの決定（2026-12-22）: `NotAuthorized` の HTTP の番号は、403。** 見本の `Service` と、本体の `FailureReason` の javadoc の表を、401 から 403 に直す（試作から受け継いだ対応を、変える。番号を決めるのは利用側で、ライブラリの動きは変わらない）。見本の種別 `guest` は、「名義は持つが、表が許していない種別」の例。名前は、そのまま（説明を、見本の README に書く））。
- ライブラリの本体は、変えない。`validateEntry`、`authorize`、`Authorizer#canAuthorize` の、コースの引数も、そのまま（雛形との約束）。同じ名前のシーンを、コースで引き分ける動き（D-37）と、その試験は、残す。試験の見本 `Relay` は、雛形の形では書けなくなるので、`ScenarioDelegate` を直に実装する手書き（試験の計器）にする。
- 理由: ユーザーの決定（前提の共有）。
- 却下した案: なし（前提）。
- 代償: D-37 の動きは、雛形の作るコードからは、使われない。ライブラリに、使われない動きと、コースの引数が残る（外すかは、別に決める）。
- **測っていないもの**: 雛形が出したものそのものを、こちらでコンパイルして流すこと（先方の実物を、読んだだけ）。
- 覆す条件: ライブラリから、コースで引き分ける動きを外すと決めたとき（シグネチャが変わるので、ユーザーに確かめる）。

### D-52: コースの引数は、残す。`<Usecase>Delegate` と権限の表の switch は、`course + "." + sceneName` で引く

- 日付: 2026-12-22（同じ日に、ユーザーが改めた。前の形は「`<Usecase>Delegate` は、シーンの名前だけで引く」）
- 決定:
  - ライブラリの公開のシグネチャは、変えない。`ScenarioDelegate#validateEntry(actor, course, sceneName, raw)`、`authorize(actor, domain, usecase, course, sceneName)`、`unauthorized(actor, course, sceneName)`、`Authorizer#canAuthorize(actor, course, sceneName)`、`UsecaseFactoryMap#usecaseFrom(domain, usecase, course, sceneName, raw)` は、コースを受けたまま。
  - 雛形の作るコードの switch は、**コースと名前を、点でつないだ文字**で引く: `switch (course + "." + sceneName) { case "basics.<シーン>" -> … }`。前は、斜線（`course + "/" + sceneName`、`"basics/<シーン>"`）。当たるのは 2 か所: `<Usecase>Delegate` が振る舞いを探す switch（`validateEntry`、`unauthorized`）と、権限の表（`<Usecase>Authorizer#canAuthorize`）の switch。
  - こちらの手本（利用側の見本と、試験の見本の `ListConversations…Delegate`、骨組み、`…Authorizer`）を、この形に揃える。
- 理由: ユーザーの決定。シーンの名前は、シナリオの全体で 1 つ（D-51）なので、名前だけでも決まるが、読みやすさのために、コースを残す。つなぐ字は、点（シーンの場所の名前 `ドメイン.ユースケース.コース.シーン` と同じ）。
- 却下した案: シーンの名前だけで引く（同じ日に、いちど決めて、手本に入れた。コースが読み取れない。コースだけ違う入口が、無いシーンではなく、権限の表で断られる形になった）。斜線のまま。コースの引数を、ライブラリから外す。
- 代償: 雛形の実物は、今、斜線で引いている（頼みは `docs/handoff/to-robustive-harness-ts-restructure.md` の 26 節）。変わるまで、つなぐ字だけ、手本と実物が違う。
- 外から来たコースだけが違う入口（名前は合っている）は、`<Usecase>Delegate` が、無いシーンとする（`NoSuchScene`。見本では 404）。名前だけで引いていた間の動き（権限の表が断る）から、元に戻る。
- **測っていないもの**: 雛形が、この形で出したものを、こちらでコンパイルすること。
- 覆す条件: なし。

### D-53: ライセンスは Apache-2.0

- 日付: 2026-12-23（ユーザー）
- 決定: ライセンスは Apache License 2.0。根に `LICENSE`（apache.org の本文そのまま）を置く。POM には、公開の設定を入れるとき（T-2.1）に、`Apache-2.0` と書く。
- 理由: Maven Central は、POM にライセンスの記載が要る。Robustive-ts（`@robustive/robustive-ts`）も `Apache-2.0`（先方の `package.json` で確かめた）。
- 却下した案: 比べた案は無い（ユーザーの指定）。
- 代償: なし
- **測っていないもの**: なし。ソースの頭の著作権の表示と `NOTICE` は、置いていない（Apache-2.0 では、どちらも必須でない。著作権者の名前を何と書くかは、決めていない）。
- 覆す条件: なし

### D-54: 公開の設定（POM の中身、署名、Portal に上げるまでと、公開するのを分ける）

- 日付: 2026-12-23（開発者の名前は、ユーザー。ほかは、裁量）
- 決定:
  - 出すもの: 本体の jar、ソースの jar、javadoc の jar、POM、それぞれの署名。
  - POM: 名前 `robustive-java`、説明、URL `https://github.com/Robustive/robustive-java`、ライセンス `Apache-2.0`（D-53）、SCM（同じリポジトリ）、**開発者は、組織の名前 `Robustive`（URL `https://github.com/Robustive`）。個人の名前とメールは、書かない**（ユーザー）。
  - 道具: Gradle のプラグイン `com.vanniktech.maven.publish`（Central Portal に上げる口を持つ）。版は `libs.versions.toml` に持つ。
  - 署名: 鍵とトークンは、リポジトリに置かない。Gradle の性質（`~/.gradle/gradle.properties` か環境変数）で渡す。鍵が無いときも、手元の Maven リポジトリに出すこと（`publishToMavenLocal`）と `check` は、通る。
  - **Portal に上げることと、公開することを、分ける。** ビルドは、上げる所まで（自動で公開しない）。公開は、ユーザーが Portal の画面で中身を見て、行う。（D-56 で改めた: GitHub Actions の上で、タグが版に合うときだけ、すぐ公開できる。手元からは、このまま）
  - 版は、公開のコミットで `0.1.0` にする（D-10。2026-12-23 に `0.1.0` にした）。
  - ビルドの守り（裁量）: 上げてすぐ公開するタスク（`publishAndReleaseToMavenCentral`）は、流すと必ず失敗する。リリースの版を、署名の鍵なしで上げようとしたら、上げる前に失敗する。POM に必須の項目が無い、または email があると、`check`（`checkPom`）が落ちる。
  - 手順: [deploy/maven-central.md](./deploy/maven-central.md)。
- 理由: 公開した版は、取り消せない（D-4）。上げたものを人が見てから公開できる形にする。本体（`src/main`）の依存は、増えない（プラグインは、ビルドの道具）。
- 却下した案: Gradle の組み込みの `maven-publish` と `signing` だけで組み、Portal へは手で上げる — 束を作って上げる手順を、自分で持つことになる。上げたら自動で公開する — 中身を見る間が無い。開発者に個人の名前を書く — 消せない形で公開になる（ユーザーが、組織の名前を選んだ）。
- 代償: ビルドの道具が 1 つ増える。
- **測っていないもの**: なし。雛形が出したものそのものを、公開した jar に当ててコンパイルし、試験を流すことは、robustive-harness-ts が行った（警告 0、12 件通過。先方の知らせ。こちらでは流していない）。公開は済み（2026-12-23。ユーザーが Portal で Publish）、何も無い新しい Gradle のプロジェクトから、座標 `io.github.robustive:robustive-java:0.1.0` だけで読めて動くことは、確かめた（マニフェストは `e79b0fe` を指す。タグ `v0.1.0`）。上げることは、通った（2026-12-23 に、`main`（`e79b0fe`。版 `0.1.0`）を push し、`publishToMavenCentral` で Portal に上げた（deployment id `8a73ae04-4bc0-493b-83c1-a3c98512940a`。上がっただけで、公開はまだ。Portal の検証の結果は、こちらでは見ていない））。本物の鍵での署名は、手元への出力で確かめた（2026-12-23。5 つの `.asc`、`gpg --verify` が通った）。プラグイン 0.37.0 が試している Gradle は 9.6.0 までで、ここは 9.9.4（手元の `check` と `publishToMavenLocal` は通った）。設定の cache を有効にしたときの守りの動き（今は無効）。
- 覆す条件: プラグインが、今の Gradle（9.9.4）で動かないとき（組み込みの `maven-publish` と `signing` に替える）。

### D-55: jar のマニフェストに、コミットとビルドの時刻を入れる（R-7）

- 日付: 2026-12-23（裁量）
- 決定: 本体の jar の `META-INF/MANIFEST.MF` に、次を入れる。公開の型は、足さない（読むのは、利用側が jar を開くか、`Package#getImplementationVersion` など JDK の口で）。
  - `Implementation-Title: robustive-java`、`Implementation-Version: <版>`
  - `Build-Commit: <git のコミットの 40 桁>`。作業ツリーに、コミットしていない変更があれば、末尾に `-dirty`。git が読めないときは、項目を入れない（測っていない値を、出さない）。
  - `Build-Time: <ビルドした時刻。UTC の ISO 8601>`
  - 守り: `check` に入る検査 `checkJarManifest` が、jar を読んで、4 つの項目があること、`Build-Commit` が今の HEAD（と dirty の有無）に合うこと、`Build-Time` が**このビルドを始めた時刻より前でない**こと（ビルドし直すと、値が変わる）を確かめる。
- 理由: 利用側が「どのビルドを読んだか」を知る手がかりにする。版の文字（`0.1.0-SNAPSHOT`）は、2 つのビルドを区別しない。
- 却下した案: 時刻を、コミットの時刻にする（同じ入力から同じ jar ができる） — コミットしていない変更を入れてビルドし直しても、値が変わらない。公開の型に、版を返すメソッドを足す — 公開の型が増える（雛形との約束。要るときに、訊く）。
- 代償: jar は、ビルドのたびに作り直しになる（同じ入力から、同じバイトの jar にならない）。
- **測っていないもの**: なし
- 覆す条件: 同じ入力から同じ jar を作る要（再現できるビルドの証明）が出たとき。

### D-56: タグ（`v*`）の push で、GitHub Actions が Maven Central に公開する（D-54 の「上げると公開を分ける」を改める）

- 日付: 2026-12-23（公開まで自動にすることは、ユーザー。ほかは、裁量）
- 決定:
  - `v*` のタグを push すると、GitHub Actions（`.github/workflows/publish.yml`）が、検査（根と見本の `check`）を流し、Maven Central に上げて、そのまま公開し、GitHub の Release を作る（Robustive-ts の `publish.yml` と同じ流れ）。**タグを push することが、公開の確認になる。**
  - **手元からは、今までどおり、すぐ公開できない。** 上げてすぐ公開するタスク（`publishAndReleaseToMavenCentral`）が通るのは、GitHub Actions の上で、push されたタグの名前が `v<build.gradle.kts の版>` に合うときだけ。それ以外（手元、タグでない実行、タグと版が合わない）は、上げる前に失敗する。手元から上げる口（`publishToMavenCentral`。上げるだけ。公開は Portal の画面）は、残す。
  - D-54、D-55 のほかの守り（リリースの版は、鍵があり、きれいなコミットからだけ。`checkPom`、`checkJarManifest`）は、そのまま効く。
  - 秘密の値は、GitHub の Secrets に 4 つ: `MAVEN_CENTRAL_USERNAME`、`MAVEN_CENTRAL_PASSWORD`（Portal の User Token）、`SIGNING_IN_MEMORY_KEY`（`gpg --export-secret-keys --armor <鍵の ID>` の出力）、`SIGNING_IN_MEMORY_KEY_PASSWORD`。ワークフローが、`ORG_GRADLE_PROJECT_…` の環境変数で Gradle に渡す。
  - 手で起こす口（`workflow_dispatch`）を置く。こちらは、検査と、署名つきで手元（ランナーの中）に出す所までで、**外へは上げない**（Secrets と JDK の用意が合っているかを、公開せずに確かめるため）。
  - 版を出す手順: 版を `-SNAPSHOT` の無い版にしてコミット → push → そのコミットにタグ `v<版>` を付けて push → Actions が公開 → 版を次の `-SNAPSHOT` に進める。
- 理由: ユーザーの決定（Robustive-ts と同じ手数にする）。タグと版が合うことを、公開の条件そのものにすると、食い違ったタグで別の版が出ることが無い。
- 却下した案: Actions も、上げる所まで（公開は Portal の画面） — ユーザーが、公開まで自動を選んだ。守りを全部外す — 手元の誤操作で、取り消せない公開が起こる。タグと版の確かめを、ワークフローのシェルだけに書く — ビルドの守りと 2 か所になり、手元で試せない。
- 代償: タグを打ち間違えると（版と合っていれば）、そのまま公開される。公開した版は、取り消せない。
- **測っていないもの**: 実際のランナーでの動き（JDK 25 の用意、Secrets の受け渡し、公開、Release。タグを push するまで、公開の経路は流れない。手で起こす口で、公開の手前までは確かめられる）。守りが落ちる・通ること（写しで、偽の値と `--dry-run`）と、中身で渡す鍵での署名（捨ての鍵）は、サブエージェントが確かめた（メインは、差分を読み、根と見本の `check` を流した）。手元から上げて Portal で公開したあとにタグを push すると、Actions が同じ版をもう一度上げようとして落ちるはず（確かめていない。手順の文書に注意を書いた）。
- 覆す条件: 公開の前に、人が中身を見る要が出たとき（D-54 の形に戻す）。

## 5. 未決事項

決まっていないことを明示する。ここにある項目は実装してはいけない。番号は、指示書の 4 節に合わせる。

- [x] 1. リモートのリポジトリ → D-5。
- [x] 2. 版の付け方 → D-10。
- [x] 3. パッケージの名前 → D-6。
- [x] 4. 対象の Java の版 → D-7。
- [x] 5. `NotImplementedYet` の形 → D-8。
- [x] 6. 試作の切り替えの時期 → D-9。
- [x] 7. M1 の完了条件 → D-9。
- [x] 8. 入口から始めて、権限で拒否されたときの並び → D-25（`entry` を先に呼んで `[X, goal]`。`entry` の失敗は、そのまま返す）。
- [x] 9. `kind` と、権限の表の置き場 → D-22。
- [x] 10. `Actor#isAuthorizedTo` を消すか → D-23（消す）。
- [x] 11. 足す口の名前とシグネチャ → D-25。
- [x] 12. `interactedBy(actor, recursiveWrapper)` を足すか → D-41（足す）。
- [x] 13. シーンの record を、コースの interface の中に入れ子にするか → D-34（入れ子にする）。
- [x] 14. 生成物と公開の型を、D-30 の軸で組み直すか → D-33（組み直す）。
- [x] 17. 組み直しの細かい形（D-33）。順に決める: (a) 道のたどり方 → D-34（済み。入れ物の名前と、パッケージの名前は、雛形と決める）。(b) 名前と権限を束ねた定数 → D-35（済み）。(c) 振る舞いの置き場 → D-36（済み）。(d) 外から来た名前で始める口と、一覧 → D-39（済み）。(e) 上限と時計の置き場 → D-40（済み）。(f) `Scenario` を残すか → D-44（済み。引数から外す）。
- [x] 18. 包む口が、`recursive` を、呼ばなかった／2 回呼んだ、ときの扱い → D-46（投げる）。
- [x] 19. 1 つの `Usecase` を、2 回流したときの動き → D-47（終わったものは、投げる）、D-48（振る舞いの `authorize` は、毎回）。
- [x] 15. `progress` と `currentContext` の形 → D-42。
- [x] 16. `Actor#canAccessPage` の形 → D-43。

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
