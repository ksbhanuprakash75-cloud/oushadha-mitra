plugins {
 id("com.android.application") version "8.11.1"
 id("org.jetbrains.kotlin.android") version "2.1.20"
 id("org.jetbrains.kotlin.plugin.compose") version "2.1.20"
 id("org.jetbrains.kotlin.kapt") version "2.1.20"
 id("com.google.dagger.hilt.android") version "2.56.2"
}
android {
 namespace="com.oushadhamitra.app"
 compileSdk=36
 bundle { language { enableSplit=false } }
 defaultConfig {
 applicationId="com.oushadhamitra.app"
 minSdk=26
 targetSdk=36
 versionCode=1
 versionName="1.0"
 testInstrumentationRunner="androidx.test.runner.AndroidJUnitRunner"
 }
 buildFeatures { compose=true }
 compileOptions { sourceCompatibility=JavaVersion.VERSION_17; targetCompatibility=JavaVersion.VERSION_17 }
 kotlinOptions { jvmTarget="17" }
 packaging.resources.excludes.add("META-INF/DEPENDENCIES")
}
kapt { correctErrorTypes=true }
dependencies {
 implementation(platform("androidx.compose:compose-bom:2025.06.01"))
 implementation("androidx.compose.material3:material3")
 implementation("androidx.activity:activity-compose:1.10.1")
 implementation("androidx.navigation:navigation-compose:2.9.0")
 implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.1")
 implementation("androidx.datastore:datastore-preferences:1.1.7")
 implementation("androidx.room:room-ktx:2.7.2")
 kapt("androidx.room:room-compiler:2.7.2")
 implementation("com.google.dagger:hilt-android:2.56.2")
 kapt("com.google.dagger:hilt-compiler:2.56.2")
 implementation("com.tom-roush:pdfbox-android:2.0.27.0")
 implementation("androidx.media3:media3-exoplayer:1.7.1")
 testImplementation("junit:junit:4.13.2")
 androidTestImplementation("androidx.test.ext:junit:1.2.1")
 androidTestImplementation("androidx.test:runner:1.6.2")
}
