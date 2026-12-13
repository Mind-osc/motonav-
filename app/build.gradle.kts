import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Παρέα (Firebase): ενεργό μόνο αν υπάρχει το app/google-services.json. Χωρίς αυτό, η εφαρμογή χτίζεται κανονικά.
if (file("google-services.json").exists()) apply(plugin = "com.google.gms.google-services")

// Κάθε build στο GitHub παίρνει μεγαλύτερο αριθμό, ώστε το κινητό να το δέχεται ως ενημέρωση.
val buildNumber = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1

android {
    namespace = "app.motonav"
    compileSdk = 35

    defaultConfig {
        applicationId = "app.motonav"
        manifestPlaceholders["appLabel"] = "Streetwolf"
        // Η μηχανή χάρτη με 3D έδαφος υπάρχει μόνο για arm64 (η κανονική για όλα τα κινητά).
        if (file("libs/maplibre.aar").exists()) ndk { abiFilters += "arm64-v8a" }
        minSdk = 26
        targetSdk = 35
        versionCode = buildNumber
        versionName = "0.1.$buildNumber"
        // Για τον έλεγχο νέας έκδοσης: από ποιο repo χτίστηκε (public: κατεβάζει μόνη της· private: ανοίγει τη σελίδα).
        buildConfigField("String", "BUILD_REPO", "\"" + (System.getenv("GITHUB_REPOSITORY") ?: "") + "\"")
        buildConfigField("long", "BUILD_TIME", System.currentTimeMillis().toString() + "L")
        // Μόνο στο ιδιωτικό build: κλειδί GitHub μόνο-για-ανάγνωση, για να κατεβάζει μόνη της τις ενημερώσεις
        // από το ιδιωτικό repo. Στο public APK μένει κενό.
        buildConfigField("String", "UPDATE_TOKEN", "\"" + (System.getenv("MOTONAV_UPDATE_TOKEN") ?: "").trim() + "\"")
    }

    // Κλειδί υπογραφής: από env vars (GitHub Secrets) ή από app/keystore.properties + app/release.keystore.
    // Τα δύο αρχεία υπάρχουν μόνο στο private repo. Ίδιο κλειδί σε κάθε build = ενημέρωση χωρίς απεγκατάσταση.
    // Χωρίς κλειδί (π.χ. fork) χρησιμοποιείται το debug κλειδί.
    val props = Properties().apply {
        val f = file("keystore.properties"); if (f.exists()) f.inputStream().use { load(it) }
    }
    val ksPath = System.getenv("MOTONAV_KEYSTORE") ?: file("release.keystore").takeIf { it.exists() }?.path
    val ksPass = System.getenv("MOTONAV_KEYSTORE_PASSWORD")?.trim()?.takeIf { it.isNotEmpty() } ?: props.getProperty("storePassword")
    val hasKey = ksPath != null && file(ksPath).exists() && ksPass != null
    // Μόνο για μία φορά: APK με το παλιό κλειδί, για να μπει από πάνω στην παλιά εφαρμογή
    // και να βγει αντίγραφο ασφαλείας πριν την αλλαγή κλειδιού.
    val legacy = System.getenv("MOTONAV_LEGACY") == "1" && file("legacy.keystore").exists() &&
        props.getProperty("legacyPassword") != null
    signingConfigs {
        if (legacy) create("legacy") {
            storeFile = file("legacy.keystore")
            storePassword = props.getProperty("legacyPassword")
            keyAlias = "motonav"
            keyPassword = props.getProperty("legacyPassword")
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
        }
        if (hasKey) create("own") {
            storeFile = file(ksPath!!)
            storePassword = ksPass
            keyAlias = props.getProperty("keyAlias") ?: "motonav"
            keyPassword = props.getProperty("keyPassword") ?: ksPass
            // Και η παλιά υπογραφή v1: ο εγκαταστάτης της Xiaomi (MIUI/HyperOS) ψάχνει το πιστοποιητικό εκεί
            // και χωρίς αυτήν λέει «λείπει το πιστοποιητικό», παρότι υπάρχουν v2/v3.
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = when {
                legacy -> signingConfigs.getByName("legacy")
                hasKey -> signingConfigs.getByName("own")
                else -> signingConfigs.getByName("debug")
            }
        }
        debug {
            if (hasKey) signingConfig = signingConfigs.getByName("own")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    // Ό,τι διαφέρει ανάμεσα στις δύο μηχανές χάρτη (3D έδαφος κ.λπ.): app/src/engine3d ή app/src/engineClassic.
    sourceSets["main"].java.srcDir(if (file("libs/maplibre.aar").exists()) "src/engine3d/java" else "src/engineClassic/java")
    buildFeatures {
        compose = true
        aidl = true
        buildConfig = true
    }
    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

dependencies {
    // Η μηχανή διαδρομών BRouter (MIT) μέσα στην εφαρμογή: δεν χρειάζεται η εφαρμογή BRouter.
    implementation(project(":brouter"))
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.datastore:datastore-preferences:1.1.1")

    // Μηχανή χάρτη: η κανονική, σταθερή MapLibre. Μόνο η δοκιμαστική «Streetwolf 3D» (branch terrain3d) βάζει
    // τη δική μας μηχανή με 3D έδαφος στο app/libs/maplibre.aar (βλ. .github/workflows/engine.yml).
    val engineAar = file("libs/maplibre.aar")
    if (engineAar.exists()) {
        implementation(files(engineAar))
        // Ό,τι τραβάει μαζί της η MapLibre (το .aar δεν τα φέρνει μόνο του).
        implementation("org.maplibre.gl:android-sdk-geojson:6.0.1")
        implementation("org.maplibre.gl:maplibre-android-gestures:0.0.4")
        implementation("org.maplibre.gl:android-sdk-turf:6.0.1")
        implementation("androidx.annotation:annotation:1.8.2")
        implementation("androidx.fragment:fragment:1.8.9")
        implementation("androidx.interpolator:interpolator:1.0.0")
        implementation("com.squareup.okhttp3:okhttp:4.12.0")
        implementation("com.jakewharton.timber:timber:5.0.1")
        implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
    } else {
        implementation("org.maplibre.gl:android-sdk:11.8.0")
    }
    // Android Auto (Car App Library): app για τα πρότυπα, app-projected για την προβολή από το κινητό.
    implementation("androidx.car.app:app:1.4.0")
    implementation("androidx.car.app:app-projected:1.4.0")
    // Το παράθυρο «Ενεργοποίηση τοποθεσίας» μέσα στην εφαρμογή (χωρίς να πας στις Ρυθμίσεις).
    implementation("com.google.android.gms:play-services-location:21.3.0")
    // Παρέα: θέσεις και walkie-talkie (Firebase), QR (ZXing για τη δημιουργία, σαρωτής Google για το διάβασμα).
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-database")
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.zxing:core:3.5.3")
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")

    testImplementation("junit:junit:4.13.2")
    // Το org.json του Android είναι «άδειο» στα unit tests. Αυτή είναι η κανονική υλοποίηση.
    testImplementation("org.json:json:20240303")
}

// Kotlin 2.3 (όπως η μηχανή χάρτη 3D).
kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}
