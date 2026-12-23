# TASK TREE — robustive-java

最終更新: 2026-12-24（T-2.10 の手で起こす口が、実際のランナーで通った）

作業の現在地。タスクの状態が変わったら、そのターンのうちにここを更新する。

## 記法

- ステータス: `[ ]` 未着手 / `[~]` 実装済み・人の目を通していない（既定） / `[x]` 決定的に完了（人が見た） / `[%]` 確率的（実測 n/m と条件） / `[!]` ブロック中 / `[-]` 取り止め
- 各タスクには ID を振る。会話では ID で指す（例: 「T-1.2 を進めて」）。
- `→ SPEC 2.1 R-1` のように、根拠となる [SPEC.md](./SPEC.md) の節を書く。
- `[!]` には必ず理由を書く。

## 現在のフォーカス

**T-1.5** — 人が触る回（準備ができた。ユーザーを待っている）

## マイルストーン 0: 土台

- [~] **T-0.1** `CLAUDE.md`、`docs/` の骨格、初めのコミット
- [x] **T-0.2** 未決事項を、ユーザーに確かめた → SPEC の D-4〜D-10

## マイルストーン 1: 端から端まで通る 1 本（D-9）

完了条件: **見本の利用側のプロジェクトが、このライブラリを依存に書くと、雛形の形のコード（シーンの型、振る舞いの抽象クラス、骨組み）がコンパイルでき、シナリオが 1 本、初めからゴールまで流れ、まだ書いていない骨組みは `NotImplementedYet` で止まる。**

- [~] **T-1.1** Gradle のビルド（1 つのモジュール、`libs.versions.toml`、Spotless、wrapper は Gradle 9.9.4） → SPEC 2.2、D-3、D-7
- [~] **T-1.2** 試作の本体（18 の型）と試験を移した。`./gradlew check` は 44 件、失敗 0、飛ばし 0。試作との違いは、パッケージの文字と import の並びだけ（diff で確かめた）。層の守りは、4 通り壊して落ちた → SPEC 2.1 R-1、R-2、D-6
- [~] **T-1.3** `NotWritten` → `NotImplementedYet`、`FailureReason.NotWrittenYet` → `FailureReason.NotImplementedYet`。文字と、流したときの種類を、2 通り壊して落ちた → SPEC 2.1 R-3、D-2、D-8
- [~] **T-1.4** 利用側の見本 `examples/consumer/`。座標で依存を書き、composite build で読む。試験 3 件。公開の範囲で足りない所は、無かった → SPEC 3.4、R-4、D-9
- [~] **T-1.6** 注釈の、試作の文書の節と番号への言及を直した。残り: 「TypeScript の」と書いてあるが、実は試作の中身を指す言葉（`SystemErrorCode.*`、`BackendScenarioDelegate`、`notImplemented` の口、「Usecase API」）と、`FailureReason` の表の「（無い。型の検査で止まる）」 → T-1.8
- [-] **T-1.7** `Choreography#interactedBy`（もとの D-11） — 取り止め。D-12 に置き換え（実装は `cfface2` にある。T-1.9 で消す）
- [~] **T-1.8** 注釈の残りを直した。Robustive-ts 1.2.0 のソースに無い識別子を「TypeScript の `X`」と書いていた所を、言葉に直し、ある識別子は「Robustive-ts の `X`」にした。差分は、注釈の行だけ
- [~] **T-1.9** 公開の型を Robustive-ts に揃えた（`Robustive`、`Usecase`、`Scenario`、`ScenarioDelegate`、`ScenarioFactory`、`InteractResult`、`interactedByAsync`）。見本に `R` を手で書いた。根 91 件、見本 9 件、失敗 0。9 通り壊して、どれも落ちた（壊したのは、サブエージェント） → SPEC 3.5、R-8、D-12、[specifications/robustive-flow.md](./specifications/robustive-flow.md)
- [~] **T-1.10** 名前から作る口を `R.usecaseFrom(domain, usecase, course, sceneName, raw)` の 1 つにまとめた（Robustive-ts 1.3.0 に合わせた。決めた時点では、先方は 2.0.0 と呼んでいた）。根 95 件、見本 9 件、失敗 0。3 通り壊して、どれも落ちた（壊したのは、サブエージェント） → SPEC D-13
- [~] **T-1.11** `usecaseFrom` に、委譲を作るもの（`DelegateProvider`）を渡す口を足した。見本の `R` に `Delegates` を手で書いた。根 107 件、見本 11 件、失敗 0。4 通り壊して、どれも落ちた（壊したのは、サブエージェント） → SPEC D-14
- [~] **T-1.12** 見本 2 つ（`examples/consumer`、試験の `sample/`）の `Requirements` と `Delegates` を、本物の雛形と同じ、ドメインごとに入れ子の形に揃えた。本体は、javadoc の 2 行だけ。根 108 件、見本 11 件、失敗 0。4 通り壊して、どれも落ちた（壊したのは、サブエージェント）。本物の雛形そのものを、Gradle で組み立てることは、していない → SPEC D-15
- [ ] **T-1.5** 人が触る回: ユーザーが、利用側の見本を手元で流し、依存の書き方、`R.…シーン().interactedBy(actor)` の書き味と補完、`NotImplementedYet` の出方を見る

