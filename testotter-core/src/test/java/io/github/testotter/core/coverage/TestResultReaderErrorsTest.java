package io.github.testotter.core.coverage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import io.github.testotter.model.TestotterException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TestResultReaderErrorsTest {

  private static final String LOCKED = "locked";

  @TempDir Path dir;

  private TestotterException readFails() {
    return catchThrowableOfType(
        TestotterException.class, () -> TestResultReader.read(List.of(dir)));
  }

  @Test
  void malformedXmlIsAnError() throws IOException {
    Files.writeString(dir.resolve("r.xml"), "<e:events><e:started", StandardCharsets.UTF_8);

    final TestotterException error = readFails();

    assertThat(error.code()).isEqualTo(CoverageErrors.REPORT);
    assertThat(error.getMessage()).contains("r.xml");
  }

  @Test
  void anUnknownStatusIsAnError() throws IOException {
    new Otr().started(1, "A", "m").finished(1, "PASSED").write(dir, "r.xml");

    assertThat(readFails().getMessage()).contains("unknown result status PASSED");
  }

  @Test
  void aMissingAttributeIsAnError() throws IOException {
    new Otr().raw("<e:started name=\"no id\"/>").write(dir, "r.xml");

    assertThat(readFails().getMessage()).contains("<started> has no id attribute");
  }

  @Test
  void externalEntitiesAreNotResolved() throws IOException {
    final Path secret = Files.writeString(dir.resolve("secret.txt"), "TOP-SECRET");
    Files.writeString(
        dir.resolve("r.xml"),
        """
        <?xml version="1.0"?>
        <!DOCTYPE events [<!ENTITY leak SYSTEM "%s">]>
        <events><started id="1"><methodSource className="&leak;" methodName="m"/></started></events>
        """
            .formatted(secret.toUri()),
        StandardCharsets.UTF_8);

    final TestotterException error = readFails();

    assertThat(error.code()).isEqualTo(CoverageErrors.REPORT);
    assertThat(error.getMessage()).doesNotContain("TOP-SECRET");
  }

  @Test
  void anUnreadableReportIsAnError() {
    final TestotterException error =
        catchThrowableOfType(TestotterException.class, () -> OpenTestReport.parse(dir));

    assertThat(error.code()).isEqualTo(CoverageErrors.REPORT);
  }

  @Test
  void anUnreadableDirectoryIsAnError() throws IOException {
    assumeTrue(FileSystems.getDefault().supportedFileAttributeViews().contains("posix"));
    final Path locked = Files.createDirectory(dir.resolve(LOCKED));
    Files.setPosixFilePermissions(locked, PosixFilePermissions.fromString("---------"));

    assertThat(readFails().code()).isEqualTo(CoverageErrors.REPORT);
  }

  /**
   * Lets {@code @TempDir} delete the directory locked by {@link #anUnreadableDirectoryIsAnError}.
   */
  @AfterEach
  void unlock() throws IOException {
    final Path locked = dir.resolve(LOCKED);
    if (Files.exists(locked)) {
      Files.setPosixFilePermissions(locked, PosixFilePermissions.fromString("rwx------"));
    }
  }
}
