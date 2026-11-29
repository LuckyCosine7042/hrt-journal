pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("androidx\\..*")
                includeGroupByRegex("com\\.google\\.(testing|android|firebase).*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google {
            content {
                includeGroupByRegex("androidx\\..*")
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google\\.(testing|android|firebase).*")
            }
        }
        mavenCentral()
        maven("https://jitpack.io") { content { includeGroup("com.github.Towdium") } }
    }
}
rootProject.name = "JournalMultilingual-New"
include(":app", ":core:database", ":core:security")
