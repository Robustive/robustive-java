package io.github.robustive;

import java.util.Optional;

/**
 * コース（TypeScript の robustive-ts の {@code Courses}: {@code "basics" | "alternatives" | "goals"}）。定数の名前は、
 * TypeScript の文字と同じ（{@link #name()} が、そのまま、応答の本文の {@code course} と、Usecase API の道の名前になる）。
 *
 * <p>シーンを表すものではない（シーンは、sealed interface と record）。
 */
public enum Course {
  /** 基本の流れ */
  basics,
  /** 別の流れ */
  alternatives,
  /** ゴール（ここで、シナリオが止まる） */
  goals;

  /** 名前から引く。知らない名前なら空（Usecase API の道の名前は、外から来る） */
  public static Optional<Course> fromName(String name) {
    for (Course course : values()) {
      if (course.name().equals(name)) {
        return Optional.of(course);
      }
    }
    return Optional.empty();
  }
}
