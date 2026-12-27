package io.github.testotter.gradle.dsl;

import org.gradle.api.Action;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Nested;

/**
 * The {@code testotter { }} extension (LLD §16.3). A value set here overrides the same key of
 * {@code testotter.yaml}: scalars when set, lists, maps and file collections when not empty.
 */
public abstract class TestotterExtension {

  /** The name of the extension in build scripts. */
  public static final String NAME = "testotter";

  /** Creates the extension; Gradle instantiates it. */
  public TestotterExtension() {
    // Managed type: Gradle implements the properties and creates the nested blocks.
  }

  /**
   * The spec roots ({@code specs}), inside the project.
   *
   * @return the roots
   */
  public abstract ConfigurableFileCollection getSpecs();

  /**
   * The language adapter ID ({@code language}).
   *
   * @return the ID
   */
  public abstract Property<String> getLanguage();

  /**
   * The configuration file ({@code --config}); without a value {@code testotter.yaml} in the
   * project directory is read if it exists.
   *
   * @return the file
   */
  public abstract RegularFileProperty getConfigFile();

  /**
   * The {@code steering} block.
   *
   * @return the block
   */
  @Nested
  public abstract SteeringSpec getSteering();

  /**
   * Configures the {@code steering} block.
   *
   * @param action the configuration
   */
  public void steering(final Action<? super SteeringSpec> action) {
    action.execute(getSteering());
  }

  /**
   * The {@code agent} block.
   *
   * @return the block
   */
  @Nested
  public abstract AgentSpec getAgent();

  /**
   * Configures the {@code agent} block.
   *
   * @param action the configuration
   */
  public void agent(final Action<? super AgentSpec> action) {
    action.execute(getAgent());
  }

  /**
   * The {@code generate} block.
   *
   * @return the block
   */
  @Nested
  public abstract GenerateSpec getGenerate();

  /**
   * Configures the {@code generate} block.
   *
   * @param action the configuration
   */
  public void generate(final Action<? super GenerateSpec> action) {
    action.execute(getGenerate());
  }

  /**
   * The {@code verify} block.
   *
   * @return the block
   */
  @Nested
  public abstract VerifySpec getVerify();

  /**
   * Configures the {@code verify} block.
   *
   * @param action the configuration
   */
  public void verify(final Action<? super VerifySpec> action) {
    action.execute(getVerify());
  }

  /**
   * The {@code coverage} block.
   *
   * @return the block
   */
  @Nested
  public abstract CoverageSpec getCoverage();

  /**
   * Configures the {@code coverage} block.
   *
   * @param action the configuration
   */
  public void coverage(final Action<? super CoverageSpec> action) {
    action.execute(getCoverage());
  }

  /**
   * The {@code extensions} block. Not {@code getExtensions()}: Gradle's {@code ExtensionAware} owns
   * that name; build scripts use {@code extensions { }}.
   *
   * @return the block
   */
  @Nested
  public abstract ExtensionsSpec getExtensionsBlock();

  /**
   * Configures the {@code extensions} block.
   *
   * @param action the configuration
   */
  public void extensions(final Action<? super ExtensionsSpec> action) {
    action.execute(getExtensionsBlock());
  }
}
