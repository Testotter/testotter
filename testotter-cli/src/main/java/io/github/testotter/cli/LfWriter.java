package io.github.testotter.cli;

import java.io.FilterWriter;
import java.io.IOException;
import java.io.Writer;

/**
 * Writes {@code \n} for every {@code \r\n}, so the help, usage and version text picocli formats
 * with the platform line separator is identical on every OS (AGENTS.md). A lone {@code \r} passes
 * through.
 */
final class LfWriter extends FilterWriter {

  private boolean pendingReturn;

  LfWriter(final Writer out) {
    super(out);
  }

  @Override
  public void write(final int c) throws IOException {
    if (pendingReturn) {
      pendingReturn = false;
      if (c != '\n') {
        out.write('\r');
      }
    }
    if (c == '\r') {
      pendingReturn = true;
    } else {
      out.write(c);
    }
  }

  @Override
  public void write(final char[] buffer, final int offset, final int length) throws IOException {
    for (int i = offset; i < offset + length; i++) {
      write(buffer[i]);
    }
  }

  @Override
  public void write(final String text, final int offset, final int length) throws IOException {
    for (int i = offset; i < offset + length; i++) {
      write(text.charAt(i));
    }
  }

  @Override
  public void flush() throws IOException {
    if (pendingReturn) {
      pendingReturn = false;
      out.write('\r');
    }
    out.flush();
  }
}
