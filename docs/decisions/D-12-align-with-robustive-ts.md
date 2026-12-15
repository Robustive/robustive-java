# D-12: 流れと名前を、Robustive-ts に揃える

## 決定

`R.ドメイン.ユースケース.コース.シーン(値).interactedBy(actor)` で流せるように、公開の型の顔ぶれと名前を、Robustive-ts 1.2.0 に揃える（`Robustive`、`Usecase`、`Scenario`、`ScenarioDelegate`、`InteractResult`）。D-11（`Choreography#interactedBy`）は、これに置き換える。動きの詳しい説明は [specifications/robustive-flow.md](../specifications/robustive-flow.md)。

## 背景

試作から移した形は、流す芯（権限 → ゴールまで `next` → 結果）だけを Robustive-ts から移したもので、`R`、ユースケースの実体、振る舞いを持つ `Scenario` が無かった。呼び方は `new Scenario().run(id, actor, choreography, start, completion)`。シーンは `new ListConversations.シーン()` で作り、ドメイン → ユースケース → コースと、補完で探せなかった。名前も、`Usecase`（名前の組）と `Scenario`（流す芯）が、Robustive-ts と別の意味だった。

ユーザーの求め（2026-12-15）: RobustiveSwift、Robustive-ts と同じ書き味。生成の道具（robustive-harness-ts）を直すことも、あり。

## 比べた案

### 呼び方

| 案 | 中身 | 採否 |
| --- | --- | --- |
| 振る舞いから呼ぶ（D-11） | `behavior.interactedBy(actor, start)` | 一度採ったが、置き換え。`R` からの補完が無い |
| シーンから呼ぶ（Swift の形） | `scene.interactedBy(actor, choreography)` | 却下。入口から始めるときに、別の呼び方が残る |
| `R` の形を、見本だけに手で書く | ライブラリは、短い呼び方を足すだけ | 却下。流れが Robustive-ts と揃わない |
| **Robustive-ts と同じ流れ** | `R.…シーン(値)` が `Usecase` を返し、`interactedBy(actor)` | **採る** |

### 振る舞いの持たせ方

| 案 | 中身 | 採否 |
| --- | --- | --- |
| `Scenario` が持つ（README の形） | `R` を作るときに、口を渡す | 単独では却下 |
| `set` で渡す（試作の形） | 流す直前に `usecase.set(delegate)` | 単独では却下 |
| **両方** | Robustive-ts と同じ | **採る** |

### 名前

全部揃える（採る）／芯だけ揃えて結果は `Result` のまま／ぶつかる 2 つだけ直す。公開の前で、変える費用が、今いちばん小さい。

### Robustive-ts と変える所

| 所 | 採った形 | 却下した形 | 理由 |
| --- | --- | --- | --- |
| 同期か | 同期。加えて `interactedByAsync`（仮想スレッド、`CompletableFuture`） | 全部を `CompletableFuture` に | 振る舞いを上から下へ読める。例外とトランザクションが、そのまま使える。止めたくない呼び手には、別のメソッド |
| 仮想スレッドの口 | 別のメソッド | 旗の引数（`interactedBy(actor, true)`）、実行の場を渡す形、置かない | 返り値の型が変わる。Java に、名前付きの引数が無い |
| 入口 | ライブラリに残す | プロダクトと雛形に移す | 生の値の読み方と、知らない名前の扱いを、全部のプロダクトで同じに |
| 権限が無い | 失敗の結果。`complete` を呼ぶ | 投げる（Robustive-ts と同じ） | 失敗の扱いが 1 か所。断ったことが、ログに残る |
| 権限の場所 | 委譲の `authorize`（既定は、だれでも可） | アクターの `isAuthorizedTo` を、芯が直に呼ぶ | Robustive-ts と同じ |

## 選んだ理由

2 つの言語で、同じ言葉、同じ流れで話せる。`R` からの補完で、ユースケースとシーンを探せる。

## 影響と残る課題

- 指示書の「中身は、試作をそのまま移す」から外れる。試作が切り替えるときの書き換えが増える（`Choreography`、`Scenario#run`、`Result`、`Completion`、`Start`、`Usecase` の全部）。
- 雛形の形が変わる。robustive-harness-ts の生成の道具（シーンの型は今のまま。足すのは `R`、コースの型、振る舞いの枠の形）を直す。返事の文書で知らせる。
- 入口の仕組みを、Robustive-ts にも入れたほうがよい、というユーザーの考えがある（このリポジトリからは、Robustive-ts を直さない）。
- 置いていないもの（`progress`、`keys`、`typeGuards`）と、確かめていないことは、仕様の文書の 7 節。

## 決めた日

2026-12-15（ユーザーと、5 つのテーマを順に確かめた）
