// 実行の仕組み（Robustive の Java 版）。本体は JDK だけを読む。Spring、DB、HTTP を読まない（層の守りは LayerRulesTest）。
// 公開の設定は、Maven Central（Central Portal）に上げる所まで（docs/SPEC.md の D-54）。上げたものの公開は、人が Portal の画面で行う。
// ただし、タグ v<版> の push で起きた GitHub Actions は、上げてそのまま公開する（D-56。.github/workflows/publish.yml）。
// 鍵とトークンは、ここに置かない。Gradle の性質（~/.gradle/gradle.properties か環境変数）で渡す。

import com.vanniktech.maven.publish.JavaLibrary
import com.vanniktech.maven.publish.JavadocJar
import com.vanniktech.maven.publish.SourcesJar
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit
import java.util.jar.JarFile
import javax.inject.Inject
import javax.xml.parsers.DocumentBuilderFactory
import org.gradle.process.ExecOperations

// このビルドを始めた時刻（設定を読み始めた時刻）。jar の Build-Time は、これより前にならない（D-55。checkJarManifest が確かめる）
val buildStartedAt: Instant = Instant.now().truncatedTo(ChronoUnit.MILLIS)

plugins {
  `java-library`
  alias(libs.plugins.spotless)
  alias(libs.plugins.maven.publish)
}

group = "io.github.robustive"

// 公開の前のビルドの版は、次に出す版に -SNAPSHOT を付ける（docs/SPEC.md の D-10）。0.1.0 は、2026-12-23 に公開した（コミット e79b0fe）
version = "0.1.1-SNAPSHOT"

java {
  // JDK は、Gradle を動かす JDK（JAVA_HOME）か、手元に入っているものから探す。取りには行かない（gradle.properties）
  toolchain { languageVersion = JavaLanguageVersion.of(libs.versions.java.get().toInt()) }
}

tasks.withType<JavaCompile>().configureEach { options.encoding = "UTF-8" }

// javadoc は日本語。読む文字コードと、出す HTML の文字コードを、手元の設定に頼らず UTF-8 に決める
tasks.withType<Javadoc>().configureEach {
  options.encoding = "UTF-8"
  (options as StandardJavadocDocletOptions).apply {
    docEncoding = "UTF-8"
    charSet = "UTF-8"
  }
}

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

// 署名の鍵が、Gradle の性質で渡されているか（プラグインの文書にある 2 つの形: 中身で渡すか、鍵の束のファイルで渡すか）
val hasSigningKey =
  providers.gradleProperty("signingInMemoryKey").isPresent ||
    providers.gradleProperty("signing.keyId").isPresent

// GitHub Actions の上で、push されたタグから起きた実行か（D-56）。GitHub が置く環境変数を読む
val onGitHubActions = providers.environmentVariable("GITHUB_ACTIONS").orNull == "true"
val refType = providers.environmentVariable("GITHUB_REF_TYPE").orNull
val refName = providers.environmentVariable("GITHUB_REF_NAME").orNull

// 上げることと、公開することの守り（D-54、D-56）。実行のグラフができた時点（何かを上げる前）で落とす。
// 1. 上げてすぐ公開するタスク（プラグインが作る）は、GitHub Actions の上で、タグ v<版> の push から起きたときだけ通す
// 2. リリースの版（-SNAPSHOT で終わらない版）を、署名の鍵なしで Central へ上げるタスクは、失敗させる
val releaseImmediatelyTasks = listOf("publishAndReleaseToMavenCentral", "enableAutomaticMavenCentralPublishing")
val isSnapshot = version.toString().endsWith("-SNAPSHOT")
gradle.taskGraph.whenReady {
  val immediate = allTasks.filter { it.project == project && it.name in releaseImmediatelyTasks }
  if (immediate.isNotEmpty()) {
    val expectedTag = "v${version}"
    val reason =
      when {
        !onGitHubActions -> "手元からは流せない（GitHub Actions の上でだけ流す）"
        refType != "tag" -> "タグの push から起きた実行でない（GITHUB_REF_TYPE: ${refType ?: "無い"}）"
        refName != expectedTag -> "タグ ${refName ?: "（無い）"} と版 ${version} が合わない（タグは ${expectedTag} であること）"
        else -> null
      }
    if (reason != null) {
      throw GradleException(
        "${immediate.joinToString { it.path }} は、上げてすぐ公開するタスク。${reason}（D-56）。" +
          "手元から上げる口は publishToMavenCentral（上げるだけ。公開は Portal の画面で人が行う）"
      )
    }
  }
  val toCentral =
    allTasks.filterIsInstance<PublishToMavenRepository>().filter {
      it.project == project && it.repository.name == "mavenCentral"
    }
  if (toCentral.isNotEmpty() && !isSnapshot && !hasSigningKey) {
    throw GradleException(
      "リリースの版 ${version} を、署名の鍵なしで Central へ上げようとした（${toCentral.joinToString { it.path }}）。" +
        "鍵を Gradle の性質（signingInMemoryKey か signing.keyId）で渡す"
    )
  }
  // 3. リリースの版を、コミットが読めない、またはコミットしていない変更がある状態で Central へ上げるタスクは、失敗させる（D-55）
  if (toCentral.isNotEmpty() && !isSnapshot) {
    val commit = gitCommit().orNull
    if (commit == null || commit.endsWith("-dirty")) {
      val state = if (commit == null) "git が読めない" else "コミットしていない変更がある（${commit}）"
      throw GradleException(
        "リリースの版 ${version} を、${state}状態で Central へ上げようとした（${toCentral.joinToString { it.path }}）。" +
          "どのビルドかを指せない jar は、公開しない（D-55）。変更をコミットし、作業ツリーをきれいにしてから上げる"
      )
    }
  }
}

