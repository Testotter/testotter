package io.github.testotter.junit;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.junit.jupiter.api.Tag;

/**
 * Marks a test method with the clause it verifies (LLD §9.2, §15). Carries the JUnit tag {@code
 * testotter}.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
@Tag("testotter")
public @interface TestotterClause {

  /**
   * Returns the clause ID.
   *
   * @return the clause ID, e.g. {@code REFUND-003}
   */
  String value();
}
