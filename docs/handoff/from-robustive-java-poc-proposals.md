# 提案書: 試作で使ってみて分かったこと（robustive-java 向け）

最終更新: 2026-12-16（初めて書いた。試作を、手元の robustive-java に切り替えた結果）

- 宛先: robustive-java のリポジトリで作業する人、エージェント
- 出した所: robustive-java-poc（ブランチ `use-robustive-java`。切り替える前は、タグ `poc-complete`）
- 読んだライブラリ: `e585863`（指示書 `docs/handoff/to-robustive-java-poc.md` を書いたコミット。コードは `f891c15` と同じ、と指示書にある）
- もとの頼み: robustive-java の `docs/handoff/to-robustive-java-poc.md` の 7 節（「知らせてほしいこと」）への答え
- 試作の側の決めと形: `docs/SPEC.md` の 6.13 節、D-46

**初めに: ライブラリの不備は、見つかっていない。** 下の提案は、どれも、「あれば、利用側が楽になる」という要望か、ライブラリの外（生成物の形、robustive-d の読み方、公開までの間の入れ方）の話。Robustive-ts（手元の 1.2.0）と見比べて、Java 版だけが劣る所は、無かった。直すかどうかは、robustive-java の側で決める。

「確かめた」は、試作で、動かして見たこと。「読んだだけ」は、そう書く。

## 1. 頼まれた 4 つへの答え

| 頼まれたこと（指示書の 7 節） | 答え |
| --- | --- |
| 試作の試験が守っている動きで、ライブラリでは答えが変わるもの | **無い**（確かめた）。`yarn check:all` 0、Java の試験 413 件（本物の PostgreSQL つき。飛ばし 0）、比べる試験（同じ台本を、TypeScript と Java に送って、答えと DB の中身を比べる）が、通った。外へ出ない所で、変わったのは 2 つ: `NotImplementedYet` の文（`NotImplementedYet: <場所>`）と、完了のログの `error` の名前（`NotWritten` → `NotImplementedYet`。今は、書き残しが無いので、出ない） |
| 生成物の形で、作りにくい、書きにくい所 | 2 節の提案 1、3 節 |
| 足りない口 | 2 節の提案 2（試験の側だけ） |
| composite build の困りごと | **無い**（確かめた）。指示書の 2.1 節の形のまま、組み立てと試験が通った。`spotlessApply` は、ライブラリの側のビルドに触らない。IDE の補完は、見ていない。Docker は、4 節 |

## 2. ライブラリへの提案（要望）

### 提案 1: 委譲が、プロダクトのアクターの型で、受けられるようにする

- **今**: `ScenarioDelegate<S, D>` の `next`、`entry`、`authorize` は、アクターを `io.github.robustive.Actor` で受ける。試作のアクターは、sealed interface（だれでもない人、サインインした人、Chat Master、サービス）で、振る舞いは、`switch` で、種別を漏れなく分けたい。そのために、生成の枠（`<Usecase>BehaviorBase`）が、`instanceof` で、プロダクトのアクターに狭めてから、シーンごとのメソッドに渡している（`productActor`。ほかのアクターなら、`IllegalStateException` → `BehaviorThrew` → 500）。
- **Robustive-ts では**: 同じ。`next<A extends IActor<NOCARE>>(to, actor: A, scenario)` で受け、プロダクトの側が `actor as unknown as Actor` とキャストしている（`src/implementation/shared/scenarioDelegate.ts`）。**Java 版は、`instanceof` で確かめる分、TS 版より安全。**
- **提案**: アクターの型引数を持たせる（`ScenarioDelegate<S, D, A extends Actor>`、`Usecase#interactedBy(A)` まで通す）と、枠の狭めが要らなくなり、違うアクターを渡すと、コンパイルで落ちる。型引数が 3 つになる代償と、`DelegateProvider`（`ScenarioDelegate<?, ?>` を返す）での扱いは、見ていない。ライブラリの仕様の 7 節の 1（「振る舞いの枠が、アクターを `Actor` の型で受ける形で、書きやすいか」）への答えは、「枠（生成物）が 1 か所で狭めれば、手書きの側は、困らない。枠が無い利用者は、振る舞いごとに `instanceof` を書くことになる」。
- **急ぎではない。** 今の形で、試作は、困っていない。

