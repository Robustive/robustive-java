# 利用側の見本（examples/consumer）

このライブラリ（robustive-java）を、別の Gradle のプロジェクトから依存として読み、雛形（robustive-harness-ts の `scaffold`）が作る形のコードで、ユースケースを 1 つ流す見本。

- 題材: 会話の一覧を見る（`messaging.listConversations`）。
- 生成物に当たるファイル（`R`、`…Usecase`、`…Authorizer`、`…Delegate`、`BehaviorDelegates`）は、雛形の形に揃えて、手で書いたもの（道具の出力そのものではない）。
- 決定の正は、`docs/SPEC.md`（層の分け方は D-50、手書きの形と権限の行き先は D-51）。

## 流し方

リポジトリの根で流す。JDK 25 を `JAVA_HOME` で指す。

```bash
./gradlew --no-watch-fs -p examples/consumer check   # 試験
./gradlew --no-watch-fs -p examples/consumer run     # 流れを出力する
```

## 層とパッケージ

`src/main/java/example/` の下を、4 つの層に分けている。層の向きは、試験 `LayerRulesTest`（ArchUnit）が守る。

| 層 | パッケージ | 置くもの | 読んでよい層 |
|---|---|---|---|
| Domain | `domain` | `actors`（アクター）、`models`（値）、`repositories`（外の口の interface）、`usecases`（`R`、シーンの定義、権限の表） | なし |
| Infrastructure | `dependencies` | `domain.repositories` の実装 | `domain` |
| Application | `implementation` | `behaviors`（`BehaviorDelegates`、`<Usecase>Delegate`、手書きの `<Usecase>Behavior`） | `domain` |
| Presentation | `presentation` | `Service`（要求ごとの入口）、`Main` | どれも |

## アクター

アクターは 3 種類（`domain/actors/SampleActor.java`）。権限の表（`ListConversationsAuthorizer`）は、種別（`ActorKind`）で引く。

| アクター | 種別 | 意味 | 会話の一覧 |
|---|---|---|---|
| `Nobody` | `nobody` | サインインしていない人 | 断られる。サインインを求めるゴールで終わる（401） |
| `SignedIn` | `member` | サインインした会員 | 始められる（200） |
| `Guest` | `guest` | **サインインは済んでいて、名義（`accountId`）を持つが、このユースケースを始める権限が無い種別の人** | 断られる。権限なしの失敗で終わる（403） |

`Guest` は、サインインしていない来訪者ではない。「サインイン済みの、別の種別のアクターが、ほかのアクター向けの入口を叩いた」ときの例として置いている。サインインしていない人は `Nobody`。

## 権限で断られたとき

断られたときの行き先は、手書きの `ListConversationsBehavior` の `unauthorized` に書く。

```java
public final Unauthorized unauthorized = new Unauthorized() {
  @Override
  public Context<ListConversations, ResponseDirective> システムは参加している会話の一覧を取得する() {
    if (actor.kind() == ActorKind.nobody) {
      return withStatus(new ListConversations.Goals.サインインしていない場合_システムはサインインを求める(), 401);
    }
    return null;
  }
};
```

- ゴールを返すのは、`nobody` だけ。サインインすれば始められるようになる（状態が変わる）のは、サインインしていない人だけだから。
- ほかの種別（`guest`）には、行き先が無い（`null`）。ライブラリは、権限なしの失敗 `FailureReason.NotAuthorized` で終える。`Service` が、これを 403 にする。

## `run` で出るもの

| 場面 | アクター | 結果 | 状態の番号 |
|---|---|---|---|
| 書いてある振る舞い | `SignedIn` | 会話の一覧を表示するゴール | 200 |
| 骨組みのまま（まだ書いていない） | `SignedIn` | 失敗 `NotImplementedYet` | 500 |
| 権限が無い | `Nobody` | サインインを求めるゴール | 401 |
| 権限が無い | `Guest` | 失敗 `NotAuthorized` | 403 |
| 外から来た名前が、一覧に無い | — | ユースケースが見つからない | 404 |
