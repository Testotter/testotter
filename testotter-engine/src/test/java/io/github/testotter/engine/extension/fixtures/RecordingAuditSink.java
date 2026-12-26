package io.github.testotter.engine.extension.fixtures;

import io.github.testotter.spi.ExtensionContext;
import io.github.testotter.spi.audit.AuditRecord;
import io.github.testotter.spi.audit.AuditSink;
import java.util.ArrayList;
import java.util.List;

/** An audit sink that remembers how it was initialised. */
public class RecordingAuditSink implements AuditSink {

  private final String id;
  private final int order;
  private final String spiRange;
  private final List<ExtensionContext> contexts = new ArrayList<>();

  /**
   * Creates the sink.
   *
   * @param id the ID
   * @param order the order
   * @param spiRange the SPI range
   */
  public RecordingAuditSink(final String id, final int order, final String spiRange) {
    this.id = id;
    this.order = order;
    this.spiRange = spiRange;
  }

  @Override
  public String id() {
    return id;
  }

  @Override
  public String spiRange() {
    return spiRange;
  }

  @Override
  public int order() {
    return order;
  }

  @Override
  public void init(final ExtensionContext context) {
    contexts.add(context);
  }

  @Override
  public void record(final AuditRecord record) {
    // Not used by the registry tests.
  }

  /**
   * Returns every context passed to {@link #init}.
   *
   * @return the contexts
   */
  public List<ExtensionContext> contexts() {
    return List.copyOf(contexts);
  }
}
