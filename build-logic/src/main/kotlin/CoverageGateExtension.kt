import org.gradle.api.provider.Property

/**
 * Coverage gate of a Testotter module (LLD §20).
 *
 * `minLine` is the minimum covered line ratio enforced by `jacocoTestCoverageVerification`
 * in `check`. The convention is 0.80; `testotter-core` and `testotter-engine` raise it to 0.85.
 */
abstract class CoverageGateExtension {
    abstract val minLine: Property<Double>
}
