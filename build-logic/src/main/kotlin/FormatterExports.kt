/**
 * The JVM flags that google-java-format needs to run in process on JDK 21 (LLD §10.6): it uses
 * internal packages of `jdk.compiler`, which the module does not export.
 *
 * The CLI start scripts, the test JVMs of the modules whose tests format code and (from T9.9) the
 * Gradle worker of `testotterGenerate` start with these flags.
 */
object FormatterExports {
    val JVM_ARGS: List<String> =
        listOf("api", "code", "file", "parser", "tree", "util").map {
            "--add-exports=jdk.compiler/com.sun.tools.javac.$it=ALL-UNNAMED"
        }
}
