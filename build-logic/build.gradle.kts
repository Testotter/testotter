plugins {
    `kotlin-dsl`
}

dependencies {
    implementation(libs.spotless.gradle.plugin)
    implementation(libs.errorprone.gradle.plugin)
    implementation(libs.maven.publish.gradle.plugin)
    implementation(libs.plugin.publish.gradle.plugin)
}
