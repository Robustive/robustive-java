# 頼み: `R` に、型の付いた `usecaseFrom` を生成する（robustive-harness-ts 向け）

最終更新: 2026-12-16（返事を受けた。頭に、結果を書いた）

> **済み。** 先方が作った（返事の写し: [from-robustive-harness-ts-typed-usecase-from.md](./from-robustive-harness-ts-typed-usecase-from.md)）。名前は `usecaseFrom`。**7 節の 3 は、こちらの案と違い、`R.Delegates` から `delegateFor` を外した**（`DelegateProvider` を実装しない）。6 節の 3 つめの例（`(DelegateProvider) delegates`）は、コンパイルの誤りになる。下は、出した時点の頼みの記録。こちらの決定は、SPEC の D-19。
>
> **その後（2026-12-17、D-20）**: ライブラリの `Robustive#usecaseFrom`（2 つ）と `DelegateProvider` は、消した。下の本文は、頼んだ時点のまま（ライブラリの口と並べる話は、もう当たらない）。今の形は、[to-robustive-harness-ts.md](./to-robustive-harness-ts.md) の 10.4 節。

- 宛先: robustive-harness-ts（ユーザーの手元では `robustive-d/`。`scaffold` の Java の雛形を作るセッション）
- 出どころ: robustive-java（ユーザーの手元では、隣の `robustive-java/`。**まだ push も公開もしていない**）
- 前の文書: [to-robustive-harness-ts.md](./to-robustive-harness-ts.md)（公開の型と、雛形の形）。そちらの返事 `docs/handoff/robustive-java-scaffold-shape.md`
- ライブラリの版: `9601da3` より後ろ（`UsecaseFactory#usecaseFrom` が公開になっている。SPEC の D-17）
- 正: このリポジトリの `docs/SPEC.md`。雛形の形の正は、そちらの `docs/specifications/scaffold-java.md`

## 1. 頼むこと

**`scaffold` が作る `R` に、名前と生の値から、型の付いたまま `Usecase` を作るメソッドを、足してほしい。** ユーザーが、足すと決めた。

```java
// R（生成物）に足す
public Optional<Usecase<?, ResponseDirective>> usecaseFrom(
    String domain, String usecase, String course, String sceneName, RawValues raw, Delegates delegates)
```

今の雛形は、そのままでも動く。足すだけで、今ある生成物の形は、変えない。

## 2. なぜ要るか

今、HTTP の層が使うのは、ライブラリの口（`Robustive#usecaseFrom(…, DelegateProvider)`）。名前が全部、文字なので、`Usecase<?, ?>` が返る。

```java
// 今
Usecase<?, ?> usecase = r.usecaseFrom(domain, name, course, sceneName, raw, delegates).orElseThrow();
InteractResult<?, ?> result = usecase.interactedBy(actor);
Object directive = …;                                          // 指示の型が消える
if (!(directive instanceof ResponseDirective d)) { … }         // 実行時に確かめる（試作は、違えば 500）
```

残っている穴は、2 つ。

1. 指示の型が消える（上の `instanceof`）。
2. ライブラリの中に、未検査のキャストが 1 つある（名前から引いた委譲を `set` する所。ライブラリは、プロダクトの型を知らないので、無くせない）。

`R`（生成物）は、ユースケースごとの具体の型を、字面で知っている。`R` の中で、名前で振り分ければ、どちらも無くせる。

```java
// 足したあと
Usecase<?, ResponseDirective> usecase = r.usecaseFrom(domain, name, course, sceneName, raw, delegates).orElseThrow();
InteractResult<?, ResponseDirective> result = usecase.interactedBy(actor);
ResponseDirective directive = …;                               // instanceof が要らない
```

振る舞いとユースケースの取り違えは、今の形でも、`Delegates` のフィールドの型で止まっている。そこは、変わらない。

## 3. ライブラリの側で足したもの

```java
// io.github.robustive.Robustive.UsecaseFactory<S, D>
public Usecase<S, D> usecaseFrom(String course, String sceneName, RawValues raw);
```

- 生の値から、入口から始める `Usecase` を作る。最初の 1 歩で、委譲の `entry` が呼ばれる（`startsFromEntry()` が true）。
- `Robustive#usecaseFrom` で作ったものと、流したときの動きは同じ。違いは、`Usecase<S, D>` が返り、型の付いた委譲を `set` できること。
- コースとシーンの名前は、作るときには確かめない。流すと、失敗の結果（`FailureReason.NoSuchScene`）になる。
- `course`、`sceneName`、`raw` のどれかが null なら、`NullPointerException`。
- 足しただけ。ほかの公開の型とシグネチャは、変わっていない。

## 4. 生成する形

図書館の見本（`examples/app-java/java/`。ドメイン `lending`、ユースケース 3 つ）で書く。`// 足す` の所が、新しい。

