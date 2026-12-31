package io.github.testotter.junit;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.annotation.Annotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.reflect.Method;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.platform.commons.support.AnnotationSupport;

/** The runtime annotations (LLD §15, T3.2). */
class AnnotationsTest {

  private static final List<Class<? extends Annotation>> ALL =
      List.of(
          TestotterSpec.class,
          TestotterClause.class,
          TestotterDriver.class,
          TestotterProbe.class,
          TestotterFixtures.class,
          TestotterSupport.class,
          TestotterExempt.class,
          TestotterPending.class);

  /** Methods as a generated test class would annotate them. */
  @SuppressWarnings("unused")
  static final class Sample {
    @TestotterClause("REFUND-001")
    void clause() {
      // Only the annotations matter.
    }

    @TestotterClause("REFUND-002")
    @TestotterPending(ticket = "PAY-1", until = "2027-01-31")
    void pending() {
      // Only the annotations matter.
    }
  }

  private static List<String> tags(final String method) throws NoSuchMethodException {
    final Method m = Sample.class.getDeclaredMethod(method);
    return AnnotationSupport.findRepeatableAnnotations(m, Tag.class).stream()
        .map(Tag::value)
        .toList();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "TestotterSpec",
        "TestotterClause",
        "TestotterDriver",
        "TestotterProbe",
        "TestotterFixtures",
        "TestotterSupport",
        "TestotterExempt",
        "TestotterPending"
      })
  void compiledClassVersionIs65(final String name) throws IOException {
    try (InputStream in = getClass().getResourceAsStream(name + ".class");
        DataInputStream data = new DataInputStream(in)) {
      assertThat(data.readInt()).isEqualTo(0xCAFEBABE);
      data.readUnsignedShort();
      assertThat(data.readUnsignedShort()).as("major version of %s", name).isEqualTo(65);
    }
  }

  @Test
  void clauseMethodsCarryTheTestotterTag() throws NoSuchMethodException {
    assertThat(tags("clause")).containsExactly("testotter");
  }

  @Test
  void pendingMethodsCarryTheTestotterPendingTag() throws NoSuchMethodException {
    assertThat(tags("pending")).containsExactlyInAnyOrder("testotter", "testotter-pending");
  }

  @Test
  void annotationsAreRuntimeVisibleWithTheDocumentedTargets() {
    assertThat(ALL)
        .allSatisfy(type ->
            assertThat(type.getAnnotation(Retention.class).value())
                .isEqualTo(RetentionPolicy.RUNTIME));
    assertThat(TestotterExempt.class.getAnnotation(Target.class).value())
        .containsExactly(ElementType.TYPE, ElementType.METHOD);
    assertThat(TestotterClause.class.getAnnotation(Target.class).value())
        .containsExactly(ElementType.METHOD);
    assertThat(TestotterSpec.class.getAnnotation(Target.class).value())
        .containsExactly(ElementType.TYPE);
    assertThat(TestotterFixtures.class.getAnnotation(Target.class).value())
        .containsExactly(ElementType.TYPE);
  }
}
