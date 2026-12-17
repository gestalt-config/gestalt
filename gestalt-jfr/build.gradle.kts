import org.gradle.testing.jacoco.plugins.JacocoTaskExtension

plugins {
    id("gestalt.java-library-conventions")
    id("gestalt.java-test-conventions")
    id("gestalt.java-code-quality-conventions")
    id("gestalt.java-publish-conventions")
}

dependencies {
    implementation(project(":gestalt-core"))
}

tasks.test {
    extensions.configure<JacocoTaskExtension> {
        excludes = listOf("org/github/gestalt/config/jfr/observations/ObservationMetricEvent")
    }
}
