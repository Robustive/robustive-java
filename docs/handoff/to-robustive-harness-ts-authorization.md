# 相談: 権限まわりを Robustive-ts 1.5.0 に合わせる、Java の形（robustive-harness-ts 向け）

最終更新: 2026-12-18（初めの版）

- 宛先: robustive-harness-ts（`scaffold` の Java の雛形を作るセッション）
- 出どころ: robustive-java（master。**push も公開もしていない**）
- 決まっていること: Java も、Robustive-ts 1.5.0 の権限まわりに合わせる（こちらのユーザーの決定。SPEC の D-21）。**形は、そちらと詰めてから、1 回で実装する。** それまで、こちらの公開の型は、変えない
- 合わせる先: Robustive-ts のブランチ `feature/authorizations` の `4544185`（未公開。先方の SPEC D-22〜D-24）
- これは相談で、作業の指示ではない。下の案は、どれも、こちらの見立て（コンパイルも、実行もしていない）

## 1. こちらの今（変えていない）

```java
// ScenarioDelegate<S, D>
default boolean authorize(Actor actor, String domain, String usecase) { return true; }
// Actor
default boolean isAuthorizedTo(String domain, String usecase) { return true; }
```

- `authorize` は、流す頭で 1 回だけ。false なら `Failure(NotAuthorized)`。通った並びは空。`complete` は呼ぶ。
- 順は、`authorize` →（入口から始めたときは）委譲の `entry` → `next` の繰り返し。
- ライブラリは、`kind` を知らない。

## 2. ライブラリに足す形（案）

```java
// ScenarioDelegate<S, D>
default boolean authorize(Actor actor, String domain, String usecase, String course, String sceneName) { return true; }
default Context<S, D> unauthorized(String course, String sceneName, Actor actor, Scenario<S, D> scenario) { return null; }

// InteractResult.Success<S, D> に、印
boolean unauthorized();
```

- `unauthorized` が null なら、今と同じ `Failure(NotAuthorized)`。goal（終わりのシーン）を返したら、`Success`（印つき）。goal でないものを返したら、`Failure(NotAuthorized)`。どの場合も、`complete` は 1 回。
- `ScenarioDelegateWrapper` と `Scenario` にも、同じ口を足す。

## 3. 訊きたいこと

### 3.1 入口から拒否されたときの並び

Java は、入口から始めたとき、値を確かめる前に、シーンの record を作れない（`entry` が作る）。`authorize` は `entry` の前なので、拒否した時点で、始めようとしたシーン X の `Context` が無い。

- 案: 通った並びは `[Y]`（goal だけ）。始めようとした名前（コースとシーン）は、結果とは別に読める（`Usecase#course()`／`scene()`。結果に載せることもできる）。
- シーンから始めたとき（`R.…シーン(値)`）は、`[X, Y]` にできる。
- **そちらの検査（定義の `@next` と、通った並びを比べる）を、Java の入口からの場合に、`[Y]`（＋始めの名前）で通せるか。** 通せないなら、何があれば通せるか。

### 3.2 `kind` と、権限の表の置き場

| 案 | 形 | 良い所 | 悪い所 |
| --- | --- | --- | --- |
| (i) ライブラリが持つ | `Actor` に `String kind()`。`register` に表を渡し、ライブラリの `authorize` が引く | TS と同じ作り。枠を通らない委譲にも、効く | `kind` が文字（型で絞れない）。表を渡す口が、公開の型に増える |
| (ii) 生成物が持つ | ライブラリは `kind` を知らない。枠の `authorize`（final の予定と聞いた）が、生成物の表を引く | `kind` を enum にできる。ライブラリは小さいまま | 枠を通らない委譲（手で書いた `ScenarioDelegate`、包む委譲）には、表が効かない |

- こちらの見立ては (ii) 寄り。ただ、(ii) の「枠を通らない委譲に効かない」を、そちらがどう見るかを聞きたい（`R` の `usecaseFrom` が `set` するのは、`Delegates` の `Supplier` が返すもの。型は `ScenarioDelegate<S, D>` なので、枠を継いでいなくても渡せる）。
- どちらでも、「表と、委譲の `authorize` の AND」「入口の確かめは、開始のシーンだけ」は、TS と同じにできる。

### 3.3 `Actor#isAuthorizedTo`

TS は消した。Java も消すと、`Actor` は、印だけの interface になる。そちらの雛形（`FrontendOnlyDelegate` と、枠の `authorize`）が、今これを呼んでいる。消してよいか、残したいか。

### 3.4 行き先を書く場所

そちらの要望（行き先を書く場所が、シーンごとに決まっている）は、枠が `unauthorized` を名前の `switch` で振り分け、入口のシーンごとのメソッドを手で書く形で、満たせる見込み。2 節のシグネチャ（名前だけを受け取る）で、足りるか。

### 3.5 入口でないシーンを、外から始めさせない

今は、枠の `entry` が知らない名前を `SceneNotFound` にする（流したときの `Failure(NoSuchScene)`）。権限の確かめが先なので、権限の無い相手には、拒否が先に返る。TS は、作る時点で `undefined`。Java も、作る時点で空にしたければ、生成物の `R` の `switch` に、コースとシーンの段を足す形になる。どちらにするか。

## 4. 進め方

- 形が決まったら、こちらのユーザーに、公開の型の名前とシグネチャを確かめてから、実装する。
- 実装すると、`authorize` の引数が変わるので、そちらの枠と、試作が、同時に直すまでコンパイルできなくなる。入れる時を、合わせたい。
