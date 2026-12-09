plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.grupo.trilhos"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.grupo.trilhos"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Endereço do API Gateway (nginx). 10.0.2.2 = o "localhost" do teu PC visto a partir do emulador.
        // Num telemóvel real, troca pelo IP do PC na rede (ex.: http://192.168.1.50:8080/).
        buildConfigField("String", "BASE_URL", "\"http://10.0.2.2:8080/\"")

        // true = a app usa dados falsos (FakeData) e não precisa do backend.
        // Mudem para false quando os serviços estiverem a correr no docker-compose.
        buildConfigField("boolean", "USE_FAKE_DATA", "false")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
        // Evita ter de pôr @OptIn em todos os ecrãs que usam TopAppBar
        freeCompilerArgs += "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    // Base + Compose (Labs 1-3)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.core)

    // MVVM + Navigation (Lab 4)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    // Room (Lab 5) + DataStore (sessão)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)

    // REST (Lab 6)
    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.kotlinx.serialization.json)

    // Background work (Lab 7)
    implementation(libs.androidx.work.runtime.ktx)

    // Localização (Lab 8)
    implementation(libs.play.services.location)
    implementation(libs.kotlinx.coroutines.play.services)

    // Imagens (Lab 9)
    implementation(libs.coil.compose)

    // Testes (Lab 10)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}