// 公開（docs/SPEC.md の D-54）。出すもの: 本体の jar、ソースの jar、javadoc の jar、POM（鍵があれば、それぞれの署名）
mavenPublishing {
  configure(JavaLibrary(javadocJar = JavadocJar.Javadoc(), sourcesJar = SourcesJar.Sources()))
  coordinates(group.toString(), "robustive-java", version.toString())

  // 既定は、上げる所まで（公開は、人が Portal で中身を見てから行う）。すぐ公開するのは
  // publishAndReleaseToMavenCentral を流したときだけで、それは上の守りが GitHub Actions のタグの実行に限る（D-56）
  publishToMavenCentral(automaticRelease = false)

  // 鍵が Gradle の性質で渡されているときだけ署名する。鍵が無くても `check` と `publishToMavenLocal` は通る
  if (hasSigningKey) {
    signAllPublications()
  }

  pom {
    name = "robustive-java"
    description = "The Robustive runtime for Java: a small library that depends only on the JDK."
    url = "https://github.com/Robustive/robustive-java"
    licenses {
      license {
        name = "The Apache License, Version 2.0"
        url = "https://www.apache.org/licenses/LICENSE-2.0.txt"
      }
    }
    // 開発者は、組織の名前だけ。個人の名前とメールは書かない（D-54。checkPom が確かめる）
    developers {
      developer {
        id = "robustive"
        name = "Robustive"
        url = "https://github.com/Robustive"
      }
    }
    scm {
      url = "https://github.com/Robustive/robustive-java"
      connection = "scm:git:git://github.com/Robustive/robustive-java.git"
      developerConnection = "scm:git:ssh://git@github.com/Robustive/robustive-java.git"
    }
  }
}

// POM の守り。Central が求める項目があり、メールが入っていないことを、生成した POM を読んで確かめる。`check` に入る
val checkPom =
  tasks.register("checkPom") {
    group = "verification"
    description = "生成した POM に、Central の必須の項目があり、email が無いことを確かめる"
    val generatePom = tasks.named<GenerateMavenPom>("generatePomFileForMavenPublication")
    inputs.files(generatePom)
    val pomFile = generatePom.map { it.destination }
    doLast {
      val file = pomFile.get()
      val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
      fun texts(path: List<String>): List<String> {
        var nodes = listOf(doc.documentElement as org.w3c.dom.Node)
        for (step in path) {
          nodes =
            nodes.flatMap { parent ->
              val children = parent.childNodes
              (0 until children.length).map { children.item(it) }.filter { it.nodeName == step }
            }
        }
        return nodes.map { it.textContent.trim() }
      }
      val required =
        listOf(
          listOf("name"),
          listOf("description"),
          listOf("url"),
          listOf("licenses", "license", "name"),
          listOf("licenses", "license", "url"),
          listOf("developers", "developer", "name"),
          listOf("scm", "url"),
          listOf("scm", "connection"),
          listOf("scm", "developerConnection"),
        )
      val missing = required.filter { path -> texts(path).none { it.isNotEmpty() } }
      val emails = doc.getElementsByTagName("email").length
      val problems = buildList {
        missing.forEach { add("無い: ${it.joinToString("/")}") }
        if (emails > 0) add("email が ${emails} 個ある（個人のメールは、POM に書かない。D-54）")
      }
      if (problems.isNotEmpty()) {
        throw GradleException("POM（${file}）が、公開の決まりを満たさない:\n  " + problems.joinToString("\n  "))
      }
    }
  }

tasks.named("check") { dependsOn(checkPom) }

