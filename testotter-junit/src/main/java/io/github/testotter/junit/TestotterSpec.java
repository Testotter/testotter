package io.github.testotter.junit;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Marks a managed test class with the spec it was generated from (LLD §9.2, §15). */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface TestotterSpec {

  /**
   * Returns the spec path.
   *
   * @return the repo-relative spec path, e.g. {@code specs/payment/refund.md}
   */
  String value();
}
