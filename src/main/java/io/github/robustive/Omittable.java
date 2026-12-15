package io.github.robustive;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 省ける項目の印（定義の {@code ?}。中立の形の {@code required} に無い項目）。生成の record の部品に、生成が付ける。
 *
 * <p>Java の型は、無いことと {@code null} を見分けない（D-33）。値が {@code null} の部品は、「無い」として扱う（TypeScript の
 * {@code JSON.stringify} が、{@code undefined} の項目を出さないのと同じに、外へ出す形では、項目ごと出さない）。省けて、かつ {@code
 * null} を取る項目（{@code x?: T | null}）も、{@code null} なら出さない（見分ける形は、まだ無い）。
 *
 * <p>特定の JSON の道具の注釈ではない（JDK だけで読む。読み手は、外へ出す形を作る所）。
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.RECORD_COMPONENT)
public @interface Omittable {}
