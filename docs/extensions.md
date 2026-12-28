# Writing an extension

Testotter keeps everything specific to an organization or an environment behind extension SPIs in `io.github.testotter:testotter-spi`: report sinks, audit sinks, policies, credentials, steering sources, context policies, guardrails, language adapters and agent adapters ([LLD §23](LLD.md#23-extension-spis)). An extension is a JAR found through `java.util.ServiceLoader`. `io.github.testotter:testotter-tck` holds one abstract JUnit test class per SPI, its **contract**. An extension is compatible with a release when its contract test passes against that release's TCK ([LLD §29](LLD.md#29-compatibility-kit-testotter-tck)).

This page builds a report sink that writes the verify report to a file of its own.

## 1. The build

```kotlin
plugins {
    `java-library`
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

repositories {
    mavenCentral()
}

dependencies {
    // Testotter provides the SPI at run time, so it is not packaged with the extension.
    compileOnly("io.github.testotter:testotter-spi:0.1.0")
    testImplementation("io.github.testotter:testotter-tck:0.1.0")
    testImplementation(platform("org.junit:junit-bom:6.1.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
}
```

## 2. The extension

```java
package com.acme.testotter;

import io.github.testotter.spi.ExtensionContext;
import io.github.testotter.spi.report.ReportDocument;
import io.github.testotter.spi.report.ReportKind;
import io.github.testotter.spi.report.ReportSink;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

/** Copies the verify report to the file named by the {@code file} setting. */
public final class AcmeReportSink implements ReportSink {

  private Path file = Path.of("build/acme/verify.json");

  @Override
  public String id() {
    return "acme-report-sink";
  }

  @Override
  public String spiRange() {
    return "[0.1,0.2)";
  }

  @Override
  public void init(ExtensionContext context) {
    String setting = context.settings().get("file");
    if (setting != null) {
      file = Path.of(setting);
    }
  }

  @Override
  public Set<ReportKind> accepts() {
    return Set.of(ReportKind.VERIFY);
  }

  @Override
  public void publish(ReportKind kind, ReportDocument document) {
    try {
      Files.createDirectories(file.toAbsolutePath().getParent());
      Files.writeString(file, document.json(), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
```

Register it in `src/main/resources/META-INF/services/io.github.testotter.spi.report.ReportSink`:

```
com.acme.testotter.AcmeReportSink
```

Rules for every extension:

- `id()` is unique and kebab-case.
- `spiRange()` is the range of `testotter-spi` versions it supports. The SPI version is the first two parts of the release version: `0.1` for every `0.1.x`. Before 1.0, a minor release may change the SPI, so pin the minor version. Strict semver applies from 1.0 ([LLD §24](LLD.md#24-extension-discovery-enablement-and-versioning)).
- `init` receives `extensions.<id>.settings` from `testotter.yaml`.
- Fail with an unchecked exception. The engine reports a failed sink as a warning, unless the sink is marked `required: true` in its settings.

## 3. The contract test

```java
package com.acme.testotter;

import io.github.testotter.spi.report.ReportSink;
import io.github.testotter.tck.ReportSinkContract;

class AcmeReportSinkTest extends ReportSinkContract {

  @Override
  protected ReportSink extension() {
    return new AcmeReportSink();
  }
}
```

The contract checks the ID, the SPI range, `init` with empty settings, and that `publish` accepts a valid document of every accepted kind. Add tests of your own for the extension's behaviour. Run the contract again on every Testotter upgrade.

## 4. Use it

Enable it by ID: only built-in extensions run without being listed. In `testotter.yaml`:

```yaml
testotter: 1
extensions:
  enabled: [acme-report-sink]
  acme-report-sink:
    settings:
      file: build/acme/verify.json
```

Then put the JAR on the extension class path:

- **Gradle:** `dependencies { testotterExtensions("com.acme:acme-testotter:1.0") }`, or `testotterExtensions(files("libs/acme-testotter.jar"))`.
- **CLI:** `testotter verify --extensions-dir <directory with the JAR>`.

An enabled ID that is not on the class path, or an SPI range that doesn't contain the running release, fails with a configuration error ([`TOE-611`, `TOE-613`](errors.md)).

The contracts of the other SPIs work the same way: extend `…Contract` and implement `extension()`. Some have further hooks, for example `CredentialProviderContract.knownName()` or `AgentAdapterContract.settings()`. Their Javadoc and [LLD §29](LLD.md#29-compatibility-kit-testotter-tck) list them.

## 5. Run generation in your own JVM

Generation (`testotter generate`, `testotterGenerate`, from release 0.2) formats every managed test class with google-java-format in the running JVM. The formatter uses internal packages of the `jdk.compiler` module, so that JVM needs these flags:

```
--add-exports=jdk.compiler/com.sun.tools.javac.api=ALL-UNNAMED
--add-exports=jdk.compiler/com.sun.tools.javac.code=ALL-UNNAMED
--add-exports=jdk.compiler/com.sun.tools.javac.file=ALL-UNNAMED
--add-exports=jdk.compiler/com.sun.tools.javac.parser=ALL-UNNAMED
--add-exports=jdk.compiler/com.sun.tools.javac.tree=ALL-UNNAMED
--add-exports=jdk.compiler/com.sun.tools.javac.util=ALL-UNNAMED
```

The `testotter` start scripts and the Gradle plugin's generation worker pass them already. If you embed the engine in an application, or test a language adapter or a guardrail rule whose tests merge classes, add them to the `java` command line or to the `jvmArgs` of the Gradle `Test` task. Without them, generation fails with [`TOE-907`](errors.md#toe-907), which names the missing flags ([LLD §10.6](LLD.md#106-merge-and-write)).

An embedding application also supplies the generation pipeline itself. Load `testotter-generate`, the agent adapters and `testotter-credentials-aws` in a class loader of their own, so the deterministic operations never see them. Find the service with `ServiceLoader.load(GenerationService.class, loader)`, pass it with `EngineEnvironment.withGenerationService`, and add the loader as a built-in `ExtensionSource` so the agent adapters on it are discovered. Close the loader yourself after `generate`. Without a service, `generate` fails with [`TOE-905`](errors.md#toe-905) ([LLD §25.3](LLD.md#253-generation-isolation)).
