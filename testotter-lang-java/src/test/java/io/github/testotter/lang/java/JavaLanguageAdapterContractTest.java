package io.github.testotter.lang.java;

import io.github.testotter.spi.lang.LanguageAdapter;
import io.github.testotter.tck.LanguageAdapterContract;

/** The Java adapter passes the generic extension checks (LLD §29). */
class JavaLanguageAdapterContractTest extends LanguageAdapterContract {

  @Override
  protected LanguageAdapter extension() {
    return new JavaLanguageAdapter();
  }
}
