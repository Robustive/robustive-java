// 1 つのモジュールのライブラリ。版は gradle/libs.versions.toml の 1 か所に持つ。

pluginManagement {
  repositories {
    gradlePluginPortal()
    mavenCentral()
  }
}

dependencyResolutionManagement {
  repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
  repositories { mavenCentral() }
}

rootProject.name = "robustive-java"
