package io.github.testotter.core;

import java.util.ArrayList;
import java.util.List;

/** Exhaustive short inputs for tests that compare a pattern with the one it replaces. */
public final class AllStrings {

  private AllStrings() {}

  /**
   * Every string over {@code alphabet} of length 0 to {@code maxLength}.
   *
   * @param alphabet the characters to use
   * @param maxLength the longest length
   * @return the strings, shortest first
   */
  public static List<String> strings(final String alphabet, final int maxLength) {
    final List<String> all = new ArrayList<>(List.of(""));
    int from = 0;
    for (int length = 1; length <= maxLength; length++) {
      final int to = all.size();
      for (int i = from; i < to; i++) {
        for (int c = 0; c < alphabet.length(); c++) {
          all.add(all.get(i) + alphabet.charAt(c));
        }
      }
      from = to;
    }
    return all;
  }
}
