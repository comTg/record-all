pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "RecordAll"

include(":app")
include(":core:common")
include(":core:model")
include(":core:database")
include(":core:data")
include(":core:domain")
include(":core:ui")
include(":core:sync")
include(":feature:records")
include(":feature:notes")
include(":feature:calendar")
include(":feature:stats")
include(":feature:vehicle")
