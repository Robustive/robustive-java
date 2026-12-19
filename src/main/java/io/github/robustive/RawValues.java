package io.github.robustive;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * 外から来た、まだ確かめていない JSON の物（Usecase API の本文。利用側（プロダクト）の TypeScript の側で、入口が受ける {@code unknown} の値に当たる）。入口
 * （{@link ScenarioDelegate#validateEntry}）が、これを受けて、形を確かめる。
 *
 * <p>引く口は、どれも、型が違えば空を返す（投げない。数を文字に合わせ込まない）。無い項目と {@code null} は、{@link #has}、{@link
 * #isNull}、{@link #get}（{@link RawValue.Absent} と {@link RawValue.Null}）で見分ける。
 *
 * <p>中身は変えられない。{@link #toString()} は、鍵だけを出す（値を、ログに出さないため）。
 */
public final class RawValues {

  private static final RawValues EMPTY = new RawValues(Map.of());

  private final Map<String, RawValue> fields;

  private RawValues(Map<String, RawValue> fields) {
    this.fields = fields;
  }

  /**
   * JSON の道具が読んだ物（{@link Map}。鍵は文字）から作る。値の型は {@link RawValue#from} と同じ。鍵が文字でないか、値が JSON
   * の型でなければ、{@link IllegalArgumentException}（呼ぶ側の誤り）。並びは、もとの {@link Map} の順を保つ。
   */
  public static RawValues of(Map<?, ?> plain) {
    Map<String, RawValue> fields = new LinkedHashMap<>();
    for (Map.Entry<?, ?> entry : plain.entrySet()) {
      if (!(entry.getKey() instanceof String key)) {
        throw new IllegalArgumentException("JSON の物の鍵は、文字だけ");
      }
      fields.put(key, RawValue.from(entry.getValue()));
    }
    return new RawValues(Collections.unmodifiableMap(fields));
  }

  /** 空の物（本文が空のとき） */
  public static RawValues empty() {
    return EMPTY;
  }

  /** 項目があるか（値が {@code null} でも、ある） */
  public boolean has(String key) {
    return fields.containsKey(key);
  }

  /** 項目があって、値が {@code null} か */
  public boolean isNull(String key) {
    return fields.get(key) instanceof RawValue.Null;
  }

  /** 項目の値。無ければ {@link RawValue.Absent} */
  public RawValue get(String key) {
    RawValue value = fields.get(key);
    return value == null ? new RawValue.Absent() : value;
  }

  /** 文字なら、その値 */
  public Optional<String> string(String key) {
    return get(key) instanceof RawValue.Text(String value) ? Optional.of(value) : Optional.empty();
  }

  /** 数なら、その値 */
  public Optional<BigDecimal> number(String key) {
    return get(key) instanceof RawValue.Numeric(BigDecimal value)
        ? Optional.of(value)
        : Optional.empty();
  }

  /** 整数の数で、{@code long} に収まるなら、その値（{@link RawValue.Numeric#asLong}） */
  public Optional<Long> integer(String key) {
    return get(key) instanceof RawValue.Numeric numeric ? numeric.asLong() : Optional.empty();
  }

  /** 真偽なら、その値 */
  public Optional<Boolean> bool(String key) {
    return get(key) instanceof RawValue.Bool(boolean value) ? Optional.of(value) : Optional.empty();
  }

  /** 物なら、その中身 */
  public Optional<RawValues> object(String key) {
    return get(key) instanceof RawValue.Fields(RawValues value)
        ? Optional.of(value)
        : Optional.empty();
  }

  /** 配列なら、その中身 */
  public Optional<List<RawValue>> array(String key) {
    return get(key) instanceof RawValue.Array(List<RawValue> items)
        ? Optional.of(items)
        : Optional.empty();
  }

  /** 文字だけの配列なら、その中身（1 つでも文字でなければ空） */
  public Optional<List<String>> strings(String key) {
    return get(key) instanceof RawValue.Array array ? array.strings() : Optional.empty();
  }

  /** 鍵の一覧（もとの順） */
  public Set<String> keys() {
    return fields.keySet();
  }

  /** 項目の数 */
  public int size() {
    return fields.size();
  }

  /** 中身（変えられない。もとの順） */
  public Map<String, RawValue> asMap() {
    return fields;
  }

  @Override
  public boolean equals(Object other) {
    return other instanceof RawValues that && fields.equals(that.fields);
  }

  @Override
  public int hashCode() {
    return fields.hashCode();
  }

  /** 鍵だけを出す（値は、ログに出さない） */
  @Override
  public String toString() {
    return "RawValues" + fields.keySet();
  }
}
