package io.github.testotter.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.StringWriter;
import org.junit.jupiter.api.Test;

/** {@link LfWriter}. */
class LfWriterTest {

  @Test
  void crLfBecomesLfAndALoneCrPassesThrough() throws IOException {
    final StringWriter target = new StringWriter();
    try (LfWriter writer = new LfWriter(target)) {
      writer.write("a\r\nb\rc");
      writer.write(new char[] {'\r', '\n', 'd', '\r'}, 0, 4);
      writer.flush();
      writer.write('\n');
    }

    assertThat(target).hasToString("a\nb\rc\nd\r\n");
  }
}
