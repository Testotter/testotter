package io.github.testotter.junit;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Exempts a hand-written test class or method from orphan reporting (LLD §9.2, §15). */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
public @interface TestotterExempt {

  /**
   * Returns why the test is exempt.
   *
   * @return a non-empty reason; an empty one is reported (TOL020)
   */
  String reason();
}