// git のコミット（40 桁）。コミットしていない変更（未追跡のファイルを含む）があれば、末尾に -dirty。
// git が読めない（git が無い、リポジトリでない）ときは、値なし（測っていない値を、出さない。D-55）
abstract class GitCommitValueSource : ValueSource<String, GitCommitValueSource.Params> {
  interface Params : ValueSourceParameters {
    val workingDir: DirectoryProperty
  }

  @get:Inject abstract val execOperations: ExecOperations

  private fun git(vararg args: String): String? =
    try {
      val out = ByteArrayOutputStream()
      val result =
        execOperations.exec {
          workingDir = parameters.workingDir.get().asFile
          commandLine("git", *args)
          standardOutput = out
          errorOutput = ByteArrayOutputStream()
          isIgnoreExitValue = true
        }
      if (result.exitValue == 0) out.toString(Charsets.UTF_8) else null
    } catch (e: Exception) {
      null
    }

  override fun obtain(): String? {
    val head = git("rev-parse", "--verify", "HEAD")?.trim() ?: return null
    if (!Regex("[0-9a-f]{40}").matches(head)) return null
    val status = git("status", "--porcelain") ?: return null
    return if (status.isBlank()) head else "$head-dirty"
  }
}

fun gitCommit(): Provider<String> =
  providers.of(GitCommitValueSource::class) { parameters.workingDir = layout.projectDirectory }

// 本体の jar のマニフェスト（D-55）。ソースの jar と javadoc の jar は、触らない。
// Build-Time は、設定を読むたびに変わる。マニフェストは jar の入力なので、ビルドし直すと、jar が作り直しになる
val buildTime: String = Instant.now().truncatedTo(ChronoUnit.MILLIS).toString()
val buildCommit = gitCommit()

tasks.named<Jar>("jar") {
  manifest {
    attributes(
      "Implementation-Title" to "robustive-java",
      "Implementation-Version" to project.version.toString(),
      "Build-Time" to buildTime,
    )
    buildCommit.orNull?.let { attributes("Build-Commit" to it) }
  }
}

// マニフェストの守り。作った jar を読んで、4 つの項目があり、Build-Commit が今の git に合い、
// Build-Time がこのビルドを始めた時刻より前でないことを確かめる。`check` に入る
val checkJarManifest =
  tasks.register("checkJarManifest") {
    group = "verification"
    description = "本体の jar のマニフェストに、版、コミット、ビルドの時刻が、このビルドの値で入っていることを確かめる"
    val jarTask = tasks.named<Jar>("jar")
    inputs.files(jarTask)
    val jarFile = jarTask.flatMap { it.archiveFile }
    // 確かめる時点の git を、jar に入れた値とは別に読み直す
    val currentCommit = gitCommit()
    val expectedVersion = project.version.toString()
    val startedAt = buildStartedAt
    doLast {
      val file = jarFile.get().asFile
      val attrs = JarFile(file).use { it.manifest?.mainAttributes }
      fun attr(name: String): String? = attrs?.getValue(name)
      val problems = buildList {
        val title = attr("Implementation-Title")
        if (title != "robustive-java") add("Implementation-Title が robustive-java でない（実際: ${title ?: "無い"}）")
        val version = attr("Implementation-Version")
        if (version != expectedVersion) add("Implementation-Version が版 ${expectedVersion} でない（実際: ${version ?: "無い"}）")

        val commit = attr("Build-Commit")
        val now = currentCommit.orNull
        // git が読めない所（.git の無いソースの写しなど）では、Build-Commit が無いのが正しい（測っていない値を、出さない）
        when {
          commit == null && now == null -> Unit
          commit == null -> add("Build-Commit が無い（いまの git: ${now}）")
          now == null -> add("Build-Commit（${commit}）を確かめられない（いま git が読めない）")
          commit != now ->
            add("Build-Commit が、いまの HEAD と変更の有無に合わない（jar: ${commit}、いま: ${now}）")
        }

        val time = attr("Build-Time")
        if (time == null) {
          add("Build-Time が無い")
        } else {
          val parsed =
            try {
              Instant.parse(time)
            } catch (e: DateTimeParseException) {
              null
            }
          when {
            parsed == null -> add("Build-Time（${time}）が、UTC の ISO 8601 の時刻として読めない")
            parsed.isBefore(startedAt) ->
              add("Build-Time（${time}）が、このビルドを始めた時刻（${startedAt}）より前（古いビルドの jar を読んでいる）")
          }
        }
      }
      if (problems.isNotEmpty()) {
        throw GradleException("jar のマニフェスト（${file}）が、D-55 を満たさない:\n  " + problems.joinToString("\n  "))
      }
    }
  }

tasks.named("check") { dependsOn(checkJarManifest) }