### 提案 2: 型の付いた「入口から始める」口を、公開する

- **今**: 入口（生の値）から始められるのは、`Robustive#usecaseFrom(…)` だけで、返るのは `Usecase<?, ?>`（結果は `InteractResult<?, ?>`、指示は `Object`）。`UsecaseFactory` の、入口から作る口は、パッケージの中だけ。
- **困った所**: 試験。振る舞いを 1 つ決めて、入口から流し、結果のシーンを、そのユースケースの型で確かめたい。試作は、試験の道具 3 か所（`application` の `Flows`、`backend` の `EntryRuns`、`dependencies` の `TransactionAcrossScenesPostgresTest`）で、結果を、未検査のキャストで、型に付け直している。
- **困っていない所**: HTTP の層。外から来た文字で引くので、型が付かないのは、当たり前（Robustive-ts の側も、`R[domain] as unknown as Record<…>` とキャストして引いている）。指示は、`instanceof ResponseDirective` で確かめている（違えば 500）。
- **提案**: `Robustive.UsecaseFactory<S, D>` に、公開の `startingFromEntry(String course, String sceneName, RawValues raw)`（`Usecase<S, D>` を返す）を置く。コースの型（生成物）を持っていれば、`R.messaging.listConversations` の所から、型の付いたまま、入口から流せる。

### 提案 3: 見本に、「全部のユースケースに、同じ後始末を付ける」書き方を足す

- 試作は、完了のログ（1 行の要約）を、全部のユースケースに付けるために、`DelegateProvider` の中で、委譲を包む委譲をかぶせた（指示書の 5 節の案のとおり）。包む委譲は、`next`、`entry`、`authorize` を、そのまま中へ回し、`complete` だけ、足す。
- ログに出す「始め方」（入口からか、道のコースとシーン）は、結果（`InteractResult`）には無いが、**包む側が、作るときに、値で渡せば足りた**（入口は、`usecaseFrom` を呼ぶ前に、道の名前を知っている）。Robustive-ts の側も、同じ（委譲を作るときに `{ entry: true }` を渡して、委譲が覚える）。初め、結果に始め方が無いことを、足りない口と書きかけたが、取り下げた。
- **提案**: この書き方（包む `DelegateProvider`）を、`examples/consumer` に、1 つ置く。中へ回すだけの委譲（4 つのメソッドを、中へ回す土台のクラス）を、ライブラリが持つと、利用側は、`complete` だけ書けばよくなる。

## 3. 生成物の形（robustive-harness-ts と、robustive-d への申し送り）

ライブラリの話ではない。生成の道具（`scaffold`）と、robustive-d の読み方を決めるときの材料。

### 3.1 コースの型が、シーンを作る所

- **見本**（`examples/consumer` の `ListConversationsCourses`）: メソッドが、値を受けて、中で、シーンの record を作る（`R.…システムは参加している会話の一覧を取得する(accountId)`）。Robustive-ts の `R.…シーン(値)` と、同じ書き味。
- **試作の決まり**（`docs/SPEC.md` の 6.12 節）: シーンの record を作るのは、振る舞いのクラス（`<Usecase>Behavior`）の中だけ。robustive-d が、振る舞いを、実行せずに、字面で読む（メソッドの名前 = 今のシーン。その中の `new <Usecase>.<シーン>(…)` = 進む先）ので、ほかの所でシーンを作ると、嘘の線になる。試験（`LayerRulesTest`）が、守っている。
- **試作が取った形**: コースの型のメソッドは、**シーンを引数で受ける**（`basics.システムは…(new ListConversations.システムは…(accountId))`）。決まりを、緩めない側。書き味は、見本より、1 段、長い。今、製品のコードに、コースの型から流す所は、無い（Usecase API は、`usecaseFrom` を通る）。
- **決める点**: コースの型（生成物）を、robustive-d が読む対象から外す、と決めれば、見本の形のままでよい（生成物は、振る舞いではないので、線にしない）。そのとき、試作の守りの試験も、生成物のフォルダを外す形に直す。