## マイルストーン 2: 配る

- [~] **T-2.1** Maven Central に配る設定（署名、publish）。**設定は入れた（D-54）。上げることは、まだ 1 回もしていない**: ソースと javadoc の jar、POM（開発者は組織の名前）、上げても自動で公開しない、守り 3 つ（すぐ公開するタスクは失敗、鍵なしのリリースは失敗、`checkPom`）。根 226 件、見本 26 件、失敗 0・飛ばし 0、手元への出力（メインが流した）。守りを壊して通ること・落ちる文は、サブエージェントの報告（メインは、守りのコードを読んだだけ）。手順は `docs/deploy/maven-central.md`。準備（名前空間、鍵、トークン、`~/.gradle/gradle.properties`）は、ユーザーが済ませた。本物の鍵での署名は、メインが手元への出力で確かめた（`.asc` 5 つ、`gpg --verify` が通った）。push、版を `0.1.0` に、上げる、は済んだ（2026-12-23 に、`main`（`e79b0fe`。版 `0.1.0`）を push し、`publishToMavenCentral` で Portal に上げた（deployment id `8a73ae04-4bc0-493b-83c1-a3c98512940a`。上がっただけで、公開はまだ。Portal の検証の結果は、こちらでは見ていない））。**ユーザーが Portal で Publish を押した（2026-12-23）。** 版は、次の `0.1.1-SNAPSHOT` に進めた（壊す変更を入れるときは、`0.2.0-SNAPSHOT` に上げる。D-10）。Maven Central に並び、何も無い新しいプロジェクトから座標だけで読めて動いた（メインが確かめた）。タグ `v0.1.0` を `e79b0fe` に付けて push した。試作と robustive-harness-ts に知らせた（`docs/handoff/to-robustive-harness-ts-and-java-poc-published.md`）。残りは無い（人が見てから `[x]`）。ライセンスは Apache-2.0 に決まり、根に `LICENSE` を置いた（D-53）。名前空間 `io.github.robustive` の証明は、ユーザーが済ませた（2026-12-23）。残る準備: 署名の鍵、push、POM の開発者の名前。初めに、組織の名前の `io.github.*` を証明する手順を確かめる → SPEC 2.1 R-5、D-4、D-6、D-10
- [~] **T-2.2** jar のマニフェストに、コミットとビルドの時刻を入れた（D-55）。`checkJarManifest` が `check` に入る。2 回ビルドして `Build-Time` が変わること、根 226 件・見本 26 件（失敗 0・飛ばし 0）は、メインが流した。壊して落ちること、`.git` の無い写し、リリースの版をきれいなコミットからだけ上げる守りは、サブエージェントの報告（写しと `--dry-run` で） → SPEC 2.1 R-7
- [~] **T-2.3** robustive-harness-ts 向けの返事 `docs/handoff/to-robustive-harness-ts.md`（先方に渡り、返事が来た: `docs/handoff/from-robustive-harness-ts-scaffold-shape.md`。5.1 節と 9 節を、返事に合わせて直した。D-15） → SPEC 2.1 R-6
- [~] **T-2.4** 試作に、切り替えを頼む文書 `docs/handoff/to-robustive-java-poc.md`（公開の前に、手元のソースから読む形。使い方を含む。試作と同じ設定の仮のプロジェクトで、読めることを確かめた。先方に渡り、試作は切り替えを済ませて、答えが来た: `docs/handoff/from-robustive-java-poc-proposals.md`） → D-9
- [~] **T-2.7** 試作からの提案の採否を、ユーザーに確かめて、採るものを入れた。提案 1（アクターの型引数）は見送り → D-16。提案 2 は採った: `UsecaseFactory#usecaseFrom(course, sceneName, raw)` を公開にした（`[~]`。根 114 件、見本 11 件、失敗 0。2 通り壊して落ちた（壊したのは、サブエージェント）） → D-17。提案 3 も採った: `ScenarioDelegateWrapper`（根 130 件、見本 14 件、失敗 0。3 通り壊して落ちた（壊したのは、サブエージェント）） → D-18。`.dockerignore` を置いた。試作への返事 `docs/handoff/to-robustive-java-poc-proposals-reply.md`（まだ、先方には渡していない）
- [~] **T-2.6** Robustive-ts 向けの指示書（入口の仕組みを、Robustive-ts にも入れる）`docs/handoff/to-robustive-ts-entry.md`。先方に渡り、Robustive-ts は `Robustive#usecaseFrom` の 1 つだけを入れた（1.3.0。返事: `../robustive-ts/docs/handoff/usecase-from.md`）。Java の側は、T-1.10 で合わせた。残りは無い
- [~] **T-2.8** robustive-harness-ts への頼み: `R` に、型の付いた `usecaseFrom` を生成する `docs/handoff/to-robustive-harness-ts-typed-usecase-from.md`（先方が作った: `docs/handoff/from-robustive-harness-ts-typed-usecase-from.md`。`R.Delegates` は `DelegateProvider` でなくなった） → D-17、D-19
- [~] **T-1.13** 見本 2 つの `R` を、新しい雛形に合わせた（型の付いた `usecaseFrom` を足し、`Delegates` から `delegateFor` を外した）。本体は、javadoc だけ。根 136 件、見本 16 件、失敗 0。5 通り壊して、2 つはコンパイルの誤り、3 つは試験が落ちた（壊したのは、サブエージェント）。 残りだった「1 か所で包む書き方」は、T-1.14 で片付いた（足さない）
- [~] **T-1.14** ライブラリの、名前から引く口（`Robustive#usecaseFrom` の 2 つ）と `DelegateProvider` を消した。本体から、未検査のキャストが無くなった。根 120 件、見本 15 件、失敗 0、飛ばし 0（メインが流した。件数が減ったのは、消した口の試験と、重なる試験を除いたため）。14 通り壊して、どれも落ちた（壊したのは、サブエージェント）。「1 か所で、型の付いたまま、全部の委譲を包む」口（`DelegateWrapping`）は、足していない。試作と robustive-harness-ts には、セッションの間の知らせで伝えた（2026-12-17）。試作は、もう合わせてある（試作の `e29e9ab`。試作の検査が通った、は先方の知らせ。こちらは、コードを読んだだけ）。robustive-harness-ts も、合わせてある（先方の `97b6b97`。こちらの `819981d` のソースと合わせて `javac -Xlint:all` で誤り 0、見本の試験 6 件、は先方の知らせ。`819981d` から今まで、こちらの `src` と `examples` は変わっていない。Gradle と座標で組み立てることは、どちらもしていない） → SPEC D-20
- [~] **T-1.15** 権限まわりを、Robustive-ts 1.5.0 に合わせる（SPEC D-21〜D-26）。**別のブランチ `feature/authorization`（作業ツリー `../robustive-java-authorization`）に実装した。`main` には、まだ入れていない**（雛形の枠と試作が、同時に直すまでコンパイルできなくなるため。順は、robustive-harness-ts が Java の層を入れる → 試作が確かめる → `main` に入れる）。入れたもの: `Authorizer#canAuthorize`、`register` は 4 引数、`Actor#isAuthorizedTo` を消した、`authorize` の 5 引数、`unauthorized`、`Success#unauthorized()`、`entry` → `validateEntry`（アクターを渡さない）、順は `validateEntry` → 権限。根 143 件、見本 17 件、失敗 0、飛ばし 0（メインが流した）。壊して確かめたのは、サブエージェント（1 回め 15 通り、2 回め 6 通りと、流し直し 12 通り）。仕様の文書（`robustive-flow.md`）も、ブランチの側で直した。D-27（`validateEntry` にアクター）、D-28（`Actor#kind`）も、ブランチに入れた（根 148 件、見本 19 件）。D-29（`Scene` → `Scenes`）も、ブランチに入れた。**D-33 で、生成物と公開の型を組み直すと決めた。細かい形（SPEC の未決 12、13、15〜17）を詰めている所。決まるまで、実装しない。**残り: robustive-harness-ts と試作が合わせたら、`main` に入れる → SPEC D-21〜D-26
  - 2026-12-21: 組み直しの細かい形が、ひととおり決まった（D-34〜D-44。未決 12〜17 を閉じた）。robustive-harness-ts に知らせた（`docs/handoff/to-robustive-harness-ts-restructure.md` の 7 節）。実装は、作業ツリー `../robustive-java-restructure`（ブランチ `feature/restructure`。`feature/authorization` から）で、サブエージェントに渡す。`main` と `feature/authorization` には、触らない。
  - 2026-12-21: `[~]` 組み直しの実装が、`feature/restructure` に入った（D-33〜D-45）。メインが流し直して、根 202 件、見本 20 件、失敗 0、飛ばし 0。壊して確かめたのは、サブエージェント（メインは、流し直していない）。残り: 未決 18、19。robustive-harness-ts と試作への知らせ。`docs/handoff/to-robustive-harness-ts.md` の直し。
  - 2026-12-21: `[~]` D-46〜D-48 が入った（`feature/restructure`）。メインが流し直して、根 213 件、見本 20 件、失敗 0、飛ばし 0。未決 18、19 を閉じた。待ち: robustive-ts の返事（`recursive` を 1 回だけ呼ぶ確かめ。`to-robustive-ts-recursive-wrapper-once.md`）、robustive-harness-ts が読んだ感想。残り: 試作への知らせ（まとめの文書を、組み直しの形に書き直す）。
  - 2026-12-21: robustive-ts の返事（`recursive` を 1 回だけ、終わった `Usecase` の再実行は誤り。どちらも先方の手元のブランチに入った）。試作向けのまとめを書いた（`docs/handoff/to-robustive-java-poc-restructure.md`。**ユーザーの指示で、まだ送っていない**）。`[~]` D-49（指示つきのシーンからは、`progress` で進められる）が入った（`feature/restructure`）。メインが流し直して、根 219 件、見本 20 件、失敗 0、飛ばし 0。壊して確かめたのは、サブエージェント（7 通り。メインは、流し直していない）。残り: robustive-harness-ts に D-46〜D-49 を知らせる（文書の 9 節には書いた）。試作への知らせ（ユーザーの指示を待つ）。
  - 2026-12-21: robustive-harness-ts に D-46〜D-49 を知らせた（当たる所は無い、との返事）。先方の決定（手で書くメソッドは、コースごとの入れ子。`to-robustive-harness-ts-restructure.md` の 11 節）に、`[~]` こちらの手本を合わせた（`feature/restructure`。本体は直していない）。メインが流し直して、根 220 件、見本 20 件、失敗 0、飛ばし 0。合わなかった所は 1 つ（入口のメソッドの戻りの型。12 節）。待ち: 先方の `@next` の書き方の決定、入口の戻りの型の返事。
  - 2026-12-21: 先方の決定がそろった（入口の戻りは `Context`、`権限なし_<シーン>` は入口のあるシーンだけ、`@next` にコースを書ける。文書の 13、14 節）。こちらの手本は、そのままで合っている。残り: 試作への知らせ（ユーザーの指示を待つ）→ 雛形の実装（先方が、ユーザーの指示を待っている）→ 試作で組み立てる → `main` に入れる（入れる前に、ユーザーに確かめる）。
  - 2026-12-21: 先方が、手で書く形を改めた（手書きは何も継がない。道具が `<Usecase>Delegate` を作る。文書の 15 節）。`[~]` 手本を合わせ直した（`feature/restructure` の `5e462a7`。本体は直していない）。メインが流し直して、根 223 件、見本 20 件、失敗 0、飛ばし 0。気づいた所は、文書の 16 節。残り: 本体の javadoc の例（`ScenarioDelegate`、`ScenarioDelegateWrapper`、`DelegateMap`、`Usecase` に、前の形（`<Usecase>BehaviorBase`）の言い方が残る。形が落ち着いたら直す）。試作向けのまとめ（`to-robustive-java-poc-restructure.md`）の、振る舞いの形の所も、送る前に合わせる。
  - 2026-12-21: robustive-harness-ts が、ユーザーの指示で、雛形の実装を始めた（文書の 17 節）。読む jar は、`../robustive-java-restructure/build/libs/` のもの、と知らせた。**この間、組み直しの版の本体を直してビルドし直すときは、先に先方に知らせる。** 待ち: 先方の結果。
  - 2026-12-21: 先方の雛形の Java の層が、組み直しの形に合った（先方の手元の `22c02aa`。組み直しの jar と合わせてコンパイルして流し、型の合わない所は無い、との知らせ。文書の 18 節。こちらは、実物があることを読んだだけ）。残り: 試作向けのまとめを、今の形（`<Usecase>Delegate`、`BehaviorDelegates.of(Deps)`）に合わせる → 試作への知らせ（ユーザーの指示を待つ）→ 試作で組み立てる → `main` に入れる（入れる前に、ユーザーに確かめる）。本体の javadoc の、前の形の言い方を直す。
  - 2026-12-21: `[~]` ユーザーの指示で、手本（`examples/consumer` と、試験の見本）を、雛形が実際に出す形に揃えた（`feature/restructure` の `f16b4e2`。本体は直していない。文書の 19 節）。メインが流し直して、根 225 件、見本 21 件、失敗 0、飛ばし 0。
  - 2026-12-21: 先方の決定（入口の責務は、来た値の形のチェックだけ。文書の 20 節）に、`[~]` 手本を合わせた（`49af740`。本体は直していない。文書の 21 節）。メインが流し直して、根 225 件、見本 22 件、失敗 0、飛ばし 0。SPEC の D-27 に追記した（シグネチャは変えない）。残り: 本体の javadoc の古い例（`ScenarioDelegate`、`ScenarioDelegateWrapper`、`DelegateMap`、`Usecase`、`UsecaseFactory`、`package-info`。前の形の振る舞いと、名義つきのシーン）を直す。
  - 2026-12-22: ユーザーの決定で、利用側の見本を、層のパッケージに分ける（`domain`、`dependencies`、`implementation`、`presentation`。SPEC D-50）。先方への頼み（Application 層の名前を `implementation` に）は、文書の 23 節。`[~]` 実装した（`feature/restructure` の `6dca261`。本体は直していない。`ConversationQuery` を `domain.repositories` に出し、実装 `InMemoryConversationQuery` を `dependencies` に置いた。層の向きの試験 `LayerRulesTest` を足した）。メインが流し直して、根 225 件、見本 25 件、失敗 0、飛ばし 0。壊して確かめたのは、サブエージェント（層の規則 3 つ。メインは、流し直していない）。先方へは、ユーザーが知らせた（2026-12-22）。残り: 先方が名前を変えたら、実物と見比べる。
  - 2026-12-22: **ユーザーの指示で、組み直しの版（`feature/restructure`。`feature/authorization` を含む）を、手元の `main` に入れた**（merge `ab3871a`）。上の「`main` には、まだ入れていない」「試作が確かめてから」は、ここで置き換わった。メインが `main` で流して、根 225 件、見本 25 件、失敗 0、飛ばし 0。試作での組み立ての確かめは、まだ。リモート（公開、空）には、push していない。robustive-harness-ts が読んでいる jar（`../robustive-java-restructure/build/libs/`）は、触っていない。
  - 2026-12-22: ユーザーの前提（シーンの名前は、シナリオの全体で 1 つ。SPEC D-51）と、先方の今の形（文書の 24 節）に、`[~]` 手本 2 つを合わせた（`main`。本体は直していない）。手書きのフィールドは `endpoints`、`unauthorized`、`scenes`。ゴール（401）を返すのは nobody だけ、ゲストは `NotAuthorized` の失敗。`Relay` は、`ScenarioDelegate` を直に実装する計器にした（D-37 の試験は残した）。メインが流し直して、根 226 件、見本 25 件、失敗 0、飛ばし 0。壊して確かめたのは、サブエージェント（見本の側で 3 通り。根の見本の側では、していない）。残っていた問い（`NotAuthorized` の HTTP の番号（見本と javadoc は 401、先方の規約は 403））は、ユーザーが 403 と決めた。
  - 2026-12-22: `[~]` `NotAuthorized` の番号を 403 に直した（見本の `Service` と、本体の `FailureReason` の javadoc の表。SPEC D-51 の追記）。`[~]` 本体の javadoc の古い例を、今の形に直した（注釈の行だけ。コードの行の差分は 0 と、メインが確かめた）。`[~]` 見本の README（`examples/consumer/README.md`。層、アクター 3 種類（`Guest` の意味）、権限の行き先、`run` の番号）を書いた。メインが流し直して、根 226 件、見本 25 件、失敗 0、飛ばし 0。`run` の番号は 200、500、401、403、404（メインが流した）。壊して確かめたのは、サブエージェント（`Service` を 401 に戻すと 1 件落ちる）。先方の読む jar（`../robustive-java-restructure/build/libs/`）は、置き換えていない。
  - 2026-12-22: ユーザーの決定（SPEC D-52: コースの引数は残す。`<Usecase>Delegate` が振る舞いを探すのは、シーンの名前だけ）。`[~]` 手本の `ListConversationsDelegate` 4 つの switch を直した（本体と、権限の表の switch は、そのまま）。メインが流し直して、根 226 件、見本 26 件、失敗 0、飛ばし 0。コースだけ違う入口は、`NoSuchScene` から、`NotAuthorized`（権限の表が断る）に変わった（根の試験 3 件の期待を直した）。壊して確かめたのは、サブエージェント（骨組みの `Delegate` と、根の見本の `unauthorized` の case の名前は、どの試験でも守られていない、との報告）。権限の表の switch は、今のまま、とユーザーが決めた。先方への頼み（文書の 25 節）は、ユーザーの承認を得て、送った。
  - 2026-12-22: ユーザーの指示で、試作（robustive-java-poc）に知らせた（まとめ `docs/handoff/to-robustive-java-poc-restructure.md` を今の形に直してから。受け箱に届いた、まで）。試作は `../../robustive-java`（`main`）を composite build で読んでいるので、次のビルドでコンパイルできなくなる。前の形（`5e19108`）の作業ツリーを `../robustive-java-before-restructure` に置き、読む先の変え方を伝えた（試していない）。待ち: 試作の返事（先に訊いた 5 点）と、組み立ての確かめ。
  - 2026-12-22: 試作の返事（まとめの 6 節）。試作は、組み直しの版にもう合わせてあり、`main` の `4e0302a` を読んで、Java の検査が通った（試作が流した。こちらは流していない）。先に訊いた 5 点は、どれも当たらない、との見立て。前の形の作業ツリーは使われなかったので、片づけた。残り: 手で触る確かめ（試作の側も、まだ）、雛形の switch（D-52）の返事。
  - 2026-12-22: ユーザーが D-52 を改めた（コースは残す。switch は `course + "." + sceneName`。`<Usecase>Delegate` と権限の表の両方）。`[~]` 手本を合わせた（`…Delegate` 4 つ、`…Authorizer` 4 つ、計器 2 つ。本体は直していない）。コースだけ違う入口は、`NoSuchScene`（見本では 404）に戻った（試験 3 件の期待を戻し、見本の試験 1 件を書き換えた）。メインが流し直して、根 226 件、見本 26 件、失敗 0、飛ばし 0。壊して確かめたのは、サブエージェント（`unauthorized` のフィールドが空の 3 か所は、case の文字を壊しても落ちない、との報告）。先方（robustive-harness-ts）にも、同じ形が入った（先方の手元の `2c93e45`。文書の 26 節）。残り: 見本の `Main` の表示の文に、斜線の表記（`入口 basics/…`）が 2 行残る（動きには関わらない）。
  - 2026-12-23: 作業ツリー `../robustive-java-restructure` と `../robustive-java-authorization` を消した（ユーザーの承認）。ブランチ `feature/restructure`、`feature/authorization` は手元に残る（どちらも `main` に入っている）。上の行にある 2 つの作業ツリーの道は、もう無い。robustive-harness-ts も試作も、Maven Central の 0.1.0 を読む。
