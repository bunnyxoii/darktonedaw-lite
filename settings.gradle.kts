pluginManagement {
    repositories {
        // Local repo first: this sandbox's proxy cannot serve Gradle,
        // and every plugin/dependency needed is already vendored here.
        maven { url = uri("file:///home/hatch/workspace/sentin-ai-app/local-repo") }
        google(); mavenCentral(); gradlePluginPortal()
    }
    resolutionStrategy { eachPlugin {
        when (requested.id.id) {
            "com.android.application" -> useModule("com.android.tools.build:gradle:${requested.version}")
            "org.jetbrains.kotlin.android" -> useModule("org.jetbrains.kotlin:kotlin-gradle-plugin:${requested.version}")
        } } }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { maven { url = uri("file:///home/hatch/workspace/sentin-ai-app/local-repo") }; google(); mavenCentral() }
}
rootProject.name = "DarkToneDAWLite"
include(":app")
