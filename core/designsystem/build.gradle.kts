plugins {
    alias(libs.plugins.library)
    alias(libs.plugins.compose)

}
android {
    namespace = "org.localjournal.mobile.design"
    compileSdk = 37
    defaultConfig {
        minSdk = 26

    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
}

dependencies {
    implementation(platform(libs.bom))
    implementation(libs.ui)
    implementation(libs.material)
}
