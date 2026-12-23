# robustive-java

[日本語](README.ja.md)

robustive-java is the Java runtime of the Robustive framework: a small library that runs use-case scenarios, written as code, scene by scene. It depends only on the JDK.

It is the Java counterpart of [Robustive-ts](https://github.com/Robustive/robustive-ts). What you can do with Robustive-ts, you can do here; the shape is simplified where Java makes it simpler.

> Until `1.0.0`, a change in the second number of the version may break the public types.

## Requirements

- Java 25 or later

## Install

Gradle (Kotlin DSL):

```kotlin
dependencies {
  implementation("io.github.robustive:robustive-java:0.1.0")
}
```

Maven:

```xml
<dependency>
  <groupId>io.github.robustive</groupId>
  <artifactId>robustive-java</artifactId>
  <version>0.1.0</version>
</dependency>
```

## The Robustive family

robustive-java is one of three pieces that are meant to be used together.

| Piece | What it does |
|---|---|
| [Robustive-ts](https://github.com/Robustive/robustive-ts) | The TypeScript runtime. Scenarios are defined here, as **Scenes definitions** (`const XxxScenes = { basics: …, alternatives: …, goals: … } satisfies Scenes`). |
| [robustive-harness-ts](https://github.com/Robustive/robustive-harness-ts) | A CLI (`robustive`, the npm package `@robustive/robustive-harness-ts`) that reads the Scenes definitions. It draws robustness diagrams from them, checks the diagrams against the definitions and the code (`check`), and creates code skeletons (`scaffold`). |
| robustive-java (this library) | The Java runtime. It runs the same scenarios on a Java backend. |

The Scenes definitions, written in TypeScript, are the single source of the scenarios. When the backend is Java (`code.backend: "java"` in the config of robustive-harness-ts), its `scaffold` generates the Java code that names the scenes and connects them to this library, so you do not write the scenarios a second time in Java.

You can use this library without robustive-harness-ts by writing that code by hand, in the shape shown in [`examples/consumer`](./examples/consumer).

## How it is used

A scenario is a set of scenes in three courses: `basics`, `alternatives` and `goals`. A usecase starts at a scene, asks its delegate for the next scene, and repeats until it reaches a scene in `goals` (or a scene that carries a directive).

The code around the library comes in two parts:

- **Generated code** — the names (`R`), the scenes of each usecase, the table of who may start where (`<Usecase>Authorizer`), and the class that connects scenes to behaviors (`<Usecase>Delegate`). The `scaffold` of robustive-harness-ts generates these from the Scenes definitions.
- **Code you write** — the behavior of each scene (`<Usecase>Behavior`), and the place that runs a usecase for a request.

Running a usecase looks like this (from [`examples/consumer`](./examples/consumer)):

```java
// Build the table of behaviors once.
DelegateMap delegateMap = BehaviorDelegates.of(deps);
delegateMap.requireAll(R.FACTORIES); // fails at startup if a usecase has no behavior

// Start at a scene, known at compile time.
var usecase = R.Messaging.ListConversations.Basics.システムは参加している会話の一覧を取得する();
InteractResult<ListConversations, ResponseDirective> result =
    usecase.set(delegateMap.get(usecase)).interactedBy(actor);

// Or start from names and raw values that came from outside, such as an HTTP request.
// An unknown name gives an empty Optional.
R.FACTORIES
    .usecaseFrom(domain, usecaseName, course, sceneName, raw)
    .map(found -> found.set(delegateMap.get(found)).interactedBy(actor));
```

The result is either a `Success` (the scenes performed, and the last one) or a `Failure` with a reason:

```java
switch (result) {
  case InteractResult.Success<?, ?> success -> { /* success.lastSceneContext() */ }
  case InteractResult.Failure<?, ?> failure -> {
    switch (failure.reason()) {
      case FailureReason.NotAuthorized r -> { /* the actor may not start here */ }
      case FailureReason.NoSuchScene r -> { /* no such entry */ }
      case FailureReason.NotRunHere r -> { /* the scene is not run on this side */ }
      case FailureReason.NotImplementedYet r -> { /* the behavior is still a skeleton */ }
      case FailureReason.BehaviorThrew r -> { /* a behavior threw */ }
      case FailureReason.StepLimitExceeded r -> { /* too many steps (100 by default) */ }
    }
  }
}
```

`interactedByAsync(actor)` runs the same flow on a virtual thread and returns a `CompletableFuture`.

## Example

[`examples/consumer`](./examples/consumer) is a separate Gradle project that reads this library as a dependency and runs one usecase, in the shape the scaffold generates. Its README is in Japanese only.

```bash
./gradlew --no-watch-fs -p examples/consumer run
```

## Documents

The specification and the records of decisions are in Japanese.

- [`docs/SPEC.md`](./docs/SPEC.md) — the specification and the decisions
- [`docs/specifications/robustive-flow.md`](./docs/specifications/robustive-flow.md) — the public types and the flow, compared with Robustive-ts

## Build

Point `JAVA_HOME` at a JDK 25. Gradle does not download one.

```bash
./gradlew --no-watch-fs check                        # tests and formatting
./gradlew --no-watch-fs -p examples/consumer check   # the example
```

## License

[Apache License 2.0](./LICENSE)
