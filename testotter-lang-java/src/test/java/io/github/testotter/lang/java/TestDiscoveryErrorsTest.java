package io.github.testotter.lang.java;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import io.github.testotter.model.TestotterException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** Test sources whose Testotter identity cannot be read fail with {@code TOE-302} (T3.3). */
class TestDiscoveryErrorsTest {

  @TempDir private Path dir;

  static Stream<Arguments> invalidSources() {
    return Stream.of(
        Arguments.of(
            "@TestotterSpec(Specs.REFUND) class ASpecTest {}",
            "@TestotterSpec at line 1 needs a string literal"),
        Arguments.of(
            "class ASpecTest {\n  @Test @TestotterClause(Ids.A) void a() {}\n}",
            "@TestotterClause at line 2 needs a string literal"),
        Arguments.of(
            "class ASpecTest {\n  @Test @TestotterClause(\"refund-1\") void a() {}\n}",
            "invalid @TestotterClause ID 'refund-1' at line 2"),
        Arguments.of("class ASpecTest {", "Parse error"));
  }

  @ParameterizedTest
  @MethodSource("invalidSources")
  void anInvalidSourceFails(final String source, final String message) throws IOException {
    Files.writeString(dir.resolve("ASpecTest.java"), source, StandardCharsets.UTF_8);

    final TestotterException e = discoverFailure(dir);

    assertThat(e.code()).isEqualTo("TOE-302");
    assertThat(e).hasMessageContaining("ASpecTest.java").hasMessageContaining(message);
  }

  @Test
  void anUnreadableRootFails() throws IOException {
    final Path root = lockedDirectory(dir.resolve("root"));

    assertThat(discoverFailure(root).code()).isEqualTo("TOE-302");
  }

  @Test
  void anUnreadableDirectoryBelowTheRootFails() throws IOException {
    lockedDirectory(dir.resolve("com"));

    assertThat(discoverFailure(dir).getMessage()).contains("com");
  }

  private static Path lockedDirectory(final Path directory) throws IOException {
    assumeTrue(FileSystems.getDefault().supportedFileAttributeViews().contains("posix"));
    Files.createDirectories(directory);
    Files.writeString(directory.resolve("ATest.java"), "class ATest {}", StandardCharsets.UTF_8);
    Files.setPosixFilePermissions(directory, PosixFilePermissions.fromString("---------"));
    assumeFalse(Files.isReadable(directory), "running as a user that can read any directory");
    return directory;
  }

  private static TestotterException discoverFailure(final Path root) {
    return catchThrowableOfType(
        TestotterException.class,
        () ->
            new JavaLanguageAdapter()
                .discoverTests(JavaFixture.testLayout(List.of(), List.of(root))));
  }
}
