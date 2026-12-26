package io.github.testotter.junit;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Marks a support class as an integration probe (LLD §10.2, §15). */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface TestotterProbe {

  /**
   * Returns the probe name.
   *
   * @return the name integration specs use in {@code probes:}
   */
  String value();
}
