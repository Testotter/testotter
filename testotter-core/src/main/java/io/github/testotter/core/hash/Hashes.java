package io.github.testotter.core.hash;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** SHA-256 hashes in the format {@code sha256:<64 hex>} (LLD §8). */
public final class Hashes {

  private static final String PREFIX = "sha256:";

  private Hashes() {}

  /**
   * Hashes text as UTF-8.
   *
   * @param text the text to hash
   * @return {@code sha256:} followed by 64 lower-case hex digits
   */
  public static String sha256(final String text) {
    return PREFIX
        + HexFormat.of().formatHex(digest().digest(text.getBytes(StandardCharsets.UTF_8)));
  }

  private static MessageDigest digest() {
    try {
      return MessageDigest.getInstance("SHA-256");
    } catch (NoSuchAlgorithmException e) {
      // Every Java platform must support SHA-256 (MessageDigest Javadoc).
      throw new IllegalStateException("SHA-256 is not available", e);
    }
  }
}
