package io.github.robustive;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RawValuesTest {

  /** JSON の道具が読んだ形（null を値に持てる Map） */
  private static RawValues body() {
    Map<String, Object> plain = new LinkedHashMap<>();
    plain.put("text", "こんにちは");
    plain.put("int", 42);
    plain.put("long", 9_007_199_254_740_993L);
    plain.put("double", 1.5);
    plain.put("integralDouble", 3.0);
    plain.put("big", new BigInteger("100000000000000000000"));
    plain.put("bool", true);
    plain.put("nothing", null);
    plain.put("names", List.of("a", "b"));
    plain.put("mixed", Arrays.asList("a", 1, null));
    plain.put("nested", Map.of("id", "x"));
    return RawValues.of(plain);
  }

  @Test
  void 無い項目と_nullを見分ける() {
    var raw = body();

    assertThat(raw.has("nothing")).isTrue();
    assertThat(raw.isNull("nothing")).isTrue();
    assertThat(raw.get("nothing")).isEqualTo(new RawValue.Null());

    assertThat(raw.has("missing")).isFalse();
    assertThat(raw.isNull("missing")).isFalse();
    assertThat(raw.get("missing")).isEqualTo(new RawValue.Absent());

    assertThat(raw.string("nothing")).isEmpty();
    assertThat(raw.string("missing")).isEmpty();
  }

  @Test
  void 型が合うときだけ_値を引ける() {
    var raw = body();

    assertThat(raw.string("text")).contains("こんにちは");
    assertThat(raw.string("int")).isEmpty();
    assertThat(raw.integer("text")).isEmpty();
    assertThat(raw.bool("bool")).contains(true);
    assertThat(raw.bool("text")).isEmpty();
    assertThat(raw.object("nested").flatMap(nested -> nested.string("id"))).contains("x");
    assertThat(raw.object("names")).isEmpty();
    assertThat(raw.array("names"))
        .contains(List.of(new RawValue.Text("a"), new RawValue.Text("b")));
    assertThat(raw.array("text")).isEmpty();
  }

  @Test
  void 数は_整数と小数を分けずに持ち_整数だけをlongで引ける() {
    var raw = body();

    assertThat(raw.integer("int")).contains(42L);
    assertThat(raw.integer("long")).contains(9_007_199_254_740_993L);
    assertThat(raw.integer("integralDouble")).contains(3L);
    assertThat(raw.integer("double")).isEmpty();
    assertThat(raw.number("double")).contains(new BigDecimal("1.5"));
    // long に収まらない整数
    assertThat(raw.integer("big")).isEmpty();
    assertThat(raw.number("big")).contains(new BigDecimal("100000000000000000000"));
  }

  @Test
  void 文字だけの配列を引ける() {
    var raw = body();

    assertThat(raw.strings("names")).contains(List.of("a", "b"));
    assertThat(raw.strings("mixed")).isEmpty();
    assertThat(raw.strings("text")).isEmpty();
    assertThat(raw.array("mixed"))
        .contains(
            List.of(
                new RawValue.Text("a"),
                new RawValue.Numeric(BigDecimal.valueOf(1)),
                new RawValue.Null()));
  }

  @Test
  void 値の種類は_defaultなしのswitchで扱える() {
    var raw = body();

    assertThat(raw.keys().stream().map(key -> kindOf(raw.get(key))))
        .containsExactly(
            "text", "number", "number", "number", "number", "number", "bool", "null", "array",
            "array", "object");
    assertThat(kindOf(raw.get("missing"))).isEqualTo("absent");
  }

  private static String kindOf(RawValue value) {
    return switch (value) {
      case RawValue.Absent a -> "absent";
      case RawValue.Null n -> "null";
      case RawValue.Text t -> "text";
      case RawValue.Numeric n -> "number";
      case RawValue.Bool b -> "bool";
      case RawValue.Array a -> "array";
      case RawValue.Fields f -> "object";
    };
  }

  @Test
  void 中身は写してあり_変えられない() {
    Map<String, Object> plain = new HashMap<>();
    List<Object> list = new ArrayList<>(List.of("a"));
    plain.put("list", list);
    plain.put("text", "before");
    var raw = RawValues.of(plain);

    plain.put("text", "after");
    list.add("b");

    assertThat(raw.string("text")).contains("before");
    assertThat(raw.strings("list")).contains(List.of("a"));
    assertThatThrownBy(() -> raw.asMap().put("x", new RawValue.Null()))
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(() -> raw.array("list").orElseThrow().add(new RawValue.Null()))
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  void JSONの型でないものと_文字でない鍵は_受けない() {
    assertThatThrownBy(() -> RawValues.of(Map.of("x", new Object())))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> RawValues.of(Map.of(1, "x")))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> RawValues.of(Map.of("x", Double.NaN)))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void 文字にすると_鍵だけを出し_値を出さない() {
    var raw = RawValues.of(Map.of("password", "秘密の値"));

    assertThat(raw.toString()).contains("password").doesNotContain("秘密の値");
  }

  @Test
  void 空と_等しさ() {
    assertThat(RawValues.empty().size()).isZero();
    assertThat(RawValues.of(Map.of())).isEqualTo(RawValues.empty());
    assertThat(RawValues.of(Map.of("a", 1))).isEqualTo(RawValues.of(Map.of("a", 1L)));
    assertThat(RawValues.of(Map.of("a", 1))).hasSameHashCodeAs(RawValues.of(Map.of("a", 1L)));
  }
}
