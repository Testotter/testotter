package io.github.testotter.junit;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Marks a support class as an integration driver (LLD §10.2, §15). */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface TestotterDriver {

  /**
   * Returns the driver name.
   *
   * @return the name integration specs use in {@code driver:}
   */
  String value();
}
