package io.github.testotter.gradle;

import java.util.List;

/**
 * The JVM flags of the {@code testotterGenerate} worker (LLD §10.6, §16.5): google-java-format
 * formats the merged class in process and uses internal packages of {@code jdk.compiler}, which a
 * worker in the Gradle daemon cannot export, so the plugin forks a worker JVM with them.
 */
final class FormatterFlags {

  /** {@code --add-exports=jdk.compiler/com.sun.tools.javac.<package>=ALL-UNNAMED} per package. */
  static final List<String> JVM_ARGS =
      List.of("api", "code", "file", "parser", "tree", "util").stream()
          .map(name -> "--add-exports=jdk.compiler/com.sun.tools.javac." + name + "=ALL-UNNAMED")
          .toList();

  private FormatterFlags() {}
}
