package io.github.robustive;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

/**
 * 層の守り（CLAUDE.md の「本体（src/main）は、JDK だけを読む」）。実行の仕組みは、JDK だけを読む。JDK の中でも、DB と
 * HTTP の型を読まない。非同期の型を持たない（止めて待つ形。振る舞いが、非同期の型に染まらないように）。モジュールの依存（build.gradle.kts）が守る分も、ここで重ねて確かめる。
 */
class LayerRulesTest {

  private static final JavaClasses MAIN =
      new ClassFileImporter()
          .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
          .importPackages("io.github.robustive");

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
  void 非同期の型を持たない() {
    noClasses()
        .that()
        .resideInAPackage("io.github.robustive..")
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
        .because("止めて待つ形で書く。非同期の型を、持たない（振る舞いが、非同期の型に染まらないように）")
        .check(MAIN);
  }
}
