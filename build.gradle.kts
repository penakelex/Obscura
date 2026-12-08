import io.gitlab.arturbosch.detekt.extensions.DetektExtension
import org.jlleitschuh.gradle.ktlint.KtlintExtension

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.multiplatform.library) apply false
    alias(libs.plugins.compose.multiplatform) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.ktor) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.androidx.room) apply false
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.ktlint) apply false
}

subprojects {
    plugins.apply("io.gitlab.arturbosch.detekt")

    if (name !in setOf("proto", "protolite")) {
        plugins.apply("org.jlleitschuh.gradle.ktlint")
    }

    extensions.configure<DetektExtension> {
        buildUponDefaultConfig = true
        config.setFrom(rootProject.file("config/detekt/detekt.yml"))
        baseline = rootProject.file("config/detekt/baseline-${project.name}.xml")
        ignoreFailures = false
    }

    if (name !in setOf("proto", "protolite")) {
        extensions.configure<KtlintExtension> {
            version.set("1.7.1")
            android.set(false)
            outputToConsole.set(true)
            ignoreFailures.set(false)
            filter {
                exclude {
                    val normalized = it.file.path.replace('\\', '/')
                    normalized.contains("/build/") || normalized.contains("/generated/")
                }
            }
        }

        tasks.matching { it.name.contains("ktlint", ignoreCase = true) }.configureEach {
            if (this is PatternFilterable) {
                exclude { element ->
                    element.file.path.replace('\\', '/').let {
                        it.contains("/build/") || it.contains("/generated/")
                    }
                }
            }

            if (name.matches(Regex("ktlint.+SourceSetFormat"))) {
                enabled = false
            }
        }
    }
}
