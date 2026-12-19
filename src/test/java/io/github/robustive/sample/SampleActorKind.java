package io.github.robustive.sample;

/** 試験の見本: 見本のアクターの種別（{@link SampleActor#kind()} が返す。権限の表は、種別で引く） */
public enum SampleActorKind {
  /** サインインしていない人 */
  NOBODY,
  /** サインインした人 */
  MEMBER,
  /** 名義は持つが、表が、会話の一覧を始めることを許していない人 */
  GUEST
}
