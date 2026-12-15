plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "fr.daniel.mahjong"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "fr.moncv.net.mahjong"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // play : version publiée sur le Play Store (sans le thème Ninja).
    // perso : version personnelle avec Ninja (app/src/perso/assets/themes/ninja), installable à côté ;
    //         garde l'ancien identifiant pour conserver les parties déjà enregistrées sur le téléphone.
    flavorDimensions += "distribution"
    productFlavors {
        create("play") {
            dimension = "distribution"
        }
        create("perso") {
            dimension = "distribution"
            applicationId = "fr.daniel.mahjong"
            versionNameSuffix = "-perso"
        }
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
// Les tests lisent les plateaux et les thèmes directement dans les assets :
// Gradle doit les relancer quand ces fichiers changent.
tasks.withType<Test>().configureEach {
    inputs.dir("src/main/assets")
        .withPropertyName("assets")
        .withPathSensitivity(PathSensitivity.RELATIVE)
}
