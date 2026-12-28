package io.github.testotter.lang.java;

import static io.github.testotter.lang.java.MergeTest.EXISTING;
import static io.github.testotter.lang.java.MergeTest.NEW_SECOND;
import static io.github.testotter.lang.java.MergeTest.SECOND;
import static io.github.testotter.lang.java.MergeTest.SERVICE;
import static io.github.testotter.lang.java.MergeTest.generated;
import static io.github.testotter.lang.java.MergeTest.request;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.googlejavaformat.java.Formatter;
import io.github.testotter.model.TestotterException;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** The pinned formatter and the JVM flags it needs (LLD §10.6, TOE-907). */
class JavaFormatterTest {

  private static String blocked(final String source) {
    throw new IllegalAccessError("com.sun.tools.javac.util.Log");
  }

  @Test
  void aFormatterWithoutTheCompilerExportsFailsWithToe907NamingTheFlags() {
    final ClassMerger merger = new ClassMerger(new JavaFormatter(JavaFormatterTest::blocked));

    assertThatThrownBy(() ->
            merger.merge(
                request(
                    Optional.of(EXISTING),
                    Optional.of(generated(SERVICE, NEW_SECOND)),
                    List.of(SECOND))))
        .isInstanceOfSatisfying(
            TestotterException.class,
            e -> {
              assertThat(e.code()).isEqualTo("TOE-907");
              assertThat(e.hint()).contains("JAVA_OPTS").contains("jvmArgs");
            })
        .hasMessage(
            "google-java-format cannot access the Java compiler; the JVM needs "
                + String.join(" ", JavaFormatter.FLAGS));
  }

  @Test
  void theFlagsAreThoseTheBuildGivesTheJvms() {
    assertThat(String.join(" ", JavaFormatter.FLAGS))
        .isEqualTo(System.getProperty("testotter.formatterExports"));
  }

  @Test
  void theMissingFlagsAreThoseNotExportedToTheReader() {
    assertThat(JavaFormatter.missing(Object.class.getModule())).isEqualTo(JavaFormatter.FLAGS);
    assertThat(JavaFormatter.FLAGS)
        .hasSize(6)
        .contains("--add-exports=jdk.compiler/com.sun.tools.javac.util=ALL-UNNAMED");
  }

  @Test
  void theTestJvmHasTheFlags() {
    assertThat(
            ModuleLayer.boot()
                .findModule("jdk.compiler")
                .orElseThrow()
                .isExported("com.sun.tools.javac.util", JavaFormatter.class.getModule()))
        .isTrue();
  }

  @Test
  void theFormatterIsTheVersionPinnedInTheCatalog() {
    assertThat(Formatter.class.getPackage().getImplementationVersion())
        .isEqualTo(System.getProperty("testotter.googleJavaFormat"))
        .isEqualTo("2.0.0");
  }
}
