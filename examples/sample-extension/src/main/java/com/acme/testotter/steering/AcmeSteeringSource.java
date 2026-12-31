package com.acme.testotter.steering;

import com.acme.testotter.Acme;
import io.github.testotter.spi.steering.RuleSetDocument;
import io.github.testotter.spi.steering.SteeringLayer;
import io.github.testotter.spi.steering.SteeringSource;
import io.github.testotter.spi.steering.SteeringSourceContext;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;

/**
 * The {@code acme-conventions} rule set from the extension JAR, at the pack layer (ID {@code
 * acme-steering}). It applies to every spec of both levels, so enabling the extension changes the
 * {@code steeringHash} of every clause: verify reports them {@code INPUTS_CHANGED} until they are
 * generated again.
 */
public final class AcmeSteeringSource implements SteeringSource {

  /** The extension ID. */
  public static final String EXTENSION_ID = "acme-steering";

  /** The resource of the rule set, also its origin. */
  public static final String RESOURCE = "acme-steering/acme-conventions.md";

  /** Creates the source; {@code ServiceLoader} calls this constructor. */
  public AcmeSteeringSource() {
    // Stateless.
  }

  @Override
  public String id() {
    return EXTENSION_ID;
  }

  @Override
  public String spiRange() {
    return Acme.SPI_RANGE;
  }

  @Override
  public SteeringLayer layer() {
    return SteeringLayer.PACK;
  }

  /**
   * {@inheritDoc}
   *
   * @throws UncheckedIOException if the resource cannot be read
   */
  @Override
  public List<RuleSetDocument> load(final SteeringSourceContext context) {
    try (InputStream in =
        Objects.requireNonNull(
            AcmeSteeringSource.class.getResourceAsStream("/" + RESOURCE), RESOURCE)) {
      return List.of(
          new RuleSetDocument(RESOURCE, new String(in.readAllBytes(), StandardCharsets.UTF_8)));
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read " + RESOURCE, e);
    }
  }
}
