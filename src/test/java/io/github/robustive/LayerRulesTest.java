package io.github.robustive;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaField;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;

/**
 * 層の守り（CLAUDE.md の「本体（src/main）は、JDK だけを読む」）。実行の仕組みは、JDK だけを読む。JDK の中でも、DB と HTTP の型を読まない。
 * 非同期の型は、{@link Usecase#interactedByAsync} の返り値だけに使う（振る舞いの側、{@link Scenario} と {@link ScenarioDelegate}
 * は、止めて待つ形。非同期の型に染まらないように）。モジュールの依存（build.gradle.kts）が守る分も、ここで重ねて確かめる。
 */
class LayerRulesTest {

  private static final JavaClasses MAIN =
      new ClassFileImporter()
          .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
          .importPackages("io.github.robustive");

  /** 非同期の型 */
  private static final Set<String> ASYNC =
      Set.of(
          "java.util.concurrent.Future",
          "java.util.concurrent.CompletableFuture",
          "java.util.concurrent.CompletionStage",
          "java.util.concurrent.Flow");

  /** 非同期の型を使ってよい、ただ 1 つのメソッド */
  private static final String ASYNC_METHOD = "interactedByAsync";

  private static boolean isAsync(JavaClass type) {
    return ASYNC.contains(type.getName())
        || type.getAllRawSuperclasses().stream().anyMatch(t -> ASYNC.contains(t.getName()))
        || type.getAllRawInterfaces().stream().anyMatch(t -> ASYNC.contains(t.getName()));
  }

  @Test
  void JDKだけを読む() {
    classes()
        .that()
        .resideInAPackage("io.github.robustive..")
        .should()
        .onlyDependOnClassesThat()
        .resideInAnyPackage("io.github.robustive..", "java..")
        .because("実行の仕組みは、JDK だけを読む（CLAUDE.md）")
        .check(MAIN);
  }

  @Test
  void DBとHTTPの型を読まない() {
    noClasses()
        .that()
        .resideInAPackage("io.github.robustive..")
        .should()
        .dependOnClassesThat()
        .resideInAnyPackage("java.sql..", "javax.sql..", "java.net..", "com.sun.net.httpserver..")
        .because("実行の仕組みは、Spring、DB、HTTP の型を、読み込まない（CLAUDE.md）")
        .check(MAIN);
  }

  @Test
  void Usecaseのほかは_非同期の型を持たない() {
    noClasses()
        .that()
        .resideInAPackage("io.github.robustive..")
        .and()
        .doNotHaveFullyQualifiedName(Usecase.class.getName())
        .should()
        .dependOnClassesThat()
        .haveFullyQualifiedName("java.util.concurrent.Future")
        .orShould()
        .dependOnClassesThat()
        .haveFullyQualifiedName("java.util.concurrent.CompletableFuture")
        .orShould()
        .dependOnClassesThat()
        .haveFullyQualifiedName("java.util.concurrent.CompletionStage")
        .orShould()
        .dependOnClassesThat()
        .haveFullyQualifiedName("java.util.concurrent.Flow")
        .because("振る舞いの側（Scenario、ScenarioDelegate）は、止めて待つ形で書く。非同期の型は、Usecase#interactedByAsync だけ")
        .check(MAIN);
  }

  @Test
  void Usecaseでも_interactedByAsyncのほかの公開の口は_非同期の型を出さない() {
    methods()
        .that()
        .areDeclaredIn(Usecase.class)
        .and()
        .arePublic()
        .and()
        .doNotHaveName(ASYNC_METHOD)
        .should(
            new ArchCondition<JavaMethod>("非同期の型を、返り値と引数に使わない") {
              @Override
              public void check(JavaMethod method, ConditionEvents events) {
                boolean async =
                    isAsync(method.getRawReturnType())
                        || method.getRawParameterTypes().stream().anyMatch(LayerRulesTest::isAsync);
                events.add(
                    new SimpleConditionEvent(method, !async, method.getFullName() + " が、非同期の型を使う"));
              }
            })
        .because("非同期の型を使ってよいのは、Usecase#interactedByAsync の返り値だけ")
        .check(MAIN);
  }

  @Test
  void Usecaseのフィールドは_非同期の型を持たない() {
    var usecase = MAIN.get(Usecase.class);
    for (JavaField field : usecase.getFields()) {
      if (isAsync(field.getRawType())) {
        throw new AssertionError(field.getFullName() + " が、非同期の型を持つ");
      }
    }
  }

  @Test
  void interactedByAsyncは_CompletableFutureを返す() {
    methods()
        .that()
        .areDeclaredIn(Usecase.class)
        .and()
        .haveName(ASYNC_METHOD)
        .should()
        .haveRawReturnType(CompletableFuture.class)
        .andShould()
        .bePublic()
        .check(MAIN);
  }
}
