plugins {
    alias(libs.plugins.library)

}
android {
    namespace = "org.localjournal.mobile.security"
    compileSdk = 37
    defaultConfig {
        minSdk = 26

    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

}

dependencies {

    testImplementation(libs.junit)
}
