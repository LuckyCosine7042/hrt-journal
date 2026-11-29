plugins {
    alias(libs.plugins.library)

    alias(libs.plugins.ksp)
}
android {
    namespace = "org.localjournal.mobile.storage"
    compileSdk = 37
    defaultConfig {
        minSdk = 26

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

}
ksp { arg("room.schemaLocation", layout.projectDirectory.dir("schemas").asFile.path) }
dependencies {

    implementation(project(":core:security"))
    implementation(libs.room)
    implementation(libs.coroutines)
    ksp(libs.roomCompiler)
    androidTestImplementation(libs.runner)
    androidTestImplementation(libs.androidJunit)
}
