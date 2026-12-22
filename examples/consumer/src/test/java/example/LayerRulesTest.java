package example;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

/**
 * 利用側の見本の、層の向き（docs/SPEC.md の D-50）。{@code domain} は、ほかの層を読まない。{@code implementation} と
 * {@code dependencies} は、{@code domain} だけを読む（互いに読まない）。{@code presentation} は、どれも読める。
 */
class LayerRulesTest {

  private static final JavaClasses MAIN =
      new ClassFileImporter()
          .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
          .importPackages("example");

  @Test
  void domainは_ほかの層を読まない() {
    noClasses()
        .that()
        .resideInAPackage("example.domain..")
        .should()
        .dependOnClassesThat()
        .resideInAnyPackage(
            "example.dependencies..", "example.implementation..", "example.presentation..")
        .because("Domain 層は、ほかの層を読まない（D-50）")
        .check(MAIN);
  }

  @Test
  void implementationは_dependenciesとpresentationを読まない() {
    noClasses()
        .that()
        .resideInAPackage("example.implementation..")
        .should()
        .dependOnClassesThat()
        .resideInAnyPackage("example.dependencies..", "example.presentation..")
        .because("Application 層（implementation）は、domain だけを読む（D-50）")
        .check(MAIN);
  }

  @Test
  void dependenciesは_implementationとpresentationを読まない() {
    noClasses()
        .that()
        .resideInAPackage("example.dependencies..")
        .should()
        .dependOnClassesThat()
        .resideInAnyPackage("example.implementation..", "example.presentation..")
        .because("Infrastructure 層（dependencies）は、domain だけを読む（D-50）")
        .check(MAIN);
  }
}
