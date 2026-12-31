package io.github.testotter.junit;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a support class that holds known-good test data for integration specs, such as IDs and
 * accounts that work against the real services (LLD §10.2, §15). Its full source goes into the
 * context and the {@code subjectHash} of every spec that names it; generated tests reference its
 * constants and never copy their values.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface TestotterFixtures {

  /**
   * Returns the fixtures name.
   *
   * @return the name integration specs use in {@code fixtures:}
   */
  String value();
}
