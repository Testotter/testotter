// Test JVMs of modules whose tests format managed test classes with google-java-format (LLD §10.6)
// start with the jdk.compiler exports it needs. The flags are constants, so the configuration
// cache stores them as they are.
tasks.withType<Test>().configureEach {
    jvmArgs(FormatterExports.JVM_ARGS)
}