### 3.2 枠と、`Delegates`

| 所 | 試作でしたこと | 申し送り |
| --- | --- | --- |
| 枠の `authorize` | `final` にした（見本は、`final` でない） | 権限 → 入口 → 本体の順を、手書きの側で崩せないように。生成物の既定を、どちらにするか |
| 枠が受けるアクター | 提案 1 のとおり、枠が、プロダクトのアクターに狭める | アクターの型の名前を、生成の道具の設定で、受ける要がある |
| フロントの中だけのユースケース（Java に、シーンの型が無い） | `R` に登録した。シーンの型は、ライブラリの `Scene`、委譲は、入口を持たず、`authorize` だけ書く（`FrontendOnlyDelegate`）。`Delegates` には、欄を持たせず、`delegateFor` の中で、直に作る。コースの型は、持たない | 答えの順（だれでもない人は 401 → 無いシーン 404）と、完了のログを、TypeScript の側と同じにするため。素の `Scene` で登録できたので、ライブラリの側は、足すものが無い。生成の道具が、この種のユースケースを、どう出すかを、決める |
| `Delegates` の `delegateFor` | 名前（`ドメイン.ユースケース`）への `switch`。文字の `switch` なので、`default`（登録に無い名前は `IllegalStateException`）が要る | 仕様のとおり。足し忘れは、コンパイルでは落ちないので、試作は、試験（一覧の全部の名前が、`R` に登録されていて、`Delegates` が、正しい欄の委譲を返す）で落としている。生成物なら、要らない |
| `Requirements` | 置いていない（使う所が無い。振る舞いは、要求のたびに、`Delegates` で作る） | — |
| 口の束（試作の、前の生成物 `BehaviorDependencies`） | 無くした。配線が、`Delegates` の欄ごとに、`() -> new <Usecase>Behavior(deps)` を渡す | ユースケースを足すと、配線が、コンパイルで落ちる役は、`Delegates` の欄が持つ |

## 4. 公開までの間の、入れ方

- **Docker**（確かめた）: 指示書の 2.3 節の案 A で、絵を作れた（`docker build --build-context robustive-java=../robustive-java -f java/backend/Dockerfile …`。Dockerfile で `COPY --from=robustive-java . /workspace/robustive-java/`、`-ProbustiveJavaDir=/workspace/robustive-java`）。起こして、`/api/health` と、入口が答えた。
- **提案**: ライブラリのリポジトリに、`.dockerignore`（`build/`、`.gradle/`、`.git`）を置く。今は、足した文脈で、それらも送られる（試作は、絵の中で、写したあとに消している。送る量は、減らない）。Maven Central に出れば、要らなくなる。
- 隣にフォルダが無いときは、座標が引けず、組み立てが落ちる（指示書の形のとおり。誤りの出方は、見ていない）。

## 5. 見ていないこと

- Robustive-ts 1.3.0 の `usecaseFrom`（手元は 1.2.0。見比べたのは、1.2.0 と、試作の TypeScript の入口）。
- `interactedByAsync`（試作は、同期の `interactedBy` だけを使う。仮想スレッドは、Tomcat と、試作の側の裏での実行が作る）。
- `Requirements` で、振る舞いを持つ `Scenario` を登録する形。`R.…シーン(値).set(delegate)` で、製品のコードから流す形（試験の道具だけが、使う）。
- IDE の補完。試作の CI（無い）。