```java
public final class R extends Robustive {

  public final Lending lending;

  // コンストラクタ、Requirements、Delegates は、今のまま

  // 足す
  public Optional<Usecase<?, ResponseDirective>> usecaseFrom(
      String domain, String usecase, String course, String sceneName, RawValues raw, Delegates delegates) {
    Objects.requireNonNull(delegates, "delegates");
    return switch (domain) {
      case "lending" ->
          switch (usecase) {
            case "borrowBook" ->
                Optional.of(
                    this.lending.borrowBookFactory
                        .usecaseFrom(course, sceneName, raw)
                        .set(delegates.lending().borrowBook().get()));
            case "returnBook" ->
                Optional.of(
                    this.lending.returnBookFactory
                        .usecaseFrom(course, sceneName, raw)
                        .set(delegates.lending().returnBook().get()));
            case "remindOverdueLoans" ->
                Optional.of(
                    this.lending.remindOverdueLoansFactory
                        .usecaseFrom(course, sceneName, raw)
                        .set(delegates.lending().remindOverdueLoans().get()));
            case null, default -> Optional.empty();
          };
      case null, default -> Optional.empty();
    };
  }

  public final class Lending {
    public final BorrowBookCourses borrowBook;
    public final ReturnBookCourses returnBook;
    public final RemindOverdueLoansCourses remindOverdueLoans;

    // 足す: register の結果を、R も持つ（今は、コースの型に渡すだけ）
    private final UsecaseFactory<BorrowBook, ResponseDirective> borrowBookFactory;
    private final UsecaseFactory<ReturnBook, ResponseDirective> returnBookFactory;
    private final UsecaseFactory<RemindOverdueLoans, ResponseDirective> remindOverdueLoansFactory;

    private Lending(Requirements.Lending requirements) {
      this.borrowBookFactory = register("lending", "borrowBook", requirements.borrowBook());
      this.borrowBook = new BorrowBookCourses(this.borrowBookFactory);
      // returnBook、remindOverdueLoans も同じ
    }
  }
}
```

`Robustive.UsecaseFactory` は、`R` が `Robustive` を継いでいるので、`UsecaseFactory` と書ける。

## 5. 動きの決まり（ライブラリの口と、揃える所）

ライブラリの `Robustive#usecaseFrom(…, DelegateProvider)` と、呼ぶ側から見た動きを、揃えてほしい。

| 場合 | 動き | ライブラリの口 |
| --- | --- | --- |
| ドメインかユースケースが、登録に無い | 空を返す。`Supplier` は、1 つも呼ばない | 同じ |
| ドメインかユースケースが null | 空を返す（`switch` に `case null, default` が要る。無いと `NullPointerException`） | 同じ（空） |
| `delegates` が null | 名前に関わらず `NullPointerException` | 同じ |
| 名前が見つかった | そのユースケースの `Supplier` だけを、ちょうど 1 回呼び、返った委譲を `set` する | 同じ |
| `Supplier` が null を返した | `NullPointerException`（`Usecase#set` が断る） | 同じ（文は違う） |
| コースかシーンの名前が無い | 作るときには投げない。流すと `NoSuchScene` の失敗 | 同じ |
| `course`、`sceneName`、`raw` が null | 名前が見つかったときだけ `NullPointerException` | 同じ |
| id | 呼ぶたびに新しい。決めたいときは、返った `Usecase` に `withId` | 同じ |

載せるのは、今の `R` に載っているユースケース（言語をまたぐもの）と同じ。

## 6. 確かめたこと、確かめていないこと

- **確かめた**: 4 節の形の振り分けが、未検査のキャストも `@SuppressWarnings` も無しで、コンパイルでき、流れる。こちらの試験 `src/test/java/io/github/robustive/UsecaseFactoryUsecaseFromTest.java`（`Robustive` を継いだ試験用のクラスに、手で書いた。ユースケース 2 つ。指示を `ResponseDirective` の型のまま読む。登録に無い名前は空）。根の試験 114 件、失敗 0。
- **確かめた**: ライブラリの口と、同じ名前で並べても、コンパイルできる（`javac -Xlint:all` で、誤りも警告も 0）。引数の型で、呼び分けられる。

```java
r.usecaseFrom(domain, name, course, sceneName, raw, delegates);                    // R.Delegates を渡す → 生成物の口。Usecase<?, ResponseDirective>
r.usecaseFrom(domain, name, course, sceneName, raw, (d, u) -> someDelegate);       // ラムダを渡す → ライブラリの口。Usecase<?, ?>
r.usecaseFrom(domain, name, course, sceneName, raw, (DelegateProvider) delegates); // 型を広げて渡す → ライブラリの口
```

- **確かめていない**: `case null, default` を入れた形のコンパイル（試験で書いた形には、入れていない。Java 21 からの構文）。道具で作りやすいか。ユースケースが多いとき（数十）の、メソッドの長さ。本物の雛形に足して、そちらの見本の試験で流すこと。

## 7. 決めてほしいこと

1. **メソッドの名前。** こちらの案は、ライブラリと同じ `usecaseFrom`（`R.Delegates` を渡せば、型の付いたほうが、選ばれる。呼ぶ側は、今の 1 行を変えずに、型が付く）。同じ名前で、返る型が違う口が 2 つ並ぶのが紛らわしい、と見るなら、別の名前にしてよい。決めたら、知らせてほしい。
2. **指示の型が、ユースケースごとに違うことがあるか。** 返り値に `ResponseDirective` と書けるのは、全部のユースケースの指示が、同じ型のとき。今の雛形は、そうなっている、と読んだ。違うことがあるなら、返り値の形を、相談したい。
3. **`Delegates.delegateFor` を残すか。** 生成物の口は、`delegateFor` を通らない（`Supplier` を直に呼ぶ）。`Delegates` が `DelegateProvider` を実装しなくなると、ライブラリの口に渡せなくなる。こちらの案は、残す（どちらの口でも使える）。

## 8. 知らせてほしいこと

- 生成できたか。作りにくい所。
- 決めた名前と、形（こちらの見本と、試作向けの文書を、合わせて直す）。
