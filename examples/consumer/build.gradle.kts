// 利用側の見本。雛形の形のコード（シーンの型、始めてよいかを確かめる関数、振る舞いをつなぐクラス、振る舞いの表、手書きの振る舞い、骨組み）を、別のパッケージ（example）で書き、
// シナリオを流す。`./gradlew -p examples/consumer run` で、流れを標準出力に出す。

plugins {
  application
  alias(libs.plugins.spotless)
}

java {
  // JDK は、Gradle を動かす JDK（JAVA_HOME）か、手元に入っているものから探す。取りには行かない（gradle.properties）
  toolchain { languageVersion = JavaLanguageVersion.of(libs.versions.java.get().toInt()) }
}

application { mainClass = "example.presentation.Main" }

tasks.withType<JavaCompile>().configureEach { options.encoding = "UTF-8" }

tasks.withType<Test>().configureEach {
  useJUnitPlatform()
  testLogging { events("skipped", "failed") }
}

dependencies {
  // ソースの道を書かない。座標だけ（composite build のあいだは、settings.gradle.kts の includeBuild が、根のプロジェクトに置き換える）
  implementation("io.github.robustive:robustive-java:0.1.0-SNAPSHOT")

  testImplementation(libs.junit.jupiter)
  testImplementation(libs.assertj.core)
  testImplementation(libs.archunit)
  testRuntimeOnly(libs.junit.platform.launcher)
}

// 整形の検査（根と同じ設定）。`check` に入る
spotless {
  java {
    target("src/**/*.java")
    // 日本語の javadoc に、空白が入るので、javadoc は整えない
    googleJavaFormat(libs.versions.google.java.format.get()).formatJavadoc(false)
  }
}
