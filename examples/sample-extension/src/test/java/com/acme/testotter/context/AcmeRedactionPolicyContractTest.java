package com.acme.testotter.context;

import io.github.testotter.spi.context.ContextPolicy;
import io.github.testotter.tck.ContextPolicyContract;
import java.util.ArrayList;
import java.util.List;

/** The Acme redaction policy passes its contract, also on text with customer IDs. */
class AcmeRedactionPolicyContractTest extends ContextPolicyContract {

  @Override
  protected ContextPolicy extension() {
    return new AcmeRedactionPolicy();
  }

  @Override
  protected List<String> sampleContents() {
    final List<String> contents = new ArrayList<>(super.sampleContents());
    contents.add("/** Refunds ACME-CUST-004211 and ACME-CUST-000001. */");
    return contents;
  }
}
