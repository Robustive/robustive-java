package io.github.robustive;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.lang.reflect.Modifier;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

/** {@link Robustive}: 流す設定の置き場（static）。上限の既定と、上書き */
class RobustiveTest {

  @Test
  void 上限の既定は100() {
    assertThat(Robustive.DEFAULT_STEP_LIMIT).isEqualTo(100);
    assertThat(Robustive.stepLimit()).isEqualTo(100);
  }

  @Test
  void 上限を上書きでき_読むと今の値() {
    UsecaseTest.withStepLimit(7, () -> assertThat(Robustive.stepLimit()).isEqualTo(7));

    assertThat(Robustive.stepLimit()).isEqualTo(100);
  }

  @Test
  void 上限は1以上_1未満は投げて_今の値は変わらない() {
    assertThatThrownBy(() -> Robustive.setStepLimit(0))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> Robustive.setStepLimit(-1))
        .isInstanceOf(IllegalArgumentException.class);
    assertThat(Robustive.stepLimit()).isEqualTo(100);

    UsecaseTest.withStepLimit(1, () -> assertThat(Robustive.stepLimit()).isEqualTo(1));
  }

  @Test
  void インスタンスを作らない_継げない() {
    assertThat(Modifier.isFinal(Robustive.class.getModifiers())).isTrue();
    assertThat(Robustive.class.getConstructors()).isEmpty();
    assertThat(Arrays.stream(Robustive.class.getDeclaredConstructors()))
        .allSatisfy(
            constructor -> assertThat(Modifier.isPrivate(constructor.getModifiers())).isTrue());
  }
}
