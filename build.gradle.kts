// 実行の仕組み（Robustive の Java 版）。本体は JDK だけを読む。Spring、DB、HTTP を読まない（層の守りは LayerRulesTest）。
// 公開（publish、署名）の設定は、まだ置かない。

plugins {
  `java-library`
  alias(libs.plugins.spotless)
}

group = "io.github.robustive"

// 公開の前のビルドの版は、次に出す版に -SNAPSHOT を付ける（docs/SPEC.md の D-10）
version = "0.1.0-SNAPSHOT"

java {
  // JDK は、Gradle を動かす JDK（JAVA_HOME）か、手元に入っているものから探す。取りには行かない（gradle.properties）
  toolchain { languageVersion = JavaLanguageVersion.of(libs.versions.java.get().toInt()) }
}

tasks.withType<JavaCompile>().configureEach { options.encoding = "UTF-8" }

tasks.withType<Test>().configureEach {
  useJUnitPlatform()
  testLogging { events("skipped", "failed") }
}

dependencies {
  testImplementation(libs.junit.jupiter)
  testImplementation(libs.assertj.core)
  testImplementation(libs.archunit)
  testRuntimeOnly(libs.junit.platform.launcher)
}

// 整形の検査。`check` に入る（直すときは `./gradlew spotlessApply`）
spotless {
  java {
    target("src/**/*.java")
    // 日本語の javadoc に、空白が入るので、javadoc は整えない
    googleJavaFormat(libs.versions.google.java.format.get()).formatJavadoc(false)
  }
}
