package io.github.testotter.lang.java;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** SHA-256 hashes in the {@code sha256:<hex>} form of the lock file (LLD §9.3, §11.1). */
final class Sha256 {

  private Sha256() {}

  static String of(final String text) {
    try {
      return "sha256:"
          + HexFormat.of()
              .formatHex(
                  MessageDigest.getInstance("SHA-256")
                      .digest(text.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException e) {
      // Every Java platform must support SHA-256 (MessageDigest specification).
      throw new IllegalStateException(e);
    }
  }
}
