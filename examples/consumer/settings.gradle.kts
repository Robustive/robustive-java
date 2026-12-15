// 利用側の見本。このリポジトリのライブラリを、別の Gradle のプロジェクトから、依存として読む（docs/SPEC.md の D-9）。
// 根の settings.gradle.kts には include しない（独り立ちしたプロジェクト）。流し方: 根で `./gradlew -p examples/consumer check`

pluginManagement {
  repositories {
    gradlePluginPortal()
    mavenCentral()
  }
}

dependencyResolutionManagement {
  repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
  repositories { mavenCentral() }
  // 道具の版は、根の版のカタログを読む（2 か所に書かない）
  versionCatalogs { create("libs") { from(files("../../gradle/libs.versions.toml")) } }
}

rootProject.name = "robustive-java-consumer"

// このライブラリを、ソースから組み立てて読む（composite build）。依存は、build.gradle.kts に座標で書く。
// 公開したあとは、この 1 行を消すだけで、Maven Central から読む形になる。
includeBuild("../..")
