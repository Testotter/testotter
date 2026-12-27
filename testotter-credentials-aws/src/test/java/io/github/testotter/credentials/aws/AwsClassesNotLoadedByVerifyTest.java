package io.github.testotter.credentials.aws;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * {@code verify} with {@code testotter-credentials-aws} on the class path discovers the {@code aws}
 * provider but loads no AWS SDK class (plan T8.5, LLD §3.1): the engine runs in a class loader that
 * records every class it defines.
 */
class AwsClassesNotLoadedByVerifyTest {

  @TempDir private Path dir;

  @Test
  void verifyLoadsNoAwsSdkClass() throws Exception {
    try (RecordingLoader loader = new RecordingLoader()) {
      final Class<?> runner = loader.loadClass(VerifyRunner.class.getName());
      final Method verify = runner.getMethod("verify", Path.class);

      final Object failed = verify.invoke(null, dir);

      assertThat(failed).as("verify failed").isEqualTo(false);
      assertThat(loader.defined)
          .as("classes defined during verify")
          .contains(AwsCredentialProvider.class.getName())
          .noneMatch(name -> name.startsWith("software.amazon.awssdk."));
    }
  }

  /** Loads the test class path itself (not through the application loader) and records it. */
  private static final class RecordingLoader extends URLClassLoader {

    final Queue<String> defined = new ConcurrentLinkedQueue<>();

    RecordingLoader() throws IOException {
      super(classPath(), getPlatformClassLoader());
    }

    @Override
    protected Class<?> findClass(final String name) throws ClassNotFoundException {
      defined.add(name);
      return super.findClass(name);
    }

    private static URL[] classPath() throws IOException {
      final List<String> entries =
          Arrays.asList(System.getProperty("java.class.path").split(File.pathSeparator, -1));
      final URL[] urls = new URL[entries.size()];
      for (int i = 0; i < urls.length; i++) {
        urls[i] = Path.of(entries.get(i)).toUri().toURL();
      }
      return urls;
    }
  }
}
