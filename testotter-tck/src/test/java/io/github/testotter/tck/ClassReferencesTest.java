package io.github.testotter.tck;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import org.junit.jupiter.api.Test;

/** {@link ClassReferences} reads the class entries of a constant pool. */
class ClassReferencesTest {

  /** Refers to an array of files, which the static check must see as {@code java/io/File}. */
  private static final class UsesFiles {
    java.io.File[] files() {
      return new java.io.File[0];
    }
  }

  @Test
  void arraysReferToTheirElementClass() {
    assertThat(new UsesFiles().files()).isEmpty();
    assertThat(ClassReferences.closure(UsesFiles.class)).contains("java/io/File");
  }

  @Test
  void theClosureFollowsClassesOfThePackage() {
    // GuardrailRuleContract refers to IoProbe, which refers to the JFR RecordingStream.
    assertThat(ClassReferences.closure(GuardrailRuleContract.class))
        .contains("io/github/testotter/tck/IoProbe", "jdk/jfr/consumer/RecordingStream");
  }

  @Test
  void everyConstantKindIsSkipped() throws IOException {
    final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    final DataOutputStream out = new DataOutputStream(bytes);
    out.writeInt(0xCAFEBABE);
    out.writeShort(0);
    out.writeShort(65);
    out.writeShort(16); // entries 1..15
    out.writeByte(1); // 1: Utf8
    out.writeUTF("[[Ljava/net/Socket;");
    out.writeByte(7); // 2: Class -> 1
    out.writeShort(1);
    out.writeByte(1); // 3: Utf8
    out.writeUTF("[I");
    out.writeByte(7); // 4: Class -> 3
    out.writeShort(3);
    out.writeByte(5); // 5, 6: Long
    out.writeLong(1);
    out.writeByte(6); // 7, 8: Double
    out.writeDouble(1);
    out.writeByte(3); // 9: Integer
    out.writeInt(1);
    out.writeByte(8); // 10: String
    out.writeShort(1);
    out.writeByte(15); // 11: MethodHandle
    out.writeByte(1);
    out.writeShort(2);
    out.writeByte(12); // 12: NameAndType
    out.writeInt(0);
    out.writeByte(16); // 13: MethodType
    out.writeShort(1);
    out.writeByte(1); // 14: Utf8
    out.writeUTF("LNotAnArray;");
    out.writeByte(7); // 15: Class -> 14
    out.writeShort(14);

    assertThat(read(bytes.toByteArray())).containsExactly("java/net/Socket", "I", "LNotAnArray;");
  }

  @Test
  void anUnknownConstantKindFails() {
    final byte[] bytes = {
      (byte) 0xCA, (byte) 0xFE, (byte) 0xBA, (byte) 0xBE, 0, 0, 0, 65, 0, 2, 99
    };

    assertThatThrownBy(() -> read(bytes))
        .isInstanceOf(IOException.class)
        .hasMessageContaining("99");
  }

  // The test's own loader finds the test classes.
  @SuppressWarnings("PMD.UseProperClassLoader")
  @Test
  void aMissingClassFileHasNoReferences() {
    assertThat(ClassReferences.referencesOf(getClass().getClassLoader(), "no/such/Type")).isEmpty();
  }

  @Test
  void anUnreadableClassFileFails() {
    final ClassLoader broken =
        new ClassLoader(null) {
          @Override
          public InputStream getResourceAsStream(final String name) {
            return new ByteArrayInputStream(new byte[] {1});
          }
        };

    assertThatThrownBy(() -> ClassReferences.referencesOf(broken, "a/B"))
        .isInstanceOf(UncheckedIOException.class)
        .hasMessageContaining("a/B");
  }

  private static java.util.List<String> read(final byte[] bytes) throws IOException {
    return ClassReferences.parse(new DataInputStream(new ByteArrayInputStream(bytes)));
  }
}
