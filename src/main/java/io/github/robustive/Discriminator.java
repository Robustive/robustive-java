package io.github.robustive;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 判別つきの共用体の印。生成の sealed interface に、生成が付ける。値は、判別の項目の名前（定義の {@code kind}、{@code
 * SwiftEnumCases} なら {@code case}）。
 *
 * <p>枝は、sealed interface の中の record で、record の名前が、判別の値（D-35）。外へ出す形では、判別の項目を先頭に置き、その値を
 * 枝の名前にする（中立の形の、判別の項目は先頭、と同じ順）。
 *
 * <p>特定の JSON の道具の注釈ではない（JDK だけで読む。読み手は、外へ出す形を作る所）。
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface Discriminator {
  /** 判別の項目の名前 */
  String value();
}
