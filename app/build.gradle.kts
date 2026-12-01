import com.android.build.api.artifact.SingleArtifact
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.androidx.room3)
    alias(libs.plugins.roborazzi)
}

// The Room 3 plugin registers its extension as "room3" (the KMP guide still shows "room").
room3 {
    schemaDirectory("$projectDir/schemas")
}

android {
    namespace = "it.pinnella.spicci"
    // Compose BOM 2026.11.01 needs Android 37.1 APIs at compile time. targetSdk stays 37.
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "it.pinnella.spicci"
        minSdk = 34
        targetSdk = 37
        versionCode = 10
        versionName = "0.7.1"
    }

    // Release signing data lives outside the repository, in the user's Gradle home
    // gradle.properties. Without it (for example in CI) the release APK stays unsigned.
    val storeFilePath = providers.gradleProperty("SPICCI_STORE_FILE").orNull
    val releaseSigning = storeFilePath?.let { path ->
        signingConfigs.create("release") {
            storeFile = file(path)
            storePassword = providers.gradleProperty("SPICCI_STORE_PASSWORD").get()
            keyAlias = providers.gradleProperty("SPICCI_KEY_ALIAS").get()
            keyPassword = providers.gradleProperty("SPICCI_KEY_PASSWORD").get()
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            signingConfig = releaseSigning
            // R8 is switched on in M7, as planned.
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = false
        aidl = false
        shaders = false
    }

    lint {
        error += "HardcodedText"
    }

    testOptions {
        // Robolectric needs the merged resources for Compose UI tests (stringResource, drawables).
        unitTests.isIncludeAndroidResources = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    // ViewModel per screen, scoped to its Navigation 3 entry (docs/PIANO-TECNICO.md, section 1).
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.kotlinx.serialization.core)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.reorderable)
    implementation(libs.androidx.room3.runtime)
    implementation(libs.androidx.sqlite.bundled)
    ksp(libs.androidx.room3.compiler)

    debugImplementation(libs.androidx.compose.ui.tooling)
    // Compose UI tests run on the JVM with Robolectric and need a test activity in the debug manifest.
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.androidx.sqlite.bundled.jvm)
    testImplementation(composeBom)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    // Screenshots of the Home variants and Monthly budget (docs/PIANO-TECNICO.md, section 6).
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
}

/**
 * Fails the build if the merged manifest declares any permission other than the one
 * AndroidX adds by itself. Spicci must never ask for network or any other permission.
 */
abstract class CheckManifestPermissionsTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val mergedManifest: RegularFileProperty

    @get:Input
    abstract val allowedPermissions: SetProperty<String>

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun check() {
        val document = DocumentBuilderFactory.newInstance()
            .apply { isNamespaceAware = true }
            .newDocumentBuilder()
            .parse(mergedManifest.get().asFile)
        val androidNs = "http://schemas.android.com/apk/res/android"
        val declared = listOf("uses-permission", "uses-permission-sdk-23").flatMap { tag ->
            val nodes = document.getElementsByTagName(tag)
            (0 until nodes.length).map { (nodes.item(it) as Element).getAttributeNS(androidNs, "name") }
        }
        val forbidden = declared.filterNot { it in allowedPermissions.get() }
        if (forbidden.isNotEmpty()) {
            throw GradleException("Permessi non ammessi nel manifest: ${forbidden.joinToString()}")
        }
        report.get().asFile.writeText(declared.sorted().joinToString("\n"))
    }
}

androidComponents {
    onVariants { variant ->
        val taskName = "check${variant.name.replaceFirstChar { it.uppercase() }}ManifestPermissions"
        tasks.register<CheckManifestPermissionsTask>(taskName) {
            group = "verification"
            description = "Checks that the ${variant.name} manifest declares no unexpected permission."
            mergedManifest.set(variant.artifacts.get(SingleArtifact.MERGED_MANIFEST))
            allowedPermissions.add(
                variant.applicationId.map { "$it.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION" },
            )
            report.set(layout.buildDirectory.file("reports/permissions/${variant.name}.txt"))
        }
    }
}