- [~] **T-2.9** Robustive-ts 向けの提案書: `ScenarioDelegateWrapper` を、Robustive-ts にも入れる `docs/handoff/to-robustive-ts-delegate-wrapper.md`（先方に渡り、Robustive-ts が入れた: `docs/handoff/from-robustive-ts-scenario-delegate-wrapper.md`。1.4.0 で公開済み（npm で確かめた）） → D-18
- [~] **T-2.10** （実装を入れた。SPEC の D-56。`.github/workflows/publish.yml`、ビルドの守り、手順の文書。**手で起こす口は、実際のランナーで通った**（2026-12-23。実行 51354999764: 根と見本の `check`、Secrets の鍵での署名、`.asc` 5 つ。1 回目は鍵の Secret の値で落ち、ユーザーが置き直して通った）。残り: 次の版のタグで、公開と Release が初めて流れる。Portal のトークンの Secrets は、そこで初めて使う）タグ（`v*`）の push で GitHub Actions が回り、Maven Central に上げる形にする（ユーザーの希望。2026-12-23。「今後でよい」）。手本は Robustive-ts の `.github/workflows/publish.yml`。**公開まで自動にする（ユーザーの決定。2026-12-23）**: タグを push することが、公開の確認になる。着手のときに、SPEC の D-54（上げることと公開を分ける。すぐ公開するタスクは失敗させる）を、先に改める（Actions の中だけ通すか、守りを外すか）。入れる守り: タグと `build.gradle.kts` の版が合うこと。秘密の値は 4 つ（Portal のトークン 2 つ、鍵の中身、パスフレーズ）
- [~] **T-2.5** README（使い方、依存の 1 行）。英語の `README.md` と、日本語の `README.ja.md`（頭で互いにリンク。ユーザーの指定）。頭の「`0.1.0` は準備中」の行は、公開のコミットで外す

## 完了済み

（まだ無い）

## 気づいたこと

- 見本の写しが 2 か所（`src/test/.../sample/` と `examples/consumer/`）にある。片方だけ直すと、ずれる。雛形の本物ができたら、見本を差し替えるとき（D-9）に、まとめるかを決める。
- 場所の文字の形は、ライブラリの形に決まった（D-15）。
- 試作は、コースの型のメソッドが、シーンを引数で受ける形にした（robustive-d が、振る舞いを字面で読むため）。本物の雛形は、値を受ける形。どちらに揃えるかは、試作と robustive-harness-ts の間の話で、ライブラリは、どちらでも動く。

---

## 長さ

**現在地だけ**（進行中 + 次）。完了タスクの詳細は**結果ファイルのパス + 1 行**に畳む。
学びは `docs/LESSONS.md` へ。**ここに溜めない。**
