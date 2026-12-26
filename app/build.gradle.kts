plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.refire.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.refire.app"
        minSdk = 26
        targetSdk = 37
        versionCode = 16
        versionName = "0.10.1"
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }

    // Ayarlar'daki dil seçimi için iki dil de telefona inmeli; Play Store yoksa yalnızca telefonun dilini yollar.
    bundle {
        language { enableSplit = false }
    }

    // Kalıcı imza projede durmaz. Yerini ve şifresini magaza-surumu.ps1 yalnızca derleme sırasında verir.
    val imzaDosyasi = System.getenv("REFIRE_IMZA")
    signingConfigs {
        if (imzaDosyasi != null) {
            create("magaza") {
                storeFile = file(imzaDosyasi)
                storePassword = System.getenv("REFIRE_SIFRE")
                keyAlias = "refire"
                keyPassword = System.getenv("REFIRE_SIFRE")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("magaza")
        }
        // Play Store'dan önce tanıdıklara elden verilen sürüm: test düzeni yok, içi dışarıdan okunamaz.
        // Kalıcı imza Play Store'a çıkarken oluşturulacak; o gün bu sürüm silinip yeniden kurulur.
        create("arkadas") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)

    testImplementation(libs.junit)
}
