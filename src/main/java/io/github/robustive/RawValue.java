package io.github.robustive;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * 外から来た、まだ確かめていない 1 つの値（TypeScript の {@code unknown} のうち、JSON から来るもの）。JSON の値の種類を、sealed な
 * record で表す。無い項目（{@link Absent}）と、{@code null}（{@link Null}）を、見分ける。{@code switch} で、漏れなく扱える。
 *
 * <p>JSON の道具には寄らない。JSON の道具が読んだ、JDK の型だけの形（物は {@link Map}、配列は {@link List}、文字、数、真偽、
 * {@code null}）から、{@link #from} で作る。
 */
public sealed interface RawValue {

  /** 項目が無い（JSON の物に、その鍵が無い） */
  record Absent() implements RawValue {}

  /** {@code null} */
  record Null() implements RawValue {}

  /**
   * 文字
   *
   * @param value 中身
   */
  record Text(String value) implements RawValue {
    public Text {
      Objects.requireNonNull(value, "value");
    }
  }

  /**
   * 数（JSON の数。整数と小数を分けない。TypeScript の {@code number} と同じ）
   *
   * @param value 中身（有限の値だけ）
   */
  record Numeric(BigDecimal value) implements RawValue {
    public Numeric {
      Objects.requireNonNull(value, "value");
    }

    /**
     * 整数で、{@code long} に収まるなら、その値（{@code 3} と {@code 3.0} は、どちらも 3。TypeScript の {@code
     * Number.isInteger} と同じ見方）。違えば空。
     */
    public Optional<Long> asLong() {
      BigDecimal stripped = value.stripTrailingZeros();
      if (stripped.scale() > 0) {
        return Optional.empty();
      }
      try {
        return Optional.of(stripped.longValueExact());
      } catch (ArithmeticException outOfRange) {
        return Optional.empty();
      }
    }
  }

  /**
   * 真偽
   *
   * @param value 中身
   */
  record Bool(boolean value) implements RawValue {}

  /**
   * 配列
   *
   * @param items 中身（変えられない並び）
   */
  record Array(List<RawValue> items) implements RawValue {
    public Array {
      items = List.copyOf(items);
    }

    /** 中身が、どれも文字なら、その並び（1 つでも文字でなければ空） */
    public Optional<List<String>> strings() {
      List<String> strings = new ArrayList<>(items.size());
      for (RawValue item : items) {
        if (!(item instanceof Text(String value))) {
          return Optional.empty();
        }
        strings.add(value);
      }
      return Optional.of(List.copyOf(strings));
    }
  }

  /**
   * 物（JSON の object）
   *
   * @param fields 中身
   */
  record Fields(RawValues fields) implements RawValue {
    public Fields {
      Objects.requireNonNull(fields, "fields");
    }
  }

  /**
   * JSON の道具が読んだ形から作る。物は {@link Map}（鍵は文字）、配列は {@link List}、文字は {@link String}、数は {@link
   * Integer}、{@link Long}、{@link Short}、{@link Byte}、{@link Double}、{@link Float}（有限のもの）、{@link BigInteger}、
   * {@link BigDecimal}、真偽は {@link Boolean}、{@code null}。ほかの型は、JSON から来ないので、{@link
   * IllegalArgumentException}（呼ぶ側の誤り）。中身は写す（あとで、もとの {@link Map} を変えても、変わらない）。
   */
  static RawValue from(Object plain) {
    return switch (plain) {
      case null -> new Null();
      case RawValue already -> already;
      case RawValues fields -> new Fields(fields);
      case String text -> new Text(text);
      case Boolean bool -> new Bool(bool);
      case Integer number -> new Numeric(BigDecimal.valueOf(number));
      case Long number -> new Numeric(BigDecimal.valueOf(number));
      case Short number -> new Numeric(BigDecimal.valueOf(number));
      case Byte number -> new Numeric(BigDecimal.valueOf(number));
      case Double number -> new Numeric(finite(number));
      case Float number -> new Numeric(finite(number.doubleValue()));
      case BigInteger number -> new Numeric(new BigDecimal(number));
      case BigDecimal number -> new Numeric(number);
      case Map<?, ?> map -> new Fields(RawValues.of(map));
      case List<?> list -> {
        List<RawValue> items = new ArrayList<>(list.size());
        for (Object item : list) {
          items.add(from(item));
        }
        yield new Array(Collections.unmodifiableList(items));
      }
      default -> throw new IllegalArgumentException("JSON の値の型ではない: " + plain.getClass().getName());
    };
  }

  private static BigDecimal finite(double number) {
    if (!Double.isFinite(number)) {
      throw new IllegalArgumentException("JSON の数は、有限の値だけ");
    }
    return BigDecimal.valueOf(number);
  }
}
